/*
 * Copyright 2026 Francesco Bianchi
 *
 * Licensed under the Apache License, Version 2.0.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package com.blotty.core;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ScheduledExecutorService;

import com.blotty.core.commons.IListener;
import com.blotty.core.commons.exceptions.ColumnsModelException;
import com.blotty.core.commons.exceptions.FilterExpressionException;
import com.blotty.core.commons.exceptions.RowsModelException;
import com.blotty.core.commons.exceptions.RowsTypeException;
import com.blotty.core.query.AbstractQueryPlanner;
import com.blotty.core.query.QueryDefinition;
import com.blotty.core.rows.AbstractRowEvent;
import com.blotty.core.rows.AbstractRowEvent.RowAction;
import com.blotty.core.rows.Row;
import com.blotty.core.rows.Row.RowChange;
import com.blotty.core.rows.RowEvent;
import com.blotty.core.rows.RowEventBatch;

public class DataModel extends AbstractDataModel {
	
	private Map<String,IListener<AbstractRowEvent>> rowsEventListeners = new ConcurrentHashMap<>();
	private final AbstractQueryPlanner defaultQueryPlanner;
	
	public DataModel( AbstractRowsModel rowsModel, AbstractQueryPlanner queryPlanner, ScheduledExecutorService scheduler ) throws ColumnsModelException {
		this(UUID.randomUUID().toString(), rowsModel, queryPlanner, scheduler);
	}
	
	public DataModel( String id, AbstractRowsModel rowsModel, AbstractQueryPlanner queryPlanner, ScheduledExecutorService scheduler ) throws ColumnsModelException {
		super(id, rowsModel, scheduler);
		this.defaultQueryPlanner = queryPlanner;
	}
		
	public DataModelView createView( String viewId, QueryDefinition queryDef, AbstractQueryPlanner aQueryPlanner ) throws RowsModelException, FilterExpressionException, ColumnsModelException {
		DataModelView view = new DataModelView( viewId, queryDef, this, aQueryPlanner, getScheduler() );
		return view;
	}
	
	public DataModelView createView( String viewId, QueryDefinition queryDef ) throws RowsModelException, FilterExpressionException, ColumnsModelException {
		return createView( viewId, queryDef, defaultQueryPlanner );
	}
	
	@Override
	public AbstractDataModel delRow(Row r) throws RowsModelException {
		lock(true);
		try {
			super.delRow(r);
			fireDataModelChanged( new RowEvent(RowAction.DEL, r) );
			return this;
		} finally {
			unLock(true);
		}
	}
	
	@Override
	public RowChange updRow(Row r, boolean trackChanges) throws RowsModelException, RowsTypeException {
		lock(true);
		try {
			RowChange changes = super.updRow(r, trackChanges);
			fireDataModelChanged( new RowEvent(RowAction.UPD, r, changes) );
			return changes;
		} finally {
			unLock(true);
		}
	}
	
	@Override
	public AbstractDataModel addRow(Row r) throws RowsModelException, RowsTypeException {
		lock(true);
		try {
			super.addRow(r);
			fireDataModelChanged( new RowEvent(RowAction.ADD, r) );
			return this;
		} finally {
			unLock(true);
		}
	}
	
	@Override
	public AbstractDataModel addRows(Row ...rows) throws RowsModelException, RowsTypeException {
		lock(true);
		try {
			super.addRows(rows);
			RowEventBatch rb = new RowEventBatch(RowAction.ADD);
			for ( Row r: rows ) {
				rb.addEvent(new RowEvent(RowAction.ADD, r));
			}
			fireDataModelChanged( rb );
			return this;
		} finally {
			unLock(true);
		}
	}	
	
	private void fireDataModelChanged( AbstractRowEvent event ) {
		for( IListener<AbstractRowEvent> l : this.rowsEventListeners.values() ) {
			l.onEvent(event);
		}
	}
	
	public void addRowsListener( String id, IListener<AbstractRowEvent> listener ) {
		this.rowsEventListeners.put(id, listener);
	}

	public void delRowsListener( String id ) {
		this.rowsEventListeners.remove(id);
	}
}
