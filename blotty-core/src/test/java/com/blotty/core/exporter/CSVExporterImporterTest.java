/*
 * SPDX-License-Identifier: Apache-2.0
 * Copyright (c) 2026 Francesco Bianchi
 */
package com.blotty.core.exporter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import java.util.concurrent.Executors;

import org.junit.jupiter.api.Test;

import com.blotty.core.DataModel;
import com.blotty.core.columns.Column;
import com.blotty.core.columns.ColumnsModel;
import com.blotty.core.commons.impexp.ExporterOptions;
import com.blotty.core.commons.impexp.ImporterOptions;
import com.blotty.core.commons.impexp.ImporterResult;
import com.blotty.core.importer.CSVImporter;
import com.blotty.core.query.v2.QueryPlannerV2;
import com.blotty.core.rows.Row;
import com.blotty.core.storage.InMemoryRowsModel;
import com.blotty.core.types.FieldType;

class CSVExporterImporterTest {

	@Test
	void testExport() throws Exception {
		ColumnsModel colModel = ColumnsModel.newBuilder()
				.add(Column.newBuilder("aPK", true).type(FieldType.STRING_TYPE))
				.add(Column.newBuilder("COL_1").type(FieldType.STRING_TYPE))
				.add(Column.newBuilder("COL_2").type(FieldType.STRING_TYPE)
		).build();

		// Adding rows using addRow from model
		DataModel dataModel = (DataModel) new DataModel( new InMemoryRowsModel(colModel), new QueryPlannerV2(), Executors.newSingleThreadScheduledExecutor() )
				.addRow( Row.newBuilder(colModel)
						.set(colModel.getKey(), "KEY_1")
						.set(colModel.getColumn("COL_1"), "V1_1")
						.set(colModel.getColumn("COL_2"), "V1_2")
						)
				.addRow( Row.newBuilder(colModel)
						.set(colModel.getKey(), "KEY_2")
						.set(colModel.getColumn("COL_1"), "V2_1")
						.set(colModel.getColumn("COL_2"), "V2_2")
						)
				.addRow( Row.newBuilder(colModel)
						.set(colModel.getKey(), "KEY_3")
						.set(colModel.getColumn("COL_1"), "V3_1")
						.set(colModel.getColumn("COL_2"), "V3_2")
						);
		
		Path exportPath = Files.createTempFile("test-"+UUID.randomUUID(), ".csv");
		new CSVExporter().exportModel(exportPath, dataModel, new ExporterOptions());
		File f = exportPath.toFile();
		
		assertTrue( f.exists() );
		assertTrue( f.canRead() );
		assertEquals( 11L, Files.lines(exportPath).count());
		
		ImporterResult result = new CSVImporter().importModel(exportPath, new ImporterOptions(), Executors.newScheduledThreadPool(1));
		
		assertTrue( result.dataModel().equivalent(dataModel) );
	}
}
