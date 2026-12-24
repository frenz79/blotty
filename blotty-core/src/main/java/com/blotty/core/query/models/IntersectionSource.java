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
		
		// Choose as first the smaller one
		QuerySource first = getLeft();
		QuerySource second = getRight();
		
		double lCost = first.estimatedCost();
		double rCost = second.estimatedCost();
		
		if (isPartialOrFullScan(first)
		        && isPartialOrFullScan(second)) {
		
		    lCost += first.estimatedCardinality()
		        * DEFAULT_PREDICATE_COST;
		
		    rCost += second.estimatedCardinality()
		        * DEFAULT_PREDICATE_COST;
		}
		
		if (rCost < lCost) {
		    QuerySource tmp = first;
		    first = second;
		    second = tmp;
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
		int initCap = BlottyMath.clamp(
		    first.estimatedCardinality(),
		    16,
		    8192
		);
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
				if (firstRows.remove(item)) {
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
	    QuerySource left = getLeft();
	    QuerySource right = getRight();

		if (left instanceof EmptySource || right instanceof EmptySource) {
    		return 0.0;
		}
		
	    boolean leftFilterable = isPartialOrFullScan(left);
	    boolean rightFilterable = isPartialOrFullScan(right);
	
	    if (leftFilterable && rightFilterable) {
	        double leftCost = left.estimatedCost() + left.estimatedCardinality() * DEFAULT_PREDICATE_COST;
	        double rightCost = right.estimatedCost() + right.estimatedCardinality() * DEFAULT_PREDICATE_COST;
	        return Math.min(leftCost, rightCost);
	    }	
	    if (leftFilterable) {
	        return right.estimatedCost() + right.estimatedCardinality() * DEFAULT_PREDICATE_COST;
	    }	
	    if (rightFilterable) {
	        return left.estimatedCost() + left.estimatedCardinality() * DEFAULT_PREDICATE_COST;
	    }
	
	    return left.estimatedCost() + right.estimatedCost()
	        + Math.min(
	            left.estimatedCardinality(),
	            right.estimatedCardinality()
	        ) * DEFAULT_OUT_COST;
	}
		
	private boolean isPartialOrFullScan(QuerySource s) {
		return s instanceof PartialSource || s instanceof FullScanSource;
	}
}
