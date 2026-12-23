/*
 * SPDX-License-Identifier: Apache-2.0
 * Copyright (c) 2026 Francesco Bianchi
 */
package com.blotty.core.indexes;

public interface IndexStatistics {

	public static final int DIRTY_VALUE = Integer.MIN_VALUE;
	
	public void reset();
}
