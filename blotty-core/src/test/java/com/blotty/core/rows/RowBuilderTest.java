/*
 * SPDX-License-Identifier: Apache-2.0
 * Copyright (c) 2026 Francesco Bianchi
 */
package com.blotty.core.rows;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.concurrent.Executors;

import org.junit.jupiter.api.Test;

import com.blotty.core.DataModel;
import com.blotty.core.columns.Column;
import com.blotty.core.columns.ColumnsModel;
import com.blotty.core.commons.exceptions.RowsModelException;
import com.blotty.core.query.v2.QueryPlannerV2;
import com.blotty.core.storage.InMemoryRowsModel;
import com.blotty.core.types.FieldType;

class RowBuilderTest {

	@Test
	void testRowBuilder() throws Exception {
		ColumnsModel colModel = ColumnsModel.newBuilder()
				.add(Column.newBuilder("ID", true).type(FieldType.STRING_TYPE))
				.add(Column.newBuilder("FIRST_NAME").type(FieldType.STRING_TYPE))
				.add(Column.newBuilder("LAST_NAME").type(FieldType.STRING_TYPE)
			).build();
	
		DataModel model = new DataModel(new InMemoryRowsModel(colModel), new QueryPlannerV2(), Executors.newSingleThreadScheduledExecutor());
		model.addRow( Row.newBuilder(colModel).setValues("1", "John", "Doe") );
		model.addRow( Row.newBuilder(colModel).set("ID", "2").set("FIRST_NAME", "Jane").set("LAST_NAME", "Smith") );

		// Duplicate key should throw RowsModelException
		assertThrows(RowsModelException.class, () -> model.addRow( Row.newBuilder(colModel).setValues("1", "Duplicate", "User") ));

		// Invalid values count should throw RowsModelException
		assertThrows(RowsModelException.class, () -> Row.newBuilder(colModel).setValues("John", "Doe"));

		assertEquals(2, model.getRowsCount());

		Row r1 = model.getRowsModel().getRow(0);
		Row r2 = model.getRowsModel().getRow(1);

		assertEquals("1", r1.getField(0).toString());
		assertEquals("John", r1.getField(1).toString());
		assertEquals("Doe", r1.getField(2).toString());

		assertEquals("2", r2.getField(0).toString());
		assertEquals("Jane", r2.getField(1).toString());
		assertEquals("Smith", r2.getField(2).toString());
	}
}
