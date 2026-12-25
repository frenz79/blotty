/*
 * SPDX-License-Identifier: Apache-2.0
 * Copyright (c) 2026 Francesco Bianchi
 */
package com.blotty.core.query.models;

import java.util.List;

import com.blotty.core.AbstractDataModel;
import com.blotty.core.commons.IConsumer;
import com.blotty.core.commons.exceptions.FilterExpressionException;
import com.blotty.core.commons.exceptions.RowsModelException;
import com.blotty.core.modifiers.filters.conditions.IFilterCondition;
import com.blotty.core.rows.Row;

public class PartialSource extends QuerySource {

	private final IFilterCondition condition;
	private final AbstractDataModel dataModel;
		
	public PartialSource( IFilterCondition condition, AbstractDataModel dataModel, int estimatedSize ) {
		super(estimatedSize);
		this.condition = condition;
		this.dataModel = dataModel;
	}

	public IFilterCondition getCondition() {
		return condition;
	}

	@Override
	public void apply(IConsumer<Row> consumer) throws RowsModelException, FilterExpressionException {
		dataModel.stream(
			row -> {
				if (condition == null || condition.apply(row)) {
					return consumer.stream(row);
				}
				return true;
			}				
		);
	}

	public AbstractDataModel getDataModel() {
		return dataModel;
	}

	@Override
	public ExplainNode explain() {
	    return new ExplainNode(
	        "PARTIAL",
	        String.valueOf(condition),
	        estimatedCardinality(),
	        List.of()
	    );
	}
	
	@Override
	public double estimatedCost() {
		int totalRows = dataModel.getRowsCount();
		return totalRows * (DEFAULT_SCAN_COST + DEFAULT_PREDICATE_COST)
			+ estimatedCardinality() * DEFAULT_OUT_COST;
	}
}
