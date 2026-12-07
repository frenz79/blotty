package com.blotty.core.commons.impexp;

import java.util.List;

public record ExporterResult(
		int totalRecords,
		int failedRecords,
		List<String> errors
)
{/**/}
