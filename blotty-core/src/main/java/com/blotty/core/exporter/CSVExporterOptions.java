package com.blotty.core.exporter;

public class CSVExporterOptions {

	private boolean includeHeader = true;
	private boolean includeHeaderDefintion = true;
	
	public boolean isIncludeHeader() {
		return includeHeader;
	}

	public void setIncludeHeader(boolean includeHeader) {
		this.includeHeader = includeHeader;
	}

	public boolean isIncludeHeaderDefintion() {
		return includeHeaderDefintion;
	}

	public void setIncludeHeaderDefintion(boolean includeHeaderDefintion) {
		this.includeHeaderDefintion = includeHeaderDefintion;
	}
	
}
