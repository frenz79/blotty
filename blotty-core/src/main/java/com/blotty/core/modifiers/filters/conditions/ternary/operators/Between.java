/*
 * Copyright 2026 Francesco Bianchi
 *
 * Licensed under the Apache License, Version 2.0.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package com.blotty.core.modifiers.filters.conditions.ternary.operators;

import java.math.BigDecimal;
import java.math.RoundingMode;

import com.blotty.core.columns.ColumnStatistics;
import com.blotty.core.commons.BlottyMath;
import com.blotty.core.modifiers.filters.conditions.IFilterOperator;
import com.blotty.core.modifiers.filters.conditions.ternary.ITernaryOperator;
import com.blotty.core.types.IGenericField;

public class Between extends ITernaryOperator {

	private static final Between SINGLETON_INSTANCE = new Between();
	
	public static Between build() {
		return SINGLETON_INSTANCE;
	}
	
	@Override
	public PredicateEstimate ternaryPreCheck(ColumnStatistics stats, IGenericField<?> low, IGenericField<?> high ) {		
		if (stats==null || low.isNull() || !low.isNumeric() || high.isNull() || !high.isNumeric()) return PredicateEstimate.cannotEvaluate();
		if (stats.getNotNullValues()==0) return PredicateEstimate.alwaysFalse();
		
		if (low.compareGeneric(high)>0) {
			return PredicateEstimate.alwaysFalse();
		}
		if (!stats.isDirtyMax() && low.compareGeneric(stats.getMaxValue())>0) {
			return PredicateEstimate.alwaysFalse();
		}
		if (!stats.isDirtyMin() && high.compareGeneric(stats.getMinValue())<0) {
			return PredicateEstimate.alwaysFalse();
		}
		
		if (!stats.isDirtyMin() && !stats.isDirtyMax()) {
			return PredicateEstimate.cannotEvaluate();
		}
		
		if (!stats.isDirtyMin() && !stats.isDirtyMax() 
			&& low.compareGeneric(stats.getMinValue())<=0
			&& high.compareGeneric(stats.getMaxValue())>=0
			&& stats.getNullValues() == 0) {
			return stats.getNullValues()==0
					?PredicateEstimate.alwaysTrue()
					:PredicateEstimate.passed(stats.getNotNullRatio());
		}
		
		BigDecimal min = stats.getMinValue().asBigDecimal();
		BigDecimal max = stats.getMaxValue().asBigDecimal();
		BigDecimal range = max.subtract(min);
		
		if (range.signum() == 0) {
			return PredicateEstimate.cannotEvaluate();
		}

		BigDecimal effetctiveLow = low.asBigDecimal().max(min);
		BigDecimal effetctiveHigh = high.asBigDecimal().min(max);
		
		double ratio = effetctiveHigh
				.subtract(effetctiveLow)
				.divide(range, 8, RoundingMode.HALF_UP
				).doubleValue();
	
		return PredicateEstimate.passed(
			BlottyMath.clamp(ratio, 0.0, 1.0)*stats.getNotNullRatio());
	}

	@Override
	public boolean apply(IGenericField<?> base, IGenericField<?> low, IGenericField<?> high) {
		if (base.isNull() || low.isNull() || high.isNull()) {
			return false;
		}
		return base.compareGeneric(low)>=0 && base.compareGeneric(high)<=0;
	}

	@Override
	public ITernaryOperator invert() {
		return null;
	}

	@Override
	public IFilterOperator negate() {
		return NotBetween.build();
	}
}
