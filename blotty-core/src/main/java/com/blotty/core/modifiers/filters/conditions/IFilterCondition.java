/*
 * Copyright 2026 Francesco Bianchi
 *
 * Licensed under the Apache License, Version 2.0.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package com.blotty.core.modifiers.filters.conditions;

import java.util.List;

import com.blotty.core.commons.exceptions.FilterExpressionException;
import com.blotty.core.rows.Row;
import com.blotty.core.types.IGenericField;

public interface IFilterCondition {

	public boolean apply( Row row ) throws FilterExpressionException;

	default List<IFilterCondition> children() { return List.of(); }
	
	default Operand resolveConst(Operand colOperand, Operand constOperand) {
		if (colOperand.isColumn() && colOperand.getColumn().isCacheable() && constOperand.isConst()) {
			IGenericField<?> current = constOperand.getConst();
			IGenericField<?> resolved = colOperand.getColumn().resolveCachedField(current);
			return (resolved == current) ? constOperand : new Operand(resolved, Operand.Type.CONST);
		}
		return constOperand;
	}
}
