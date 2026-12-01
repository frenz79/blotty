package com.blotty.core.query.models;

import java.util.List;

import com.blotty.core.commons.IConsumer;
import com.blotty.core.commons.exceptions.FilterExpressionException;
import com.blotty.core.commons.exceptions.RowsModelException;
import com.blotty.core.rows.Row;

public abstract class QuerySource {

	public static record ExplainNode (
        String operation,
        String details,
        int estimatedRows,
        List<ExplainNode> children) {
	}
	
	private final int estimatedCardinality;
	
	public QuerySource(int estimatedCardinality) {
		this.estimatedCardinality = estimatedCardinality;
	}
	
	public QuerySource() {
		this(Integer.MAX_VALUE);
	}
	
	public int estimatedCardinality() {
		return estimatedCardinality;
	}
	
	public abstract void apply( IConsumer<Row> consumer ) throws RowsModelException, FilterExpressionException;

	public abstract ExplainNode explain();
}
