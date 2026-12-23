/*
 * SPDX-License-Identifier: Apache-2.0
 * Copyright (c) 2026 Francesco Bianchi
 */
package com.blotty.core.modifiers.filters.conditions.ternary;

import com.blotty.core.columns.ColumnStatistics;
import com.blotty.core.modifiers.filters.conditions.IFilterOperator;
import com.blotty.core.types.IGenericField;

public abstract class ITernaryOperator implements IFilterOperator {

	public abstract PredicateEstimate ternaryPreCheck(ColumnStatistics stats, IGenericField<?> low, IGenericField<?> high );
	
	@Override
	public String toString() {
		return this.getClass().getSimpleName();
	}
	
	public abstract ITernaryOperator invert();
	
	public abstract boolean apply(IGenericField<?> base, IGenericField<?> low, IGenericField<?> high);

	@Override
	public PredicateEstimate preCheck(ColumnStatistics stats, IGenericField<?>... v ) {
		if (v.length!=2) {
			throw new IllegalArgumentException("Invalid values number, they must be 2");
		}
		return ternaryPreCheck(stats, v[0], v[1]);
	}
}
