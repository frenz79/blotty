/*
 * SPDX-License-Identifier: Apache-2.0
 * Copyright (c) 2026 Francesco Bianchi
 */
package com.blotty.core.commons.impexp;

import java.io.IOException;
import java.nio.file.Path;

import com.blotty.core.AbstractDataModel;
import com.blotty.core.commons.exceptions.FilterExpressionException;
import com.blotty.core.commons.exceptions.RowsModelException;

public interface Exporter {

	public ExporterResult exportModel( Path path, AbstractDataModel model, ExporterOptions options ) throws RowsModelException, FilterExpressionException, IOException;
}
