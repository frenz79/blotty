package com.blotty.core.modifiers.filters.conditions.ternary.operators;

import com.blotty.core.columns.ColumnStatistics;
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
		PredicateEstimate estimated = Between.build().ternaryPreCheck(stats, low, high);
		
		switch ( estimated.result() ) {
		case ALWAYS_FALSE:
			return PredicateEstimate.alwaysTrue();
		case ALWAYS_TRUE:
			return PredicateEstimate.alwaysFalse();
		case CANNOT_EVALUATE:
			return PredicateEstimate.cannotEvaluate();
		case PASSED:
			return PredicateEstimate.passed(1.0-estimated.selectivity());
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
