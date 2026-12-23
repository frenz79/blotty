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
import java.time.LocalDateTime;
import java.util.concurrent.TimeUnit;

import com.blotty.core.types.FieldType;
import com.blotty.core.types.IGenericField;

public class DateTimeField implements IGenericField<DateTimeField> {

	//  Y: 12bit
	//  M:  4bit
	//  D:  5bit
	//  h:  5bit
	//  m:  6bit
	//  s:  6bit
	// ms: 10bit
	private final long value;
		
	public static final DateTimeField MAX_VALUE = new DateTimeField( 4095, 12, 31, 23, 59, 59, 999  );
	public static final DateTimeField MIN_VALUE = new DateTimeField( 1, 1, 1, 0, 0, 0, 0 );
	
	public static final DateTimeField NULL = new DateTimeField( ) {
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
	
	public static DateTimeField of(LocalDateTime dt) {
		return of(
			dt.getYear(), 
			dt.getMonthValue(), 
			dt.getDayOfMonth(), 
			dt.getHour(), 
			dt.getMinute(), 
			dt.getSecond(), 
			(int)TimeUnit.NANOSECONDS.toMillis(dt.getNano())
		);
	}
	
	public static DateTimeField of(int year, int month, int day, int hour, int min, int sec) {
		return of(year, month, day, hour, min, sec, 0);
	}
	
	public static DateTimeField of(int year, int month, int day, int hour, int min, int sec, int ms) {
		return new DateTimeField( year, month, day, hour, min, sec, ms );
	}

	// ISO-8601 expected
	public static DateTimeField of(String str) {
		return new DateTimeField(LocalDateTime.parse(str));
	}
		
	// ISO-8601 expected YYYY-MM-DDTHH:MM:SS / YYYY-MM-DDTHH:MM:SS.SSS
	public DateTimeField(LocalDateTime dt) {
		this(dt.getYear(), 
			dt.getMonthValue(), 
			dt.getDayOfMonth(), 
			dt.getHour(), 
			dt.getMinute(), 
			dt.getSecond(), 
			(int)TimeUnit.NANOSECONDS.toMillis(dt.getNano()));
	}
	
	public DateTimeField(int year, int month, int day, int hour, int min, int sec, int ms) {
		this.value = pack( year, month, day, hour, min, sec, ms );
	}
	
	static final long pack(int year, int month, int day, int hour, int min, int sec, int ms) {
		if (year<=0 || year>4095) {
			throw new IllegalArgumentException("Invalid Year value, supported values [1..4095]");
		}
		if (month<1 || month>12) {
			throw new IllegalArgumentException("Invalid Month value, supported values [1..12]");
		}
		if (day<1 || day>31) {
			throw new IllegalArgumentException("Invalid Day value, supported values [1..31]");
		}
		if (hour<0 || hour>23) {
			throw new IllegalArgumentException("Invalid Hour value, supported values [0..23]");
		}
		if (min<0 || min>59) {
			throw new IllegalArgumentException("Invalid Minute value, supported values [0..59]");
		}
		if (sec<0 || sec>59) {
			throw new IllegalArgumentException("Invalid Second value, supported values [0..59]");
		}
		if (ms<0 || ms>999) {
			throw new IllegalArgumentException("Invalid Millisecond value, supported values [0..999]");
		}
		return 
		  (((long)year) << 36 )
		| (((long)month) << 32 )
		| (((long)day) << 27 )
		| (((long)hour) << 22 )
		| (((long)min) << 16 )
		| (((long)sec) << 10 )
		| ((long)ms);
	}
	
	public int getYear() {
		return (int)((value >>> 36) & 0xFFF);
	}
	
	public int getMonth() {
		return (int)((value >>> 32) & 0xF);
	}
	
	public int getDay() {
		return (int)((value >>> 27) & 0x1F);
	}
	
	public int getHour() {
		return (int)((value >>> 22) & 0x1F);
	}
	
	public int getMinute() {
		return (int)((value >>> 16) & 0x3F);
	}
	
	public int getSecond() {
		return (int)((value >>> 10) & 0x3F);
	}
	
	public int getMillisecond() {
		return (int)(value & 0x3FF);
	}
	
	public LocalDateTime asLocalDateTime() {
		return LocalDateTime.of(
			getYear(), 
			getMonth(), 
			getDay(), 
			getHour(), 
			getMinute(), 
			getSecond(),
			(int)TimeUnit.MILLISECONDS.toNanos(getMillisecond()));
	}
	
	DateTimeField() {
		this(0L);
	}

	DateTimeField(long maxValue) {
		this.value = maxValue;
	}

	@Override
	public int compareTo(DateTimeField other) {
	    return Long.compare(this.value, other.value);
	}
	
	@Override
	public FieldType getType() {
		return FieldType.DATE_TIME_TYPE;
	}
	
	@Override
	public int hashCode() {
		return Long.hashCode(value);
	}
	
	@Override
	public boolean equals( Object other ) {
	    if (!(other instanceof DateTimeField f)) {
	        return false;
	    }
		if (isNull() || f.isNull()) {
	    	return isNull() && f.isNull();
	    }
		return value == f.value;
	}

	@Override
	public String toString() {
		return asLocalDateTime().toString();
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
