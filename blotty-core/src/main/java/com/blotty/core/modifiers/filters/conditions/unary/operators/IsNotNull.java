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

public class IsNotNull extends IUnaryOperator {

	private static final IsNotNull SINGLETON_INSTANCE = new IsNotNull();
	
	public static IsNotNull build() {
		return SINGLETON_INSTANCE;
	}
	
	@Override
	public boolean apply(IGenericField<?> f) {
		return !f.isNull();
	}

	@Override
	public PredicateEstimate unaryPreCheck(ColumnStatistics stats) {
		if (stats==null) return PredicateEstimate.cannotEvaluate();
		if (stats.getNotNullValues()==stats.getTotalValues()) return PredicateEstimate.alwaysTrue();		
		return (stats.getNotNullValues()>0)
			?PredicateEstimate.passed(stats.getTotalValues(),stats.getNotNullValues())
			:PredicateEstimate.alwaysFalse();
	}
	
	@Override
	public IFilterOperator negate() {
		return IsNull.build();
	}

	@Override
	public ICollectionOperator invert() {
		return null;
	}
}
