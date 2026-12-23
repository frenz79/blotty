/*
 * SPDX-License-Identifier: Apache-2.0
 * Copyright (c) 2026 Francesco Bianchi
 */
package com.blotty.core.modifiers.filters.conditions.unary;

import com.blotty.core.modifiers.filters.conditions.IFilterCondition;
import com.blotty.core.modifiers.filters.conditions.Operand;
import com.blotty.core.rows.Row;

public class UnaryCondition implements IFilterCondition {
		
	private final Operand left;
	private final IUnaryOperator operator;
	
	public UnaryCondition(Operand leftOperand, IUnaryOperator operator) {
		this.operator = operator;
		this.left = leftOperand;
	}

	@Override
	public boolean apply(Row row) {
		return operator.apply(row.getField(left.getColumn()));
	}

	public Operand getLeft() {
		return left;
	}

	public IUnaryOperator getOperator() {
		return operator;
	}
}
