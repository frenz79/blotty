/*
 * Copyright 2026 Francesco Bianchi
 *
 * Licensed under the Apache License, Version 2.0.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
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
}
