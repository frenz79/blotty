package com.blotty.core.query.models;

import java.util.List;

import org.apache.commons.codec.binary.BinaryCodec;

import com.blotty.core.commons.IConsumer;
import com.blotty.core.commons.exceptions.FilterExpressionException;
import com.blotty.core.commons.exceptions.RowsModelException;
import com.blotty.core.indexes.AbstractIndex;
import com.blotty.core.modifiers.filters.conditions.IFilterCondition;
import com.blotty.core.modifiers.filters.conditions.binary.BinaryCondition;
import com.blotty.core.modifiers.filters.conditions.binary.IBinaryOperator;
import com.blotty.core.rows.Row;

public class IndexSource extends QuerySource {

	private final AbstractIndex<?> index;
	private final IFilterCondition condition;
	
	public IndexSource(AbstractIndex<?> index, IFilterCondition condition) {
		super(index.estimatedCardinality(condition));
		this.index = index;
		this.condition = normalize(condition);
	}

	private IFilterCondition normalize(IFilterCondition c) {
		if (c instanceof BinaryCondition bc) {
			boolean colOnLeft = bc.getLeft().isColumn();
			if (!colOnLeft) {
				IBinaryOperator op = bc.getOperator();
				return (IFilterCondition) op.invert();
			}
		}
		return c;
	}

	public AbstractIndex<?> getIndex() {
		return index;
	}

	public IFilterCondition getCondition() {
		return condition;
	}

	@Override
	public void apply(IConsumer<Row> consumer) throws RowsModelException, FilterExpressionException {
		index.stream(condition, consumer);
	}

	@Override
	public ExplainNode explain() {	
	    return new ExplainNode(	
	        "INDEX",	
	        "index="
	            + index.getClass().getSimpleName()
	            + ", condition=" + condition,
	        estimatedCardinality(),
	        List.of()
	    );
	}
}
