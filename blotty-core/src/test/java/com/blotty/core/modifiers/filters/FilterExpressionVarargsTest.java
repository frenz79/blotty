/*
 * SPDX-License-Identifier: Apache-2.0
 * Copyright (c) 2026 Francesco Bianchi
 */
package com.blotty.core.modifiers.filters;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.blotty.core.columns.Column;
import com.blotty.core.columns.ColumnsModel;
import com.blotty.core.commons.exceptions.ColumnsModelException;
import com.blotty.core.commons.exceptions.FilterExpressionException;
import com.blotty.core.commons.exceptions.RowsModelException;
import com.blotty.core.commons.exceptions.RowsTypeException;
import com.blotty.core.modifiers.filters.conditions.IFilterCondition;
import com.blotty.core.modifiers.filters.conditions.Operand;
import com.blotty.core.modifiers.filters.conditions.binary.BinaryCondition;
import com.blotty.core.rows.Row;
import com.blotty.core.types.FieldType;

class FilterExpressionVarargsTest {

	private ColumnsModel colModel;
	private Column c1;
	private Column c2;
	private Column c3;

	@BeforeEach
	void setUp() throws ColumnsModelException {
		colModel = ColumnsModel.newBuilder()
				.add(Column.newBuilder("PK", true).type(FieldType.STRING_TYPE))
				.add(Column.newBuilder("C1").type(FieldType.STRING_TYPE))
				.add(Column.newBuilder("C2").type(FieldType.STRING_TYPE))
				.add(Column.newBuilder("C3").type(FieldType.STRING_TYPE))
				.build();
		c1 = colModel.getColumn("C1");
		c2 = colModel.getColumn("C2");
		c3 = colModel.getColumn("C3");
	}

	@Test
	void testVarargsApply() throws RowsTypeException, FilterExpressionException, RowsModelException {
		IFilterCondition cond1 = BinaryCondition.Equal(Operand.of(c1), Operand.of("A"));
		IFilterCondition cond2 = BinaryCondition.Equal(Operand.of(c2), Operand.of("B"));
		FilterExpression expr = FilterExpression.newBuilder().begin(cond1).and(cond2).build();

		Row match = Row.newBuilder(colModel).set(colModel.getKey(), "K1").set(c1, "A").set(c2, "B").set(c3, "C").build();
		Row mismatch1 = Row.newBuilder(colModel).set(colModel.getKey(), "K2").set(c1, "X").set(c2, "B").set(c3, "C").build();
		Row mismatch2 = Row.newBuilder(colModel).set(colModel.getKey(), "K3").set(c1, "A").set(c2, "X").set(c3, "C").build();

		assertTrue(expr.apply(match));
		assertFalse(expr.apply(mismatch1));
		assertFalse(expr.apply(mismatch2));
	}
}
