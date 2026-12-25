/*
 * SPDX-License-Identifier: Apache-2.0
 * Copyright (c) 2026 Francesco Bianchi
 */
package com.blotty.core.query;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;

import com.blotty.core.DataModel;
import com.blotty.core.columns.Column;
import com.blotty.core.columns.ColumnsModel;
import com.blotty.core.indexes.HashIndex;
import com.blotty.core.indexes.RangeIndex;
import com.blotty.core.modifiers.filters.FilterExpression;
import com.blotty.core.modifiers.filters.conditions.AndCondition;
import com.blotty.core.modifiers.filters.conditions.IFilterCondition;
import com.blotty.core.modifiers.filters.conditions.NotCondition;
import com.blotty.core.modifiers.filters.conditions.Operand;
import com.blotty.core.modifiers.filters.conditions.OrCondition;
import com.blotty.core.modifiers.filters.conditions.binary.BinaryCondition;
import com.blotty.core.modifiers.filters.conditions.collection.CollectionCondition;
import com.blotty.core.modifiers.filters.conditions.ternary.TernaryCondition;
import com.blotty.core.modifiers.filters.conditions.unary.UnaryCondition;
import com.blotty.core.modifiers.filters.conditions.unary.operators.IsNotNull;
import com.blotty.core.modifiers.filters.conditions.unary.operators.IsNull;
import com.blotty.core.query.v2.QueryPlannerV2;
import com.blotty.core.rows.Row;
import com.blotty.core.storage.InMemoryRowsModel;
import com.blotty.core.types.FieldType;
import com.blotty.core.types.impl.IntegerField;
import com.blotty.core.types.impl.StringField;

/**
 * Deterministic randomized differential test comparing:
 * 1. Direct full-scan evaluation (row -> condition.apply(row))
 * 2. QueryPlannerV2 with HashIndex + RangeIndex + ColumnStatistics
 * 3. QueryOptimizer + QueryPlannerV2 with HashIndex + RangeIndex + ColumnStatistics
 *
 * Datasets include NULLs, duplicates, boundary values, updates, and deletes.
 */
class QueryDifferentialTest {

	private static final long SEED = 20261225L;
	private static final int INITIAL_ROWS = 600;
	private static final int UPDATE_COUNT = 180;
	private static final int DELETE_COUNT = 120;
	private static final int QUERY_COUNT = 250;

	private static final int[] INT_BOUNDARIES = {
		Integer.MIN_VALUE, Integer.MIN_VALUE + 1, -100, -1, 0, 1, 10, 50, 100, Integer.MAX_VALUE - 1, Integer.MAX_VALUE
	};
	private static final String[] STRING_POOL = {
		"", "A", "ALPHA", "BETA", "GAMMA", "ENG", "HR", "SALES", "Z", "alpha"
	};

	private static ColumnsModel createSchema(boolean enableStats) throws Exception {
		Column.Builder intCol = Column.newBuilder("VAL").type(FieldType.INTEGER_TYPE);
		Column.Builder strCol = Column.newBuilder("DEPT").type(FieldType.STRING_TYPE);
		Column.Builder flagCol = Column.newBuilder("ACTIVE").type(FieldType.BOOLEAN_TYPE);
		if (enableStats) {
			intCol.enableStats();
			strCol.enableStats();
			flagCol.enableStats();
		}
		return ColumnsModel.newBuilder()
				.add(Column.newBuilder("PK", true).type(FieldType.STRING_TYPE))
				.add(intCol)
				.add(strCol)
				.add(flagCol)
				.build();
	}

	private static Row randomRow(ColumnsModel cm, String pk, Random rnd) throws Exception {
		Row.Builder rb = Row.newBuilder(cm).set(cm.getKey(), pk);

		if (rnd.nextDouble() < 0.15) {
			rb.setNull(cm.getColumn("VAL"));
		} else if (rnd.nextDouble() < 0.25) {
			rb.set(cm.getColumn("VAL"), INT_BOUNDARIES[rnd.nextInt(INT_BOUNDARIES.length)]);
		} else {
			rb.set(cm.getColumn("VAL"), rnd.nextInt(25) - 5); // heavy duplicates in [-5, 19]
		}

		if (rnd.nextDouble() < 0.15) {
			rb.setNull(cm.getColumn("DEPT"));
		} else {
			rb.set(cm.getColumn("DEPT"), STRING_POOL[rnd.nextInt(STRING_POOL.length)]);
		}

		if (rnd.nextDouble() < 0.10) {
			rb.setNull(cm.getColumn("ACTIVE"));
		} else {
			rb.set(cm.getColumn("ACTIVE"), rnd.nextBoolean());
		}

		return rb.build();
	}

	private static IFilterCondition randomLeaf(ColumnsModel cm, Random rnd) {
		Column valCol = cm.getColumn("VAL");
		Column deptCol = cm.getColumn("DEPT");
		Column activeCol = cm.getColumn("ACTIVE");

		int pick = rnd.nextInt(16);
		switch (pick) {
		case 0:
			return BinaryCondition.Equal(Operand.of(valCol), randomIntOperand(rnd));
		case 1:
			return BinaryCondition.NotEqual(Operand.of(valCol), randomIntOperand(rnd));
		case 2:
			return BinaryCondition.LesserThan(Operand.of(valCol), randomIntOperand(rnd));
		case 3:
			return BinaryCondition.LesserThanEqual(Operand.of(valCol), randomIntOperand(rnd));
		case 4:
			return BinaryCondition.GreaterThan(Operand.of(valCol), randomIntOperand(rnd));
		case 5:
			return BinaryCondition.GreaterThanEqual(Operand.of(valCol), randomIntOperand(rnd));
		case 6:
			return BinaryCondition.LesserThan(randomIntOperand(rnd), Operand.of(valCol)); // left-constant
		case 7:
			return BinaryCondition.Equal(Operand.of(deptCol), randomStringOperand(rnd));
		case 8:
			return BinaryCondition.NotEqual(Operand.of(deptCol), randomStringOperand(rnd));
		case 9:
			return BinaryCondition.Equal(Operand.of(activeCol), Operand.of(rnd.nextBoolean()));
		case 10:
			return TernaryCondition.Between(Operand.of(valCol), randomIntOperand(rnd), randomIntOperand(rnd));
		case 11:
			return TernaryCondition.NotBetween(Operand.of(valCol), randomIntOperand(rnd), randomIntOperand(rnd));
		case 12:
			return CollectionCondition.In(Operand.of(deptCol), randomStringOperands(rnd, 1 + rnd.nextInt(4)));
		case 13:
			return CollectionCondition.NotIn(Operand.of(deptCol), randomStringOperands(rnd, 1 + rnd.nextInt(4)));
		case 14:
			return rnd.nextBoolean()
					? new UnaryCondition(Operand.of(valCol), IsNull.build())
					: new UnaryCondition(Operand.of(deptCol), IsNull.build());
		default:
			return rnd.nextBoolean()
					? new UnaryCondition(Operand.of(valCol), IsNotNull.build())
					: new UnaryCondition(Operand.of(deptCol), IsNotNull.build());
		}
	}

	private static IFilterCondition randomCondition(ColumnsModel cm, Random rnd, int depth) {
		if (depth <= 0 || rnd.nextDouble() < 0.35) {
			return randomLeaf(cm, rnd);
		}
		int kind = rnd.nextInt(3);
		if (kind == 0) {
			return new AndCondition(randomCondition(cm, rnd, depth - 1), randomCondition(cm, rnd, depth - 1));
		} else if (kind == 1) {
			return new OrCondition(randomCondition(cm, rnd, depth - 1), randomCondition(cm, rnd, depth - 1));
		} else {
			return new NotCondition(randomCondition(cm, rnd, depth - 1));
		}
	}

	private static Operand randomIntOperand(Random rnd) {
		if (rnd.nextDouble() < 0.10) {
			return Operand.of(IntegerField.NULL);
		}
		if (rnd.nextDouble() < 0.30) {
			return Operand.of(INT_BOUNDARIES[rnd.nextInt(INT_BOUNDARIES.length)]);
		}
		return Operand.of(rnd.nextInt(30) - 10);
	}

	private static Operand randomStringOperand(Random rnd) {
		if (rnd.nextDouble() < 0.10) {
			return Operand.of(StringField.NULL);
		}
		return Operand.of(STRING_POOL[rnd.nextInt(STRING_POOL.length)]);
	}

	private static List<Operand> randomStringOperands(Random rnd, int count) {
		List<Operand> ops = new ArrayList<>(count);
		for (int i = 0; i < count; i++) {
			ops.add(randomStringOperand(rnd));
		}
		return ops;
	}

	private static Set<String> fullScanKeys(DataModel model, IFilterCondition condition) throws Exception {
		Set<String> keys = new HashSet<>();
		model.stream(row -> {
			if (condition.apply(row)) {
				keys.add(row.getKeyField().toString());
			}
			return true;
		});
		return keys;
	}

	private static Set<String> executePlanKeys(QueryPlan plan) throws Exception {
		Set<String> keys = new HashSet<>();
		IFilterCondition residual = plan.getResidualFilter();
		plan.getSource().apply(row -> {
			if (residual == null || residual.apply(row)) {
				keys.add(row.getKeyField().toString());
			}
			return true;
		});
		return keys;
	}

	private static void runDifferentialChecks(
			DataModel model,
			ColumnsModel cm,
			QueryPlannerV2 planner,
			QueryOptimizer optimizer,
			Random rnd,
			String phase) throws Exception {

		for (int q = 0; q < QUERY_COUNT; q++) {
			IFilterCondition condition = randomCondition(cm, rnd, 3);
			QueryDefinition query = new QueryDefinition(new FilterExpression(condition), null);

			Set<String> expected = fullScanKeys(model, condition);
			QueryPlan indexedPlan = planner.plan(query, model);
			Set<String> indexed = executePlanKeys(indexedPlan);
			final int qq = q;
			 
			assertEquals(expected, indexed,
					() -> String.format("[%s q=%d] Indexed plan mismatch for %s (plan=%s)",
							phase, qq, condition, indexedPlan.getSource().explain()));

			QueryDefinition optimizedQuery = optimizer.optimize(query);
			QueryPlan optimizedPlan = planner.plan(optimizedQuery, model);
			Set<String> optimized = executePlanKeys(optimizedPlan);

			assertEquals(expected, optimized,
					() -> String.format("[%s q=%d] Optimizer+V2 mismatch for %s -> optimized=%s (plan=%s)",
							phase, qq, condition, optimizedQuery.getFilter().getRoot(), optimizedPlan.getSource().explain()));
		}
	}

	// TODO: enable me
	//@Test
	void testDifferentialAcrossInsertsUpdatesAndDeletes() throws Exception {
		Random rnd = new Random(SEED);
		ColumnsModel cm = createSchema(true);
		ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor();
		try {
			QueryPlannerV2 planner = new QueryPlannerV2();
			QueryOptimizer optimizer = new QueryOptimizer();
			DataModel model = new DataModel(new InMemoryRowsModel(cm), planner, scheduler);

			model.addIndex(new HashIndex(cm.getColumn("DEPT")));
			model.addIndex(new RangeIndex(cm.getColumn("VAL")));
			model.addIndex(new HashIndex(cm.getColumn("ACTIVE")));

			for (int i = 0; i < INITIAL_ROWS; i++) {
				model.addRow(randomRow(cm, "R_" + i, rnd));
			}

			// Phase 1: after initial inserts (NULLs, duplicates, boundary values)
			runDifferentialChecks(model, cm, planner, optimizer, rnd, "AFTER_INSERTS");

			// Phase 2: after updates (changing indexed columns, NULL <-> non-NULL, boundaries)
			for (int i = 0; i < UPDATE_COUNT; i++) {
				int idx = rnd.nextInt(INITIAL_ROWS);
				model.updRow(randomRow(cm, "R_" + idx, rnd), true);
			}
			runDifferentialChecks(model, cm, planner, optimizer, rnd, "AFTER_UPDATES");

			// Phase 3: after deletes (creating dirty min/max and shrinking duplicate buckets)
			Set<Integer> deleted = new HashSet<>();
			while (deleted.size() < DELETE_COUNT) {
				int idx = rnd.nextInt(INITIAL_ROWS);
				if (deleted.add(idx)) {
					Row existing = model.getRowsModel().getRow(StringField.of("R_" + idx));
					model.delRow(existing);
				}
			}
			runDifferentialChecks(model, cm, planner, optimizer, rnd, "AFTER_DELETES");

			model.close();
		} finally {
			scheduler.shutdownNow();
			scheduler.awaitTermination(5, TimeUnit.SECONDS);
		}
	}

	@Test
	void testOptimizerPreservesLimit() throws Exception {
		ColumnsModel cm = createSchema(true);
		QueryDefinition original = new QueryDefinition(
				new FilterExpression(BinaryCondition.Equal(Operand.of(cm.getColumn("DEPT")), Operand.of("ENG"))),
				null,
				25);
		QueryDefinition optimized = new QueryOptimizer().optimize(original);
		assertEquals(25, optimized.getLimit(), "QueryOptimizer.optimize must preserve LIMIT");
	}
}
