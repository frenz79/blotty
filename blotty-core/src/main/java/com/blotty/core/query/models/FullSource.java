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
import com.blotty.core.rows.Row;

public class FullSource extends QuerySource {

	private final AbstractDataModel dataModel;
	
	public FullSource( AbstractDataModel dataModel) {
		super(dataModel.getRowsCount());
		this.dataModel = dataModel;
	}

	@Override
	public void apply(IConsumer<Row> consumer) throws RowsModelException, FilterExpressionException {
		dataModel.stream(
			row -> {
				return consumer.stream(row);
			}				
		);
	}

	public AbstractDataModel getDataModel() {
		return dataModel;
	}

	@Override
	public ExplainNode explain() {
	    return new ExplainNode(
	        "ALL_ROWS",
	        "",
	        estimatedCardinality(),
	        List.of()
	    );
	}
	
	@Override
	public double estimatedCost() {
		int totalRows = dataModel.getRowsCount();
		return totalRows * (DEFAULT_SCAN_COST)
			+ estimatedCardinality() * DEFAULT_OUT_COST;
	}
}
