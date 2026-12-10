/*
 * Copyright 2026 Francesco Bianchi
 *
 * Licensed under the Apache License, Version 2.0.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package com.blotty.core.indexes;

public interface IndexStatistics {

	public static final int DIRTY_VALUE = Integer.MIN_VALUE;
	
	public void reset();
}
