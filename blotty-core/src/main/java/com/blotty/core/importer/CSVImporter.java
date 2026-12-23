/*
 * Copyright 2026 Francesco Bianchi
 *
 * Licensed under the Apache License, Version 2.0.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package com.blotty.core.importer;

import static com.blotty.core.commons.impexp.ImportExport.COL_COMMENT_CACHEABLE;
import static com.blotty.core.commons.impexp.ImportExport.COL_COMMENT_COMPUTABLE;
import static com.blotty.core.commons.impexp.ImportExport.COL_COMMENT_COMPUTABLE_FUNC;
import static com.blotty.core.commons.impexp.ImportExport.COL_COMMENT_ID;
import static com.blotty.core.commons.impexp.ImportExport.COL_COMMENT_KEY;
import static com.blotty.core.commons.impexp.ImportExport.COL_COMMENT_NAME;
import static com.blotty.core.commons.impexp.ImportExport.COL_COMMENT_STATS;
import static com.blotty.core.commons.impexp.ImportExport.COL_COMMENT_TYPE;
import static com.blotty.core.commons.impexp.ImportExport.COMMENT_GENERATED;
import static com.blotty.core.commons.impexp.ImportExport.COMMENT_MODEL;
import static com.blotty.core.commons.impexp.ImportExport.COMMENT_TOTAL_ROWS;
import static com.blotty.core.commons.impexp.ImportExport.COMMENT_VERSION;

import java.io.FileReader;
import java.io.IOException;
import java.io.Reader;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ScheduledExecutorService;

import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;

import com.blotty.core.DataModel;
import com.blotty.core.columns.Column;
import com.blotty.core.columns.ColumnsModel;
import com.blotty.core.commons.MutableInt;
import com.blotty.core.commons.exceptions.ColumnsModelException;
import com.blotty.core.commons.impexp.Importer;
import com.blotty.core.commons.impexp.ImporterOptions;
import com.blotty.core.commons.impexp.ImporterResult;
import com.blotty.core.functions.FunctionsRegistry;
import com.blotty.core.query.v2.QueryPlannerV2;
import com.blotty.core.rows.Row;
import com.blotty.core.storage.InMemoryRowsModel;
import com.blotty.core.types.FieldType;

public class CSVImporter implements Importer {

	// NAME=aPK;ID=0;TYPE=STRING_TYPE;CACHEABLE=false;STATS=false;COMPUTABLE=false;COMPUTABLE_FUNC=null;DEPENDS_ON=;KEY=true;
	private static Column buildColumn(String comment, FunctionsRegistry funcRegistry) throws ColumnsModelException {
		String pairs[] = comment.split(";");
		Map<String,String> pairsMap = new HashMap<>();

		for (String pair : pairs) {
			String keyVal[] = pair.split("=");
			if (keyVal.length==2) {
				pairsMap.put(keyVal[0], keyVal[1]);
			}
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
			col.computable(funcRegistry.getFunc(funcName)).build();
		//	col.setComputeDepSet(unMarshall(pairsMap.get(COL_COMMENT_DEPENDS_ON)));
		}

		return col.build();
	}

	private static DataModel buildDataModel(List<String> comments, FunctionsRegistry funcRegistry, ScheduledExecutorService scheduler) throws ColumnsModelException {
		int totalRows = 0;
		String modelId = "";

		for ( String comment : comments ) {
			String split[] = comment.split("=", 2);
			switch( split[0] ) {
			case COMMENT_GENERATED: break;
			case COMMENT_MODEL: 
				modelId = split[1]; 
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
		return new DataModel(modelId, new InMemoryRowsModel(colModel.build()), new QueryPlannerV2(), scheduler );
	}

	@Override
	public ImporterResult importModel(Path path, ImporterOptions options, ScheduledExecutorService scheduler) throws IOException, ColumnsModelException {
		MutableInt totalRecords = new MutableInt();
		MutableInt failedRecords = new MutableInt();
		List<String> errors = new ArrayList<>();

		Reader in = new FileReader(path.toFile());

		DataModel dataModel = null;
		ColumnsModel colModel = null;

		CSVParser parser = CSVFormat.DEFAULT.builder()
			.setCommentMarker('#')
			.setHeader()
			.build()
			.parse(in);
		
		if (options.isUseHeaderDefinition()) {
			List<String> comments = new ArrayList<>();
			for ( String c : parser.getHeaderComment().split("\\n") ) {
				comments.add(c);
			}
			dataModel = buildDataModel( comments, options.getComputableFuncRegistry(), scheduler);
			colModel = dataModel.getColumnsModel();
		}
		
		int rowNumber = 0;

		for (CSVRecord record : parser.getRecords()) {
			if ( rowNumber==0 ) {
				if (!options.isUseHeaderDefinition()) {

				}
				// buildDataModel(record, options);
				// TODO: create generic String columns
				rowNumber++;
				continue;
			}
			try {
				dataModel.addRow(Row.newBuilder(colModel).setValues(record.values()));
				totalRecords.inc();
			} catch (Exception ex) {
				failedRecords.inc();
				errors.add( ex.getMessage() );
				if (options.isBreakOnRecordError()) {
					throw new IllegalStateException("CSV Import failed",ex);
				}
			}
		}	

		in.close();

		return new ImporterResult(
			dataModel,
			totalRecords.value,
			failedRecords.value,
			errors);
	}
}
