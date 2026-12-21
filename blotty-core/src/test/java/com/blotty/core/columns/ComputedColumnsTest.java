/*
 * Copyright 2026 Francesco Bianchi
 *
 * Licensed under the Apache License, Version 2.0.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package com.blotty.core.columns;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;

import com.blotty.core.DataModel;
import com.blotty.core.commons.exceptions.ColumnsModelException;
import com.blotty.core.commons.exceptions.RowsModelException;
import com.blotty.core.functions.ComputeFunc;
import com.blotty.core.functions.FunctionHandler;
import com.blotty.core.indexes.HashIndex;
import com.blotty.core.query.v2.QueryPlannerV2;
import com.blotty.core.rows.Row;
import com.blotty.core.storage.InMemoryRowsModel;
import com.blotty.core.types.FieldType;
import com.blotty.core.types.IGenericField;
import com.blotty.core.types.impl.DoubleField;
import com.blotty.core.types.impl.StringField;

class ComputedColumnsTest {

	private FunctionHandler midPriceFunc() {
		return midPriceFunc(null, false);
	}

	private FunctionHandler midPriceFunc(AtomicInteger counter, boolean recomputeAlways) {
		FunctionHandler.Builder builder = FunctionHandler.newBuilder("MID_PRICE_FUNC", new ComputeFunc<IGenericField<?>>() {

			@Override
			public IGenericField<?> compute(IGenericField<?>[] rowValues, ColumnsModel colsModel) {
				if (counter != null) {
					counter.incrementAndGet();
				}
				IGenericField<?> bidPrice = rowValues[colsModel.getColumn("BID").getId()];
				IGenericField<?> askPrice = rowValues[colsModel.getColumn("ASK").getId()];
				return DoubleField.of(mean(bidPrice.asBigDecimal(), askPrice.asBigDecimal()));
			}

			private double mean(BigDecimal a, BigDecimal b) {
				return a.add(b).divide(BigDecimal.valueOf(2)).doubleValue();
			}
		})
		.dependsOn("BID", "ASK")
		.memoizable(true);

		if (recomputeAlways) {
			builder.recomputeAlways();
		} else {
			builder.recomputeOnRowChange(false);
		}
		return builder.build();
	}

	@Test
	void testComputedColumnBuilderAndModelValidation() throws Exception {
		assertThrows(ColumnsModelException.class, () ->
			Column.newBuilder("MID")
				.type(FieldType.DOUBLE_TYPE)
				.enableStats()
				.computable(midPriceFunc())
				.build()
		);

		assertThrows(ColumnsModelException.class, () ->
			Column.newBuilder("MID")
				.type(FieldType.DOUBLE_TYPE)
				.cacheable()
				.computable(midPriceFunc())
				.build()
		);

		assertThrows(IllegalArgumentException.class, () ->
			FunctionHandler.newBuilder("NO_DEPS", (vals, cm) -> DoubleField.of(0.0))
				.recomputeOnRowChange(false)
				.build()
		);

		ColumnsModel unknownDepCols = ColumnsModel.newBuilder()
			.add(Column.newBuilder("PK", true).type(FieldType.STRING_TYPE))
			.add(Column.newBuilder("BID").type(FieldType.DOUBLE_TYPE))
			.add(Column.newBuilder("MID")
				.type(FieldType.DOUBLE_TYPE)
				.computable(midPriceFunc())
				.build())
			.build();
		assertThrows(ColumnsModelException.class, () ->
			new DataModel(null, new InMemoryRowsModel(unknownDepCols), new QueryPlannerV2(), Executors.newSingleThreadScheduledExecutor() )
		);

		FunctionHandler derivedFunc = FunctionHandler.newBuilder("DERIVED_FUNC", (vals, cm) -> DoubleField.of(0.0))
			.dependsOn("MID")
			.recomputeOnRowChange(false)
			.build();
		ColumnsModel chainedComputedCols = ColumnsModel.newBuilder()
			.add(Column.newBuilder("PK", true).type(FieldType.STRING_TYPE))
			.add(Column.newBuilder("BID").type(FieldType.DOUBLE_TYPE))
			.add(Column.newBuilder("ASK").type(FieldType.DOUBLE_TYPE))
			.add(Column.newBuilder("MID")
				.type(FieldType.DOUBLE_TYPE)
				.computable(midPriceFunc())
				.build())
			.add(Column.newBuilder("DERIVED")
				.type(FieldType.DOUBLE_TYPE)
				.computable(derivedFunc)
				.build())
			.build();
		assertThrows(ColumnsModelException.class, () ->
			new DataModel(new InMemoryRowsModel(chainedComputedCols), new QueryPlannerV2(), Executors.newSingleThreadScheduledExecutor())
		);
	}

	@Test
	void testRecomputeOnlyWhenDependencyChangesWithTrackChanges() throws Exception {
		AtomicInteger computeCount = new AtomicInteger(0);

		ColumnsModel cols = ColumnsModel.newBuilder()
			.add(Column.newBuilder("PK", true).type(FieldType.STRING_TYPE))
			.add(Column.newBuilder("BID").type(FieldType.DOUBLE_TYPE))
			.add(Column.newBuilder("ASK").type(FieldType.DOUBLE_TYPE))
			.add(Column.newBuilder("NOTE").type(FieldType.STRING_TYPE))
			.add(Column.newBuilder("MID")
				.type(FieldType.DOUBLE_TYPE)
				.computable(midPriceFunc(computeCount, false))
				.build())
			.build();

		assertTrue(cols.hasComputedColumns());
		assertEquals(1, cols.getComputedColumns().size());

		DataModel model = new DataModel(new InMemoryRowsModel(cols), new QueryPlannerV2(), Executors.newSingleThreadScheduledExecutor());
		Row initial = Row.newBuilder(cols)
			.set("PK", "EURUSD")
			.set(cols.getColumn("BID"), 1.10)
			.set(cols.getColumn("ASK"), 1.20)
			.set("NOTE", "v1")
			.build();
		model.addRow(initial);
		assertEquals(1, computeCount.get());
		assertEquals(DoubleField.of(1.15), model.getRow(0).getFields()[cols.getColumn("MID").getId()]);

		// Unrelated column update should NOT trigger recomputation
		Row unrelatedUpdate = Row.newBuilder(cols)
			.set("PK", "EURUSD")
			.set(cols.getColumn("BID"), 1.10)
			.set(cols.getColumn("ASK"), 1.20)
			.set("NOTE", "v2")
			.set(cols.getColumn("MID"), 1.15)
			.build();
		model.updRow(unrelatedUpdate, true);
		assertEquals(1, computeCount.get());
		assertEquals(DoubleField.of(1.15), model.getRow(0).getFields()[cols.getColumn("MID").getId()]);

		// Dependency column update SHOULD trigger recomputation
		Row depUpdate = Row.newBuilder(cols)
			.set("PK", "EURUSD")
			.set(cols.getColumn("BID"), 1.30)
			.set(cols.getColumn("ASK"), 1.50)
			.set("NOTE", "v2")
			.build();
		model.updRow(depUpdate, true);
		assertEquals(2, computeCount.get());
		assertEquals(2, cols.getColumn("MID").getComputeFunction().getExecMetrics().getExecCounter());
		assertEquals(DoubleField.of(1.40), model.getRow(0).getFields()[cols.getColumn("MID").getId()]);
	}

	@Test
	void testRecomputeAlwaysWhenTrackChangesDisabled() throws Exception {
		AtomicInteger computeCount = new AtomicInteger(0);

		ColumnsModel cols = ColumnsModel.newBuilder()
			.add(Column.newBuilder("PK", true).type(FieldType.STRING_TYPE))
			.add(Column.newBuilder("BID").type(FieldType.DOUBLE_TYPE))
			.add(Column.newBuilder("ASK").type(FieldType.DOUBLE_TYPE))
			.add(Column.newBuilder("NOTE").type(FieldType.STRING_TYPE))
			.add(Column.newBuilder("MID")
				.type(FieldType.DOUBLE_TYPE)
				.computable(midPriceFunc(computeCount, true))
				.build())
			.build();

		DataModel model = new DataModel(new InMemoryRowsModel(cols), new QueryPlannerV2(), Executors.newSingleThreadScheduledExecutor());
		model.addRow(Row.newBuilder(cols)
			.set("PK", "GBPUSD")
			.set(cols.getColumn("BID"), 1.20)
			.set(cols.getColumn("ASK"), 1.40)
			.set("NOTE", "v1")
			.build());
		assertEquals(1, computeCount.get());

		// Even when only NOTE changes and trackChanges=false, recomputeAlways() recomputes on every update
		model.updRow(Row.newBuilder(cols)
			.set("PK", "GBPUSD")
			.set(cols.getColumn("BID"), 1.20)
			.set(cols.getColumn("ASK"), 1.40)
			.set("NOTE", "v2")
			.build(), false);

		assertEquals(2, computeCount.get());
		IGenericField<?> mid = model.getRowsModel().getRow(StringField.of("GBPUSD")).getFields()[cols.getColumn("MID").getId()];
		assertEquals(DoubleField.of(1.30), mid);
	}

	@Test
	void testUpdRowWithTrackChangesDisabledAndIndexThrows() throws Exception {
		ColumnsModel cols = ColumnsModel.newBuilder()
			.add(Column.newBuilder("PK", true).type(FieldType.STRING_TYPE))
			.add(Column.newBuilder("BID").type(FieldType.DOUBLE_TYPE))
			.add(Column.newBuilder("ASK").type(FieldType.DOUBLE_TYPE))
			.add(Column.newBuilder("MID")
				.type(FieldType.DOUBLE_TYPE)
				.computable(midPriceFunc())
				.build())
			.build();

		DataModel model = new DataModel(new InMemoryRowsModel(cols), new QueryPlannerV2(), Executors.newSingleThreadScheduledExecutor());
		model.addIndex(new HashIndex(cols.getColumn("BID")));
		model.addRow(Row.newBuilder(cols)
			.set("PK", "USDJPY")
			.set(cols.getColumn("BID"), 150.0)
			.set(cols.getColumn("ASK"), 152.0)
			.build());

		assertThrows(RowsModelException.class, () ->
			model.updRow(Row.newBuilder(cols)
				.set("PK", "USDJPY")
				.set(cols.getColumn("BID"), 151.0)
				.set(cols.getColumn("ASK"), 153.0)
				.build(), false)
		);
	}
}
