/*
 * Copyright 2026 Francesco Bianchi
 *
 * Licensed under the Apache License, Version 2.0.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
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
