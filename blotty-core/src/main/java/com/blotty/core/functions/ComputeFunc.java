/*
 * Copyright 2026 Francesco Bianchi
 *
 * Licensed under the Apache License, Version 2.0.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package com.blotty.core.functions;

import com.blotty.core.columns.ColumnsModel;
import com.blotty.core.rows.Row;
import com.blotty.core.types.IGenericField;

@FunctionalInterface
public interface ComputeFunc<T extends IGenericField<?>> {

	T compute(
		Row row,
		ColumnsModel colsModel
	);
	
}
