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

public class FloatField implements IGenericField<FloatField> {

	private final float value;
	
	public static final FloatField ZERO = new FloatField( 0.0f );
	public static final FloatField ONE = new FloatField( 1.0f );
	public static final FloatField MAX_VALUE = new FloatField( Float.MAX_VALUE );
	public static final FloatField MIN_VALUE = new FloatField( -Float.MAX_VALUE );
	public static final FloatField NULL = new FloatField( Float.NaN ) {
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
	
	public static FloatField of(String str) {
		return new FloatField( Float.valueOf(str) );
	}
	public static FloatField of(long v) {
		return of((float)v);
	}
	public static FloatField of(double v) {
		return of((float)v);
	}
	public static FloatField of(int v) {
		return of((float)v);
	}
	public static FloatField of(boolean v) {
		return of(v?1.0f:0.0f);
	}
	public static FloatField of(float v) {
		if ( v==0.0f ) {
			return ZERO;
		}
		if ( v==1.0f ) {
			return ONE;
		}
		return new FloatField( v );
	}
	
	FloatField( float v ){
		this.value = v;
	}
	
	@Override
	public FieldType getType() {
		return FieldType.FLOAT_TYPE;
	}
	
	@Override
	public int hashCode() {
		return Float.hashCode(value);
	}
	
	@Override
	public boolean equals(Object other) {
	    if (!(other instanceof FloatField f)) {
    	    return false;
    	}
	    if (isNull() || f.isNull()) {
	    	return isNull() && f.isNull();
	    }
	    return Float.compare(value, f.value) == 0;
	}

	@Override
	public String toString() {
		return String.valueOf(value);
	}

	@Override
	public int compareTo(FloatField other) {
	    return Float.compare(this.value, other.value);
	}
	
	@Override
	public boolean isNumeric() {
		return true;
	}
	
	@Override
	public BigDecimal asBigDecimal() {
		 if (isNull() || !Float.isFinite(value)) {
	        throw new ArithmeticException(
	            "Cannot convert non-finite or NULL FloatField to BigDecimal"
	        );
	    }
		return BigDecimal.valueOf(value);
	}
}

