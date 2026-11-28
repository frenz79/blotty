
# Blotty

**Blotty** is a lightweight in-memory tabular data engine designed for importing, filtering, sorting and viewing data from static or streaming sources.

Data is stored inside a **DataModel**, whose structure is defined by a **ColumnsModel** schema. A `DataModel` may generate one or more derived **DataModelView** instances through filtering and sorting operations.

Views are automatically synchronized with their parent model. Whenever rows are added, updated or removed, change notifications are propagated to all dependent views.

## Main Features

- Strongly typed columns (`String`, `Short`, `Integer`, `Long`, `Float`, `Double`, `Boolean`)
- Primary key support
- In-memory storage
- Incremental view updates
- Row-level event propagation
- Column-level change tracking
- SQL-like filtering language
- AST-based filter model
- Multi-column sorting
- Statistics-aware query planner
- Execution-tree based query engine
- Predicate simplification using column statistics
- Incremental index maintenance
- Pluggable indexing infrastructure
- Built-in column statistics
- Query plan inspection (Explain Plan)
- Zero-dependency core module

---

# Architecture Overview

```text
DataModel
├── RowsModel
│   └── InMemoryRowsModel
├── Indexes
│   └── HashIndex
├── Statistics
├── Query Planner
└── Views
    └── DataModelView
```

## Query Lifecycle

```text
Filter AST
      |
      V
Query Planner
      |
      V
Query Plan
      |
      V
QuerySource Tree
      |
      V
Row Stream
```

Example execution tree:

```text
IntersectionSource
├── IndexSource
│   └── COUNTRY='IT'
└── FullScanSource
    └── NAME LIKE '%Mario%'
```

---

# Creating a DataModel

## Define the schema

```java
ColumnsModel columns = ColumnsModel.newBuilder()
    .add(Column.newBuilder("ID", true)
        .type(FieldType.STRING_TYPE))
    .add(Column.newBuilder("NAME")
        .type(FieldType.STRING_TYPE))
    .add(Column.newBuilder("COUNTRY")
        .type(FieldType.STRING_TYPE))
    .add(Column.newBuilder("EMPLOYEES")
        .type(FieldType.INTEGER_TYPE))
    .build();
```

## Create a model

```java
DataModel model =
    new DataModel(
        new InMemoryRowsModel(columns));
```

## Add rows

```java
model.addRow(
    Row.newBuilder(columns)
        .set("ID", "ORG001")
        .set("NAME", "Acme Ltd")
        .set("COUNTRY", "Italy")
        .set("EMPLOYEES", "5000")
        .build());
```

---

# Filtering Data

## Programmatic API

```java
FilterExpression filter =

    new FilterExpression(

        new AndCondition(

            BinaryCondition.Equal(
                Operand.of(columns.getColumn("COUNTRY")),
                Operand.of("Italy")),

            BinaryCondition.GreaterThanEqual(
                Operand.of(columns.getColumn("EMPLOYEES")),
                Operand.of(5000))
        )
    );
```

## SQL-like Syntax

```java
QueryDefinition query =

    new SQLQueryParser().parse(
        columns,
        ""COUNTRY"='Italy' AND "EMPLOYEES">=5000"
    );
```

### Supported Operators

```sql
=
!=
>
>=
<
<=
LIKE
IS NULL
IS NOT NULL
```

### Logical Operators

```sql
AND
OR
NOT
```

---

# Creating Views

```java
DataModelView view =
    model.createView(
        "ItalianOrganizations",
        query);
```

Views stay synchronized with their parent model.

---

# Sorting

```java
SorterConditionChain sorter =

    new SorterExpressionBuilder(columns)
        .DescNullLast("EMPLOYEES")
        .AscNullLast("NAME")
        .build();
```

Supported:

```text
AscNullFirst
AscNullLast
DescNullFirst
DescNullLast
```

---

# Query Planner

Blotty V2 introduces a statistics-aware planner that transforms the filter AST into an executable QuerySource tree.

Available sources:

```text
FullSource
FullScanSource
IndexSource
UnionSource
IntersectionSource
EmptySource
```

Planner optimizations include:

- Index selection
- Statistics-based pruning
- Predicate simplification
- Constant elimination
- Empty result detection
- Always-true predicate elimination

## Example

Query:

```sql
COUNTRY='IT'
AND
NAME LIKE '%Mario%'
```

Plan:

```text
IntersectionSource
├── IndexSource(COUNTRY='IT')
└── FullScanSource(NAME LIKE '%Mario%')
```

---

# Explain Query Plan

The planner can produce a human-readable representation of the physical execution tree.

## Example

```sql
STATUS='OPEN'
AND
QTY >= 100
```

```text
INTERSECTION
├── INDEX
│   COLUMN=STATUS
│   VALUE='OPEN'
│   ESTIMATED_ROWS=1200
└── FULLSCAN
    CONDITION: QTY >= 100
```

## Predicate Simplification

Query:

```sql
PRICE > 10000
```

Statistics:

```text
MIN=10
MAX=500
```

Plan:

```text
EmptySource
```

No rows need to be scanned.

## Always True Example

```sql
PRICE > 5
```

Statistics:

```text
MIN=10
MAX=500
```

Plan:

```text
FullSource
```

The predicate is guaranteed to be true for all rows.

---

# Indexes

Current implementation:

```java
HashIndex
```

Example:

```java
model.addIndex(
    new HashIndex(
        columns.getColumn("COUNTRY")
    )
);
```

Indexes are maintained automatically during inserts, updates and deletes.

---

# Column Statistics

Statistics are maintained incrementally.

```java
ColumnStatistics stats =
    column.getStatistics();

stats.getTotalValues();
stats.getNullValues();
stats.getNotNullValues();
stats.getMinValue();
stats.getMaxValue();
```

These statistics are used directly by the query planner.

---

# Predicate Optimization

The planner can reduce predicates to:

```text
ALWAYS_TRUE
ALWAYS_FALSE
```

Examples:

```sql
PRICE > 10000
```

with:

```text
MAX(PRICE)=500
```

becomes:

```text
EmptySource
```

and:

```sql
PRICE > 5
```

with:

```text
MIN(PRICE)=10
```

becomes:

```text
FullSource
```

before execution begins.

---

# Incremental Updates

Rows are mutable and support change tracking.

Tracked information:

- Modified columns
- Previous values
- Updated values

Consumers include:

- Views
- Indexes
- UI Components

---

# Events

```java
RowEvent
```

Supported actions:

```text
ADD
UPD
DEL
```

Bulk operations:

```java
RowEventBatch
```

---

# Swing Demo

The examples module includes a Swing-based explorer featuring:

- CSV loading
- Filtering
- Sorting
- Live view updates

---

# Roadmap

## Query Engine

- [ ] Query plan explain support
- [ ] Multi-index query optimization
- [ ] Cost-based query optimization

## SQL Features

- [ ] SQL BETWEEN support
- [ ] SQL NOT BETWEEN support
- [ ] SQL IN support
- [ ] SQL NOT IN support
- [ ] SQL ORDER BY parsing
- [ ] SQL LIMIT support

## Computed Data

- [ ] Computed columns
- [ ] Materialized computed columns

## Storage

- [ ] Additional index types
- [ ] Additional storage implementations
- [ ] Large dataset storage engines

---

# License

Copyright (c) 2026 Francesco Bianchi

Licensed under the Apache License, Version 2.0.
