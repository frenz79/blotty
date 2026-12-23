/*
 * Copyright 2026 Francesco Bianchi
 *
 * Licensed under the Apache License, Version 2.0.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package com.blotty.core.modifiers.filters.conditions.collection;

import com.blotty.core.columns.ColumnStatistics;
import com.blotty.core.modifiers.filters.conditions.IFilterOperator;
import com.blotty.core.rows.Row;
import com.blotty.core.types.IGenericField;

public abstract class ICollectionOperator implements IFilterOperator {

	public abstract PredicateEstimate collectionPreCheck(ColumnStatistics stats, IGenericField<?> ... v );
	
	@Override
	public String toString() {
		return this.getClass().getSimpleName();
	}
	
	public abstract ICollectionOperator invert();
	
	public abstract boolean apply(IGenericField<?> base, Row row, int[] colsIds);

	@Override
	public PredicateEstimate preCheck(ColumnStatistics stats, IGenericField<?>... v ) {
		if (v.length==0) {
			throw new IllegalArgumentException("Invalid values number, there must be at least one");
		}
		return collectionPreCheck(stats, v);
	}
}
