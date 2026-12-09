package com.blotty.core.functions;

import java.time.Period;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;

import com.blotty.core.columns.Column;
import com.blotty.core.columns.ColumnsModel;
import com.blotty.core.commons.exceptions.ColumnsModelException;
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
	) {/**/ }
	
	private final String funcId;
	private final ComputeFunc<?> computeFunc;
	private final FunctionExecMetrics execMetrics;
	private ComputeStrategy computeStrategy;
	private boolean memoizable;
	private Period period;	
	private List<String> computeDep;
	private BitSet computeDepSet;
	private boolean neverFailCompute;
	private boolean initialized;
	
	public FunctionHandler(String funcId, ComputeFunc<IGenericField<?>> f) {
		this.funcId = funcId;
		this.computeFunc = f;
		this.execMetrics = new FunctionExecMetrics();
		// Default values
		this.computeStrategy = ComputeStrategy.ON_DEP_CHANGE;
		this.memoizable = true;
		this.initialized = false;
		this.neverFailCompute = true;
	}

	public FunctionHandler initialize( ColumnsModel colsModel ) throws ColumnsModelException {
		if (initialized) {
			throw new IllegalArgumentException("Function already initialized");
		}
		int numCols = colsModel.getColumnsCount();
		
		for (int i=0; i<numCols; i++) {
			Column c = colsModel.getColumn(i);
			if (c.isComputable()) {
				computeDepSet = new BitSet(numCols);
				
				for ( String dep : computeDep ) {
					Column depCol = colsModel.getColumn(dep);
					if (depCol==null) {
						throw new ColumnsModelException("Computable column:%s depends on an unknwown column:%s".formatted(c.getName(), dep));
					}
					if (depCol.isComputable()) {
						throw new ColumnsModelException("Computable column:%s depends on another computable column:%s".formatted(c.getName(), dep));
					}
					computeDepSet.set(depCol.getId());
				}
				colsModel.getComputedColumns().add(c);
			}
		}
		return this;
	}
	
	private boolean dependencyChanged( RowChange changes ) {
		return changes!=null && computeDepSet.intersects(changes.modifiedCols());
	}
	
	private boolean toBeComputed( RowChange changes ) {
		return neverFailCompute 
			|| computeStrategy==ComputeStrategy.ALWAYS 
			|| (computeStrategy==ComputeStrategy.ON_DEP_CHANGE && dependencyChanged(changes));
	}
	
	public ComputeResult compute( IGenericField<?>[] rowValues,	ColumnsModel colsModel, RowChange changes ) {
		if (!initialized) {
			throw new IllegalArgumentException("Function not initialized");
		}
		
		if (toBeComputed(changes)) {
			long startTime = System.nanoTime();
			IGenericField<?> result = null;
			Exception exception = null;
			try {
				this.computeFunc.compute(rowValues, colsModel);
			} catch (Exception ex) {
				exception = ex;
			} 
			return new ComputeResult(
				result,
				System.nanoTime() - startTime,
				(exception!=null),
				exception);	
		}
		return COMPUTE_RESULT_NOOP;			
	}
	
	public String getFuncId() {
		return funcId;
	}

	public FunctionExecMetrics getExecMetrics() {
		return execMetrics;
	}	
	
	public Period getPeriod() {
		return period;
	}

	public boolean isMemoizable() {
		return memoizable;
	}

	public BitSet getComputeDepSet() {
		return computeDepSet;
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
		
		public Builder periodic( Period p ) {
			setRecompute( ComputeStrategy.PERIODIC );
			this.fa.period = p;
			return this;				
		}
		
		public Builder recomputeAlways( ) {
			return setRecompute( ComputeStrategy.ALWAYS );
		}
		
		public Builder recomputeOnRowChange(boolean failCompute) {
			this.fa.neverFailCompute = !failCompute;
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
			if (this.fa.computeStrategy==ComputeStrategy.PERIODIC && this.fa.period==null) {
				throw new IllegalArgumentException("Missing period value for a PERIODIC function");
			}
			if (this.fa.computeDep==null ||this.fa.computeDep.isEmpty()) {
				throw new IllegalArgumentException("Computable columns must have columns dependencies set. Use 'dependsOn' method from ComputableBuilder");
			}
			return fa;
		}
	}
}
