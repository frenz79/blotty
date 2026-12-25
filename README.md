# Blotty

**Blotty** is a lightweight embedded Java in-memory tabular data engine designed for financial blotters and low-latency workloads: importing, updating, filtering, sorting, and viewing data from static or streaming sources.

Data is stored inside a **DataModel**, whose structure is defined by a **ColumnsModel** schema. A `DataModel` may generate one or more derived **DataModelView** instances through filtering, sorting, and streaming limits.

Views are automatically synchronized with their parent model. Whenever rows are added, updated, or removed, change notifications are propagated to all dependent views.

## Main Features

- Strongly typed columns (`String`, `Short`, `Integer`, `Long`, `Float`, `Double`, `Boolean`, `Date`, `DateTime`, `Epoch`)
- Primary key support with immutable key fields
- Computed columns with declared dependencies, memoization, and execution metrics (`FunctionsRegistry`, `FunctionHandler`, `FunctionExecMetrics`)
- In-memory storage (`InMemoryRowsModel`) with pluggable `AbstractRowsModel` contract
- Incremental view updates (`DataModelView`) with row-level event propagation (`RowEvent`, `RowEventBatch`)
- Column-level change tracking (`RowChange`)
- Explicit NULL comparison semantics (comparisons with `NULL` evaluate to `false` except `IS NULL` / `IS NOT NULL`)
- SQL-inspired query language (`SQLQueryParser`) supporting filtering, `ORDER BY` (with `NULL FIRST` / `NULL LAST`), and `LIMIT`
- AST-based filter model with logical query optimization (`QueryOptimizer`)
- Multi-column sorting (`SorterExpression`)
- Two query planners:
  - `QueryPlannerV1`: single most-selective index selection with residual filtering
  - `QueryPlannerV2`: statistics-aware `preCheck` simplification, multi-index `AND`/`OR` planning (`IntersectionSource` / `UnionSource`), full-scan threshold (`80%`), and cost estimation
- Explainable execution plans (`ExplainNode`)
- Pluggable indexing infrastructure with incremental maintenance:
  - `HashIndex` (`=`, `IN`) with `HashIndexStatistics`
  - `RangeIndex` (`=`, `<`, `<=`, `>`, `>=`, `BETWEEN`) backed by `TreeMap` with `RangeIndexStatistics`
- Built-in incremental column statistics (`ColumnStatistics`)
- CSV import and export with schema metadata headers (`CSVImporter`, `CSVExporter`)
- Minimal dependencies in `blotty-core`

---

# Architecture Overview

The core components are:

```text
DataModel
    |
    +-- RowsModel
    |       |
    |       +-- InMemoryRowsModel
    |
    +-- Indexes
    |       |
    |       +-- HashIndex
    |       +-- RangeIndex
    |
    +-- Query Planner
    |       |
    |       +-- QueryPlannerV1
    |       +-- QueryPlannerV2
    |
    +-- FunctionsRegistry (computed columns)
    |
    +-- Views
            |
            +-- DataModelView
```

Filtering is internally represented as an Abstract Syntax Tree (AST):

```text
                OR
              /    \
           AND      EQ
          /   \       \
        EQ    GT     COUNTRY='FR'
```

Before physical planning, `QueryOptimizer` can perform logical AST rewrites (such as double-`NOT` elimination, De Morgan's laws, constant-on-left normalization, `AND` contradiction/duplicate-equality detection, and `OR` equality-to-`IN` simplification).

During physical planning, `QueryPlannerV2` uses column statistics (`preCheck`), index cardinality estimates, and operator cost estimates (`estimatedCost()`) to build a `QuerySource` execution tree.

---

# Creating a DataModel

## Define the schema (`ColumnsModel`)

```java
ColumnsModel columns = ColumnsModel.newBuilder()
    .add(
        Column.newBuilder("ID", true)
            .type(FieldType.STRING_TYPE))
    .add(
        Column.newBuilder("NAME")
            .type(FieldType.STRING_TYPE))
    .add(
        Column.newBuilder("COUNTRY")
            .type(FieldType.STRING_TYPE)
            .enableStats())
    .add(
        Column.newBuilder("EMPLOYEES")
            .type(FieldType.INTEGER_TYPE)
            .enableStats())
    .build();
```

The schema defines:

- Column names
- Column types
- The primary key column (exactly one)

Additional column attributes allow enabling incremental statistics (`enableStats()`), caching (`cacheable(boolean)`), and runtime computed values (`computable(FunctionHandler)`).

## Column Types

| `FieldType` | Representation & Supported Operators |
|-------------|--------------------------------------|
| `STRING_TYPE` | Internally stored as UTF-8 `byte[]`. Supports `=`, `!=`, `LIKE`, `NOT LIKE`, `IN`, `NOT IN`, `BETWEEN`, `NOT BETWEEN`, `IS NULL`, `IS NOT NULL`. |
| `SHORT_TYPE`, `INTEGER_TYPE`, `LONG_TYPE` | Signed integer types. Support `=`, `!=`, `>`, `<`, `>=`, `<=`, `IN`, `NOT IN`, `BETWEEN`, `NOT BETWEEN`, `IS NULL`, `IS NOT NULL`. |
| `FLOAT_TYPE`, `DOUBLE_TYPE`, `BOOLEAN_TYPE` | Floating-point and boolean numeric types. Support `=`, `!=`, `>`, `<`, `>=`, `<=`, `IN`, `NOT IN`, `BETWEEN`, `NOT BETWEEN`, `IS NULL`, `IS NOT NULL`. |
| `DATE_TYPE` | Packed 32-bit `int`: 12-bit year, 4-bit month, 5-bit day. |
| `DATE_TIME_TYPE` | Packed 64-bit `long`: 12-bit year, 4-bit month, 5-bit day, 5-bit hour, 6-bit minute, 6-bit second, 10-bit millis. |
| `EPOCH_TYPE` | Java epoch in milliseconds (`long`). |

## NULL Semantics

Comparisons involving `NULL` always evaluate to `false` (for `=`, `!=`, `<`, `<=`, `>`, `>=`, `LIKE`, `NOT LIKE`, `BETWEEN`, `NOT BETWEEN`, `IN`, `NOT IN`). Only `IS NULL` and `IS NOT NULL` match or distinguish `NULL` values.

In SQL queries, `SQLQueryParser` rejects `= NULL` / `!= NULL` and requires `IS NULL` / `IS NOT NULL`.

## Computable Columns

Computed columns derive their value from other columns in the same row using `FunctionHandler`:

```java
FunctionHandler midPriceHandler = FunctionHandler.newBuilder(
    "MID_PRICE_FUNC",
    new ComputeFunc<IGenericField<?>>() {
        @Override
        public IGenericField<?> compute(Row row, ColumnsModel colsModel) {
            IGenericField<?> bid = row.getField(colsModel.getColumn("BID_PRICE"));
            IGenericField<?> ask = row.getField(colsModel.getColumn("ASK_PRICE"));
            return DoubleField.of(
                bid.asBigDecimal()
                   .add(ask.asBigDecimal())
                   .divide(BigDecimal.valueOf(2))
                   .doubleValue()
            );
        }
    })
    .dependsOn("BID_PRICE", "ASK_PRICE")
    .memoizable(true)
    .recomputeOnRowChange(false) // or .recomputeAlways()
    .build();

Column midPriceCol = Column.newBuilder("MID_PRICE")
    .type(FieldType.DOUBLE_TYPE)
    .computable(midPriceHandler)
    .build();
```

Rules enforced by `ColumnsModel` / `FunctionsRegistry`:

- Computed columns cannot be cacheable, cannot have statistics or indexes, and cannot depend on other computed columns.
- When `recomputeOnRowChange(false)` is used with `trackChanges = true`, a value is recomputed only when one of its declared dependencies changes.
- Execution counts and metrics are exposed via `col.getComputeFunction().getExecMetrics()`.

---

## Create a DataModel

```java
ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor();
DataModel model = new DataModel(
    new InMemoryRowsModel(columns),
    new QueryPlannerV2(),
    scheduler
);
```

`InMemoryRowsModel` is the built-in row storage implementation; other storage backends can implement `AbstractRowsModel`.

---

## Add, Update, and Delete Rows

```java
Row row = Row.newBuilder(columns)
    .set("ID", "ORG001")
    .set("NAME", "Acme Ltd")
    .set("COUNTRY", "Italy")
    .set("EMPLOYEES", "5000")
    .build();

model.addRow(row);
```

Multiple rows can be inserted in a single batch call:

```java
model.addRows(row1, row2, row3);
```

Rows can be updated with or without column-level change tracking (`trackChanges`), and deleted:

```java
RowChange changes = model.updRow(updatedRow, true);
model.delRow(storedRow);
```

> When indexes are attached to a `DataModel`, `updRow` requires `trackChanges = true` so indexes can be maintained incrementally.

---

# Filtering Data

## Programmatic API

Filters are represented internally as an AST and can be built directly or with `FilterExpression.newBuilder()`:

```java
FilterExpression filter =
    new FilterExpression(
        new AndCondition(
            BinaryCondition.Equal(
                Operand.of(columns.getColumn("COUNTRY")),
                Operand.of("Italy")
            ),
            BinaryCondition.GreaterThanEqual(
                Operand.of(columns.getColumn("EMPLOYEES")),
                Operand.of(5000)
            )
        )
    );
```

Example with nested logical operators:

```java
FilterExpression filter = FilterExpression.newBuilder()
    .begin(BinaryCondition.Equal(Operand.of(columns.getColumn("COUNTRY")), Operand.of("Italy")))
    .or(new AndCondition(
        BinaryCondition.Equal(Operand.of(columns.getColumn("COUNTRY")), Operand.of("France")),
        BinaryCondition.GreaterThan(Operand.of(columns.getColumn("EMPLOYEES")), Operand.of(5000))
    ))
    .build();
```

Collection, range, pattern, and null conditions:

```java
BinaryCondition.Like(Operand.of(columns.getColumn("NAME")), Operand.of("Ac%"));
BinaryCondition.NotLike(Operand.of(columns.getColumn("NAME")), Operand.of("%Ltd"));
CollectionCondition.In(Operand.of(columns.getColumn("COUNTRY")), Operand.of("Italy"), Operand.of("France"));
CollectionCondition.NotIn(Operand.of(columns.getColumn("COUNTRY")), Operand.of("Spain"));
TernaryCondition.Between(Operand.of(columns.getColumn("EMPLOYEES")), Operand.of(100), Operand.of(5000));
TernaryCondition.NotBetween(Operand.of(columns.getColumn("EMPLOYEES")), Operand.of(100), Operand.of(5000));
new UnaryCondition(Operand.of(columns.getColumn("COUNTRY")), IsNull.build());
new UnaryCondition(Operand.of(columns.getColumn("COUNTRY")), IsNotNull.build());
```

---

## SQL-like Syntax

`SQLQueryParser` converts textual queries (filter, optional `ORDER BY`, optional `LIMIT`) into a `QueryDefinition`:

```java
QueryDefinition query =
    new SQLQueryParser().parse(
        columns,
        "\"COUNTRY\" = 'Italy' "
      + "AND \"EMPLOYEES\" >= 5000 "
      + "ORDER BY \"EMPLOYEES\" DESC NULL LAST, \"NAME\" ASC NULL LAST "
      + "LIMIT 50"
    );
```

### Supported Filter Operators

```sql
=
!=
>
>=
<
<=
LIKE
IN
NOT IN
BETWEEN
NOT BETWEEN
IS NULL
IS NOT NULL
```

Examples:

```sql
"COUNTRY" IN ('Italy', 'France', 'Germany')
"COUNTRY" NOT IN ('Spain', 'Portugal')
"EMPLOYEES" BETWEEN 100 AND 5000
"EMPLOYEES" NOT BETWEEN 100 AND 5000
```

### Supported Logical Operators & Precedence

```sql
NOT > AND > OR
```

Parentheses are supported for explicit grouping:

```sql
("COUNTRY" = 'Italy' OR "COUNTRY" = 'France')
AND "EMPLOYEES" > 5000
```

### `ORDER BY` and `LIMIT`

- Multi-column sorting with optional `ASC` / `DESC` and `NULL FIRST` / `NULL LAST` (defaults: `ASC`, `NULL LAST`).
- `LIMIT <n>` (`n > 0`) caps rows returned during `view.stream(...)`.

### Additional Expressions

- Column-to-column comparisons: `"FROM_QTY" < "TO_QTY"`
- Numeric literals: `"AGE" > 18`, `"PRICE" >= 123.45`, `"DELTA" > -10`
- Boolean literals: `"ACTIVE" = true`, `"ACTIVE" != false`
- NULL checks: `"COUNTRY" IS NULL`, `"COUNTRY" IS NOT NULL`

---

# Creating Views

A filtered, sorted, and optionally limited view can be created from any `DataModel`:

```java
DataModelView view =
    model.createView(
        "ItalianOrganizations",
        query
    );
```

- Views contain only rows matching the associated filter.
- Changes in the parent model (`ADD`, `UPD`, `DEL`) are automatically propagated to dependent views.
- Call `view.stream(...)` to iterate respecting `LIMIT`, or `view.close()` to unregister the view's listener and release resources.

---

# Sorting

Sort expressions can be built programmatically with `SorterExpression.newBuilder(columns)`:

```java
SorterConditionChain sorter =
    SorterExpression.newBuilder(columns)
        .DescNullLast("EMPLOYEES")
        .AscNullLast("NAME")
        .build();

view.sort(sorter);
```

### Supported Sorting Modes

- `AscNullFirst`
- `AscNullLast`
- `DescNullFirst`
- `DescNullLast`

---

# Query Planning & Execution

Blotty provides two pluggable query planners:

- **`QueryPlannerV1`**: picks the single most-selective supporting index across `AND` branches and evaluates remaining conditions as a residual filter.
- **`QueryPlannerV2`**: builds a full `QuerySource` execution tree supporting `AND`/`OR` intersections and unions, statistics-based `preCheck` short-circuiting, index selection, a full-scan selectivity threshold (`0.80`), and operator cost estimation (`estimatedCost()`).

### Planning Pipeline

```text
Filter Expression
        |
        v
       AST
        |
        v
  QueryOptimizer (optional logical rewrites)
        |
        v
   QueryPlanner (V1 / V2)
        |
        v
  QuerySource Tree
        |
        v
    Execution
```

### Available Query Sources

| Source | `EXPLAIN` Op | Description |
|--------|--------------|-------------|
| `FullSource` | `ALL_ROWS` | Predicate is always true. All rows are returned without filtering. |
| `EmptySource` | `EMPTY` | Predicate is impossible. No rows are returned. |
| `FullScanSource` | `FULLSCAN` | Full scan of the underlying dataset with condition evaluation. |
| `PartialSource` | `PARTIAL` | Full scan carrying a statistics-derived cardinality estimate. |
| `IndexSource` | `INDEX` | Streams candidate rows from a `HashIndex` or `RangeIndex`. |
| `IntersectionSource` | `INTERSECTION` | Logical `AND` between two sources (streams through a filterable side or intersects via `HashSet`). |
| `UnionSource` | `UNION` | Logical `OR` between two sources (deduplicated via `HashSet`). |

### Cost Estimation & `EXPLAIN`

Each `QuerySource` exposes:

- `estimatedCardinality()` — estimated output row count
- `estimatedCost()` — rough cost derived from `DEFAULT_SCAN_COST`, `DEFAULT_PREDICATE_COST`, `DEFAULT_OUT_COST`, and `DEFAULT_INDEX_LOOKUP_COST`
- `explain()` — returns an `ExplainNode(operation, details, estimatedRows, children)` describing the plan tree

Example execution plan for `"COUNTRY" = 'Italy' AND "EMPLOYEES" >= 5000`:

```text
INTERSECTION
├── INDEX    (index=HASH_INDEX, condition=COUNTRY = 'Italy')
└── INDEX    (index=RANGE_INDEX, condition=EMPLOYEES >= 5000)
```

If no index is defined on `EMPLOYEES`, the second branch falls back to `PARTIAL` (when statistics are enabled) or `FULLSCAN` and is evaluated only on the candidate rows emitted by the `COUNTRY` index.

### Predicate Simplification & Logical Optimization

`QueryPlannerV2` uses operator `preCheck` hooks against `ColumnStatistics` to short-circuit:

- `A AND FALSE` → `EmptySource`
- `A OR FALSE` → `A`
- `A AND TRUE` → `A`
- `A OR TRUE` → `FullSource`
- Out-of-range predicates (e.g. `PRICE > 10000` when `MAX = 500`) → `EmptySource`
- `BETWEEN` with inverted bounds (`high < low`) → `EmptySource`

When multiple indexes support the same predicate, the planner picks the one with the lowest `estimatedCardinality(condition)`. If estimated rows reach or exceed `80%` of the table (`FULLSCAN_THRESHOLD`), it falls back to `FullScanSource`.

---

# Indexes

Blotty supports pluggable indexing strategies that are built automatically when added (including on pre-populated models) and maintained incrementally on insert, update, and delete.

| Index | Backing Structure | Supported Operators | Index Statistics |
|-------|-------------------|---------------------|------------------|
| `HashIndex` | `HashMap<IGenericField<?>, Map<Object, Row>>` | `=`, `IN` | `HashIndexStatistics` (`getDistinctValues()`) |
| `RangeIndex` | `TreeMap<IGenericField<?>, List<Row>>` (skips `NULL` keys) | `=`, `<`, `<=`, `>`, `>=`, `BETWEEN` | `RangeIndexStatistics` (`minValue`, `maxValue`) |

Example:

```java
model.addIndex(new HashIndex(columns.getColumn("COUNTRY")));
model.addIndex(new RangeIndex(columns.getColumn("EMPLOYEES")));
```

Accessing index statistics:

```java
long distinctValues = hashIndex.getStatistics().getDistinctValues();
```

---

# Column Statistics

Enable incremental statistics per column using `.enableStats()` when building the schema:

| Metric | Usage |
|--------|-------|
| `TotalValues` / `NullValues` / `NotNullValues` | Exact row and NULL counts |
| `MinValue` / `MaxValue` | Tracked non-NULL bounds (marked dirty if all boundary rows are deleted) |
| `MinFrequency` / `MaxFrequency` | Frequency of minimum and maximum values |
| `BucketOccupancy` | Fraction of populated hash distribution buckets |
| `Distinctness` | Approximate distinctness from a 512-bit hash footprint |
| `DominanceRatio` | Share of rows held by the most populated bucket |
| `UniformityScore` | Measures how evenly values are distributed across buckets |
| `CompressionPotential` | `1.0 - getDistinctness()` |
| `IndexAffinity` | `getDistinctness() * getBucketOccupancy()` |
| `Sparsity` | `1.0 - getNotNullRatio()` |
| `PlannerScore` | Combined score based on non-NULL ratio, distinctness, and uniformity |
| `NullRatio` / `NotNullRatio` | Fraction of NULL / non-NULL values |

Statistics are updated incrementally on inserts, updates, and deletes.

---

# Incremental Updates & Events

Rows are mutable (except for the primary key) and support column-level change tracking via `Row.RowChange`.

During an update with `trackChanges = true`, Blotty records:

- Modified column IDs (`BitSet modifiedCols`)
- Previous values (`List<IGenericField<?>> oldValues`)

Data models emit row-level events to registered listeners (`IListener<AbstractRowEvent>`):

- `RowEvent` — actions `ADD`, `UPD` (carrying `RowChange`), `DEL`
- `RowEventBatch` — batch event container for bulk operations

These events drive incremental maintenance of indexes, views, computed columns, and UI components.

---

# CSV Import & Export

`CSVExporter` and `CSVImporter` implement the `Exporter` / `Importer` interfaces and support exporting/restoring schema metadata comments alongside CSV rows.

```java
ExporterOptions exportOpts = new ExporterOptions();
exportOpts.setIncludeHeader(true);
exportOpts.setIncludeHeaderDefinition(true);

ExporterResult exportResult = new CSVExporter().exportModel(
    Path.of("output.csv"),
    model,
    exportOpts
);

ImporterOptions importOpts = new ImporterOptions();
importOpts.setUseHeaderDefinition(true);

ImporterResult importResult = new CSVImporter().importModel(
    Path.of("output.csv"),
    importOpts,
    scheduler
);
```

*(JSON import/export classes `JsonImporter` and `JsonExporter` exist as stubs and are not yet implemented.)*

---

# Debugging

Any model or view can be dumped as a formatted ASCII table:

```java
System.out.println(model.dumpToString());
```

Example output:

```text
Model name:EuropeanOrganizations

|ID    |NAME      |COUNTRY |EMPLOYEES|
--------------------------------------
|ORG01 |Acme Ltd  |Italy   |5000     |
|ORG02 |Beta Spa  |France  |7500     |
```

---

# Swing Demo

The `blotty-examples` module includes a Swing-based CSV explorer showcasing:

- CSV loading
- Filtering
- Sorting
- Live view updates

![CSVExplorer](https://github.com/user-attachments/assets/905f0184-00fc-41b5-ad80-f83e2bf22fc7)

---

# Roadmap

Planned improvements include:

- Compound indexes
- JSON explain plan formatter (`ExplainPlanJsonFormatter`)
- Complete JSON import/export (`JsonImporter`, `JsonExporter`)
- Additional export formats (XML, SQL, Excel)
- Additional storage implementations (e.g. completing `LOBRowsModel` for larger datasets)
- Calibrated cost-based optimization and join ordering
- Advanced selectivity estimation (histograms / multi-column statistics)
- SQL `NOT LIKE` parsing support

---

# License

Copyright (c) 2026 Francesco Bianchi

Licensed under the Apache License, Version 2.0.

See the `LICENSE` file for details.
