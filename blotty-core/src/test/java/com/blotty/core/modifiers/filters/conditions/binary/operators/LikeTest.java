/*
 * SPDX-License-Identifier: Apache-2.0
 * Copyright (c) 2026 Francesco Bianchi
 */
package com.blotty.core.modifiers.filters.conditions.binary.operators;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

import com.blotty.core.types.impl.StringField;

class LikeTest {

	@Test
	void invert() {
		assertNull( Like.build().invert() );
	}

	@Test
	void negate() {
		assertEquals(NotLike.class, Like.build().negate().getClass() );
	}
	
	@Test
	void apply() {
		Like L = Like.build();
		StringField S = StringField.of("AAABBBCCCDDDEEE");
		
		assertTrue( L.apply(S, StringField.of("BC")) );
		assertTrue( L.apply(S, StringField.of("%DEEE")) );
		assertFalse( L.apply(S, StringField.of("%AB")) );
		assertTrue( L.apply(S, StringField.of("%AABB%")) );
		assertTrue( L.apply(S, StringField.of("AABB")) );
	}
	
}
