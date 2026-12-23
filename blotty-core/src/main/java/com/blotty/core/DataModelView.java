/*
 * Copyright 2026 Francesco Bianchi
 *
 * Licensed under the Apache License, Version 2.0.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package com.blotty.core;

import java.util.concurrent.ScheduledExecutorService;

import com.blotty.core.commons.IConsumer;
import com.blotty.core.commons.IListener;
import com.blotty.core.commons.LoggingUtils;
import com.blotty.core.commons.exceptions.ColumnsModelException;
import com.blotty.core.commons.exceptions.FilterExpressionException;
import com.blotty.core.commons.exceptions.RowsModelException;
import com.blotty.core.modifiers.filters.FilterExpression;
import com.blotty.core.modifiers.filters.conditions.IFilterCondition;
import com.blotty.core.modifiers.sorters.SorterConditionChain;
import com.blotty.core.query.AbstractQueryPlanner;
import com.blotty.core.query.QueryDefinition;
import com.blotty.core.query.QueryPlan;
import com.blotty.core.rows.AbstractRowEvent;
import com.blotty.core.rows.Row;
import com.blotty.core.rows.RowEvent;
import com.blotty.core.rows.RowEventBatch;
import com.blotty.core.storage.InMemoryRowsModel;
import com.blotty.core.types.IGenericField;

/**
 * Rows are mutable and shared with parent.
 * View must only track:
 * - streaming limit
 * - ordering
 * - visibility based on filtering 
 */
public class DataModelView implements IRowsProvider, IListener<AbstractRowEvent> {

	private final QueryDefinition queryDef;
	private final DataModel parentDataModel;
	private final AbstractQueryPlanner queryPlanner;
	private final String id;
	private final AbstractRowsModel rowsModel;
	
	public DataModelView(String id, QueryDefinition queryDef, DataModel parentDataModel, AbstractQueryPlanner queryPlanner, ScheduledExecutorService scheduler) throws RowsModelException, FilterExpressionException, ColumnsModelException {
		this.id = id;
		this.queryDef = queryDef;
		this.parentDataModel = parentDataModel;
		this.queryPlanner = queryPlanner;
		this.rowsModel = new InMemoryRowsModel(parentDataModel.getColumnsModel());
		
		// Additional defense.
		// Query parser already blocks limits <=0
		// Default limit is Integer.MAX_VALUE
		if (queryDef.hasLimit() && queryDef.getLimit()<=0) {
			throw new IllegalArgumentException("Invalid LIMIT value <=0. Must be between 1 and %d".formatted(Integer.MAX_VALUE));
		}
		
		parentDataModel.withReadLock( () -> {
			populate();
			this.parentDataModel.addRowsListener(id, this);
		});
	}

	public void close() {
		parentDataModel.lock(true);
		try {
			// unregister the listener
			parentDataModel.delRowsListener(id);
			rowsModel.close();
		} finally {
			parentDataModel.unLock(true);
		}
	}
	
	// non atomic rows streaming:
	// no locks here, parent can modify rows while the are consumed for best efficiency
	@Override
	public void stream( IConsumer<Row> c ) throws RowsModelException, FilterExpressionException {
		if (!queryDef.hasLimit()) {
			rowsModel.stream(c);
		} else {
			rowsModel.stream( new IConsumer<Row>() {
				int limit = queryDef.getLimit();
				
				@Override
				public boolean stream(Row item) throws RowsModelException, FilterExpressionException {
					return c.stream(item) && --limit>0;
				}				
			});
		}		
	}
	
	private void populate() throws RowsModelException, FilterExpressionException {
		QueryPlan queryPlan = queryPlanner.plan(queryDef, parentDataModel);
		IFilterCondition residual = queryPlan.getResidualFilter();
		
		queryPlan.getSource().apply( new IConsumer<Row>() {
					
			@Override
			public boolean stream(Row row) throws RowsModelException, FilterExpressionException {
				if (residual == null || residual.apply(row)) {
					rowsModel.addRow( row );
				}
				return true;
			}			
		});
				
		if ( queryDef.hasSorter() ) {
			rowsModel.sort(queryDef.getSorter());
		}
	}

	@Override
	public void onEvent(AbstractRowEvent event) {
		try {
			if (event instanceof RowEventBatch batch) {
				handleEvent(batch);
			} else if (event instanceof RowEvent evt) {
				handleEvent(evt, false);
			}
		} catch ( Exception ex ) {
			throw new RuntimeException(ex);
		}
	}

	private void handleEvent(RowEventBatch batch) throws FilterExpressionException, RowsModelException {
		boolean applySort = false;
		for (RowEvent e : batch.getRowEvents()) {
			applySort |= handleEvent(e, true);
		}
		
		if (queryDef.getSorter() != null && applySort) {
			rowsModel.sort(queryDef.getSorter());
		}
	}
	
	private boolean handleEvent(RowEvent event, boolean skipSort) throws FilterExpressionException, RowsModelException {
		Row row = event.getRow();
		FilterExpression filter = queryDef.getFilter();
		SorterConditionChain sorter = queryDef.getSorter();
		boolean applySort = false;
		Row prevRow = getRow(row.getKeyField());
		
		switch( event.getAction() ) {
		case ADD:
			if (filter == null || filter.apply(row)) {
				rowsModel.addRow(row);
				applySort = true;
			}
			break;
		case UPD:						
			boolean filterPassed = filter==null || filter.apply(row);
			
			if (filterPassed) {					
				if (prevRow==null){
					rowsModel.addRow(row);
				} else {
					// Data already updated in parent
					// rowsModel.updRow(row, false);
				}				
				// TODO:#OPTIMIZATION, check if updated columns are the sorted ones 
				applySort = true;
			} else if (prevRow!=null) {
				rowsModel.delRow(prevRow);
			}
			break;
		case DEL:
			if (prevRow!=null) {
				rowsModel.delRow(prevRow);
			}
			break;			
		default:
			break;
		}
		
		if (sorter != null && applySort && !skipSort) {
			rowsModel.sort(sorter);
		}		
		return applySort;
	}

	public DataModel getParentDataModel() {
		return parentDataModel;
	}

	public void sort(SorterConditionChain sorter) {
		parentDataModel.lock(false);
		try {
			this.queryDef.setSorter( sorter );
			this.rowsModel.sort(sorter);
		} catch (RowsModelException e) {
			throw new RuntimeException("Error during sorting", e);
		} finally {
			parentDataModel.unLock(false);
		}
	}

	public Row getRow( int position ) {
		return rowsModel.getRow( position );
	}

	public Row getRow( IGenericField<?> key ) {
		return rowsModel.getRow( key );
	}

	public String dumpToString() throws RowsModelException, FilterExpressionException {
		return LoggingUtils.dumpToString(id, parentDataModel.getColumnsModel(), rowsModel);
	}

	public int getRowsCount() {
		return rowsModel.getRowsCount();
	}
}
