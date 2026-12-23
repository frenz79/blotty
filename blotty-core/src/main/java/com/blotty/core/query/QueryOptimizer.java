/*
 * Copyright 2026 Francesco Bianchi
 *
 * Licensed under the Apache License, Version 2.0.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package com.blotty.core.query;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.blotty.core.columns.Column;
import com.blotty.core.modifiers.filters.FilterExpression;
import com.blotty.core.modifiers.filters.conditions.AlwaysFalseCondition;
import com.blotty.core.modifiers.filters.conditions.AndCondition;
import com.blotty.core.modifiers.filters.conditions.IFilterCondition;
import com.blotty.core.modifiers.filters.conditions.NotCondition;
import com.blotty.core.modifiers.filters.conditions.Operand;
import com.blotty.core.modifiers.filters.conditions.OrCondition;
import com.blotty.core.modifiers.filters.conditions.binary.BinaryCondition;
import com.blotty.core.modifiers.filters.conditions.binary.IBinaryOperator;
import com.blotty.core.modifiers.filters.conditions.binary.operators.Equal;
import com.blotty.core.modifiers.filters.conditions.collection.CollectionCondition;
import com.blotty.core.types.IGenericField;

public class QueryOptimizer {

	/**
	 * Multiple NOT simplification NOT NOT A > 10 
	 *  - if NOT % 2 == 0 -> remove all NOT
	 *  - else leave just one NOT 
	 *  - NOT A IS NULL -> A IS_NOT_NULL
	 *  
	 * DeMorgan:
	 *  - NOT (A >= 10) -> A < 10
	 *  - NOT (A > 10 AND B = 1) -> A <= 10 OR B <> 1
	 *  ..
	 *  
	 *  Ternary operations:
	 *  - A > 10 AND A < 100 -> A BETWEEN 10 AND 100
	 *  
	 *  Always FALSE / TRUE conditions:
	 *  - A BETWEEN 100 AND 10
	 *  - A = 10 AND A = 100
	 *  - NOT A = 10 AND A = 10
	 *  - A = A
	 */

	public QueryDefinition optimize( QueryDefinition queryDef ) {
		if (queryDef==null || !queryDef.hasFilter()) {
			return queryDef;
		}

		IFilterCondition optimized = optimize( queryDef.getFilter().getRoot() );

		return new QueryDefinition(
				new FilterExpression(optimized),
				queryDef.getSorter()
				);
	}

	private IFilterCondition optimize( IFilterCondition condition ) {
		if (condition instanceof NotCondition not) {
			return optimizeNotCondition(not.getCondition());
		}
		if (condition instanceof BinaryCondition bc) {
			condition = normalize(bc);
		}
		if (condition instanceof AndCondition and) {
			return optimizeAnd(and);
		}
		if (condition instanceof OrCondition or) {
			return optimizeOr(or);
		}		
		return condition;
	}

	private IFilterCondition optimizeNotCondition(IFilterCondition cond) {		
		// NOT NOT A -> A
		if (cond instanceof NotCondition not) {
			return optimize(not.getCondition());
		}
		// NOT (A AND B) -> NOT A OR NOT B
		if (cond instanceof AndCondition and) {
			return optimize(
					new OrCondition(new NotCondition(and.getLeft()), 
							new NotCondition(and.getRight())));
		}
		// NOT (A OR B) -> NOT A OR NOT B
		if (cond instanceof OrCondition or) {
			return optimize(
					new AndCondition(new NotCondition(or.getLeft()), 
							new NotCondition(or.getRight())));
		}
		// NOT (A > 10) -> A <= 10
		if (cond instanceof BinaryCondition bc && bc.getOperator().canBeNegated()) {
			return optimize(
					new BinaryCondition(
							bc.getLeft(),
							(IBinaryOperator) bc.getOperator().negate(),
							bc.getRight()));
		}
		return new NotCondition(optimize(cond));
	}

	/**
	 * Ensures that constants are always on the right side (and columns on the left) 
	 */
	private IFilterCondition normalize( BinaryCondition bc ) {
		if (bc.getLeft().isConst() && bc.getRight().isColumn()) {
			return bc.invert();
		}
		return bc;
	}

	/**
	 * Explores all AND conditions flattening the tree and looking for
	 * contradictions like:
	 * A = 10 AND B = 1 AND C = 2 AND A = 11 -> AlwaysFalseCondition
	 * 
	 */	
	private IFilterCondition optimizeAnd(AndCondition and) {
		List<IFilterCondition> conditions = new ArrayList<>();

		collectAndConditions(and, conditions);

		List<IFilterCondition> optimized = new ArrayList<>();
		Map<Column, IGenericField<?>> equalities = new HashMap<>();

		for (IFilterCondition condition : conditions ) {
			IFilterCondition current = optimize(condition);

			if (current instanceof AlwaysFalseCondition) {
				return current;
			}

			if ( current instanceof BinaryCondition bc && bc.getOperator() instanceof Equal 
					&& bc.getLeft().isColumn() && bc.getRight().isConst()) {

				Column column = bc.getLeft().getColumn();
				IGenericField<?> value = bc.getRight().getConst();

				if (equalities.containsKey(column)) {
					IGenericField<?> previous = equalities.get(column);
					if (previous.compareGeneric(value)!=0) {
						return AlwaysFalseCondition.build();
					}
					// Duplicate equality predicate
					continue;
				}
				equalities.put(column, value);
				optimized.add(current);
			} else {
				optimized.add(current);
			}
		}
		return rebuildAndTree(optimized);
	}

	/**
	 * Explores all OR conditions trying to simplify:
	 * A = 10 OR A = 100 OR A = 1000 -> A IN (10,100,1000)
	 * 
	 */
	private IFilterCondition optimizeOr(OrCondition or) {
		List<IFilterCondition> conditions = new ArrayList<>();

		collectOrConditions(or, conditions);

		List<IFilterCondition> optimized = new ArrayList<>();
		Map<Column, List<IGenericField<?>>> equalities = new LinkedHashMap<>();

		for (IFilterCondition condition : conditions ) {
			IFilterCondition current = optimize(condition);

			if ( current instanceof BinaryCondition bc && bc.getOperator() instanceof Equal 
					&& bc.getLeft().isColumn() && bc.getRight().isConst()) {
				Column column = bc.getLeft().getColumn();
				IGenericField<?> value = bc.getRight().getConst();

				equalities.computeIfAbsent(column, k -> new ArrayList<>())
				.add(value);				
			} else {
				optimized.add(current);
			}
		}

		for (Map.Entry<Column, List<IGenericField<?>>> entry: equalities.entrySet()) {
			Column column = entry.getKey();
			List<IGenericField<?>> values = entry.getValue().stream().distinct().toList();
			if (values.size()==1) {
				optimized.add(BinaryCondition.Equal(Operand.of(column), Operand.of(values.get(0))));
			} else {
				List<Operand> operands = values.stream().map(Operand::of).toList();
				optimized.add(CollectionCondition.In(Operand.of(column), operands));
			}
		}
		return rebuildOrTree(optimized);
	}

	private static IFilterCondition rebuildAndTree(List<IFilterCondition> conditions) {
		if (conditions.isEmpty())
			throw new IllegalArgumentException("Empty AND expression");

		IFilterCondition result = conditions.get(0);
		for (int i=1; i<conditions.size(); i++) {
			result = new AndCondition(result, conditions.get(i));
		}
		return result;
	}

	private static IFilterCondition rebuildOrTree(List<IFilterCondition> conditions) {
		if (conditions.isEmpty())
			throw new IllegalArgumentException("Empty OR expression");

		IFilterCondition result = conditions.get(0);
		for (int i=1; i<conditions.size(); i++) {
			result = new OrCondition(result, conditions.get(i));
		}
		return result;
	}

	private static void collectOrConditions(IFilterCondition condition, List<IFilterCondition> result) {
		if (condition instanceof OrCondition and) {
			collectOrConditions(and.getLeft(), result);
			collectOrConditions(and.getRight(), result);
		} else {
			result.add(condition);
		}
	}

	private static void collectAndConditions(IFilterCondition condition, List<IFilterCondition> result) {
		if (condition instanceof AndCondition and) {
			collectAndConditions(and.getLeft(), result);
			collectAndConditions(and.getRight(), result);
		} else {
			result.add(condition);
		}
	}
}
