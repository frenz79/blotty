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
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;

import com.blotty.core.types.FieldType;
import com.blotty.core.types.IGenericField;

public class EpochField implements IGenericField<EpochField> {

	private final long value;

	public static final EpochField MAX_VALUE = new EpochField( Long.MAX_VALUE );
	public static final EpochField MIN_VALUE = new EpochField( Long.MIN_VALUE );
	
	public static final EpochField NULL = new EpochField( Long.MIN_VALUE ) {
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
	
	public static EpochField of(String str) {
		return new EpochField( Long.valueOf(str) );
	}
	public static EpochField of(long v) {
	    return new EpochField( v );
	}
	public static EpochField of(LocalDateTime v) {
	    return new EpochField( v.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli() );
	}
	@Override
	public int compareTo(EpochField other) {
	    return Long.compare(this.value, other.value);
	}
	
	EpochField( long v ){
		this.value = v;
	}
	
	@Override
	public FieldType getType() {
		return FieldType.EPOCH_TYPE;
	}
	
	@Override
	public int hashCode() {
		return Long.hashCode(value);
	}
	
	public LocalDateTime asLocalDateTime() {
        Instant instant = Instant.ofEpochMilli(value);
        ZoneId zoneId = ZoneId.systemDefault();
        return instant.atZone(zoneId).toLocalDateTime();
	}
	
	@Override
	public boolean equals( Object other ) {
		if (!(other instanceof EpochField f)) {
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
