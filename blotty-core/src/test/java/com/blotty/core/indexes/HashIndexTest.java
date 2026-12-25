/*
 * SPDX-License-Identifier: Apache-2.0
 * Copyright (c) 2026 Francesco Bianchi
 */
package com.blotty.core.indexes;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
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
import com.blotty.core.modifiers.filters.conditions.unary.UnaryCondition;
import com.blotty.core.modifiers.filters.conditions.unary.operators.IsNull;
import com.blotty.core.query.v2.QueryPlannerV2;
import com.blotty.core.rows.Row;
import com.blotty.core.storage.InMemoryRowsModel;
import com.blotty.core.types.FieldType;
import com.blotty.core.types.impl.StringField;

class HashIndexTest {

	private ColumnsModel cols;
	private Column pkCol;
	private Column deptCol;
	private Column roleCol;
	private ScheduledExecutorService scheduler;
	private DataModel model;
	private HashIndex index;

	@BeforeEach
	void setUp() throws Exception {
		cols = ColumnsModel.newBuilder()
				.add(Column.newBuilder("PK", true).type(FieldType.STRING_TYPE))
				.add(Column.newBuilder("DEPT").type(FieldType.STRING_TYPE))
				.add(Column.newBuilder("ROLE").type(FieldType.STRING_TYPE))
				.build();
		pkCol = cols.getKey();
		deptCol = cols.getColumn("DEPT");
		roleCol = cols.getColumn("ROLE");
		scheduler = Executors.newSingleThreadScheduledExecutor();
		model = new DataModel(new InMemoryRowsModel(cols), new QueryPlannerV2(), scheduler);
		index = new HashIndex(deptCol);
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

	private Row row(String pk, String dept, String role) throws Exception {
		Row.Builder rb = Row.newBuilder(cols).set(pkCol, pk);
		if (dept == null) {
			rb.setNull(deptCol);
		} else {
			rb.set(deptCol, dept);
		}
		rb.set(roleCol, role);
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

	private List<String> streamKeysList(IFilterCondition condition) throws Exception {
		List<String> keys = new ArrayList<>();
		index.stream(condition, r -> {
			keys.add(r.getKeyField().toString());
			return true;
		});
		return keys;
	}

	@Test
	void testSupports() {
		assertTrue(index.supports(BinaryCondition.Equal(Operand.of(deptCol), Operand.of("ENG"))));
		assertTrue(index.supports(BinaryCondition.Equal(Operand.of("ENG"), Operand.of(deptCol))));
		assertTrue(index.supports(CollectionCondition.In(Operand.of(deptCol), Operand.of("ENG"), Operand.of("HR"))));

		assertFalse(index.supports(BinaryCondition.NotEqual(Operand.of(deptCol), Operand.of("ENG"))));
		assertFalse(index.supports(BinaryCondition.LesserThan(Operand.of(deptCol), Operand.of("ENG"))));
		assertFalse(index.supports(BinaryCondition.Equal(Operand.of(deptCol), Operand.of(roleCol))));
		assertFalse(index.supports(BinaryCondition.Equal(Operand.of(roleCol), Operand.of("ENG"))));
		assertFalse(index.supports(CollectionCondition.NotIn(Operand.of(deptCol), Operand.of("ENG"))));
		assertFalse(index.supports(CollectionCondition.In(Operand.of(deptCol), Operand.of(roleCol))));
		assertFalse(index.supports(new UnaryCondition(Operand.of(deptCol), IsNull.build())));
	}

	@Test
	void testBuildOnPrePopulatedModelAndDistinctStats() throws Exception {
		model.addRow(row("K1", "ENG", "DEV"));
		model.addRow(row("K2", "ENG", "QA"));
		model.addRow(row("K3", "HR", "MGR"));
		model.addRow(row("K4", "SALES", "REP"));

		model.addIndex(index);

		assertEquals(3, index.getStatistics().getDistinctValues());

		IFilterCondition eqEng = BinaryCondition.Equal(Operand.of(deptCol), Operand.of("ENG"));
		assertEquals(2, index.estimatedCardinality(eqEng));
		assertEquals(Set.of("K1", "K2"), streamKeys(eqEng));

		IFilterCondition eqMissing = BinaryCondition.Equal(Operand.of(deptCol), Operand.of("LEGAL"));
		assertEquals(0, index.estimatedCardinality(eqMissing));
		assertEquals(Set.of(), streamKeys(eqMissing));
	}

	@Test
	void testInsertUpdateDeleteMaintainDuplicatesAndStats() throws Exception {
		model.addIndex(index);

		model.addRow(row("K1", "ENG", "DEV"));
		model.addRow(row("K2", "ENG", "QA"));
		model.addRow(row("K3", "HR", "MGR"));
		assertEquals(2, index.getStatistics().getDistinctValues());

		// Move K1 from ENG -> SALES
		model.updRow(row("K1", "SALES", "DEV"), true);
		assertEquals(3, index.getStatistics().getDistinctValues());
		assertEquals(Set.of("K2"), streamKeys(BinaryCondition.Equal(Operand.of(deptCol), Operand.of("ENG"))));
		assertEquals(Set.of("K1"), streamKeys(BinaryCondition.Equal(Operand.of(deptCol), Operand.of("SALES"))));

		// Update non-indexed column
		model.updRow(row("K2", "ENG", "LEAD"), true);
		assertEquals(Set.of("K2"), streamKeys(BinaryCondition.Equal(Operand.of(deptCol), Operand.of("ENG"))));

		// Delete K2 (removes ENG bucket)
		model.delRow(model.getRowsModel().getRow(StringField.of("K2")));
		assertEquals(2, index.getStatistics().getDistinctValues());
		assertEquals(Set.of(), streamKeys(BinaryCondition.Equal(Operand.of(deptCol), Operand.of("ENG"))));

		model.delRow(model.getRowsModel().getRow(StringField.of("K1")));
		model.delRow(model.getRowsModel().getRow(StringField.of("K3")));
		assertEquals(0, index.getStatistics().getDistinctValues());
	}

	@Test
	void testNullLookupReturnsEmpty() throws Exception {
		model.addIndex(index);
		model.addRow(row("K1", null, "DEV"));
		model.addRow(row("K2", "ENG", "QA"));

		IFilterCondition eqNull = BinaryCondition.Equal(Operand.of(deptCol), Operand.of(StringField.NULL));
		assertEquals(0, index.estimatedCardinality(eqNull));
		assertEquals(Set.of(), streamKeys(eqNull));
	}

	@Test
	void testInWithMultipleAndDuplicateConstants() throws Exception {
		model.addIndex(index);
		model.addRow(row("K1", "ENG", "DEV"));
		model.addRow(row("K2", "ENG", "QA"));
		model.addRow(row("K3", "HR", "MGR"));
		model.addRow(row("K4", "SALES", "REP"));

		// Fewer than 4 params (List path in CollectionCondition) with duplicate "ENG"
		IFilterCondition inDup = CollectionCondition.In(
				Operand.of(deptCol),
				Operand.of("ENG"),
				Operand.of("ENG"),
				Operand.of("HR"));
		List<String> list = streamKeysList(inDup);
		assertEquals(3, list.size(), "Duplicate constants in IN must not emit duplicate rows");
		assertEquals(Set.of("K1", "K2", "K3"), new HashSet<>(list));
		assertEquals(3, index.estimatedCardinality(inDup));
	}

	@Test
	void testEarlyConsumerStop() throws Exception {
		model.addIndex(index);
		model.addRow(row("K1", "ENG", "DEV"));
		model.addRow(row("K2", "ENG", "QA"));
		model.addRow(row("K3", "ENG", "LEAD"));

		List<String> seen = new ArrayList<>();
		index.stream(BinaryCondition.Equal(Operand.of(deptCol), Operand.of("ENG")), r -> {
			seen.add(r.getKeyField().toString());
			return false;
		});
		assertEquals(1, seen.size());
	}
}
