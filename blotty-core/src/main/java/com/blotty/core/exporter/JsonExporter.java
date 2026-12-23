/*
 * Copyright 2026 Francesco Bianchi
 *
 * Licensed under the Apache License, Version 2.0.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package com.blotty.core.exporter;

import java.io.IOException;
import java.nio.file.Path;

import com.blotty.core.AbstractDataModel;
import com.blotty.core.commons.exceptions.FilterExpressionException;
import com.blotty.core.commons.exceptions.RowsModelException;
import com.blotty.core.commons.impexp.Exporter;
import com.blotty.core.commons.impexp.ExporterOptions;
import com.blotty.core.commons.impexp.ExporterResult;

public class JsonExporter implements Exporter {

	@Override
	public ExporterResult exportModel(Path path, AbstractDataModel model, ExporterOptions options)
			throws RowsModelException, FilterExpressionException, IOException {
		// TODO Auto-generated method stub
		return null;
	}

}
