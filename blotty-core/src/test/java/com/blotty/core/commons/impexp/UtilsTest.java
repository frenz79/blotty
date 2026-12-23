/*
 * SPDX-License-Identifier: Apache-2.0
 * Copyright (c) 2026 Francesco Bianchi
 */
package com.blotty.core.commons.impexp;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.BitSet;
import java.util.Random;

import org.junit.jupiter.api.Test;

class UtilsTest {

	@Test
	void testBitSet() {
		int size = 512;
		BitSet bs = new BitSet(size);		
		Random rnd = new Random(System.currentTimeMillis());
		
		for (int x=0; x<50; x++) {
			for (int i=0; i<size; i++) {
				if (rnd.nextBoolean()) {
					bs.set(i);
				}			
			}
			
			BitSet bs1 = Utils.unMarshall(Utils.marshall(bs));			
			assertTrue( bs1.equals(bs) );
			bs.clear();
		}
	}

}
