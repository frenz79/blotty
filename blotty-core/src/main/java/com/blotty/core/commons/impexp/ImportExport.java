/*
 * SPDX-License-Identifier: Apache-2.0
 * Copyright (c) 2026 Francesco Bianchi
 */
package com.blotty.core.commons.impexp;

public interface ImportExport {

	public static final String EXPORT_VERSION = "1.0";
	
	public static final String COMMENT_GENERATED = "GENERATED";
	public static final String COMMENT_VERSION = "VERSION";
	public static final String COMMENT_MODEL = "MODEL";
	public static final String COMMENT_TOTAL_ROWS = "TOTAL_ROWS";
	
	public static final String COL_COMMENT_NAME = "NAME";
	public static final String COL_COMMENT_ID = "ID";
	public static final String COL_COMMENT_TYPE = "TYPE";
	public static final String COL_COMMENT_CACHEABLE = "CACHEABLE";
	public static final String COL_COMMENT_STATS = "STATS";
	public static final String COL_COMMENT_COMPUTABLE = "COMPUTABLE";
	public static final String COL_COMMENT_COMPUTABLE_FUNC = "COMPUTABLE_FUNC";
	public static final String COL_COMMENT_DEPENDS_ON = "DEPENDS_ON";
	public static final String COL_COMMENT_KEY = "KEY";
}
