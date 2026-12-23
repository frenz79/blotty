/*
 * SPDX-License-Identifier: Apache-2.0
 * Copyright (c) 2026 Francesco Bianchi
 */
package com.blotty.core.modifiers.sorters;

import com.blotty.core.AbstractRowsModel;

public interface ISorterCondition {

	public boolean apply( AbstractRowsModel rows );
}
