/*
 * SPDX-License-Identifier: Apache-2.0
 * Copyright (c) 2026 Francesco Bianchi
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
