package com.blotty.core.modifiers.filters.conditions.ternary;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.blotty.core.columns.Column;
import com.blotty.core.columns.ColumnsModel;
import com.blotty.core.commons.exceptions.ColumnsModelException;
import com.blotty.core.commons.exceptions.FilterExpressionException;
import com.blotty.core.commons.exceptions.RowsModelException;
import com.blotty.core.commons.exceptions.RowsTypeException;
import com.blotty.core.modifiers.filters.conditions.Operand;
import com.blotty.core.modifiers.filters.conditions.ternary.operators.Between;
import com.blotty.core.modifiers.filters.conditions.ternary.operators.NotBetween;
import com.blotty.core.rows.Row;
import com.blotty.core.types.FieldType;
import com.blotty.core.types.impl.IntegerField;

class TernaryConditionTest {

	private ColumnsModel colModel;
	private Column colVal;
	private Column colLow;
	private Column colHigh;

	@BeforeEach
	void setUp() throws ColumnsModelException {
		colModel = ColumnsModel.newBuilder()
				.add(Column.newBuilder("PK", true).type(FieldType.STRING_TYPE))
				.add(Column.newBuilder("VAL").type(FieldType.INTEGER_TYPE))
				.add(Column.newBuilder("LOW").type(FieldType.INTEGER_TYPE))
				.add(Column.newBuilder("HIGH").type(FieldType.INTEGER_TYPE))
				.build();
		colVal = colModel.getColumn("VAL");
		colLow = colModel.getColumn("LOW");
		colHigh = colModel.getColumn("HIGH");
	}

	@Test
	void testBetweenInclusiveBounds() throws RowsTypeException, RowsModelException, FilterExpressionException {
		TernaryCondition between = TernaryCondition.Between(
				Operand.of(colVal),
				Operand.of(IntegerField.of(10)),
				Operand.of(IntegerField.of(20)));

		Row rBelow = Row.newBuilder(colModel).set(colModel.getKey(), "K1").set(colVal, 9).build();
		Row rLow = Row.newBuilder(colModel).set(colModel.getKey(), "K2").set(colVal, 10).build();
		Row rMid = Row.newBuilder(colModel).set(colModel.getKey(), "K3").set(colVal, 15).build();
		Row rHigh = Row.newBuilder(colModel).set(colModel.getKey(), "K4").set(colVal, 20).build();
		Row rAbove = Row.newBuilder(colModel).set(colModel.getKey(), "K5").set(colVal, 21).build();
		Row rNull = Row.newBuilder(colModel).set(colModel.getKey(), "K6").setNull(colVal).build();

		assertFalse(between.apply(rBelow));
		assertTrue(between.apply(rLow));
		assertTrue(between.apply(rMid));
		assertTrue(between.apply(rHigh));
		assertFalse(between.apply(rAbove));
		assertFalse(between.apply(rNull));
	}

	@Test
	void testNotBetweenExclusiveBounds() throws RowsTypeException, RowsModelException, FilterExpressionException {
		TernaryCondition notBetween = TernaryCondition.NotBetween(
				Operand.of(colVal),
				Operand.of(IntegerField.of(10)),
				Operand.of(IntegerField.of(20)));

		Row rBelow = Row.newBuilder(colModel).set(colModel.getKey(), "K1").set(colVal, 9).build();
		Row rLow = Row.newBuilder(colModel).set(colModel.getKey(), "K2").set(colVal, 10).build();
		Row rMid = Row.newBuilder(colModel).set(colModel.getKey(), "K3").set(colVal, 15).build();
		Row rHigh = Row.newBuilder(colModel).set(colModel.getKey(), "K4").set(colVal, 20).build();
		Row rAbove = Row.newBuilder(colModel).set(colModel.getKey(), "K5").set(colVal, 21).build();
		Row rNull = Row.newBuilder(colModel).set(colModel.getKey(), "K6").setNull(colVal).build();

		assertTrue(notBetween.apply(rBelow));
		assertFalse(notBetween.apply(rLow));
		assertFalse(notBetween.apply(rMid));
		assertFalse(notBetween.apply(rHigh));
		assertTrue(notBetween.apply(rAbove));
		assertFalse(notBetween.apply(rNull));
	}

	@Test
	void testBetweenAndNotBetweenWithColumnBounds() throws RowsTypeException, RowsModelException, FilterExpressionException {
		TernaryCondition between = TernaryCondition.Between(
				Operand.of(colVal),
				Operand.of(colLow),
				Operand.of(colHigh));
		TernaryCondition notBetween = TernaryCondition.NotBetween(
				Operand.of(colVal),
				Operand.of(colLow),
				Operand.of(colHigh));

		Row rInside = Row.newBuilder(colModel).set(colModel.getKey(), "K1")
				.set(colVal, 15).set(colLow, 10).set(colHigh, 20).build();
		Row rOutside = Row.newBuilder(colModel).set(colModel.getKey(), "K2")
				.set(colVal, 25).set(colLow, 10).set(colHigh, 20).build();

		assertTrue(between.apply(rInside));
		assertFalse(notBetween.apply(rInside));
		assertFalse(between.apply(rOutside));
		assertTrue(notBetween.apply(rOutside));
	}

	@Test
	void testInvertedRange() throws RowsTypeException, RowsModelException, FilterExpressionException {
		TernaryCondition between = TernaryCondition.Between(
				Operand.of(colVal),
				Operand.of(IntegerField.of(20)),
				Operand.of(IntegerField.of(10)));
		TernaryCondition notBetween = TernaryCondition.NotBetween(
				Operand.of(colVal),
				Operand.of(IntegerField.of(20)),
				Operand.of(IntegerField.of(10)));

		Row r = Row.newBuilder(colModel).set(colModel.getKey(), "K1").set(colVal, 15).build();

		assertFalse(between.apply(r));
		assertTrue(notBetween.apply(r));
	}

	@Test
	void testConstantBaseThrowsException() throws RowsTypeException, RowsModelException {
		TernaryCondition between = TernaryCondition.Between(
				Operand.of(IntegerField.of(15)),
				Operand.of(IntegerField.of(10)),
				Operand.of(IntegerField.of(20)));
		Row r = Row.newBuilder(colModel).set(colModel.getKey(), "K1").set(colVal, 15).build();

		assertThrows(IllegalArgumentException.class, () -> between.apply(r));
	}

	@Test
	void testOperatorNegateAndInvert() {
		assertSame(NotBetween.build(), Between.build().negate());
		assertSame(Between.build(), NotBetween.build().negate());
		assertNull(Between.build().invert());
		assertNull(NotBetween.build().invert());
	}
}
