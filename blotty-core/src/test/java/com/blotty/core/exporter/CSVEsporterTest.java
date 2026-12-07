package com.blotty.core.exporter;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.blotty.core.DataModel;
import com.blotty.core.columns.Column;
import com.blotty.core.columns.ColumnsModel;
import com.blotty.core.query.v2.QueryPlannerV2;
import com.blotty.core.rows.Row;
import com.blotty.core.storage.InMemoryRowsModel;
import com.blotty.core.types.FieldType;

class CSVEsporterTest {

	@Test
	void testExport() throws Exception {
		ColumnsModel colModel = ColumnsModel.newBuilder()
				.add(Column.newBuilder("aPK", true).type(FieldType.STRING_TYPE))
				.add(Column.newBuilder("COL_1").type(FieldType.STRING_TYPE))
				.add(Column.newBuilder("COL_2").type(FieldType.STRING_TYPE)
		).build();

		// Adding rows using addRow from model
		DataModel dataModel = (DataModel) new DataModel( new InMemoryRowsModel(colModel), new QueryPlannerV2() )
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
		CSVExporter.export(exportPath, dataModel, new CSVExporterOptions());
		File f = exportPath.toFile();
		
		assertTrue( f.exists() );
		assertTrue( f.canRead() );
		assertEquals( (long)(dataModel.getColumnsModel().getColumnsCount() + 1 + dataModel.getRowsCount()), Files.lines(exportPath).count());		
	}
}
