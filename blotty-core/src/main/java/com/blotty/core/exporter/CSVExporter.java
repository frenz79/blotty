/*
 * Copyright 2026 Francesco Bianchi
 *
 * Licensed under the Apache License, Version 2.0.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package com.blotty.core.exporter;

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
import static com.blotty.core.commons.impexp.ImportExport.EXPORT_VERSION;
import static com.blotty.core.commons.impexp.Utils.marshall;

import java.io.IOException;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVFormat.Builder;
import org.apache.commons.csv.CSVPrinter;

import com.blotty.core.AbstractDataModel;
import com.blotty.core.columns.Column;
import com.blotty.core.commons.MutableInt;
import com.blotty.core.commons.exceptions.FilterExpressionException;
import com.blotty.core.commons.exceptions.RowsModelException;
import com.blotty.core.commons.impexp.Exporter;
import com.blotty.core.commons.impexp.ExporterOptions;
import com.blotty.core.commons.impexp.ExporterResult;

public class CSVExporter implements Exporter {
	
	/**
	 *  DEPENDS_ON : only the BitSet keeps set, column names are lost instead
	 **/
	private static String buildColComment(Column col){
		String ret =
				COL_COMMENT_NAME+"="+col.getName()+";"+
				COL_COMMENT_ID+"="+col.getId()+";"+
				COL_COMMENT_TYPE+"="+col.getType().name()+";"+
				COL_COMMENT_CACHEABLE+"="+col.isCacheable()+";"+
				COL_COMMENT_STATS+"="+col.isEnabledStats()+";"+
				COL_COMMENT_COMPUTABLE+"="+col.isComputable()+";";
		if (col.isComputable()) {
			ret +=
				COL_COMMENT_COMPUTABLE_FUNC+"="+col.getComputeFunction().getFuncId()+";"+
				COL_COMMENT_DEPENDS_ON+"="+marshall(col.getComputeFunction().getComputeDepSet())+";";
		}
		
		ret +=	COL_COMMENT_KEY+"="+col.isKey()+";";
		return ret;
	}
	
	@Override
	public ExporterResult exportModel(Path path, AbstractDataModel model, ExporterOptions options) throws RowsModelException, FilterExpressionException, IOException {
		MutableInt totalRecords = new MutableInt();
		MutableInt failedRecords = new MutableInt();
		List<String> errors = new ArrayList<>();
		
		// Prepare header
		int colsCount = model.getColumnsModel().getColumnsCount();
		Builder formatBld = CSVFormat.DEFAULT.builder()
				.setCommentMarker('#');
		
		if (options.isIncludeHeader()) {
			String[] headerCols = new String[colsCount];
			String[] headerComments = new String[colsCount+4];
			headerComments[0] = COMMENT_GENERATED+"="+LocalDateTime.now();	
			headerComments[1] = COMMENT_VERSION+"="+EXPORT_VERSION;
			headerComments[2] = COMMENT_MODEL+"="+model.getId();
			headerComments[3] = COMMENT_TOTAL_ROWS+"="+model.getRowsCount();
			
			for (int i=0; i<colsCount; i++) {
				Column col = model.getColumnsModel().getColumn(i);
				headerCols[i] = col.getName();
				headerComments[i+4] = buildColComment( col );	
			}
			
			if ( options.isIncludeHeaderDefinition() ) {
				formatBld.setHeaderComments( headerComments );
			}			
			formatBld.setHeader(headerCols);
		}	
		
		try (Writer writer = Files.newBufferedWriter(path,	StandardCharsets.UTF_8 );
			CSVPrinter printer = new CSVPrinter(writer, formatBld.build())) {
						
			List<String> records = new ArrayList<>(colsCount);
			model.stream(row -> {
				records.clear();
				for (int i = 0; i < colsCount; i++) {
					records.add(row.getField(i).toString());
				}
				try {
					printer.printRecord(records);
					totalRecords.inc();
				} catch (Exception ex) {
					failedRecords.inc();
					errors.add( ex.getMessage() );
					if (options.isBreakOnRecordError()) {
						throw new IllegalStateException("CSV Export failed",ex);
					}
				}
				return true;
			});
		}
		
		return new ExporterResult(
			totalRecords.value,
			failedRecords.value,
			errors
		);
	}
}
