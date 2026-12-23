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
		
		PredicateEstimate estimated = In.build().collectionPreCheck(stats, v);
		switch (estimated.result()) {
		case ALWAYS_FALSE:
			return PredicateEstimate.alwaysTrue();
		case ALWAYS_TRUE:
			return PredicateEstimate.alwaysFalse();
		case PASSED:
			return PredicateEstimate.passed(1.0 - estimated.selectivity());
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
