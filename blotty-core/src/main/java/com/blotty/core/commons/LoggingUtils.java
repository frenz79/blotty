/*
 * Copyright 2026 Francesco Bianchi
 *
 * Licensed under the Apache License, Version 2.0.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package com.blotty.core.commons;

import com.blotty.core.AbstractRowsModel;
import com.blotty.core.columns.Column;
import com.blotty.core.columns.ColumnsModel;
import com.blotty.core.commons.exceptions.FilterExpressionException;
import com.blotty.core.commons.exceptions.RowsModelException;
import com.blotty.core.rows.Row;
import com.blotty.core.types.IGenericField;

public class LoggingUtils {

	public static String dumpToString(String modelId, ColumnsModel columnsModel, AbstractRowsModel rowsModel) throws RowsModelException, FilterExpressionException {
		StringBuilder ret = new StringBuilder("Model name:").append(modelId).append("\n");

		int colsCount = columnsModel.getColumnsCount();
		int colsSize = 0;
		for ( int i=0; i<colsCount; i++ ) {
			Column c = columnsModel.getColumn(i);
			if ( c.getName().length()>colsSize ) {
				colsSize = c.getName().length();
			}
		}

		ret.append("|");
		for ( int i=0; i<colsCount; i++ ) {
			Column c = columnsModel.getColumn(i);
			ret.append(c.getName());
			for ( int j=c.getName().length(); j<colsSize; j++ ) {
				ret.append(" ");
			}
			ret.append("|");
		}

		ret.append("\n");

		for ( int i=0; i<colsSize*columnsModel.getColumnsCount()+columnsModel.getColumnsCount()+1; i++ ) {
			ret.append("-");
		}
		ret.append("\n");
		final int maxColsSize = colsSize;
		rowsModel.stream(new IConsumer<Row>() {
			@Override
			public boolean stream(Row r) throws RowsModelException {
				ret.append("|");
				for ( int i=0; i<colsCount; i++ ) {
					IGenericField<?> f = r.getField(i);
					String str = f.toString();
					ret.append(str);
					for ( int pad=str.length(); pad<maxColsSize; pad++ ) {
						ret.append(" ");
					}
					ret.append("|");
				}
				ret.append("\n");
				return true;
			}
		});
		return ret.toString();
	}
}
