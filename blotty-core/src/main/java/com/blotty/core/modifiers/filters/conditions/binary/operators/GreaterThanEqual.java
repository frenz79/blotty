/*
 * Copyright 2026 Francesco Bianchi
 *
 * Licensed under the Apache License, Version 2.0.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package com.blotty.core.modifiers.filters.conditions.binary.operators;

import java.math.BigDecimal;
import java.math.RoundingMode;

import com.blotty.core.columns.ColumnStatistics;
import com.blotty.core.modifiers.filters.conditions.IFilterOperator;
import com.blotty.core.modifiers.filters.conditions.binary.IBinaryOperator;
import com.blotty.core.types.IGenericField;

public class GreaterThanEqual extends IBinaryOperator {

	private static final GreaterThanEqual SINGLETON_INSTANCE = new GreaterThanEqual();
	
	public static GreaterThanEqual build() {
		return SINGLETON_INSTANCE;
	}
	
	@Override
	public boolean apply(IGenericField<?> f1, IGenericField<?> f2) {
		if (f1.isNull() || f2.isNull()) {
			return false;
		}
		return f1.compareGeneric(f2)>=0;
	}
	
	@Override
	public PredicateEstimate binaryPreCheck(ColumnStatistics stats,IGenericField<?> v) {
		if (stats==null || v.isNull() || !v.isNumeric()) return PredicateEstimate.cannotEvaluate();
		if (!stats.isDirtyMax() && v.compareGeneric(stats.getMaxValue())>0) {
			return PredicateEstimate.alwaysFalse();
		}
		if (!stats.isDirtyMin() && v.compareGeneric(stats.getMinValue())<=0) {
			return PredicateEstimate.alwaysTrue();
		}
		double ratio = 1.0;
		if (!stats.isDirtyMin() && !stats.isDirtyMax()) {
			BigDecimal bdMaxStats = stats.getMaxValue().asBigDecimal();
			BigDecimal bdMinStats = stats.getMinValue().asBigDecimal();
			BigDecimal span = bdMaxStats.subtract(bdMinStats);
			if (span.signum()>0) {
				// Avoid NPE
				ratio = bdMaxStats.subtract(v.asBigDecimal())
					.divide(span, 6, RoundingMode.HALF_UP)
					.doubleValue();
			}
		}
		return PredicateEstimate.passed(ratio);
	}
	

	@Override
	public IBinaryOperator invert() {
		return LesserThanEqual.build();
	}

	@Override
	public IFilterOperator negate() {
		return LesserThan.build();
	}
}
