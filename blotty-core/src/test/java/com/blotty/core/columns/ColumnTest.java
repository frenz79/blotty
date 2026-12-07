package com.blotty.core.columns;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;

import com.blotty.core.types.IGenericField;
import com.blotty.core.types.impl.DoubleField;

public class ColumnTest {

	@Test
	void computeColumnTest() throws Exception {
		Column col  = Column.newBuilder("MID_PRICE")
		.computable("MID_PRICE_FUNC", new ComputeFunc<IGenericField<?>>() {
			
			@Override
			public IGenericField<?> compute(IGenericField<?>[] rowValues, ColumnsModel colsModel) {
				IGenericField<?> bidPrice = rowValues[colsModel.getColumn("BID_PRICE").getId()];
				IGenericField<?> askPrice = rowValues[colsModel.getColumn("ASK_PRICE").getId()];
				return DoubleField.of( mean(bidPrice.asBigDecimal(), askPrice.asBigDecimal()) );
			}
			
			private double mean(BigDecimal a, BigDecimal b) {
				return a.add(b).divide(BigDecimal.valueOf(2)).doubleValue();
			}
		}).dependsOn("BID_PRICE", "ASK_PRICE").build()
		.build();
		
	}
}
