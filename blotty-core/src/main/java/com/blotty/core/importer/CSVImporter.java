package com.blotty.core.importer;

import static com.blotty.core.commons.impexp.ImportExport.COL_COMMENT_CACHEABLE;
import static com.blotty.core.commons.impexp.ImportExport.COL_COMMENT_COMPUTABLE;
import static com.blotty.core.commons.impexp.ImportExport.COL_COMMENT_COMPUTABLE_FUNC;
import static com.blotty.core.commons.impexp.ImportExport.COL_COMMENT_DEPENDS_ON;
import static com.blotty.core.commons.impexp.ImportExport.COL_COMMENT_ID;
import static com.blotty.core.commons.impexp.ImportExport.COL_COMMENT_KEY;
import static com.blotty.core.commons.impexp.ImportExport.COL_COMMENT_NAME;
import static com.blotty.core.commons.impexp.ImportExport.COL_COMMENT_STATS;
import static com.blotty.core.commons.impexp.ImportExport.COL_COMMENT_TYPE;
import static com.blotty.core.commons.impexp.ImportExport.COMMENT_GENERATED;
import static com.blotty.core.commons.impexp.ImportExport.COMMENT_MODEL;
import static com.blotty.core.commons.impexp.ImportExport.COMMENT_TOTAL_ROWS;
import static com.blotty.core.commons.impexp.ImportExport.COMMENT_VERSION;
import static com.blotty.core.commons.impexp.Utils.unMarshall;

import java.io.FileReader;
import java.io.IOException;
import java.io.Reader;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVRecord;

import com.blotty.core.DataModel;
import com.blotty.core.DataModelView;
import com.blotty.core.columns.Column;
import com.blotty.core.columns.ColumnsModel;
import com.blotty.core.commons.exceptions.ColumnsModelException;
import com.blotty.core.commons.exceptions.FilterExpressionException;
import com.blotty.core.commons.exceptions.RowsModelException;
import com.blotty.core.commons.exceptions.RowsTypeException;
import com.blotty.core.commons.impexp.Importer;
import com.blotty.core.commons.impexp.ImporterOptions;
import com.blotty.core.commons.impexp.ImporterResult;
import com.blotty.core.modifiers.filters.FilterExpression;
import com.blotty.core.modifiers.filters.conditions.Operand;
import com.blotty.core.modifiers.filters.conditions.binary.BinaryCondition;
import com.blotty.core.modifiers.sorters.SorterExpressionBuilder;
import com.blotty.core.parsers.SQLQueryParser;
import com.blotty.core.query.QueryDefinition;
import com.blotty.core.query.v2.QueryPlannerV2;
import com.blotty.core.rows.Row;
import com.blotty.core.storage.InMemoryRowsModel;
import com.blotty.core.types.FieldType;

public class CSVImporter implements Importer {

	// NAME=aPK;ID=0;TYPE=STRING_TYPE;CACHEABLE=false;STATS=false;COMPUTABLE=false;COMPUTABLE_FUNC=null;DEPENDS_ON=;KEY=true;
	private static Column buildColumn(String comment, ComputableFuncRegistry funcRegistry) throws ColumnsModelException {
		String pairs[] = comment.split(";");
		Map<String,String> pairsMap = new HashMap<>();
		
		for (String pair : pairs) {
			String keyVal[] = pair.split("=");
			pairsMap.put(keyVal[0], keyVal[1]);
		}
		
		Column.Builder col = Column.newBuilder( 
			pairsMap.get(COL_COMMENT_NAME), Boolean.valueOf(pairsMap.get(COL_COMMENT_KEY))
		);
		col.id(Integer.valueOf(pairsMap.get(COL_COMMENT_ID)));
		col.type(FieldType.valueOf(pairsMap.get(COL_COMMENT_TYPE)));
		col.enableStats(Boolean.valueOf(pairsMap.get(COL_COMMENT_STATS)));
		col.cacheable(Boolean.valueOf(pairsMap.get(COL_COMMENT_CACHEABLE)));
		
		if (Boolean.valueOf(pairsMap.get(COL_COMMENT_COMPUTABLE))) {
			String funcName = pairsMap.get(COL_COMMENT_COMPUTABLE_FUNC);					
			col.computable(funcName, funcRegistry.getFunction(funcName)).build();
			col.setComputeDepSet(unMarshall(pairsMap.get(COL_COMMENT_DEPENDS_ON)));
		}
		
		return col.build();
	}
	
	private static DataModel buildDataModel(String comments[], ComputableFuncRegistry funcRegistry) throws ColumnsModelException {
		int totalRows = 0;
		int version = 0;
		
		for ( String comment : comments ) {
			String split[] = comment.split("=");
			switch( split[0] ) {
			case COMMENT_GENERATED: break;
			case COMMENT_MODEL: 
				version = Integer.valueOf(split[1]); 
				break;
			case COMMENT_TOTAL_ROWS: 
				totalRows = Integer.valueOf(split[1]); 
				break;
			case COMMENT_VERSION: break;
			}
		}
		
		// TODO: check version
		
		ColumnsModel.Builder colModel = ColumnsModel.newBuilder();
		
		for ( String comment : comments ) {
			if (comment.startsWith(COL_COMMENT_NAME)) {
				colModel.add( buildColumn(comment, funcRegistry) );
			}
		}
				
		DataModel dataModel = new DataModel( new InMemoryRowsModel(colModel.build()), new QueryPlannerV2() );
		return dataModel;
	}

	@Override
	public ImporterResult importModel(Path path, ImporterOptions options) throws RowsModelException, IOException, ColumnsModelException, RowsTypeException {
		ImporterResult ret = null;
		
		Reader in = new FileReader(path.toFile());
		
		DataModel dataModel = null;
		ColumnsModel colModel = null;
		
		if (options.isUseHeaderDefinition()) {
			String comments[] = CSVFormat.DEFAULT.getHeaderComments();
			dataModel = buildDataModel( comments, options.getComputableFuncRegistry() );
			colModel = dataModel.getColumnsModel();
		}
		
		
		Iterable<CSVRecord> records = CSVFormat.DEFAULT.parse(in);
		int rowNumber = 0;
	
		for (CSVRecord record : records) {
			if ( rowNumber==0 ) {
				if (!options.isUseHeaderDefinition()) {
					
				}
				// buildDataModel(record, options);
				// TODO: create generic String columns
				rowNumber++;
				continue;
			}
			dataModel.addRow(Row.newBuilder(colModel).setValues(record.values()));			
		}	
		
		in.close();
		
		// TODO: fill result		
		return ret;
	}
}
