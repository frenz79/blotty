/*
 * SPDX-License-Identifier: Apache-2.0
 * Copyright (c) 2026 Francesco Bianchi
 */
package com.blotty.core.functions;

import java.time.Duration;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.ScheduledFuture;

import com.blotty.core.AbstractDataModel;
import com.blotty.core.columns.Column;
import com.blotty.core.columns.ColumnsModel;
import com.blotty.core.commons.exceptions.ColumnsModelException;
import com.blotty.core.commons.exceptions.RowsTypeException;
import com.blotty.core.rows.Row;
import com.blotty.core.rows.Row.RowChange;
import com.blotty.core.types.IGenericField;

public class FunctionHandler {

	private static final ComputeResult COMPUTE_RESULT_NOOP = new ComputeResult(
			null,
			0L,
			false,
			null);

	public static enum ComputeStrategy {
		PERIODIC,
		ON_DEP_CHANGE,
		ALWAYS
	}

	public static record ComputeResult (
			IGenericField<?> value,
			long execTimeNanos,
			boolean result,
			Exception exception
			) {

		public static ComputeResult error(Exception e) {
			return new ComputeResult(
				null,
				0L,
				false,
				e
			);
		}/**/ 
	}

	private final String funcId;
	private final ComputeFunc<?> computeFunc;
	private final FunctionExecMetrics execMetrics;
	private ComputeStrategy computeStrategy;
	private boolean memoizable;
	private List<String> computeDep;
	private BitSet computeDepSet;
	private boolean forceExecute;
	private boolean initialized;
	private ColumnsModel columnsModel;
	private Column targetColumn;
	private ScheduledFuture<?> scheduledFuture;
	
	// Used to trace exec errors
	private FunctionsRegistry registry;
	
	// Periodic
	private Duration duration;

	public FunctionHandler(String funcId, ComputeFunc<IGenericField<?>> f) {
		this.funcId = Objects.requireNonNull(funcId);
		this.computeFunc = f;
		this.execMetrics = new FunctionExecMetrics();
		// Default values
		this.computeStrategy = null;
		this.memoizable = true;
		this.initialized = false;
		this.forceExecute = false;
	}

	public void close() {
		if (initialized) {
			if (scheduledFuture!=null && !scheduledFuture.isCancelled()) {
				scheduledFuture.cancel(true);
				scheduledFuture = null;
			}
		}
	}
	
	public FunctionHandler initialize( ColumnsModel colsModel ) throws ColumnsModelException {
		if (initialized) {
			throw new IllegalArgumentException("Function already initialized");
		}
		if (computeDep==null) {
			throw new ColumnsModelException("NULL computeDep in ColumnsModel");
		}
		this.columnsModel = colsModel;

		int numCols = colsModel.getColumnsCount();
		computeDepSet = new BitSet(numCols);

		for ( String dep : computeDep ) {
			Column depCol = colsModel.getColumn(dep);
			if (depCol==null) {
				throw new ColumnsModelException("Computable column depends on an unknwown column:%s".formatted(dep));
			}
			if (depCol.isComputable()) {
				throw new ColumnsModelException("Computable column depends on another computable column:%s".formatted(dep));
			}
			computeDepSet.set(depCol.getId());
		}
		this.initialized = true;
		return this;
	}

	private boolean dependencyChanged( RowChange changes ) {
		return changes!=null && computeDepSet.intersects(changes.modifiedCols());
	}

	private boolean toBeComputed( RowChange changes ) {
		return forceExecute 
				|| computeStrategy==ComputeStrategy.ALWAYS 
				|| (computeStrategy==ComputeStrategy.ON_DEP_CHANGE && dependencyChanged(changes));
	}

	public ComputeResult compute( AbstractDataModel dataModel, Row row,	RowChange changes ) throws RowsTypeException {
		if (!initialized) {
			throw new IllegalArgumentException("Function not initialized");
		}
		if (toBeComputed(changes)) {
			return internalCompute(dataModel, row);
		}
		return COMPUTE_RESULT_NOOP;			
	}

	// Called by PERIODIC task
	ComputeResult internalCompute( AbstractDataModel dataModel, Row row ) throws RowsTypeException {
		dataModel.lock(true);
		try {
			ComputeResult cmpResult = doCompute(row);
			if (!cmpResult.result()) {
				if (registry!=null) {
					registry.traceError(cmpResult);
				} else {
					// TODO: log error!
				}
				return cmpResult;
			}
			try {
				IGenericField<?> value = cmpResult.value();

				if ( value==null ) {
					throw new IllegalArgumentException(
							"Function:%s returned NULL value".formatted(funcId));
				} 
				if ( value.getType()!= targetColumn.getType() ) {
					throw new IllegalArgumentException(
							"Function:%s returned type:%s instead of the correct type:%s"
							.formatted(funcId, 
									String.valueOf(value.getType()), 
									String.valueOf(targetColumn.getType())));
				} else {
					row.set(targetColumn, value);
				}
			} catch (Exception ex) {
				ComputeResult err = ComputeResult.error(ex);
				if (!cmpResult.result() && registry!=null) {
					registry.traceError(err);
				}
				return err;
			}

			return cmpResult;
		} finally {
			dataModel.unLock(true);
		}
	}
	
	private final ComputeResult doCompute( Row row ) {
		long startTime = System.nanoTime();
		IGenericField<?> result = null;
		Exception exception = null;
		try {
			result = this.computeFunc.compute(row, columnsModel);
		} catch (Exception ex) {
			exception = ex;
		} 
		long duration = System.nanoTime() - startTime;			
		this.execMetrics.execDone(duration);			
		return new ComputeResult(
				result,
				duration,
				(exception==null),
				exception);	
	}

	public String getFuncId() {
		return funcId;
	}

	public FunctionExecMetrics getExecMetrics() {
		return execMetrics;
	}	

	public Duration getDuration() {
		return duration;
	}

	public boolean isMemoizable() {
		return memoizable;
	}

	// Used only in very specific occasion: CSVExporter
	public BitSet getComputeDepSet() {
		return computeDepSet==null?null:(BitSet)computeDepSet.clone();
	}

	public static Builder newBuilder(String funcId, ComputeFunc<IGenericField<?>> f) {
		return new Builder(funcId, f);
	}

	public static class Builder {
		private final FunctionHandler fa;

		public Builder( String funcId, ComputeFunc<IGenericField<?>> f ) {
			this.fa = new FunctionHandler(funcId, f);
		}

		public Builder dependsOn( String ... colNames  ) {
			if (this.fa.computeDep==null) {
				this.fa.computeDep = new ArrayList<>();
			}			
			this.fa.computeDep.addAll(List.of(colNames));
			return this;				
		}

		public Builder memoizable( boolean b ) {
			this.fa.memoizable = b;
			return this;				
		}

		public Builder periodic( Duration d ) {
			if (d==null || d.isNegative() || d.isZero() )
				throw new IllegalArgumentException("Invalid duration value");
			
			setRecompute( ComputeStrategy.PERIODIC );
			this.fa.duration = d;
			return this;				
		}

		public Builder recomputeAlways( ) {
			return setRecompute( ComputeStrategy.ALWAYS );
		}

		public Builder recomputeOnRowChange(boolean forceExecute) {
			this.fa.forceExecute = forceExecute;
			return setRecompute( ComputeStrategy.ON_DEP_CHANGE );
		}	

		private Builder setRecompute( ComputeStrategy s) {
			if (this.fa.computeStrategy!=null) {
				throw new IllegalArgumentException("Function has already a computeStrategy");
			}
			this.fa.computeStrategy = s;
			return this;				
		}

		public FunctionHandler build() {
			if (this.fa.computeStrategy==ComputeStrategy.PERIODIC && this.fa.duration==null) {
				throw new IllegalArgumentException("Missing period value for a PERIODIC function");
			}
			if (this.fa.computeDep==null ||this.fa.computeDep.isEmpty()) {
				throw new IllegalArgumentException("Computable columns must have columns dependencies set. Use 'dependsOn' method from ComputableBuilder");
			}
			return fa;
		}
	}

	ComputeStrategy getComputeStrategy() {
		return computeStrategy;
	}

	public ColumnsModel getColumnsModel() {
		return columnsModel;
	}

	public void setColumnsModel(ColumnsModel columnsModel) {
		this.columnsModel = columnsModel;
	}

	@Override
	public int hashCode() {
		return funcId.hashCode();
	}

	@Override
	public boolean equals(Object obj) {
		if (this == obj)
			return true;
		if (obj == null)
			return false;
		if (getClass() != obj.getClass())
			return false;
		FunctionHandler other = (FunctionHandler) obj;
		return Objects.equals(funcId, other.funcId);
	}

	public FunctionsRegistry getRegistry() {
		return registry;
	}

	public void setRegistry(FunctionsRegistry registry) {
		this.registry = registry;
	}

	public Column getTargetColumn() {
		return targetColumn;
	}

	public void setTargetColumn(Column targetColumn) {
		this.targetColumn = targetColumn;
	}

	public void setScheduledFuture(ScheduledFuture<?> fut) {
		this.scheduledFuture = fut;
	}
}
