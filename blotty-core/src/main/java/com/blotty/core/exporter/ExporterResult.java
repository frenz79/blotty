package com.blotty.core.exporter;

import java.util.List;

public record ExporterResult(
	int totalRecords,
	int failedRecords,
	List<String> errors
)
{/**/}
