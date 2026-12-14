package com.blotty.core.modifiers.filters.conditions.collection;

import java.util.List;

import com.blotty.core.columns.ColumnStatistics;
import com.blotty.core.modifiers.filters.conditions.IFilterOperator;
import com.blotty.core.modifiers.filters.conditions.Operand;
import com.blotty.core.types.IGenericField;

public abstract class ICollectionOperator implements IFilterOperator {

	public abstract PredicateEstimate collectionPreCheck(ColumnStatistics stats, IGenericField<?> ... v );
	
	@Override
	public String toString() {
		return this.getClass().getSimpleName();
	}
	
	public abstract ICollectionOperator invert();
	
	public abstract boolean apply(IGenericField<?> base, IGenericField<?>[] fields, List<Operand> params);

	@Override
	public PredicateEstimate preCheck(ColumnStatistics stats, IGenericField<?>... v ) {
		if (v.length==0) {
			throw new IllegalArgumentException("Invalid values number, there must be at least one");
		}
		return collectionPreCheck(stats, v);
	}
}
