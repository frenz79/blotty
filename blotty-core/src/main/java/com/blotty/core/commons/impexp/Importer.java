/*
 * SPDX-License-Identifier: Apache-2.0
 * Copyright (c) 2026 Francesco Bianchi
 */
package com.blotty.core.commons.impexp;

import java.io.IOException;
import java.nio.file.Path;
import java.util.concurrent.ScheduledExecutorService;

import com.blotty.core.commons.exceptions.ColumnsModelException;

public interface Importer {

	public ImporterResult importModel( Path path, ImporterOptions options, ScheduledExecutorService scheduler ) throws IOException, ColumnsModelException;
		
}
