/*
 * Copyright 2026 Francesco Bianchi
 *
 * Licensed under the Apache License, Version 2.0.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package com.blotty.core.modifiers.filters.conditions.ternary;

import com.blotty.core.commons.exceptions.FilterExpressionException;
import com.blotty.core.modifiers.filters.conditions.IFilterCondition;
import com.blotty.core.modifiers.filters.conditions.Operand;
import com.blotty.core.modifiers.filters.conditions.ternary.operators.Between;
import com.blotty.core.modifiers.filters.conditions.ternary.operators.NotBetween;
import com.blotty.core.rows.Row;
import com.blotty.core.types.IGenericField;

public class TernaryCondition implements IFilterCondition {
	
	private final Operand base;
	private final Operand low;
	private final Operand high;
	private final ITernaryOperator operator;
	
	public TernaryCondition(Operand base, ITernaryOperator operator, Operand low, Operand high) {
		this.base = base;
		this.operator = operator;
		this.low = low;
		this.high = high;
	}
		
	public Operand getBase() {
		return base;
	}
	
	public Operand getLow() {
		return low;
	}

	public Operand getHigh() {
		return high;
	}
	
	@Override
	public boolean apply( Row row ) throws FilterExpressionException {
		if (base.isConst() ) {
		    throw new FilterExpressionException("Base operand cannot be constants");
		}
		
	    IGenericField<?>[] fields = row.getFields();
	    IGenericField<?> op = fields[base.getColumn().getId()];
	    IGenericField<?> lowField = low.isConst() ? low.getConst() : fields[low.getColumn().getId()];
	    IGenericField<?> highField = high.isConst() ? high.getConst() : fields[high.getColumn().getId()];
	    return operator.apply(op, lowField, highField );
	}

	public ITernaryOperator getOperator() {
		return operator;
	}
	
	public static TernaryCondition Between( Operand op, Operand low, Operand high ) {
		return new TernaryCondition(op, Between.build(), low, high);		
	}
	
	public static TernaryCondition NotBetween( Operand op, Operand low, Operand high ) {
		return new TernaryCondition(op, NotBetween.build(), low, high);		
	}
		
	@Override
	public String toString() {
		return "TernaryCondition [base=" + base + ", low=" + low + ", high=" + high + ", operator=" + operator
				+ "]";
	}
}
