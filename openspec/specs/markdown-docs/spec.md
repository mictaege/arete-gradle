# markdown-docs Specification

## Purpose

Lets teams keep arete specs as version-controlled Markdown living documentation that humans can review in diffs and AI agents can query, independent of test execution outcomes.

## Requirements

### Requirement: Markdown documentation is generated per spec class
The arete Gradle plugin SHALL write one Markdown file per `@Spec` class into the configured documentation directory when the `generateMarkdownDocs` task runs. Markdown documentation SHALL NOT be written during test execution.

#### Scenario: One file per spec class
- **WHEN** `./gradlew generateMarkdownDocs` runs on a project containing three `@Spec` classes
- **THEN** exactly three Markdown files are written, one per spec class, into a one-level subfolder of `markdownDocsDir` named after the module (flat within a module, no deeper folder structure)

#### Scenario: File names are unique per spec class
- **WHEN** two `@Spec` classes share the same simple class name in different packages
- **THEN** each gets its own file named `<SimpleName>-<hash>.md`, where `<hash>` is a short deterministic suffix of the spec's unique id, so no collision occurs

#### Scenario: Test runs write nothing
- **WHEN** an arete spec run executes without running `generateMarkdownDocs`
- **THEN** no Markdown files are written and no documentation directory is created

### Requirement: Markdown files contain the specification structure
Each generated Markdown file SHALL contain the spec display name and description, the narrative prose with diagrams as fenced code blocks, and the feature/scenario hierarchy with Given/When/Then steps as a structured list. Steps that are disabled for the rendered container — in particular `@Step`s of other variants in a `@VariableJourney` variant section, but also any other hidden/disabled step in Scenarios, Descriptions or Journeys — SHALL NOT be rendered.

#### Scenario: Structure is rendered
- **WHEN** a spec class with a `@Narrative`, one `@Feature`, and one `@Scenario` with Given/When/Then steps is documented
- **THEN** the Markdown file contains the narrative text, the feature and scenario as headings, and each step labeled as Given, When, or Then

#### Scenario: Variant section shows only its own steps
- **WHEN** a `@VariableJourney` has variant-specific steps (`@Step(variant = "A", ...)` and `@Step(variant = "B", ...)`) and Markdown documentation is generated
- **THEN** the section for variant A contains only the step with `variant = "A"` (plus variant-independent steps), and the section for variant B only the step with `variant = "B"`

#### Scenario: Disabled steps are excluded in all container types
- **WHEN** a step is disabled (e.g. by a disabled execution condition) inside a `@Scenario`, `@Describe` or `@Journey` and Markdown documentation is generated
- **THEN** that step does not appear in the generated Markdown file

### Requirement: Markdown files contain traceability references
Each generated Markdown file SHALL render `@Ref` annotations of the spec and its nested parts as Markdown links using the resolved reference URL.

#### Scenario: Refs rendered as links
- **WHEN** a scenario carries `@Ref(value = "PROJ-42", url = "https://tracker.example.com/browse/{0}")`
- **THEN** the generated Markdown contains a link labeled `PROJ-42` pointing to `https://tracker.example.com/browse/PROJ-42`

### Requirement: Markdown files exclude execution results
Generated Markdown SHALL NOT contain test execution results, stdout/stderr output, screenshots, attachments, or history entries; only the specification structure is documented.

#### Scenario: Flaky test does not change documentation
- **WHEN** a scenario fails in one run and passes in the next, with no structural change to the spec
- **THEN** the generated Markdown file is byte-identical between the two runs

#### Scenario: Failed or aborted runs are not documented
- **WHEN** a spec's cumulated result of a run is FAILED or ABORTED
- **THEN** its Markdown file is not written in that run and it is not added to the index, so a flaky failure never changes the documentation

### Requirement: Output ordering is deterministic
Generated Markdown SHALL order specs, features, scenarios, steps, and references deterministically so that structural changes produce minimal diffs. Steps within a container SHALL be ordered by their step order attribute; variant sections of a variable journey SHALL be ordered by variant name.

#### Scenario: Repeated runs produce identical files
- **WHEN** the same spec classes are documented in two separate runs without source changes
- **THEN** the generated Markdown files are byte-identical

#### Scenario: Steps are ordered by step order
- **WHEN** a container has steps with step orders 3, 1 and 2 and Markdown documentation is generated
- **THEN** the steps appear in the Markdown file in the order 1, 2, 3

#### Scenario: Variant sections are ordered by name
- **WHEN** a `@VariableJourney` produces variant sections "Variant: PayPal", "Variant: Invoice" and "Variant: DebitEntry" and Markdown documentation is generated
- **THEN** the sections appear in the Markdown file ordered alphabetically by variant name (DebitEntry, Invoice, PayPal)

#### Scenario: Whitespace-only differences are not written
- **WHEN** the existing Markdown file differs from the newly rendered content in whitespace only
- **THEN** the file is left untouched; only new files or files with non-whitespace changes are written

### Requirement: A summary index page links all spec documents
The plugin SHALL maintain an `index.md` in the documentation directory that links every generated spec file as a plain Markdown link (`- [Display Name](path)`, no HTML comments), grouped and ordered by module, then package, then class name. Entries from previous runs of other modules SHALL be preserved and merged with the current run's specs, using `specs.json` as the merge source; documentation directories written before `specs.json` existed SHALL still be merged by parsing the legacy HTML-comment entries.

#### Scenario: Index merges specs from different modules
- **WHEN** one test run documents the specs of module `:java-specs` and a later run those of `:kotlin-specs`
- **THEN** `index.md` contains both modules as `##` sections ordered by module name, each with `###` package sections and one link per spec class

#### Scenario: Index entries carry no HTML comments
- **WHEN** `index.md` is generated
- **THEN** no entry line contains an `<!-- ... -->` comment

#### Scenario: Legacy index with HTML comments is still merged
- **WHEN** `index.md` was written by an older version with `<!-- module=... package=... class=... -->` comments and no `specs.json` exists, and a new run documents another module
- **THEN** the old entries are preserved in the merged `index.md`

### Requirement: Documentation directory is configurable
The output directory SHALL default to `docs/specs` under the root project and SHALL be overridable via the `markdownDocsDir` property of the `arete` extension.

#### Scenario: Custom directory is used
- **WHEN** `arete { markdownDocsDir = File("documentation/specs") }` is configured and `./gradlew generateMarkdownDocs` runs
- **THEN** Markdown files are written to `documentation/specs` instead of `docs/specs`

### Requirement: Narrative is rendered as clean prose
The narrative of a spec SHALL be rendered in the Markdown file as a single-level blockquote or plain paragraphs, without nested `> >` quoting and without leading `- ` bullet dashes on narrative lines.

#### Scenario: Narrative lines are not bullets
- **WHEN** a `@Narrative` contains multiple actor lines and Markdown documentation is generated
- **THEN** the narrative section contains each line as prose without a leading `- `

### Requirement: Step keyword is not duplicated
The bold Given/When/Then prefix of a step SHALL be omitted when the step text already starts with that keyword (case-insensitive), so the keyword appears exactly once.

#### Scenario: Keyword prefix suppressed for matching step text
- **WHEN** a step's text is `Given a registered traveler` and Markdown documentation is generated
- **THEN** the rendered line is `**Given** a registered traveler`, not `**Given** Given a registered traveler`

#### Scenario: Keyword prefix kept for non-matching step text
- **WHEN** a step's text is `a registered traveler exists` and Markdown documentation is generated
- **THEN** the rendered line is `**Given** a registered traveler exists`

### Requirement: Sections without renderable content are omitted
A feature or scenario section that has no steps, refs, tags or other content after filtering SHALL NOT appear as a bare heading in the generated Markdown file.

#### Scenario: Empty scenario is omitted
- **WHEN** a `@Scenario` has no steps after disabled/variant filtering and Markdown documentation is generated
- **THEN** no heading for that scenario appears in the Markdown file

#### Scenario: Feature with no remaining scenarios is omitted
- **WHEN** all scenarios of a `@Feature` are omitted and Markdown documentation is generated
- **THEN** the feature heading does not appear either

### Requirement: Markdown files render refs of nested parts at their sections
Each generated Markdown file SHALL render `@Ref` annotations of features, scenarios and steps as Markdown links within the corresponding section, in addition to spec-level refs at the top.

#### Scenario: Scenario-level ref is rendered in the scenario section
- **WHEN** a `@Scenario` carries `@Ref(value = "PROJ-7", url = "https://tracker.example.com/browse/{0}")` and Markdown documentation is generated
- **THEN** the scenario section contains a link labeled `PROJ-7` pointing to `https://tracker.example.com/browse/PROJ-7`

#### Scenario: Feature-level ref is rendered in the feature section
- **WHEN** a `@Feature` carries a `@Ref` and Markdown documentation is generated
- **THEN** the feature section contains the corresponding Markdown link

### Requirement: Markdown files render tags
Each generated Markdown file SHALL render the `@Tag` values of the spec and its nested parts (features, scenarios) as a visible tags list near the respective heading.

#### Scenario: Spec-level tags are rendered
- **WHEN** a `@Spec` class carries `@Tag("smoke")` and Markdown documentation is generated
- **THEN** the Markdown file contains `smoke` in a tags line under the spec title

#### Scenario: Scenario-level tags are rendered
- **WHEN** a `@Scenario` carries `@Tag("regression")` and Markdown documentation is generated
- **THEN** the scenario section contains `regression` in a tags list

### Requirement: Markdown files render see-also references as links
Each generated Markdown file SHALL render `@SeeAlso` references as Markdown links to the referenced spec's generated Markdown file when that file exists in the same documentation directory; otherwise as a plain code-formatted class name.

#### Scenario: See-also rendered as link to generated file
- **WHEN** a scenario has `@SeeAlso(OtherSpec.class)` and `OtherSpec`'s Markdown file is generated in the same run
- **THEN** the scenario section contains a Markdown link labeled with the other spec's display name pointing to the relative path of its file

#### Scenario: See-also without generated file falls back to class name
- **WHEN** a scenario has `@SeeAlso(ExternalSpec.class)` whose Markdown file is not generated
- **THEN** the scenario section contains the simple class name in code formatting, not a link

### Requirement: Headings carry stable unique-id anchors
Each spec, feature and scenario heading SHALL contain an explicit HTML anchor (`<a id="...">` or heading-id syntax) derived from the element's unique id, so links remain stable when display names change.

#### Scenario: Anchor survives display-name change
- **WHEN** a scenario's display name is renamed between two runs
- **THEN** its anchor id in the Markdown file is unchanged because it is derived from the unique id, not the display name

### Requirement: Markdown spec files contain a table of contents
Each generated Markdown file with at least two feature/scenario sections SHALL contain a "Contents" list after the spec title with anchor links to every feature and scenario heading. Files with a single section SHALL NOT contain a table of contents.

#### Scenario: TOC links all sections
- **WHEN** a spec has two features with one scenario each and Markdown documentation is generated
- **THEN** the file contains a Contents list with anchor links to both feature headings and both scenario headings

#### Scenario: Single-section file has no TOC
- **WHEN** a spec has exactly one scenario and no features and Markdown documentation is generated
- **THEN** no Contents list is rendered

### Requirement: Spec files start with YAML front matter
Each generated Markdown file SHALL begin with a YAML front-matter block delimited by `---` containing at least `id`, `module`, `package`, `class`, `tags`, `refs` and `seeAlso` keys, so agents can index the corpus without parsing Markdown prose.

#### Scenario: Front matter is parseable
- **WHEN** Markdown documentation is generated for a spec with tags and refs
- **THEN** the file starts with a `---`-delimited YAML block listing its id, module, package, class name, tags, refs and see-also entries

### Requirement: A machine-readable manifest lists all spec documents
The plugin SHALL write a `specs.json` file in the documentation directory containing one entry per generated spec with id, file path, module, package, class, tags, refs and see-also, merged across runs like `index.md`.

#### Scenario: Manifest merges specs from different modules
- **WHEN** one run documents `:java-specs` and a later run `:kotlin-specs`
- **THEN** `specs.json` contains entries for both modules

### Requirement: An agent-facing entry file describes the documentation format
The plugin SHALL write an `AGENTS.md` file in the documentation directory that states where the spec files live, the front-matter schema, and the manifest file, and describes the documentation as a summary of acceptance tests that acts as an entry point and context provider — not as the single source of truth, since it may diverge from the implementation when behavioral changes are not kept in sync. The file SHALL be written only when it does not already exist; an existing `AGENTS.md` SHALL NOT be overwritten, so users can extend or modify it.

#### Scenario: Entry file exists and references the manifest
- **WHEN** Markdown documentation is generated and no `AGENTS.md` exists yet
- **THEN** `AGENTS.md` is created in the documentation directory and mentions `specs.json` and the per-file front matter

#### Scenario: Existing AGENTS.md is preserved
- **WHEN** Markdown documentation is generated and an `AGENTS.md` file already exists in the documentation directory
- **THEN** the existing file is left untouched, regardless of whether its content matches the generated template

#### Scenario: User-customized AGENTS.md survives subsequent runs
- **WHEN** a user edits `AGENTS.md` after the first generation and Markdown documentation is generated again
- **THEN** the user's edits are still present in `AGENTS.md`

### Requirement: Markdown docs render refs as `<project><delimiter><value>`
Every ref rendered in a generated Markdown file — spec-level `Refs:` lines, inline step refs and
the `## Links` section — SHALL use the full `<project><delimiter><value>` label as link text (or
plain text when no url), falling back to the plain `value` when `project` is blank, matching the
HTML report. The YAML front matter `refs` list and the `specs.json` manifest `refs` list SHALL use
the same full labels.

#### Scenario: Ref with project renders full label in Markdown
- **WHEN** a spec carries `@Ref(value = "14", url = "https://github.com/mictaege/arete-gradle/issues/{0}", project = "arete-gradle")` and Markdown documentation is generated
- **THEN** the `Refs:` line contains `[arete-gradle-14](https://github.com/mictaege/arete-gradle/issues/14)`

#### Scenario: Ref without project renders plain value
- **WHEN** a spec carries `@Ref("PROJ-123")` without `project` and Markdown documentation is generated
- **THEN** the Markdown and the front matter render `PROJ-123`

#### Scenario: Front matter and manifest use full labels
- **WHEN** Markdown documentation is generated for a spec with a project-carrying ref
- **THEN** the YAML front matter `refs` list and the `specs.json` entry contain `arete-gradle-14`

### Requirement: Markdown documentation can be generated without executing tests
The arete Gradle plugin SHALL provide a `generateMarkdownDocs` Gradle task that generates
Markdown documentation from JUnit Platform test-plan discovery without executing any test
bodies. Markdown SHALL only be generated by this task, never during test execution; the
`markdownDocs` DSL flag SHALL be removed (only `markdownDocsDir` remains).

#### Scenario: Task generates docs in seconds without test execution
- **WHEN** `./gradlew generateMarkdownDocs` is run on a project with arete specs
- **THEN** Markdown files, `index.md`, `specs.json`, and `AGENTS.md` are written to the
  configured docs directory without any test method being executed

#### Scenario: Task output is deterministic
- **WHEN** `./gradlew generateMarkdownDocs` is run twice without source changes
- **THEN** the generated Markdown files (headings, steps, example rows, refs, tags, narrative)
  are byte-identical

#### Scenario: Kotlin DSL specs are discovered
- **WHEN** `./gradlew generateMarkdownDocs` runs on a module using the arete-ktx Kotlin DSL
- **THEN** the generated Markdown includes the Kotlin DSL spec structure (spec, feature, scenario,
  step hierarchy) because the arete-ktx engine builds its full descriptor tree during discovery

#### Scenario: Dynamic example rows are enumerated without executing tests
- **WHEN** a spec uses `@Examples`, `@ExampleGrid`, or `@ExampleCsv` and
  `./gradlew generateMarkdownDocs` is run
- **THEN** the examples container section AND its individual example rows appear in the
  generated Markdown, because the `TestTemplateInvocationContextProvider` is invoked during
  discovery-only generation, and no test method body is executed

#### Scenario: Example rows are rendered
- **WHEN** a spec with dynamic examples is documented via `./gradlew generateMarkdownDocs`
- **THEN** the example rows appear in the generated Markdown exactly as they appear in a full
  test run's documentation

#### Scenario: Unavailable example sources render a placeholder
- **WHEN** a `srcMethod`-based example source times out (1s bound) or fails during
  `./gradlew generateMarkdownDocs`
- **THEN** the examples section renders a single `- *Examples not available*` row instead of
  the example rows

#### Scenario: Java specs are discovered without loading classes
- **WHEN** `./gradlew generateMarkdownDocs` runs on a module with Java spec classes whose
  static initializers have side effects (e.g. JNDI lookups)
- **THEN** discovery reads the `.class` files directly and no spec class is loaded or
  initialized

### Requirement: Orphaned Markdown documentation is garbage-collected based on discovery
Generated Markdown files, `specs.json` entries and `index.md` entries whose spec class was renamed
or deleted SHALL be removed when documentation is (re)generated. Liveness SHALL be determined by
JUnit Platform discovery of the module's test classpath (unfiltered), NOT by which specs ran in
the current test execution.

#### Scenario: Renamed spec class removes its old Markdown artifacts
- **WHEN** a spec class `OldSpec` is renamed to `NewSpec` and `./gradlew generateMarkdownDocs`
  runs
- **THEN** the old `OldSpec-<oldhash>.md` file is deleted, the new `NewSpec-<newhash>.md` is
  written, and `specs.json`/`index.md` contain the new entry and no longer the old one

#### Scenario: Deleted spec class removes its Markdown artifacts
- **WHEN** a spec class is deleted from the module and documentation is regenerated
- **THEN** its Markdown file is deleted and its entries are removed from `specs.json` and
  `index.md`

#### Scenario: All discovered specs are kept
- **WHEN** `./gradlew generateMarkdownDocs` runs in a module with 20 spec classes (regardless of
  any `--tests` filter, which does not apply to this task)
- **THEN** no Markdown file, manifest entry or index entry of any of the 20 spec classes is removed

#### Scenario: Garbage collection is scoped to the current module's docs subfolder
- **WHEN** documentation is generated for module `:a` while the shared docs directory also
  contains a subfolder for module `:b`
- **THEN** only files inside module `:a`'s subfolder are eligible for deletion; module `:b`'s
  files are never touched by module `:a`'s run

#### Scenario: Manifest and index are rebuilt from surviving files
- **WHEN** `specs.json` or `index.md` contains entries for spec files that no longer exist and
  no longer correspond to a discovered spec class
- **THEN** the next documentation generation rewrites both files so they list exactly the surviving
  generated spec files plus the current specs
