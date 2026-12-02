# Spec Delta

## ADDED Requirements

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
