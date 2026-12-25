/*
 * SPDX-License-Identifier: Apache-2.0
 * Copyright (c) 2026 Francesco Bianchi
 */
package com.blotty.core.query.models;

import java.util.HashSet;
import java.util.Set;

import com.blotty.core.commons.IConsumer;
import com.blotty.core.commons.exceptions.FilterExpressionException;
import com.blotty.core.commons.exceptions.RowsModelException;
import com.blotty.core.modifiers.filters.conditions.IFilterCondition;
import com.blotty.core.rows.Row;

public abstract class QuerySource {

	public static final double DEFAULT_SCAN_COST = 1.0;
	public static final double DEFAULT_PREDICATE_COST = 1.0;
	public static final double DEFAULT_OUT_COST = 1.0;
	public static final double DEFAULT_INDEX_LOOKUP_COST = 2.0;
	
	private final int estimatedCardinality;
	
	public QuerySource(int estimatedCardinality) {
		this.estimatedCardinality = estimatedCardinality;
	}
	
	public QuerySource() {
		this(Integer.MAX_VALUE);
	}
	
	public int estimatedCardinality() {
		return estimatedCardinality;
	}
	
	/**
	 * Rough estimation based on estimated cardinality
	 * summed with predicate application cost considering
	 * the global model size 
	 */
	public abstract double estimatedCost();
	
	public abstract void apply( IConsumer<Row> consumer ) throws RowsModelException, FilterExpressionException;

	public abstract ExplainNode explain();
	
	// Duplicated removal helper
	public void dedup(QuerySource source, IConsumer<Row> consumer) throws RowsModelException, FilterExpressionException {
		Set<Row> dedup = new HashSet<>(source.estimatedCardinality());
		source.apply(new IConsumer<Row>() {
			@Override
			public boolean stream(Row row) throws RowsModelException, FilterExpressionException {
				if (!dedup.contains(row)) {
					dedup.add(row);
					return consumer.stream(row);
				}
				return true;
			}			
		});
	}
	
	// Duplicated removal helper
	public void dedup(QuerySource source, IFilterCondition cond, IConsumer<Row> consumer) throws RowsModelException, FilterExpressionException {
		Set<Row> dedup = new HashSet<>(source.estimatedCardinality());
		source.apply(new IConsumer<Row>() {
			@Override
			public boolean stream(Row row) throws RowsModelException, FilterExpressionException {
				if (cond == null || cond.apply(row)) {
					if (!dedup.contains(row)) {
						dedup.add(row);
						return consumer.stream(row);
					}
				}
				return true;
			}			
		});
	}
}
