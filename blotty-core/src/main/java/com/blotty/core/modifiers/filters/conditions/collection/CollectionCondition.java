package com.blotty.core.modifiers.filters.conditions.collection;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.blotty.core.commons.exceptions.FilterExpressionException;
import com.blotty.core.modifiers.filters.conditions.IFilterCondition;
import com.blotty.core.modifiers.filters.conditions.Operand;
import com.blotty.core.modifiers.filters.conditions.collection.operators.In;
import com.blotty.core.modifiers.filters.conditions.collection.operators.NotIn;
import com.blotty.core.rows.Row;
import com.blotty.core.types.IGenericField;

public class CollectionCondition implements IFilterCondition {

	private final Operand base;
	private final List<Operand> params = new ArrayList<>();
	private final Set<IGenericField<?>> paramsConst = new HashSet<>();
	private final ICollectionOperator operator;
	
	public CollectionCondition(Operand base, ICollectionOperator operator, List<Operand> params) {
		this.base = base;
		this.operator = operator;
		IGenericField<?> baseConst = null;
		if (base.isConst()) {
			baseConst = base.getConst();
		}
		for (Operand p : params) {
			if (p.isConst()) {
				if (baseConst!=null ) {
					int compareRes = baseConst.compareGeneric(p.getConst());
					if (operator instanceof In && compareRes==0) {
						this.paramsConst.add(p.getConst());
					} else if (operator instanceof NotIn && compareRes!=0) {
						this.paramsConst.add(p.getConst());
					}
				}
			} else {
				this.params.add(p);
			}
		}
		
	}
	
	public CollectionCondition(Operand base, ICollectionOperator operator, Operand... collection ) {
		this(base, operator, List.of(collection));
	}

	public CollectionCondition add(Operand o) {
		this.params.add(o);
		return this;
	}
	
	public ICollectionOperator getOperator() {
		return operator;
	}

	@Override
	public boolean apply(Row row) throws FilterExpressionException {
	    IGenericField<?>[] fields = row.getFields();
	    IGenericField<?> baseField = base.isConst() ? base.getConst() : fields[base.getColumn().getId()];
	    // Fast check
	    if (paramsConst.contains(baseField)) {
	    	return (operator instanceof In)?true:false;
	    }
	    return operator.apply( baseField, row.getFields(), params );
	}

	@Override
	public String toString() {
		return "CollectionCondition [base=" + base + ", collection=" + params + ", operator=" + operator + "]";
	}

	public Operand getBase() {
		return base;
	}

	public List<Operand> getCollection() {
		return params;
	}
	
	public static CollectionCondition In( Operand base, List<Operand> collection ) {
		return new CollectionCondition( base, new In(), collection);
	}
	
	public static CollectionCondition In( Operand base, Operand... collection ) {
		return new CollectionCondition( base, new In(), collection);		
	}
	
	public static CollectionCondition NotIn( Operand base, List<Operand> collection ) {
		return new CollectionCondition( base, new NotIn(), collection);		
	}
	
	public static CollectionCondition NotIn( Operand base, Operand... collection ) {
		return new CollectionCondition( base, new NotIn(), collection);		
	}
}
