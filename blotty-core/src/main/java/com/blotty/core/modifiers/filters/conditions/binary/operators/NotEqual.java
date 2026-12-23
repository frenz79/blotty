/*
 * Copyright 2026 Francesco Bianchi
 *
 * Licensed under the Apache License, Version 2.0.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package com.blotty.core.modifiers.filters.conditions.binary.operators;

import com.blotty.core.columns.ColumnStatistics;
import com.blotty.core.modifiers.filters.conditions.IFilterOperator;
import com.blotty.core.modifiers.filters.conditions.binary.IBinaryOperator;
import com.blotty.core.types.IGenericField;

public class NotEqual extends IBinaryOperator {

	private static final NotEqual SINGLETON_INSTANCE = new NotEqual();
	
	public static NotEqual build() {
		return SINGLETON_INSTANCE;
	}
	
	@Override
	public boolean apply(IGenericField<?> f1, IGenericField<?> f2) {
		if (f1.isNull() || f2.isNull()) {
			return false;
		}
		return !f1.equals(f2);
	}

	@Override
	public PredicateEstimate binaryPreCheck(ColumnStatistics stats,IGenericField<?> v) {
		if (stats==null) return PredicateEstimate.cannotEvaluate();
		if (stats.getNotNullValues()==0) return PredicateEstimate.alwaysFalse();
		
		return PredicateEstimate.passed(stats.getNotNullRatio());
	}
	
	@Override
	public IBinaryOperator invert() {
		return this;
	}

	@Override
	public IFilterOperator negate() {
		return Equal.build();
	}
}
