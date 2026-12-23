/*
 * Copyright 2026 Francesco Bianchi
 *
 * Licensed under the Apache License, Version 2.0.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package com.blotty.core.query;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.concurrent.Executors;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.blotty.core.DataModel;
import com.blotty.core.columns.Column;
import com.blotty.core.columns.ColumnsModel;
import com.blotty.core.indexes.HashIndex;
import com.blotty.core.modifiers.filters.FilterExpression;
import com.blotty.core.modifiers.filters.conditions.Operand;
import com.blotty.core.modifiers.filters.conditions.OrCondition;
import com.blotty.core.modifiers.filters.conditions.binary.BinaryCondition;
import com.blotty.core.modifiers.filters.conditions.unary.UnaryCondition;
import com.blotty.core.modifiers.filters.conditions.unary.operators.IsNotNull;
import com.blotty.core.query.models.ExplainNode;
import com.blotty.core.query.v1.QueryPlannerV1;
import com.blotty.core.query.v2.QueryPlannerV2;
import com.blotty.core.rows.Row;
import com.blotty.core.storage.InMemoryRowsModel;
import com.blotty.core.types.FieldType;

class ExplainPlanTest {

	private ColumnsModel statsCols;
	private Column pkCol;
	private Column deptCol;
	private Column roleCol;
	private Column ageCol;
	private Column notesCol;
	private DataModel indexedModel;
	private DataModel nonIndexedModel;
	private QueryPlannerV2 v2;
	private QueryPlannerV1 v1;

	private ColumnsModel buildStatsCols() throws Exception {
		return ColumnsModel.newBuilder()
			.add(Column.newBuilder("PK", true).type(FieldType.STRING_TYPE))
			.add(Column.newBuilder("DEPT").type(FieldType.STRING_TYPE).enableStats())
			.add(Column.newBuilder("ROLE").type(FieldType.STRING_TYPE).enableStats())
			.add(Column.newBuilder("AGE").type(FieldType.INTEGER_TYPE).enableStats())
			.add(Column.newBuilder("NOTES").type(FieldType.STRING_TYPE).enableStats())
			.build();
	}

	@BeforeEach
	void setUp() throws Exception {
		statsCols = buildStatsCols();
		ColumnsModel nonIdxCols = buildStatsCols();

		pkCol = statsCols.getKey();
		deptCol = statsCols.getColumn("DEPT");
		roleCol = statsCols.getColumn("ROLE");
		ageCol = statsCols.getColumn("AGE");
		notesCol = statsCols.getColumn("NOTES");

		v2 = new QueryPlannerV2();
		v1 = new QueryPlannerV1();

		indexedModel = new DataModel(new InMemoryRowsModel(statsCols), v2, Executors.newSingleThreadScheduledExecutor());
		nonIndexedModel = new DataModel(new InMemoryRowsModel(nonIdxCols), v2, Executors.newSingleThreadScheduledExecutor());

		Row[] sampleRows = new Row[] {
			buildRow(statsCols, "1", "ENG", "DEV", 25, "ok"),
			buildRow(statsCols, "2", "ENG", "REP", 35, "ok"),
			buildRow(statsCols, "3", "SALES", "REP", 40, null),
			buildRow(statsCols, "4", "HR", "MANAGER", 50, "ok")
		};
		Row[] nonIdxRows = new Row[] {
			buildRow(nonIdxCols, "1", "ENG", "DEV", 25, "ok"),
			buildRow(nonIdxCols, "2", "ENG", "REP", 35, "ok"),
			buildRow(nonIdxCols, "3", "SALES", "REP", 40, null),
			buildRow(nonIdxCols, "4", "HR", "MANAGER", 50, "ok")
		};
		for (Row r : sampleRows) {
			indexedModel.addRow(r);
		}
		for (Row r : nonIdxRows) {
			nonIndexedModel.addRow(r);
		}
		indexedModel.addIndex(new HashIndex(deptCol));
		indexedModel.addIndex(new HashIndex(roleCol));
	}

	private Row buildRow(ColumnsModel cm, String pk, String dept, String role, int age, String notes) throws Exception {
		Row.Builder b = Row.newBuilder(cm)
			.set(cm.getKey(), pk)
			.set(cm.getColumn("DEPT"), dept)
			.set(cm.getColumn("ROLE"), role)
			.set(cm.getColumn("AGE"), age);
		if (notes == null) {
			b.setNull(cm.getColumn("NOTES"));
		} else {
			b.set(cm.getColumn("NOTES"), notes);
		}
		return b.build();
	}

	@Test
	void testExplainNoFilterAndNoIndexFullScan() throws Exception {
		ExplainNode noFilter = v2.plan(new QueryDefinition(), indexedModel).getSource().explain();
		assertEquals("FULLSCAN", noFilter.operation());
		assertEquals("null", noFilter.details());
		assertEquals(4, noFilter.estimatedRows());
		assertTrue(noFilter.children().isEmpty());

		System.out.println("ExplainNode:"+noFilter);
		
		FilterExpression eq = FilterExpression.newBuilder()
			.begin(BinaryCondition.Equal(Operand.of(deptCol), Operand.of("ENG")))
			.build();
		ExplainNode noIdx = v2.plan(new QueryDefinition(eq, null), nonIndexedModel).getSource().explain();
		assertEquals("FULLSCAN", noIdx.operation());
		assertEquals(4, noIdx.estimatedRows());
		assertTrue(noIdx.children().isEmpty());
		
		System.out.println("ExplainNode:"+noIdx);
	}

	@Test
	void testExplainEmptyAndAllRowsShortCircuits() throws Exception {
		// AGE > 100 -> ALWAYS_FALSE -> EMPTY
		FilterExpression impossible = FilterExpression.newBuilder()
			.begin(BinaryCondition.Equal(Operand.of(deptCol), Operand.of("ENG")))
			.and(BinaryCondition.GreaterThan(Operand.of(ageCol), Operand.of(100)))
			.build();
		ExplainNode emptyNode = v2.plan(new QueryDefinition(impossible, null), indexedModel).getSource().explain();
		assertEquals("EMPTY", emptyNode.operation());
		assertEquals(0, emptyNode.estimatedRows());
		assertTrue(emptyNode.children().isEmpty());

		// AGE IS NOT NULL (0 nulls in stats) -> ALWAYS_TRUE -> ALL_ROWS
		FilterExpression alwaysTrue = new FilterExpression(
			new UnaryCondition(Operand.of(ageCol), new IsNotNull())
		);
		ExplainNode allRowsNode = v2.plan(new QueryDefinition(alwaysTrue, null), indexedModel).getSource().explain();
		assertEquals("ALL_ROWS", allRowsNode.operation());
		assertEquals(4, allRowsNode.estimatedRows());
		assertTrue(allRowsNode.children().isEmpty());

		// OR with ALWAYS_TRUE short-circuits to ALL_ROWS
		FilterExpression orAlwaysTrue = new FilterExpression(
			new OrCondition(
				BinaryCondition.Equal(Operand.of(deptCol), Operand.of("ENG")),
				new UnaryCondition(Operand.of(ageCol), new IsNotNull())
			)
		);
		System.out.println("ExplainNode:"+allRowsNode);
		
		ExplainNode orAllRows = v2.plan(new QueryDefinition(orAlwaysTrue, null), indexedModel).getSource().explain();
		assertEquals("ALL_ROWS", orAllRows.operation());
		assertEquals(4, orAllRows.estimatedRows());
		System.out.println("ExplainNode:"+allRowsNode);
	}

	@Test
	void testExplainPartialSourceRefinedEstimate() throws Exception {
		// NOTES has 3 non-null out of 4 -> IsNotNull preCheck returns PASSED with selectivity 0.75 (3 rows)
		FilterExpression notesNotNull = new FilterExpression(
			new UnaryCondition(Operand.of(notesCol), new IsNotNull())
		);
		ExplainNode partialNode = v2.plan(new QueryDefinition(notesNotNull, null), indexedModel).getSource().explain();
		assertEquals("PARTIAL", partialNode.operation());
		assertEquals(3, partialNode.estimatedRows());
		assertTrue(partialNode.children().isEmpty());
		
		System.out.println("ExplainNode:"+partialNode);
	}

	@Test
	void testExplainIndexAndNotFullScan() throws Exception {
		FilterExpression eqDept = FilterExpression.newBuilder()
			.begin(BinaryCondition.Equal(Operand.of(deptCol), Operand.of("ENG")))
			.build();
		ExplainNode idxNode = v2.plan(new QueryDefinition(eqDept, null), indexedModel).getSource().explain();
		assertEquals("INDEX", idxNode.operation());
		assertTrue(idxNode.details().contains(HashIndex.INDEX_NAME));
		assertEquals(2, idxNode.estimatedRows());
		assertTrue(idxNode.children().isEmpty());

		System.out.println("ExplainNode:"+idxNode);
		
		FilterExpression notDept = FilterExpression.newBuilder()
			.beginNot(BinaryCondition.Equal(Operand.of(deptCol), Operand.of("ENG")))
			.build();
		ExplainNode notNode = v2.plan(new QueryDefinition(notDept, null), indexedModel).getSource().explain();
		assertEquals("FULLSCAN", notNode.operation());
		assertEquals(4, notNode.estimatedRows());
		assertTrue(notNode.children().isEmpty());
		
		System.out.println("ExplainNode:"+notDept);
	}

	@Test
	void testExplainComplexNestedIntersectionAndUnionTree() throws Exception {
		// (DEPT='ENG' AND (ROLE='DEV' OR ROLE='REP')) AND AGE >= 30
		FilterExpression complex = FilterExpression.newBuilder()
			.begin(BinaryCondition.Equal(Operand.of(deptCol), Operand.of("ENG")))
			.and(new OrCondition(
				BinaryCondition.Equal(Operand.of(roleCol), Operand.of("DEV")),
				BinaryCondition.Equal(Operand.of(roleCol), Operand.of("REP"))
			))
			.and(BinaryCondition.GreaterThanEqual(Operand.of(ageCol), Operand.of(30)))
			.build();

		ExplainNode root = v2.plan(new QueryDefinition(complex, null), indexedModel).getSource().explain();
		assertEquals("INTERSECTION", root.operation());
		assertEquals(2, root.children().size());

		ExplainNode leftAnd = root.children().get(0);
		assertEquals("INTERSECTION", leftAnd.operation());
		assertEquals(2, leftAnd.children().size());

		ExplainNode deptIdx = leftAnd.children().get(0);
		assertEquals("INDEX", deptIdx.operation());
		assertEquals(2, deptIdx.estimatedRows());

		ExplainNode roleUnion = leftAnd.children().get(1);
		assertEquals("UNION", roleUnion.operation());
		assertEquals(3, roleUnion.estimatedRows()); // 1 DEV + 2 REP
		assertEquals(2, roleUnion.children().size());
		assertEquals("INDEX", roleUnion.children().get(0).operation());
		assertEquals("INDEX", roleUnion.children().get(1).operation());

		ExplainNode ageLeaf = root.children().get(1);
		assertEquals("PARTIAL", ageLeaf.operation());
		assertTrue(ageLeaf.estimatedRows() > 0 && ageLeaf.estimatedRows() <= 4);
	}

	@Test
	void testExplainQueryPlannerV1() throws Exception {
		FilterExpression indexed = FilterExpression.newBuilder()
			.begin(BinaryCondition.Equal(Operand.of(deptCol), Operand.of("ENG")))
			.build();
		ExplainNode v1Idx = v1.plan(new QueryDefinition(indexed, null), indexedModel).getSource().explain();
		assertEquals("INDEX", v1Idx.operation());
		assertEquals(2, v1Idx.estimatedRows());

		System.out.println("ExplainNode:"+v1Idx);
		
		FilterExpression fallback = FilterExpression.newBuilder()
			.begin(BinaryCondition.GreaterThan(Operand.of(ageCol), Operand.of(30)))
			.build();
		ExplainNode v1Fallback = v1.plan(new QueryDefinition(fallback, null), indexedModel).getSource().explain();
		assertEquals("FULLSCAN", v1Fallback.operation());
		assertEquals(4, v1Fallback.estimatedRows());
		
		System.out.println("ExplainNode:"+fallback);
	}
}
