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

public class In extends ICollectionOperator {

	private static final In SINGLETON_INSTANCE = new In();
	
	public static In build() {
		return SINGLETON_INSTANCE;
	}
	
	@Override
	public PredicateEstimate collectionPreCheck(ColumnStatistics stats, IGenericField<?>... v) {
		if (v == null || v.length == 0)	return PredicateEstimate.alwaysFalse();
		if (stats == null) return PredicateEstimate.cannotEvaluate();
		if (stats.getNotNullValues()==0) return PredicateEstimate.alwaysFalse();
		
		boolean checkMin = !stats.isDirtyMin() && stats.getMinValue() != null;
		boolean checkMax = !stats.isDirtyMax() && stats.getMaxValue() != null;
		if (!checkMin && !checkMax) {
			return PredicateEstimate.cannotEvaluate();
		}

		for (IGenericField<?> item : v) {
		//	if (item == null || item.isNull()) {
		//		continue;
		//	}
			boolean aboveMin = !checkMin || item.compareGeneric(stats.getMinValue()) >= 0;
			boolean belowMax = !checkMax || item.compareGeneric(stats.getMaxValue()) <= 0;
			if (aboveMin && belowMax) {
				return PredicateEstimate.cannotEvaluate();
			}
		}
		return PredicateEstimate.alwaysFalse();
	}

	@Override
	public boolean apply(IGenericField<?> base, Row row, int[] colsIds) {
		if (base.isNull()) {
			return false;
		}
		for ( int id : colsIds ) {
			IGenericField<?> val = row.getField(id);
			if (!val.isNull() && val.compareGeneric(base)==0 ) {
				return true;
			}
		}
		return false;
	}

	@Override
	public IFilterOperator negate() {
		return NotIn.build();
	}

	@Override
	public ICollectionOperator invert() {
		return null;
	}	
}
