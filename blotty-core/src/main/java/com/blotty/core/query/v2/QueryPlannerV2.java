/*
 * SPDX-License-Identifier: Apache-2.0
 * Copyright (c) 2026 Francesco Bianchi
 */
package com.blotty.core.query.v2;

import com.blotty.core.AbstractDataModel;
import com.blotty.core.columns.ColumnStatistics;
import com.blotty.core.commons.exceptions.FilterExpressionException;
import com.blotty.core.commons.exceptions.RowsModelException;
import com.blotty.core.indexes.AbstractIndex;
import com.blotty.core.modifiers.filters.conditions.AlwaysFalseCondition;
import com.blotty.core.modifiers.filters.conditions.AndCondition;
import com.blotty.core.modifiers.filters.conditions.IFilterCondition;
import com.blotty.core.modifiers.filters.conditions.IFilterOperator.PredicateEstimate;
import com.blotty.core.modifiers.filters.conditions.NotCondition;
import com.blotty.core.modifiers.filters.conditions.OrCondition;
import com.blotty.core.modifiers.filters.conditions.binary.BinaryCondition;
import com.blotty.core.modifiers.filters.conditions.collection.CollectionCondition;
import com.blotty.core.modifiers.filters.conditions.ternary.TernaryCondition;
import com.blotty.core.modifiers.filters.conditions.ternary.operators.Between;
import com.blotty.core.modifiers.filters.conditions.unary.UnaryCondition;
import com.blotty.core.query.AbstractQueryPlanner;
import com.blotty.core.query.QueryDefinition;
import com.blotty.core.query.QueryPlan;
import com.blotty.core.query.models.EmptySource;
import com.blotty.core.query.models.FullScanSource;
import com.blotty.core.query.models.FullSource;
import com.blotty.core.query.models.IndexSource;
import com.blotty.core.query.models.IntersectionSource;
import com.blotty.core.query.models.PartialSource;
import com.blotty.core.query.models.QuerySource;
import com.blotty.core.query.models.UnionSource;
import com.blotty.core.types.IGenericField;

public class QueryPlannerV2 extends AbstractQueryPlanner {

	private static final double FULLSCAN_THRESHOLD = 0.80;

	@Override
	public QueryPlan apply(QueryDefinition queryDef, AbstractDataModel model) throws RowsModelException, FilterExpressionException {
		QuerySource root = buildPlan( queryDef.getFilter().getRoot(), model);
		return new QueryPlan(root);
	}

	private QuerySource buildPlan(IFilterCondition condition, AbstractDataModel model) {
		if (condition instanceof NotCondition) {
			return new FullScanSource(condition, model);		
		}
		if (condition instanceof AlwaysFalseCondition) {
			return EmptySource.build();		
		}
		if (condition instanceof OrCondition or) {
			QuerySource lSource = buildPlan( or.getLeft(), model );
			QuerySource rSource = buildPlan( or.getRight(), model );
			if (lSource instanceof EmptySource) {
				return rSource;
			}
			if (rSource instanceof EmptySource) {
				return lSource;
			}
			if (lSource instanceof FullSource || rSource instanceof FullSource) {
				return new FullSource(model); 
			}
			return new UnionSource( lSource, rSource );		
		}
		if (condition instanceof AndCondition and) {
			QuerySource lSource = buildPlan( and.getLeft(), model );
			if (lSource instanceof EmptySource) {
				return EmptySource.build();
			}
			QuerySource rSource = buildPlan( and.getRight(), model );
			if (rSource instanceof EmptySource) {
				return EmptySource.build();
			}
			if (lSource instanceof FullSource) {
				return rSource;
			}
			if (rSource instanceof FullSource) {
				return lSource;
			}			
			return new IntersectionSource(lSource,rSource);			
		}

		// Precheck for other conditions
		int estimatedRows = -1;
		if (condition instanceof BinaryCondition bin) {
			if(!bin.getLeft().isConst() && !bin.getRight().isConst()) {
				return new FullScanSource(condition, model);
			}
				
			ColumnStatistics stats = ((bin.getLeft().isColumn())
					?bin.getLeft().getColumn()
							:bin.getRight().getColumn()).getStatistics();
			IGenericField<?> value = ((bin.getLeft().isConst())
					?bin.getLeft().getConst()
							:bin.getRight().getConst());
			if (stats!=null) {
				PredicateEstimate est = bin.getOperator().preCheck(stats, value);
				switch(est.result()) {
				case ALWAYS_FALSE: return EmptySource.build();
				case ALWAYS_TRUE: return new FullSource(model);
				case PASSED: estimatedRows = (int) (est.selectivity() * stats.getTotalValues()); break;
				case CANNOT_EVALUATE: break;
				}
			}
		}
		// BETWEEN
		else if (condition instanceof TernaryCondition ter) {
			// low and high are not consts
			if (!ter.getLow().isConst() || !ter.getHigh().isConst()) {
			    return new FullScanSource(condition, model);
			}
			
			ColumnStatistics stats = ter.getBase().getColumn().getStatistics();
			IGenericField<?> low = ter.getLow().getConst();
			IGenericField<?> high = ter.getHigh().getConst();

			// Catches the case:  X BETWEEN 200 AND 100
			if (ter.getOperator() instanceof Between && high.compareGeneric(low)<0) {
				return EmptySource.build();
			}

			if (stats!=null) {
				PredicateEstimate est = ter.getOperator().preCheck(stats, low, high);
				switch(est.result()) {
				case ALWAYS_FALSE: return EmptySource.build();
				case ALWAYS_TRUE: return new FullSource(model);
				case PASSED: estimatedRows = (int) (est.selectivity() * stats.getTotalValues()); break;
				case CANNOT_EVALUATE: break;
				}
			}
		}
		// IN, NOT_IN
		else if (condition instanceof CollectionCondition coll) {
			ColumnStatistics stats = coll.getBase().isColumn() ? coll.getBase().getColumn().getStatistics() : null;

			if (stats!=null && !coll.hasParametricParams() && coll.getBase().isColumn()) {
				PredicateEstimate est = coll.getOperator().preCheck(stats, coll.getConstParams().toArray(new IGenericField<?>[0]));
				switch(est.result()) {
				case ALWAYS_FALSE: return EmptySource.build();
				case ALWAYS_TRUE: return new FullSource(model);
				case PASSED: estimatedRows = (int) (est.selectivity() * stats.getTotalValues()); break;
				case CANNOT_EVALUATE: break;
				}
			}
		}
		// IS NULL, IS NOT NULL
		else if (condition instanceof UnaryCondition un) {
			ColumnStatistics stats = un.getLeft().getColumn().getStatistics();
			if (stats!=null) {
				PredicateEstimate est = un.getOperator().preCheck(stats);
				switch(est.result()) {
				case ALWAYS_FALSE: return EmptySource.build();
				case ALWAYS_TRUE: return new FullSource(model);
				case PASSED: return new PartialSource(condition, model, (int) (est.selectivity() * stats.getTotalValues()));
				case CANNOT_EVALUATE: break;
				}
			}
			return new FullScanSource(condition, model);		
		}

		return buildLeaf(condition, model, estimatedRows);
	}

	private QuerySource buildLeaf(IFilterCondition condition, AbstractDataModel model, int estimatedRows) {
		// When too many rows are eligible, FullScan is often cheaper
		if (estimatedRows >= model.getRowsCount()*FULLSCAN_THRESHOLD) {
			return new FullScanSource(condition, model);
		}
				
		if (model.hasIndexes()) {
			AbstractIndex<?> bestIndex = null;
			int bestCardinality = Integer.MAX_VALUE;

			for ( AbstractIndex<?> index : model.getIndexes() ) {
				if (!index.supports(condition) ) {
					continue;
				}
				int estimated = index.estimatedCardinality(condition);
				if (estimated<bestCardinality) {
					bestCardinality = estimated;
					bestIndex = index;
				}
			}		
			if (bestIndex!=null) {
				if (bestCardinality < model.getRowsCount()*FULLSCAN_THRESHOLD) {
					return new IndexSource(bestIndex, condition);
				}
				return new FullScanSource(condition, model);
			}
		}
		// No estimation available
		if (estimatedRows<0) {
			return new FullScanSource(condition, model);
		}
		
		// No clear direction..
		return new PartialSource(condition, model, estimatedRows);
	}
}
