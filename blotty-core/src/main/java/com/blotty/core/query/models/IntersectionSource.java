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
import com.blotty.core.modifiers.filters.conditions.IFilterCondition;
import com.blotty.core.rows.Row;

public final class IntersectionSource extends BinarySource {

	public IntersectionSource(QuerySource left, QuerySource right) {
		super(left, right, Math.min(left.estimatedCardinality(), right.estimatedCardinality()));
	}

	/**
	 * intersection 
	 * @throws FilterExpressionException 
	 * @throws RowsModelException 
	 **/
	@Override
	public void apply(IConsumer<Row> consumer) throws RowsModelException, FilterExpressionException {
		if (getLeft() instanceof EmptySource || getRight() instanceof EmptySource ) {
			return;
		}
		
		double lCost = getLeft().estimatedCost();
		double rCost = getRight().estimatedCost();
		
		// Choose as first the smaller one
		QuerySource first = getLeft();
		QuerySource second = getRight();
		double firstCost = lCost;
		
		if (rCost<lCost) {
			first = getRight();
			second = getLeft();
			firstCost = rCost;
		}
		
		// If the second one is a FullScan or PartialSource, just check the second condition
		// over the first source
		if (isPartialOrFullScan(second)) {
			IFilterCondition cond = (second instanceof FullScanSource fss)
					? fss.getCondition()
					: ((PartialSource) second).getCondition();
			first.apply(item -> {
				if (cond == null || cond.apply(item)) {
					return consumer.stream(item);
				}
				return true;
			});
			return;
		}
		if (isPartialOrFullScan(first)) {
			IFilterCondition cond = (first instanceof FullScanSource fss)
					? fss.getCondition()
					: ((PartialSource) first).getCondition();
			second.apply(item -> {
				if (cond == null || cond.apply(item)) {
					return consumer.stream(item);
				}
				return true;
			});
			return;
		}
		
		// Calculate real intersection
		int initCap = BlottyMath.clamp(getLeft().estimatedCardinality()+getRight().estimatedCardinality(), 16, 8192);
		Set<Row> firstRows = new HashSet<>(initCap);
		
		first.apply(new IConsumer<>() {
			@Override
			public boolean stream(Row item) throws RowsModelException, FilterExpressionException {
				firstRows.add(item);
				return true;
			}
		});
		
		second.apply(new IConsumer<>() {
			@Override
			public boolean stream(Row item) throws RowsModelException, FilterExpressionException {
				if (firstRows.contains(item)) {
					return consumer.stream(item);
				}
				return true;
			}
		});		
	}

	@Override
	protected String operationName() {
	    return "INTERSECTION";
	}

	@Override
	public double estimatedCost() {
		int minCardinality = Math.min(getLeft().estimatedCardinality(), getRight().estimatedCardinality());
		
		if (getLeft() instanceof IndexSource && getRight() instanceof IndexSource) {
			double materializationCost = minCardinality * DEFAULT_OUT_COST;
			return getLeft().estimatedCost() + getRight().estimatedCost() + materializationCost;
		}		
		if (isPartialOrFullScan(getLeft())) {
			return getRight().estimatedCost() + getRight().estimatedCardinality() * DEFAULT_PREDICATE_COST;
		}		
		if (isPartialOrFullScan(getRight())) {
			return getLeft().estimatedCost() + getLeft().estimatedCardinality() * DEFAULT_PREDICATE_COST;
		}
		// Default
		return getRight().estimatedCost() + getLeft().estimatedCost()
			 + minCardinality * DEFAULT_OUT_COST;
	}
		
	private boolean isPartialOrFullScan(QuerySource s) {
		return s instanceof PartialSource || s instanceof FullScanSource;
	}
}
