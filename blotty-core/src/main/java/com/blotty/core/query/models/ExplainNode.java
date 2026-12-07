package com.blotty.core.query.models;

import java.util.List;

public record ExplainNode (
    String operation,
    String details,
    int estimatedRows,
    List<ExplainNode> children) {
}