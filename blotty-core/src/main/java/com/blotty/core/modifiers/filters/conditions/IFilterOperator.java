/*
 * Copyright 2026 Francesco Bianchi
 *
 * Licensed under the Apache License, Version 2.0.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package com.blotty.core.modifiers.filters.conditions;

import com.blotty.core.columns.ColumnStatistics;
import com.blotty.core.types.IGenericField;

public interface IFilterOperator {

	public static enum PreCheckResult {
		PASSED, ALWAYS_FALSE, ALWAYS_TRUE, CANNOT_EVALUATE
	}

	public PredicateEstimate preCheck( ColumnStatistics stats, IGenericField<?> ...v );
	
	/**
	 * Swaps the operator while preserving expression meaning.
	 * Example:
	 * A > B -> B < A 
	 */
	public IFilterOperator invert();
	
	public default boolean canBeInverted() {
		return invert()!=null;
	}
	
	/**
	 * Logical negation:
	 * Example:
	 * A > B -> A <= B
	 */
	public IFilterOperator negate();
	
	public default boolean canBeNegated() {
		return negate()!=null;
	}
	
	/**
	* selectivity :
	* <0  : unknown / invalid
	* 0.0 : no rows
	* 0.5 : 50% of all rows
	* 1.0 : all rows
	*/
	public static record PredicateEstimate(
        PreCheckResult result,
        double selectivity) {
		
		private static final PredicateEstimate PREDICATE_CANNOT_EVALUATE 
			= new PredicateEstimate(PreCheckResult.CANNOT_EVALUATE, -1.0);
		private static final PredicateEstimate PREDICATE_ALWAYS_FALSE 
			= new PredicateEstimate(PreCheckResult.ALWAYS_FALSE, 0.0);
		private static final PredicateEstimate PREDICATE_ALWAYS_TRUE 
			= new PredicateEstimate(PreCheckResult.ALWAYS_TRUE, 1.0);
		
		public static PredicateEstimate cannotEvaluate(){
			return PREDICATE_CANNOT_EVALUATE;
		}
		public static PredicateEstimate alwaysFalse(){
			return PREDICATE_ALWAYS_FALSE;
		}
		public static PredicateEstimate alwaysTrue(){
			return PREDICATE_ALWAYS_TRUE;
		}
		public static PredicateEstimate passed(int totRecords, int passed){
			return new PredicateEstimate(PreCheckResult.PASSED, (double)passed/(double)totRecords);
		}
		public static PredicateEstimate passed(double selectivity){
			return new PredicateEstimate(PreCheckResult.PASSED, selectivity);
		}
	}
}
