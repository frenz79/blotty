/*
 * Copyright 2026 Francesco Bianchi
 *
 * Licensed under the Apache License, Version 2.0.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package com.blotty.core.columns;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;

import com.blotty.core.commons.exceptions.ColumnsModelException;
import com.blotty.core.functions.FunctionHandler;
import com.blotty.core.types.FieldType;
import com.blotty.core.types.IGenericField;
import com.blotty.core.types.impl.StringField;

public final class Column {
	
	private int id = -1;
	private final String name;
	private FieldType type;
	private boolean cacheable;
	private boolean enabledStats;
	private final boolean isKey;
	
	private Map<String,Object> properties;
	private Map<String,IGenericField<?>> valuesCache;
	
	private ColumnStatistics statistics;
	
	// Only for computable columns
	private FunctionHandler computeFunc;
	private boolean immutable = false;
	
	public Column( String n, boolean isKey ){
		this.name = n;
		this.isKey = isKey;
	}
	
	public int getId() {
		return id;
	}

	public void setId(int id) {
		if (immutable && this.id>=0 && id!=this.id)
			throw new IllegalArgumentException("Colum id cannot be modified");
		this.id = id;
	}
	
	public void setType(FieldType type) {
		if (immutable)
			throw new IllegalArgumentException("Colum type cannot be modified");
		this.type = type;
	}

	public void setCacheable(boolean cacheable) {
		if (immutable)
			throw new IllegalArgumentException("Colum cacheable cannot be modified");
		this.cacheable = cacheable;
	}
	
	public void setEnabledStats(boolean enabledStats) {
		if (immutable)
			throw new IllegalArgumentException("Colum stats flag cannot be modified");
		this.enabledStats = enabledStats;
	}
	
	public void setProperty( String k, Object v ) {
		if (properties==null) {
			properties=new HashMap<>();
		}
		properties.put(k, v);
	}

	public String getName() {
		return name;
	}

	public boolean isCacheable() {
		return cacheable;
	}

	public Object getProperty( String k ) {
		return (properties==null)?null:properties.get(k);
	}

	public FieldType getType() {
		return type;
	}
	
	public IGenericField<?> newField(boolean v) {
		return type.of(v);
	}
	public IGenericField<?> newField(short v) {
		return type.of(v);
	}
	public IGenericField<?> newField(int v) {
		return type.of(v);
	}
	public IGenericField<?> newField(long v) {
		return type.of(v);
	}
	public IGenericField<?> newField(float v) {
		return type.of(v);
	}
	public IGenericField<?> newField(double v) {
		return type.of(v);
	}
	public IGenericField<?> newField(String v) {
		if (v == null || v.isEmpty()) {
			return type.ofNull();
		}
		if (type != FieldType.STRING_TYPE) {
			return type.of(v);
		}
		return (isCacheable())
		        ? valuesCache.computeIfAbsent(v, StringField::of)
		        : StringField.of(v);
	}
	
	public IGenericField<?> resolveCachedField(IGenericField<?> field) {
		if (!cacheable || !(field instanceof StringField)) {
			return field;
		}
		IGenericField<?> cached = valuesCache.get(field.toString());
		return (cached != null) ? cached : field;
	}
	
	public IGenericField<?> nullField() {
		return type.ofNull();
	}
		
	@Override
	public String toString() {
		return "Column [id=" + id + ", name=" + name + ", type=" + type + "]";
	}

	public boolean isKey() {
		return isKey;
	}
	
	public Map<String, Object> getProperties() {
		return properties;
	}
	
	public ColumnStatistics getStatistics() {
		return statistics;
	}

	public boolean isEnabledStats() {
		return enabledStats;
	}
	
	public boolean isComputable() {
		return computeFunc!=null;
	}
	
	public FunctionHandler getComputeFunction() {
		return computeFunc;
	}	
		
	public static Builder newBuilder(String colName, boolean isKey) throws ColumnsModelException {
		return new Builder(colName, isKey);
	}
	
	public static Builder newBuilder(String colName) throws ColumnsModelException {
		return new Builder(colName, false);
	}
	
	public static class Builder {
		private final Column col;
		private boolean built = false;
		
		public Builder(String colName, boolean isKey ) throws ColumnsModelException {
			if (colName==null || colName.isEmpty()) {
				throw new ColumnsModelException("Column name cannot be empty");
			}
			this.col = new Column(colName, isKey);
		}
		
		public Builder cacheable() {
			this.col.setCacheable(true);
			return this;
		}
		
		public Builder enableStats(boolean b) {
			this.col.setEnabledStats(b);
			return this;
		}

		public Builder cacheable(boolean b) {
			this.col.setCacheable(b);
			return this;
		}
		
		public Builder enableStats() {
			this.col.setEnabledStats(true);
			return this;
		}
		
		public Builder disableStats() {
			this.col.setEnabledStats(false);
			return this;
		}
		
		public Builder type(FieldType t) {
			this.col.setType(t);
			return this;
		}
		
		// Used in very specific cases like model reloading
		// from disk
		public Builder id(int id) {
			this.col.setId(id);
			return this;
		}
		
		public Builder withProp(String prop, Object v) {
			if (this.col.properties==null) {
				this.col.properties = new HashMap<>();
			}
			this.col.properties.put(prop, v);
			return this;
		}
				
		public Builder computable(FunctionHandler fa) {
			this.col.computeFunc = fa;
			fa.setTargetColumn(col);
			return this;
		}
		
		public Builder computable(FunctionHandler.Builder fa) {
			return computable(fa.build());
		}
		
		public Column build() throws ColumnsModelException {
			if (built)
				throw new ColumnsModelException("Builder already consumed");
			if (col.isComputable() && (col.isEnabledStats() || col.isCacheable())) {
				throw new ColumnsModelException("Computable columns cannot be cacheable nor have stats");
			}
			if (col.type==null) {
				throw new ColumnsModelException("Column type not set");
			}
			
			if (col.enabledStats) {
				this.col.statistics = new ColumnStatistics(col.type);
			}
			if (col.cacheable) {
				this.col.valuesCache = new ConcurrentHashMap<>();
			}
			built  = true;
			return col.setImmutable();
		}
	}

	public boolean equivalent(Column o) {
		return this.isCacheable()==o.isCacheable()
			&& this.isEnabledStats()==o.isEnabledStats()
			&& this.isComputable()==o.isComputable()
			&& this.getId()==o.getId()
			&& this.getType()==o.getType()
			&& Objects.equals(this.getName(), o.getName())
			&& Objects.equals(this.getComputeFunction(), o.getComputeFunction());
	}

	Column setImmutable() {
		this.immutable  = true;
		return this;
	}
}
