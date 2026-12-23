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

public class DoubleField implements IGenericField<DoubleField> {

	private final double value;
	
	public static final DoubleField ZERO = new DoubleField( 0.0d );
	public static final DoubleField ONE = new DoubleField( 1.0d );
	public static final DoubleField MAX_VALUE = new DoubleField( Double.MAX_VALUE );
	public static final DoubleField MIN_VALUE = new DoubleField( -Double.MAX_VALUE );
	public static final DoubleField NULL = new DoubleField( 0.0d ) {
		@Override
		public boolean isNull() {
			return true;
		}
		@Override
		public String toString() {
			return "NaN";
		}
		@Override
		public int hashCode() {
			return 0;
		}
	};
	
	public static DoubleField of(String str) {
		return new DoubleField( Double.valueOf(str) );
	}
	public static DoubleField of(long v) {
		return of((double)v);
	}
	public static DoubleField of(float v) {
		return of((double)v);
	}
	public static DoubleField of(int v) {
		return of((double)v);
	}
	public static DoubleField of(boolean v) {
		return of(v?1.0:0.0);
	}
	public static DoubleField of(double v) {
		if ( v==0.0 ) {
			return ZERO;
		}
		if ( v==1.0 ) {
			return ONE;
		}
		return new DoubleField( v );
	}
	
	DoubleField( double v ){
		this.value = v;
	}
	
	@Override
	public FieldType getType() {
		return FieldType.DOUBLE_TYPE;
	}
	
	@Override
	public int hashCode() {
		return Double.hashCode(value);
	}
	
	@Override
	public boolean equals(Object other) {
	    if (!(other instanceof DoubleField f)) {
	        return false;
	    }
		if (isNull() || f.isNull()) {
	    	return isNull() && f.isNull();
	    }
	    return Double.compare(value, f.value) == 0;
	}

	@Override
	public String toString() {
		return String.valueOf(value);
	}

	@Override
	public int compareTo(DoubleField other) {
	    if (isNull()) {
	        return other.isNull() ? 0 : -1;
	    }
	    if (other.isNull()) {
	        return 1;
	    }
	    return Double.compare(value, other.value);
	}
	
	public double getValue() {
		return value;
	}
	
	@Override
	public boolean isNumeric() {
		return true;
	}
	
	@Override
	public BigDecimal asBigDecimal() {
		 if (isNull() || !Double.isFinite(value)) {
	        throw new ArithmeticException(
	            "Cannot convert NULL or non-finite DoubleField to BigDecimal"
	        );
	    }
		return BigDecimal.valueOf(value);
	}
}

