/*
 * Copyright 2026 Francesco Bianchi
 *
 * Licensed under the Apache License, Version 2.0.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package com.blotty.core.types;

import java.io.Serializable;
import java.math.BigDecimal;

public interface IGenericField<T extends IGenericField<T>> extends Comparable<T>, Serializable {

	public default boolean isNull() {
		return false;
	}
	
	public FieldType getType();
	
	/**
	 * generic util to get real type
	 */
	public default T value() {
		return (T)this;
	}
	
	public default int compareGeneric(IGenericField<?> v) {
		if (v != null && getType() != v.getType()) {
	        throw new IllegalArgumentException(
	            "Cannot compare %s with %s"
	                .formatted(getType(), v.getType())
	        );
	    }
		if (this==v) return 0;
		if (this.isNull()) {
			return (v==null || v.isNull())?0:-1;
		}
		if (v==null || v.isNull()) return 1;
		return compareTo((T)v);
	}

	public boolean isNumeric();
	
	public BigDecimal asBigDecimal();
}
