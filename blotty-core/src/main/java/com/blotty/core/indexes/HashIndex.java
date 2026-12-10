/*
 * Copyright 2026 Francesco Bianchi
 *
 * Licensed under the Apache License, Version 2.0.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package com.blotty.core.indexes;

import java.util.HashMap;
import java.util.Map;

import com.blotty.core.columns.Column;
import com.blotty.core.commons.IConsumer;
import com.blotty.core.commons.exceptions.FilterExpressionException;
import com.blotty.core.commons.exceptions.RowsModelException;
import com.blotty.core.modifiers.filters.conditions.IFilterCondition;
import com.blotty.core.modifiers.filters.conditions.binary.BinaryCondition;
import com.blotty.core.modifiers.filters.conditions.binary.operators.Equal;
import com.blotty.core.rows.Row;
import com.blotty.core.types.IGenericField;

public class HashIndex extends AbstractIndex<HashIndexStatistics> {

	private final Map<IGenericField<?>,Map<Object,Row>> index = new HashMap<>();
	public static String INDEX_NAME = "HASH_INDEX";
	
	public HashIndex( Column column ) {
		super(column, new HashIndexStatistics());
	}
	
	@Override
	public String getName() {
		return INDEX_NAME;
	}
	
	@Override
	public int estimatedCardinality(IFilterCondition c) {
		IGenericField<?> key = getKey((BinaryCondition)c);
		Map<Object,Row> rows = index.get(key);
		return rows==null?0:rows.size();
	}
	
	@Override
	public void stream(IFilterCondition c, IConsumer<Row> iConsumer) throws RowsModelException, FilterExpressionException {
		rLock.lock();
		try {
			IGenericField<?> key = getKey((BinaryCondition)c);
			Map<Object,Row> rows = index.get(key);
			if (rows!=null && !rows.isEmpty()){
				for ( Row r : rows.values() ) {
					if (!iConsumer.stream(r)) {
						return;
					}
				}
			}
		} finally {
			rLock.unlock();
		}
	}

	@Override
	public boolean supports(IFilterCondition c) {
		if (!(c instanceof BinaryCondition bc)) {
			return false;
		}
		if (!(bc.getOperator() instanceof Equal)) {
			return false;
		}
		if (bc.getLeft().isColumn() && bc.getRight().isConst()) {
			return bc.getLeft().getColumn().equals(getColumn());
		}
		if (bc.getRight().isColumn() && bc.getLeft().isConst()) {
			return bc.getRight().getColumn().equals(getColumn());
		}
		return false;
	}

	private Object rowKey(Row r) {
		IGenericField<?> pk = getRowKey(r);
		return pk != null ? pk : r;
	}

	@Override
	protected void _insert(IGenericField<?> key, Row r) {
		index.computeIfAbsent(
		        key,
		        k -> new HashMap<>())
		     .put(rowKey(r), r);
		// Update stats
		getStatistics().setDistinctValues(index.size());
	}

	@Override
	protected void _delete(IGenericField<?> key, Row r) {
		Map<Object,Row> rows = index.get(key);
		if (rows==null || rows.isEmpty()) {
			index.remove(key);
			return;
		}
		rows.remove(rowKey(r));
		if (rows.isEmpty()) {
			index.remove(key);
		}
		// Update stats
		getStatistics().setDistinctValues(index.size());
	}
}
