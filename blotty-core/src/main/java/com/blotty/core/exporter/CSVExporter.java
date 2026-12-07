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
import com.blotty.core.commons.exceptions.FilterExpressionException;
import com.blotty.core.commons.exceptions.RowsModelException;

public class CSVExporter {

	public static void export(Path path, AbstractDataModel model, CSVExporterOptions options) throws RowsModelException, FilterExpressionException, IOException {
		// Prepare header
		int colsCount = model.getColumnsModel().getColumnsCount();
		Builder formatBld = CSVFormat.DEFAULT.builder()
				.setCommentMarker('#');
		
		if (options.isIncludeHeader()) {
			String[] headerCols = new String[colsCount];
			String[] headerComments = new String[colsCount];
			for (int i=0; i<colsCount; i++) {
				headerCols[i] = model.getColumnsModel().getColumn(i).getName();
				headerComments[i] =
					"ID="+i+";"+
					"TYPE="+model.getColumnsModel().getColumn(i).getType().name()+";"+
					"KEY="+model.getColumnsModel().getColumn(i).isKey()+";";
			}
			
			if ( options.isIncludeHeaderDefintion() ) {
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
				} catch (Exception e) {
					//throw e;
				}
				return true;
			});
		}
	}
}
