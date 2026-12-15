# AGENTS.md

## General Rules

- Always respond in English.
- Be concise and actionable.
- Inspect only relevant files before editing.
- Preserve the existing architecture, APIs, and coding style.
- Use Java 17 unless configured otherwise.
- Keep changes minimal and focused.
- Do not modify generated files or Eclipse metadata unnecessarily.
- Do not add dependencies without justification.
- Add or update tests for behavior changes.
- Do not run unit or integration tests unless explicitly requested.
- Run compilation or static checks only when needed.
- Do not refactor unrelated code.
- Ask before changing public APIs, schemas, or build configuration.
- Never expose secrets.

## Project Context

Blotty is an embedded Java in-memory data engine
originating from financial blotter applications.

Primary workloads include:
- Frequent row updates.
- Key-based lookups.
- Filtering and sorting.
- Incremental views.
- Computed columns.

Prioritize correctness, predictable latency,
memory efficiency and maintainability.

Do not introduce database features solely
for SQL completeness.

## Architecture

Respect the existing separation of responsibilities:

- AbstractRowsModel: row storage.
- ColumnsModel: schema definition.
- IGenericField: typed values.
- QueryOptimizer: logical AST transformations.
- QueryPlannerV2: physical execution planning.
- QuerySource: query execution.
- AbstractIndex: indexing.
- FunctionsRegistry: computed function runtime.

Avoid moving responsibilities between layers
without explicit justification.

## Field Invariants

- NULL values must remain distinguishable
  from ordinary values.
- equals() and hashCode() must be consistent.
- Ordering must be deterministic and transitive.
- compareGeneric() must preserve its documented
  NULL and type semantics.
- Numeric conversions must not silently corrupt data.
- Fields used as index keys must remain immutable.

When modifying IGenericField implementations,
consider the impact on HashIndex, RangeIndex,
CollectionCondition and QueryOptimizer.

## Query Optimization

- Every AST rewrite must preserve query semantics.
- Never confuse operator inversion with negation.
- Preserve inclusive and exclusive range boundaries.
- Account for NULL semantics.
- Do not treat estimated selectivity as logical certainty.
- Avoid unnecessary AST allocations and repeated traversals.
- Do not move physical planning logic into QueryOptimizer.

## Indexes

- Index results must be equivalent to full-scan results.
- Handle duplicate values correctly.
- Preserve consistency during insert, update and delete.
- Respect index locking and concurrency contracts.
- Avoid materializing intermediate collections unnecessarily.
- Cardinality estimates must represent rows,
  not distinct index keys.

## Computed Functions

- Respect declared dependencies.
- Preserve function execution strategies.
- Computed columns cannot have indexes or statistics.
- Validate returned field types.
- Do not introduce unbounded scheduling or caching.
- Consider concurrent updates and scheduled execution.

## Performance

- Pay particular attention to hot paths:
  Row updates, index maintenance and filtering.
- Avoid unnecessary allocations in frequently
  executed operations.
- Consider heap usage, GC pressure and lock contention.
- Distinguish theoretical improvements from measured ones.
- Do not claim performance gains without benchmarks.
- Prefer targeted optimizations over architectural rewrites.

## Code Review

- Be critical rather than supportive.
- Identify confirmed bugs before suggesting improvements.
- Distinguish:
  - Confirmed correctness defects.
  - Potential risks.
  - Performance concerns.
  - Optional improvements.
- Explain concrete failure scenarios.
- Avoid speculative criticism.
- Do not recommend abstractions without clear benefits.
- Explicitly acknowledge uncertainty when relevant.

## Validation

- Add or update regression tests for behavior changes.
- Do not execute tests unless explicitly requested.
- Run compilation or static checks only when needed.
- Never claim tests passed unless executed successfully.

## Final Response

Summarize:
1. Files changed.
2. Confirmed issues addressed.
3. Validation performed.
4. Remaining risks or unresolved issues.
