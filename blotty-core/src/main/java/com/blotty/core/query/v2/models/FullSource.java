package com.blotty.core.query.v2.models;

import com.blotty.core.AbstractDataModel;
import com.blotty.core.commons.IConsumer;
import com.blotty.core.commons.exceptions.FilterExpressionException;
import com.blotty.core.commons.exceptions.RowsModelException;
import com.blotty.core.query.QuerySource;
import com.blotty.core.rows.Row;

public class FullSource extends QuerySource {

	private final AbstractDataModel dataModel;
	
	public FullSource( AbstractDataModel dataModel) {
		super(dataModel.getRowsCount());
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
	        "ALL_ROWS",
	        "",
	        estimatedCardinality(),
	        List.of()
	    );
	}
}
