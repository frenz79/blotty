/*
 * SPDX-License-Identifier: Apache-2.0
 * Copyright (c) 2026 Francesco Bianchi
 */
package com.blotty.core.query.models;

import java.util.List;

import com.blotty.core.commons.IConsumer;
import com.blotty.core.commons.exceptions.FilterExpressionException;
import com.blotty.core.commons.exceptions.RowsModelException;
import com.blotty.core.indexes.AbstractIndex;
import com.blotty.core.modifiers.filters.conditions.IFilterCondition;
import com.blotty.core.rows.Row;

public class IndexSource extends QuerySource {

	private final AbstractIndex<?> index;
	private final IFilterCondition condition;
	
	public IndexSource(AbstractIndex<?> index, IFilterCondition condition) {
		super(index.estimatedCardinality(condition));
		this.index = index;
		this.condition = condition;
	}

	public AbstractIndex<?> getIndex() {
		return index;
	}

	public IFilterCondition getCondition() {
		return condition;
	}

	@Override
	public void apply(IConsumer<Row> consumer) throws RowsModelException, FilterExpressionException {
		index.stream(condition, consumer);
	}

	@Override
	public ExplainNode explain() {	
	    return new ExplainNode(	
	        "INDEX",	
	        "index="
	            + index.getName()
	            + ", condition=" + condition,
	        estimatedCardinality(),
	        List.of()
	    );
	}
	
	@Override
	public double estimatedCost() {
		return DEFAULT_INDEX_LOOKUP_COST 
			+ estimatedCardinality() * DEFAULT_OUT_COST;
	}
}
