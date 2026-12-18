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
import com.blotty.core.modifiers.filters.conditions.binary.IBinaryOperator;
import com.blotty.core.types.IGenericField;
import com.blotty.core.types.impl.StringField;

public class Like extends IBinaryOperator {
	
	private static final Like SINGLETON_INSTANCE = new Like();
	
	public static Like build() {
		return SINGLETON_INSTANCE;
	}
	
	@Override
	public boolean apply(IGenericField<?> f1, IGenericField<?> f2) {
	    if (f1.isNull() || f2.isNull()) return false;
	    return ((StringField)f1).contains((StringField)f2);
	}
	
	@Override
	public PredicateEstimate binaryPreCheck(ColumnStatistics stats,IGenericField<?> v) {
		if (stats==null) return PredicateEstimate.cannotEvaluate();
		// TODO: could be better evaluated, for example LIKE 'SOMEVALUE%' should count all keys
		// having lenght>SOMEVALUE.len		
		return PredicateEstimate.passed(stats.getNotNullRatio());
	}
	
	@Override
	public IBinaryOperator invert() {
		return null;
	}

	@Override
	public IFilterOperator negate() {
		return NotLike.build();
	}
}
