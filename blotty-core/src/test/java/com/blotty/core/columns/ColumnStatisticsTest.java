/*
 * SPDX-License-Identifier: Apache-2.0
 * Copyright (c) 2026 Francesco Bianchi
 */
package com.blotty.core.columns;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.blotty.core.types.FieldType;
import com.blotty.core.types.impl.IntegerField;

class ColumnStatisticsTest {

	@Test
	void testEmptyAndResetState() {
		ColumnStatistics stats = new ColumnStatistics(FieldType.INTEGER_TYPE);
		assertEquals(0, stats.getTotalValues());
		assertEquals(0, stats.getNullValues());
		assertEquals(0, stats.getNotNullValues());
		assertEquals(0.0, stats.getNullRatio());
		assertEquals(0.0, stats.getNotNullRatio());
		assertEquals(1.0, stats.getSparsity());
		assertEquals(0.0, stats.getMinFrequency());
		assertEquals(0.0, stats.getMaxFrequency());
		assertEquals(0.0, stats.getDominanceRatio());
		assertEquals(0.0, stats.getUniformityScore());
		assertEquals(0.0, stats.getPlannerScore());
		assertFalse(stats.isDirtyMin());
		assertFalse(stats.isDirtyMax());
	}

	@Test
	void testAddDuplicatesAndFrequencies() {
		ColumnStatistics stats = new ColumnStatistics(FieldType.INTEGER_TYPE);
		stats.add(IntegerField.of(10));
		stats.add(IntegerField.of(10));
		stats.add(IntegerField.of(20));
		stats.add(IntegerField.of(30));
		stats.add(IntegerField.of(30));
		stats.add(IntegerField.of(30));

		assertEquals(6, stats.getTotalValues());
		assertEquals(0, stats.getNullValues());
		assertEquals(6, stats.getNotNullValues());
		assertEquals(IntegerField.of(10), stats.getMinValue());
		assertEquals(IntegerField.of(30), stats.getMaxValue());
		assertEquals(2.0 / 6.0, stats.getMinFrequency(), 1e-9);
		assertEquals(3.0 / 6.0, stats.getMaxFrequency(), 1e-9);
	}

	@Test
	void testNullHandling() {
		ColumnStatistics stats = new ColumnStatistics(FieldType.INTEGER_TYPE);
		stats.add(IntegerField.NULL);
		stats.add(IntegerField.NULL);
		assertEquals(2, stats.getTotalValues());
		assertEquals(2, stats.getNullValues());
		assertEquals(0, stats.getNotNullValues());
		assertEquals(1.0, stats.getNullRatio(), 1e-9);
		assertEquals(0.0, stats.getNotNullRatio(), 1e-9);

		stats.add(IntegerField.of(42));
		stats.add(IntegerField.of(99));
		assertEquals(4, stats.getTotalValues());
		assertEquals(2, stats.getNullValues());
		assertEquals(2, stats.getNotNullValues());
		assertEquals(0.5, stats.getNullRatio(), 1e-9);
		assertEquals(0.5, stats.getNotNullRatio(), 1e-9);
		assertEquals(IntegerField.of(42), stats.getMinValue());
		assertEquals(IntegerField.of(99), stats.getMaxValue());

		stats.del(IntegerField.NULL);
		assertEquals(3, stats.getTotalValues());
		assertEquals(1, stats.getNullValues());
	}

	@Test
	void testUpdateAndDirtyMinMaxTransitions() {
		ColumnStatistics stats = new ColumnStatistics(FieldType.INTEGER_TYPE);
		stats.add(IntegerField.of(5));
		stats.add(IntegerField.of(10));
		stats.add(IntegerField.of(20));

		// No-op update
		stats.upd(IntegerField.of(10), IntegerField.of(10));
		assertEquals(3, stats.getTotalValues());
		assertFalse(stats.isDirtyMin());
		assertFalse(stats.isDirtyMax());

		// Deleting the sole min marks min dirty; deleting the sole max marks max dirty
		stats.upd(IntegerField.of(12), IntegerField.of(5));
		assertTrue(stats.isDirtyMin());
		assertFalse(stats.isDirtyMax());

		stats.upd(IntegerField.NULL, IntegerField.of(20));
		assertTrue(stats.isDirtyMax());
		assertEquals(1, stats.getNullValues());
		assertEquals(2, stats.getNotNullValues());
		assertEquals(0.0, stats.getMinFrequency());
		assertEquals(0.0, stats.getMaxFrequency());

		// Delete all remaining values and re-add -> clean recovery
		stats.del(IntegerField.of(10));
		stats.del(IntegerField.of(12));
		stats.del(IntegerField.NULL);
		assertEquals(0, stats.getTotalValues());

		stats.add(IntegerField.of(77));
		assertFalse(stats.isDirtyMin());
		assertFalse(stats.isDirtyMax());
		assertEquals(IntegerField.of(77), stats.getMinValue());
		assertEquals(IntegerField.of(77), stats.getMaxValue());
		assertEquals(1.0, stats.getMinFrequency(), 1e-9);
		assertEquals(1.0, stats.getMaxFrequency(), 1e-9);
	}

	@Test
	void testDistributionMetricsInValidRange() {
		ColumnStatistics stats = new ColumnStatistics(FieldType.INTEGER_TYPE);
		for (int i = 0; i < 10_000; i++) {
			stats.add(IntegerField.of(i));
		}

		assertInUnitInterval(stats.getBucketOccupancy(), "bucketOccupancy");
		assertInUnitInterval(stats.getDistinctness(), "distinctness");
		assertInUnitInterval(stats.getDominanceRatio(), "dominanceRatio");
		assertInUnitInterval(stats.getUniformityScore(), "uniformityScore");
		assertInUnitInterval(stats.getCompressionPotential(), "compressionPotential");
		assertInUnitInterval(stats.getIndexAffinity(), "indexAffinity");
		assertInUnitInterval(stats.getSparsity(), "sparsity");
		assertInUnitInterval(stats.getPlannerScore(), "plannerScore");
		assertTrue(stats.getUniformityScore() > 0.7, "Uniform sequential ints should have high uniformity");
		assertEquals(1.0 - stats.getDistinctness(), stats.getCompressionPotential(), 1e-9);
		assertEquals(stats.getDistinctness() * stats.getBucketOccupancy(), stats.getIndexAffinity(), 1e-9);
	}

	private static void assertInUnitInterval(double value, String name) {
		assertTrue(Double.isFinite(value), name + " must be finite");
		assertTrue(value >= 0.0 && value <= 1.0, name + " out of [0,1]: " + value);
	}
}
