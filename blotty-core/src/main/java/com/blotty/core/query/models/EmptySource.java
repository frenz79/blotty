/*
 * SPDX-License-Identifier: Apache-2.0
 * Copyright (c) 2026 Francesco Bianchi
 */
package com.blotty.core.query.models;

import java.util.List;

import com.blotty.core.commons.IConsumer;
import com.blotty.core.commons.exceptions.FilterExpressionException;
import com.blotty.core.commons.exceptions.RowsModelException;
import com.blotty.core.rows.Row;

public class EmptySource extends QuerySource  {

	private static final EmptySource SINGLETON_INSTANCE = new EmptySource();
	
	public static EmptySource build() {
		return SINGLETON_INSTANCE;
	}
	
	public EmptySource() {
		super(0);
	}
	
	@Override
	public void apply(IConsumer<Row> consumer) throws RowsModelException, FilterExpressionException {
		return;
	}

	@Override
	public ExplainNode explain() {
	    return new ExplainNode(
	        "EMPTY",
	        "",
	        0,
	        List.of()
	    );
	}

	@Override
	public double estimatedCost() {
		return 0.0;
	}
}
