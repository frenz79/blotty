/*
 * SPDX-License-Identifier: Apache-2.0
 * Copyright (c) 2026 Francesco Bianchi
 */
package com.blotty.core.columns;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;

import com.blotty.core.functions.ComputeFunc;
import com.blotty.core.functions.FunctionHandler;
import com.blotty.core.rows.Row;
import com.blotty.core.types.FieldType;
import com.blotty.core.types.IGenericField;
import com.blotty.core.types.impl.DoubleField;

public class ColumnTest {

	@Test
	void computeColumnTest() throws Exception {
		FunctionHandler fa = FunctionHandler.newBuilder("MID_PRICE_FUNC", new ComputeFunc<IGenericField<?>>() {
			
			@Override
			public IGenericField<?> compute(Row row, ColumnsModel colsModel) {
				IGenericField<?> bidPrice = row.getField(colsModel.getColumn("BID_PRICE"));
				IGenericField<?> askPrice = row.getField(colsModel.getColumn("ASK_PRICE"));
				return DoubleField.of( mean(bidPrice.asBigDecimal(), askPrice.asBigDecimal()) );
			}
			
			private double mean(BigDecimal a, BigDecimal b) {
				return a.add(b).divide(BigDecimal.valueOf(2)).doubleValue();
			}
		})
		.dependsOn("BID_PRICE", "ASK_PRICE")
		.memoizable(true)
		.recomputeOnRowChange(false)
		.build();
		
		Column col  = Column.newBuilder("MID_PRICE")
		.type(FieldType.DOUBLE_TYPE)
		.computable(fa)
		.build();
		
	}
}
