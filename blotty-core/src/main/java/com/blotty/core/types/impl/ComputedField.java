package com.blotty.core.types.impl;

import java.math.BigDecimal;

import com.blotty.core.columns.ColumnsModel;
import com.blotty.core.types.FieldType;
import com.blotty.core.types.IGenericField;

public class ComputedField<T extends IGenericField<T>> implements IGenericField<T> {

	public static interface ComputeFunc<T extends IGenericField<T>> {
		public T compute( IGenericField<?>[] rowValues, ColumnsModel colsModel );
		public FieldType getType();
		public boolean isNumeric();
		public BigDecimal asBigDecimal();
	}
	
	private final ComputeFunc<T> computer;
	private final ColumnsModel colsModel;
	
	public ComputedField(ComputeFunc<T> computer, ColumnsModel colsModel) {
		super();
		this.computer = computer;
		this.colsModel = colsModel;
	}
	
	@Override
	public int compareTo(T o) {
		return this.compareGeneric(o);
	}

	@Override
	public FieldType getType() {
		return computer.getType();
	}

	@Override
	public boolean isNumeric() {
		return computer.isNumeric();
	}

	@Override
	public BigDecimal asBigDecimal() {
		return computer.asBigDecimal();
	}

	public ComputeFunc<T> getComputer() {
		return computer;
	}
	
	public T compute( IGenericField<?>[] rowValues ) {
		return computer.compute( rowValues, colsModel);
	}
}
