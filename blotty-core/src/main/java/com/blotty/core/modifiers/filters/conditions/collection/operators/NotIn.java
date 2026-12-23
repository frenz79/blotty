/*
 * Copyright 2026 Francesco Bianchi
 *
 * Licensed under the Apache License, Version 2.0.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package com.blotty.core.modifiers.filters.conditions.collection.operators;

import com.blotty.core.columns.ColumnStatistics;
import com.blotty.core.modifiers.filters.conditions.IFilterOperator;
import com.blotty.core.modifiers.filters.conditions.collection.ICollectionOperator;
import com.blotty.core.rows.Row;
import com.blotty.core.types.IGenericField;

public class NotIn extends ICollectionOperator {

	private static final NotIn SINGLETON_INSTANCE = new NotIn();
	
	public static NotIn build() {
		return SINGLETON_INSTANCE;
	}
	
	@Override
	public PredicateEstimate collectionPreCheck(ColumnStatistics stats, IGenericField<?>... v) {
		if (v == null || v.length == 0)	return PredicateEstimate.alwaysFalse();
		if (stats == null) return PredicateEstimate.cannotEvaluate();
		if (stats.getNotNullValues()==0) return PredicateEstimate.alwaysFalse();
		
		//SQL-Like: a NULL param prevents any check
		/*
		for (IGenericField<?> item : v) {
			if (item == null || item.isNull()) {
				return PredicateEstimate.alwaysFalse();
			}
		}*/
		
		double notNullRatio = stats.getNotNullRatio();
		PredicateEstimate estimated = In.build().collectionPreCheck(stats, v);
		
		switch (estimated.result()) {
		case ALWAYS_FALSE:
			return stats.getNullValues()==0
				? PredicateEstimate.alwaysTrue()
				: PredicateEstimate.passed(notNullRatio);
		case ALWAYS_TRUE:
			return PredicateEstimate.alwaysFalse();
		case PASSED:
			return PredicateEstimate.passed(
				Math.max(0.0, notNullRatio - estimated.selectivity()));
		case CANNOT_EVALUATE:
		default:
			return PredicateEstimate.cannotEvaluate();
		}
	}

	@Override
	public boolean apply(IGenericField<?> base, Row row, int[] colsIds) {
		if (base.isNull()) {
			return false;
		}
		for ( int id : colsIds ) {
			IGenericField<?> val = row.getField(id);
			if (val.isNull() || val.compareGeneric(base)==0 ) {
				return false;
			}
		}
		return true;
	}

	@Override
	public IFilterOperator negate() {
		return In.build();
	}

	@Override
	public ICollectionOperator invert() {
		return null;
	}
}
