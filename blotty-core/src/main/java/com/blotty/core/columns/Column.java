/*
 * Copyright 2026 Francesco Bianchi
 *
 * Licensed under the Apache License, Version 2.0.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package com.blotty.core.columns;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;

import com.blotty.core.commons.exceptions.ColumnsModelException;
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
	private String computeFuncId;
	private ComputeFunc<?> computeFunc;
	private List<String> computeDep;
	private BitSet computeDepSet;
	
	public Column( String n, boolean isKey ){
		this.name = n;
		this.isKey = isKey;
	}
	
	public int getId() {
		return id;
	}

	public void setId(int id) {
		this.id = id;
	}

	public String getName() {
		return name;
	}

	public boolean isCacheable() {
		return cacheable;
	}

	public Object getProperty( String k ) {
		return properties.get(k);
	}

	public void setProperty( String k, Object v ) {
		properties.put(k, v);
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

	public void setType(FieldType type) {
		this.type = type;
	}

	public void setCacheable(boolean cacheable) {
		this.cacheable = cacheable;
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
	
	public String getComputeFuncId() {
		return computeFuncId;
	}	

	public void setEnabledStats(boolean enabledStats) {
		this.enabledStats = enabledStats;
	}
		
	public static Builder newBuilder(String colName, boolean isKey) {
		return new Builder(colName, isKey);
	}
	
	public static Builder newBuilder(String colName) {
		return new Builder(colName, false);
	}
	
	public static class Builder {
		private final Column col;
		
		public Builder(String colName, boolean isKey ) {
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
		
		public static class ComputableBuilder {
			private final Column col;
			private final Builder builder;
			public ComputableBuilder(Builder builder, Column col ) {
				this.col = col;
				this.builder = builder;
			}
			
			public ComputableBuilder dependsOn( String ... colNames  ) {
				this.col.computeDep.addAll(List.of(colNames));
				return this;				
			}
			
			public Builder build() {
				return builder;
			}
		}
		
		public ComputableBuilder computable(String computeFuncId, ComputeFunc<?> f) {
			ComputableBuilder ret = new ComputableBuilder( this, col );
			this.col.computeFunc = f;
			this.col.computeFuncId = computeFuncId;
			this.col.computeDep = new ArrayList<String>();
			return ret;
		}
		
		public Column build() throws ColumnsModelException {
			if (col.isComputable() && (col.isEnabledStats() || col.isCacheable())) {
				throw new ColumnsModelException("Computable columns cannot be cacheable nor have stats");
			}
			if (col.isComputable()) {
				if (col.computeDep==null ||col.computeDep.isEmpty()) {
					throw new ColumnsModelException("Computable columns must have columns dependencies set. Use 'dependsOn' method from ComputableBuilder");
				}
			}
			if (col.enabledStats) {
				this.col.statistics = new ColumnStatistics(col.type);
			}
			if (col.cacheable) {
				this.col.valuesCache = new ConcurrentHashMap<>();
			}
			return col;
		}

		// Meant to be used only in importers
		public void setComputeDepSet(BitSet bs) {
			this.col.setComputeDepSet(bs);
		}
	}

	public List<String> getComputeDep() {
		return computeDep;
	}

	public BitSet getComputeDepSet() {
		return computeDepSet;
	}

	protected void setComputeDepSet(BitSet computeDepSet) {
		this.computeDepSet = computeDepSet;
		this.computeDep.clear();
	}

	public ComputeFunc<?> getComputeFunc() {
		return computeFunc;
	}

	public boolean equivalent(Column o) {
		return this.isCacheable()==o.isCacheable()
			&& this.isEnabledStats()==o.isEnabledStats()
			&& this.isComputable()==o.isComputable()
			&& this.getId()==o.getId()
			&& this.getType()==o.getType()
			&& Objects.equals( this.getName(), o.getName())
			&& Objects.equals( this.getComputeDepSet(), o.getComputeDepSet());
	}
}
