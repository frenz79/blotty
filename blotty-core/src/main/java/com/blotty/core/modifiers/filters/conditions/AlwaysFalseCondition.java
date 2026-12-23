/*
 * Copyright 2026 Francesco Bianchi
 *
 * Licensed under the Apache License, Version 2.0.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package com.blotty.core.modifiers.filters.conditions;

import com.blotty.core.commons.exceptions.FilterExpressionException;
import com.blotty.core.rows.Row;

public class AlwaysFalseCondition implements IFilterCondition {

	private static final AlwaysFalseCondition SINGLETON_INSTANCE = new AlwaysFalseCondition();
	
	public static AlwaysFalseCondition build() {
		return SINGLETON_INSTANCE;
	}
	
	@Override
	public boolean apply(Row row) throws FilterExpressionException {
		return false;
	}

	@Override
	public String toString() {
		return "FALSE";
	}
}
