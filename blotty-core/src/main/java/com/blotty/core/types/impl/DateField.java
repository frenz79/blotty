/*
 * Copyright 2026 Francesco Bianchi
 *
 * Licensed under the Apache License, Version 2.0.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package com.blotty.core.types.impl;

import java.math.BigDecimal;
import java.time.LocalDate;

import com.blotty.core.types.FieldType;
import com.blotty.core.types.IGenericField;

public class DateField implements IGenericField<DateField> {

	//  Y: 12bit -> 9..20 
	//  M:  4bit -> 5..8
	//  D:  5bit -> 0..4
	private final int value;

	public static final DateField MAX_VALUE = new DateField( 4095, 12, 31 );
	public static final DateField MIN_VALUE = new DateField( 1, 1, 1 );
	
	public static final DateField NULL = new DateField( ) {
		@Override
		public boolean isNull() {
			return true;
		}
		@Override
		public String toString() {
			return "";
		}
		@Override
		public int hashCode() {
			return 0;
		}
	};
	
	static final int pack(int year, int month, int day) {
		if (year<=0 || year>4095) {
			throw new IllegalArgumentException("Invalid Year value, supported values [1..4095]");
		}
		if (month<1 || month>12) {
			throw new IllegalArgumentException("Invalid Month value, supported values [1..12]");
		}
		if (day<1 || day>31) {
			throw new IllegalArgumentException("Invalid Day value, supported values [1..31]");
		}
		return (year << 9 ) | (month << 5) | day;
	}
	
	public int getYear() {
		return (value >>> 9) & 0xFFF;
	}
	
	public int getMonth() {
		return (value >>> 5) & 0xF;
	}
	
	public int getDay() {
		return value & 0x1F;
	}
	
	public LocalDate asLocalDate() {
		return LocalDate.of(
			getYear(), 
			getMonth(), 
			getDay());
	}
	
	public static DateField of(LocalDate dt) {
		return of(
			dt.getYear(), 
			dt.getMonthValue(), 
			dt.getDayOfMonth()
		);
	}
	
	// ISO-8601 expected
	public static DateField of(String str) {
		return new DateField(LocalDate.parse(str));
	}
	
	public static DateField of(int year, int month, int day) {
		return new DateField(year, month, day);
	}
	
	public DateField(int year, int month, int day) {
		this.value = pack( year, month, day);
	}
	
	public DateField(LocalDate dt) {
		this.value = pack( dt.getYear(), dt.getMonthValue(), dt.getDayOfMonth());
	}
	
	// ISO-8601 expected
	public DateField(String str) {
		this(LocalDate.parse(str));
	}
	
	DateField() {
		this(0);
	}
	
	
	DateField(int maxValue) {
		this.value = maxValue;
	}

	@Override
	public int compareTo(DateField other) {
	    return Integer.compare(this.value, other.value);
	}
		
	@Override
	public FieldType getType() {
		return FieldType.DATE_TYPE;
	}
	
	@Override
	public int hashCode() {
		return value;
	}
	
	@Override
	public boolean equals( Object other ) {
	    if (!(other instanceof DateField f)) {
	        return false;
	    }
		if (isNull() || f.isNull()) {
	    	return isNull() && f.isNull();
	    }
		return value == f.value;
	}

	@Override
	public String toString() {
		return asLocalDate().toString();
	}

	public long getValue() {
		return value;
	}
	
	@Override
	public boolean isNumeric() {
		return true;
	}
	
	@Override
	public BigDecimal asBigDecimal() {
		return BigDecimal.valueOf(value);
	}
}
