/*
 * SPDX-License-Identifier: Apache-2.0
 * Copyright (c) 2026 Francesco Bianchi
 */
package com.blotty.core.modifiers.filters.conditions.binary.operators;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

import com.blotty.core.types.impl.StringField;

class NotLikeTest {

	@Test
	void invert() {
		assertNull( NotLike.build().invert() );
	}

	@Test
	void negate() {
		assertEquals(Like.class, NotLike.build().negate().getClass() );
	}
	
	@Test
	void apply() {
		NotLike L = NotLike.build();
		StringField S = StringField.of("AAABBBCCCDDDEEE");
		
		assertFalse( L.apply(S, StringField.of("BC")) );
		assertFalse( L.apply(S, StringField.of("%DEEE")) );
		assertTrue( L.apply(S, StringField.of("%AB")) );
		assertFalse( L.apply(S, StringField.of("%AABB%")) );
		assertFalse( L.apply(S, StringField.of("AABB")) );
	}
	
}
