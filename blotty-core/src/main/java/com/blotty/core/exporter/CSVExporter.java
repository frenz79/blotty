package com.blotty.core.exporter;

import java.io.IOException;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVFormat.Builder;
import org.apache.commons.csv.CSVPrinter;

import com.blotty.core.AbstractDataModel;
import com.blotty.core.columns.Column;
import com.blotty.core.commons.exceptions.FilterExpressionException;
import com.blotty.core.commons.exceptions.RowsModelException;

public class CSVExporter {

	static class MutableInt {
		public int value = 0;
		
		public int inc() {
			return ++value;
		}
	}
	
	public static ExporterResult export(Path path, AbstractDataModel model, CSVExporterOptions options) throws RowsModelException, FilterExpressionException, IOException {
		MutableInt totalRecords = new MutableInt();
		MutableInt failedRecords = new MutableInt();
		List<String> errors = new ArrayList<>();
		
		// Prepare header
		int colsCount = model.getColumnsModel().getColumnsCount();
		Builder formatBld = CSVFormat.DEFAULT.builder()
				.setCommentMarker('#');
		
		if (options.isIncludeHeader()) {
			String[] headerCols = new String[colsCount];
			String[] headerComments = new String[colsCount];
			for (int i=0; i<colsCount; i++) {
				Column col = model.getColumnsModel().getColumn(i);
				headerCols[i] = col.getName();
				headerComments[i] =
					"NAME="+col.getName()+";"+
					"ID="+i+";"+
					"TYPE="+col.getType().name()+";"+
					"CACHEABLE="+col.isCacheable()+";"+
					"STATS="+col.isEnabledStats()+";"+
					"COMPUT="+col.isComputable()+";"+
					"COMPUT_FUNC"+col.getComputeFuncId()+";"+
					"KEY="+col.isKey()+";";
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
					records.add(row.getFields()[i].toString());
				}
				try {
					printer.printRecord(records);
					totalRecords.inc();
				} catch (Exception e) {
					failedRecords.inc();
					errors.add( e.getMessage() );
					if (options.isBreakOnRecordError()) {
						throw new RuntimeException(e);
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
