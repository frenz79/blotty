/*
 * Copyright 2026 Francesco Bianchi
 *
 * Licensed under the Apache License, Version 2.0.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package com.blotty.core.query;

import com.blotty.core.modifiers.filters.FilterExpression;
import com.blotty.core.modifiers.sorters.SorterConditionChain;

public class QueryDefinition {
	
	private FilterExpression filter;
	private SorterConditionChain sorter;
	private int limit;
	
	public QueryDefinition(FilterExpression filter, SorterConditionChain sorter) {
		this(filter, sorter, Integer.MAX_VALUE );
	}
	
	public QueryDefinition(FilterExpression filter, SorterConditionChain sorter, int limit) {
		this.filter = filter;
		this.sorter = sorter;
		this.limit = limit;
	}
	
	public QueryDefinition() {
		this(null, null, Integer.MAX_VALUE );
	}
	
	public FilterExpression getFilter() {
		return filter;
	}
	
	public void setFilter(FilterExpression filter) {
		this.filter = filter;
	}
	
	public SorterConditionChain getSorter() {
		return sorter;
	}
	
	public void setSorter(SorterConditionChain sorter) {
		this.sorter = sorter;
	}
	
	public boolean hasSorter() {
		return sorter!=null;
	}
	
	public boolean hasFilter() {
		return filter!=null;
	}

	public int getLimit() {
		return limit;
	}

	public void setLimit(int limit) {
		this.limit = limit;
	}
	
	public boolean hasLimit() {
		return limit!=Integer.MAX_VALUE;
	}

	@Override
	public String toString() {
		return "QueryDefinition [filter=" + filter + ", sorter=" + sorter + ", limit=" + limit + "]";
	}
	
}
