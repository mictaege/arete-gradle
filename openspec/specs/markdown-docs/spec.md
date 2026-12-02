# markdown-docs Specification

## Purpose

Lets teams keep arete specs as version-controlled Markdown living documentation that humans can review in diffs and AI agents can query, independent of test execution outcomes.

## Requirements

### Requirement: Markdown documentation is generated per spec class
The arete Gradle plugin SHALL write one Markdown file per `@Spec` class into the configured documentation directory when Markdown documentation is enabled.

#### Scenario: One file per spec class
- **WHEN** an arete spec run contains three `@Spec` classes and `markdownDocs` is `true`
- **THEN** exactly three Markdown files are written, one per spec class, into a one-level subfolder of `markdownDocsDir` named after the module (flat within a module, no deeper folder structure)

#### Scenario: File names are unique per spec class
- **WHEN** two `@Spec` classes share the same simple class name in different packages
- **THEN** each gets its own file named `<SimpleName>-<hash>.md`, where `<hash>` is a short deterministic suffix of the spec's unique id, so no collision occurs

#### Scenario: Disabled by default writes nothing
- **WHEN** an arete spec run executes and `markdownDocs` is not set (default `false`)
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
The plugin SHALL maintain an `index.md` in the documentation directory that links every generated spec file, grouped and ordered by module, then package, then class name. Entries from previous runs of other modules SHALL be preserved and merged with the current run's specs.

#### Scenario: Index merges specs from different modules
- **WHEN** one test run documents the specs of module `:java-specs` and a later run those of `:kotlin-specs`
- **THEN** `index.md` contains both modules as `##` sections ordered by module name, each with `###` package sections and one link per spec class

### Requirement: Documentation directory is configurable
The output directory SHALL default to `docs/specs` under the root project and SHALL be overridable via the `markdownDocsDir` property of the `arete` extension.

#### Scenario: Custom directory is used
- **WHEN** `arete { markdownDocs = true; markdownDocsDir = File("documentation/specs") }` is configured
- **THEN** Markdown files are written to `documentation/specs` instead of `docs/specs`
