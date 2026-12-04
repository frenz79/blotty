/*
 * Copyright 2026 Francesco Bianchi
 *
 * Licensed under the Apache License, Version 2.0.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package com.blotty.core.types;

import java.time.LocalDate;
import java.time.LocalDateTime;

import com.blotty.core.types.impl.BooleanField;
import com.blotty.core.types.impl.DateField;
import com.blotty.core.types.impl.DateTimeField;
import com.blotty.core.types.impl.DoubleField;
import com.blotty.core.types.impl.EpochField;
import com.blotty.core.types.impl.FloatField;
import com.blotty.core.types.impl.IntegerField;
import com.blotty.core.types.impl.LongField;
import com.blotty.core.types.impl.ShortField;
import com.blotty.core.types.impl.StringField;

public enum FieldType {
	
	STRING_TYPE(StringField.MIN_VALUE, StringField.MAX_VALUE){
		@Override	public IGenericField<?> of(boolean v){return StringField.of(v);	}
		@Override	public IGenericField<?> of(int    v){return StringField.of(v);	}
		@Override	public IGenericField<?> of(long   v){return StringField.of(v);	}
		@Override	public IGenericField<?> of(float  v){return StringField.of(v);	}
		@Override	public IGenericField<?> of(double v){return StringField.of(v);	}
		@Override	public IGenericField<?> of(String v){return StringField.of(v);	}
		@Override	public IGenericField<?> ofNull(    ){return StringField.NULL;	}
	},	
	BOOLEAN_TYPE(BooleanField.FALSE, BooleanField.TRUE){
		@Override	public IGenericField<?> of(boolean v){return BooleanField.of(v);}
		@Override	public IGenericField<?> of(int    v){return BooleanField.of(v);	}
		@Override	public IGenericField<?> of(long   v){return BooleanField.of(v);	}
		@Override	public IGenericField<?> of(float  v){return BooleanField.of(v);	}
		@Override	public IGenericField<?> of(double v){return BooleanField.of(v);	}
		@Override	public IGenericField<?> of(String v){return BooleanField.of(v);	}
		@Override	public IGenericField<?> ofNull(    ){return BooleanField.NULL;	}
	},	
	SHORT_TYPE(ShortField.MIN_VALUE, ShortField.MAX_VALUE){
		@Override	public IGenericField<?> of(boolean v){return ShortField.of(v);	}
		@Override	public IGenericField<?> of(int    v){return ShortField.of(v);	}
		@Override	public IGenericField<?> of(long   v){return ShortField.of(v);	}
		@Override	public IGenericField<?> of(float  v){return ShortField.of(v);	}
		@Override	public IGenericField<?> of(double v){return ShortField.of(v);	}
		@Override	public IGenericField<?> of(String v){return ShortField.of(v);	}
		@Override	public IGenericField<?> ofNull(    ){return ShortField.NULL;	}
	},	
	INTEGER_TYPE(IntegerField.MIN_VALUE, IntegerField.MAX_VALUE){
		@Override	public IGenericField<?> of(boolean v){return IntegerField.of(v);	}
		@Override	public IGenericField<?> of(int    v){return IntegerField.of(v);	}
		@Override	public IGenericField<?> of(long   v){return IntegerField.of(v);	}
		@Override	public IGenericField<?> of(float  v){return IntegerField.of(v);	}
		@Override	public IGenericField<?> of(double v){return IntegerField.of(v);	}
		@Override	public IGenericField<?> of(String v){return IntegerField.of(v);	}
		@Override	public IGenericField<?> ofNull(    ){return IntegerField.NULL;	}
	},	
	LONG_TYPE(LongField.MIN_VALUE, LongField.MAX_VALUE){
		@Override	public IGenericField<?> of(boolean v){return LongField.of(v);	}
		@Override	public IGenericField<?> of(int    v){return LongField.of(v);	}
		@Override	public IGenericField<?> of(long   v){return LongField.of(v);	}
		@Override	public IGenericField<?> of(float  v){return LongField.of(v);	}
		@Override	public IGenericField<?> of(double v){return LongField.of(v);	}
		@Override	public IGenericField<?> of(String v){return LongField.of(v);	}
		@Override	public IGenericField<?> ofNull(    ){return LongField.NULL;	}
	},	
	FLOAT_TYPE(FloatField.MIN_VALUE, FloatField.MAX_VALUE){
		@Override	public IGenericField<?> of(boolean v){return FloatField.of(v);	}
		@Override	public IGenericField<?> of(int    v){return FloatField.of(v);	}
		@Override	public IGenericField<?> of(long   v){return FloatField.of(v);	}
		@Override	public IGenericField<?> of(float  v){return FloatField.of(v);	}
		@Override	public IGenericField<?> of(double v){return FloatField.of(v);	}
		@Override	public IGenericField<?> of(String v){return FloatField.of(v);	}
		@Override	public IGenericField<?> ofNull(    ){return FloatField.NULL;	}
	},
	DOUBLE_TYPE(DoubleField.MIN_VALUE, DoubleField.MAX_VALUE){
		@Override	public IGenericField<?> of(boolean v){return DoubleField.of(v);	}
		@Override	public IGenericField<?> of(int    v){return DoubleField.of(v);	}
		@Override	public IGenericField<?> of(long   v){return DoubleField.of(v);	}
		@Override	public IGenericField<?> of(float  v){return DoubleField.of(v);	}
		@Override	public IGenericField<?> of(double v){return DoubleField.of(v);	}
		@Override	public IGenericField<?> of(String v){return DoubleField.of(v);	}
		@Override	public IGenericField<?> ofNull(    ){return DoubleField.NULL;	}
	},
	DATE_TYPE(DateField.MIN_VALUE, DateField.MAX_VALUE){
		@Override	public IGenericField<?> of(LocalDate v){return DateField.of(v);}
		@Override	public IGenericField<?> of(String v){return DateField.of(v);	}
		@Override	public IGenericField<?> ofNull(    ){return DateField.NULL;	}
	},
	DATE_TIME_TYPE(DateTimeField.MIN_VALUE, DateTimeField.MAX_VALUE){
		@Override	public IGenericField<?> of(LocalDateTime v){return DateTimeField.of(v);}
		@Override	public IGenericField<?> of(String v){return DateTimeField.of(v);	}
		@Override	public IGenericField<?> ofNull(    ){return DateTimeField.NULL;	}
	},
	EPOCH_TYPE(EpochField.MIN_VALUE, EpochField.MAX_VALUE){
		@Override	public IGenericField<?> of(long   v){return EpochField.of(v);	}
		@Override	public IGenericField<?> of(String v){return EpochField.of(v);	}
		@Override	public IGenericField<?> ofNull(    ){return EpochField.NULL;	}
	}
	;

	public IGenericField<?> of(boolean v){throw new IllegalArgumentException();	}
	public IGenericField<?> of(int v){throw new IllegalArgumentException();	}
	public IGenericField<?> of(long v){throw new IllegalArgumentException();	}
	public IGenericField<?> of(float v){throw new IllegalArgumentException();	}
	public IGenericField<?> of(double v){throw new IllegalArgumentException();	}
	public IGenericField<?> of(String v){throw new IllegalArgumentException();	}
	public IGenericField<?> of(LocalDate v){throw new IllegalArgumentException();	}
	public IGenericField<?> of(LocalDateTime v){throw new IllegalArgumentException();	}
	public abstract IGenericField<?> ofNull();
	
	private final IGenericField<?> min;
	private final IGenericField<?> max;
	
	public IGenericField<?> getDefaultMax() {
		return max;
	}

	public IGenericField<?> getDefaultMin() {
		return min;
	}

	private FieldType(IGenericField<?> min, IGenericField<?> max) {
		this.min = min;
		this.max = max;
	}	
}
