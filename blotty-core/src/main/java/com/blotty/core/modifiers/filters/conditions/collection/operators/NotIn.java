package com.blotty.core.modifiers.filters.conditions.collection.operators;

import com.blotty.core.columns.ColumnStatistics;
import com.blotty.core.modifiers.filters.conditions.collection.ICollectionOperator;
import com.blotty.core.types.IGenericField;

public class NotIn extends ICollectionOperator {

	@Override
	public PredicateEstimate collectionPreCheck(ColumnStatistics stats, IGenericField<?>... v) {
		if (stats==null) return PredicateEstimate.cannotEvaluate();
		// TODO		
		return PredicateEstimate.cannotEvaluate();
	}

	@Override
	public ICollectionOperator invert() {
		return new In();
	}

	@Override
	public boolean apply(IGenericField<?> base, IGenericField<?>... v) {
		for (IGenericField<?> val : v) {
			if (base.compareGeneric(val)==0) {
				return false;
			}
		}
		return true;
	}	
}
