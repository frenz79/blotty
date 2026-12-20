# Blotty

**Blotty** is a lightweight in-memory tabular data engine designed for importing, filtering, sorting and viewing data from static or streaming sources.

Data is stored inside a **DataModel**, whose structure is defined by a **ColumnsModel** schema. A `DataModel` may generate one or more derived **DataModelView** instances through filtering and sorting operations.

Views are automatically synchronized with their parent model. Whenever rows are added, updated or removed, change notifications are propagated to all dependent views.

## Main Features

- Strongly typed columns (`String`, `Short`, `Integer`, `Long`, `Float`, `Double`, `Boolean`, `Date`, `DateTime`, `Epoch`, `Computed`)
- Primary key support
- In-memory storage
- Incremental view updates
- Row-level event propagation
- Column-level change tracking
- SQL-like querying language
- AST-based filter model with logical query optimization (`QueryOptimizer`)
- Multi-column sorting
- Query planner with index selection and cost estimation
- Incremental index maintenance
- Pluggable indexing infrastructure
- Built-in column statistics
- Minimal dependencies in core module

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

The query planner may leverage available indexes to reduce the candidate row set before evaluating the residual filter expression. Before physical planning, `QueryOptimizer` can also perform logical AST rewrites (such as double-`NOT` elimination, De Morgan's laws, binary operator negation, constant-on-left normalization, `AND` contradiction/duplicate-equality detection, and `OR` equality-to-`IN` simplification).

---

# Creating a DataModel

## Define the schema (Column Model)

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
            .type(FieldType.STRING_TYPE))
    .add(
        Column.newBuilder("EMPLOYEES")
            .type(FieldType.INTEGER_TYPE))
    .build();
```

The schema defines:

- Column names
- Column types
- The primary key column

Additional column attributes allow to enable statistics computation, data caching and run-time value computation based on other columns values (computed columns).

## Column Types

- **String** : internally store as UTF8 byte[]. Supported operators are =, !=, LIKE, NOT LIKE, IN, NOT IN, BETWEEN, NOT BETWEEN, IS NULL, IS NOT NULL
- **Short**, **Integer**, **Long** : numeric values. Supported operators are =, !=, >, <, >=, <=, IN, NOT IN, BETWEEN, NOT BETWEEN, IS NULL, IS NOT NULL 
- **Float**, **Double**, **Boolean** : numeric values. Supported operators are =, !=, >, <, >=, <=, IN, NOT IN, BETWEEN, NOT BETWEEN, IS NULL, IS NOT NULL 
- **Date** : packed value: 12bit Year, 4bit Month, 5bit Day in a 32bit int value
- **DateTime** : packed value: 12bit Year, 4bit Month, 5bit Day, 5bit Hour, 6bit Min, 6bit Sec, 10bit Millis in a 64bit long value
- **Epoch** : java epoch in millis

## Computable Columns

Columns having a value that is computed using other row values:

```java
Column col  = Column.newBuilder("MID_PRICE")
		.computable( new ComputeFunc<IGenericField<?>>() {
			
			@Override
			public IGenericField<?> compute(IGenericField<?>[] rowValues, ColumnsModel colsModel) {
				IGenericField<?> bidPrice = rowValues[colsModel.getColumn("BID_PRICE").getId()];
				IGenericField<?> askPrice = rowValues[colsModel.getColumn("ASK_PRICE").getId()];
				return DoubleField.of( mean(bidPrice.asBigDecimal(), askPrice.asBigDecimal()) );
			}
			
			private double mean(BigDecimal a, BigDecimal b) {
				return a.add(b).divide(BigDecimal.valueOf(2)).doubleValue();
			}
		}).dependsOn("BID_PRICE", "ASK_PRICE").build()
		.build();
```

Computed columns cannot be cacheable nor having stats, they cannot depend on other compute columns too.
Computed columns are incrementally maintained.
A computed value is recomputed only when one of its declared dependencies changes.

---

## Create a DataModel

```java
DataModel model =
    new DataModel(
        new InMemoryRowsModel(columns));
```
The **InMemoryRowsModel** is the only one currently available, however different implementations can be plugged in.

---

## Add rows

```java
model.addRow(
    Row.newBuilder(columns)
        .set("ID", "ORG001")
        .set("NAME", "Acme Ltd")
        .set("COUNTRY", "Italy")
        .set("EMPLOYEES", "5000")
        .build()
);
```

Multiple rows can be inserted using:

```java
model.addRows(
    row1,
    row2,
    row3
);
```

---

# Filtering Data

## Programmatic API

Filters are represented internally as an AST and can be built directly.

```java
FilterExpression filter =
    new FilterExpression(
        new AndCondition(
            BinaryCondition.Equal(
                Operand.of(
                    columns.getColumn("COUNTRY")),
                Operand.of("Italy")
            ),
            BinaryCondition.GreaterThanEqual(
                Operand.of(
                    columns.getColumn("EMPLOYEES")),
                Operand.of(5000)
            )
        )
    );
```

Example with nested logical operators:

```java
FilterExpression filter =
    new FilterExpression(
        new OrCondition(
            BinaryCondition.Equal(
                Operand.of(columns.getColumn("COUNTRY")),
                Operand.of("Italy")),
            new AndCondition(
                BinaryCondition.Equal(
                    Operand.of(columns.getColumn("COUNTRY")),
                    Operand.of("France")),
                BinaryCondition.GreaterThan(
                    Operand.of(columns.getColumn("EMPLOYEES")),
                    Operand.of(5000))
            )
        )
    );
```

---

## SQL-like Syntax

Blotty includes a SQL-inspired parser that converts textual expressions into AST filters.

```java
QueryDefinition query =
    new SQLQueryParser().parse(
        columns,
        "\"COUNTRY\" = 'Italy' "
      + "AND "
      + "\"EMPLOYEES\" >= 5000"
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

Programmatically, collection and range conditions can be built with `CollectionCondition` and `TernaryCondition`:

```java
CollectionCondition.In(Operand.of(columns.getColumn("COUNTRY")), Operand.of("Italy"), Operand.of("France"));
CollectionCondition.NotIn(Operand.of(columns.getColumn("COUNTRY")), Operand.of("Spain"));
TernaryCondition.Between(Operand.of(columns.getColumn("EMPLOYEES")), Operand.of(100), Operand.of(5000));
TernaryCondition.NotBetween(Operand.of(columns.getColumn("EMPLOYEES")), Operand.of(100), Operand.of(5000));
```

### Supported Logical Operators

```sql
AND
OR
NOT
```

### Nested Expressions

```sql
(
    "COUNTRY" = 'Italy'
    OR
    "COUNTRY" = 'France'
)
AND
"EMPLOYEES" > 5000
```

### Column-to-Column Comparisons

```sql
"FROM_QTY" < "TO_QTY"
```

### Numeric Literals

```sql
"AGE" > 18
"PRICE" >= 123.45
"DELTA" > -10
```

### Boolean Literals

```sql
"ACTIVE" = true
"ACTIVE" != false
```

### NULL Checks

```sql
"COUNTRY" IS NULL
"COUNTRY" IS NOT NULL
```

---

# Creating Views

A filtered view can be created from any model.

```java
DataModelView view =
    model.createView(
        "ItalianOrganizations",
        query
    );
```

Views contain only rows matching the associated filter.

Any change occurring in the parent model is automatically propagated to all dependent views.

---

# Sorting

Sort expressions can be chained.

```java
SorterConditionChain sorter =
    new SorterExpressionBuilder(columns)
        .DescNullLast("EMPLOYEES")
        .AscNullLast("NAME")
        .build();
```

Apply the sorter:

```java
view.sort(sorter);
```

### Supported Sorting Modes

```java
AscNullFirst
AscNullLast
DescNullFirst
DescNullLast
```

### Example

```java
view.sort(
    new SorterExpressionBuilder(columns)
        .DescNullLast("EMPLOYEES")
        .AscNullLast("COUNTRY")
        .build()
);
```

---

## Query Planner

Blotty includes a statistics-aware query planner.

Filter expressions are first parsed into an Abstract Syntax Tree (AST) and then transformed into a physical execution plan composed of `QuerySource` operators.

### Planning Pipeline

```text
Filter Expression
        |
        V
      AST
        |
        V
 Query Planner
        |
        V
 QuerySource Tree
        |
        V
    Execution
```

### Available Query Sources

The planner currently produces the following execution operators:

```text
FullSource
FullScanSource
PartialSource
IndexSource
IntersectionSource
UnionSource
EmptySource
```

| Source | Description |
|----------|-------------|
| `FullSource` | Predicate is always true. All rows are returned. |
| `EmptySource` | Predicate is impossible. No rows are returned. |
| `FullScanSource` | Full scan of the underlying dataset. |
| `PartialSource` | Filter evaluation using estimated cardinality information. |
| `IndexSource` | Uses an index to retrieve candidate rows. |
| `IntersectionSource` | Logical AND between two execution branches. |
| `UnionSource` | Logical OR between two execution branches. |

---

### Predicate Simplification

The planner uses column statistics to eliminate impossible or redundant predicates before execution.

Example:

```sql
"PRICE" > 10000
```

Statistics:

```text
MIN=10
MAX=500
```

Generated plan:

```text
EmptySource
```

No row scan is required.

---

Example:

```sql
"PRICE" > 5
```

Statistics:

```text
MIN=10
MAX=500
```

Generated plan:

```text
FullSource
```

The predicate is guaranteed to be true for every row.

---

### Cardinality Estimation

When statistics are available, the planner estimates predicate selectivity and expected result cardinality.

Example:

```sql
"PRICE" > 900
```

Statistics:

```text
MIN=0
MAX=1000
ROWS=10000
```

Estimated selectivity:

```text
10%
```

Estimated cardinality:

```text
1000 rows
```

This information is used to build a more efficient execution plan.

---

### Index Selection

When multiple indexes support the same predicate, the planner selects the most selective one.

Example:

```sql
"COUNTRY" = 'Italy'
```

Available indexes:

```text
HashIndex(COUNTRY)
HashIndex(REGION)
HashIndex(STATUS)
```

Generated plan:

```text
IndexSource(
    COUNTRY='Italy'
)
```

Indexes are automatically maintained during row inserts, updates and deletes.

---

### Logical Optimization

The planner performs logical simplifications before generating the final execution tree.

Examples:

```text
A AND FALSE
```

becomes:

```text
EmptySource
```

---

```text
A OR FALSE
```

becomes:

```text
A
```

---

```text
A AND TRUE
```

becomes:

```text
A
```

---

```text
A OR TRUE
```

becomes:

```text
FullSource
```

---

### Example Execution Plan

Query:

```sql
"COUNTRY" = 'Italy'
AND
"EMPLOYEES" >= 5000
```

Generated plan:

```text
INTERSECTION

├── INDEX
│   COUNTRY='Italy'
│
└── PARTIAL
    EMPLOYEES >= 5000
```

The index retrieves candidate rows matching the country predicate while the residual condition is evaluated only on the candidate set.

This greatly reduces the amount of data that must be scanned.

---

### Statistics Used By The Planner

The planner can leverage column statistics such as:

- MinValue
- MaxValue
- NullRatio
- NotNullRatio
- Distinctness
- DominanceRatio
- Sparsity
- UniformityScore
- PlannerScore
- IndexAffinity

Statistics are maintained incrementally and updated automatically during inserts, updates and deletes.

---

### Future Improvements

Planned planner enhancements include:

- Compound index planning
- Range index planning
- Cost-based optimization
- Statistics-driven join ordering
- Advanced selectivity estimation

---

# Indexes

Blotty supports pluggable indexing strategies to reduce the amount of data scanned during filtering.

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

Indexes are automatically maintained when rows are:

- inserted
- updated
- deleted

---

## Index Statistics

Indexes may expose statistics used by the query planner.

Example:

```java
long distinctValues =
    hashIndex
        .getStatistics()
        .getDistinctValues();
```

---

# Column Statistics

Columns automatically maintain statistics, you just need to enable the property when building the column.

Currently available:

| Metric               | Usage                        |
|----------------------|------------------------------|
| BucketOccupancy      |                              |  
| Distinctness         | Number of distinct values relative to row count  |    
| DominanceRatio       | Percentage of rows occupied by the most common value      |
| UniformityScore      | Measures how evenly values are distributed |
| MinFrequency         |                              |
| MaxFrequency         |                              |
| CompressionPotential | Estimates suitability for dictionary encoding | 
| IndexAffinity        | Estimates usefulness of indexing  | 
| Sparsity             | Indicates value density                             |
| PlannerScore         | Aggregate score used by the planner                             |
| NullRatio            | Percentage of null values                             |
| NotNullRatio         | Percentage of non-null values                             |

These statistics are updated incrementally during inserts, updates and deletes.

Future planner optimizations may leverage these values for predicates like:

---

# Incremental Updates

Rows are mutable and support change tracking.

During an update Blotty automatically tracks:

- Modified columns
- Previous values
- Updated values

The information is propagated through row events and consumed by:

- indexes
- views
- UI components
- Computable columns

This allows efficient incremental updates without rebuilding dependent structures.

---

# Events

Data models generate row-level events.

```java
RowEvent
```

Supported actions:

```java
ADD
UPD
DEL
```

Bulk operations are represented through:

```java
RowEventBatch
```

---

# Full Query Example

```java
QueryDefinition query =

    new SQLQueryParser().parse(
        columns,
        "(\"COUNTRY\" = 'Italy' "
      + "OR "
      + "\"COUNTRY\" = 'France') "
      + "AND "
      + "\"EMPLOYEES\" >= 5000"
    );

DataModelView view =
    model.createView(
        "EuropeanOrganizations",
        query
    );
```
---

# Export

Blotty models can be exported in CSV format, other formats will be available in next releases.

```java
CSVExporter.export(
    Path.of("output.csv"),
    model
);
```
---

# Debugging

Any model or view can be dumped as a formatted table.

```java
System.out.println(
    model.dumpToString()
);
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

The examples module includes a simple Swing-based data explorer showcasing:

- CSV loading
- Filtering
- Sorting
- Live view updates

![CSVExplorer](https://github.com/user-attachments/assets/905f0184-00fc-41b5-ad80-f83e2bf22fc7)

---

# Roadmap

Planned improvements include:

- Compound indexes
- Range indexes
- SQL `ORDER BY` parsing
- SQL `LIMIT` support
- Additional storage implementations
- Additional export formats (XML, Json, SQL, Excel..etc)
- Large dataset storage engines
- Cost-based query optimization

---

# License

Copyright (c) 2026 Francesco Bianchi

Licensed under the Apache License, Version 2.0.

See the `LICENSE` file for details.
