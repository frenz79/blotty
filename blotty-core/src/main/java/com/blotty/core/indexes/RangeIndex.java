package com.blotty.core.indexes;

import java.util.ArrayList;
import java.util.List;
import java.util.NavigableMap;
import java.util.TreeMap;

import com.blotty.core.columns.Column;
import com.blotty.core.commons.IConsumer;
import com.blotty.core.commons.exceptions.FilterExpressionException;
import com.blotty.core.commons.exceptions.RowsModelException;
import com.blotty.core.modifiers.filters.conditions.IFilterCondition;
import com.blotty.core.modifiers.filters.conditions.binary.BinaryCondition;
import com.blotty.core.modifiers.filters.conditions.binary.operators.Equal;
import com.blotty.core.modifiers.filters.conditions.binary.operators.GreaterThan;
import com.blotty.core.modifiers.filters.conditions.binary.operators.GreaterThanEqual;
import com.blotty.core.modifiers.filters.conditions.binary.operators.LesserThan;
import com.blotty.core.modifiers.filters.conditions.binary.operators.LesserThanEqual;
import com.blotty.core.rows.Row;
import com.blotty.core.types.IGenericField;

public class RangeIndex extends AbstractIndex<RangeIndexStatistics> {
	
	private final TreeMap<IGenericField<?>,List<Row>> index = new TreeMap<>();
	public static String INDEX_NAME = "RANGE_INDEX";
	
	public RangeIndex(Column column, RangeIndexStatistics statistics) {
		super(column, statistics);
	}

	@Override
	public String getName() {
		return INDEX_NAME;
	}
	
	@Override
	public int estimatedCardinality(IFilterCondition c) {
		IGenericField<?> key = getKey((BinaryCondition)c);
		BinaryCondition bc = (BinaryCondition)c;
		
		if (bc.getOperator() instanceof Equal) {
			List<Row> rows = index.get(key);
			return (rows!=null)?rows.size():0;
		}
		NavigableMap<IGenericField<?>, List<Row>> navMap = getNavMap(key, bc);
		if (navMap==null) return 0;
		
		int count = 0;
		for ( List<Row> v : navMap.values() ) {
			if (v!=null) {
				count += v.size();
			}
		}
		return count;
	}
	
	private NavigableMap<IGenericField<?>, List<Row>> getNavMap(IGenericField<?> key, BinaryCondition bc ){
		if (bc.getOperator() instanceof LesserThan) {
			return index.headMap(key, false);
		} else if (bc.getOperator() instanceof LesserThanEqual) {
			return index.headMap(key, true);
		} else if (bc.getOperator() instanceof GreaterThan) {
			return index.tailMap(key, false);
		} else if (bc.getOperator() instanceof GreaterThanEqual) {
			return index.tailMap(key, true);
		}
		throw new IllegalArgumentException("Unsupported operator:%s".formatted(String.valueOf(bc.getOperator())));
	}
	
	@Override
	public void stream(IFilterCondition c, IConsumer<Row> iConsumer) throws RowsModelException, FilterExpressionException {
		rLock.lock();
		try {
			BinaryCondition bc = (BinaryCondition)c;
			IGenericField<?> key = getKey(bc);

			if (bc.getOperator() instanceof Equal) {
				List<Row> rows = index.get(key);
				if (rows!=null) {
					for ( Row r : rows ) {
						if (!iConsumer.stream(r)) {
							return;
						}
					}
				}
				return;
			}
			
			NavigableMap<IGenericField<?>, List<Row>> navMap = getNavMap(key, bc);
			if (navMap==null) return;
			for ( List<Row> v : navMap.values() ) {
				if (v!=null) {
					for ( Row r : v ) {
						if (!iConsumer.stream(r)) {
							return;
						}
					}
				}
			}
		} finally {
			rLock.unlock();
		}
	}
	
	@Override
	public boolean supports(IFilterCondition c) {
		if (!(c instanceof BinaryCondition bc)) {
			return false;
		}
		if (!( bc.getOperator() instanceof LesserThan
			|| bc.getOperator() instanceof LesserThanEqual
			|| bc.getOperator() instanceof GreaterThan
			|| bc.getOperator() instanceof GreaterThanEqual
			|| bc.getOperator() instanceof Equal)) {
			return false;
		}
		if (bc.getLeft().isColumn() && bc.getRight().isConst()) {
			return bc.getLeft().getColumn().equals(getColumn());
		}
		if (bc.getRight().isColumn() && bc.getLeft().isConst()) {
			return bc.getRight().getColumn().equals(getColumn());
		}
		return false;
	}

	@Override
	protected void _insert(IGenericField<?> key, Row r) {
		index.computeIfAbsent(
		        key,
		        k -> new ArrayList<>())
		     .add(r);
		// Update stats
		getStatistics().setMinValue(index.firstKey());
		getStatistics().setMaxValue(index.lastKey());
	}

	@Override
	protected void _delete(IGenericField<?> key, Row r) {
		List<Row> rows = index.get(key);
		if (rows==null || rows.isEmpty()) {
			index.remove(key);
			return;
		}
		rows.remove(r);
		if (rows.isEmpty()) {
			index.remove(key);
		}
		// Update stats
		if(index.isEmpty()) {
			getStatistics().reset();
		} else {
			getStatistics().setMinValue(index.firstKey());
			getStatistics().setMaxValue(index.lastKey());
		}
	}
}
