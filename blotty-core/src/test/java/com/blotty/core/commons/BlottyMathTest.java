/*
 * SPDX-License-Identifier: Apache-2.0
 * Copyright (c) 2026 Francesco Bianchi
 */
package com.blotty.core.commons;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class BlottyMathTest {

	@Test
	void testClamp() {
		assertEquals(1.5, BlottyMath.clamp(1.5, 1.5, 2.0));
		assertEquals(2.0, BlottyMath.clamp(2.5, 1.5, 2.0));
		assertEquals(1.9, BlottyMath.clamp(1.9, 1.5, 2.0));
		assertEquals(1.8, BlottyMath.clamp(1.8, 1.5, 2.0));	
	}

}
