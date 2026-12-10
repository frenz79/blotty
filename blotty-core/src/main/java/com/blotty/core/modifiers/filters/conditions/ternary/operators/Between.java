package com.blotty.core.modifiers.filters.conditions.ternary.operators;

import java.math.RoundingMode;

import com.blotty.core.columns.ColumnStatistics;
import com.blotty.core.modifiers.filters.conditions.ternary.ITernaryOperator;
import com.blotty.core.types.IGenericField;

public class Between extends ITernaryOperator {

	@Override
	public PredicateEstimate ternaryPreCheck(ColumnStatistics stats, IGenericField<?> low, IGenericField<?> high ) {		
		if (stats==null || low.isNull() || !low.isNumeric() || high.isNull() || !high.isNumeric()) return PredicateEstimate.cannotEvaluate();
		
		if (!stats.isDirtyMax() && low.compareGeneric(stats.getMaxValue())>0) {
			return PredicateEstimate.alwaysFalse();
		}
		if (!stats.isDirtyMin() && high.compareGeneric(stats.getMinValue())<0) {
			return PredicateEstimate.alwaysFalse();
		}
		double ratio = high.asBigDecimal().subtract(low.asBigDecimal()).divide(
			stats.getMaxValue().asBigDecimal().subtract(stats.getMinValue().asBigDecimal()), RoundingMode.HALF_UP
		).doubleValue();		
		return PredicateEstimate.passed(ratio);
	}

	@Override
	public ITernaryOperator invert() {
		return this;
	}

	@Override
	public boolean apply(IGenericField<?> base, IGenericField<?> low, IGenericField<?> high) {
		return base.compareGeneric(low)>=0 && base.compareGeneric(high)<=0;
	}
}
