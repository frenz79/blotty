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
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.blotty.core.commons.exceptions.ColumnsModelException;

public class ColumnsModel {

	public static final int RESERVED_PK_COLUMN_ID = 0;
	
	private final Map<String,Column> columns = new HashMap<>(64);
	private Column[] columnsId;
	private Column key;
	private List<Column> computedColumns = new ArrayList<>();
	
	private ColumnsModel(){
	}

	public int getColumnsCount() {
		return columns.size();
	}
	
	public Column getColumn(String name) {
		return columns.get(name);
	}
	
	public Column getColumn(int id) {
		return columnsId[id];
	}
	
	public Collection<Column> getColumns(){
		return Collections.unmodifiableCollection(columns.values());
	}
	
	public static Builder newBuilder() {
		return new Builder();
	}
	
	public static class Builder {
		private boolean built = false;
		private int colIdGen = 0;
		
		private int genColId() {
			return ++colIdGen;
		}
		
		private final ColumnsModel model;
		private final List<Column> columns = new ArrayList<>();
		
		public Builder() {
			this.model = new ColumnsModel();
		}
		
		public Builder add( Column.Builder col ) throws ColumnsModelException {
			return add(col.build());
		}
		
		public Builder add( Column col ) throws ColumnsModelException {
			if ( model.columns.containsKey(col.getName())) {
				throw new ColumnsModelException(String.format("Duplicated column name:%s", col.getName()));
			}
			if (!col.isKey() && model.key==null) {
				throw new ColumnsModelException(String.format("Cannot add columns if key is not defined"));
			}
			if (col.isKey() && model.key!=null) {
				throw new ColumnsModelException(String.format("More than one columns defined as key"));
			}
			
			if (col.isKey()) {
				col.setId(RESERVED_PK_COLUMN_ID);
			} else {
				col.setId(genColId());
			}
			
			model.columns.put(col.getName(), col);
			columns.add(col);
			
			if ( col.isKey() ) {
				model.key = col;
			}
			if ( col.isComputable() ) {
				model.computedColumns.add(col);
			}		
			return this;
		}
				
		public ColumnsModel build() throws ColumnsModelException{
			if (built)
				throw new ColumnsModelException("Builder already consumed");
			
			if ( model.key==null ) {
				throw new ColumnsModelException(String.format("No key defined"));
			}
			
			for (int i=0; i<columns.size(); i++) {
				if (i!=columns.get(i).getId()) {
					throw new ColumnsModelException(String.format("Corrupted column model, pos:%d does not match id:%d", i, columns.get(i).getId() ));
				}
			}
			model.columnsId = columns.toArray(new Column[0]);
			// Make it immutable
			model.computedColumns = Collections.unmodifiableList(model.computedColumns);
			built = true;
			return model;
		}
	}

	public Column getKey() {
		return key;
	}
	
	public boolean hasComputedColumns() {
		return !computedColumns.isEmpty();
	}
	
	public List<Column> getComputedColumns(){
		return computedColumns;
	}

	public boolean equivalent(ColumnsModel o) {
		if (o==null || columnsId.length!=o.columnsId.length || !this.getKey().equivalent(o.getKey())) {
			return false;
		}
		
		for (int i=0; i<this.columnsId.length; i++) {
			if (!this.columnsId[i].equivalent(o.columnsId[i])) {
				return false;
			}
		}
		
		return true;			
	}

	public void close() {
		columns.clear();
		columnsId = null;
		key = null;
		// Cannot clear since it is immutable after build()
		computedColumns = new ArrayList<>();
	}
}
