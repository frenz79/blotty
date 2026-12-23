/*
 * SPDX-License-Identifier: Apache-2.0
 * Copyright (c) 2026 Francesco Bianchi
 */
package com.blotty.core.modifiers.filters.conditions.collection;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.blotty.core.columns.Column;
import com.blotty.core.columns.ColumnsModel;
import com.blotty.core.commons.exceptions.ColumnsModelException;
import com.blotty.core.commons.exceptions.FilterExpressionException;
import com.blotty.core.commons.exceptions.RowsModelException;
import com.blotty.core.commons.exceptions.RowsTypeException;
import com.blotty.core.modifiers.filters.conditions.Operand;
import com.blotty.core.modifiers.filters.conditions.collection.operators.In;
import com.blotty.core.modifiers.filters.conditions.collection.operators.NotIn;
import com.blotty.core.rows.Row;
import com.blotty.core.types.FieldType;
import com.blotty.core.types.impl.IntegerField;
import com.blotty.core.types.impl.StringField;

class CollectionConditionTest {

	private ColumnsModel colModel;
	private Column colInt;
	private Column colInt2;
	private Column colInt3;
	private Column colStr;

	@BeforeEach
	void setUp() throws ColumnsModelException {
		colModel = ColumnsModel.newBuilder()
				.add(Column.newBuilder("PK", true).type(FieldType.STRING_TYPE))
				.add(Column.newBuilder("COL_INT").type(FieldType.INTEGER_TYPE))
				.add(Column.newBuilder("COL_INT_2").type(FieldType.INTEGER_TYPE))
				.add(Column.newBuilder("COL_INT_3").type(FieldType.INTEGER_TYPE))
				.add(Column.newBuilder("COL_STR").type(FieldType.STRING_TYPE))
				.build();
		colInt = colModel.getColumn("COL_INT");
		colInt2 = colModel.getColumn("COL_INT_2");
		colInt3 = colModel.getColumn("COL_INT_3");
		colStr = colModel.getColumn("COL_STR");
	}

	@Test
	void testInWithConstantOperands() throws RowsTypeException, RowsModelException, FilterExpressionException {
		CollectionCondition in = CollectionCondition.In(
				Operand.of(colInt),
				Operand.of(IntegerField.of(10)),
				Operand.of(IntegerField.of(20)),
				Operand.of(IntegerField.of(30)));

		Row rMatch = Row.newBuilder(colModel).set(colModel.getKey(), "K1").set(colInt, 20).build();
		Row rNoMatch = Row.newBuilder(colModel).set(colModel.getKey(), "K2").set(colInt, 25).build();
		Row rNull = Row.newBuilder(colModel).set(colModel.getKey(), "K3").setNull(colInt).build();

		assertTrue(in.apply(rMatch));
		assertFalse(in.apply(rNoMatch));
		assertFalse(in.apply(rNull));
	}

	@Test
	void testNotInWithConstantOperands() throws RowsTypeException, RowsModelException, FilterExpressionException {
		CollectionCondition notIn = CollectionCondition.NotIn(
				Operand.of(colInt),
				Operand.of(IntegerField.of(10)),
				Operand.of(IntegerField.of(20)),
				Operand.of(IntegerField.of(30)));

		Row rMatch = Row.newBuilder(colModel).set(colModel.getKey(), "K1").set(colInt, 20).build();
		Row rNoMatch = Row.newBuilder(colModel).set(colModel.getKey(), "K2").set(colInt, 25).build();
		Row rNull = Row.newBuilder(colModel).set(colModel.getKey(), "K3").setNull(colInt).build();

		assertFalse(notIn.apply(rMatch));
		assertTrue(notIn.apply(rNoMatch));
		assertFalse(notIn.apply(rNull));
	}

	@Test
	void testInWithColumnOperands() throws RowsTypeException, RowsModelException, FilterExpressionException {
		CollectionCondition in = CollectionCondition.In(
				Operand.of(colInt),
				List.of(Operand.of(colInt2), Operand.of(colInt3)));

		Row rMatch = Row.newBuilder(colModel).set(colModel.getKey(), "K1")
				.set(colInt, 15).set(colInt2, 10).set(colInt3, 15).build();
		Row rNoMatch = Row.newBuilder(colModel).set(colModel.getKey(), "K2")
				.set(colInt, 15).set(colInt2, 10).set(colInt3, 20).build();

		assertTrue(in.apply(rMatch));
		assertFalse(in.apply(rNoMatch));
	}

	@Test
	void testNotInWithColumnOperands() throws RowsTypeException, RowsModelException, FilterExpressionException {
		CollectionCondition notIn = CollectionCondition.NotIn(
				Operand.of(colInt),
				List.of(Operand.of(colInt2), Operand.of(colInt3)));

		Row rMatch = Row.newBuilder(colModel).set(colModel.getKey(), "K1")
				.set(colInt, 15).set(colInt2, 10).set(colInt3, 15).build();
		Row rNoMatch = Row.newBuilder(colModel).set(colModel.getKey(), "K2")
				.set(colInt, 15).set(colInt2, 10).set(colInt3, 20).build();

		assertFalse(notIn.apply(rMatch));
		assertTrue(notIn.apply(rNoMatch));
	}

	@Test
	void testInAndNotInWithStringsAndEmptyCollection() throws RowsTypeException, RowsModelException, FilterExpressionException {
		CollectionCondition inEmpty = CollectionCondition.In(Operand.of(colStr), List.of());
		CollectionCondition notInEmpty = CollectionCondition.NotIn(Operand.of(colStr), List.of());
		CollectionCondition inStr = CollectionCondition.In(
				Operand.of(colStr),
				Operand.of(StringField.of("A")),
				Operand.of(StringField.of("B")));

		Row rA = Row.newBuilder(colModel).set(colModel.getKey(), "K1").set(colStr, "A").build();
		Row rC = Row.newBuilder(colModel).set(colModel.getKey(), "K2").set(colStr, "C").build();

		assertFalse(inEmpty.apply(rA));
		assertTrue(notInEmpty.apply(rA));
		assertTrue(inStr.apply(rA));
		assertFalse(inStr.apply(rC));
	}

	@Test
	void testOperatorNegateAndInvert() {
		assertSame(NotIn.build(), In.build().negate());
		assertSame(In.build(), NotIn.build().negate());
		assertNull(In.build().invert());
		assertNull(NotIn.build().invert());
	}
}
