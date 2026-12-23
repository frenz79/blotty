/*
 * SPDX-License-Identifier: Apache-2.0
 * Copyright (c) 2026 Francesco Bianchi
 */
package com.blotty.core.modifiers.filters.conditions.unary.operators;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

class IsNullTest {

	@Test
	void invert() {
		assertNull( IsNull.build().invert() );
	}

	@Test
	void negate() {
		assertEquals(IsNotNull.class, IsNull.build().negate().getClass() );
	}

}
