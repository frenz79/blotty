/*
 * Copyright 2026 Francesco Bianchi
 *
 * Licensed under the Apache License, Version 2.0.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package com.blotty.core.parsers;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import com.blotty.core.columns.Column;
import com.blotty.core.columns.ColumnsModel;
import com.blotty.core.commons.exceptions.FilterExpressionException;
import com.blotty.core.commons.exceptions.RowsTypeException;
import com.blotty.core.modifiers.filters.FilterExpression;
import com.blotty.core.modifiers.filters.conditions.AndCondition;
import com.blotty.core.modifiers.filters.conditions.IFilterCondition;
import com.blotty.core.modifiers.filters.conditions.NotCondition;
import com.blotty.core.modifiers.filters.conditions.Operand;
import com.blotty.core.modifiers.filters.conditions.OrCondition;
import com.blotty.core.modifiers.filters.conditions.binary.BinaryCondition;
import com.blotty.core.modifiers.filters.conditions.binary.IBinaryOperator;
import com.blotty.core.modifiers.filters.conditions.binary.operators.Equal;
import com.blotty.core.modifiers.filters.conditions.binary.operators.GreaterThan;
import com.blotty.core.modifiers.filters.conditions.binary.operators.GreaterThanEqual;
import com.blotty.core.modifiers.filters.conditions.binary.operators.LesserThan;
import com.blotty.core.modifiers.filters.conditions.binary.operators.LesserThanEqual;
import com.blotty.core.modifiers.filters.conditions.binary.operators.Like;
import com.blotty.core.modifiers.filters.conditions.binary.operators.NotEqual;
import com.blotty.core.modifiers.filters.conditions.collection.CollectionCondition;
import com.blotty.core.modifiers.filters.conditions.collection.operators.In;
import com.blotty.core.modifiers.filters.conditions.collection.operators.NotIn;
import com.blotty.core.modifiers.filters.conditions.ternary.TernaryCondition;
import com.blotty.core.modifiers.filters.conditions.unary.UnaryCondition;
import com.blotty.core.modifiers.filters.conditions.unary.operators.IsNotNull;
import com.blotty.core.modifiers.filters.conditions.unary.operators.IsNull;
import com.blotty.core.modifiers.sorters.SorterConditionChain;
import com.blotty.core.modifiers.sorters.SorterExpression;
import com.blotty.core.query.QueryDefinition;

/**
 * SQL-inspired filter parser used by Blotty.
 *
 * The parser converts a textual filter expression into an Abstract
 * Syntax Tree (AST) composed of:
 *
 * - BinaryCondition
 * - UnaryCondition
 * - AndCondition
 * - OrCondition
 * - NotCondition
 *
 * Example:
 *
 *      "STATUS" = 'OPEN'
 *      AND
 *      "QTY" > 100
 *
 * becomes:
 *
 *              AND
 *             /   \
 *            EQ    GT
 *
 * The parser is implemented as a simple recursive-descent parser with
 * operator precedence handled by the grammar hierarchy:
 *
 *      NOT > AND > OR
 *
 * Parenthesized expressions are fully supported.
 */
public class SQLQueryParser {

	private static final int MAX_IN_ARGUMENTS = 1024;
	
	private ColumnsModel columns;
	private List<Token> tokens;
	private int pos;

	/**
	 * Entry point.
	 *
	 * Parsing is performed in two phases:
	 *
	 * 1. Tokenization
	 *      String -> List<Token>
	 *
	 * 2. AST construction
	 *      List<Token> -> IFilterCondition tree
	 *
	 * After parsing, the root node is wrapped inside a FilterExpression
	 * and stored inside a QueryDefinition.
	 */
	public synchronized QueryDefinition parse(ColumnsModel columns, String query ) throws FilterExpressionException, RowsTypeException {
		this.columns = columns;
		this.tokens = tokenize(SQLQueryValidator.validateQuery(query));
		this.pos = 0;
		IFilterCondition root = parseOr();
		
		SorterConditionChain sorter = null;
		int limit = Integer.MAX_VALUE;
		
		if (match(TokenType.ORDER_BY)) {
			sorter = parserOrderBy();
		}
		if (match(TokenType.LIMIT)) {
			limit = parseLimit();
		}
		
		expect(TokenType.EOF);
		return new QueryDefinition( new FilterExpression(root), sorter, limit );
	}

	//------------------------------------------------------------
	// Grammar
	//
	// The grammar is intentionally organized to enforce operator
	// precedence.
	//
	//      NOT  (highest)
	//      AND
	//      OR   (lowest)
	//
	// Example:
	//
	//      A OR B AND C
	//
	// is parsed as:
	//
	//      A OR (B AND C)
	//
	// and not:
	//
	//      (A OR B) AND C
	//
	// Parentheses can always be used to explicitly override
	// precedence.
	//
	// Example:
	//
	//      (A OR B) AND C
	//------------------------------------------------------------

	private SorterConditionChain parserOrderBy() throws FilterExpressionException {
		SorterExpression.Builder bld = SorterExpression.newBuilder(columns);
		do {
			Token token = expect(TokenType.COLUMN);
			String colName = token.value();
			// Validation -> throws IllegalArgumentException if column doesn't exist
			getColumn(colName);
			// Defaults
			boolean asc = true;
			boolean nullFirst = false;
			
			if (match(TokenType.ASC)) {
				asc = true;
			} else if (match(TokenType.DESC)) {
				asc = false;
			}

			if (match(TokenType.NULL_FIRST)) {
				nullFirst = true;
			} else if (match(TokenType.NULL_LAST)) {
				nullFirst = false;
			}
			
			if (asc) {
				if (nullFirst) {
					bld.AscNullFirst(colName);
				} else {
					bld.AscNullLast(colName);
				}
			} else {
				if (nullFirst) {
					bld.DescNullFirst(colName);
				} else {
					bld.DescNullLast(colName);
				}
			}
		} while(match(TokenType.COMMA));
		return bld.build();
	}

	private int parseLimit() throws FilterExpressionException {
		Token token = expect(TokenType.LITERAL);
		try {
			int limit = Integer.parseInt(token.value());
			if (limit <=0 ) {
				throw error("Invalid LIMIT value, must be > 0");
			}
			return limit;
		} catch (Exception ex) {
			throw error("Invalid LIMIT value:"+token.value());
		}
	}

	/**
	 * Parses OR expressions.
	 *
	 * OR is the lowest precedence operator of the language,
	 * therefore it is the top-level rule of the grammar.
	 *
	 * Example:
	 *
	 *      A OR B OR C
	 *
	 * generates:
	 *
	 *             OR
	 *            /  \
	 *          OR    C
	 *         /  \
	 *        A    B
	 */
	private IFilterCondition parseOr() throws FilterExpressionException, RowsTypeException {
		IFilterCondition left = parseAnd();
		while (match(TokenType.OR)) {
			left = new OrCondition( left, parseAnd());
		}
		return left;
	}

	/**
	 * Parses AND expressions.
	 *
	 * AND has higher precedence than OR.
	 *
	 * Example:
	 *
	 *      A AND B OR C
	 *
	 * becomes:
	 *
	 *          OR
	 *         /  \
	 *       AND   C
	 *       / \
	 *      A   B
	 */
	private IFilterCondition parseAnd() throws FilterExpressionException, RowsTypeException {
		IFilterCondition left = parseNot();
		while (match(TokenType.AND)) {
			left = new AndCondition( left, parseNot());
		}
		return left;
	}

	/**
	 * Parses unary NOT expressions.
	 *
	 * NOT is right-associative and has the highest precedence
	 * among logical operators.
	 *
	 * Example:
	 *
	 *      NOT A
	 *
	 * becomes:
	 *
	 *          NOT
	 *           |
	 *           A
	 *
	 * Example:
	 *
	 *      NOT NOT A
	 *
	 * becomes:
	 *
	 *          NOT
	 *           |
	 *          NOT
	 *           |
	 *           A
	 */
	private IFilterCondition parseNot() throws FilterExpressionException, RowsTypeException {
		if (match(TokenType.NOT)) {        
			if (peek().type() == TokenType.EOF) {
				throw error("Expected expression after NOT");
			}        
			return new NotCondition(parseNot());
		}
		return parsePrimary();
	}

	/**
	 * Parses the smallest evaluable unit.
	 *
	 * A primary expression can be:
	 *
	 * - a parenthesized sub-expression
	 * - a leaf condition
	 *
	 * Parentheses cause a recursive descent back into the OR
	 * rule, effectively creating a nested AST subtree.
	 */
	private IFilterCondition parsePrimary() throws FilterExpressionException, RowsTypeException {
		if (match(TokenType.LPAREN)) {
			IFilterCondition expr = parseOr();
			expect(TokenType.RPAREN);
			return expr;
		}
		return parseCondition();
	}

	/**
	 * Parses a filter leaf node.
	 *
	 * Supported forms:
	 *
	 *      "COL" = 'value'
	 *      "COL" > 10
	 *      "COL" LIKE 'ABC'
	 *      "COL" IS NULL
	 *      "COL" IS NOT NULL
	 *      "COL1" = "COL2"
	 *
	 * Column-to-column comparisons are resolved during execution,
	 * not during parsing.
	 */
	private IFilterCondition parseCondition() throws FilterExpressionException, RowsTypeException {
		Token leftToken = expect(TokenType.COLUMN);
		Column leftColumn = getColumn(leftToken.value());
		if (match(TokenType.IS_NULL)) {
			return new UnaryCondition(Operand.of(leftColumn),new IsNull());
		}
		if (match(TokenType.IS_NOT_NULL)) {
			return new UnaryCondition(Operand.of(leftColumn),new IsNotNull());
		}
		if (match(TokenType.BETWEEN)) {
			Operand low = parseOperand(leftColumn);
			expect(TokenType.AND);
			Operand high = parseOperand(leftColumn);			
			return TernaryCondition.Between(Operand.of(leftColumn), low, high);
		}
		if (match(TokenType.NOT_BETWEEN)) {
			Operand low = parseOperand(leftColumn);
			expect(TokenType.AND);
			Operand high = parseOperand(leftColumn);			
			return TernaryCondition.NotBetween(Operand.of(leftColumn), low, high);
		}
		
		boolean isIn = match(TokenType.IN);
		boolean isNotIn = !isIn && match(TokenType.NOT_IN);
		
		if ( isIn || isNotIn) {
			List<Operand> operands = parseOperandList(leftColumn);
			return new CollectionCondition(Operand.of(leftColumn), isIn?In.build():NotIn.build(), operands);
		}

		Token operatorToken = expectOperator();
		Token rightToken = consume();

		if (rightToken.type() != TokenType.COLUMN && rightToken.type() != TokenType.LITERAL) {
			throw error("Expected COLUMN or LITERAL but found " + rightToken.type());
		}

		Operand left = Operand.of(leftColumn);
		Operand right;

		switch (rightToken.type()) {
		case COLUMN:
			right = Operand.of(getColumn(rightToken.value()));
			break;            
		case LITERAL:            
			if ("NULL".equalsIgnoreCase(rightToken.value())) {
				throw error("Use IS NULL or IS NOT NULL instead of "
								+ operatorToken.value()
								+ " NULL");
			}            
			right = Operand.of(rightToken.value(), leftColumn);            
			break;        
		default:
			throw error("Expected COLUMN or LITERAL, found "+ rightToken.type());
		}      
		return new BinaryCondition(
				left,
				toOperator(operatorToken),
				right);
	}
	
	private List<Operand> parseOperandList(Column refCol) throws FilterExpressionException, RowsTypeException {
		expect(TokenType.LPAREN);
		List<Operand> ret = new ArrayList<>();
		
		if (match(TokenType.RPAREN)) {
			throw error("At least one operand required");
		}
		ret.add(parseOperand(refCol));
		while (match(TokenType.COMMA)) {
			ret.add(parseOperand(refCol));
			if(ret.size()>MAX_IN_ARGUMENTS)
				throw new IllegalArgumentException(
					"Too many arguments for IN operator. Max supported is:%d".formatted(MAX_IN_ARGUMENTS));
		}
		expect(TokenType.RPAREN);
		return ret;
	}

	private Operand parseOperand( Column refCol ) throws FilterExpressionException, RowsTypeException {
		Token token = consume();
		
		switch (token.type()) {
		case COLUMN:
			return Operand.of(getColumn(token.value()));
		case LITERAL:            
			return Operand.of(token.value(), refCol);       
		default:
			throw error("Expected COLUMN or LITERAL, found "+ token.type());
		}
	}

	/**
	 * Validates that the current token is a supported
	 * binary comparison operator.
	 *
	 * Unary operators (IS NULL / IS NOT NULL) are handled
	 * separately inside parseCondition().
	 */
	private Token expectOperator() throws FilterExpressionException {
		Token token = consume();   
		switch (token.type()) {
		case EQ:
		case NE:
		case GT:
		case GTE:
		case LT:
		case LTE:
		case LIKE:
			return token;    
		default:
			throw error("Expected operator but found "+ token.type());
		}
	}

	//------------------------------------------------------------
	// Tokenizer
	//------------------------------------------------------------
	/**
	 * Converts the input query string into a flat token stream.
	 *
	 * The tokenizer performs no semantic validation and does not
	 * build any AST structures.
	 *
	 * Example:
	 *
	 *      "AGE" >= 18 AND "ACTIVE" = true
	 *
	 * becomes:
	 *
	 *      COLUMN(AGE)
	 *      GTE
	 *      LITERAL(18)
	 *      AND
	 *      COLUMN(ACTIVE)
	 *      EQ
	 *      LITERAL(true)
	 *
	 * Parsing and operator precedence are handled later by
	 * the recursive-descent parser.
	 */
	private List<Token> tokenize(String query) throws FilterExpressionException {
		List<Token> result = new ArrayList<>();
		int i = 0;
		while (i < query.length()) {
			char c = query.charAt(i);

			// whitespace
			if (Character.isWhitespace(c)) {
				i++;
				continue;
			}
			// (
			if (c == '(') {
				result.add(new Token(TokenType.LPAREN,"("));
				i++;
				continue;
			}
			// )
			if (c == ')') {
				result.add(	new Token(TokenType.RPAREN,")"));
				i++;
				continue;
			}
			if (c == ',') {
				result.add(	new Token(TokenType.COMMA,","));
				i++;
				continue;
			}
			// "COLUMN"
			if (c == '"') {
				int end = query.indexOf('"', i + 1);
				if (end < 0) {
					throw new FilterExpressionException(
							"Missing closing double quote");
				}
				result.add(	new Token(TokenType.COLUMN, query.substring(i + 1, end)));
				i = end + 1;
				continue;
			}
			// 'STRING LITERAL'
			if (c == '\'') {
				int end = query.indexOf('\'', i + 1);

				if (end < 0) {
					throw new FilterExpressionException(
							"Missing closing single quote");
				}
				result.add(	new Token(TokenType.LITERAL, query.substring(i + 1, end)));
				i = end + 1;
				continue;
			}
			// numeric literals
			if (Character.isDigit(c) ||	(c == '-' && i + 1 < query.length()	&& Character.isDigit(query.charAt(i+1)))) {
				int start = i;
				boolean dotFound = false;
				i++;

				while (i < query.length()) {
					char n = query.charAt(i);
					if (Character.isDigit(n)) {
						i++;
						continue;
					}
					if (n == '.') {
						if (dotFound) {
							break;
						}
						dotFound = true;
						i++;
						continue;
					}
					break;
				}
				result.add(	new Token(TokenType.LITERAL,query.substring(start, i)));
				continue;
			}

			// keywords
			String rem = query.substring(i);
			String upper = rem.toUpperCase(Locale.ROOT);

			if (startsWithKeyword(upper, "IS NOT NULL")){
				result.add(	new Token(TokenType.IS_NOT_NULL,"IS NOT NULL"));
				i += "IS NOT NULL".length();
				continue;
			}
			if (startsWithKeyword(upper, "IS NULL")){
				result.add(new Token(TokenType.IS_NULL,"IS NULL"));
				i += "IS NULL".length();
				continue;
			}
			if (startsWithKeyword(upper, "LIKE")){
				result.add(	new Token(TokenType.LIKE,"LIKE"));
				i += "LIKE".length();
				continue;
			}
			if (startsWithKeyword(upper, "BETWEEN")){    
				result.add(new Token(TokenType.BETWEEN,	"BETWEEN"));
				i += "BETWEEN".length();
				continue;
			}
			if (startsWithKeyword(upper, "NOT BETWEEN")){    
				result.add(new Token(TokenType.NOT_BETWEEN,	"NOT BETWEEN"));
				i += "NOT BETWEEN".length();
				continue;
			}
			if (startsWithKeyword(upper, "NOT IN")){    
				result.add(new Token(TokenType.NOT_IN,	"NOT IN"));
				i += "NOT IN".length();
				continue;
			}
			if (startsWithKeyword(upper, "IN")){    
				result.add(new Token(TokenType.IN,	"IN"));
				i += "IN".length();
				continue;
			}
			if (startsWithKeyword(upper, "AND")){
				result.add(	new Token(TokenType.AND,"AND"));
				i += "AND".length();
				continue;
			}
			if (startsWithKeyword(upper, "OR")){    
				result.add(new Token(TokenType.OR,"OR"));
				i += "OR".length();
				continue;
			}
			if (startsWithKeyword(upper, "NOT")){ 
				result.add(	new Token(TokenType.NOT,"NOT"));
				i += "NOT".length();
				continue;
			}
			if (startsWithKeyword(upper, "ORDER BY")){ 
				result.add(	new Token(TokenType.ORDER_BY,"ORDER BY"));
				i += "ORDER BY".length();
				continue;
			}
			if (startsWithKeyword(upper, "ASC")){ 
				result.add(	new Token(TokenType.ASC,"ASC"));
				i += "ASC".length();
				continue;
			}
			if (startsWithKeyword(upper, "DESC")){ 
				result.add(	new Token(TokenType.DESC,"DESC"));
				i += "DESC".length();
				continue;
			}
			if (startsWithKeyword(upper, "NULL FIRST")){ 
				result.add(	new Token(TokenType.NULL_FIRST,"NULL FIRST"));
				i += "NULL FIRST".length();
				continue;
			}
			if (startsWithKeyword(upper, "NULL LAST")){ 
				result.add(	new Token(TokenType.NULL_LAST,"NULL LAST"));
				i += "NULL LAST".length();
				continue;
			}
			if (startsWithKeyword(upper, "LIMIT")){ 
				result.add(	new Token(TokenType.LIMIT,"LIMIT"));
				i += "LIMIT".length();
				continue;
			}
			
			if (startsWithKeyword(upper, "TRUE")){
				result.add(	new Token(TokenType.LITERAL,"true"));
				i += "TRUE".length();
				continue;
			}
			if (startsWithKeyword(upper, "FALSE")){    
				result.add(	new Token(TokenType.LITERAL,"false"));
				i += "FALSE".length();
				continue;
			}
			if (startsWithKeyword(upper, "NULL")){    
				result.add(new Token(TokenType.LITERAL,	"NULL"));
				i += "NULL".length();
				continue;
			}

			//--------------------------------------
			// operators
			//--------------------------------------
			if (upper.startsWith(">=")) {
				result.add(	new Token(TokenType.GTE,">="));
				i += 2;
				continue;
			}
			if (upper.startsWith("<=")) {
				result.add(	new Token(TokenType.LTE,"<="));
				i += 2;
				continue;
			}
			if (upper.startsWith("!=")) {
				result.add(	new Token(TokenType.NE,"!="));
				i += 2;
				continue;
			}
			if (upper.startsWith("=")) {
				result.add(	new Token(TokenType.EQ,"="));
				i++;
				continue;
			}
			if (upper.startsWith(">")) {
				result.add(	new Token(TokenType.GT,">"));
				i++;
				continue;
			}

			if (upper.startsWith("<")) {
				result.add(	new Token(TokenType.LT,"<"));
				i++;
				continue;
			}

			throw new FilterExpressionException(
					"Unexpected token near: " + rem);
		}

		result.add(	new Token(TokenType.EOF,""));
		return result;
	}

	/**
	 * Ensures that a keyword is recognized only when
	 * delimited by a token boundary.
	 *
	 * Example:
	 *
	 *      AND      -> valid keyword
	 *      ANDREA   -> not a keyword
	 *
	 * This prevents accidental matches inside identifiers.
	 */
	private static boolean startsWithKeyword( String text, String keyword) {
		if (!text.startsWith(keyword)) {
			return false;
		}    
		if (text.length() == keyword.length()) {
			return true;
		}    
		char next = text.charAt(keyword.length());
		return Character.isWhitespace(next)
				|| next == '('
				|| next == ')';
	}

	//------------------------------------------------------------
	// Utility
	//------------------------------------------------------------

	/**
	 * Maps parser tokens to executable operator objects.
	 *
	 * This is the bridge between the parser layer and the
	 * filter execution engine.
	 */
	private static IBinaryOperator toOperator(Token token) {
		return switch (token.type()) {
		case EQ -> Equal.build();
		case NE -> NotEqual.build();
		case GT -> GreaterThan.build();
		case GTE -> GreaterThanEqual.build();
		case LT -> LesserThan.build();
		case LTE -> LesserThanEqual.build();
		case LIKE -> Like.build();
		default ->
			throw new IllegalArgumentException("Unsupported operator: "+ token.type());
		};
	}

	private Column getColumn(String name) {
		Column c = columns.getColumn(name);
		if (c == null) {
			throw new IllegalArgumentException("Unknown column: " + name);
		}
		return c;
	}

	/**
	 * Consumes the next token only if it matches the expected type.
	 *
	 * Unlike expect(), no exception is thrown when the match fails.
	 */
	private boolean match(TokenType type) {
		if (peek().type() == type) {
			pos++;
			return true;
		}
		return false;
	}

	/**
	 * Consumes the next token and verifies its type.
	 *
	 * A FilterExpressionException is thrown whenever the expected
	 * grammar rule cannot be satisfied.
	 */
	private Token expect(TokenType type) throws FilterExpressionException {
		Token token = consume();   
		if (token.type() != type) {    
			throw error(
					"Parse error. Expected "
							+ type
							+ " but found "
							+ token.type()
							+ " at token position "
							+ (pos - 1));
		}    
		return token;
	}
	/**
	 * Returns the next token without consuming it.
	 */
	private Token peek() {    
		if (pos >= tokens.size()) {
			return new Token(TokenType.EOF, "");
		}    
		return tokens.get(pos);
	}

	private Token consume() throws FilterExpressionException {    
		if (pos >= tokens.size()) {
			throw error("Unexpected end of query");
		}    
		return tokens.get(pos++);
	}

	private FilterExpressionException error( String msg) {
		return new FilterExpressionException(msg);
	}
}
