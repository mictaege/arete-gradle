# Spec Delta

## ADDED Requirements

### Requirement: Entry-list ref chips render as `<project><delimiter><value>`

The system SHALL render the ref chips in the entries list of `references.html` as
`<project><delimiter><value>` when the ref's `project` attribute is non-blank, and as the plain
`<value>` otherwise. The `<delimiter>` SHALL come from the `@Ref` annotation's `delimiter`
attribute, defaulting to `-`.

#### Scenario: Entry chip shows project, delimiter and value
- **WHEN** a step carries `@Ref(value = "4", project = "arete")` and the default delimiter
- **THEN** `references.html` renders the entry chip as `arete-4` in the entries list

#### Scenario: Custom delimiter
- **WHEN** a step carries `@Ref(value = "14", project = "arete-gradle", delimiter = ":")`
- **THEN** the entries-list chip renders as `arete-gradle:14`

#### Scenario: Blank project renders plain value
- **WHEN** a step carries `@Ref("PROJ-123")` without `project`
- **THEN** the entries-list chip renders as `PROJ-123` with no delimiter prefix

#### Scenario: Composed annotation inherits delimiter from meta `@Ref`
- **WHEN** `@GithubRef("16")` is used, where `@GithubRef` is meta-annotated with
  `@Ref(url = "...", project = "arete-gradle", delimiter = "#")`
- **THEN** the entries-list chip renders as `arete-gradle#16`

### Requirement: Ref filtering keys on the full `<project><delimiter><value>` label

The system SHALL key ref filtering on the full label `<project><delimiter><value>` (raw `<value>`
when `project` is blank): filter buttons SHALL display only `<value>` but carry the full label in
`data-ref`, list items SHALL carry the full label of each of their refs in `data-refs`, and the
`?r=` URL parameter SHALL expect the full label. This SHALL make refs with the same value from
different projects filter independently.

#### Scenario: Same value in different projects filters independently
- **WHEN** steps carry `@Ref(value = "4", project = "arete")` and
  `@Ref(value = "4", project = "arete-gradle")`
- **THEN** both filter buttons display `4`, but pressing the one under the `arete` group filters
  the list to only the specs carrying `arete-4`, and the one under `arete-gradle` to only those
  carrying `arete-gradle-4`

#### Scenario: URL parameter uses the full label
- **WHEN** `references.html` is opened with `?r=arete-4`
- **THEN** only specs carrying `@Ref(value = "4", project = "arete")` are shown

#### Scenario: Blank project filters by raw value
- **WHEN** `references.html` is opened with `?r=PROJ-123` for a ref without `project`
- **THEN** only specs carrying `PROJ-123` are shown
