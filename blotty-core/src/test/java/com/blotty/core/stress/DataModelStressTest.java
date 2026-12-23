/*
 * SPDX-License-Identifier: Apache-2.0
 * Copyright (c) 2026 Francesco Bianchi
 */
package com.blotty.core.stress;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.util.HashSet;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;

import com.blotty.core.DataModel;
import com.blotty.core.DataModelView;
import com.blotty.core.columns.Column;
import com.blotty.core.columns.ColumnStatistics;
import com.blotty.core.columns.ColumnsModel;
import com.blotty.core.commons.IConsumer;
import com.blotty.core.commons.exceptions.RowsModelException;
import com.blotty.core.functions.ComputeFunc;
import com.blotty.core.functions.FunctionHandler;
import com.blotty.core.indexes.HashIndex;
import com.blotty.core.indexes.RangeIndex;
import com.blotty.core.modifiers.filters.FilterExpression;
import com.blotty.core.modifiers.filters.conditions.Operand;
import com.blotty.core.modifiers.filters.conditions.OrCondition;
import com.blotty.core.modifiers.filters.conditions.binary.BinaryCondition;
import com.blotty.core.modifiers.filters.conditions.ternary.TernaryCondition;
import com.blotty.core.modifiers.sorters.SorterConditionChain;
import com.blotty.core.modifiers.sorters.SorterExpression;
import com.blotty.core.parsers.SQLQueryParser;
import com.blotty.core.query.QueryDefinition;
import com.blotty.core.query.v2.QueryPlannerV2;
import com.blotty.core.rows.Row;
import com.blotty.core.storage.InMemoryRowsModel;
import com.blotty.core.types.FieldType;
import com.blotty.core.types.IGenericField;
import com.blotty.core.types.impl.BooleanField;
import com.blotty.core.types.impl.DoubleField;
import com.blotty.core.types.impl.IntegerField;
import com.blotty.core.types.impl.StringField;

@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
public class DataModelStressTest {

	private static ColumnsModel columnsModel;
	private static final String[] DEPARTMENTS = { "Engineering", "Sales", "Marketing", "HR", "Finance", "Legal" };
	private static final String[] FIRST_NAMES = { "Alice", "Bob", "Charlie", "David", "Emma", "Frank", "Grace", "Henry" };
	private static final String[] LAST_NAMES = { "Smith", "Johnson", "Williams", "Brown", "Jones", "Miller", "Davis" };

	@BeforeAll
	static void initModel() throws Exception {
		columnsModel = createColumnsModel(false);
	}

	private static ColumnsModel createColumnsModel(boolean enableStats) throws Exception {
		Column.Builder ageBuilder = Column.newBuilder("AGE").type(FieldType.INTEGER_TYPE);
		Column.Builder salaryBuilder = Column.newBuilder("SALARY").type(FieldType.DOUBLE_TYPE);
		Column.Builder deptBuilder = Column.newBuilder("DEPARTMENT").type(FieldType.STRING_TYPE);
		if (enableStats) {
			ageBuilder.enableStats();
			salaryBuilder.enableStats();
			deptBuilder.enableStats();
		}
		return ColumnsModel.newBuilder()
				.add(Column.newBuilder("ID", true).type(FieldType.STRING_TYPE))
				.add(Column.newBuilder("FIRST_NAME").type(FieldType.STRING_TYPE))
				.add(Column.newBuilder("LAST_NAME").type(FieldType.STRING_TYPE))
				.add(ageBuilder)
				.add(salaryBuilder)
				.add(Column.newBuilder("ACTIVE").type(FieldType.BOOLEAN_TYPE))
				.add(deptBuilder)
				.build();
	}

	private static Row createSampleRow(ColumnsModel cm, String id, int index) throws Exception {
		return createSampleRow(cm, id, index, false);
	}

	private static Row createSampleRow(ColumnsModel cm, String id, int index, boolean withNulls) throws Exception {
		Random rnd = new Random(index);
		String firstName = FIRST_NAMES[rnd.nextInt(FIRST_NAMES.length)];
		String lastName = LAST_NAMES[rnd.nextInt(LAST_NAMES.length)];
		int age = 20 + (index % 50);
		double salary = 30000.0 + ((index * 37) % 70000);
		boolean active = (index % 2 == 0);
		String dept = DEPARTMENTS[index % DEPARTMENTS.length];

		Row.Builder builder = Row.newBuilder(cm)
				.set(cm.getKey(), id)
				.set(cm.getColumn("FIRST_NAME"), firstName)
				.set(cm.getColumn("LAST_NAME"), lastName)
				.set(cm.getColumn("SALARY"), salary)
				.set(cm.getColumn("ACTIVE"), active);

		if (withNulls && index % 50 == 0) {
			builder.setNull(cm.getColumn("AGE"));
		} else {
			builder.set(cm.getColumn("AGE"), age);
		}

		if (withNulls && index % 75 == 0) {
			builder.setNull(cm.getColumn("DEPARTMENT"));
		} else {
			builder.set(cm.getColumn("DEPARTMENT"), dept);
		}

		return builder.build();
	}

	private static void shutdownQuietly(ExecutorService executor) {
		if (executor == null) {
			return;
		}
		executor.shutdownNow();
		try {
			executor.awaitTermination(5, TimeUnit.SECONDS);
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		}
	}

	private static double throughput(int operations, long elapsedNs) {
		if (elapsedNs <= 0L) {
			return 0.0;
		}
		return operations / (elapsedNs / 1_000_000_000.0);
	}

	private static Set<String> extractKeys(DataModelView view, Column pkCol) {
		Set<String> keys = new HashSet<>(view.getRowsCount());
		for (int i = 0; i < view.getRowsCount(); i++) {
			keys.add(view.getRow(i).getField(pkCol).toString());
		}
		return keys;
	}

	private static void assertKeysEqual(DataModelView expected, DataModelView actual, Column pkCol, String label) {
		assertEquals(expected.getRowsCount(), actual.getRowsCount(), "Row count mismatch for " + label);
		assertEquals(extractKeys(expected, pkCol), extractKeys(actual, pkCol), "Key set mismatch for " + label);
	}

	private static void assertAllMatch(DataModelView view, FilterExpression filter, String label) throws Exception {
		for (int i = 0; i < view.getRowsCount(); i++) {
			assertTrue(filter.apply(view.getRow(i)), "Row at index " + i + " failed filter for " + label);
		}
	}

	private static void assertSorted(DataModelView view, SorterConditionChain sorter, String label) {
		for (int i = 0; i < view.getRowsCount() - 1; i++) {
			Row current = view.getRow(i);
			Row next = view.getRow(i + 1);
			assertTrue(sorter.compare(current, next) <= 0,
					"Sort order violation for " + label + " at index " + i);
		}
	}

	@Test
	@Order(1)
	@DisplayName("1. Benchmark Inserimento Sequenziale Singolo Thread")
	void testSingleThreadInsertion() throws Exception {
		int totalRecords = 50_000;
		ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor();
		try {
			DataModel model = new DataModel(new InMemoryRowsModel(columnsModel), new QueryPlannerV2(), scheduler);

			long start = System.nanoTime();
			for (int i = 0; i < totalRecords; i++) {
				model.addRow(createSampleRow(columnsModel, "ST_" + i, i));
			}
			long elapsedNs = System.nanoTime() - start;

			assertEquals(totalRecords, model.getRowsCount());
			assertNotNull(model.getRowsModel().getRow(StringField.of("ST_0")));
			assertNotNull(model.getRowsModel().getRow(StringField.of("ST_" + (totalRecords - 1))));
			printBenchmarkResult("Inserimento Sequenziale (1 thread)", totalRecords, 1, elapsedNs / 1_000_000.0, throughput(totalRecords, elapsedNs));
		} finally {
			shutdownQuietly(scheduler);
		}
	}

	@Test
	@Order(2)
	@DisplayName("2. Stress Test Inserimento Concorrente Multi-Thread (Thread-Safety & Throughput)")
	void testMultiThreadedConcurrentInsertion() throws Exception {
		int threadsCount = 8;
		int recordsPerThread = 10_000;
		int totalRecords = threadsCount * recordsPerThread;

		ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor();
		ExecutorService executor = Executors.newFixedThreadPool(threadsCount);
		try {
			DataModel model = new DataModel(new InMemoryRowsModel(columnsModel), new QueryPlannerV2(), scheduler);
			CountDownLatch startLatch = new CountDownLatch(1);
			CountDownLatch endLatch = new CountDownLatch(threadsCount);
			AtomicInteger errorCount = new AtomicInteger(0);

			long start = System.nanoTime();
			for (int t = 0; t < threadsCount; t++) {
				final int threadId = t;
				executor.submit(() -> {
					try {
						startLatch.await();
						for (int i = 0; i < recordsPerThread; i++) {
							String key = "T" + threadId + "_R" + i;
							model.addRow(createSampleRow(columnsModel, key, threadId * 100_000 + i));
						}
					} catch (Exception e) {
						errorCount.incrementAndGet();
						e.printStackTrace();
					} finally {
						endLatch.countDown();
					}
				});
			}

			startLatch.countDown();
			boolean finished = endLatch.await(30, TimeUnit.SECONDS);
			long elapsedNs = System.nanoTime() - start;
			executor.shutdown();
			boolean terminated = executor.awaitTermination(5, TimeUnit.SECONDS);

			assertTrue(finished, "L'inserimento concorrente non è terminato entro il timeout!");
			assertTrue(terminated, "Il pool di inserimento non è terminato regolarmente!");
			assertEquals(0, errorCount.get(), "Nessun errore doveva verificarsi durante l'inserimento concorrente");
			assertEquals(totalRecords, model.getRowsCount(), "Il conteggio totale delle righe inserite deve corrispondere");
			for (int t = 0; t < threadsCount; t++) {
				assertNotNull(model.getRowsModel().getRow(StringField.of("T" + t + "_R0")));
				assertNotNull(model.getRowsModel().getRow(StringField.of("T" + t + "_R" + (recordsPerThread - 1))));
			}

			printBenchmarkResult("Inserimento Concorrente (8 threads)", totalRecords, threadsCount, elapsedNs / 1_000_000.0, throughput(totalRecords, elapsedNs));
		} finally {
			shutdownQuietly(executor);
			shutdownQuietly(scheduler);
		}
	}

	@Test
	@Order(3)
	@DisplayName("3. Stress Collisione Chiavi Concorrente (Atomicità wlock)")
	void testConcurrentDuplicateKeyCollisions() throws Exception {
		int threadsCount = 20;
		ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor();
		ExecutorService executor = Executors.newFixedThreadPool(threadsCount);
		try {
			DataModel model = new DataModel(new InMemoryRowsModel(columnsModel), new QueryPlannerV2(), scheduler);
			CountDownLatch startLatch = new CountDownLatch(1);
			CountDownLatch endLatch = new CountDownLatch(threadsCount);

			AtomicInteger successCount = new AtomicInteger(0);
			AtomicInteger duplicateCaughtCount = new AtomicInteger(0);
			AtomicInteger unexpectedErrorCount = new AtomicInteger(0);

			for (int t = 0; t < threadsCount; t++) {
				executor.submit(() -> {
					try {
						startLatch.await();
						model.addRow(createSampleRow(columnsModel, "COLLIDING_PK", 42));
						successCount.incrementAndGet();
					} catch (RowsModelException e) {
						if (e.getMessage() != null && e.getMessage().contains("Duplicated key")) {
							duplicateCaughtCount.incrementAndGet();
						} else {
							unexpectedErrorCount.incrementAndGet();
							e.printStackTrace();
						}
					} catch (Exception e) {
						unexpectedErrorCount.incrementAndGet();
						e.printStackTrace();
					} finally {
						endLatch.countDown();
					}
				});
			}

			startLatch.countDown();
			boolean finished = endLatch.await(10, TimeUnit.SECONDS);
			executor.shutdown();
			boolean terminated = executor.awaitTermination(5, TimeUnit.SECONDS);

			assertTrue(finished, "Il test di collisione chiavi non è terminato entro il timeout");
			assertTrue(terminated, "Il pool di collisione chiavi non è terminato regolarmente");
			assertEquals(0, unexpectedErrorCount.get(), "Nessun errore inatteso doveva verificarsi");
			assertEquals(1, successCount.get(), "Esattamente un solo thread deve riuscire ad inserire la chiave");
			assertEquals(threadsCount - 1, duplicateCaughtCount.get(), "Tutti gli altri thread devono ricevere eccezione di chiave duplicata");
			assertEquals(1, model.getRowsCount(), "Lo storage deve contenere esattamente 1 riga");
		} finally {
			shutdownQuietly(executor);
			shutdownQuietly(scheduler);
		}
	}

	@Test
	@Order(4)
	@DisplayName("4. Benchmark Filtering & SQL Query Parsing su Large Dataset")
	void testFilteringPerformance() throws Exception {
		int totalRecords = 50_000;
		ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor();
		try {
			DataModel model = new DataModel(new InMemoryRowsModel(columnsModel), new QueryPlannerV2(), scheduler);
			for (int i = 0; i < totalRecords; i++) {
				model.addRow(createSampleRow(columnsModel, "ROW_" + i, i));
			}

			FilterExpression filter = FilterExpression.newBuilder()
					.begin(BinaryCondition.Equal(Operand.of(columnsModel.getColumn("DEPARTMENT")), Operand.of("Engineering")))
					.and(BinaryCondition.GreaterThanEqual(Operand.of(columnsModel.getColumn("AGE")), Operand.of(40)))
					.build();

			long startFilter = System.nanoTime();
			DataModelView view = model.createView("EngSeniors", new QueryDefinition(filter, null));
			long filterElapsedNs = System.nanoTime() - startFilter;

			assertTrue(view.getRowsCount() > 0);
			assertTrue(view.getRowsCount() < totalRecords);
			assertAllMatch(view, filter, "programmatic filter");

			long startSql = System.nanoTime();
			SQLQueryParser parser = new SQLQueryParser();
			QueryDefinition sqlFilter = parser.parse(columnsModel, " \"DEPARTMENT\" = 'Engineering' AND \"AGE\" >= '40' ");
			DataModelView sqlView = model.createView("EngSeniorsSQL", sqlFilter);
			long sqlElapsedNs = System.nanoTime() - startSql;

			assertKeysEqual(view, sqlView, columnsModel.getKey(), "programmatic vs SQL filter");

			printBenchmarkResult("Filtering Programmatico su 50k", view.getRowsCount(), 1, filterElapsedNs / 1_000_000.0, throughput(totalRecords, filterElapsedNs));
			printBenchmarkResult("SQL Query Parsing & View su 50k", sqlView.getRowsCount(), 1, sqlElapsedNs / 1_000_000.0, throughput(totalRecords, sqlElapsedNs));
		} finally {
			shutdownQuietly(scheduler);
		}
	}

	@Test
	@Order(5)
	@DisplayName("5. Benchmark Sorting Multi-Colonna e Verifica Invariante di Ordinamento")
	void testSortingPerformanceAndCorrectness() throws Exception {
		int totalRecords = 20_000;
		ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor();
		try {
			DataModel model = new DataModel(new InMemoryRowsModel(columnsModel), new QueryPlannerV2(), scheduler);
			for (int i = 0; i < totalRecords; i++) {
				model.addRow(createSampleRow(columnsModel, "S_" + i, i));
			}

			SorterConditionChain sorter = SorterExpression.newBuilder(columnsModel)
					.AscNullLast("DEPARTMENT")
					.DescNullLast("AGE")
					.build();

			long startSort = System.nanoTime();
			DataModelView view = model.createView("SortView", new QueryDefinition(null, sorter));
			long sortElapsedNs = System.nanoTime() - startSort;

			assertEquals(totalRecords, view.getRowsCount());
			assertSorted(view, sorter, "Multi-Column Sort (Dept ASC, Age DESC)");

			printBenchmarkResult("Multi-Column Sort (Dept ASC, Age DESC)", totalRecords, 1, sortElapsedNs / 1_000_000.0, throughput(totalRecords, sortElapsedNs));
		} finally {
			shutdownQuietly(scheduler);
		}
	}

	@Test
	@Order(6)
	@DisplayName("6. Stress Test Concorrenza Massiva Read/Write (Lettori e Scrittori Simultanei con Lock)")
	void testReadWriteConcurrencyStress() throws Exception {
		int numWriters = 4;
		int numReaders = 4;
		int durationSeconds = 3;

		ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor();
		ExecutorService executor = Executors.newFixedThreadPool(numWriters + numReaders);
		try {
			DataModel model = new DataModel(new InMemoryRowsModel(columnsModel), new QueryPlannerV2(), scheduler);

			for (int i = 0; i < 5000; i++) {
				model.addRow(createSampleRow(columnsModel, "PRE_" + i, i));
			}

			AtomicBoolean running = new AtomicBoolean(true);
			AtomicLong writeOps = new AtomicLong(0);
			AtomicLong readOps = new AtomicLong(0);
			AtomicInteger readErrors = new AtomicInteger(0);
			AtomicInteger writeErrors = new AtomicInteger(0);

			for (int w = 0; w < numWriters; w++) {
				final int writerId = w;
				executor.submit(() -> {
					long counter = 0;
					while (running.get()) {
						try {
							String key = "W_" + writerId + "_" + counter++;
							model.addRow(createSampleRow(columnsModel, key, (int) counter));
							writeOps.incrementAndGet();
						} catch (Exception e) {
							writeErrors.incrementAndGet();
							e.printStackTrace();
						}
					}
				});
			}

			for (int r = 0; r < numReaders; r++) {
				executor.submit(() -> {
					while (running.get()) {
						try {
							model.stream(new IConsumer<Row>() {
								int count = 0;
								@Override
								public boolean stream(Row item) {
									assertNotNull(item);
									return (++count < 100);
								}
							});
							int size = model.getRowsCount();
							if (size > 0) {
								Row row = model.getRow(size / 2);
								assertNotNull(row);
							}
							readOps.incrementAndGet();
						} catch (Exception e) {
							readErrors.incrementAndGet();
							e.printStackTrace();
						}
					}
				});
			}

			Thread.sleep(TimeUnit.SECONDS.toMillis(durationSeconds));
			running.set(false);
			executor.shutdown();
			boolean terminated = executor.awaitTermination(5, TimeUnit.SECONDS);

			assertTrue(terminated, "Tutti i thread reader/writer dovevano terminare regolarmente");
			assertEquals(0, writeErrors.get(), "Nessun errore di scrittura durante concorrenza");
			assertEquals(0, readErrors.get(), "Nessun errore di lettura concorrente (es. ConcurrentModification)");
			assertEquals(5000L + writeOps.get(), model.getRowsCount(), "Il conteggio finale deve coincidere con pre-popolamento + scritture");

			System.out.printf("[CONCURRENCY STRESS] Scritture completate: %d | Letture completate: %d | Righe totali nel modello: %d%n",
					writeOps.get(), readOps.get(), model.getRowsCount());
		} finally {
			shutdownQuietly(executor);
			shutdownQuietly(scheduler);
		}
	}

	@Test
	@Order(7)
	@DisplayName("7. Stress Aggiornamento Dinamico della View con Scrittori Paralleli")
	void testDataModelViewDynamicUpdatesConcurrently() throws Exception {
		int numWriters = 4;
		int rowsPerWriter = 1000;
		ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor();
		ExecutorService executor = Executors.newFixedThreadPool(numWriters);
		try {
			DataModel model = new DataModel(new InMemoryRowsModel(columnsModel), new QueryPlannerV2(), scheduler);

			FilterExpression filter = FilterExpression.newBuilder()
					.begin(BinaryCondition.Equal(Operand.of(columnsModel.getColumn("ACTIVE")), Operand.of(true)))
					.build();

			SorterConditionChain sorter = SorterExpression.newBuilder(columnsModel)
					.AscNullLast("AGE")
					.build();

			DataModelView view = model.createView("DynamicView", new QueryDefinition(filter, sorter));

			CountDownLatch latch = new CountDownLatch(numWriters);
			AtomicInteger errorCount = new AtomicInteger(0);

			for (int w = 0; w < numWriters; w++) {
				final int writerId = w;
				executor.submit(() -> {
					try {
						for (int i = 0; i < rowsPerWriter; i++) {
							String key = "DYN_" + writerId + "_" + i;
							model.addRow(createSampleRow(columnsModel, key, writerId * 10_000 + i));
						}
					} catch (Exception e) {
						errorCount.incrementAndGet();
						e.printStackTrace();
					} finally {
						latch.countDown();
					}
				});
			}

			boolean finished = latch.await(15, TimeUnit.SECONDS);
			executor.shutdown();
			boolean terminated = executor.awaitTermination(5, TimeUnit.SECONDS);

			assertTrue(finished, "Gli scrittori dinamici non hanno terminato entro il timeout");
			assertTrue(terminated, "Il pool degli scrittori dinamici non è terminato regolarmente");
			assertEquals(0, errorCount.get(), "Nessun errore doveva verificarsi durante l'aggiornamento dinamico della view");
			assertEquals(numWriters * rowsPerWriter, model.getRowsCount());
			assertEquals((numWriters * rowsPerWriter) / 2, view.getRowsCount(), "La vista deve contenere esattamente tutte le righe ACTIVE=true");
			assertAllMatch(view, filter, "DynamicView");
			assertSorted(view, sorter, "DynamicView");

			System.out.printf("[DYNAMIC VIEW STRESS] Righe nel genitore: %d | Righe filtrate e ordinate nella vista: %d%n",
					model.getRowsCount(), view.getRowsCount());
		} finally {
			shutdownQuietly(executor);
			shutdownQuietly(scheduler);
		}
	}

	@Test
	@Order(8)
	@DisplayName("8. Benchmark Single Threaded Batch Insertion")
	void testSingleThreadBatchInsertion() throws Exception {
		int totalRecords = 50_000;
		ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor();
		try {
			DataModel model = new DataModel(new InMemoryRowsModel(columnsModel), new QueryPlannerV2(), scheduler);

			long start = System.nanoTime();
			Row[] rows = new Row[totalRecords];
			for (int i = 0; i < totalRecords; i++) {
				rows[i] = createSampleRow(columnsModel, "ST_" + i, i);
			}
			model.addRows(rows);
			long elapsedNs = System.nanoTime() - start;

			assertEquals(totalRecords, model.getRowsCount());
			assertNotNull(model.getRowsModel().getRow(StringField.of("ST_0")));
			assertNotNull(model.getRowsModel().getRow(StringField.of("ST_" + (totalRecords - 1))));
			printBenchmarkResult("Inserimento Sequenziale Batch (1 thread)", totalRecords, 1, elapsedNs / 1_000_000.0, throughput(totalRecords, elapsedNs));
		} finally {
			shutdownQuietly(scheduler);
		}
	}

	@Test
	@Order(9)
	@DisplayName("9. Benchmark Filtering & SQL Query Parsing su Large Dataset using Index")
	void testFilteringPerformanceWithIndex() throws Exception {
		int totalRecords = 50_000;
		ScheduledExecutorService schedulerNoIdx = Executors.newSingleThreadScheduledExecutor();
		ScheduledExecutorService schedulerIdx = Executors.newSingleThreadScheduledExecutor();
		try {
			DataModel modelNoIdx = new DataModel(new InMemoryRowsModel(columnsModel), new QueryPlannerV2(), schedulerNoIdx);
			DataModel modelIdx = new DataModel(new InMemoryRowsModel(columnsModel), new QueryPlannerV2(), schedulerIdx);
			for (int i = 0; i < totalRecords; i++) {
				modelNoIdx.addRow(createSampleRow(columnsModel, "ROW_" + i, i));
				modelIdx.addRow(createSampleRow(columnsModel, "ROW_" + i, i));
			}
			modelIdx.addIndex(new HashIndex(columnsModel.getColumn("DEPARTMENT")));

			FilterExpression filter = FilterExpression.newBuilder()
					.begin(BinaryCondition.Equal(Operand.of(columnsModel.getColumn("DEPARTMENT")), Operand.of("Engineering")))
					.and(BinaryCondition.GreaterThanEqual(Operand.of(columnsModel.getColumn("AGE")), Operand.of(40)))
					.build();

			DataModelView expectedView = modelNoIdx.createView("EngSeniorsNoIdx", new QueryDefinition(filter, null));

			long startFilter = System.nanoTime();
			DataModelView view = modelIdx.createView("EngSeniors", new QueryDefinition(filter, null));
			long filterElapsedNs = System.nanoTime() - startFilter;

			assertTrue(view.getRowsCount() > 0);
			assertTrue(view.getRowsCount() < totalRecords);
			assertKeysEqual(expectedView, view, columnsModel.getKey(), "indexed vs full-scan filter");
			assertAllMatch(view, filter, "indexed programmatic filter");

			long startSql = System.nanoTime();
			SQLQueryParser parser = new SQLQueryParser();
			QueryDefinition sqlFilter = parser.parse(columnsModel, " \"DEPARTMENT\" = 'Engineering' AND \"AGE\" >= '40' ");
			DataModelView sqlView = modelIdx.createView("EngSeniorsSQL", sqlFilter);
			long sqlElapsedNs = System.nanoTime() - startSql;

			assertKeysEqual(view, sqlView, columnsModel.getKey(), "indexed programmatic vs SQL filter");

			printBenchmarkResult("Filtering Programmatico con indici su 50k", view.getRowsCount(), 1, filterElapsedNs / 1_000_000.0, throughput(totalRecords, filterElapsedNs));
			printBenchmarkResult("SQL Query Parsing & View su 50k", sqlView.getRowsCount(), 1, sqlElapsedNs / 1_000_000.0, throughput(totalRecords, sqlElapsedNs));
		} finally {
			shutdownQuietly(schedulerNoIdx);
			shutdownQuietly(schedulerIdx);
		}
	}

	@Test
	@Order(10)
	@DisplayName("10. Stress Update & Delete Sequenziali con Indici, Statistiche e NULL")
	void testSequentialUpdateDeleteWithIndexesAndStats() throws Exception {
		int initialCount = 20_000;
		int updateCount = 10_000;
		int deleteCount = 5_000;
		ColumnsModel idxCols = createColumnsModel(true);
		ColumnsModel refCols = createColumnsModel(false);
		ScheduledExecutorService schedulerIdx = Executors.newSingleThreadScheduledExecutor();
		ScheduledExecutorService schedulerRef = Executors.newSingleThreadScheduledExecutor();
		try {
			DataModel idxModel = new DataModel(new InMemoryRowsModel(idxCols), new QueryPlannerV2(), schedulerIdx);
			DataModel refModel = new DataModel(new InMemoryRowsModel(refCols), new QueryPlannerV2(), schedulerRef);

			Column idxAge = idxCols.getColumn("AGE");
			Column idxDept = idxCols.getColumn("DEPARTMENT");
			idxModel.addIndex(new HashIndex(idxDept));
			idxModel.addIndex(new RangeIndex(idxAge));

			int expectedAgeNulls = 0;
			int expectedDeptNulls = 0;

			long start = System.nanoTime();
			for (int i = 0; i < initialCount; i++) {
				Row rIdx = createSampleRow(idxCols, "UD_" + i, i, true);
				Row rRef = createSampleRow(refCols, "UD_" + i, i, true);
				idxModel.addRow(rIdx);
				refModel.addRow(rRef);
				if (rRef.getField(refCols.getColumn("AGE")).isNull()) {
					expectedAgeNulls++;
				}
				if (rRef.getField(refCols.getColumn("DEPARTMENT")).isNull()) {
					expectedDeptNulls++;
				}
			}

			for (int i = 0; i < updateCount; i++) {
				Row oldRef = refModel.getRowsModel().getRow(StringField.of("UD_" + i));
				if (oldRef.getField(refCols.getColumn("AGE")).isNull()) {
					expectedAgeNulls--;
				}
				if (oldRef.getField(refCols.getColumn("DEPARTMENT")).isNull()) {
					expectedDeptNulls--;
				}

				Row updatedIdx = createSampleRow(idxCols, "UD_" + i, i + 12345, true);
				Row updatedRef = createSampleRow(refCols, "UD_" + i, i + 12345, true);
				idxModel.updRow(updatedIdx, true);
				refModel.updRow(updatedRef, true);

				if (updatedRef.getField(refCols.getColumn("AGE")).isNull()) {
					expectedAgeNulls++;
				}
				if (updatedRef.getField(refCols.getColumn("DEPARTMENT")).isNull()) {
					expectedDeptNulls++;
				}
			}

			for (int i = 0; i < deleteCount; i++) {
				Row toDeleteRef = refModel.getRowsModel().getRow(StringField.of("UD_" + i));
				Row toDeleteIdx = idxModel.getRowsModel().getRow(StringField.of("UD_" + i));
				if (toDeleteRef.getField(refCols.getColumn("AGE")).isNull()) {
					expectedAgeNulls--;
				}
				if (toDeleteRef.getField(refCols.getColumn("DEPARTMENT")).isNull()) {
					expectedDeptNulls--;
				}
				idxModel.delRow(toDeleteIdx);
				refModel.delRow(toDeleteRef);
			}
			long elapsedNs = System.nanoTime() - start;

			int expectedTotal = initialCount - deleteCount;
			assertEquals(expectedTotal, idxModel.getRowsCount());
			assertEquals(expectedTotal, refModel.getRowsCount());

			ColumnStatistics ageStats = idxAge.getStatistics();
			ColumnStatistics deptStats = idxDept.getStatistics();
			assertEquals(expectedTotal, ageStats.getTotalValues());
			assertEquals(expectedAgeNulls, ageStats.getNullValues());
			assertEquals(expectedTotal, deptStats.getTotalValues());
			assertEquals(expectedDeptNulls, deptStats.getNullValues());

			// Verify indexed queries match full scan after updates and deletes
			FilterExpression[] idxFilters = {
				new FilterExpression(BinaryCondition.Equal(Operand.of(idxDept), Operand.of("Engineering"))),
				new FilterExpression(BinaryCondition.LesserThanEqual(Operand.of(idxAge), Operand.of(25))),
				new FilterExpression(TernaryCondition.Between(Operand.of(idxAge), Operand.of(IntegerField.of(30)), Operand.of(IntegerField.of(45)))),
				new FilterExpression(new OrCondition(
						BinaryCondition.Equal(Operand.of(idxDept), Operand.of("HR")),
						BinaryCondition.GreaterThan(Operand.of(idxAge), Operand.of(60))))
			};
			FilterExpression[] refFilters = {
				new FilterExpression(BinaryCondition.Equal(Operand.of(refCols.getColumn("DEPARTMENT")), Operand.of("Engineering"))),
				new FilterExpression(BinaryCondition.LesserThanEqual(Operand.of(refCols.getColumn("AGE")), Operand.of(25))),
				new FilterExpression(TernaryCondition.Between(Operand.of(refCols.getColumn("AGE")), Operand.of(IntegerField.of(30)), Operand.of(IntegerField.of(45)))),
				new FilterExpression(new OrCondition(
						BinaryCondition.Equal(Operand.of(refCols.getColumn("DEPARTMENT")), Operand.of("HR")),
						BinaryCondition.GreaterThan(Operand.of(refCols.getColumn("AGE")), Operand.of(60))))
			};
			String[] labels = { "DEPT=Engineering", "AGE<=25", "AGE BETWEEN 30 AND 45", "DEPT=HR OR AGE>60" };

			for (int i = 0; i < labels.length; i++) {
				DataModelView refView = refModel.createView("ref_" + i, new QueryDefinition(refFilters[i], null));
				DataModelView idxView = idxModel.createView("idx_" + i, new QueryDefinition(idxFilters[i], null));
				assertKeysEqual(refView, idxView, idxCols.getKey(), labels[i]);
			}

			int totalOps = initialCount + updateCount + deleteCount;
			printBenchmarkResult("Update/Delete con Indici & Stats", totalOps, 1, elapsedNs / 1_000_000.0, throughput(totalOps, elapsedNs));
			idxModel.close();
			refModel.close();
		} finally {
			shutdownQuietly(schedulerIdx);
			shutdownQuietly(schedulerRef);
		}
	}

	@Test
	@Order(11)
	@DisplayName("11. Multi-Index (Hash + Range) & NULL Filtering Correctness + SQL ORDER BY LIMIT")
	void testMultiIndexAndNullFilteringCorrectness() throws Exception {
		int totalRecords = 30_000;
		ColumnsModel idxCols = createColumnsModel(true);
		ColumnsModel refCols = createColumnsModel(false);
		ScheduledExecutorService schedulerIdx = Executors.newSingleThreadScheduledExecutor();
		ScheduledExecutorService schedulerRef = Executors.newSingleThreadScheduledExecutor();
		try {
			DataModel idxModel = new DataModel(new InMemoryRowsModel(idxCols), new QueryPlannerV2(), schedulerIdx);
			DataModel refModel = new DataModel(new InMemoryRowsModel(refCols), new QueryPlannerV2(), schedulerRef);

			for (int i = 0; i < totalRecords; i++) {
				idxModel.addRow(createSampleRow(idxCols, "MI_" + i, i, true));
				refModel.addRow(createSampleRow(refCols, "MI_" + i, i, true));
			}

			Column idxAge = idxCols.getColumn("AGE");
			Column idxDept = idxCols.getColumn("DEPARTMENT");

			// Build indexes AFTER populating rows to also exercise AbstractIndex.build(...)
			idxModel.addIndex(new HashIndex(idxDept));
			idxModel.addIndex(new RangeIndex(idxAge));

			String[] queries = {
				" \"DEPARTMENT\" = 'Engineering' AND \"AGE\" >= 35 AND \"AGE\" <= 55 ",
				" \"AGE\" <= 25 ",
				" \"AGE\" BETWEEN 30 AND 45 ",
				" \"DEPARTMENT\" = 'HR' OR \"AGE\" > 60 ",
				" \"DEPARTMENT\" IN ('Engineering', 'Finance') ",
				" \"DEPARTMENT\" IS NULL ",
				" \"AGE\" IS NOT NULL "
			};

			SQLQueryParser parser = new SQLQueryParser();
			long start = System.nanoTime();
			for (int i = 0; i < queries.length; i++) {
				QueryDefinition refDef = parser.parse(refCols, queries[i]);
				QueryDefinition idxDef = parser.parse(idxCols, queries[i]);
				DataModelView refView = refModel.createView("miRef_" + i, refDef);
				DataModelView idxView = idxModel.createView("miIdx_" + i, idxDef);
				assertKeysEqual(refView, idxView, idxCols.getKey(), queries[i].trim());
				assertAllMatch(idxView, idxDef.getFilter(), queries[i].trim());
			}
			long elapsedNs = System.nanoTime() - start;

			// Verify SQL ORDER BY + LIMIT streaming
			QueryDefinition limitDef = parser.parse(idxCols, " \"DEPARTMENT\" = 'Engineering' AND \"AGE\" >= 40 ORDER BY \"AGE\" DESC NULL LAST LIMIT 50 ");
			DataModelView limitView = idxModel.createView("limitView", limitDef);
			AtomicInteger streamed = new AtomicInteger(0);
			limitView.stream(row -> {
				streamed.incrementAndGet();
				return true;
			});
			assertEquals(50, streamed.get(), "LIMIT 50 deve limitare lo stream esattamente a 50 righe");
			assertSorted(limitView, limitDef.getSorter(), "SQL ORDER BY AGE DESC NULL LAST");

			printBenchmarkResult("Multi-Index & NULL Queries (7 query x 30k)", totalRecords * queries.length, 1, elapsedNs / 1_000_000.0, throughput(totalRecords * queries.length, elapsedNs));
			idxModel.close();
			refModel.close();
		} finally {
			shutdownQuietly(schedulerIdx);
			shutdownQuietly(schedulerRef);
		}
	}

	@Test
	@Order(12)
	@DisplayName("12. Benchmark Sorting con NULL (AscNullFirst, AscNullLast, DescNullFirst, DescNullLast)")
	void testSortingWithNullsPerformanceAndCorrectness() throws Exception {
		int totalRecords = 20_000;
		ColumnsModel cm = createColumnsModel(false);
		ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor();
		try {
			DataModel model = new DataModel(new InMemoryRowsModel(cm), new QueryPlannerV2(), scheduler);
			for (int i = 0; i < totalRecords; i++) {
				model.addRow(createSampleRow(cm, "SN_" + i, i, true));
			}

			SorterConditionChain[] sorters = {
				SorterExpression.newBuilder(cm).AscNullFirst("DEPARTMENT").AscNullFirst("AGE").build(),
				SorterExpression.newBuilder(cm).AscNullLast("DEPARTMENT").AscNullLast("AGE").build(),
				SorterExpression.newBuilder(cm).DescNullFirst("DEPARTMENT").DescNullFirst("AGE").build(),
				SorterExpression.newBuilder(cm).DescNullLast("DEPARTMENT").DescNullLast("AGE").build()
			};
			String[] names = { "AscNullFirst", "AscNullLast", "DescNullFirst", "DescNullLast" };

			long start = System.nanoTime();
			for (int i = 0; i < sorters.length; i++) {
				DataModelView view = model.createView("nullSort_" + names[i], new QueryDefinition(null, sorters[i]));
				assertEquals(totalRecords, view.getRowsCount());
				assertSorted(view, sorters[i], names[i]);

				boolean nullFirst = names[i].endsWith("NullFirst");
				Row edgeRow = nullFirst ? view.getRow(0) : view.getRow(totalRecords - 1);
				assertTrue(edgeRow.getField(cm.getColumn("DEPARTMENT")).isNull(),
						names[i] + " deve posizionare i NULL su DEPARTMENT all'estremità attesa");
			}
			long elapsedNs = System.nanoTime() - start;

			printBenchmarkResult("Sorting con NULL (4 varianti x 20k)", totalRecords * sorters.length, 1, elapsedNs / 1_000_000.0, throughput(totalRecords * sorters.length, elapsedNs));
			model.close();
		} finally {
			shutdownQuietly(scheduler);
		}
	}

	@Test
	@Order(13)
	@DisplayName("13. Stress View Dinamica con ADD, UPDATE e DELETE Concorrenti")
	void testDataModelViewDynamicAddUpdateDeleteConcurrently() throws Exception {
		int prePopulate = 4_000;
		int numThreads = 4;
		int slice = prePopulate / numThreads;
		int addsPerThread = 500;
		int updatesPerThread = 500;
		int deletesPerThread = 250;

		ColumnsModel cm = createColumnsModel(true);
		ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor();
		ExecutorService executor = Executors.newFixedThreadPool(numThreads);
		try {
			DataModel model = new DataModel(new InMemoryRowsModel(cm), new QueryPlannerV2(), scheduler);
			model.addIndex(new HashIndex(cm.getColumn("DEPARTMENT")));
			model.addIndex(new RangeIndex(cm.getColumn("AGE")));

			for (int i = 0; i < prePopulate; i++) {
				model.addRow(createSampleRow(cm, "AUD_" + i, i, true));
			}

			FilterExpression filter = new FilterExpression(
					BinaryCondition.Equal(Operand.of(cm.getColumn("ACTIVE")), Operand.of(true)));
			SorterConditionChain sorter = SorterExpression.newBuilder(cm)
					.AscNullLast("AGE")
					.build();

			DataModelView liveView = model.createView("liveAUDView", new QueryDefinition(filter, sorter));
			CountDownLatch startLatch = new CountDownLatch(1);
			CountDownLatch endLatch = new CountDownLatch(numThreads);
			AtomicInteger errorCount = new AtomicInteger(0);

			for (int t = 0; t < numThreads; t++) {
				final int threadId = t;
				final int base = threadId * slice;
				executor.submit(() -> {
					try {
						startLatch.await();
						for (int i = 0; i < addsPerThread; i++) {
							model.addRow(createSampleRow(cm, "AUD_NEW_" + threadId + "_" + i, base + i, true));
						}
						for (int i = 0; i < updatesPerThread; i++) {
							int id = base + i;
							// Flip ACTIVE parity and mutate AGE/DEPARTMENT
							model.updRow(createSampleRow(cm, "AUD_" + id, id + 1, true), true);
						}
						for (int i = updatesPerThread; i < updatesPerThread + deletesPerThread; i++) {
							int id = base + i;
							Row existing = model.getRowsModel().getRow(StringField.of("AUD_" + id));
							assertNotNull(existing);
							model.delRow(existing);
						}
					} catch (Exception e) {
						errorCount.incrementAndGet();
						e.printStackTrace();
					} finally {
						endLatch.countDown();
					}
				});
			}

			startLatch.countDown();
			boolean finished = endLatch.await(20, TimeUnit.SECONDS);
			executor.shutdown();
			boolean terminated = executor.awaitTermination(5, TimeUnit.SECONDS);

			assertTrue(finished, "Il test dinamico ADD/UPD/DEL non è terminato entro il timeout");
			assertTrue(terminated, "Il pool dinamico ADD/UPD/DEL non è terminato regolarmente");
			assertEquals(0, errorCount.get(), "Nessun errore doveva verificarsi durante ADD/UPD/DEL concorrenti");

			int expectedTotal = prePopulate + (numThreads * addsPerThread) - (numThreads * deletesPerThread);
			assertEquals(expectedTotal, model.getRowsCount());
			assertEquals(expectedTotal, cm.getColumn("AGE").getStatistics().getTotalValues());

			DataModelView freshView = model.createView("freshAUDView", new QueryDefinition(filter, sorter));
			assertKeysEqual(freshView, liveView, cm.getKey(), "liveView vs freshView after ADD/UPD/DEL");
			assertAllMatch(liveView, filter, "liveAUDView");
			assertSorted(liveView, sorter, "liveAUDView");

			System.out.printf("[DYNAMIC ADD/UPD/DEL STRESS] Righe finali: %d | Righe liveView: %d%n",
					model.getRowsCount(), liveView.getRowsCount());
			model.close();
		} finally {
			shutdownQuietly(executor);
			shutdownQuietly(scheduler);
		}
	}

	@Test
	@Order(14)
	@DisplayName("14. Stress Concorrenza Mista CRUD con Indici, Statistiche e View Live")
	void testMixedCrudConcurrencyWithIndexAndView() throws Exception {
		int numWriters = 4;
		int numReaders = 4;
		int durationSeconds = 2;

		ColumnsModel cm = createColumnsModel(true);
		ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor();
		ExecutorService executor = Executors.newFixedThreadPool(numWriters + numReaders);
		try {
			DataModel model = new DataModel(new InMemoryRowsModel(cm), new QueryPlannerV2(), scheduler);
			Column ageCol = cm.getColumn("AGE");
			Column deptCol = cm.getColumn("DEPARTMENT");
			model.addIndex(new HashIndex(deptCol));
			model.addIndex(new RangeIndex(ageCol));

			FilterExpression activeEngFilter = FilterExpression.newBuilder()
					.begin(BinaryCondition.Equal(Operand.of(deptCol), Operand.of("Engineering")))
					.and(BinaryCondition.Equal(Operand.of(cm.getColumn("ACTIVE")), Operand.of(true)))
					.build();
			DataModelView liveView = model.createView("liveCrudView", new QueryDefinition(activeEngFilter, null));

			AtomicBoolean running = new AtomicBoolean(true);
			AtomicLong crudOps = new AtomicLong(0);
			AtomicLong readOps = new AtomicLong(0);
			AtomicInteger writeErrors = new AtomicInteger(0);
			AtomicInteger readErrors = new AtomicInteger(0);

			for (int w = 0; w < numWriters; w++) {
				final int writerId = w;
				executor.submit(() -> {
					long counter = 0;
					while (running.get()) {
						try {
							String key = "CRUD_" + writerId + "_" + counter;
							Row row = createSampleRow(cm, key, (int) counter, true);
							model.addRow(row);
							model.updRow(createSampleRow(cm, key, (int) (counter + 3), true), true);
							if (counter % 3 == 0) {
								model.delRow(row);
							}
							crudOps.incrementAndGet();
							counter++;
						} catch (Exception e) {
							writeErrors.incrementAndGet();
							e.printStackTrace();
						}
					}
				});
			}

			for (int r = 0; r < numReaders; r++) {
				final int readerId = r;
				executor.submit(() -> {
					long iter = 0;
					while (running.get()) {
						try {
							model.stream(new IConsumer<Row>() {
								int seen = 0;
								@Override
								public boolean stream(Row item) {
									assertNotNull(item);
									return (++seen < 50);
								}
							});
							if (iter % 20 == 0) {
								DataModelView tempView = model.createView(
										"tmp_" + readerId + "_" + iter,
										new QueryDefinition(activeEngFilter, null));
								assertTrue(tempView.getRowsCount() >= 0);
								tempView.close();
							}
							readOps.incrementAndGet();
							iter++;
						} catch (Exception e) {
							readErrors.incrementAndGet();
							e.printStackTrace();
						}
					}
				});
			}

			Thread.sleep(TimeUnit.SECONDS.toMillis(durationSeconds));
			running.set(false);
			executor.shutdown();
			boolean terminated = executor.awaitTermination(5, TimeUnit.SECONDS);

			assertTrue(terminated, "I thread CRUD/read non hanno terminato entro il timeout");
			assertEquals(0, writeErrors.get(), "Nessun errore CRUD durante concorrenza");
			assertEquals(0, readErrors.get(), "Nessun errore di lettura/view durante concorrenza");
			assertEquals(model.getRowsCount(), ageCol.getStatistics().getTotalValues());
			assertEquals(model.getRowsCount(), deptCol.getStatistics().getTotalValues());

			DataModelView verifyView = model.createView("verifyCrudView", new QueryDefinition(activeEngFilter, null));
			assertKeysEqual(verifyView, liveView, cm.getKey(), "liveCrudView vs verifyCrudView");

			System.out.printf("[MIXED CRUD STRESS] Cicli CRUD: %d | Letture: %d | Righe finali: %d | Match view: %d%n",
					crudOps.get(), readOps.get(), model.getRowsCount(), liveView.getRowsCount());
			model.close();
		} finally {
			shutdownQuietly(executor);
			shutdownQuietly(scheduler);
		}
	}

	@Test
	@Order(15)
	@DisplayName("15. Stress Colonne Calcolate (Inserimento & Update Selettivo per Dipendenza)")
	void testComputedColumnsStress() throws Exception {
		int totalRecords = 20_000;
		int updateBatch = 5_000;
		AtomicInteger computeCount = new AtomicInteger(0);

		FunctionHandler midPriceHandler = FunctionHandler.newBuilder("MID_STRESS_FUNC", new ComputeFunc<IGenericField<?>>() {
			@Override
			public IGenericField<?> compute(Row row, ColumnsModel colsModel) {
				computeCount.incrementAndGet();
				IGenericField<?> bid = row.getField(colsModel.getColumn("BID"));
				IGenericField<?> ask = row.getField(colsModel.getColumn("ASK"));
				return DoubleField.of(bid.asBigDecimal().add(ask.asBigDecimal()).divide(BigDecimal.valueOf(2)).doubleValue());
			}
		})
		.dependsOn("BID", "ASK")
		.memoizable(true)
		.recomputeOnRowChange(false)
		.build();

		ColumnsModel cm = ColumnsModel.newBuilder()
				.add(Column.newBuilder("PK", true).type(FieldType.STRING_TYPE))
				.add(Column.newBuilder("BID").type(FieldType.DOUBLE_TYPE))
				.add(Column.newBuilder("ASK").type(FieldType.DOUBLE_TYPE))
				.add(Column.newBuilder("NOTE").type(FieldType.STRING_TYPE))
				.add(Column.newBuilder("MID").type(FieldType.DOUBLE_TYPE).computable(midPriceHandler).build())
				.build();

		ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor();
		try {
			DataModel model = new DataModel(new InMemoryRowsModel(cm), new QueryPlannerV2(), scheduler);
			Column bidCol = cm.getColumn("BID");
			Column askCol = cm.getColumn("ASK");
			Column noteCol = cm.getColumn("NOTE");
			Column midCol = cm.getColumn("MID");

			long start = System.nanoTime();
			for (int i = 0; i < totalRecords; i++) {
				Row r = Row.newBuilder(cm)
						.set("PK", "SYM_" + i)
						.set(bidCol, 1.0 + (i % 100) * 0.01)
						.set(askCol, 1.2 + (i % 100) * 0.01)
						.set(noteCol, "v1")
						.build();
				model.addRow(r);
			}
			assertEquals(totalRecords, computeCount.get(), "Ogni inserimento deve calcolare MID una volta");

			// Unrelated column updates must NOT recompute MID
			for (int i = 0; i < updateBatch; i++) {
				Row existing = model.getRowsModel().getRow(StringField.of("SYM_" + i));
				Row unrelated = Row.newBuilder(cm)
						.set("PK", "SYM_" + i)
						.set(bidCol, existing.getField(bidCol))
						.set(askCol, existing.getField(askCol))
						.set(noteCol, "v2")
						.set(midCol, existing.getField(midCol))
						.build();
				model.updRow(unrelated, true);
			}
			assertEquals(totalRecords, computeCount.get(), "Aggiornare solo NOTE non deve ricalcolare MID");

			// Dependency updates MUST recompute MID
			for (int i = 0; i < updateBatch; i++) {
				double bid = 2.0 + (i % 50) * 0.02;
				double ask = 2.4 + (i % 50) * 0.02;
				Row depUpdate = Row.newBuilder(cm)
						.set("PK", "SYM_" + i)
						.set(bidCol, bid)
						.set(askCol, ask)
						.set(noteCol, "v2")
						.build();
				model.updRow(depUpdate, true);
			}
			long elapsedNs = System.nanoTime() - start;

			assertEquals(totalRecords + updateBatch, computeCount.get(), "Solo gli update su BID/ASK devono ricalcolare MID");
			for (int i = 0; i < 100; i++) {
				double expectedMid = ((2.0 + (i % 50) * 0.02) + (2.4 + (i % 50) * 0.02)) / 2.0;
				double actualMid = ((DoubleField) model.getRowsModel().getRow(StringField.of("SYM_" + i)).getField(midCol)).getValue();
				assertEquals(expectedMid, actualMid, 1e-9);
			}

			int totalOps = totalRecords + (updateBatch * 2);
			printBenchmarkResult("Computed Columns Stress (20k ins + 10k upd)", totalOps, 1, elapsedNs / 1_000_000.0, throughput(totalOps, elapsedNs));
			model.close();
		} finally {
			shutdownQuietly(scheduler);
		}
	}

	@Test
	@Order(16)
	@DisplayName("16. Benchmark Key Lookup & Coerenza dopo Update/Delete")
	void testKeyLookupPerformanceAndConsistency() throws Exception {
		int totalRecords = 20_000;
		ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor();
		try {
			DataModel model = new DataModel(new InMemoryRowsModel(columnsModel), new QueryPlannerV2(), scheduler);
			for (int i = 0; i < totalRecords; i++) {
				model.addRow(createSampleRow(columnsModel, "LK_" + i, i));
			}

			long start = System.nanoTime();
			for (int i = 0; i < 10_000; i++) {
				Row row = model.getRowsModel().getRow(StringField.of("LK_" + i));
				assertNotNull(row);
				assertEquals("LK_" + i, row.getKeyField().toString());
			}
			for (int i = 0; i < 1_000; i++) {
				assertNull(model.getRowsModel().getRow(StringField.of("MISSING_" + i)));
			}
			long elapsedNs = System.nanoTime() - start;

			// Verify lookup reflects updates and deletes
			Row updated = createSampleRow(columnsModel, "LK_42", 42 + 1);
			model.updRow(updated, true);
			Row fetched = model.getRowsModel().getRow(StringField.of("LK_42"));
			assertNotNull(fetched);
			assertEquals(updated.getField(columnsModel.getColumn("AGE")), fetched.getField(columnsModel.getColumn("AGE")));
			assertEquals(BooleanField.of(false), fetched.getField(columnsModel.getColumn("ACTIVE")));

			model.delRow(fetched);
			assertNull(model.getRowsModel().getRow(StringField.of("LK_42")));

			printBenchmarkResult("Key Lookup (10k hit + 1k miss)", 11_000, 1, elapsedNs / 1_000_000.0, throughput(11_000, elapsedNs));
		} finally {
			shutdownQuietly(scheduler);
		}
	}

	private static void printBenchmarkResult(String testName, int records, int threads, double elapsedMs, double throughput) {
		System.out.println("-----------------------------------------------------------------------------------------");
		System.out.printf("%-42s | Record: %-7d | Thread: %-2d | Tempo: %8.2f ms | %10.0f ops/s%n",
				testName, records, threads, elapsedMs, throughput);
		System.out.println("-----------------------------------------------------------------------------------------");
	}

	public static void main(String[] args) throws Exception {
		System.out.println("=========================================================================================");
		System.out.println("                         BLOTTY CORE STRESS & BENCHMARK SUITE                            ");
		System.out.println("=========================================================================================");
		initModel();
		DataModelStressTest suite = new DataModelStressTest();
		suite.testSingleThreadInsertion();
		suite.testMultiThreadedConcurrentInsertion();
		suite.testSingleThreadBatchInsertion();
		suite.testConcurrentDuplicateKeyCollisions();
		suite.testFilteringPerformance();
		suite.testFilteringPerformanceWithIndex();
		suite.testSortingPerformanceAndCorrectness();
		suite.testReadWriteConcurrencyStress();
		suite.testDataModelViewDynamicUpdatesConcurrently();
		suite.testSequentialUpdateDeleteWithIndexesAndStats();
		suite.testMultiIndexAndNullFilteringCorrectness();
		suite.testSortingWithNullsPerformanceAndCorrectness();
		suite.testDataModelViewDynamicAddUpdateDeleteConcurrently();
		suite.testMixedCrudConcurrencyWithIndexAndView();
		suite.testComputedColumnsStress();
		suite.testKeyLookupPerformanceAndConsistency();
		System.out.println("=========================================================================================");
		System.out.println("                         TUTTI GLI STRESS TEST COMPLETATI CON SUCCESSO!                  ");
		System.out.println("=========================================================================================");
	}
}
