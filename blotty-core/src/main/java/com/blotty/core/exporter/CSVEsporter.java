package com.blotty.core.exporter;

import java.io.IOException;
import java.io.UncheckedIOException;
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
		String[] headerCols = new String[colsCount];
		for (int i=0; i<colsCount; i++) {
			headerCols[i] = model.getColumnsModel().getColumn(i).getName();
		}

		CSVFormat format = CSVFormat.DEFAULT.builder()
				.setHeader(headerCols)
				.build();

		try (Writer writer = Files.newBufferedWriter(
				path,
				StandardCharsets.UTF_8
				);
				CSVPrinter printer = new CSVPrinter(writer, format)) {
			List<String> records = new ArrayList<>(colsCount);
			model.stream(row -> {
				records.clear();
				for (int i = 0; i < colsCount; i++) {
					records.add(row.getFields()[i].toString());
				}
				try {
					printer.printRecord(records);
				} catch (UncheckedIOException e) {
					throw e.getCause();
				}
				return true;
			});

		}
	}
}
