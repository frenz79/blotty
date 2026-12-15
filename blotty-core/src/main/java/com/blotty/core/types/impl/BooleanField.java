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

public class BooleanField implements IGenericField<BooleanField> {

	private boolean value;
	
	public static final BooleanField TRUE = new BooleanField( true );
	public static final BooleanField FALSE = new BooleanField( false );
	public static final BooleanField NULL = new BooleanField( false ) {
		@Override
		public boolean isNull() {
			return true;
		}
	};
	
	public static BooleanField of(String v) {
	    if (v == null) return FALSE;
	    String s = v.trim();
	    return (s.equalsIgnoreCase("true") || s.equalsIgnoreCase("yes") 
	            || s.equalsIgnoreCase("y") || s.equalsIgnoreCase("ok") 
	            || s.equals("1")) ? TRUE : FALSE;
	}

	@Override
	public int compareTo(BooleanField other) {
	    if (isNull()) {
	        return other.isNull() ? 0 : -1;
	    }
	    if (other.isNull()) {
	        return 1;
	    }
	    return Boolean.compare(value, other.value);
	}
		
	public static BooleanField of(int b) {
		return (b!=0)?TRUE:FALSE;
	}
	public static BooleanField of(float v) {
		return (v!=0.0f)?TRUE:FALSE;
	}
	public static BooleanField of(double v) {
		if (!Double.isFinite(v)) {
	        throw new IllegalArgumentException(
	            "Invalid boolean numeric value: " + v
	        );
	    }
		return (v!=0.0d)?TRUE:FALSE;
	}
	public static BooleanField of(long v) {
		return (v!=0l)?TRUE:FALSE;
	}
	public static BooleanField of(boolean v) {
		return (v)?TRUE:FALSE;
	}
	
	BooleanField( boolean v ){
		this.value = v;
	}
	
	@Override
	public FieldType getType() {
		return FieldType.BOOLEAN_TYPE;
	}
	
	@Override
	public int hashCode() {
		return (value)?1:0;
	}
	
	@Override
	public boolean equals(Object other) {
	    if (this == other) {
	        return true;
	    }	
	    if (!(other instanceof BooleanField f)) {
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

	public boolean getValue() {
		return value;
	}
	
	@Override
	public boolean isNumeric() {
		return false;
	}
	
	@Override
	public BigDecimal asBigDecimal() {
		throw new IllegalArgumentException("Method cannot be called for non numeric fields");
	}
}
