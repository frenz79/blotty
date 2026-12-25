/*
 * SPDX-License-Identifier: Apache-2.0
 * Copyright (c) 2026 Francesco Bianchi
 */
package com.blotty.core.query.models;

import static org.junit.jupiter.api.Assertions.assertEquals;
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
import com.blotty.core.commons.IConsumer;
import com.blotty.core.indexes.HashIndex;
import com.blotty.core.indexes.RangeIndex;
import com.blotty.core.modifiers.filters.conditions.Operand;
import com.blotty.core.modifiers.filters.conditions.binary.BinaryCondition;
import com.blotty.core.query.v2.QueryPlannerV2;
import com.blotty.core.rows.Row;
import com.blotty.core.storage.InMemoryRowsModel;
import com.blotty.core.types.FieldType;

class SetOperationsSourceTest {

	private ColumnsModel cols;
	private Column pkCol;
	private Column deptCol;
	private Column ageCol;
	private ScheduledExecutorService scheduler;
	private DataModel model;
	private HashIndex deptIndex;
	private RangeIndex ageIndex;

	@BeforeEach
	void setUp() throws Exception {
		cols = ColumnsModel.newBuilder()
				.add(Column.newBuilder("PK", true).type(FieldType.STRING_TYPE))
				.add(Column.newBuilder("DEPT").type(FieldType.STRING_TYPE))
				.add(Column.newBuilder("AGE").type(FieldType.INTEGER_TYPE))
				.build();
		pkCol = cols.getKey();
		deptCol = cols.getColumn("DEPT");
		ageCol = cols.getColumn("AGE");
		scheduler = Executors.newSingleThreadScheduledExecutor();
		model = new DataModel(new InMemoryRowsModel(cols), new QueryPlannerV2(), scheduler);
		deptIndex = new HashIndex(deptCol);
		ageIndex = new RangeIndex(ageCol);
		model.addIndex(deptIndex);
		model.addIndex(ageIndex);

		model.addRow(row("K1", "ENG", 25));
		model.addRow(row("K2", "ENG", 40));
		model.addRow(row("K3", "HR", 40));
		model.addRow(row("K4", "SALES", 50));
		model.addRow(row("K5", "SALES", 20));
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

	private Row row(String pk, String dept, int age) throws Exception {
		return Row.newBuilder(cols)
				.set(pkCol, pk)
				.set(deptCol, dept)
				.set(ageCol, age)
				.build();
	}

	private List<String> collectKeys(QuerySource source) throws Exception {
		List<String> keys = new ArrayList<>();
		source.apply(r -> {
			keys.add(r.getKeyField().toString());
			return true;
		});
		return keys;
	}

	private QuerySource listSource(List<Row> rows, int estimatedCardinality) {
		return new QuerySource(estimatedCardinality) {
			@Override
			public double estimatedCost() {
				return estimatedCardinality;
			}

			@Override
			public void apply(IConsumer<Row> consumer) throws com.blotty.core.commons.exceptions.RowsModelException, com.blotty.core.commons.exceptions.FilterExpressionException {
				for (Row r : rows) {
					if (!consumer.stream(r)) {
						return;
					}
				}
			}

			@Override
			public ExplainNode explain() {
				return new ExplainNode("LIST", "", estimatedCardinality, List.of());
			}
		};
	}

	@Test
	void testIntersectionWithEmptySource() throws Exception {
		QuerySource idx = new IndexSource(deptIndex, BinaryCondition.Equal(Operand.of(deptCol), Operand.of("ENG")));
		assertEquals(List.of(), collectKeys(new IntersectionSource(EmptySource.build(), idx)));
		assertEquals(List.of(), collectKeys(new IntersectionSource(idx, EmptySource.build())));
		assertEquals(0.0, new IntersectionSource(EmptySource.build(), idx).estimatedCost());
	}

	@Test
	void testIntersectionIndexAndIndex() throws Exception {
		QuerySource eng = new IndexSource(deptIndex, BinaryCondition.Equal(Operand.of(deptCol), Operand.of("ENG")));
		QuerySource age40 = new IndexSource(ageIndex, BinaryCondition.Equal(Operand.of(ageCol), Operand.of(40)));
		IntersectionSource inter = new IntersectionSource(eng, age40);

		assertEquals(List.of("K2"), collectKeys(inter));
		assertEquals("INTERSECTION", inter.explain().operation());
		assertEquals(2, inter.explain().children().size());
		assertTrue(inter.estimatedCost() >= 0.0 && Double.isFinite(inter.estimatedCost()));
	}

	@Test
	void testIntersectionWithFullScanAndPartialInBothOrders() throws Exception {
		QuerySource eng = new IndexSource(deptIndex, BinaryCondition.Equal(Operand.of(deptCol), Operand.of("ENG")));
		QuerySource ageGte30 = new FullScanSource(BinaryCondition.GreaterThanEqual(Operand.of(ageCol), Operand.of(30)), model);
		QuerySource agePartial = new PartialSource(BinaryCondition.GreaterThanEqual(Operand.of(ageCol), Operand.of(30)), model, 3);

		assertEquals(Set.of("K2"), new HashSet<>(collectKeys(new IntersectionSource(eng, ageGte30))));
		assertEquals(Set.of("K2"), new HashSet<>(collectKeys(new IntersectionSource(ageGte30, eng))));
		assertEquals(Set.of("K2"), new HashSet<>(collectKeys(new IntersectionSource(eng, agePartial))));
		assertEquals(Set.of("K2"), new HashSet<>(collectKeys(new IntersectionSource(agePartial, eng))));
	}

	@Test
	void testIntersectionDeduplicatesFastPath() throws Exception {
		Row k1 = model.getRowsModel().getRow(com.blotty.core.types.impl.StringField.of("K1"));
		Row k2 = model.getRowsModel().getRow(com.blotty.core.types.impl.StringField.of("K2"));
		QuerySource dupSource = listSource(List.of(k1, k1, k2), 3);
		QuerySource fullScan = new FullScanSource(BinaryCondition.Equal(Operand.of(deptCol), Operand.of("ENG")), model);

		List<String> keys = collectKeys(new IntersectionSource(dupSource, fullScan));
		assertEquals(2, keys.size(), "IntersectionSource must not emit duplicate rows on the filterable fast path");
		assertEquals(Set.of("K1", "K2"), new HashSet<>(keys));
	}

	@Test
	void testUnionWithEmptySourceAndOverlap() throws Exception {
		QuerySource eng = new IndexSource(deptIndex, BinaryCondition.Equal(Operand.of(deptCol), Operand.of("ENG")));
		QuerySource age40 = new IndexSource(ageIndex, BinaryCondition.Equal(Operand.of(ageCol), Operand.of(40)));

		assertEquals(Set.of("K1", "K2"), new HashSet<>(collectKeys(new UnionSource(EmptySource.build(), eng))));
		assertEquals(Set.of("K1", "K2"), new HashSet<>(collectKeys(new UnionSource(eng, EmptySource.build()))));

		UnionSource union = new UnionSource(eng, age40);
		List<String> keys = collectKeys(union);
		assertEquals(3, keys.size(), "Overlapping row K2 must appear only once in UNION");
		assertEquals(Set.of("K1", "K2", "K3"), new HashSet<>(keys));
		assertEquals("UNION", union.explain().operation());
		assertEquals(2, union.explain().children().size());
	}

	@Test
	void testUnionDeduplicatesEmptyFastPath() throws Exception {
		Row k1 = model.getRowsModel().getRow(com.blotty.core.types.impl.StringField.of("K1"));
		QuerySource dupSource = listSource(List.of(k1, k1), 2);
		List<String> keys = collectKeys(new UnionSource(EmptySource.build(), dupSource));
		assertEquals(1, keys.size(), "UnionSource must not emit duplicate rows on the EmptySource fast path");
	}

	@Test
	void testUnionCardinalityDoesNotOverflow() {
		QuerySource hugeLeft = listSource(List.of(), Integer.MAX_VALUE);
		QuerySource hugeRight = listSource(List.of(), 100);
		UnionSource union = new UnionSource(hugeLeft, hugeRight);
		assertTrue(union.estimatedCardinality() > 0, "UnionSource cardinality must saturate at Integer.MAX_VALUE instead of overflowing");
		assertEquals(Integer.MAX_VALUE, union.estimatedCardinality());
	}

	@Test
	void testEarlyConsumerStopOnIntersectionAndUnion() throws Exception {
		QuerySource eng = new IndexSource(deptIndex, BinaryCondition.Equal(Operand.of(deptCol), Operand.of("ENG")));
		QuerySource all = new FullScanSource(null, model);

		List<String> interSeen = new ArrayList<>();
		new IntersectionSource(eng, all).apply(r -> {
			interSeen.add(r.getKeyField().toString());
			return false;
		});
		assertEquals(1, interSeen.size());

		List<String> unionSeen = new ArrayList<>();
		new UnionSource(eng, all).apply(r -> {
			unionSeen.add(r.getKeyField().toString());
			return false;
		});
		assertEquals(1, unionSeen.size());
	}
}
