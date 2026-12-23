/*
 * Copyright 2026 Francesco Bianchi
 *
 * Licensed under the Apache License, Version 2.0.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package com.blotty.core.query;

import com.blotty.core.modifiers.filters.conditions.IFilterCondition;
import com.blotty.core.query.models.QuerySource;

public class QueryPlan {
	
	private final QuerySource source;
	private final IFilterCondition residualFilter;
	
	public QueryPlan(QuerySource source) {
		this(source,null);
	}

	public QueryPlan(QuerySource source, IFilterCondition residualFilter) {
		this.source = source;
		this.residualFilter = residualFilter;
	}
	
	public QuerySource getSource() {
		return source;
	}

	public IFilterCondition getResidualFilter() {
		return residualFilter;
	}
}
