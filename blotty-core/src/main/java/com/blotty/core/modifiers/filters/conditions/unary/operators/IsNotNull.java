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
import com.blotty.core.modifiers.filters.conditions.unary.IUnaryOperator;
import com.blotty.core.types.IGenericField;

public class IsNotNull extends IUnaryOperator {

	@Override
	public boolean apply(IGenericField<?> f) {
		return !f.isNull();
	}

	@Override
	public PreCheckResult preCheck(IGenericField<?> v, ColumnStatistics stats) {
		if (stats==null) return PreCheckResult.CANNOT_EVALUATE;
		if (stats.getNotNullValues()==stats.getTotalValues()) return PreCheckResult.ALWAYS_TRUE;		
		return (stats.getNotNullValues()>0)?PreCheckResult.PASSED:PreCheckResult.ALWAYS_FALSE;
	}
}
