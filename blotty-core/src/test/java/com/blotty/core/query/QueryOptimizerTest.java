/*
 * SPDX-License-Identifier: Apache-2.0
 * Copyright (c) 2026 Francesco Bianchi
 */
package com.blotty.core.query;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.blotty.core.columns.Column;
import com.blotty.core.columns.ColumnsModel;
import com.blotty.core.commons.exceptions.ColumnsModelException;
import com.blotty.core.modifiers.filters.FilterExpression;
import com.blotty.core.modifiers.filters.conditions.AlwaysFalseCondition;
import com.blotty.core.modifiers.filters.conditions.AndCondition;
import com.blotty.core.modifiers.filters.conditions.IFilterCondition;
import com.blotty.core.modifiers.filters.conditions.NotCondition;
import com.blotty.core.modifiers.filters.conditions.Operand;
import com.blotty.core.modifiers.filters.conditions.OrCondition;
import com.blotty.core.modifiers.filters.conditions.binary.BinaryCondition;
import com.blotty.core.modifiers.filters.conditions.binary.operators.Equal;
import com.blotty.core.modifiers.filters.conditions.binary.operators.GreaterThan;
import com.blotty.core.modifiers.filters.conditions.binary.operators.LesserThan;
import com.blotty.core.modifiers.filters.conditions.binary.operators.LesserThanEqual;
import com.blotty.core.modifiers.filters.conditions.binary.operators.NotEqual;
import com.blotty.core.modifiers.filters.conditions.collection.CollectionCondition;
import com.blotty.core.modifiers.filters.conditions.collection.operators.In;
import com.blotty.core.modifiers.filters.conditions.unary.UnaryCondition;
import com.blotty.core.modifiers.filters.conditions.unary.operators.IsNull;
import com.blotty.core.types.FieldType;
import com.blotty.core.types.impl.IntegerField;

class QueryOptimizerTest {

	private QueryOptimizer optimizer;
	private Column colA;
	private Column colB;

	@BeforeEach
	void setUp() throws ColumnsModelException {
		ColumnsModel colModel = ColumnsModel.newBuilder()
				.add(Column.newBuilder("PK", true).type(FieldType.STRING_TYPE))
				.add(Column.newBuilder("A").type(FieldType.INTEGER_TYPE))
				.add(Column.newBuilder("B").type(FieldType.INTEGER_TYPE))
				.build();
		colA = colModel.getColumn("A");
		colB = colModel.getColumn("B");
		optimizer = new QueryOptimizer();
	}

	@Test
	void testNullOrFilterlessQueryDefinitionReturnedUnchanged() {
		assertNull(optimizer.optimize(null));

		QueryDefinition noFilter = new QueryDefinition(null, null);
		assertSame(noFilter, optimizer.optimize(noFilter));
	}

	@Test
	void testDoubleNotElimination() {
		IFilterCondition inner = BinaryCondition.Equal(Operand.of(colA), Operand.of(IntegerField.of(10)));
		QueryDefinition qd = new QueryDefinition(new FilterExpression(new NotCondition(new NotCondition(inner))), null);

		IFilterCondition root = optimizer.optimize(qd).getFilter().getRoot();
		BinaryCondition bc = assertInstanceOf(BinaryCondition.class, root);
		assertInstanceOf(Equal.class, bc.getOperator());
		assertEquals(colA, bc.getLeft().getColumn());
		assertEquals(IntegerField.of(10), bc.getRight().getConst());
	}

	@Test
	void testNotBinaryNegation() {
		IFilterCondition cond = new NotCondition(
				BinaryCondition.GreaterThanEqual(Operand.of(colA), Operand.of(IntegerField.of(10))));
		QueryDefinition qd = new QueryDefinition(new FilterExpression(cond), null);

		BinaryCondition bc = assertInstanceOf(BinaryCondition.class, optimizer.optimize(qd).getFilter().getRoot());
		assertInstanceOf(LesserThan.class, bc.getOperator());
	}

	@Test
	void testDeMorganNotAnd() {
		IFilterCondition cond = new NotCondition(new AndCondition(
				BinaryCondition.GreaterThan(Operand.of(colA), Operand.of(IntegerField.of(10))),
				BinaryCondition.Equal(Operand.of(colB), Operand.of(IntegerField.of(1)))));
		QueryDefinition qd = new QueryDefinition(new FilterExpression(cond), null);

		OrCondition or = assertInstanceOf(OrCondition.class, optimizer.optimize(qd).getFilter().getRoot());
		BinaryCondition left = assertInstanceOf(BinaryCondition.class, or.getLeft());
		BinaryCondition right = assertInstanceOf(BinaryCondition.class, or.getRight());
		assertInstanceOf(LesserThanEqual.class, left.getOperator());
		assertInstanceOf(NotEqual.class, right.getOperator());
	}

	@Test
	void testDeMorganNotOr() {
		IFilterCondition cond = new NotCondition(new OrCondition(
				BinaryCondition.GreaterThan(Operand.of(colA), Operand.of(IntegerField.of(10))),
				BinaryCondition.Equal(Operand.of(colB), Operand.of(IntegerField.of(1)))));
		QueryDefinition qd = new QueryDefinition(new FilterExpression(cond), null);

		AndCondition and = assertInstanceOf(AndCondition.class, optimizer.optimize(qd).getFilter().getRoot());
		BinaryCondition left = assertInstanceOf(BinaryCondition.class, and.getLeft());
		BinaryCondition right = assertInstanceOf(BinaryCondition.class, and.getRight());
		assertInstanceOf(LesserThanEqual.class, left.getOperator());
		assertInstanceOf(NotEqual.class, right.getOperator());
	}

	@Test
	void testNotWithNonNegatableConditionPreservesNot() {
		IFilterCondition unary = new UnaryCondition(Operand.of(colA), IsNull.build());
		QueryDefinition qd = new QueryDefinition(new FilterExpression(new NotCondition(unary)), null);

		NotCondition not = assertInstanceOf(NotCondition.class, optimizer.optimize(qd).getFilter().getRoot());
		assertInstanceOf(UnaryCondition.class, not.getCondition());
	}

	@Test
	void testNormalizeConstOnLeftToRight() {
		IFilterCondition cond = BinaryCondition.LesserThan(Operand.of(IntegerField.of(10)), Operand.of(colA));
		QueryDefinition qd = new QueryDefinition(new FilterExpression(cond), null);

		BinaryCondition bc = assertInstanceOf(BinaryCondition.class, optimizer.optimize(qd).getFilter().getRoot());
		assertTrue(bc.getLeft().isColumn());
		assertTrue(bc.getRight().isConst());
		assertInstanceOf(GreaterThan.class, bc.getOperator());
	}

	@Test
	void testAndContradictionProducesAlwaysFalse() {
		IFilterCondition cond = new AndCondition(
				new AndCondition(
						BinaryCondition.Equal(Operand.of(colA), Operand.of(IntegerField.of(10))),
						BinaryCondition.Equal(Operand.of(colB), Operand.of(IntegerField.of(1)))),
				BinaryCondition.Equal(Operand.of(colA), Operand.of(IntegerField.of(11))));
		QueryDefinition qd = new QueryDefinition(new FilterExpression(cond), null);

		assertInstanceOf(AlwaysFalseCondition.class, optimizer.optimize(qd).getFilter().getRoot());
	}

	@Test
	void testAndDuplicateEqualityIsDeduplicated() {
		IFilterCondition cond = new AndCondition(
				new AndCondition(
						BinaryCondition.Equal(Operand.of(colA), Operand.of(IntegerField.of(10))),
						BinaryCondition.Equal(Operand.of(colB), Operand.of(IntegerField.of(1)))),
				BinaryCondition.Equal(Operand.of(colA), Operand.of(IntegerField.of(10))));
		QueryDefinition qd = new QueryDefinition(new FilterExpression(cond), null);

		AndCondition and = assertInstanceOf(AndCondition.class, optimizer.optimize(qd).getFilter().getRoot());
		BinaryCondition left = assertInstanceOf(BinaryCondition.class, and.getLeft());
		BinaryCondition right = assertInstanceOf(BinaryCondition.class, and.getRight());
		assertEquals(colA, left.getLeft().getColumn());
		assertEquals(colB, right.getLeft().getColumn());
	}

	@Test
	void testAndShortCircuitsOnAlwaysFalse() {
		IFilterCondition cond = new AndCondition(
				AlwaysFalseCondition.build(),
				BinaryCondition.Equal(Operand.of(colB), Operand.of(IntegerField.of(1))));
		QueryDefinition qd = new QueryDefinition(new FilterExpression(cond), null);

		assertInstanceOf(AlwaysFalseCondition.class, optimizer.optimize(qd).getFilter().getRoot());
	}

	@Test
	void testOrMultipleEqualitiesSimplifiedToIn() {
		IFilterCondition cond = new OrCondition(
				new OrCondition(
						BinaryCondition.Equal(Operand.of(colA), Operand.of(IntegerField.of(10))),
						BinaryCondition.Equal(Operand.of(colA), Operand.of(IntegerField.of(100)))),
				BinaryCondition.Equal(Operand.of(colA), Operand.of(IntegerField.of(1000))));
		QueryDefinition qd = new QueryDefinition(new FilterExpression(cond), null);

		CollectionCondition in = assertInstanceOf(CollectionCondition.class, optimizer.optimize(qd).getFilter().getRoot());
		assertInstanceOf(In.class, in.getOperator());
		assertEquals(colA, in.getBase().getColumn());
	}

	@Test
	void testOrDuplicateEqualitiesSimplifiedToSingleEqual() {
		IFilterCondition cond = new OrCondition(
				BinaryCondition.Equal(Operand.of(colA), Operand.of(IntegerField.of(10))),
				BinaryCondition.Equal(Operand.of(colA), Operand.of(IntegerField.of(10))));
		QueryDefinition qd = new QueryDefinition(new FilterExpression(cond), null);

		BinaryCondition bc = assertInstanceOf(BinaryCondition.class, optimizer.optimize(qd).getFilter().getRoot());
		assertInstanceOf(Equal.class, bc.getOperator());
		assertEquals(IntegerField.of(10), bc.getRight().getConst());
	}

	@Test
	void testOrMixedEqualitiesAndOtherCondition() {
		IFilterCondition cond = new OrCondition(
				new OrCondition(
						BinaryCondition.Equal(Operand.of(colA), Operand.of(IntegerField.of(10))),
						BinaryCondition.Equal(Operand.of(colA), Operand.of(IntegerField.of(20)))),
				BinaryCondition.GreaterThan(Operand.of(colB), Operand.of(IntegerField.of(5))));
		QueryDefinition qd = new QueryDefinition(new FilterExpression(cond), null);

		OrCondition or = assertInstanceOf(OrCondition.class, optimizer.optimize(qd).getFilter().getRoot());
		assertInstanceOf(BinaryCondition.class, or.getLeft());
		CollectionCondition right = assertInstanceOf(CollectionCondition.class, or.getRight());
		assertInstanceOf(In.class, right.getOperator());
	}
}
