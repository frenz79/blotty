/*
 * Copyright 2026 Francesco Bianchi
 *
 * Licensed under the Apache License, Version 2.0.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package com.blotty.core;

import java.util.BitSet;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;

import com.blotty.core.columns.Column;
import com.blotty.core.columns.ColumnsModel;
import com.blotty.core.commons.IConsumer;
import com.blotty.core.commons.exceptions.ColumnsModelException;
import com.blotty.core.commons.exceptions.FilterExpressionException;
import com.blotty.core.commons.exceptions.RowsModelException;
import com.blotty.core.functions.FunctionHandler.ComputeResult;
import com.blotty.core.functions.FunctionsRegistry;
import com.blotty.core.indexes.AbstractIndex;
import com.blotty.core.rows.Row;
import com.blotty.core.rows.Row.RowChange;
import com.blotty.core.types.IGenericField;

public abstract class AbstractDataModel {

	private final String id;
	private final ColumnsModel columnsModel;
	private final AbstractRowsModel rowsModel;
	private final List<AbstractIndex<?>> indexes;
	private final FunctionsRegistry functionsRegistry;
	private final ScheduledExecutorService scheduler;
	
	public AbstractDataModel( String id, AbstractRowsModel rowsModel, ScheduledExecutorService scheduler ) throws ColumnsModelException {
		this.id = id;
		this.columnsModel = rowsModel.getColumnsModel();
		this.rowsModel = rowsModel;
		this.indexes = new CopyOnWriteArrayList<>();
		this.scheduler = scheduler;
		
		// Build and initialize..
		this.functionsRegistry = new FunctionsRegistry(scheduler, rowsModel)		
			.initialize(columnsModel);
	}

	private void buildAndInitializeFuctionsRegistry() {
		
	}
	
	public AbstractDataModel( AbstractRowsModel rowsModel ) throws ColumnsModelException {
		this(UUID.randomUUID().toString(), rowsModel, Executors.newScheduledThreadPool(1));
	}

	public Row getRow(int i) {
		return rowsModel.getRow(i);
	}

	private void updateIndexesAndStats(Row ...rows) {
		int colsCount = getColumnsModel().getColumnsCount();
		RowChange rw = RowChange.allChanged(colsCount);
		
		for ( Row r : rows ) {
			for ( AbstractIndex<?> idx : indexes ) {
				idx.insert(r);
			}
			for ( int i=0; i<colsCount; i++) {
				Column col = getColumnsModel().getColumn(i);
				if (col.isEnabledStats()) {
					IGenericField<?> oldValue = r.getFields()[i];
					col.getStatistics().add(oldValue);
				}
				if (col.isComputable()) {
					ComputeResult ret = col.getComputeFunction().compute(r.getFields(), rw);
					if (ret.result()) {
						r.getFields()[col.getId()] = ret.value();
					} else {
						// TODO: thrown or trace computeError
					}
				}
			}
		}
	}

	public AbstractDataModel addRow(Row r) throws RowsModelException {
		rowsModel.addRow(r);
		updateIndexesAndStats(r);
		return this;
	}

	public AbstractDataModel addRows(Row ...r) throws RowsModelException {
		rowsModel.addRows(r);
		updateIndexesAndStats(r);
		return this;
	}

	public AbstractDataModel addRow(Row.Builder r) throws RowsModelException {
		return addRow(r.build());
	}

	public RowChange updRow(Row r, boolean trackChanges) throws RowsModelException {
		// Check to be done before mutating the row!
		if (!trackChanges && !indexes.isEmpty()) {
			throw new RowsModelException("Cannot refresh indexes when trackChanges is disabled");
		}

		RowChange changes = rowsModel.updRow(r, trackChanges);
		boolean hasComputedCols = getColumnsModel().hasComputedColumns();
		Row storedRow = rowsModel.getRow(rowsModel.getKey(r));

		// Updated Computed values if any dependent column changed	
		if (hasComputedCols) {
			// Computed columns don't have statistics nor indexes!
			for ( Column computedCol : getColumnsModel().getComputedColumns() ) {
				// Row has mutable fields that are changed directly from compute() func
				// Errors are traced into registry
				computedCol.getComputeFunction().compute(storedRow.getFields(), changes);
			}
		}	

		if (changes!=null) {	
			for ( AbstractIndex<?> idx : indexes ) {
				idx.update(storedRow, changes);	
			}
			// Update stats for changed columns having stats enabled
			BitSet modCols = changes.modifiedCols();			
			for (int colId = modCols.nextSetBit(0); colId >= 0; colId = modCols.nextSetBit(colId+1)) {
				Column col = getColumnsModel().getColumn(colId);
				if (col.isEnabledStats()) {
					IGenericField<?> oldValue = changes.oldValues().get(changes.resolveId(colId));
					col.getStatistics().upd(storedRow.getFields()[colId], oldValue);
				}				
			}

		}
		return changes;
	}

	public AbstractDataModel delRow(Row delRow) throws RowsModelException {
		Row r = rowsModel.getRow(rowsModel.getKey(delRow));
		if (r == null) {
			throw new RowsModelException(String.format("Cannot find row with key:%s", rowsModel.getKey(delRow)));
		}

		rowsModel.delRow(r);
		for ( AbstractIndex<?> idx : indexes ) {
			idx.delete(r);
		}		
		for ( int i=0; i<getColumnsModel().getColumnsCount(); i++) {
			Column col = getColumnsModel().getColumn(i);
			if (col.isEnabledStats()) {
				IGenericField<?> oldValue = r.getFields()[i];
				col.getStatistics().del(oldValue);
			}
		}
		return this;
	}

	public int getRowsCount() {
		return rowsModel.getRowsCount();
	}

	public void stream( IConsumer<Row> c ) throws RowsModelException, FilterExpressionException {
		rowsModel.stream(c);
	}

	public AbstractRowsModel getRowsModel() {
		return rowsModel;
	}

	public ColumnsModel getColumnsModel() {
		return columnsModel;
	}

	public String getId() {
		return id;
	}

	public void addIndex(AbstractIndex<?> i) throws RowsModelException, FilterExpressionException {
		this.indexes.add(i);
		i.build(rowsModel);
	}

	public List<AbstractIndex<?>> getIndexes() {
		return indexes;
	}

	public boolean hasIndexes() {
		return !indexes.isEmpty();
	}

	public String dumpToString() throws RowsModelException, FilterExpressionException {
		StringBuilder ret = new StringBuilder("Model name:").append(getId()).append("\n");

		int colsSize = 0;
		for ( int i=0; i<columnsModel.getColumnsCount(); i++ ) {
			Column c = columnsModel.getColumn(i);
			if ( c.getName().length()>colsSize ) {
				colsSize = c.getName().length();
			}
		}

		ret.append("|");
		for ( int i=0; i<columnsModel.getColumnsCount(); i++ ) {
			Column c = columnsModel.getColumn(i);
			ret.append(c.getName());
			for ( int j=c.getName().length(); j<colsSize; j++ ) {
				ret.append(" ");
			}
			ret.append("|");
		}

		ret.append("\n");

		for ( int i=0; i<colsSize*columnsModel.getColumnsCount()+columnsModel.getColumnsCount()+1; i++ ) {
			ret.append("-");
		}
		ret.append("\n");
		final int colsCount = colsSize;
		rowsModel.stream(new IConsumer<Row>() {
			@Override
			public boolean stream(Row r) throws RowsModelException {
				ret.append("|");
				for ( IGenericField<?> f : r.getFields() ) {
					String str = f.toString();
					ret.append(str);
					for ( int i=str.length(); i<colsCount; i++ ) {
						ret.append(" ");
					}
					ret.append("|");
				}
				ret.append("\n");
				return true;
			}
		});
		return ret.toString();
	}

	public boolean equivalent( AbstractDataModel o) {
		return this.getColumnsModel().equivalent(o.getColumnsModel())
				&& this.rowsModel.equivalent( o.rowsModel );
	}

	public FunctionsRegistry getFunctionsRegistry() {
		return functionsRegistry;
	}

	public ScheduledExecutorService getScheduler() {
		return scheduler;
	}
}
