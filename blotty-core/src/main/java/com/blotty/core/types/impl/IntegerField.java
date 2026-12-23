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

public class IntegerField implements IGenericField<IntegerField> {

	private final int value;
	
	public static final IntegerField ZERO = new IntegerField( 0 );
	public static final IntegerField ONE = new IntegerField( 1 );
	public static final IntegerField TEN = new IntegerField( 10 );
	public static final IntegerField ONE_HUNDRED = new IntegerField( 100 );
	public static final IntegerField ONE_THOUSAND = new IntegerField( 1000 );
	
	public static final IntegerField MAX_VALUE = new IntegerField( Integer.MAX_VALUE );
	public static final IntegerField MIN_VALUE = new IntegerField( Integer.MIN_VALUE );
	public static final IntegerField NULL = new IntegerField( 0 ) {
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
	
	public static IntegerField of(String str) {
		return new IntegerField( Integer.valueOf(str) );
	}
	public static IntegerField of(float v) {
		return of((int)v);
	}
	public static IntegerField of(double v) {
		if (!Double.isFinite(v)
	            || v < Integer.MIN_VALUE
	            || v >= 2147483648.0
	            || v != Math.rint(v)) {
	
	        throw new IllegalArgumentException(
	            "Invalid INTEGER value: " + v
	        );
	    }
		return of((int)v);
	}
	public static IntegerField of(long v) {
		return of(Math.toIntExact(v));
	}
	public static IntegerField of(boolean v) {
		return of(v?1:0);
	}
	public static IntegerField of(int v) {
		switch(v) {
		case 0: return ZERO;
		case 1: return ONE;
		case 10: return TEN;
		case 100: return ONE_HUNDRED;
		case 1000: return ONE_THOUSAND;
		}
		return new IntegerField( v );
	}
	
	IntegerField( int v ){
		this.value = v;
	}
	
	@Override
	public FieldType getType() {
		return FieldType.INTEGER_TYPE;
	}
	
	@Override
	public int hashCode() {
		return value;
	}
	
	@Override
	public boolean equals(Object other) {
	    if (this == other) {
	        return true;
	    }	
	    if (!(other instanceof IntegerField f)) {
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
	
	public int getValue() {
		return value;
	}

	@Override
	public int compareTo(IntegerField other) {
	    if (isNull()) {
	        return other.isNull() ? 0 : -1;
	    }
	    if (other.isNull()) {
	        return 1;
	    }
	    return Integer.compare(value, other.value);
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
