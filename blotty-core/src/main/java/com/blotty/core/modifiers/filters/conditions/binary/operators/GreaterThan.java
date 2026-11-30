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
import com.blotty.core.modifiers.filters.conditions.binary.IBinaryOperator;
import com.blotty.core.types.IGenericField;

public class GreaterThan extends IBinaryOperator {

	@Override
	public boolean apply(IGenericField<?> f1, IGenericField<?> f2) {
		return f1.compareGeneric(f2)>0;
	}
	
	@Override
	public PredicateEstimate preCheck(IGenericField<?> v, ColumnStatistics stats) {
		if (stats==null || v.isNull()) return PredicateEstimate.cannotEvaluate();
		if (!stats.isDirtyMax() && v.compareGeneric(stats.getMaxValue())>=0) {
			return PredicateEstimate.alwaysFalse();
		}
		if (!stats.isDirtyMin() && v.compareGeneric(stats.getMinValue())<0) {
			return PreCheckResult.alwaysTrue();
		}
		if (!stats.isDirtyMin() && !stats.isDirtyMax()) {
			double ratio = (stats.getMaxValue().minus(v)) / (stats.getMaxValue() - stats.getMinValue());
			double estimatedRows = ratio * stats.getNotNullValues();
		}
		return PreCheckResult.passed(estimatedRows());
	}
}
