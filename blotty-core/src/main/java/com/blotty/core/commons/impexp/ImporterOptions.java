/*
 * SPDX-License-Identifier: Apache-2.0
 * Copyright (c) 2026 Francesco Bianchi
 */
package com.blotty.core.commons.impexp;

import java.util.List;

import com.blotty.core.functions.FunctionsRegistry;
import com.blotty.core.types.FieldType;

public class ImporterOptions {

	public static record ColHeader(
		String colName,
		FieldType type,
		boolean key
	) {};
	
	private List<ColHeader> colHeaders;
	private boolean useAutoHeaderGeneration = false;
	private boolean useHeaderDefinition = true;
	private boolean breakOnRecordError = true;
	
	public void addColHeader( ColHeader hdr) {
		this.colHeaders.add(hdr);
	}

	public List<ColHeader> getColHeaders() {
		return colHeaders;
	}

	public boolean isUseHeaderDefinition() {
		return useHeaderDefinition;
	}

	public void setUseHeaderDefinition(boolean useHeaderDefinition) {
		this.useHeaderDefinition = useHeaderDefinition;
	}

	public boolean isUseAutoHeaderGeneration() {
		return useAutoHeaderGeneration;
	}

	public void setUseAutoHeaderGeneration(boolean useAutoHeaderGeneration) {
		this.useAutoHeaderGeneration = useAutoHeaderGeneration;
	}

	public FunctionsRegistry getComputableFuncRegistry() {
		// TODO Auto-generated method stub
		return null;
	}

	public boolean isBreakOnRecordError() {
		return breakOnRecordError;
	}

	public void setBreakOnRecordError(boolean breakOnRecordError) {
		this.breakOnRecordError = breakOnRecordError;
	}	
}
