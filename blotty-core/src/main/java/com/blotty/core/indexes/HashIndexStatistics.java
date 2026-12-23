/*
 * SPDX-License-Identifier: Apache-2.0
 * Copyright (c) 2026 Francesco Bianchi
 */
package com.blotty.core.indexes;

public class HashIndexStatistics implements IndexStatistics {

    private int distinctValues = 0;
	
    @Override
	public void reset() {
		this.distinctValues = 0;
	}
    
	public int getDistinctValues() {
		return distinctValues;
	}

	public void setDistinctValues(int distinctValues) {
		this.distinctValues = distinctValues;
	}
}
