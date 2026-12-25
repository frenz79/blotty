/*
 * SPDX-License-Identifier: Apache-2.0
 * Copyright (c) 2026 Francesco Bianchi
 */
package com.blotty.core.functions;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.blotty.core.DataModel;
import com.blotty.core.columns.Column;
import com.blotty.core.columns.ColumnsModel;
import com.blotty.core.query.v2.QueryPlannerV2;
import com.blotty.core.rows.Row;
import com.blotty.core.storage.InMemoryRowsModel;
import com.blotty.core.types.FieldType;
import com.blotty.core.types.IGenericField;
import com.blotty.core.types.impl.IntegerField;
import com.blotty.core.types.impl.StringField;

class FunctionsRegistryTest {

	private ScheduledExecutorService scheduler;

	@BeforeEach
	void setUp() {
		scheduler = Executors.newSingleThreadScheduledExecutor();
	}

	@AfterEach
	void tearDown() {
		scheduler.shutdownNow();
		try {
			scheduler.awaitTermination(5, TimeUnit.SECONDS);
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		}
	}

	private static FunctionHandler doubleValHandler(String id, AtomicInteger counter) {
		return FunctionHandler.newBuilder(id, (row, cm) -> {
			if (counter != null) {
				counter.incrementAndGet();
			}
			int v = ((IntegerField) row.getField(cm.getColumn("VAL"))).getValue();
			return IntegerField.of(v * 2);
		})
		.dependsOn("VAL")
		.recomputeOnRowChange(false)
		.build();
	}

	@Test
	void testInitializeRegistersFunctionAndRejectsDoubleInit() throws Exception {
		ColumnsModel cm = ColumnsModel.newBuilder()
				.add(Column.newBuilder("PK", true).type(FieldType.STRING_TYPE))
				.add(Column.newBuilder("VAL").type(FieldType.INTEGER_TYPE))
				.add(Column.newBuilder("DBL").type(FieldType.INTEGER_TYPE).computable(doubleValHandler("DBL_FUNC", null)).build())
				.build();

		DataModel model = new DataModel(new InMemoryRowsModel(cm), new QueryPlannerV2(), scheduler);
		FunctionsRegistry registry = model.getFunctionsRegistry();

		assertTrue(registry.hasFunctions());
		assertNotNull(registry.getFunc("DBL_FUNC"));
		assertThrows(IllegalArgumentException.class, () -> registry.initialize(cm));

		model.close();
		assertFalse(registry.hasFunctions());
	}

	@Test
	void testDuplicateFunctionIdRejected() throws Exception {
		ColumnsModel cm = ColumnsModel.newBuilder()
				.add(Column.newBuilder("PK", true).type(FieldType.STRING_TYPE))
				.add(Column.newBuilder("VAL").type(FieldType.INTEGER_TYPE))
				.add(Column.newBuilder("C1").type(FieldType.INTEGER_TYPE).computable(doubleValHandler("DUP_ID", null)).build())
				.add(Column.newBuilder("C2").type(FieldType.INTEGER_TYPE).computable(doubleValHandler("DUP_ID", null)).build())
				.build();

		assertThrows(IllegalArgumentException.class, () ->
			new DataModel(new InMemoryRowsModel(cm), new QueryPlannerV2(), scheduler));
	}

	@Test
	void testPeriodicFunctionExecutesAndStopsOnClose() throws Exception {
		CountDownLatch latch = new CountDownLatch(1);
		AtomicInteger runs = new AtomicInteger(0);

		FunctionHandler periodic = FunctionHandler.newBuilder("PERIODIC_FUNC", (row, cm) -> {
			runs.incrementAndGet();
			latch.countDown();
			int v = ((IntegerField) row.getField(cm.getColumn("VAL"))).getValue();
			return IntegerField.of(v + 10);
		})
		.dependsOn("VAL")
		.periodic(Duration.ofSeconds(1))
		.build();

		ColumnsModel cm = ColumnsModel.newBuilder()
				.add(Column.newBuilder("PK", true).type(FieldType.STRING_TYPE))
				.add(Column.newBuilder("VAL").type(FieldType.INTEGER_TYPE))
				.add(Column.newBuilder("RES").type(FieldType.INTEGER_TYPE).computable(periodic).build())
				.build();

		DataModel model = new DataModel(new InMemoryRowsModel(cm), new QueryPlannerV2(), scheduler);
		model.addRow(Row.newBuilder(cm).set("PK", "K1").set(cm.getColumn("VAL"), 5).build());

		assertTrue(latch.await(5, TimeUnit.SECONDS), "Periodic function must execute within timeout");
		assertEquals(IntegerField.of(15), model.getRowsModel().getRow(StringField.of("K1")).getField(cm.getColumn("RES")));

		model.close();
		int runsAfterClose = runs.get();
		Thread.sleep(150);
		assertEquals(runsAfterClose, runs.get(), "Periodic function must not run after model.close()");
	}

	@Test
	void testErrorsAreTracedInRegistry() throws Exception {
		FunctionHandler failing = FunctionHandler.newBuilder("FAIL_FUNC", (row, cm) -> {
			throw new RuntimeException("boom");
		})
		.dependsOn("VAL")
		.recomputeAlways()
		.build();

		ColumnsModel cm = ColumnsModel.newBuilder()
				.add(Column.newBuilder("PK", true).type(FieldType.STRING_TYPE))
				.add(Column.newBuilder("VAL").type(FieldType.INTEGER_TYPE))
				.add(Column.newBuilder("ERR").type(FieldType.INTEGER_TYPE).computable(failing).build())
				.build();

		DataModel model = new DataModel(new InMemoryRowsModel(cm), new QueryPlannerV2(), scheduler);
		model.addRow(Row.newBuilder(cm).set("PK", "K1").set(cm.getColumn("VAL"), 1).build());

		assertFalse(model.getFunctionsRegistry().getLastComputeErrors().isEmpty(),
				"Exception thrown by compute function must be recorded in FunctionsRegistry");
		assertEquals("boom", model.getFunctionsRegistry().getLastComputeErrors().get(0).exception().getMessage());
		model.close();
	}

	@Test
	void testWrongReturnTypeErrorIsTracedInRegistry() throws Exception {
		FunctionHandler wrongType = FunctionHandler.newBuilder("WRONG_TYPE_FUNC", (row, cm) ->
			(IGenericField<?>) StringField.of("not-an-int"))
		.dependsOn("VAL")
		.recomputeAlways()
		.build();

		ColumnsModel cm = ColumnsModel.newBuilder()
				.add(Column.newBuilder("PK", true).type(FieldType.STRING_TYPE))
				.add(Column.newBuilder("VAL").type(FieldType.INTEGER_TYPE))
				.add(Column.newBuilder("ERR").type(FieldType.INTEGER_TYPE).computable(wrongType).build())
				.build();

		DataModel model = new DataModel(new InMemoryRowsModel(cm), new QueryPlannerV2(), scheduler);
		model.addRow(Row.newBuilder(cm).set("PK", "K1").set(cm.getColumn("VAL"), 1).build());

		assertFalse(model.getFunctionsRegistry().getLastComputeErrors().isEmpty(),
				"Wrong return type error must be recorded in FunctionsRegistry");
		model.close();
	}
}
