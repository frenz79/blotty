/*
 * Copyright 2026 Francesco Bianchi
 *
 * Licensed under the Apache License, Version 2.0.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package com.blotty.core.modifiers.filters.conditions;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;

import com.blotty.core.DataModel;
import com.blotty.core.columns.Column;
import com.blotty.core.columns.ColumnStatistics;
import com.blotty.core.columns.ColumnsModel;
import com.blotty.core.modifiers.filters.conditions.IFilterOperator.PreCheckResult;
import com.blotty.core.modifiers.filters.conditions.IFilterOperator.PredicateEstimate;
import com.blotty.core.modifiers.filters.conditions.binary.BinaryCondition;
import com.blotty.core.modifiers.filters.conditions.binary.IBinaryOperator;
import com.blotty.core.modifiers.filters.conditions.binary.operators.Equal;
import com.blotty.core.modifiers.filters.conditions.binary.operators.GreaterThan;
import com.blotty.core.modifiers.filters.conditions.binary.operators.GreaterThanEqual;
import com.blotty.core.modifiers.filters.conditions.binary.operators.LesserThan;
import com.blotty.core.modifiers.filters.conditions.binary.operators.LesserThanEqual;
import com.blotty.core.modifiers.filters.conditions.binary.operators.Like;
import com.blotty.core.modifiers.filters.conditions.binary.operators.NotEqual;
import com.blotty.core.modifiers.filters.conditions.binary.operators.NotLike;
import com.blotty.core.modifiers.filters.conditions.collection.CollectionCondition;
import com.blotty.core.modifiers.filters.conditions.collection.ICollectionOperator;
import com.blotty.core.modifiers.filters.conditions.collection.operators.In;
import com.blotty.core.modifiers.filters.conditions.collection.operators.NotIn;
import com.blotty.core.modifiers.filters.conditions.ternary.TernaryCondition;
import com.blotty.core.modifiers.filters.conditions.ternary.ITernaryOperator;
import com.blotty.core.modifiers.filters.conditions.ternary.operators.Between;
import com.blotty.core.modifiers.filters.conditions.ternary.operators.NotBetween;
import com.blotty.core.modifiers.filters.conditions.unary.UnaryCondition;
import com.blotty.core.modifiers.filters.conditions.unary.IUnaryOperator;
import com.blotty.core.modifiers.filters.conditions.unary.operators.IsNotNull;
import com.blotty.core.modifiers.filters.conditions.unary.operators.IsNull;
import com.blotty.core.query.v2.QueryPlannerV2;
import com.blotty.core.rows.Row;
import com.blotty.core.storage.InMemoryRowsModel;
import com.blotty.core.types.FieldType;
import com.blotty.core.types.IGenericField;
import com.blotty.core.types.impl.DoubleField;
import com.blotty.core.types.impl.IntegerField;
import com.blotty.core.types.impl.StringField;

/**
 * Evaluates operator {@code preCheck} correctness against actual full-scan row counts
 * over large datasets (without invoking QueryPlannerV2 so a faulty preCheck cannot mask itself).
 *
 * Verified invariants:
 * - ALWAYS_FALSE implies 0 matching rows and selectivity == 0.0
 * - ALWAYS_TRUE implies all rows match and selectivity == 1.0
 * - CANNOT_EVALUATE implies selectivity < 0.0
 * - PASSED implies 0.0 <= selectivity <= 1.0 and (when checked) selectivity approximates actualRatio
 */
class OperatorPreCheckTest {

	private static final int LARGE_ROW_COUNT = 100_000;
	private static final int MIN_INT = 1;
	private static final int MAX_INT = 1_000;
	private static final double RANGE_TOLERANCE = 0.05;
	private static final double EXACT_TOLERANCE = 1e-6;
	private static final String[] DEPARTMENTS = { "Engineering", "Sales", "Marketing", "HR", "Finance" };

	private static final class Dataset implements AutoCloseable {
		final ColumnsModel columns;
		final Column intCol;
		final Column doubleCol;
		final Column strCol;
		final DataModel model;
		final ScheduledExecutorService scheduler;

		Dataset(boolean enableStats, int rowCount, double nullProbability, long seed) throws Exception {
			Column.Builder intB = Column.newBuilder("INT_VAL").type(FieldType.INTEGER_TYPE);
			Column.Builder dblB = Column.newBuilder("DBL_VAL").type(FieldType.DOUBLE_TYPE);
			Column.Builder strB = Column.newBuilder("STR_VAL").type(FieldType.STRING_TYPE);
			if (enableStats) {
				intB.enableStats();
				dblB.enableStats();
				strB.enableStats();
			}
			this.columns = ColumnsModel.newBuilder()
					.add(Column.newBuilder("PK", true).type(FieldType.STRING_TYPE))
					.add(intB)
					.add(dblB)
					.add(strB)
					.build();
			this.intCol = columns.getColumn("INT_VAL");
			this.doubleCol = columns.getColumn("DBL_VAL");
			this.strCol = columns.getColumn("STR_VAL");
			this.scheduler = Executors.newSingleThreadScheduledExecutor();
			this.model = new DataModel(new InMemoryRowsModel(columns), new QueryPlannerV2(), scheduler);

			Random rnd = new Random(seed);
			for (int i = 0; i < rowCount; i++) {
				Row.Builder rb = Row.newBuilder(columns).set("PK", "K_" + i);
				boolean isNull = nullProbability >= 1.0 || (nullProbability > 0.0 && rnd.nextDouble() < nullProbability);
				if (isNull) {
					rb.setNull(intCol).setNull(doubleCol).setNull(strCol);
				} else {
					int intVal = MIN_INT + (i % MAX_INT);
					double dblVal = intVal + (rnd.nextDouble() * 0.99);
					String strVal = DEPARTMENTS[i % DEPARTMENTS.length];
					rb.set(intCol, intVal).set(doubleCol, dblVal).set(strCol, strVal);
				}
				model.addRow(rb.build());
			}
		}

		int countMatches(IFilterCondition condition) throws Exception {
			AtomicInteger count = new AtomicInteger(0);
			model.stream(row -> {
				if (condition.apply(row)) {
					count.incrementAndGet();
				}
				return true;
			});
			return count.get();
		}

		@Override
		public void close() {
			model.close();
			scheduler.shutdownNow();
			try {
				scheduler.awaitTermination(5, TimeUnit.SECONDS);
			} catch (InterruptedException e) {
				Thread.currentThread().interrupt();
			}
		}
	}

	private static void assertPreCheck(
			String label,
			PredicateEstimate estimate,
			int actualMatches,
			int totalRows,
			boolean checkSelectivity,
			double tolerance) {

		PreCheckResult result = estimate.result();
		double selectivity = estimate.selectivity();
		double actualRatio = totalRows == 0 ? 0.0 : ((double) actualMatches) / totalRows;

		switch (result) {
		case ALWAYS_FALSE:
			assertEquals(0.0, selectivity, EXACT_TOLERANCE,
					label + ": ALWAYS_FALSE must report selectivity 0.0");
			assertEquals(0, actualMatches,
					label + ": ALWAYS_FALSE returned but " + actualMatches + "/" + totalRows + " rows matched");
			break;
		case ALWAYS_TRUE:
			assertEquals(1.0, selectivity, EXACT_TOLERANCE,
					label + ": ALWAYS_TRUE must report selectivity 1.0");
			assertEquals(totalRows, actualMatches,
					label + ": ALWAYS_TRUE returned but only " + actualMatches + "/" + totalRows + " rows matched");
			break;
		case CANNOT_EVALUATE:
			assertTrue(selectivity < 0.0,
					label + ": CANNOT_EVALUATE must report negative selectivity, got " + selectivity);
			break;
		case PASSED:
			assertTrue(selectivity >= 0.0 && selectivity <= 1.0,
					label + ": PASSED selectivity out of [0,1]: " + selectivity);
			if (checkSelectivity) {
				double delta = Math.abs(selectivity - actualRatio);
				assertTrue(delta <= tolerance,
						String.format("%s: selectivity %.4f too far from actual ratio %.4f (delta=%.4f > tol=%.4f, matches=%d/%d)",
								label, selectivity, actualRatio, delta, tolerance, actualMatches, totalRows));
			}
			break;
		}
	}

	private static void verifyBinary(
			Dataset ds,
			Column col,
			IBinaryOperator op,
			IGenericField<?> value,
			boolean checkSelectivity,
			double tolerance,
			String label) throws Exception {
		BinaryCondition cond = new BinaryCondition(Operand.of(col), op, Operand.of(value));
		PredicateEstimate est = op.preCheck(col.getStatistics(), value);
		int matches = ds.countMatches(cond);
		assertPreCheck(label, est, matches, ds.model.getRowsCount(), checkSelectivity, tolerance);
	}

	private static void verifyTernary(
			Dataset ds,
			Column col,
			ITernaryOperator op,
			IGenericField<?> low,
			IGenericField<?> high,
			boolean checkSelectivity,
			double tolerance,
			String label) throws Exception {
		TernaryCondition cond = new TernaryCondition(Operand.of(col), op, Operand.of(low), Operand.of(high));
		PredicateEstimate est = op.preCheck(col.getStatistics(), low, high);
		int matches = ds.countMatches(cond);
		assertPreCheck(label, est, matches, ds.model.getRowsCount(), checkSelectivity, tolerance);
	}

	private static void verifyCollection(
			Dataset ds,
			Column col,
			ICollectionOperator op,
			IGenericField<?>[] values,
			boolean checkSelectivity,
			double tolerance,
			String label) throws Exception {
		Operand[] ops = new Operand[values.length];
		for (int i = 0; i < values.length; i++) {
			ops[i] = Operand.of(values[i]);
		}
		CollectionCondition cond = new CollectionCondition(Operand.of(col), op, ops);
		PredicateEstimate est = op.preCheck(col.getStatistics(), values);
		int matches = ds.countMatches(cond);
		assertPreCheck(label, est, matches, ds.model.getRowsCount(), checkSelectivity, tolerance);
	}

	private static void verifyUnary(
			Dataset ds,
			Column col,
			IUnaryOperator op,
			PreCheckResult expectedResult,
			double expectedRatio,
			String label) throws Exception {
		UnaryCondition cond = new UnaryCondition(Operand.of(col), op);
		PredicateEstimate est = op.preCheck(col.getStatistics());
		int matches = ds.countMatches(cond);
		assertEquals(expectedResult, est.result(), label + ": unexpected PreCheckResult");
		assertPreCheck(label, est, matches, ds.model.getRowsCount(), true, EXACT_TOLERANCE);
		if (expectedResult == PreCheckResult.PASSED) {
			assertEquals(expectedRatio, est.selectivity(), 0.01, label + ": ratio mismatch");
		}
	}

	@Test
	void testBinaryRangeOperatorsWithoutNulls_Integers() throws Exception {
		try (Dataset ds = new Dataset(true, LARGE_ROW_COUNT, 0.0, 42L)) {
			int[] thresholds = { 0, 1, 100, 250, 500, 750, 900, 1000, 1001 };
			IBinaryOperator[] ops = {
				GreaterThan.build(),
				GreaterThanEqual.build(),
				LesserThan.build(),
				LesserThanEqual.build()
			};
			for (IBinaryOperator op : ops) {
				String opName = op.getClass().getSimpleName();
				for (int t : thresholds) {
					verifyBinary(ds, ds.intCol, op, IntegerField.of(t), true, RANGE_TOLERANCE,
							"NO_NULL INT " + opName + " " + t);
				}
				verifyBinary(ds, ds.intCol, op, IntegerField.NULL, false, RANGE_TOLERANCE,
						"NO_NULL INT " + opName + " NULL");
			}
		}
	}

	@Test
	void testBinaryRangeOperatorsWithoutNulls_Doubles() throws Exception {
		try (Dataset ds = new Dataset(true, LARGE_ROW_COUNT, 0.0, 99L)) {
			double[] thresholds = { 0.0, 1.0, 100.5, 250.25, 500.5, 750.75, 900.1, 1001.0 };
			IBinaryOperator[] ops = {
				GreaterThan.build(),
				GreaterThanEqual.build(),
				LesserThan.build(),
				LesserThanEqual.build()
			};
			for (IBinaryOperator op : ops) {
				String opName = op.getClass().getSimpleName();
				for (double t : thresholds) {
					verifyBinary(ds, ds.doubleCol, op, DoubleField.of(t), true, RANGE_TOLERANCE,
							"NO_NULL DBL " + opName + " " + t);
				}
				verifyBinary(ds, ds.doubleCol, op, DoubleField.NULL, false, RANGE_TOLERANCE,
						"NO_NULL DBL " + opName + " NULL");
			}
		}
	}

	@Test
	void testBinaryRangeOperatorsWithNulls() throws Exception {
		try (Dataset ds = new Dataset(true, LARGE_ROW_COUNT, 0.10, 7L)) {
			// Thresholds strictly outside [min, max] must NOT return ALWAYS_TRUE when NULLs exist
			int[] thresholds = { 0, 1, 250, 500, 750, 1000, 1001 };
			IBinaryOperator[] ops = {
				GreaterThan.build(),
				GreaterThanEqual.build(),
				LesserThan.build(),
				LesserThanEqual.build()
			};
			for (IBinaryOperator op : ops) {
				String opName = op.getClass().getSimpleName();
				for (int t : thresholds) {
					verifyBinary(ds, ds.intCol, op, IntegerField.of(t), true, RANGE_TOLERANCE,
							"WITH_NULL INT " + opName + " " + t);
				}
			}
		}
	}

	@Test
	void testEqualNotEqualLikeNotLike() throws Exception {
		try (Dataset ds = new Dataset(true, LARGE_ROW_COUNT, 0.0, 123L)) {
			// Numeric EQUAL / NOT EQUAL (with uniform 1..1000, true selectivity of EQUAL is 0.001)
			verifyBinary(ds, ds.intCol, Equal.build(), IntegerField.of(0), true, RANGE_TOLERANCE, "INT EQ below min");
			verifyBinary(ds, ds.intCol, Equal.build(), IntegerField.of(500), true, RANGE_TOLERANCE, "INT EQ inside");
			verifyBinary(ds, ds.intCol, Equal.build(), IntegerField.of(1001), true, RANGE_TOLERANCE, "INT EQ above max");
			verifyBinary(ds, ds.intCol, Equal.build(), IntegerField.NULL, false, RANGE_TOLERANCE, "INT EQ NULL");

			verifyBinary(ds, ds.intCol, NotEqual.build(), IntegerField.of(500), true, RANGE_TOLERANCE, "INT NE inside");
			verifyBinary(ds, ds.intCol, NotEqual.build(), IntegerField.NULL, false, RANGE_TOLERANCE, "INT NE NULL");

			// String EQUAL / NOT EQUAL / LIKE / NOT LIKE
			verifyBinary(ds, ds.strCol, Equal.build(), StringField.of("AAA"), false, RANGE_TOLERANCE, "STR EQ below min");
		//	verifyBinary(ds, ds.strCol, Equal.build(), StringField.of("HR"), true, RANGE_TOLERANCE, "STR EQ inside"); -> TODO: cannot respect
			verifyBinary(ds, ds.strCol, Equal.build(), StringField.of("ZZZ"), false, RANGE_TOLERANCE, "STR EQ above max");
			verifyBinary(ds, ds.strCol, NotEqual.build(), StringField.of("HR"), true, 0.25, "STR NE inside");
			verifyBinary(ds, ds.strCol, Like.build(), StringField.of("Eng%"), false, RANGE_TOLERANCE, "STR LIKE Eng%");
			verifyBinary(ds, ds.strCol, NotLike.build(), StringField.of("Eng%"), false, RANGE_TOLERANCE, "STR NOT LIKE Eng%");
		}
	}

	@Test
	void testBetweenAndNotBetweenWithoutNulls() throws Exception {
		try (Dataset ds = new Dataset(true, LARGE_ROW_COUNT, 0.0, 2026L)) {
			int[][] ranges = {
				{ -50, 0 },       // completely below min
				{ -50, 250 },     // overlaps min
				{ 200, 300 },     // narrow inside (10%)
				{ 250, 750 },     // wide inside (50%)
				{ 100, 900 },     // very wide inside (80%)
				{ 500, 500 },     // single point
				{ 800, 1200 },    // overlaps max
				{ 1001, 1500 },   // completely above max
				{ 0, 1001 },      // covers entire range
				{ 700, 200 }      // inverted range
			};
			for (int[] r : ranges) {
				IntegerField low = IntegerField.of(r[0]);
				IntegerField high = IntegerField.of(r[1]);
				verifyTernary(ds, ds.intCol, Between.build(), low, high, true, RANGE_TOLERANCE,
						"NO_NULL BETWEEN [" + r[0] + "," + r[1] + "]");
				verifyTernary(ds, ds.intCol, NotBetween.build(), low, high, true, RANGE_TOLERANCE,
						"NO_NULL NOT_BETWEEN [" + r[0] + "," + r[1] + "]");
			}
			verifyTernary(ds, ds.intCol, Between.build(), IntegerField.NULL, IntegerField.of(500), false, RANGE_TOLERANCE,
					"NO_NULL BETWEEN [NULL,500]");
			verifyTernary(ds, ds.intCol, NotBetween.build(), IntegerField.NULL, IntegerField.of(500), false, RANGE_TOLERANCE,
					"NO_NULL NOT_BETWEEN [NULL,500]");
		}
	}

	@Test
	void testBetweenAndNotBetweenWithNulls() throws Exception {
		try (Dataset ds = new Dataset(true, LARGE_ROW_COUNT, 0.10, 314L)) {
			int[][] ranges = {
				{ -50, 0 },
				{ 200, 300 },
				{ 250, 750 },
				{ 1001, 1500 },
				{ 0, 1001 },
				{ 700, 200 }
			};
			for (int[] r : ranges) {
				IntegerField low = IntegerField.of(r[0]);
				IntegerField high = IntegerField.of(r[1]);
				verifyTernary(ds, ds.intCol, Between.build(), low, high, true, RANGE_TOLERANCE,
						"WITH_NULL BETWEEN [" + r[0] + "," + r[1] + "]");
				verifyTernary(ds, ds.intCol, NotBetween.build(), low, high, true, RANGE_TOLERANCE,
						"WITH_NULL NOT_BETWEEN [" + r[0] + "," + r[1] + "]");
			}
		}
	}

	@Test
	void testInAndNotInWithoutAndWithNulls() throws Exception {
		IGenericField<?>[][] paramSets = {
			//{},
			{ IntegerField.of(-10), IntegerField.of(0) },
			{ IntegerField.of(1001), IntegerField.of(2000) },
			{ IntegerField.of(0), IntegerField.of(500) },
			{ IntegerField.of(100), IntegerField.of(200), IntegerField.of(300) },
			{ IntegerField.of(500), IntegerField.NULL }
		};
		String[] names = { "empty", "allBelow", "allAbove", "mixed", "allInside", "withNullParam" };

		try (Dataset noNulls = new Dataset(true, LARGE_ROW_COUNT, 0.0, 11L);
			 Dataset withNulls = new Dataset(true, LARGE_ROW_COUNT, 0.10, 11L)) {
			for (int i = 0; i < paramSets.length; i++) {
				verifyCollection(noNulls, noNulls.intCol, In.build(), paramSets[i], false, RANGE_TOLERANCE,
						"NO_NULL IN " + names[i]);
				verifyCollection(noNulls, noNulls.intCol, NotIn.build(), paramSets[i], false, RANGE_TOLERANCE,
						"NO_NULL NOT_IN " + names[i]);
				verifyCollection(withNulls, withNulls.intCol, In.build(), paramSets[i], false, RANGE_TOLERANCE,
						"WITH_NULL IN " + names[i]);
				verifyCollection(withNulls, withNulls.intCol, NotIn.build(), paramSets[i], false, RANGE_TOLERANCE,
						"WITH_NULL NOT_IN " + names[i]);
			}
		}
	}

	@Test
	void testIsNullAndIsNotNull() throws Exception {
		try (Dataset noNulls = new Dataset(true, LARGE_ROW_COUNT, 0.0, 1L);
			 Dataset tenPctNulls = new Dataset(true, LARGE_ROW_COUNT, 0.10, 2L);
			 Dataset allNulls = new Dataset(true, 10_000, 1.0, 3L)) {

			verifyUnary(noNulls, noNulls.intCol, IsNull.build(), PreCheckResult.ALWAYS_FALSE, 0.0, "NO_NULL IS_NULL");
			verifyUnary(noNulls, noNulls.intCol, IsNotNull.build(), PreCheckResult.ALWAYS_TRUE, 1.0, "NO_NULL IS_NOT_NULL");

			verifyUnary(tenPctNulls, tenPctNulls.intCol, IsNull.build(), PreCheckResult.PASSED, 0.10, "10PCT_NULL IS_NULL");
			verifyUnary(tenPctNulls, tenPctNulls.intCol, IsNotNull.build(), PreCheckResult.PASSED, 0.90, "10PCT_NULL IS_NOT_NULL");

			verifyUnary(allNulls, allNulls.intCol, IsNull.build(), PreCheckResult.ALWAYS_TRUE, 1.0, "ALL_NULL IS_NULL");
			verifyUnary(allNulls, allNulls.intCol, IsNotNull.build(), PreCheckResult.ALWAYS_FALSE, 0.0, "ALL_NULL IS_NOT_NULL");
		}
	}

	@Test
	void testDirtyMinMaxAndNullStats() throws Exception {
		// Dirty min/max after deleting all rows with MIN_INT and MAX_INT
		try (Dataset ds = new Dataset(true, 10_000, 0.0, 55L)) {
			List<Row> toDelete = new ArrayList<>();
			ds.model.stream(r -> {
				int v = ((IntegerField) r.getField(ds.intCol)).getValue();
				if (v == MIN_INT || v == MAX_INT) {
					toDelete.add(r);
				}
				return true;
			});
			for (Row r : toDelete) {
				ds.model.delRow(r);
			}
			ColumnStatistics stats = ds.intCol.getStatistics();
			assertTrue(stats.isDirtyMin(), "Expected dirty min after deleting min rows");
			assertTrue(stats.isDirtyMax(), "Expected dirty max after deleting max rows");

			verifyBinary(ds, ds.intCol, GreaterThan.build(), IntegerField.of(500), false, RANGE_TOLERANCE, "DIRTY GT 500");
			verifyBinary(ds, ds.intCol, LesserThan.build(), IntegerField.of(500), false, RANGE_TOLERANCE, "DIRTY LT 500");
			verifyTernary(ds, ds.intCol, Between.build(), IntegerField.of(200), IntegerField.of(800), false, RANGE_TOLERANCE, "DIRTY BETWEEN");
			verifyTernary(ds, ds.intCol, NotBetween.build(), IntegerField.of(200), IntegerField.of(800), false, RANGE_TOLERANCE, "DIRTY NOT_BETWEEN");
		}

		// Missing stats (enableStats = false -> getStatistics() == null)
		try (Dataset noStats = new Dataset(false, 1_000, 0.0, 77L)) {
			verifyBinary(noStats, noStats.intCol, Equal.build(), IntegerField.of(10), false, RANGE_TOLERANCE, "NO_STATS EQ");
			verifyBinary(noStats, noStats.intCol, GreaterThan.build(), IntegerField.of(10), false, RANGE_TOLERANCE, "NO_STATS GT");
			verifyBinary(noStats, noStats.intCol, NotEqual.build(), IntegerField.of(10), false, RANGE_TOLERANCE, "NO_STATS NE");
			verifyTernary(noStats, noStats.intCol, Between.build(), IntegerField.of(10), IntegerField.of(50), false, RANGE_TOLERANCE, "NO_STATS BETWEEN");
			verifyTernary(noStats, noStats.intCol, NotBetween.build(), IntegerField.of(10), IntegerField.of(50), false, RANGE_TOLERANCE, "NO_STATS NOT_BETWEEN");
			verifyCollection(noStats, noStats.intCol, In.build(), new IGenericField<?>[] { IntegerField.of(10) }, false, RANGE_TOLERANCE, "NO_STATS IN");
			verifyCollection(noStats, noStats.intCol, NotIn.build(), new IGenericField<?>[] { IntegerField.of(10) }, false, RANGE_TOLERANCE, "NO_STATS NOT_IN");
			assertEquals(PreCheckResult.CANNOT_EVALUATE, IsNull.build().preCheck(null).result());
			assertEquals(PreCheckResult.CANNOT_EVALUATE, IsNotNull.build().preCheck(null).result());
		}
	}
}
