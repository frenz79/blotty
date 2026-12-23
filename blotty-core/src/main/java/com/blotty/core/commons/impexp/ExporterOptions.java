/*
 * SPDX-License-Identifier: Apache-2.0
 * Copyright (c) 2026 Francesco Bianchi
 */
package com.blotty.core.commons.impexp;

public class ExporterOptions {

	private boolean breakOnRecordError = true;
	private boolean includeHeader = true;
	private boolean includeHeaderDefinition = true;
	
	public boolean isIncludeHeader() {
		return includeHeader;
	}

	public void setIncludeHeader(boolean b) {
		this.includeHeader = b;
	}

	public boolean isIncludeHeaderDefinition() {
		return includeHeaderDefinition;
	}

	public void setIncludeHeaderDefinition(boolean b) {
		this.includeHeaderDefinition = b;
	}

	public boolean isBreakOnRecordError() {
		return breakOnRecordError;
	}

	public void setBreakOnRecordError(boolean breakOnRecordError) {
		this.breakOnRecordError = breakOnRecordError;
	}
	
}
