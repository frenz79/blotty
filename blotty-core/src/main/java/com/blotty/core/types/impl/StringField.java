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
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

import com.blotty.core.types.FieldType;
import com.blotty.core.types.IGenericField;

public class StringField implements IGenericField<StringField> {
	
	public static final StringField EMPTY = StringField.of("");
	public static final StringField MAX_VALUE = EMPTY;
	public static final StringField MIN_VALUE = EMPTY;
	public static final StringField NULL = new StringField( new byte[] {} ) {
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
	
	private final byte[] value;
	private final int hash;
	
	public static StringField of(int v) {
		return of(String.valueOf(v));
	}
	public static StringField of(float v) {
		return of(String.valueOf(v));
	}
	public static StringField of(double v) {
		return of(String.valueOf(v));
	}
	public static StringField of(long v) {
		return of(String.valueOf(v));
	}
	public static StringField of(boolean v) {
		return of(String.valueOf(v));
	}
	public static StringField of( String v ) {
		return new StringField( v.getBytes(StandardCharsets.UTF_8) );
	}
	
	StringField( byte[] v ){
		this.value = v;
		this.hash = Arrays.hashCode( v );
	}
	
	@Override
	public FieldType getType() {
		return FieldType.STRING_TYPE;
	}
	
	@Override
	public int hashCode() {
		return hash;
	}

	@Override
	public boolean equals(Object other) {
	    if (!(other instanceof StringField f)) {
	        return false;
	    }
	    if (isNull() || f.isNull()) {
	    	return isNull() && f.isNull();
	    }
	    return Arrays.equals(value, ((StringField)other).value);
	}
	
	@Override
	public String toString() {
		return new String(value, StandardCharsets.UTF_8);
	}

	@Override
	public int compareTo(StringField other) {
		return hash==other.hash?0:Arrays.compareUnsigned(value, other.value);
	}

	public int length() {
		return value.length;
	}
	
	public boolean endsWith(char c) {
		return value.length>0 && value[value.length-1] == c;
	}
	
	public boolean startsWith(char c) {
		return value.length>0 && value[0] == c;
	}
	
	public boolean startsWith(StringField str, int start) {
		return startsWith(str, start, str.length());
	}
	
	public boolean startsWith(StringField str, int start, int len) {
		return value.length>=len && Arrays.equals(value, 0, len, str.value, start, start+len);
	}
	
	public boolean endsWith(StringField str, int start) {
		return endsWith(str, start, str.length());
	}
	
	public boolean endsWith(StringField str, int start, int len) {
		return value.length>=len && Arrays.equals(value, value.length-len, value.length, str.value, start, start+len);
	}
	
	public boolean contains(StringField other) {
		if (other == null) {
	        return false;
	    }
	    return contains(other, 0, other.length());
	}
	
	public boolean contains(StringField other, int start, int len) {
		if (other == null) {
	        return false;
	    }
		if (start<0 || len<0 || start > other.value.length - len) {
			throw new IndexOutOfBoundsException();
		}
		if (len==0) return true;
		if (len>value.length) return false;
		
	    byte[] haystack = value;
	    byte[] needle = other.value;
	
	    int n = len;//needle.length;
	    int h = haystack.length;
		
	    byte first = needle[start];
	
	    outer:
	    for (int i = 0; i <= h - n; i++) {
	       if (haystack[i] != first) {
	            continue;
	        }	
	        for (int j = start+1; j < n; j++) {
	            if (haystack[i + j] != needle[j]) {
	                continue outer;
	            }
	        }	
	        return true;
	    }	
	    return false;
	}

	public byte[] getValue() {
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
