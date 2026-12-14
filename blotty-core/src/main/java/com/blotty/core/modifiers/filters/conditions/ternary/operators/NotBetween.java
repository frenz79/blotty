package com.blotty.core.modifiers.filters.conditions.ternary.operators;

import java.math.BigDecimal;
import java.math.RoundingMode;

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
		
		if (!stats.isDirtyMax() && low.compareGeneric(stats.getMaxValue())>0) {
			return PredicateEstimate.alwaysFalse();
		}
		if (!stats.isDirtyMin() && high.compareGeneric(stats.getMinValue())<0) {
			return PredicateEstimate.alwaysFalse();
		}
		
		BigDecimal range = stats.getMaxValue().asBigDecimal().subtract(stats.getMinValue().asBigDecimal());
		if (range.signum() == 0) {
			return PredicateEstimate.cannotEvaluate();
		}
		double ratio = high.asBigDecimal()
				.subtract(low.asBigDecimal())
				.divide(range, RoundingMode.HALF_UP
				).doubleValue();		
		return PredicateEstimate.passed(BlottyMath.clamp(ratio, 0.0, 1.0));
	}

	@Override
	public boolean apply(IGenericField<?> base, IGenericField<?> low, IGenericField<?> high) {
		return base.compareGeneric(low)>=0 && base.compareGeneric(high)<=0;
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
