package com.blotty.core.indexes;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.NavigableMap;
import java.util.TreeMap;

import com.blotty.core.columns.Column;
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
	
	public RangeIndex(Column column, RangeIndexStatistics statistics) {
		super(column, statistics);
	}

	private final TreeMap<IGenericField<?>,List<Row>> index = new TreeMap<>();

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
	public Collection<Row> lookup(IFilterCondition c) {
		rLock.lock();
		try {
			BinaryCondition bc = (BinaryCondition)c;
			IGenericField<?> key = bc.getRight().isConst() ? bc.getRight().getConst() : bc.getLeft().getConst();
			NavigableMap<IGenericField<?>, List<Row>> navMap;
			if (bc.getOperator() instanceof LesserThan) {
				navMap = index.headMap(key, false);
			} else if (bc.getOperator() instanceof LesserThanEqual) {
				navMap = index.headMap(key, true);
			} else if (bc.getOperator() instanceof GreaterThan) {
				navMap = index.tailMap(key, false);
			} else if (bc.getOperator() instanceof GreaterThanEqual) {
				navMap = index.tailMap(key, true);
			} else if (bc.getOperator() instanceof Equal) {
				return List.copyOf(index.get(key));
			} else {
				throw new IllegalArgumentException("Unsupported operator:%s".formatted(String.valueOf(bc.getOperator())));
			}
			
			List<Row> ret = new ArrayList<>();
			for ( List<Row> v : navMap.values() ) {
				ret.addAll(v);
			}
			return ret;			
		} finally {
			rLock.unlock();
		}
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
		getStatistics().setMinValue(index.firstKey());
		getStatistics().setMaxValue(index.lastKey());
	}
}
