/*
 * Copyright 2026 Francesco Bianchi
 *
 * Licensed under the Apache License, Version 2.0.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package com.blotty.core.rows;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;
import java.util.Objects;

import com.blotty.core.columns.Column;
import com.blotty.core.columns.ColumnsModel;
import com.blotty.core.commons.exceptions.RowsModelException;
import com.blotty.core.commons.exceptions.RowsTypeException;
import com.blotty.core.types.IGenericField;

/**
 * Rows are mutable except for the primary key.
 *
 * The primary key can only be assigned once and
 * cannot be modified or cleared afterwards.
 *
 * The row hash code is derived from the primary key
 * and cached after initialization.
 */
public class Row {

	private int hashCode = -1;
	private IGenericField<?> key;
	private final IGenericField<?>[] fields;
	
	Row( ColumnsModel colModel ) throws RowsTypeException {
		this.fields = new IGenericField[ colModel.getColumnsCount()-1 ];
		for (int i=1; i<colModel.getColumnsCount(); i++) {
			this.fields[i-1] = colModel.getColumn(i).nullField(); 
		}
	}

	Row( IGenericField<?> key, IGenericField<?>[] fields ) {
		this.key = Objects.requireNonNull(key);
		this.fields = Objects.requireNonNull(fields);
		this.hashCode = key.hashCode();
	}
	
	public static record RowChange(
		BitSet modifiedCols,
		List<IGenericField<?>> oldValues
	) {
		public boolean isModified( int columnId ) {
			return modifiedCols.get(columnId);
		}
		
		public static RowChange allChanged(int colsCount) {
			BitSet modifiedCols = new BitSet(colsCount);
			modifiedCols.set(0, colsCount);
			return new RowChange(
				modifiedCols,
				null
			);
		}
		
		// Count number of set bits before colId
		public int resolveId(int colId) {
			int counter = 0;
			for (int i=0; i<colId;i++) {
				if (modifiedCols.get(i)) {
					counter++;
				}
			}
			return counter;
		}
	}
	
	public IGenericField<?> getKeyField( ) {
		return key;
	}
	
	public IGenericField<?> getField( int id ) {
		return (id==ColumnsModel.RESERVED_PK_COLUMN_ID)?key:fields[id-1];
	}
	
	public IGenericField<?> getField( Column c ) {
		return c.isKey()?key:fields[c.getId()-1];
	}
	
	public IGenericField<?>[] copyFields(){
		int len = fields.length;
		IGenericField<?>[] ret = new IGenericField<?>[len];
		System.arraycopy(fields, 0, ret, 0, len);
		return ret;
	}
	
	public RowChange upd(Row row, boolean trackChanges ) throws RowsModelException {
		// Additional safety control
		if (!row.getKeyField().equals(this.getKeyField())) {
			throw new RowsModelException("Primary key cannot be modified");
		}
		if (!trackChanges) {
			System.arraycopy(row.fields, 0, this.fields, 0, this.fields.length);
			return null;
		}
		
		BitSet modifiedCols = new BitSet(fields.length + 1);
		List<IGenericField<?>> oldValues = new ArrayList<>(fields.length);
		for (int i=0; i<fields.length; i++) {
			if (fields[i].compareGeneric(row.fields[i])!=0) {
				modifiedCols.set(i + 1, true);
				oldValues.add(fields[i]);
				fields[i] = row.fields[i];
			}
		}
		
		return new RowChange(modifiedCols, oldValues);
	}
	
	public Row set( Column c, IGenericField<?> f ) throws RowsTypeException {
		if ( !f.isNull() && !f.getType().equals(c.getType()) ) {
			throw new RowsTypeException(String.format("Row with type:%s cannot set with type:%s",c.getType(),f.getType() ));
		}
		if (c.isKey()) {
			if (this.key!=null) {
				throw new RowsTypeException("PK has already been set and cannot be modified!");
			}
			if (f.isNull()) {
				throw new RowsTypeException("PK cannot be null!");
			}
			this.key = f;
			this.hashCode = f.hashCode();
		} else {
			this.fields[c.getId()-1] = f;
		}
		return this;
	}
	
	public Row clear( Column c ) throws RowsTypeException {
		if (c.isKey()) {
			throw new RowsTypeException("Key cannot be cleared!");
		}
		this.fields[c.getId()-1] = c.nullField();
		return this;
	}
	
	public static Builder newBuilder(ColumnsModel colModel) throws RowsTypeException {
		return new Builder(colModel);
	}
	
	public static class Builder {
		private final Row row;
		private final ColumnsModel colModel;
		private boolean built = false;
		
		public Builder(ColumnsModel colModel) throws RowsTypeException {
			this.row = new Row(colModel);
			this.colModel = colModel;
		}
		
		public Builder setNull(Column col) throws RowsTypeException {
			this.row.set(col, col.nullField());
			return this;
		}
		
		public Builder set(Column col, boolean v) throws RowsTypeException {
			this.row.set(col, col.newField(v));
			return this;
		}
		
		public Builder set(Column col, long v) throws RowsTypeException {
			this.row.set(col, col.newField(v));
			return this;
		}
		
		public Builder set(Column col, double v) throws RowsTypeException {
			this.row.set(col, col.newField(v));
			return this;
		}
		
		public Builder set(Column col, String v) throws RowsTypeException {
			this.row.set(col, col.newField(v));
			return this;
		}
		
		public Builder set(Column col, IGenericField<?> v) throws RowsTypeException {
			this.row.set(col, v);
			return this;
		}
		
		public Builder set(String cName, IGenericField<?> v) throws RowsTypeException {
			this.row.set(colModel.getColumn(cName), v);
			return this;
		}
		
		public Builder set(String cName, String v) throws RowsTypeException {
			Column col = colModel.getColumn(cName);
			this.row.set(col, col.newField(v));
			return this;
		}
		
		public Builder setValues(String ...values) throws RowsTypeException, RowsModelException {
			int len = colModel.getColumnsCount();
			
			if (len!=values.length) {
				throw new RowsModelException("Invalid arguments, expected %d got %d".formatted(len, values.length));
			}
			for (int i=0; i<len; i++) {
				Column col = colModel.getColumn(i);
				this.row.set(col, col.newField(values[i]));
			}			
			return this;
		}
		
		public Builder setValues(IGenericField<?> ...values) throws RowsTypeException, RowsModelException {
			int len = colModel.getColumnsCount();
			
			if (len!=values.length) {
				throw new RowsModelException("Invalid arguments, expected %d got %d".formatted(len, values.length));
			}
			for (int i=0; i<len; i++) {
				Column col = colModel.getColumn(i);
				this.row.set(col, values[i]);
			}			
			return this;
		}
		
		public Row build() throws RowsModelException {
			if (built)
				throw new RowsModelException("Builder already consumed");
			
			if (row.key==null) {
				throw new RowsModelException("Primary key has not been set");
			}
			built = true;
			return row;
		}	
	}

	@Override
	public int hashCode() {
		return hashCode;
	}

	@Override
	public boolean equals(Object obj) {
		if (this == obj)
			return true;
		if (obj == null)
			return false;
		if (getClass() != obj.getClass())
			return false;
		Row other = (Row) obj;
		return key!=null && key.equals(other.key);
	}
}
