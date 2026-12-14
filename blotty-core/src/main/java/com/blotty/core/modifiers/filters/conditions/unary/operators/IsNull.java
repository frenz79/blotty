/*
 * Copyright 2026 Francesco Bianchi
 *
 * Licensed under the Apache License, Version 2.0.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package com.blotty.core.modifiers.filters.conditions.unary.operators;

import com.blotty.core.columns.ColumnStatistics;
import com.blotty.core.modifiers.filters.conditions.IFilterOperator;
import com.blotty.core.modifiers.filters.conditions.collection.ICollectionOperator;
import com.blotty.core.modifiers.filters.conditions.unary.IUnaryOperator;
import com.blotty.core.types.IGenericField;

public class IsNull extends IUnaryOperator {

	private static final IsNull SINGLETON_INSTANCE = new IsNull();
	
	public static IsNull build() {
		return SINGLETON_INSTANCE;
	}
	
	@Override
	public boolean apply(IGenericField<?> f) {
		return f.isNull();
	}

	@Override
	public PredicateEstimate unaryPreCheck(ColumnStatistics stats) {
		if (stats==null) return PredicateEstimate.cannotEvaluate();
		if (stats.getNullValues()==stats.getTotalValues()) return PredicateEstimate.alwaysTrue();		
		return (stats.getNullValues()>0)
			?PredicateEstimate.passed(stats.getTotalValues(),stats.getNullValues())
			:PredicateEstimate.alwaysFalse();
	}
	
	@Override
	public IFilterOperator negate() {
		return IsNotNull.build();
	}

	@Override
	public ICollectionOperator invert() {
		return null;
	}
}
