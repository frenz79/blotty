/*
 * Copyright 2026 Francesco Bianchi
 *
 * Licensed under the Apache License, Version 2.0.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package com.blotty.core.modifiers.sorters;

import com.blotty.core.columns.Column;
import com.blotty.core.columns.ColumnsModel;
import com.blotty.core.commons.exceptions.FilterExpressionException;
import com.blotty.core.modifiers.sorters.operators.AscNullFirst;
import com.blotty.core.modifiers.sorters.operators.AscNullLast;
import com.blotty.core.modifiers.sorters.operators.DescNullFirst;
import com.blotty.core.modifiers.sorters.operators.DescNullLast;
import com.blotty.core.modifiers.sorters.operators.ISorterOperator;

public class SorterExpression {

	private final Column columm;
	private final ISorterOperator operator;
	
	public SorterExpression(Column columm, ISorterOperator operator) {
		super();
		this.columm = columm;
		this.operator = operator;
	}

	public Column getColumm() {
		return columm;
	}

	public ISorterOperator getOperator() {
		return operator;
	}

	@Override
	public String toString() {
		return "SorterExpression [columm=" + columm + ", operator=" + operator + "]";
	}
	
	public static Builder newBuilder(ColumnsModel colModel) {
		return new Builder(colModel);
	}
	
	public static class Builder {
		private final ColumnsModel colModel;
		private final SorterConditionChain sorterChain;
		
		public Builder(ColumnsModel colModel) {
			this.colModel = colModel;
			this.sorterChain = new SorterConditionChain();
		}
		
		public Builder add( SorterExpression sorter ) throws FilterExpressionException {
			sorterChain.addSorter(sorter);
			return this;
		}
		
		public Builder add( Column columm, ISorterOperator operator ) throws FilterExpressionException {
			return add( new SorterExpression(columm,operator));
		}
		
		public Builder add( String colummName, ISorterOperator operator ) throws FilterExpressionException {
			return add( colModel.getColumn(colummName), operator );
		}
		
		private static final ISorterOperator ASC_NULL_FIRST = new AscNullFirst();
		private static final ISorterOperator ASC_NULL_LAST = new AscNullLast();
		private static final ISorterOperator DESC_NULL_FIRST = new DescNullFirst();
		private static final ISorterOperator DESC_NULL_LAST = new DescNullLast();
		
		public Builder AscNullFirst( String colummName ) throws FilterExpressionException {
			return add( colModel.getColumn(colummName), ASC_NULL_FIRST );
		}
		
		public Builder AscNullLast( String colummName ) throws FilterExpressionException {
			return add( colModel.getColumn(colummName), ASC_NULL_LAST );
		}
		
		public Builder DescNullFirst( String colummName ) throws FilterExpressionException {
			return add( colModel.getColumn(colummName), DESC_NULL_FIRST );
		}
		
		public Builder DescNullLast( String colummName ) throws FilterExpressionException {
			return add( colModel.getColumn(colummName), DESC_NULL_LAST );
		}
		
		public SorterConditionChain build() {
			return sorterChain;
		}
	}
}
