package com.blotty.core.query.v2;

import com.blotty.core.AbstractDataModel;
import com.blotty.core.columns.ColumnStatistics;
import com.blotty.core.commons.exceptions.FilterExpressionException;
import com.blotty.core.commons.exceptions.RowsModelException;
import com.blotty.core.indexes.AbstractIndex;
import com.blotty.core.modifiers.filters.conditions.AndCondition;
import com.blotty.core.modifiers.filters.conditions.IFilterCondition;
import com.blotty.core.modifiers.filters.conditions.NotCondition;
import com.blotty.core.modifiers.filters.conditions.OrCondition;
import com.blotty.core.modifiers.filters.conditions.binary.BinaryCondition;
import com.blotty.core.modifiers.filters.conditions.unary.UnaryCondition;
import com.blotty.core.query.AbstractQueryPlanner;
import com.blotty.core.query.QueryDefinition;
import com.blotty.core.query.QueryPlan;
import com.blotty.core.query.QuerySource;
import com.blotty.core.query.models.FullScanSource;
import com.blotty.core.query.models.IndexSource;
import com.blotty.core.query.v2.models.EmptySource;
import com.blotty.core.query.v2.models.FullSource;
import com.blotty.core.query.v2.models.IntersectionSource;
import com.blotty.core.query.v2.models.UnionSource;
import com.blotty.core.types.IGenericField;

public class QueryPlannerV2 extends AbstractQueryPlanner {

	@Override
	public QueryPlan apply(QueryDefinition queryDef, AbstractDataModel model) throws RowsModelException, FilterExpressionException {
		QuerySource root = buildPlan( queryDef.getFilter().getRoot(), model);
		return new QueryPlan(root);
	}

	private QuerySource buildPlan(IFilterCondition condition, AbstractDataModel model) {

		if (condition instanceof BinaryCondition bin) {
			ColumnStatistics stats = 
					((bin.getLeft().isColumn())?bin.getLeft().getColumn():bin.getRight().getColumn()).getStatistics();

			if (stats!=null) {
				IGenericField<?> value =
						((bin.getLeft().isConst())?bin.getLeft().getConst():bin.getRight().getConst());

				switch(bin.getOperator().preCheck(value, stats)) {
				case ALWAYS_FALSE: return EmptySource.build();
				case ALWAYS_TRUE: return new FullSource(model);
				case CANNOT_EVALUATE:
				case PASSED:
					break;				
				}
			}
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

		// IS NULL, IS NOT NULL
		if (condition instanceof UnaryCondition un) {
			ColumnStatistics stats = un.getLeft().getColumn().getStatistics();
			if (stats!=null) {
				switch(un.getOperator().preCheck(null, stats)) {
				case ALWAYS_FALSE: return EmptySource.build();
				case ALWAYS_TRUE: return new FullSource(model);
				case CANNOT_EVALUATE:
				case PASSED:
					break;				
				}
			}
			return new FullScanSource(condition, model);		
		}

		if (condition instanceof NotCondition un) {
			return new FullScanSource(condition, model);		
		}
		return buildLeaf(condition, model);
	}

	private QuerySource buildLeaf(IFilterCondition condition, AbstractDataModel model) {
		if (!model.hasIndexes()) {
			return new FullScanSource(condition, model);
		}
		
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
			return new IndexSource(bestIndex, condition);
		}

		return new FullScanSource(condition, model);
	}
}
