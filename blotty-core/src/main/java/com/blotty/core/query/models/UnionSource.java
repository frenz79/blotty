/*
 * Copyright 2026 Francesco Bianchi
 *
 * Licensed under the Apache License, Version 2.0.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package com.blotty.core.query.models;

import java.util.HashSet;
import java.util.Set;

import com.blotty.core.commons.IConsumer;
import com.blotty.core.commons.exceptions.FilterExpressionException;
import com.blotty.core.commons.exceptions.RowsModelException;
import com.blotty.core.rows.Row;

public final class UnionSource extends BinarySource {

	public UnionSource(QuerySource left, QuerySource right) {
		super(left, right, left.estimatedCardinality() + right.estimatedCardinality());
	}

	@Override
	public void apply(IConsumer<Row> consumer) throws RowsModelException, FilterExpressionException {
		int lCardinality = getLeft().estimatedCardinality();
		int rCardinality = getRight().estimatedCardinality();
		
		// Edge cases
		if (lCardinality==0 && rCardinality==0) {
			// Nothing to do..all sides are empty!
			return;
		}
		if (lCardinality==0 || rCardinality==0) {
			IConsumer<Row> tmpConsumer = new IConsumer<Row>() {
				@Override
				public boolean stream(Row item) throws RowsModelException, FilterExpressionException {
					consumer.stream(item);
					return true;
				}
			};
			
			if (lCardinality==0) {
				getRight().apply( tmpConsumer );
				return;
			}
			getLeft().apply( tmpConsumer );
			return;
		}
		
		int initSize = lCardinality;
		if (initSize==Integer.MAX_VALUE || initSize<0) {
			initSize = 0;
		}
		initSize += rCardinality;
		if (initSize==Integer.MAX_VALUE || initSize<0) {
			initSize = 0;
		}			
		Set<Row> unionSet = new HashSet<>(lCardinality+rCardinality);
		
		IConsumer<Row> tmpConsumer = new IConsumer<Row>() {
			@Override
			public boolean stream(Row item) throws RowsModelException, FilterExpressionException {
				unionSet.add(item);
				return true;
			}
		};
		getLeft().apply( tmpConsumer );
		getRight().apply( tmpConsumer );
		
		for ( Row r : unionSet) {
			consumer.stream(r);
		}
	}

	@Override
	protected String operationName() {
	    return "UNION";
	}
}
