/*
 * Copyright 2026 Francesco Bianchi
 *
 * Licensed under the Apache License, Version 2.0.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package com.blotty.core.modifiers.filters.conditions.binary;

import com.blotty.core.columns.ColumnStatistics;
import com.blotty.core.modifiers.filters.conditions.IFilterOperator;
import com.blotty.core.types.IGenericField;

public abstract class IBinaryOperator implements IFilterOperator {

	public abstract PredicateEstimate binaryPreCheck(ColumnStatistics stats, IGenericField<?> v );

	@Override
	public String toString() {
		return this.getClass().getSimpleName();
	}
	
	public abstract IBinaryOperator invert();
	
	public abstract boolean apply(IGenericField<?> f1, IGenericField<?> f2);

	@Override
	public PredicateEstimate preCheck(ColumnStatistics stats, IGenericField<?>... v ) {
		if (v.length!=1) {
			throw new IllegalArgumentException("Invalid values number, they must be 1");
		}
		return binaryPreCheck(stats, v[0]);
	}
	
}
