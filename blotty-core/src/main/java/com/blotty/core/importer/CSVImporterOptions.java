package com.blotty.core.importer;

import java.util.List;

import com.blotty.core.types.FieldType;

public class CSVImporterOptions {

	public static record ColHeader(
		String colName,
		FieldType type,
		boolean key
	) {};
	
	private List<ColHeader> colHeaders;
	private boolean useAutoHeaderGeneration = false;
	private boolean useHeaderDefinition = false;
	
	public void addColHeader( ColHeader hdr) {
		this.colHeaders.add(hdr);
	}

	public List<ColHeader> getColHeaders() {
		return colHeaders;
	}	
}
