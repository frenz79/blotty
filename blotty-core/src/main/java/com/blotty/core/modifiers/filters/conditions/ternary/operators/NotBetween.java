/*
 * Copyright 2026 Francesco Bianchi
 *
 * Licensed under the Apache License, Version 2.0.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package com.blotty.core.modifiers.filters.conditions.ternary.operators;

import com.blotty.core.columns.ColumnStatistics;
import com.blotty.core.commons.BlottyMath;
import com.blotty.core.modifiers.filters.conditions.IFilterOperator;
import com.blotty.core.modifiers.filters.conditions.ternary.ITernaryOperator;
import com.blotty.core.types.IGenericField;

public class NotBetween extends ITernaryOperator {

	private static final NotBetween SINGLETON_INSTANCE = new NotBetween();
	
	public static NotBetween build() {
		return SINGLETON_INSTANCE;
	}
	
	@Override
	public PredicateEstimate ternaryPreCheck(ColumnStatistics stats, IGenericField<?> low, IGenericField<?> high ) {		
		if (stats==null || low.isNull() || !low.isNumeric() || high.isNull() || !high.isNumeric()) return PredicateEstimate.cannotEvaluate();
		if (stats.getNotNullValues()==0) return PredicateEstimate.alwaysFalse();

		PredicateEstimate estimated = Between.build().ternaryPreCheck(stats, low, high);
		
		switch ( estimated.result() ) {
		case ALWAYS_FALSE:
			return stats.getNullValues()==0
				?PredicateEstimate.alwaysTrue()
				:PredicateEstimate.passed(stats.getNotNullRatio());
		case ALWAYS_TRUE:
			return PredicateEstimate.alwaysFalse();
		case PASSED:
			double selectivity = stats.getNotNullRatio() - estimated.selectivity();
			return PredicateEstimate.passed(BlottyMath.clamp(selectivity, 0.0, 1.0));
		case CANNOT_EVALUATE:
		default:
			return PredicateEstimate.cannotEvaluate();
		}
	}

	@Override
	public boolean apply(IGenericField<?> base, IGenericField<?> low, IGenericField<?> high) {
		if (base.isNull() || low.isNull() || high.isNull()) {
			return false;
		}
		return base.compareGeneric(low)<0 || base.compareGeneric(high)>0;
	}

	@Override
	public ITernaryOperator invert() {
		return null;
	}

	@Override
	public IFilterOperator negate() {
		return Between.build();
	}
}
