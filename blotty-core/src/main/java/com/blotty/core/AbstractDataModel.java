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
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.locks.ReentrantReadWriteLock;
import java.util.concurrent.locks.ReentrantReadWriteLock.ReadLock;
import java.util.concurrent.locks.ReentrantReadWriteLock.WriteLock;

import com.blotty.core.columns.Column;
import com.blotty.core.columns.ColumnsModel;
import com.blotty.core.commons.IConsumer;
import com.blotty.core.commons.LoggingUtils;
import com.blotty.core.commons.exceptions.ColumnsModelException;
import com.blotty.core.commons.exceptions.FilterExpressionException;
import com.blotty.core.commons.exceptions.RowsModelException;
import com.blotty.core.commons.exceptions.RowsTypeException;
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
	
	private final ReadLock rLock;
	private final WriteLock wLock;
	
	public AbstractDataModel( String id, AbstractRowsModel rowsModel, ScheduledExecutorService scheduler ) throws ColumnsModelException {
		this.id = id;
		this.columnsModel = rowsModel.getColumnsModel();
		this.rowsModel = rowsModel;
		this.indexes = new CopyOnWriteArrayList<>();
		this.scheduler = scheduler;
		
		ReentrantReadWriteLock lock = new ReentrantReadWriteLock();
		this.rLock = lock.readLock();
		this.wLock = lock.writeLock();

		// Build and initialize..
		this.functionsRegistry = new FunctionsRegistry(scheduler, rowsModel)		
			.initialize(columnsModel);
	}

	public AbstractDataModel( AbstractRowsModel rowsModel, ScheduledExecutorService scheduler ) throws ColumnsModelException {
		this(UUID.randomUUID().toString(), rowsModel, scheduler);
	}
	
	public void lock(boolean w) {
		if (w)wLock.lock();
		else  rLock.lock();
	}

	public void unLock(boolean w) {
		if (w)wLock.unlock();
		else  rLock.unlock();
	}

	public void close() {
		wLock.lock();
		try {
			columnsModel.close();
			rowsModel.close();
			indexes.clear();
			functionsRegistry.close();
		} finally {
			wLock.unlock();
		}
	}
	
	@FunctionalInterface
	public interface LockedOperation {
		void execute() throws RowsModelException, FilterExpressionException;
	}
	
	public void withReadLock(LockedOperation r) throws RowsModelException, FilterExpressionException {
		rLock.lock();
		try {
			r.execute();
		} finally {
			rLock.unlock();
		}
	}
	
	public Row getRow(int i) {
		return rowsModel.getRow(i);
	}

	private void updateIndexesAndStats(Row ...rows) throws RowsTypeException {
		wLock.lock();
		try {
			int colsCount = getColumnsModel().getColumnsCount();
			RowChange rw = RowChange.allChanged(colsCount);
			
			for ( Row r : rows ) {
				for ( AbstractIndex<?> idx : indexes ) {
					idx.insert(r);
				}
				for ( int i=0; i<colsCount; i++) {
					Column col = getColumnsModel().getColumn(i);
					if (col.isEnabledStats()) {					
						col.getStatistics().add(r.getField(col));
					}
					if (col.isComputable()) {
						col.getComputeFunction().compute(r, rw);
					}
				}
			}
		} finally {
			wLock.unlock();
		}
	}

	public AbstractDataModel addRow(Row r) throws RowsModelException, RowsTypeException {
		rowsModel.addRow(r);
		updateIndexesAndStats(r);
		return this;
	}

	public AbstractDataModel addRows(Row ...r) throws RowsModelException, RowsTypeException {
		rowsModel.addRows(r);
		updateIndexesAndStats(r);
		return this;
	}

	public AbstractDataModel addRow(Row.Builder r) throws RowsModelException, RowsTypeException {
		return addRow(r.build());
	}

	public RowChange updRow(Row r, boolean trackChanges) throws RowsModelException, RowsTypeException {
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
				computedCol.getComputeFunction().compute(storedRow, changes);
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
					col.getStatistics().upd(storedRow.getField(col), oldValue);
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

		wLock.lock();
		try {
			rowsModel.delRow(r);
			for ( AbstractIndex<?> idx : indexes ) {
				idx.delete(r);
			}		
			for ( int i=0; i<getColumnsModel().getColumnsCount(); i++) {
				Column col = getColumnsModel().getColumn(i);
				if (col.isEnabledStats()) {
					IGenericField<?> oldValue = r.getField(col);
					col.getStatistics().del(oldValue);
				}
			}
			return this;
		} finally {
			wLock.unlock();
		}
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
		wLock.lock();
		try {
			this.indexes.add(i);
			i.build(rowsModel);
		} finally {
			wLock.unlock();
		}
	}

	public List<AbstractIndex<?>> getIndexes() {
		rLock.lock();
		try {
			return indexes;
		} finally {
			rLock.unlock();
		}
	}

	public boolean hasIndexes() {
		rLock.lock();
		try {
			return !indexes.isEmpty();
		} finally {
			rLock.unlock();
		}
	}

	public String dumpToString() throws RowsModelException, FilterExpressionException {
		return LoggingUtils.dumpToString(id, getColumnsModel(), rowsModel);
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
