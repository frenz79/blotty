/*
 * Copyright 2026 Francesco Bianchi
 *
 * Licensed under the Apache License, Version 2.0.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package com.blotty.core.query.models;

import java.util.List;

public record ExplainNode (
    String operation,
    String details,
    int estimatedRows,
    List<ExplainNode> children) {
}