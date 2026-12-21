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

public class DataModelView extends AbstractDataModel implements IListener<AbstractRowEvent> {

	private final QueryDefinition queryDef;
	private final DataModel parentDataModel;
	private final AbstractQueryPlanner queryPlanner;
	
	public DataModelView(String id, QueryDefinition queryDef, DataModel parentDataModel, AbstractQueryPlanner queryPlanner, ScheduledExecutorService scheduler) throws RowsModelException, FilterExpressionException, ColumnsModelException {
		super(id, new InMemoryRowsModel(parentDataModel.getColumnsModel()), scheduler);
		this.queryDef = queryDef;
		this.parentDataModel = parentDataModel;
		this.queryPlanner = queryPlanner;
		populate();
		this.parentDataModel.addRowsListener(id, this);
	}

	public void close() {
		// unregister the listener
		parentDataModel.delRowsListener(getId());
	}
	
	@Override
	public void stream( IConsumer<Row> c ) throws RowsModelException, FilterExpressionException {
		if (!queryDef.hasLimit()) {
			super.stream(c);
		} else {
			super.stream( new IConsumer<Row>() {
				int limit = queryDef.getLimit();
				
				@Override
				public boolean stream(Row item) throws RowsModelException, FilterExpressionException {
					c.stream(item);
					return --limit>0;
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
					addRow( row );
				}
				return true;
			}			
		});
				
		if ( queryDef.hasSorter() ) {
			getRowsModel().sort(queryDef.getSorter());
		}
	}

	@Override
	public void onEvent(AbstractRowEvent event) {
		try {
			if (event instanceof RowEventBatch batch) {
				handleEvent(batch);
			} else if (event instanceof RowEvent evt) {
				handleEvent(evt);
			}
		} catch ( Exception ex ) {
			throw new RuntimeException(ex);
		}
	}

	private void handleEvent(RowEvent event) throws FilterExpressionException, RowsModelException {
		Row row = event.getRow();
		FilterExpression filter = queryDef.getFilter();
		SorterConditionChain sorter = queryDef.getSorter();
		boolean applySort = false;
		
		switch( event.getAction() ) {
		case ADD:
			if (filter == null || filter.apply(row)) {
				addRow(row);
				applySort = true;
			}
			break;
		case UPD:
			if (filter == null) {
				updRow(row, false);
				applySort = true;
			} else {
				IGenericField<?> key = row.getFields()[getColumnsModel().getKey().getId()];
				Row prevRow = getRow(key);
				
				boolean filterPassed = filter.apply(row);
				if (filterPassed) {					
					if (prevRow!=null){
						delRow(row);
					} else {
						updRow(row, false);
					}
					applySort = true;
				}
			}
			break;
		case DEL:
			delRow(row);
			break;			
		default:
			break;
		}
		
		if (sorter != null && applySort) {
			getRowsModel().sort(sorter);
		}
	}

	private void handleEvent(RowEventBatch batch) {
		// TODO Auto-generated method stub
	}

	public DataModel getParentDataModel() {
		return parentDataModel;
	}

	public void sort(SorterConditionChain sorter) {
		this.queryDef.setSorter( sorter );
		try {
			getRowsModel().sort(sorter);
		} catch (RowsModelException e) {
			throw new RuntimeException("Error during sorting", e);
		}
	}

	public Row getRow( int position ) {
		return getRowsModel().getRow( position );
	}

	public Row getRow( IGenericField<?> key ) {
		return getRowsModel().getRow( key );
	}
}
