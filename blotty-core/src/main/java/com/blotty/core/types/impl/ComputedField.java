package com.blotty.core.types.impl;

import java.math.BigDecimal;

import com.blotty.core.columns.ColumnsModel;
import com.blotty.core.types.FieldType;
import com.blotty.core.types.IGenericField;

public class ComputedField<T extends IGenericField<T>> implements IGenericField<T> {

	public static interface ComputeFunc<T extends IGenericField<T>> {
		T compute( IGenericField<?> rowValues, ColumnsModel model );
	}
	
	private final ComputeFunc<T> computer;
	
	public ComputedField(ComputeFunc<T> computer) {
		super();
		this.computer = computer;
	}
	
	@Override
	public int compareTo(T o) {
		return this.compareGeneric(o);
	}

	@Override
	public FieldType getType() {
		T t;
		switch(t.getClass()) {
		
		}
		return;
	}

	@Override
	public boolean isNumeric() {
		return false;
	}

	@Override
	public BigDecimal asBigDecimal() {
		return null;
	}

	public ComputeFunc<T> getComputer() {
		return computer;
	}
}
