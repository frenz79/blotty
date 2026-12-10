/*
 * Copyright 2026 Francesco Bianchi
 *
 * Licensed under the Apache License, Version 2.0.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package com.blotty.core.modifiers.filters.conditions.unary;

import com.blotty.core.columns.ColumnStatistics;
import com.blotty.core.modifiers.filters.conditions.IFilterOperator;
import com.blotty.core.types.IGenericField;

public abstract class IUnaryOperator implements IFilterOperator {

	public abstract PredicateEstimate unaryPreCheck(ColumnStatistics stats);
	
	@Override
	public String toString() {
		return this.getClass().getSimpleName();
	}
	
	public abstract boolean apply(IGenericField<?> f);

	// Just used in query planner to be transparent against null v values
	public PredicateEstimate preCheck(ColumnStatistics stats) {
		return unaryPreCheck(stats);
	}
	
	@Override
	public PredicateEstimate preCheck(ColumnStatistics stats, IGenericField<?>... v ) {
		if (v.length>0) {
			throw new IllegalArgumentException("Invalid values number, they must be 0");
		}
		return unaryPreCheck(stats);
	}	
}
