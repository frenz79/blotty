/*
 * Copyright 2026 Francesco Bianchi
 *
 * Licensed under the Apache License, Version 2.0.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package com.blotty.core.importer;

import java.io.IOException;
import java.nio.file.Path;
import java.util.concurrent.ScheduledExecutorService;

import com.blotty.core.commons.exceptions.ColumnsModelException;
import com.blotty.core.commons.impexp.Importer;
import com.blotty.core.commons.impexp.ImporterOptions;
import com.blotty.core.commons.impexp.ImporterResult;

public class JsonImporter implements Importer {

	@Override
	public ImporterResult importModel(Path path, ImporterOptions options, ScheduledExecutorService scheduler) throws IOException, ColumnsModelException {
		// TODO Auto-generated method stub
		return null;
	}

}
