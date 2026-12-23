/*
 * SPDX-License-Identifier: Apache-2.0
 * Copyright (c) 2026 Francesco Bianchi
 */
package com.blotty.core.commons;

public interface IListener<T> {

	public void onEvent( T event );
	
}
