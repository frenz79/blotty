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
import com.blotty.core.modifiers.filters.conditions.IFilterOperator.PredicateEstimate;
import com.blotty.core.modifiers.filters.conditions.binary.IBinaryOperator;
import com.blotty.core.types.IGenericField;

public class Equal extends IBinaryOperator {

	private static final Equal SINGLETON_INSTANCE = new Equal();
	
	public static Equal build() {
		return SINGLETON_INSTANCE;
	}
	
	@Override
	public boolean apply(IGenericField<?> f1, IGenericField<?> f2) {
		if (f1.isNull() || f2.isNull()) {
			return false;
		}
		return f1.equals(f2);
	}
	
	@Override
	public PredicateEstimate binaryPreCheck(ColumnStatistics stats,IGenericField<?> v) {
		if (stats==null || v.isNull()) return PredicateEstimate.cannotEvaluate();
		if (stats.getNotNullValues()==0) return PredicateEstimate.alwaysFalse();
		
		if (v.isNumeric()) {
			if (!stats.isDirtyMin() && v.compareGeneric(stats.getMinValue())<0) {
				return PredicateEstimate.alwaysFalse();
			}
			if (!stats.isDirtyMax() && v.compareGeneric(stats.getMaxValue())>0) {
				return PredicateEstimate.alwaysFalse();
			}
			return PredicateEstimate.passed(1.0-stats.getUniformityScore());
		}
		
		return PredicateEstimate.passed(
			stats.getNotNullRatio()*stats.getBucketOccupancy());
	}

	@Override
	public IBinaryOperator invert() {
		return this;
	}

	@Override
	public IFilterOperator negate() {
		return NotEqual.build();
	}
}
