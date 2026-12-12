package com.blotty.core.modifiers.filters.conditions.collection;

import java.util.ArrayList;
import java.util.List;

import com.blotty.core.commons.exceptions.FilterExpressionException;
import com.blotty.core.modifiers.filters.conditions.IFilterCondition;
import com.blotty.core.modifiers.filters.conditions.Operand;
import com.blotty.core.rows.Row;
import com.blotty.core.types.IGenericField;

public class CollectionCondition implements IFilterCondition {

	private final Operand base;
	private final List<Operand> collection = new ArrayList<>();
	private final ICollectionOperator operator;
	
	public CollectionCondition(Operand base, ICollectionOperator operator, List<Operand> collection) {
		this.base = base;
		this.collection.addAll(collection);
		this.operator = operator;
	}
	
	public CollectionCondition(Operand base, ICollectionOperator operator, Operand... collection ) {
		this.base = base;
		this.collection.addAll(List.of(collection));
		this.operator = operator;
	}
	
	public CollectionCondition(Operand base, ICollectionOperator operator ) {
		this.base = base;
		this.operator = operator;
	}
	
	public CollectionCondition add(Operand o) {
		this.collection.add(o);
		return this;
	}
	
	public ICollectionOperator getOperator() {
		return operator;
	}

	@Override
	public boolean apply(Row row) throws FilterExpressionException {
	    IGenericField<?>[] fields = row.getFields();
	    IGenericField<?> baseField = base.isConst() ? base.getConst() : fields[base.getColumn().getId()];
	    
	    IGenericField<?>[] values = new IGenericField<?>[collection.size()];
	    for( int i=0; i<collection.size(); i++ ) {
	    	Operand c = collection.get(i);
	    	values[i] = c.isConst() ? c.getConst() : fields[c.getColumn().getId()];
	    }
	    return operator.apply( baseField, values );
	}

	@Override
	public String toString() {
		return "CollectionCondition [base=" + base + ", collection=" + collection + ", operator=" + operator + "]";
	}

	public Operand getBase() {
		return base;
	}

	public List<Operand> getCollection() {
		return collection;
	}	
}
