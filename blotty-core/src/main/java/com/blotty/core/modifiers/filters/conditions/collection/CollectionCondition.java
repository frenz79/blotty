package com.blotty.core.modifiers.filters.conditions.collection;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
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

	private static final int PARAMS_CONST_THRESHOLD = 4;
	private final Operand base;
	private final List<Operand> operands = new ArrayList<>();
	private final int[] paramsColsIds;
	private final Collection<IGenericField<?>> paramsConst;
	private final ICollectionOperator operator;
	
	public CollectionCondition(Operand base, ICollectionOperator operator, List<Operand> operands) {
		this.base = base;	
		this.operator = operator;
		this.operands.addAll(operands);
		IGenericField<?> baseConst = null;
		List<Integer> paramsColsIdsList = new ArrayList<>();
		List<IGenericField<?>> paramsConstList = new ArrayList<>();
		if (base.isConst()) {
			baseConst = base.getConst();
		}
		for (Operand p : operands) {
			if (p.isConst()) {
				if (baseConst!=null ) {
					int compareRes = baseConst.compareGeneric(p.getConst());
					if (operator instanceof In && compareRes==0) {
						paramsConstList.add(p.getConst());
					} else if (operator instanceof NotIn && compareRes!=0) {
						paramsConstList.add(p.getConst());
					}
				} else {
					paramsConstList.add(p.getConst());
				}
			} else {
				//this.params.add(p.getColumn());
				paramsColsIdsList.add(p.getColumn().getId());
			}
		}
		
		// Move all data in the final place
		if (!paramsColsIdsList.isEmpty()) {
			this.paramsColsIds = new int[paramsColsIdsList.size()];
			for (int i=0;i<paramsColsIdsList.size();i++) {
				this.paramsColsIds[i] = paramsColsIdsList.get(i);	
			}
		} else {
			this.paramsColsIds = null;
		}
		if (!paramsConstList.isEmpty()) {
			if (paramsConstList.size()<PARAMS_CONST_THRESHOLD) {
				this.paramsConst = paramsConstList;
			} else {
				this.paramsConst = Set.of(paramsConstList.toArray(new IGenericField<?>[0]));
			}
		} else {
			this.paramsConst = Collections.emptyList();			
		}
	}

	public Collection<IGenericField<?>> getConstParams() {
		return paramsConst;
	}
	
	public List<Operand> getOperands() {
		return operands;
	}
	
	public CollectionCondition(Operand base, ICollectionOperator operator, Operand... collection ) {
		this(base, operator, List.of(collection));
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
	    } else if (!hasParametricParams()) {
	    	return (operator instanceof In)?false:true;
	    }
	    return operator.apply( baseField, fields, paramsColsIds );
	}

	@Override
	public String toString() {
		return "CollectionCondition [base=" + base + ", paramsColsIds=" + paramsColsIds + ", operator=" + operator + "]";
	}

	public Operand getBase() {
		return base;
	}

	public static CollectionCondition In( Operand base, List<Operand> collection ) {
		return new CollectionCondition( base, In.build(), collection);
	}
	
	public static CollectionCondition In( Operand base, Operand... collection ) {
		return new CollectionCondition( base, In.build(), collection);		
	}
	
	public static CollectionCondition NotIn( Operand base, List<Operand> collection ) {
		return new CollectionCondition( base, NotIn.build(), collection);		
	}
	
	public static CollectionCondition NotIn( Operand base, Operand... collection ) {
		return new CollectionCondition( base, NotIn.build(), collection);		
	}
	public boolean hasParametricParams() {
		return paramsColsIds!=null && paramsColsIds.length>0;
	}
}
