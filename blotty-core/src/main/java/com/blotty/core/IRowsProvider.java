package com.blotty.core;

import com.blotty.core.commons.IConsumer;
import com.blotty.core.commons.exceptions.FilterExpressionException;
import com.blotty.core.commons.exceptions.RowsModelException;
import com.blotty.core.rows.Row;

public interface IRowsProvider {

	public void stream( IConsumer<Row> c ) throws RowsModelException, FilterExpressionException;
	
}
