package com.blotty.core.commons.impexp;

import java.util.List;

import com.blotty.core.DataModel;

public record ImporterResult(
	DataModel dataModel,
	int totalRecords,
	int failedRecords,
	List<String> errors
) {/**/}
