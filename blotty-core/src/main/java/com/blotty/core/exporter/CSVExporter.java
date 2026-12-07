package com.blotty.core.exporter;

import java.io.IOException;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;

import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVFormat.Builder;
import org.apache.commons.csv.CSVPrinter;

import com.blotty.core.AbstractDataModel;
import com.blotty.core.columns.Column;
import com.blotty.core.commons.exceptions.FilterExpressionException;
import com.blotty.core.commons.exceptions.RowsModelException;

public class CSVExporter {

	public static final String COMMENT_GENERATED = "GENERATED";
	public static final String COMMENT_VERSION = "VERSION";
	public static final String COMMENT_MODEL = "MODEL";
	public static final String COMMENT_TOTAL_ROWS = "TOTAL_ROWS";
	
	public static final String COL_COMMENT_NAME = "NAME";
	public static final String COL_COMMENT_ID = "ID";
	public static final String COL_COMMENT_TYPE = "TYPE";
	public static final String COL_COMMENT_CACHEABLE = "CACHEABLE";
	public static final String COL_COMMENT_STATS = "STATS";
	public static final String COL_COMMENT_COMPUTABLE = "COMPUTABLE";
	public static final String COL_COMMENT_COMPUTABLE_FUNC = "COMPUTABLE_FUNC";
	public static final String COL_COMMENT_DEPENDS_ON = "DEPENDS_ON";
	public static final String COL_COMMENT_KEY = "KEY";
	
	static class MutableInt {
		public int value = 0;
		
		public int inc() {
			return ++value;
		}
	}
	
	private static String buildColComment(Column col){
		return	COL_COMMENT_NAME+"="+col.getName()+";"+
				COL_COMMENT_ID+"="+col.getId()+";"+
				COL_COMMENT_TYPE+"="+col.getType().name()+";"+
				COL_COMMENT_CACHEABLE+"="+col.isCacheable()+";"+
				COL_COMMENT_STATS+"="+col.isEnabledStats()+";"+
				COL_COMMENT_COMPUTABLE+"="+col.isComputable()+";"+
				COL_COMMENT_COMPUTABLE_FUNC+"="+col.getComputeFuncId()+";"+
				COL_COMMENT_DEPENDS_ON+"="+toString(col.getComputeDepSet())+";"+
				COL_COMMENT_KEY+"="+col.isKey()+";\n";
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
			List<String> headerComments = new ArrayList<>(colsCount+4);
			headerComments.add(COMMENT_GENERATED+"="+LocalDateTime.now()+"\n");	
			headerComments.add(COMMENT_VERSION+"="+LocalDateTime.now()+"\n");
			headerComments.add(COMMENT_MODEL+"="+model.getId()+"\n");
			headerComments.add(COMMENT_TOTAL_ROWS+"="+model.getRowsCount()+"\n");
			
			for (int i=0; i<colsCount; i++) {
				Column col = model.getColumnsModel().getColumn(i);
				headerCols[i] = col.getName();
				headerComments.add(buildColComment( col ));	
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
						throw new IllegalStateException("CSV Export failed",e);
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
	
	public static String toString(BitSet s) {
		if(s!=null) {
			return s.toString();
		}
		return "";
	}
	
	public static BitSet fromString(String s) {
	    BitSet bs = new BitSet();
	    for (String part : s.split("\\s+")) {
	        if (part.equals("[]")) continue;
	        int index = Integer.parseInt(part);
	        bs.set(index);
	    }
	    return bs;
	}
}
