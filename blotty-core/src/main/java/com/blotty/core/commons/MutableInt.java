/*
 * SPDX-License-Identifier: Apache-2.0
 * Copyright (c) 2026 Francesco Bianchi
 */
package com.blotty.core.commons;

public class MutableInt {
	public int value = 0;
	
	public int inc() {
		return ++value;
	}
}