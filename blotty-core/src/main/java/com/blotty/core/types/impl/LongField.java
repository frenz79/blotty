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

import com.blotty.core.types.FieldType;
import com.blotty.core.types.IGenericField;

public class LongField implements IGenericField<LongField> {

	private long value;
	
	public static final LongField ZERO = new LongField( 0l );
	public static final LongField ONE = new LongField( 1l );
	public static final LongField TEN = new LongField( 10l );
	public static final LongField ONE_HUNDRED = new LongField( 100l );
	public static final LongField ONE_THOUSAND = new LongField( 1000l );
	public static final LongField MAX_VALUE = new LongField( Long.MAX_VALUE );
	public static final LongField MIN_VALUE = new LongField( Long.MIN_VALUE );
	public static final LongField NULL = new LongField( 0L ) {
		@Override
		public boolean isNull() {
			return true;
		}
	};
	
	public static LongField of(String str) {
		return new LongField( Long.parseLong(str) );
	}
	public static LongField of(float v) {
		return of((long)v);
	}
	public static LongField of(double v) {
	    if (!Double.isFinite(v)) {
	        throw new IllegalArgumentException(
	            "Non-finite LONG value: " + v);
	    }
	    if (v != Math.rint(v)) {
	        throw new IllegalArgumentException(
	            "Fractional LONG value: " + v);
	    }
	    if (v < -0x1.0p63 || v >= 0x1.0p63) {
	        throw new IllegalArgumentException(
	            "LONG value out of range: " + v);
	    }
	    return of((long)v);
	}
	public static LongField of(int v) {
		return of((long)v);
	}
	public static LongField of(boolean v) {
		return of(v?1:0);
	}
	public static LongField of(long v) {
	    if (v == 0L) return ZERO;
	    if (v == 1L) return ONE;
	    if (v == 10L) return TEN;
	    if (v == 100L) return ONE_HUNDRED;
	    if (v == 1000L) return ONE_THOUSAND;
	    return new LongField( v );
	}

	@Override
	public int compareTo(LongField other) {
	    if (isNull()) {
	        return other.isNull() ? 0 : -1;
	    }
	    if (other.isNull()) {
	        return 1;
	    }
	    return Long.compare(value, other.value);
	}
	
	LongField( long v ){
		this.value = v;
	}
	
	@Override
	public FieldType getType() {
		return FieldType.LONG_TYPE;
	}
	
	@Override
	public int hashCode() {
		return Long.hashCode(value);
	}
	
	@Override
	public boolean equals(Object other) {
	    if (this == other) {
	        return true;
	    }
	    if (!(other instanceof LongField f)) {
	        return false;
	    }
	    if (isNull() || f.isNull()) {
	        return isNull() && f.isNull();
	    }
	    return value == f.value;
	}

	@Override
	public String toString() {
		return String.valueOf(value);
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

