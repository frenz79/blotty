/*
 * SPDX-License-Identifier: Apache-2.0
 * Copyright (c) 2026 Francesco Bianchi
 */
package com.blotty.core.parsers;

public enum TokenType {

    COLUMN,

    LITERAL,

    EQ,
    NE,
    GT,
    GTE,
    LT,
    LTE,
    LIKE,

    IS_NULL,
    IS_NOT_NULL,

    AND,
    OR,
    NOT,
    
    BETWEEN,
    NOT_BETWEEN,
    
    IN,
    NOT_IN,
    
    LPAREN,
    RPAREN,

    COMMA,
    
    ORDER_BY,
    ASC,
    DESC,
    NULL_FIRST,
    NULL_LAST,
    
    LIMIT,
    
    EOF
}
