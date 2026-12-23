/*
 * SPDX-License-Identifier: Apache-2.0
 * Copyright (c) 2026 Francesco Bianchi
 */
package com.blotty.core.commons.impexp;

import java.util.List;

public record ExporterResult(
		int totalRecords,
		int failedRecords,
		List<String> errors
)
{/**/}
