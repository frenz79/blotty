/*
 * Copyright 2026 Francesco Bianchi
 *
 * Licensed under the Apache License, Version 2.0.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package com.blotty.core.query.models;

import java.util.List;

public abstract class BinarySource extends QuerySource  {

	private final QuerySource left;
	private final QuerySource right;
	
	public BinarySource(QuerySource left, QuerySource right, int estimatedCardinality) {
		super(estimatedCardinality);
		this.left = left;
		this.right = right;
	}

	public QuerySource getLeft() {
		return left;
	}

	public QuerySource getRight() {
		return right;
	}

	@Override
	public ExplainNode explain(){
		return new ExplainNode(
			operationName(),
			"",
			estimatedCardinality(),
			List.of(
                left.explain(),
                right.explain()
            )
		);
	}

	protected abstract String operationName();
}
