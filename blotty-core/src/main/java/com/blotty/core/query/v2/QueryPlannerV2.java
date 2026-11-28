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
import com.blotty.core.modifiers.filters.conditions.binary.operators.GreaterThan;
import com.blotty.core.modifiers.filters.conditions.binary.operators.GreaterThanEqual;
import com.blotty.core.modifiers.filters.conditions.binary.operators.LesserThan;
import com.blotty.core.modifiers.filters.conditions.binary.operators.LesserThanEqual;
import com.blotty.core.modifiers.filters.conditions.unary.UnaryCondition;
import com.blotty.core.modifiers.filters.conditions.unary.operators.IsNotNull;
import com.blotty.core.modifiers.filters.conditions.unary.operators.IsNull;
import com.blotty.core.query.AbstractQueryPlanner;
import com.blotty.core.query.QueryDefinition;
import com.blotty.core.query.QueryPlan;
import com.blotty.core.query.QuerySource;
import com.blotty.core.query.models.FullScanSource;
import com.blotty.core.query.models.IndexSource;
import com.blotty.core.query.v2.models.EmptySource;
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

				if (!stats.isDirtyMax()) {
					if ( bin.getOperator() instanceof GreaterThan gt ) {	
						if (value.compareGeneric(stats.getMaxValue())>=0) {
							return new EmptySource();
						}
					} else if ( bin.getOperator() instanceof GreaterThanEqual gte ) {
						if (value.compareGeneric(stats.getMaxValue())>0) {
							return new EmptySource();
						}
					}
				}
				if (!stats.isDirtyMin()) {
					if ( bin.getOperator() instanceof LesserThan lt ) {
						if (value.compareGeneric(stats.getMinValue())<=0) {
							return new EmptySource();
						}
					} else if ( bin.getOperator() instanceof LesserThanEqual lte ) {
						if (value.compareGeneric(stats.getMinValue())<0) {
							return new EmptySource();
						}
					}
				}
			}

			if (condition instanceof AndCondition and) {
				return new IntersectionSource(
						buildPlan( and.getLeft(), model ),
						buildPlan( and.getRight(), model ));			
			}
			if (condition instanceof OrCondition or) {
				return new UnionSource(
						buildPlan( or.getLeft(), model ),
						buildPlan( or.getRight(), model ));			
			}
		}

		// IS NULL, IS NOT NULL
		if (condition instanceof UnaryCondition un) {
			ColumnStatistics stats = un.getLeft().getColumn().getStatistics();
			if (stats!=null) {
				if ( un.getOperator() instanceof IsNull isn) {
					if ( stats.getNullValues()==0 ) {
						return new EmptySource();
					}
				}
				if ( un.getOperator() instanceof IsNotNull isn) {
					if ( stats.getNotNullValues()==0 ) {
						return new EmptySource();
					}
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
