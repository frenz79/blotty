package com.blotty.core.query.models;

import java.util.List;

import com.blotty.core.AbstractDataModel;
import com.blotty.core.commons.IConsumer;
import com.blotty.core.commons.exceptions.FilterExpressionException;
import com.blotty.core.commons.exceptions.RowsModelException;
import com.blotty.core.query.QuerySource;
import com.blotty.core.rows.Row;

public class PartialSource extends QuerySource {

	private final AbstractDataModel dataModel;
		
	public PartialSource( AbstractDataModel dataModel, int estimatedSize ) {
		super(estimatedSize);
		this.dataModel = dataModel;
	}

	@Override
	public void apply(IConsumer<Row> consumer) throws RowsModelException, FilterExpressionException {
		dataModel.stream(
			row -> {
				return consumer.stream(row);
			}				
		);
	}

	public AbstractDataModel getDataModel() {
		return dataModel;
	}

	@Override
	public ExplainNode explain() {
	    return new ExplainNode(
	        "PARTIAL",
	        "",
	        estimatedCardinality(),
	        List.of()
	    );
	}
}
