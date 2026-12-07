package com.blotty.core.commons.impexp;

import java.io.IOException;
import java.nio.file.Path;

import com.blotty.core.commons.exceptions.ColumnsModelException;
import com.blotty.core.commons.exceptions.FilterExpressionException;
import com.blotty.core.commons.exceptions.RowsModelException;
import com.blotty.core.commons.exceptions.RowsTypeException;

public interface Importer {

	public ImporterResult importModel( Path path, ImporterOptions options) throws RowsModelException, IOException, ColumnsModelException, RowsTypeException;
		
}
