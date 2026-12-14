---
name: reference-data-documentation
description: 'Regenerate doc/data-dictionary/reference-data.md from Kotlin @ReferenceDataDocumentation annotations and KDoc. Use when reference-data documentation is requested, or when an annotated class, enum, function or property is added, changed, renamed or removed, including changes to its metadata, KDoc, endpoints, population or consumers.'
---

# Reference data documentation

Maintain `doc/data-dictionary/reference-data.md` by reading Kotlin source directly.
No checked-in generator or runtime reflection is required: descriptions live in
KDoc, which is not retained at runtime.

## Scope and source of truth

- Discover every `@ReferenceDataDocumentation` under `src/main/kotlin`, including
  classes, enums, functions and properties. Read the annotation definition in
  `common/jpa/ReferenceDataDocumentation.kt` for fields and defaults.
- Treat annotations and each annotated declaration's own KDoc as authoritative.
  Existing Markdown is an output, not a source of metadata. Do not copy a
  containing class's KDoc into an annotated member's entry.
- Produce exactly one summary row and one detail section per annotated declaration.
  An annotated collection property is a separate entry from its owning entity.
  Do not hard-code the current source count or silently omit unfamiliar declarations.
- For changes to related controllers, seed jobs, upstream calls or consumers,
  identify affected annotated sources and check their metadata still matches.
  Include added, renamed and removed annotations when reconciling the document.
- During a code change, update affected annotation metadata and KDoc to reflect
  the intended implementation. During documentation-only regeneration, do not
  modify Kotlin; report contradictions and missing metadata instead of guessing.
  Render unknown values (including TODO/TBD placeholders) as "Not documented".
- Do not infer active UI usage merely from an endpoint existing. Read `usedBy`;
  verify changes to that field against actual consumers when required by the task.
  CAS2 is the Bail/v2 UI; CAS2 HDC is the separate HDC UI.

## Document structure

Preserve the title and regeneration guidance at the top. Refresh the introduction,
summary tables and all detail sections below it. Change no other dictionary files.
Retain unchanged wording and formatting where it already follows these rules.

### Introduction and summary tables

Explain that **Internal only** means not directly exposed by a reference-data
endpoint, even if derived values reach other API responses. The `internalOnly`
annotation property defaults to `false`; set it explicitly to `true` only for
internal-only sources. **Used by** includes both direct and indirect active UI consumption.
Describe database population per source; do not assume all tables share a mechanism.

Use only `Source`, `Internal only` and `Used by` columns. Derive source labels from `sourceType`:

| sourceType | Source label | Detail heading |
| --- | --- | --- |
| DATABASE | db table: table_name | table_name |
| IN_CODE | in code: ClassName or ClassName#memberName | ClassName or ClassName#memberName |
| UPSTREAM_API | upstream api: API display name | upstreamApiName |

Derive database names from the declaration's `@Table` or `@CollectionTable`, code
names from the declaration and its owner, and upstream names from `upstreamApiName`.
Do not infer source type from `masteredBy`.

Link every Source cell to its detail heading. Use plain-text link labels and
headings, not inline-code formatting. Generate GitHub-compatible anchors, removing
punctuation and handling duplicate headings, including other headings in the page.

Render `internalOnly = true` as `Yes` and `false` (including the default when
omitted) as `No`. Read `usedBy`
as a comma-separated list; display in order `cas1, cas2, cas2-hdc, cas3`, omitting
absent UIs. An empty value or `none` displays as `-`; flag unknown UI names.

Put `lifecycle = ACTIVE` sources in the main table and `DEPRECATED` sources in a
separate `## Deprecated reference data` table with the same columns. No active UI
consumers does not imply deprecation. Sort each table by database sources, in-code
sources, then upstream APIs, alphabetically (case-insensitive) within each group.

### Detail sections

Under `## Reference data details`, explain that a tick means active direct or
indirect use and a cross means no active use found. Include all sources in the same
source-type/alphabetical order as above (including deprecated entries).

For each `###` source heading include:

- **Used by:** a four-item list, always ordered cas1, cas2, cas2-hdc, cas3, using
  `✓` for a UI in `usedBy` and `✗` otherwise.
- **Entity**, **Declaration** or **Client method**, as appropriate: the annotated
  symbol linked to its source file on GitHub `main`. Derive the repository URL
  from `origin`; do not link to the current branch. Identify element collections
  as `OwningClass.property (element collection)`.
- The declaration's KDoc description, preserving meaning and paragraph/list
  structure. Convert KDoc symbol references to working Markdown links where
  resolvable; flag unresolved references rather than inventing targets.
  For upstream sources, include `upstreamApiName` and `upstreamApiPath` in the
  description itself, with the path in inline code. Make clear this is the path
  CAS calls on the upstream API, not a CAS GET endpoint. Do not repeat the name
  and path as separate detail fields.
- **GET endpoint(s):** every value of `getEndpoints`, with paths in inline code.
  Keep deprecated-alias labels outside the path's code span. For internal-only sources
  without GET endpoints, state that they are not returned by a reference-data endpoint.
- **Mastered by**, **Populated by**, **Examples** and **Internal consumers** from
  `masteredBy`, `populatedBy`, `examples` and `consumers`. Keep distinct population
  mechanisms and seed-job names. Show "Not documented" for missing descriptions
  or mastering; flag other missing required metadata. Omit empty optional fields.
- For upstream sources, **Cache** from `cacheName` when present. Do not invent a
  cache if none is used.
- **Lifecycle:** Deprecated for deprecated sources.

Prefer explicit metadata. If metadata is absent or contradicts implementation,
inspect only the relevant controllers (including class-level prefixes),
transformers, Flyway migrations, seed jobs or upstream client calls to establish
the facts. Flag any unresolved gaps or contradictions.

## Validation before finishing

Reconcile the discovered declarations against both tables and the detail sections:
each declaration must appear exactly once in each, with no stale entries after
removal or renaming. Check metadata defaults and lifecycle, required database
table mappings/population, GET endpoints for sources with `internalOnly = false`,
and upstream metadata.

Verify every summary anchor resolves to the intended heading, GitHub source links
match existing local paths, tables have exactly three columns, and summary internal-only values
and UI lists agree with annotations and details. Inspect the diff for unrelated
changes and report unresolved metadata gaps. Do not add a generator script or claim
this agent-driven process is a deterministic automated build check.
