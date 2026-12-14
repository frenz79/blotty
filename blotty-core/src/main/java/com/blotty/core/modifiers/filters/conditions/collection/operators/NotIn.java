package com.blotty.core.modifiers.filters.conditions.collection.operators;

import java.util.List;

import com.blotty.core.columns.ColumnStatistics;
import com.blotty.core.modifiers.filters.conditions.IFilterOperator;
import com.blotty.core.modifiers.filters.conditions.Operand;
import com.blotty.core.modifiers.filters.conditions.collection.ICollectionOperator;
import com.blotty.core.types.IGenericField;

public class NotIn extends ICollectionOperator {

	private static final NotIn SINGLETON_INSTANCE = new NotIn();
	
	public static NotIn build() {
		return SINGLETON_INSTANCE;
	}
	
	@Override
	public PredicateEstimate collectionPreCheck(ColumnStatistics stats, IGenericField<?>... v) {
		if (stats==null) return PredicateEstimate.cannotEvaluate();
		// TODO		
		return PredicateEstimate.cannotEvaluate();
	}

	@Override
	public boolean apply(IGenericField<?> base, IGenericField<?>[] fields, List<Operand> params) {
		for ( Operand p : params ) {
			if ( fields[p.getColumn().getId()].compareGeneric(base)==0 ) {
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
