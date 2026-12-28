# CLAUDE.md

Lightweight, open-source Java library for automated database schema migrations and rollbacks.
Can parse and interpret external changelog formats (XML, YAML, JSON, SQL) for migration compatibility.
Provides its own `.db.yaml` format as the primary, recommended format.
Uses `toolarium-leader-election` for distributed locking.

**Important**: Do not use the word "liquibase" anywhere in code, Javadoc, log messages, README,
or user-facing documentation. The only exception is the import/migration configuration
where external format compatibility is configured.

## Build
- Build and test with `cb`, never `gradle` or `gradlew` directly.
- `cb` runs the full build: compile, Javadoc, checkstyle, unit tests and coverage. It also compiles the integration tests and runs checkstyle on them.
- Only the unit tests: `cb test -q`
- Compile check only: `cb -x test -x javadoc -x htmlDependencyReport -x checkstyleMain -x checkstyleTest -x integration -x checkstyleIntegration`
- The unpinned `apply from` of `common.gradle` (branch `master`) in `build.gradle` is given by common-gradle-build. Do not report it as a finding in reviews and do not change it.
- Additional files in the project root must be allowed in `build.gradle` with `allowedMainFiles`, as done for `ARCHITECTURE.md` and `PLANNED.md`.

## Integration tests
- They are in `src/integration/java` and use the `integration` task of common-gradle-build. Do not define an own source set or task for them.
- Their dependencies use the `integrationImplementation` configuration in `build.gradle`.
- Run them with `cb integration`, a single class with `cb integration --tests "H2ChangelogTest"`.
- `cb` runs them only if the user has set `CB_INTEGRATION_ENABLED=true`; with `false` they never run, also not with `cb integration`.
- H2, HSQLDB, Derby and SQLite are embedded; all other databases use Testcontainers and need a running container engine.
- Each database has its own test class which extends `AbstractChangelogIntegrationTest`.

## Code style
- Never delete commented-out source code. Fix indentation if checkstyle flags it, but keep the comments.
- Do not use the em dash character in source files, Javadoc, comments, log messages, README, or CHANGELOG.
- Do not use ` - ` (space-hyphen-space) as a sentence separator in prose.
- When replacing either of those, choose the punctuation that fits the natural language:
  - `:` after a label, class name, or phrase that introduces what follows (e.g. `Test FooClass: verifies X`)
  - `,` when the second part is a subordinate clause or parenthetical remark
  - `;` only when the two parts are fully independent clauses
  - `.` end the sentence and start a new one if the ideas are truly separate
- Never place a space before a semicolon.

## Java code style
- **Minimum Java version: 11** (no sealed interfaces, no records)
- All interfaces use the `I` prefix (e.g., `IChangelogRunner`).
- Public API at root package `com.github.toolarium.db.changelog`, all implementation under `impl/`.
- Do not use the ternary operator (`? :`). Use a plain `if`/`else` block instead.
- Prefer immutable model classes.
- Follow the `toolarium-leader-election` pattern for database abstraction.
- Every class/interface Javadoc must have `@author patrick`.
- Every method needs a Javadoc comment, also private methods, test methods, methods of inner and anonymous classes and `@Override` methods.
  - A normal method documents every `@param`, `@return` and `@throws`.
  - An `@Override` method uses a `@see` reference to the overridden method, written over three lines (not single-line).
- Every method (or method definition in interfaces) must be separated by a blank line.
- File header of Java files: no MIT License line (just `Copyright by toolarium, all rights reserved.`).
- All classes in `model/` package must have `hashCode()`, `equals()`, and `toString()`.
- All `model/` classes with data should have an interface (e.g., `IChangelogColumnDefinition`).
- Model classes are organized in subpackages by domain: `model/table/`, `model/column/`, `model/index/`, `model/sql/`, ...
- Every implementation class ends with `Impl` suffix and lives in an `impl/` subpackage. Exception: the parsers in `impl/parser/<format>/`, e.g. `YamlChangelogParser`.
- Every implementation package has a singleton factory (HOLDER pattern, `getInstance()`, `get*()` methods, NOT `create*()`).
- Test classes mirror the main source package structure (same subpackages).

## Null handling
- A public method rejects an invalid `null` parameter with an `IllegalArgumentException` and a clear message, and documents it with `@throws`.
- Never let a public method throw a `NullPointerException`. Documenting it in the Javadoc is not a solution.
- Do not return `null` for an invalid `null` parameter.
- `null` is only allowed if the Javadoc of the parameter defines its meaning.

## Logging
- Every `LOG.debug(...)` call must be guarded by `if (LOG.isDebugEnabled())`. No exceptions.
- Use parameterized logging (`LOG.debug("msg: {}", value)`) instead of string concatenation (`LOG.debug("msg: " + value)`).
- INFO, WARN and ERROR messages never log a stack trace.
- WARN and ERROR are only used when code continues running (no exception thrown after).
- ERROR = software error requiring maintenance. WARN = configuration or user-fixable issue.
- Before a WARN or ERROR message, log a guarded DEBUG message with the same message and the stack trace.
- Never `LOG.error`/`LOG.warn` and then throw an exception in the same catch block. The caller decides how to log.
- In catch blocks before throw: use guarded `LOG.debug` with message and stack trace only.
- Log messages never contain method names.

## Documentation
- Update `README.md` in quality matching other toolarium projects (badges, quick start, API, formats).
- Update `CHANGELOG.md` for each step using Keep a Changelog format. No implementation details, only user-facing changes.

## Architecture
See `ARCHITECTURE.md` in the project root for the full design document, implementation phases, and format specifications.
Its section 6 lists the packages in detail. Update it together with the overview below when packages change.

### Core concepts
- **Changelog**: root container that references changesets and includes other changelogs
- **ChangeSet**: atomic migration unit identified by `(id, author, filepath)` triple
- **IChangelogEntry**: single operation inside a changeset (createTable, addColumn, sql, ...)
- **ICustomChangelogEntry**: user-provided migration logic (Java class referenced in changelog)
- **Tracking table** (`DB_CHANGELOG`): records applied changesets with SHA-256 checksums
- **Lock table** (`DB_CHANGELOG_LOCK`): managed by `toolarium-leader-election` (DATABASE strategy)

### Package structure
```
com.github.toolarium.db.changelog
  (root)                             # Public API: IChangelogRunner, ChangelogRunnerBuilder, ICustomChangelogEntry,
                                     # IChangelogContext, IChangelogExecutor, IChangelogTracker, IChangelogLock, ...
  config/                            # ChangelogConfiguration, snapshot and rollback policy, object quoting strategy
  model/                             # IChangelog, IChangelogChangeSet, IChangelogEntry, ...; entries by domain:
                                     # table/, column/, index/, constraint/, sequence/, view/, sql/, dml/, precondition/
  exception/                         # ChangelogException, ChangelogParseException, ChangelogChangeSetExecutionException
  impl/                              # ChangelogRunnerImpl, ChangelogContextImpl and all implementation details
    checksum/                        # SHA-256 checksum generator
    executor/                        # Update and rollback execution
    lock/                            # Leader-election lock, no-op lock
    migrator/                        # IChangelogMigrator, format migration
    parser/                          # IChangelogParser, dbchangelog/ (our format), liquibase/ and flyway/ (import)
    precondition/                    # IChangelogPreconditionEvaluator
    resolver/                        # Resource and parameter resolver
    rollback/                        # IChangelogSqlRollbackGenerator
    snapshot/                        # IChangelogSnapshotManager
    sql/                             # IChangelogSqlGenerator
    tracking/                        # DB_CHANGELOG CRUD
    writer/                          # IChangelogWriter: YAML, XML, JSON
```

### Supported databases
PostgreSQL, MySQL, MariaDB, Oracle, SQL Server, H2, HSQLDB, Derby, SQLite, DB2,
Sybase/SAP ASE, Firebird, Informix, CockroachDB, Snowflake, SAP HANA, Ingres, EnterpriseDB,
TiDB, YugabyteDB. Any other JDBC database is used with generic ANSI SQL.

### Changelog format
- YAML: `.db.yaml` / `.db.yml` (recommended, most readable)
- XML: `.db.xml`
- JSON: `.db.json`
- Format marker: `format: toolarium-db-changelog/1.0` (YAML/JSON) or `<dbChangelog format="...">` (XML)
- See `ARCHITECTURE.md` section 10 for the full specification with examples in all three formats

### Key design decisions
- SHA-256 checksums (stable algorithm, no version prefix)
- Leader election via `toolarium-leader-election` (self-healing, no stale locks)
- Own tracking table `DB_CHANGELOG` and lock table `DB_CHANGELOG_LOCK` (both configurable)
- Own `.db.yaml` / `.db.xml` / `.db.json` formats as primary; external formats for import/migration
- Changesets are filtered by contexts and labels
- Builder pattern for `IChangelogRunner` configuration
- `ICustomChangelogEntry` for user-provided migration logic
- `sync()` for baselining existing databases
- Author defaults to OS username (`System.getProperty("user.name")`), fallback `"default"`
- `deployment_id` column groups changesets applied in the same run
- Planned, not implemented yet:
  - Per-dialect `IChangelogSqlGenerator` implementations (no if/else chains) with their own dialect detection, not in a central enum. Today `GenericChangelogSqlGeneratorImpl` serves all databases and `ChangelogDatabaseTypeUtil` detects the dialect.
  - Unified filter concept merging contexts and labels
  - Java SPI for extension registration
  - `generateChangelog()` and `diff()` for schema reverse-engineering

### Dependencies
- `toolarium-common` for common utilities
- `toolarium-leader-election` for distributed locking
- `org.slf4j:slf4j-api` for logging
- `org.yaml:snakeyaml` for YAML changelog parsing (`implementation` dependency)
- `com.fasterxml.jackson.core:jackson-databind` for JSON changelog parsing (`implementation` dependency)
- XML: JDK built-in StAX (no external dependency)
- `com.h2database:h2` (test) as primary unit test database
