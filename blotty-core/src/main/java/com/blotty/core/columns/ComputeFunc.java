package com.blotty.core.columns;

import com.blotty.core.types.IGenericField;

@FunctionalInterface
public interface ComputeFunc<T extends IGenericField<?>> {

	T compute(
		IGenericField<?>[] rowValues,
		ColumnsModel colsModel
	);
	
}
