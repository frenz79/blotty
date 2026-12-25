/*
 * SPDX-License-Identifier: Apache-2.0
 * Copyright (c) 2026 Francesco Bianchi
 */
package com.blotty.core.stress;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Executors;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import com.blotty.core.DataModel;
import com.blotty.core.DataModelView;
import com.blotty.core.columns.Column;
import com.blotty.core.columns.ColumnsModel;
import com.blotty.core.indexes.HashIndex;
import com.blotty.core.indexes.RangeIndex;
import com.blotty.core.modifiers.filters.FilterExpression;
import com.blotty.core.modifiers.filters.conditions.IFilterCondition;
import com.blotty.core.modifiers.filters.conditions.Operand;
import com.blotty.core.modifiers.filters.conditions.binary.BinaryCondition;
import com.blotty.core.modifiers.filters.conditions.collection.CollectionCondition;
import com.blotty.core.modifiers.filters.conditions.ternary.TernaryCondition;
import com.blotty.core.modifiers.filters.conditions.unary.UnaryCondition;
import com.blotty.core.modifiers.filters.conditions.unary.operators.IsNotNull;
import com.blotty.core.modifiers.filters.conditions.unary.operators.IsNull;
import com.blotty.core.query.QueryDefinition;
import com.blotty.core.query.v2.QueryPlannerV2;
import com.blotty.core.rows.Row;
import com.blotty.core.storage.InMemoryRowsModel;
import com.blotty.core.types.FieldType;
import com.blotty.core.types.impl.IntegerField;
import com.blotty.core.types.impl.StringField;

class OperatorBenchmarkTest {

	private static final int ROW_COUNT = 50_000;
	private static final int WARMUP_ITERATIONS = 40;
	private static final int BENCHMARK_ITERATIONS = 10;
	private static final String[] DEPARTMENTS = { "Engineering", "Sales", "Marketing", "HR", "Finance", "Legal" };

	private static ColumnsModel columnsModel;
	private static Column colAge;
	private static Column colDept;
	private static DataModel modelNoIndex;
	private static DataModel modelWithIndex;

	@BeforeAll
	static void setUp() throws Exception {
		columnsModel = ColumnsModel.newBuilder()
				.add(Column.newBuilder("ID", true).type(FieldType.STRING_TYPE))
				.add(Column.newBuilder("AGE").type(FieldType.INTEGER_TYPE).enableStats())
				.add(Column.newBuilder("DEPARTMENT").type(FieldType.STRING_TYPE).enableStats())
				.build();

		colAge = columnsModel.getColumn("AGE");
		colDept = columnsModel.getColumn("DEPARTMENT");

		modelNoIndex = new DataModel(new InMemoryRowsModel(columnsModel), new QueryPlannerV2(), Executors.newSingleThreadScheduledExecutor());
		modelWithIndex = new DataModel(new InMemoryRowsModel(columnsModel), new QueryPlannerV2(), Executors.newSingleThreadScheduledExecutor());
		modelWithIndex.addIndex(new RangeIndex(colAge));
		modelWithIndex.addIndex(new HashIndex(colDept));

		List<Row> rows1 = new ArrayList<>(ROW_COUNT);
		for (int i = 0; i < ROW_COUNT; i++) {
			Row.Builder rb = Row.newBuilder(columnsModel)
					.set(columnsModel.getKey(), "ID-" + i);
			if (i % 100 == 0) {
				rb.setNull(colAge);
			} else {
				rb.set(colAge, 18 + (i % 60));
			}
			rb.set(colDept, DEPARTMENTS[i % DEPARTMENTS.length]);
			rows1.add(rb.build());
		}

		List<Row> rows2 = new ArrayList<>(ROW_COUNT);
		for (int i = 0; i < ROW_COUNT; i++) {
			Row.Builder rb = Row.newBuilder(columnsModel)
					.set(columnsModel.getKey(), "ID-" + i);
			if (i % 100 == 0) {
				rb.setNull(colAge);
			} else {
				rb.set(colAge, 18 + (i % 60));
			}
			rb.set(colDept, DEPARTMENTS[i % DEPARTMENTS.length]);
			rows2.add(rb.build());
		}
		
		for (int i = 0; i < ROW_COUNT; i++) {
		    modelNoIndex.addRow(rows1.get(i));
		    modelWithIndex.addRow(rows2.get(i));
		}
	}

	@Test
	void benchmarkEqual() throws Exception {
		benchmarkOperator("EQUAL (=)", BinaryCondition.Equal(Operand.of(colDept), Operand.of("Engineering")));
	}

	@Test
	void benchmarkNotEqual() throws Exception {
		benchmarkOperator("NOT EQUAL (!=)", BinaryCondition.NotEqual(Operand.of(colDept), Operand.of("Engineering")));
	}

	@Test
	void benchmarkGreaterThan() throws Exception {
		benchmarkOperator("GREATER THAN (>)", BinaryCondition.GreaterThan(Operand.of(colAge), Operand.of(IntegerField.of(65))));
	}

	@Test
	void benchmarkGreaterThanEqual() throws Exception {
		benchmarkOperator("GREATER THAN EQUAL (>=)", BinaryCondition.GreaterThanEqual(Operand.of(colAge), Operand.of(IntegerField.of(65))));
	}

	@Test
	void benchmarkLesserThan() throws Exception {
		benchmarkOperator("LESSER THAN (<)", BinaryCondition.LesserThan(Operand.of(colAge), Operand.of(IntegerField.of(25))));
	}

	@Test
	void benchmarkLesserThanEqual() throws Exception {
		benchmarkOperator("LESSER THAN EQUAL (<=)", BinaryCondition.LesserThanEqual(Operand.of(colAge), Operand.of(IntegerField.of(25))));
	}

	@Test
	void benchmarkLike() throws Exception {
		benchmarkOperator("LIKE", BinaryCondition.Like(Operand.of(colDept), Operand.of(StringField.of("Eng%"))));
	}

	@Test
	void benchmarkIn() throws Exception {
		benchmarkOperator("IN", CollectionCondition.In(
				Operand.of(colDept),
				Operand.of(StringField.of("Engineering")),
				Operand.of(StringField.of("Finance"))));
	}

	@Test
	void benchmarkNotIn() throws Exception {
		benchmarkOperator("NOT IN", CollectionCondition.NotIn(
				Operand.of(colDept),
				Operand.of(StringField.of("Engineering")),
				Operand.of(StringField.of("Finance"))));
	}

	@Test
	void benchmarkBetween() throws Exception {
		benchmarkOperator("BETWEEN", TernaryCondition.Between(
				Operand.of(colAge),
				Operand.of(IntegerField.of(30)),
				Operand.of(IntegerField.of(40))));
	}

	@Test
	void benchmarkNotBetween() throws Exception {
		benchmarkOperator("NOT BETWEEN", TernaryCondition.NotBetween(
				Operand.of(colAge),
				Operand.of(IntegerField.of(30)),
				Operand.of(IntegerField.of(40))));
	}

	@Test
	void benchmarkIsNull() throws Exception {
		benchmarkOperator("IS NULL", new UnaryCondition(Operand.of(colAge), IsNull.build()));
	}

	@Test
	void benchmarkIsNotNull() throws Exception {
		benchmarkOperator("IS NOT NULL", new UnaryCondition(Operand.of(colAge), IsNotNull.build()));
	}

	private void benchmarkOperator(String label, IFilterCondition condition) throws Exception {
		QueryDefinition query = new QueryDefinition(new FilterExpression(condition), null);

		int noIndexSize = runAndMeasure(modelNoIndex, query, WARMUP_ITERATIONS);
		long startNoIndex = System.nanoTime();
		for (int i = 0; i < BENCHMARK_ITERATIONS; i++) {
			noIndexSize = runAndMeasure(modelNoIndex, query, 1);
		}
		long noIndexMs = (System.nanoTime() - startNoIndex) / 1_000_000L;

		int withIndexSize = runAndMeasure(modelWithIndex, query, WARMUP_ITERATIONS);
		long startWithIndex = System.nanoTime();
		for (int i = 0; i < BENCHMARK_ITERATIONS; i++) {
			withIndexSize = runAndMeasure(modelWithIndex, query, 1);
		}
		long withIndexMs = (System.nanoTime() - startWithIndex) / 1_000_000L;

		assertEquals(noIndexSize, withIndexSize, "Result size mismatch for " + label);

		//Set<String> expectedKeys = extractKeys(noIndexView);
		//Set<String> actualKeys = extractKeys(withIndexView);
		//assertEquals(expectedKeys, actualKeys);
		
		System.out.printf("%-24s | rows=%d | noIndex=%d ms | withIndex=%d ms%n",
				label, noIndexSize, noIndexMs, withIndexMs);
	}

	private int runAndMeasure(DataModel model, QueryDefinition query, int iterations) throws Exception {
		int size = 0;
		for (int i = 0; i < iterations; i++) {
			DataModelView view = model.createView("bench-" + System.nanoTime(), query);
			try {
			size = view.getRowsCount();
			} finally {
				view.close();
			}
		}
		return size;
	}
}
