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

public class ShortField implements IGenericField<ShortField> {

	private short value;
	
	public static final ShortField ZERO = new ShortField( (short)0 );
	public static final ShortField ONE = new ShortField( (short)1 );
	public static final ShortField MAX_VALUE = new ShortField( Short.MAX_VALUE );
	public static final ShortField MIN_VALUE = new ShortField( Short.MIN_VALUE );
	public static final ShortField NULL = new ShortField( (short)0 ) {
		@Override
		public boolean isNull() {
			return true;
		}

		@Override
		public int hashCode() {
			return Integer.MIN_VALUE;
		}
	};
	
	public static ShortField of(String str) {
		return new ShortField( Short.valueOf(str) );
	}
	public static ShortField of(int v) {
		if (v < Short.MIN_VALUE || v > Short.MAX_VALUE) {
	        throw new IllegalArgumentException(
	            "Value out of SHORT range: " + v
	        );
	    }
		return of((short)v);
	}
	public static ShortField of(float v) {
		if (v < Short.MIN_VALUE || v > Short.MAX_VALUE) {
	        throw new IllegalArgumentException(
	            "Value out of SHORT range: " + v
	        );
	    }
		return of((short)v);
	}
	public static ShortField of(double v) {
		if (v < Short.MIN_VALUE || v > Short.MAX_VALUE) {
	        throw new IllegalArgumentException(
	            "Value out of SHORT range: " + v
	        );
	    }
		return of((short)v);
	}
	public static ShortField of(long v) {
		if (v < Short.MIN_VALUE || v > Short.MAX_VALUE) {
	        throw new IllegalArgumentException(
	            "Value out of SHORT range: " + v
	        );
	    }
		return of((short)v);
	}
	public static ShortField of(boolean v) {
		return of(v?1:0);
	}
	public static ShortField of(short v) {
		switch(v) {
		case 0: return ZERO;
		case 1: return ONE;
		}
		return new ShortField( v );
	}
	
	ShortField( short v ){
		this.value = v;
	}
	
	@Override
	public FieldType getType() {
		return FieldType.SHORT_TYPE;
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
	    if (!(other instanceof ShortField f)) {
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

	@Override
	public int compareTo(ShortField other) {
	    if (isNull()) {
	        return other.isNull() ? 0 : -1;
	    }
	    if (other.isNull()) {
	        return 1;
	    }	
	    return Short.compare(value, other.value);
	}
	
	public short getValue() {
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
