/*
 * Copyright 2026 Francesco Bianchi
 *
 * Licensed under the Apache License, Version 2.0.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package com.blotty.core.modifiers.filters.conditions.binary.operators;

import com.blotty.core.columns.ColumnStatistics;
import com.blotty.core.modifiers.filters.conditions.IFilterOperator;
import com.blotty.core.modifiers.filters.conditions.binary.IBinaryOperator;
import com.blotty.core.types.IGenericField;
import com.blotty.core.types.impl.StringField;

public class Like extends IBinaryOperator {
	
	public static final char WILDCHAR = '%';
	
	private static final Like SINGLETON_INSTANCE = new Like();
	
	public static Like build() {
		return SINGLETON_INSTANCE;
	}
	
	@Override
	public boolean apply(IGenericField<?> f1, IGenericField<?> f2) {
		if (f1.isNull() || f2.isNull()) {
			return false;
		}
		StringField str2 = (StringField)f2;
	    StringField str1 = (StringField)f1;
	    
	    boolean wildCharEnd = str2.endsWith(WILDCHAR);
	    boolean wildCharStart = str2.startsWith(WILDCHAR);
	    
	    if (wildCharEnd && wildCharStart) {
	    	return str1.contains(str2, 1, str2.length()-2);	
	    }
	    if (!wildCharEnd && !wildCharStart) {
		    // default interpreted as '%test%'
		    return str1.contains(str2);	
	    }	    
	    // 'test%'
	    if (wildCharEnd) {
	    	return str1.startsWith(str2, 0, str2.length()-1 );
	    }
	    // '%test'
	   	return str1.endsWith(str2, 1, str2.length()-1 );
	}
	
	@Override
	public PredicateEstimate binaryPreCheck(ColumnStatistics stats,IGenericField<?> v) {
		if (stats==null) return PredicateEstimate.cannotEvaluate();
		if (stats.getNotNullValues()==0) return PredicateEstimate.alwaysFalse();
		
		// TODO: could be better evaluated, for example LIKE 'SOMEVALUE%' should count all keys
		// having lenght>SOMEVALUE.len		
		return PredicateEstimate.passed(stats.getNotNullRatio());
	}
	
	@Override
	public IBinaryOperator invert() {
		return null;
	}

	@Override
	public IFilterOperator negate() {
		return NotLike.build();
	}
}
