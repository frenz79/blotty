/*
 * Copyright 2026 Francesco Bianchi
 *
 * Licensed under the Apache License, Version 2.0.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package com.blotty.core.indexes;

import java.util.List;
import java.util.NavigableMap;
import java.util.concurrent.locks.ReentrantReadWriteLock;
import java.util.concurrent.locks.ReentrantReadWriteLock.ReadLock;
import java.util.concurrent.locks.ReentrantReadWriteLock.WriteLock;

import com.blotty.core.AbstractRowsModel;
import com.blotty.core.columns.Column;
import com.blotty.core.commons.IConsumer;
import com.blotty.core.commons.exceptions.FilterExpressionException;
import com.blotty.core.commons.exceptions.RowsModelException;
import com.blotty.core.modifiers.filters.conditions.IFilterCondition;
import com.blotty.core.modifiers.filters.conditions.binary.BinaryCondition;
import com.blotty.core.modifiers.filters.conditions.collection.CollectionCondition;
import com.blotty.core.modifiers.filters.conditions.ternary.TernaryCondition;
import com.blotty.core.rows.Row;
import com.blotty.core.rows.Row.RowChange;
import com.blotty.core.types.IGenericField;

public abstract class AbstractIndex<S extends IndexStatistics> {

	private final Column column;
	private final S statistics;
	private int keyColumnId = -1;
	
	final ReadLock rLock;
	final WriteLock wlock;
	
	public abstract boolean supports( IFilterCondition c );
	public abstract void stream(IFilterCondition c, IConsumer<Row> iConsumer) throws RowsModelException, FilterExpressionException;
	protected abstract void _insert(IGenericField<?> key, Row r);
	protected abstract void _delete(IGenericField<?> key, Row r);
	public abstract int estimatedCardinality(IFilterCondition c);
	public abstract String getName();
	
	public AbstractIndex(Column column, S statistics) {
		super();
		this.column = column;
		this.statistics = statistics;
		ReentrantReadWriteLock lock = new ReentrantReadWriteLock();
		this.rLock = lock.readLock();
		this.wlock = lock.writeLock();
	}
	
	protected IGenericField<?> getKey(IFilterCondition c){
		if (c instanceof BinaryCondition bc) {
			return getKey(bc);
		}
		if (c instanceof TernaryCondition tc) {
			return getKey(tc);
		}
		if (c instanceof CollectionCondition cc) {
			return getKey(cc);
		}
		throw new IllegalArgumentException("Invalid condition index");
	}
	
	protected IGenericField<?> getKey(BinaryCondition c){
		return c.getRight().isConst() ? c.getRight().getConst() : c.getLeft().getConst();
	}
	
	protected IGenericField<?> getKey(TernaryCondition c){
		return c.getBase().getConst();
	}
	
	protected IGenericField<?> getKey(CollectionCondition c){
		return c.getBase().getConst();
	}
	
	public void build(AbstractRowsModel model) throws RowsModelException, FilterExpressionException {
		wlock.lock();
		try {
			this.keyColumnId = model.getColumnsModel().getKey().getId();
			model.stream( new IConsumer<Row>() {			
				@Override
				public boolean stream(Row r) throws RowsModelException {
					_insert(getKey(r), r);
					return true;
				}
			});
		} finally {
			wlock.unlock();
		}
	}

	public Column getColumn() {
		return column;
	}
	
	public void update(Row r, RowChange change) {
		wlock.lock();
		try {
			int colId = getColumn().getId();
			
			if ( change.isModified(colId) ) {
				IGenericField<?> newK = r.getFields()[colId];
				IGenericField<?> oldK = change.oldValues().get(change.resolveId(colId));
				
				if (oldK.equals(newK)) {
					// Should not happen!
					return;
				}
				_delete( oldK, r );
				_insert( newK, r );
			}			
		} finally {
			wlock.unlock();
		}
	}
	
	public void delete(Row r) {
		wlock.lock();
		try {			
			_delete( getKey(r), r );
		} finally {
			wlock.unlock();
		}
	}	
	
	public void insert(Row r) {
		wlock.lock();
		try {			
			_insert( getKey(r), r );
		} finally {
			wlock.unlock();
		}
	}
	
	void stream( List<Row> rows, IConsumer<Row> iConsumer ) throws RowsModelException, FilterExpressionException {
		if (rows!=null) {
			for ( Row r : rows ) {
				if (!iConsumer.stream(r)) {
					return;
				}
			}
		}
	}
	
	void stream( NavigableMap<IGenericField<?>, List<Row>> navMap, IConsumer<Row> iConsumer ) throws RowsModelException, FilterExpressionException {
		if (navMap==null) return;
		for ( List<Row> v : navMap.values() ) {
			if (v!=null) {
				for ( Row r : v ) {
					if (!iConsumer.stream(r)) {
						return;
					}
				}
			}
		}
	}
	
	private IGenericField<?> getKey(Row r) {
		return r.getFields()[getColumn().getId()];
	}
	protected IGenericField<?> getRowKey(Row r) {
		return keyColumnId >= 0 ? r.getFields()[keyColumnId] : null;
	}
	public S getStatistics() {
		return statistics;
	}
}
