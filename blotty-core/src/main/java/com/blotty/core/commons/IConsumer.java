package com.blotty.core.commons;

import com.blotty.core.commons.exceptions.FilterExpressionException;
import com.blotty.core.commons.exceptions.RowsModelException;

@FunctionalInterface
public interface IConsumer<T> {

	public boolean stream( T item ) throws RowsModelException, FilterExpressionException;
}
