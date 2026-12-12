package com.blotty.core.parsers;

public class SQLQueryValidator {

	private static final int MAQ_QUERY_LEN_CHARS = 32000;
	private static final int MAQ_QUERY_DEPTH = 8;
	
	/**
	 * Simple syntax validation:
	 *
	 * - ensures query has a limited length
	 * - ensures query has a limited depth
	 * - ensures open/close tags count match
	 * 
	 */
	public static String validateQuery( String query ) {
		if (query==null || query.length()==0 || query.length()>MAQ_QUERY_LEN_CHARS)
			throw new IllegalArgumentException("Invalid query len, expected 1..%s".formatted(String.valueOf(MAQ_QUERY_LEN_CHARS)));
		
		int openCount = count(query, '(' );
		int closeCount = count(query, ')' );
		
		if (openCount>MAQ_QUERY_DEPTH || closeCount>MAQ_QUERY_DEPTH)
			throw new IllegalArgumentException("Invalid query depth, max is:%s".formatted(String.valueOf(MAQ_QUERY_DEPTH)));

		if (openCount!=closeCount)
			throw new IllegalArgumentException("Syntax error, unmatched '(' ')' number");
	
		if (count(query, '"' )%2!=0)
			throw new IllegalArgumentException("Syntax error, '\"' not closed or opened");
		
		if (count(query, '\'' )%2!=0)
			throw new IllegalArgumentException("Syntax error,  '\'' not closed or opened");
		
		return query;
	}
	
	private static final int count( String query, char c ) {
		int counter = 0;
		for ( int i=0; i<query.length(); i++) {
			if (query.charAt(i)=='\\') {
				i++;
				continue;
			}
			if (query.charAt(i)==c) {
				counter++;
			}
		}			
		return counter;
	}
}
