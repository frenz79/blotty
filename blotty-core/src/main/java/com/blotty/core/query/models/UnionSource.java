/*
 * SPDX-License-Identifier: Apache-2.0
 * Copyright (c) 2026 Francesco Bianchi
 */
package com.blotty.core.query.models;

import java.util.HashSet;
import java.util.Set;

import com.blotty.core.commons.BlottyMath;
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
		if ( getLeft() instanceof EmptySource) {
			getRight().apply(consumer);
			return;
		}
		if ( getRight() instanceof EmptySource ) {
			getLeft().apply(consumer);
			return;
		}
		
		int lCardinality = getLeft().estimatedCardinality();
		int rCardinality = getRight().estimatedCardinality();
		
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
		
		// Row hashcode depends from key that is immutable
		Set<Row> unionSet = new HashSet<>(BlottyMath.clamp(initSize, 1024, 8192));
		
		IConsumer<Row> tmpConsumer = new IConsumer<Row>() {
			@Override
			public boolean stream(Row item) throws RowsModelException, FilterExpressionException {
				if (!unionSet.add(item)) {
					return false;
				}
				return true;
			}
		};
		getLeft().apply( tmpConsumer );
		getRight().apply( tmpConsumer );
		
		for ( Row r : unionSet) {
			if (!consumer.stream(r)) {
				break;
			}
		}
	}

	@Override
	protected String operationName() {
	    return "UNION";
	}
}
