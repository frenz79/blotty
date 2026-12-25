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
		super(left, right, (int)BlottyMath.clamp((long)left.estimatedCardinality() + right.estimatedCardinality(), 0L, (long)Integer.MAX_VALUE));
	}

	@Override
	public void apply(IConsumer<Row> consumer) throws RowsModelException, FilterExpressionException {
		if ( getLeft() instanceof EmptySource) {
			dedup(getRight(), consumer);
			return;
		}
		if ( getRight() instanceof EmptySource ) {
			dedup(getLeft(), consumer);
			return;
		}
		
		int lCardinality = getLeft().estimatedCardinality();
		int rCardinality = getRight().estimatedCardinality();
		int initSize = lCardinality + rCardinality;
		
		// Row hashcode depends from key that is immutable
		Set<Row> unionSet = new HashSet<>(BlottyMath.clamp(initSize, 1024, 32000));
		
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
			if (!consumer.stream(r)) {
				break;
			}
		}
	}

	@Override
	protected String operationName() {
	    return "UNION";
	}

	@Override
	public double estimatedCost() {
		return getLeft().estimatedCost() + getRight().estimatedCost()
			+ getLeft().estimatedCardinality()
			+ getRight().estimatedCardinality()
			+ estimatedCardinality() * DEFAULT_OUT_COST;
	}
}
