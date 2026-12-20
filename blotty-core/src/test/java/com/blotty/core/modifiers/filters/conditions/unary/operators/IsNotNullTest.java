package com.blotty.core.modifiers.filters.conditions.unary.operators;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

class IsNotNullTest {

	@Test
	void invert() {
		assertNull( IsNotNull.build().invert() );
	}

	@Test
	void negate() {
		assertEquals(IsNull.class, IsNotNull.build().negate().getClass() );
	}

}
