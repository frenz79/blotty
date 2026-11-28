/*
 * Copyright 2026 Francesco Bianchi
 *
 * Licensed under the Apache License, Version 2.0.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package com.blotty.core.modifiers.filters.conditions;

import com.blotty.core.columns.ColumnStatistics;
import com.blotty.core.types.IGenericField;

public interface IFilterOperator {

	public static enum PreCheckResult {
		PASSED, ALWAYS_FALSE, ALWAYS_TRUE, CANNOT_EVALUATE
	}
	
	public PreCheckResult preCheck( IGenericField<?> v, ColumnStatistics stats );
}
