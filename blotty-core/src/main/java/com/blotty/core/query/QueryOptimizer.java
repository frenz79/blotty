package com.blotty.core.query;

import com.blotty.core.AbstractDataModel;
import com.blotty.core.modifiers.filters.conditions.IFilterCondition;
import com.blotty.core.modifiers.filters.conditions.NotCondition;
import com.blotty.core.query.models.FullScanSource;
import com.blotty.core.query.models.QuerySource;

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
		QueryDefinition opt = optimize( queryDef.getFilter().getRoot() );
		
		return queryDef;
	}
	
	private QueryDefinition optimize( IFilterCondition condition ) {
		if (condition instanceof NotCondition) {
			
		}
		return null;
	}
}
