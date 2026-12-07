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
import java.math.RoundingMode;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;

import com.blotty.core.DataModel;
import com.blotty.core.commons.exceptions.ColumnsModelException;
import com.blotty.core.commons.exceptions.RowsModelException;
import com.blotty.core.indexes.HashIndex;
import com.blotty.core.query.v2.QueryPlannerV2;
import com.blotty.core.rows.Row;
import com.blotty.core.storage.InMemoryRowsModel;
import com.blotty.core.types.FieldType;
import com.blotty.core.types.IGenericField;
import com.blotty.core.types.impl.DoubleField;
import com.blotty.core.types.impl.StringField;

class ComputedColumnsTest {

	private static ComputeFunc<DoubleField> midPriceFunc(AtomicInteger invocations) {
		return (rowValues, colsModel) -> {
			if (invocations != null) {
				invocations.incrementAndGet();
			}
			BigDecimal bid = rowValues[colsModel.getColumn("BID").getId()].asBigDecimal();
			BigDecimal ask = rowValues[colsModel.getColumn("ASK").getId()].asBigDecimal();
			return DoubleField.of( bid.add(ask).divide(BigDecimal.valueOf(2.0), RoundingMode.HALF_UP).doubleValue() );
		};
	}

	@Test
	void testComputedColumnBuilderAndModelValidation() throws Exception {
		assertThrows(ColumnsModelException.class, () ->
			Column.newBuilder("MID")
				.type(FieldType.DOUBLE_TYPE)
				.enableStats()
				.computable("mid", midPriceFunc(null))
				.dependsOn("BID", "ASK")
				.build()
				.build()
		);

		assertThrows(ColumnsModelException.class, () ->
			Column.newBuilder("MID")
				.type(FieldType.DOUBLE_TYPE)
				.cacheable()
				.computable("mid", midPriceFunc(null))
				.dependsOn("BID", "ASK")
				.build()
				.build()
		);

		assertThrows(ColumnsModelException.class, () ->
			Column.newBuilder("MID")
				.type(FieldType.DOUBLE_TYPE)
				.computable("mid", midPriceFunc(null))
				.build()
				.build()
		);

		assertThrows(ColumnsModelException.class, () ->
			ColumnsModel.newBuilder()
				.add(Column.newBuilder("PK", true).type(FieldType.STRING_TYPE))
				.add(Column.newBuilder("BID").type(FieldType.DOUBLE_TYPE))
				.add(Column.newBuilder("MID")
					.type(FieldType.DOUBLE_TYPE)
					.computable("mid", midPriceFunc(null))
					.dependsOn("BID", "UNKNOWN")
					.build())
				.build()
		);

		assertThrows(ColumnsModelException.class, () ->
			ColumnsModel.newBuilder()
				.add(Column.newBuilder("PK", true).type(FieldType.STRING_TYPE))
				.add(Column.newBuilder("BID").type(FieldType.DOUBLE_TYPE))
				.add(Column.newBuilder("ASK").type(FieldType.DOUBLE_TYPE))
				.add(Column.newBuilder("MID")
					.type(FieldType.DOUBLE_TYPE)
					.computable("mid", midPriceFunc(null))
					.dependsOn("BID", "ASK")
					.build())
				.add(Column.newBuilder("DERIVED")
					.type(FieldType.DOUBLE_TYPE)
					.computable("derived", (vals, cm) -> DoubleField.of(0.0))
					.dependsOn("MID")
					.build())
				.build()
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
				.computable("mid", midPriceFunc(computeCount))
				.dependsOn("BID", "ASK")
				.build())
			.build();

		assertTrue(cols.hasComputedColumns());
		assertEquals(1, cols.getComputedColumns().size());

		DataModel model = new DataModel(new InMemoryRowsModel(cols), new QueryPlannerV2());
		Row initial = Row.newBuilder(cols)
			.set("PK", "EURUSD")
			.set(cols.getColumn("BID"), 1.10)
			.set(cols.getColumn("ASK"), 1.20)
			.set("NOTE", "v1")
			.set(cols.getColumn("MID"), 1.15)
			.build();
		model.addRow(initial);

		// Unrelated column update should NOT trigger recomputation
		Row unrelatedUpdate = Row.newBuilder(cols)
			.set("PK", "EURUSD")
			.set(cols.getColumn("BID"), 1.10)
			.set(cols.getColumn("ASK"), 1.20)
			.set("NOTE", "v2")
			.set(cols.getColumn("MID"), 1.15)
			.build();
		model.updRow(unrelatedUpdate, true);
		assertEquals(0, computeCount.get());
		assertEquals(DoubleField.of(1.15), model.getRow(0).getFields()[cols.getColumn("MID").getId()]);

		// Dependency column update SHOULD trigger recomputation
		Row depUpdate = Row.newBuilder(cols)
			.set("PK", "EURUSD")
			.set(cols.getColumn("BID"), 1.30)
			.set(cols.getColumn("ASK"), 1.50)
			.set("NOTE", "v2")
			.build();
		model.updRow(depUpdate, true);
		assertEquals(1, computeCount.get());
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
				.computable("mid", midPriceFunc(computeCount))
				.dependsOn("BID", "ASK")
				.build())
			.build();

		DataModel model = new DataModel(new InMemoryRowsModel(cols), new QueryPlannerV2());
		model.addRow(Row.newBuilder(cols)
			.set("PK", "GBPUSD")
			.set(cols.getColumn("BID"), 1.20)
			.set(cols.getColumn("ASK"), 1.40)
			.set("NOTE", "v1")
			.build());

		// Even when only NOTE changes, trackChanges=false recomputes all computed columns
		model.updRow(Row.newBuilder(cols)
			.set("PK", "GBPUSD")
			.set(cols.getColumn("BID"), 1.20)
			.set(cols.getColumn("ASK"), 1.40)
			.set("NOTE", "v2")
			.build(), false);

		assertEquals(1, computeCount.get());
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
				.computable("mid", midPriceFunc(null))
				.dependsOn("BID", "ASK")
				.build())
			.build();

		DataModel model = new DataModel(new InMemoryRowsModel(cols), new QueryPlannerV2());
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
