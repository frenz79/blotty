package com.blotty.core.indexes;

import com.blotty.core.types.IGenericField;

public class RangeIndexStatistics implements IndexStatistics {
	
	private IGenericField<?> minValue;
	private IGenericField<?> maxValue;

	public IGenericField<?> getMinValue() {
		return minValue;
	}

	public void setMinValue(IGenericField<?> minValue) {
		this.minValue = minValue;
	}

	public IGenericField<?> getMaxValue() {
		return maxValue;
	}

	public void setMaxValue(IGenericField<?> maxValue) {
		this.maxValue = maxValue;
	}

}
