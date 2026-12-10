package com.blotty.core.modifiers.filters.conditions.ternary.operators;

import java.math.BigDecimal;
import java.math.RoundingMode;

import com.blotty.core.columns.ColumnStatistics;
import com.blotty.core.modifiers.filters.conditions.ternary.ITernaryOperator;
import com.blotty.core.types.IGenericField;

public class Between extends ITernaryOperator {

	@Override
	public PredicateEstimate preCheck(IGenericField<?> v, ColumnStatistics stats) {
		if (stats==null || v.isNull() || !v.isNumeric()) return PredicateEstimate.cannotEvaluate();
		
		if (!stats.isDirtyMax() && v.compareGeneric(stats.getMaxValue())>=0) {
			return PredicateEstimate.alwaysFalse();
		}
		if (!stats.isDirtyMin() && v.compareGeneric(stats.getMinValue())<0) {
			return PredicateEstimate.alwaysFalse();
		}
		double ratio = 1.0;
		if (!stats.isDirtyMin() && !stats.isDirtyMax()) {
			BigDecimal bdMaxStats = stats.getMaxValue().asBigDecimal();
			BigDecimal bdMinStats = stats.getMinValue().asBigDecimal();
			ratio = bdMaxStats.subtract(v.asBigDecimal())
				.divide(bdMaxStats.subtract(bdMinStats), RoundingMode.HALF_UP)
				.doubleValue();
		}
		return PredicateEstimate.passed(ratio);
	}

	@Override
	public ITernaryOperator invert() {
		return this;
	}

	@Override
	public boolean apply(IGenericField<?> base, IGenericField<?> low, IGenericField<?> high) {
		return base.compareGeneric(low)>=0 && low.compareGeneric(high)<=0;
	}
}
