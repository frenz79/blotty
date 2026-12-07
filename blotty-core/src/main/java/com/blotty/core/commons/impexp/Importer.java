package com.blotty.core.commons.impexp;

import java.io.IOException;
import java.nio.file.Path;

import com.blotty.core.commons.exceptions.ColumnsModelException;

public interface Importer {

	public ImporterResult importModel( Path path, ImporterOptions options) throws IOException, ColumnsModelException;
		
}
