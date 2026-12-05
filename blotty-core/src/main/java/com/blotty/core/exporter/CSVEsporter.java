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

public class CSVEsporter {

	public static void export(Path path, AbstractDataModel model) throws RowsModelException, FilterExpressionException, IOException {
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

			model.stream(row -> {
				List<String> records = new ArrayList<>(colsCount);

				for (int i = 0; i < colsCount; i++) {
					Object value = row.getFields()[i];
					records.add(value != null ? value.toString() : "");
				}

				try {
					printer.printRecord(records);
				} catch (IOException e) {
					throw new UncheckedIOException(e);
				}

				return true;
			});

		}
	}
}
