/*
 * SPDX-License-Identifier: Apache-2.0
 * Copyright (c) 2026 Francesco Bianchi
 */
package com.blotty.core.indexes;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.blotty.core.DataModel;
import com.blotty.core.columns.Column;
import com.blotty.core.columns.ColumnsModel;
import com.blotty.core.modifiers.filters.conditions.IFilterCondition;
import com.blotty.core.modifiers.filters.conditions.Operand;
import com.blotty.core.modifiers.filters.conditions.binary.BinaryCondition;
import com.blotty.core.modifiers.filters.conditions.collection.CollectionCondition;
import com.blotty.core.modifiers.filters.conditions.ternary.TernaryCondition;
import com.blotty.core.modifiers.filters.conditions.unary.UnaryCondition;
import com.blotty.core.modifiers.filters.conditions.unary.operators.IsNull;
import com.blotty.core.query.v2.QueryPlannerV2;
import com.blotty.core.rows.Row;
import com.blotty.core.storage.InMemoryRowsModel;
import com.blotty.core.types.FieldType;
import com.blotty.core.types.impl.IntegerField;
import com.blotty.core.types.impl.StringField;

class RangeIndexTest {

	private ColumnsModel cols;
	private Column pkCol;
	private Column scoreCol;
	private Column otherCol;
	private ScheduledExecutorService scheduler;
	private DataModel model;
	private RangeIndex index;

	@BeforeEach
	void setUp() throws Exception {
		cols = ColumnsModel.newBuilder()
				.add(Column.newBuilder("PK", true).type(FieldType.STRING_TYPE))
				.add(Column.newBuilder("SCORE").type(FieldType.INTEGER_TYPE))
				.add(Column.newBuilder("OTHER").type(FieldType.INTEGER_TYPE))
				.build();
		pkCol = cols.getKey();
		scoreCol = cols.getColumn("SCORE");
		otherCol = cols.getColumn("OTHER");
		scheduler = Executors.newSingleThreadScheduledExecutor();
		model = new DataModel(new InMemoryRowsModel(cols), new QueryPlannerV2(), scheduler);
		index = new RangeIndex(scoreCol);
	}

	@AfterEach
	void tearDown() {
		model.close();
		scheduler.shutdownNow();
		try {
			scheduler.awaitTermination(5, TimeUnit.SECONDS);
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		}
	}

	private Row row(String pk, Integer score, Integer other) throws Exception {
		Row.Builder rb = Row.newBuilder(cols).set(pkCol, pk);
		if (score == null) {
			rb.setNull(scoreCol);
		} else {
			rb.set(scoreCol, score);
		}
		if (other == null) {
			rb.setNull(otherCol);
		} else {
			rb.set(otherCol, other);
		}
		return rb.build();
	}

	private Set<String> streamKeys(IFilterCondition condition) throws Exception {
		Set<String> keys = new HashSet<>();
		index.stream(condition, r -> {
			keys.add(r.getKeyField().toString());
			return true;
		});
		return keys;
	}

	@Test
	void testSupports() {
		assertTrue(index.supports(BinaryCondition.Equal(Operand.of(scoreCol), Operand.of(10))));
		assertTrue(index.supports(BinaryCondition.Equal(Operand.of(10), Operand.of(scoreCol))));
		assertTrue(index.supports(BinaryCondition.LesserThan(Operand.of(scoreCol), Operand.of(10))));
		assertTrue(index.supports(BinaryCondition.LesserThanEqual(Operand.of(scoreCol), Operand.of(10))));
		assertTrue(index.supports(BinaryCondition.GreaterThan(Operand.of(scoreCol), Operand.of(10))));
		assertTrue(index.supports(BinaryCondition.GreaterThanEqual(Operand.of(scoreCol), Operand.of(10))));
		assertTrue(index.supports(BinaryCondition.LesserThan(Operand.of(10), Operand.of(scoreCol))));
		assertTrue(index.supports(TernaryCondition.Between(Operand.of(scoreCol), Operand.of(1), Operand.of(10))));

		assertFalse(index.supports(BinaryCondition.NotEqual(Operand.of(scoreCol), Operand.of(10))));
		assertFalse(index.supports(BinaryCondition.Equal(Operand.of(scoreCol), Operand.of(otherCol))));
		assertFalse(index.supports(BinaryCondition.Equal(Operand.of(otherCol), Operand.of(10))));
		assertFalse(index.supports(TernaryCondition.NotBetween(Operand.of(scoreCol), Operand.of(1), Operand.of(10))));
		assertFalse(index.supports(CollectionCondition.In(Operand.of(scoreCol), Operand.of(1), Operand.of(2))));
		assertFalse(index.supports(new UnaryCondition(Operand.of(scoreCol), IsNull.build())));
	}

	@Test
	void testBuildOnPrePopulatedModelWithDuplicatesAndNulls() throws Exception {
		model.addRow(row("K1", 10, 0));
		model.addRow(row("K2", 10, 1));
		model.addRow(row("K3", 20, 2));
		model.addRow(row("K4", 30, 3));
		model.addRow(row("K5", null, 4));

		model.addIndex(index);

		assertEquals(IntegerField.of(10), index.getStatistics().getMinValue());
		assertEquals(IntegerField.of(30), index.getStatistics().getMaxValue());

		IFilterCondition eq10 = BinaryCondition.Equal(Operand.of(scoreCol), Operand.of(10));
		assertEquals(2, index.estimatedCardinality(eq10));
		assertEquals(Set.of("K1", "K2"), streamKeys(eq10));

		IFilterCondition lt20 = BinaryCondition.LesserThan(Operand.of(scoreCol), Operand.of(20));
		assertEquals(2, index.estimatedCardinality(lt20));
		assertEquals(Set.of("K1", "K2"), streamKeys(lt20));

		IFilterCondition lte20 = BinaryCondition.LesserThanEqual(Operand.of(scoreCol), Operand.of(20));
		assertEquals(3, index.estimatedCardinality(lte20));
		assertEquals(Set.of("K1", "K2", "K3"), streamKeys(lte20));

		IFilterCondition gt10 = BinaryCondition.GreaterThan(Operand.of(scoreCol), Operand.of(10));
		assertEquals(2, index.estimatedCardinality(gt10));
		assertEquals(Set.of("K3", "K4"), streamKeys(gt10));

		IFilterCondition gte20 = BinaryCondition.GreaterThanEqual(Operand.of(scoreCol), Operand.of(20));
		assertEquals(2, index.estimatedCardinality(gte20));
		assertEquals(Set.of("K3", "K4"), streamKeys(gte20));

		IFilterCondition between = TernaryCondition.Between(Operand.of(scoreCol), Operand.of(10), Operand.of(20));
		assertEquals(3, index.estimatedCardinality(between));
		assertEquals(Set.of("K1", "K2", "K3"), streamKeys(between));
	}

	@Test
	void testInsertUpdateDeleteAndStatsReset() throws Exception {
		model.addIndex(index);

		model.addRow(row("K1", 10, 1));
		model.addRow(row("K2", 10, 2));
		model.addRow(row("K3", 50, 3));
		assertEquals(IntegerField.of(10), index.getStatistics().getMinValue());
		assertEquals(IntegerField.of(50), index.getStatistics().getMaxValue());

		// Update K1 from 10 -> 100
		model.updRow(row("K1", 100, 1), true);
		assertEquals(IntegerField.of(10), index.getStatistics().getMinValue());
		assertEquals(IntegerField.of(100), index.getStatistics().getMaxValue());
		assertEquals(Set.of("K2"), streamKeys(BinaryCondition.Equal(Operand.of(scoreCol), Operand.of(10))));
		assertEquals(Set.of("K1"), streamKeys(BinaryCondition.Equal(Operand.of(scoreCol), Operand.of(100))));

		// Update non-indexed column keeps index consistent
		model.updRow(row("K2", 10, 99), true);
		assertEquals(Set.of("K2"), streamKeys(BinaryCondition.Equal(Operand.of(scoreCol), Operand.of(10))));

		// Delete K2 (last 10) -> min becomes 50
		model.delRow(model.getRowsModel().getRow(StringField.of("K2")));
		assertEquals(IntegerField.of(50), index.getStatistics().getMinValue());
		assertEquals(Set.of(), streamKeys(BinaryCondition.Equal(Operand.of(scoreCol), Operand.of(10))));

		// Delete remaining rows -> stats reset
		model.delRow(model.getRowsModel().getRow(StringField.of("K3")));
		model.delRow(model.getRowsModel().getRow(StringField.of("K1")));
		assertNull(index.getStatistics().getMinValue());
		assertNull(index.getStatistics().getMaxValue());
		assertTrue(index.getStatistics().isDirtyMin());
		assertTrue(index.getStatistics().isDirtyMax());
	}

	@Test
	void testNullConstantsReturnEmpty() throws Exception {
		model.addIndex(index);
		model.addRow(row("K1", 10, 1));
		model.addRow(row("K2", null, 2));

		IFilterCondition eqNull = BinaryCondition.Equal(Operand.of(scoreCol), Operand.of(IntegerField.NULL));
		IFilterCondition ltNull = BinaryCondition.LesserThan(Operand.of(scoreCol), Operand.of(IntegerField.NULL));
		IFilterCondition betweenNull = TernaryCondition.Between(Operand.of(scoreCol), Operand.of(IntegerField.NULL), Operand.of(20));

		assertEquals(0, index.estimatedCardinality(eqNull));
		assertEquals(0, index.estimatedCardinality(ltNull));
		assertEquals(0, index.estimatedCardinality(betweenNull));
		assertEquals(Set.of(), streamKeys(eqNull));
		assertEquals(Set.of(), streamKeys(ltNull));
		assertEquals(Set.of(), streamKeys(betweenNull));
	}

	// TODO: enable me
	//@Test
	void testLeftConstantBinaryComparisonMatchesFullScan() throws Exception {
		model.addIndex(index);
		model.addRow(row("K1", 5, 0));
		model.addRow(row("K2", 10, 0));
		model.addRow(row("K3", 20, 0));

		// 10 < SCORE  <==>  SCORE > 10  -> {K3}
		IFilterCondition leftConstLt = BinaryCondition.LesserThan(Operand.of(10), Operand.of(scoreCol));
		assertTrue(index.supports(leftConstLt));
		assertEquals(Set.of("K3"), streamKeys(leftConstLt));

		// 10 >= SCORE  <==>  SCORE <= 10  -> {K1, K2}
		IFilterCondition leftConstGte = BinaryCondition.GreaterThanEqual(Operand.of(10), Operand.of(scoreCol));
		assertTrue(index.supports(leftConstGte));
		assertEquals(Set.of("K1", "K2"), streamKeys(leftConstGte));
	}

	@Test
	void testEarlyConsumerStop() throws Exception {
		model.addIndex(index);
		model.addRow(row("K1", 10, 0));
		model.addRow(row("K2", 20, 0));
		model.addRow(row("K3", 30, 0));

		List<String> seen = new ArrayList<>();
		index.stream(BinaryCondition.GreaterThanEqual(Operand.of(scoreCol), Operand.of(10)), r -> {
			seen.add(r.getKeyField().toString());
			return false;
		});
		assertEquals(1, seen.size());
	}
}
