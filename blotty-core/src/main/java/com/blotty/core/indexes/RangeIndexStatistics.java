/*
 * SPDX-License-Identifier: Apache-2.0
 * Copyright (c) 2026 Francesco Bianchi
 */
package com.blotty.core.indexes;

import com.blotty.core.types.IGenericField;

public class RangeIndexStatistics implements IndexStatistics {
	
	private IGenericField<?> minValue = null;
	private IGenericField<?> maxValue = null;

	public void reset() {
		this.minValue = null;
		this.maxValue = null;
	}
	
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

	public boolean isDirtyMax() {
		return maxValue==null;
	}

	public boolean isDirtyMin() {
		return minValue==null;
	}
}
