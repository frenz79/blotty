/*
 * SPDX-License-Identifier: Apache-2.0
 * Copyright (c) 2026 Francesco Bianchi
 */
package com.blotty.core.types.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeMap;

import org.junit.jupiter.api.Test;

import com.blotty.core.types.FieldType;
import com.blotty.core.types.IGenericField;

class FieldsTest {

	@Test
	void testBooleanField() {
		assertEquals(FieldType.BOOLEAN_TYPE, BooleanField.TRUE.getType());
		assertFalse(BooleanField.TRUE.isNull());

		assertSame(BooleanField.TRUE, BooleanField.of(true));
		assertSame(BooleanField.FALSE, BooleanField.of(false));

		assertSame(BooleanField.TRUE, BooleanField.of(1));
		assertSame(BooleanField.FALSE, BooleanField.of(0));

		assertSame(BooleanField.TRUE, BooleanField.of("true"));
		assertSame(BooleanField.TRUE, BooleanField.of("True"));
		assertSame(BooleanField.TRUE, BooleanField.of("yes"));
		assertSame(BooleanField.TRUE, BooleanField.of("Y"));
		assertSame(BooleanField.TRUE, BooleanField.of("ok"));
		assertSame(BooleanField.TRUE, BooleanField.of("1"));
		assertSame(BooleanField.FALSE, BooleanField.of("false"));
		assertSame(BooleanField.FALSE, BooleanField.of("no"));

		assertEquals("true", BooleanField.TRUE.toString());
		assertEquals("false", BooleanField.FALSE.toString());

		assertEquals(BooleanField.TRUE, BooleanField.of(true));
		assertNotEquals(BooleanField.TRUE, BooleanField.FALSE);

		assertTrue(BooleanField.FALSE.compareTo(BooleanField.TRUE) < 0);
		assertTrue(BooleanField.TRUE.compareTo(BooleanField.FALSE) > 0);
		assertEquals(0, BooleanField.TRUE.compareTo(BooleanField.TRUE));
		assertTrue(BooleanField.TRUE.compareGeneric(BooleanField.NULL) > 0);
	}

	@Test
	void testIntegerField() {
		assertEquals(FieldType.INTEGER_TYPE, IntegerField.ZERO.getType());
		assertFalse(IntegerField.ZERO.isNull());

		assertSame(IntegerField.ZERO, IntegerField.of(0));
		assertSame(IntegerField.ONE, IntegerField.of(1));
		assertSame(IntegerField.TEN, IntegerField.of(10));
		assertSame(IntegerField.ONE_HUNDRED, IntegerField.of(100));
		assertSame(IntegerField.ONE_THOUSAND, IntegerField.of(1000));

		assertEquals(IntegerField.of(42), IntegerField.of("42"));
		assertEquals("42", IntegerField.of(42).toString());

		// Test comparison and overflow safety
		IntegerField min = IntegerField.of(Integer.MIN_VALUE);
		IntegerField one = IntegerField.of(1);
		assertTrue(min.compareTo(one) < 0);
		assertTrue(one.compareTo(min) > 0);
		assertEquals(0, one.compareTo(IntegerField.of(1)));
		assertTrue(one.compareGeneric(IntegerField.NULL) > 0);
	}

	@Test
	void testLongField() {
		assertEquals(FieldType.LONG_TYPE, LongField.ZERO.getType());
		assertFalse(LongField.ZERO.isNull());

		assertSame(LongField.ZERO, LongField.of(0L));
		assertSame(LongField.ONE, LongField.of(1L));
		assertSame(LongField.TEN, LongField.of(10L));
		assertSame(LongField.ONE_HUNDRED, LongField.of(100L));
		assertSame(LongField.ONE_THOUSAND, LongField.of(1000L));

		assertEquals(LongField.of(42L), LongField.of("42"));

		// Test values exceeding 2^32 to verify cache check doesn't truncate to zero
		long largeVal = 4_294_967_296L; // 2^32
		LongField large = LongField.of(largeVal);
		assertNotEquals(LongField.ZERO, large);
		assertEquals(String.valueOf(largeVal), large.toString());

		// Test comparison across large spans
		assertTrue(LongField.of(3_000_000_000L).compareTo(LongField.of(0L)) > 0);
		assertTrue(LongField.of(0L).compareTo(LongField.of(3_000_000_000L)) < 0);
		assertTrue(LongField.of(1L).compareGeneric(LongField.NULL) > 0);
	}

	@Test
	void testDoubleField() {
		assertEquals(FieldType.DOUBLE_TYPE, DoubleField.ZERO.getType());
		assertFalse(DoubleField.ZERO.isNull());

		assertSame(DoubleField.ZERO, DoubleField.of(0.0));
		assertSame(DoubleField.ONE, DoubleField.of(1.0));

		assertEquals(DoubleField.of(3.14), DoubleField.of("3.14"));

		// Test fractional comparison (must not truncate to 0)
		DoubleField d1 = DoubleField.of(1.2);
		DoubleField d2 = DoubleField.of(1.8);
		assertTrue(d1.compareTo(d2) < 0);
		assertTrue(d2.compareTo(d1) > 0);
		assertEquals(0, d1.compareTo(DoubleField.of(1.2)));
		assertTrue(d1.compareGeneric(DoubleField.NULL) > 0);
	}

	@Test
	void testFloatField() {
		assertEquals(FieldType.FLOAT_TYPE, FloatField.ZERO.getType());
		assertFalse(FloatField.ZERO.isNull());

		assertSame(FloatField.ZERO, FloatField.of(0.0f));
		assertSame(FloatField.ONE, FloatField.of(1.0f));

		assertEquals(FloatField.of(2.5f), FloatField.of("2.5"));

		// Test fractional comparison (must not truncate to 0)
		FloatField f1 = FloatField.of(1.2f);
		FloatField f2 = FloatField.of(1.8f);
		assertTrue(f1.compareTo(f2) < 0);
		assertTrue(f2.compareTo(f1) > 0);
		assertEquals(0, f1.compareTo(FloatField.of(1.2f)));
		assertTrue(f1.compareGeneric(FloatField.NULL) > 0);
	}

	@Test
	void testShortField() {
		assertEquals(FieldType.SHORT_TYPE, ShortField.ZERO.getType());
		assertFalse(ShortField.ZERO.isNull());

		assertSame(ShortField.ZERO, ShortField.of((short) 0));
		assertSame(ShortField.ONE, ShortField.of((short) 1));

		assertEquals(ShortField.of((short) 15), ShortField.of("15"));
		assertTrue(ShortField.of((short) 10).compareTo(ShortField.of((short) 20)) < 0);
		assertTrue(ShortField.of((short) 20).compareTo(ShortField.of((short) 10)) > 0);
		assertTrue(ShortField.of((short) 1).compareGeneric(ShortField.NULL) > 0);
	}

	@Test
	void testStringField() {
		StringField s1 = StringField.of("Hello World");
		StringField s2 = StringField.of("Hello");
		StringField s3 = StringField.of("Hello World");

		assertEquals(FieldType.STRING_TYPE, s1.getType());
		assertFalse(s1.isNull());
		assertEquals("Hello World", s1.toString());
		assertEquals(s1, s3);
		assertEquals(s1.hashCode(), s3.hashCode());
		assertNotEquals(s1, s2);

		// Test contains
		assertTrue(s1.contains(s2)); // "Hello World" contains "Hello"
		assertFalse(s2.contains(s1)); // "Hello" does NOT contain "Hello World"

		// Test compareTo
		assertTrue(s2.compareTo(s1) < 0);
		assertTrue(s1.compareTo(s2) > 0);
		assertEquals(0, s1.compareTo(s3));
	}

	@Test
	void testDateField() {
		LocalDate ld = LocalDate.of(2026, 12, 4);
		DateField d1 = DateField.of(2026, 12, 4);
		DateField d2 = DateField.of(ld);
		DateField dEarlier = DateField.of(2026, 1, 15);

		assertEquals(FieldType.DATE_TYPE, d1.getType());
		assertFalse(d1.isNull());
		assertTrue(DateField.NULL.isNull());

		assertEquals(2026, d1.getYear());
		assertEquals(12, d1.getMonth());
		assertEquals(4, d1.getDay());
		assertEquals(ld, d1.asLocalDate());

		assertEquals(d1, d2);
		assertEquals(d1.hashCode(), d2.hashCode());
		assertNotEquals(d1, dEarlier);

		assertTrue(dEarlier.compareTo(d1) < 0);
		assertTrue(d1.compareTo(dEarlier) > 0);
		assertEquals(0, d1.compareTo(d2));
		assertTrue(d1.compareGeneric(DateField.NULL) > 0);

		assertTrue(d1.isNumeric());
		assertEquals(BigDecimal.valueOf(d1.getValue()), d1.asBigDecimal());

		assertThrows(IllegalArgumentException.class, () -> DateField.of(2026, 0, 1));
		assertThrows(IllegalArgumentException.class, () -> DateField.of(2026, 13, 1));
		assertThrows(IllegalArgumentException.class, () -> DateField.of(2026, 1, 0));
		assertThrows(IllegalArgumentException.class, () -> DateField.of(2026, 1, 32));
	}

	@Test
	void testDateTimeField() {
		LocalDateTime ldt = LocalDateTime.of(2026, 12, 4, 17, 30, 45, 123_000_000);
		DateTimeField dt1 = DateTimeField.of(2026, 12, 4, 17, 30, 45, 123);
		DateTimeField dt2 = DateTimeField.of(ldt);
		DateTimeField dtNoMs = DateTimeField.of(2026, 12, 4, 17, 30, 45);
		DateTimeField dtEarlier = DateTimeField.of(2026, 12, 4, 17, 30, 44, 999);

		assertEquals(FieldType.DATE_TIME_TYPE, dt1.getType());
		assertFalse(dt1.isNull());
		assertTrue(DateTimeField.NULL.isNull());

		assertEquals(2026, dt1.getYear());
		assertEquals(12, dt1.getMonth());
		assertEquals(4, dt1.getDay());
		assertEquals(17, dt1.getHour());
		assertEquals(30, dt1.getMinute());
		assertEquals(45, dt1.getSecond());
		assertEquals(123, dt1.getMillisecond());
		assertEquals(0, dtNoMs.getMillisecond());
		assertEquals(ldt, dt1.asLocalDateTime());

		assertEquals(dt1, dt2);
		assertEquals(dt1.hashCode(), dt2.hashCode());
		assertNotEquals(dt1, dtNoMs);

		assertTrue(dtEarlier.compareTo(dt1) < 0);
		assertTrue(dt1.compareTo(dtEarlier) > 0);
		assertEquals(0, dt1.compareTo(dt2));
		assertTrue(dt1.compareGeneric(DateTimeField.NULL) > 0);

		assertTrue(dt1.isNumeric());
		assertEquals(BigDecimal.valueOf(dt1.getValue()), dt1.asBigDecimal());

		assertThrows(IllegalArgumentException.class, () -> DateTimeField.of(2026, 0, 1, 0, 0, 0));
		assertThrows(IllegalArgumentException.class, () -> DateTimeField.of(2026, 13, 1, 0, 0, 0));
		assertThrows(IllegalArgumentException.class, () -> DateTimeField.of(2026, 1, 0, 0, 0, 0));
		assertThrows(IllegalArgumentException.class, () -> DateTimeField.of(2026, 1, 32, 0, 0, 0));
	}

	@Test
	void testEpochField() {
		long ts = 1_700_000_000_123L;
		EpochField e1 = EpochField.of(ts);
		EpochField e2 = EpochField.of(String.valueOf(ts));
		EpochField eEarlier = EpochField.of(ts - 1000L);

		assertEquals(FieldType.EPOCH_TYPE, e1.getType());
		assertFalse(e1.isNull());
		assertTrue(EpochField.NULL.isNull());
		assertEquals(ts, e1.getValue());
		assertEquals(String.valueOf(ts), e1.toString());

		LocalDateTime expectedLdt = Instant.ofEpochMilli(ts).atZone(ZoneId.systemDefault()).toLocalDateTime();
		assertEquals(expectedLdt, e1.asLocalDateTime());

		assertEquals(e1, e2);
		assertEquals(e1.hashCode(), e2.hashCode());
		assertNotEquals(e1, eEarlier);
		assertTrue(e1.equals(EpochField.of(ts)));

		assertTrue(eEarlier.compareTo(e1) < 0);
		assertTrue(e1.compareTo(eEarlier) > 0);
		assertEquals(0, e1.compareTo(e2));
		assertTrue(e1.compareGeneric(EpochField.NULL) > 0);

		assertTrue(e1.isNumeric());
		assertEquals(BigDecimal.valueOf(ts), e1.asBigDecimal());
	}

	@Test
	void testTemporalFieldTypes() {
		LocalDate ld = LocalDate.of(2026, 5, 20);
		LocalDateTime ldt = LocalDateTime.of(2026, 5, 20, 10, 15, 30);

		assertEquals(DateField.of(ld), FieldType.DATE_TYPE.of(ld));
		assertSame(DateField.NULL, FieldType.DATE_TYPE.ofNull());

		assertEquals(DateTimeField.of(ldt), FieldType.DATE_TIME_TYPE.of(ldt));
		assertSame(DateTimeField.NULL, FieldType.DATE_TIME_TYPE.ofNull());

		assertEquals(EpochField.of(999L), FieldType.EPOCH_TYPE.of(999L));
		assertSame(EpochField.NULL, FieldType.EPOCH_TYPE.ofNull());
	}

	@Test
	void testBooleanFieldCompareGenericEqualsEquivalence() {
		assertCompareGenericEquivalentToEquals(List.of(
				BooleanField.FALSE,
				BooleanField.TRUE,
				BooleanField.of(false),
				BooleanField.of(true)
		));
	}

	@Test
	void testIntegerFieldCompareGenericEqualsEquivalence() {
		assertCompareGenericEquivalentToEquals(List.of(
				IntegerField.MIN_VALUE,
				IntegerField.of(-1),
				IntegerField.ZERO,
				IntegerField.of(0),
				IntegerField.ONE,
				IntegerField.of(42),
				IntegerField.of("42"),
				IntegerField.MAX_VALUE
		));
	}

	@Test
	void testLongFieldCompareGenericEqualsEquivalence() {
		assertCompareGenericEquivalentToEquals(List.of(
				LongField.MIN_VALUE,
				LongField.of(-1L),
				LongField.ZERO,
				LongField.of(0L),
				LongField.ONE,
				LongField.of(42L),
				LongField.of("42"),
				LongField.of(4_294_967_296L),
				LongField.MAX_VALUE
		));
	}

	@Test
	void testShortFieldCompareGenericEqualsEquivalence() {
		assertCompareGenericEquivalentToEquals(List.of(
				ShortField.MIN_VALUE,
				ShortField.of((short) -1),
				ShortField.ZERO,
				ShortField.of((short) 0),
				ShortField.ONE,
				ShortField.of((short) 15),
				ShortField.of("15"),
				ShortField.MAX_VALUE
		));
	}

	@Test
	void testDoubleFieldCompareGenericEqualsEquivalence() {
		assertCompareGenericEquivalentToEquals(List.of(
				DoubleField.of(Double.NEGATIVE_INFINITY),
				DoubleField.of(-1.5),
				DoubleField.of("-0.0"),
				DoubleField.ZERO,
				DoubleField.of(0.0),
				DoubleField.MIN_VALUE,
				DoubleField.ONE,
				DoubleField.of(3.14),
				DoubleField.of("3.14"),
				DoubleField.MAX_VALUE,
				DoubleField.of(Double.POSITIVE_INFINITY),
				DoubleField.of(Double.NaN)
		));
	}

	@Test
	void testFloatFieldCompareGenericEqualsEquivalence() {
		assertCompareGenericEquivalentToEquals(List.of(
				FloatField.of(Float.NEGATIVE_INFINITY),
				FloatField.of(-1.5f),
				FloatField.of("-0.0"),
				FloatField.ZERO,
				FloatField.of(0.0f),
				FloatField.MIN_VALUE,
				FloatField.ONE,
				FloatField.of(2.5f),
				FloatField.of("2.5"),
				FloatField.MAX_VALUE,
				FloatField.of(Float.POSITIVE_INFINITY),
				FloatField.of(Float.NaN)
		));
	}

	@Test
	void testStringFieldCompareGenericEqualsEquivalence() {
		assertCompareGenericEquivalentToEquals(List.of(
				StringField.EMPTY,
				StringField.of(""),
				StringField.of("Hello"),
				StringField.of("Hello World"),
				StringField.of("Hello World")
		));
	}

	@Test
	void testDateFieldCompareGenericEqualsEquivalence() {
		assertCompareGenericEquivalentToEquals(List.of(
				DateField.MIN_VALUE,
				DateField.of(2026, 1, 15),
				DateField.of(2026, 12, 4),
				DateField.of(LocalDate.of(2026, 12, 4)),
				DateField.MAX_VALUE
		));
	}

	@Test
	void testDateTimeFieldCompareGenericEqualsEquivalence() {
		assertCompareGenericEquivalentToEquals(List.of(
				DateTimeField.MIN_VALUE,
				DateTimeField.of(2026, 12, 4, 17, 30, 44, 999),
				DateTimeField.of(2026, 12, 4, 17, 30, 45),
				DateTimeField.of(2026, 12, 4, 17, 30, 45, 123),
				DateTimeField.of(LocalDateTime.of(2026, 12, 4, 17, 30, 45, 123_000_000)),
				DateTimeField.MAX_VALUE
		));
	}

	@Test
	void testEpochFieldCompareGenericEqualsEquivalence() {
		long ts = 1_700_000_000_123L;
		assertCompareGenericEquivalentToEquals(List.of(
				EpochField.MIN_VALUE,
				EpochField.of(-1L),
				EpochField.of(0L),
				EpochField.of(ts - 1000L),
				EpochField.of(ts),
				EpochField.of(String.valueOf(ts)),
				EpochField.MAX_VALUE
		));
	}

	@Test
	void testHashSetConsistency() {
	    Set<IGenericField<?>> values = new HashSet<>();
	    values.add(DoubleField.of(3.14));
	    assertTrue(
	        values.contains(DoubleField.of("3.14"))
	    );
	}

	@Test
	void testTreeMapConsistency() {
	    TreeMap<IGenericField<?>, String> map = new TreeMap<>();
	    map.put(IntegerField.of(10), "TEN");
	    assertEquals(
	        "TEN",
	        map.get(IntegerField.of("10"))
	    );
	}
	
	private static <T extends IGenericField<T>> void assertCompareGenericEquivalentToEquals(List<T> samples) {
		for (T a : samples) {
			assertFalse(a.compareGeneric(null) == 0,
					() -> "Expected compareGeneric(null) != 0 for " + a);
			assertFalse(a.equals(null),
					() -> "Expected equals(null) == false for " + a);
			for (T b : samples) {
				boolean equalsResult = a.equals(b);
				boolean compareZero = a.compareGeneric(b) == 0;
				if (a.equals(b)) {
				    assertEquals(
				        a.hashCode(),
				        b.hashCode(),
				        "Equal fields must have equal hash codes"
				    );
				}
				assertEquals(equalsResult, compareZero,
						() -> "Mismatch between equals and compareGeneric==0 for a=" + a + " (isNull=" + a.isNull()
								+ ") and b=" + b + " (isNull=" + b.isNull() + ")");
			}
		}
	}
}
