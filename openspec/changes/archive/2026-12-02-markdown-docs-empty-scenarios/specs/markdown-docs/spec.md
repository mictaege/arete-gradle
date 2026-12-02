# Spec Delta

## ADDED Requirements

### Requirement: Sections without renderable content are omitted
A feature or scenario section that has no steps, refs, tags or other content after filtering SHALL NOT appear as a bare heading in the generated Markdown file.

#### Scenario: Empty scenario is omitted
- **WHEN** a `@Scenario` has no steps after disabled/variant filtering and Markdown documentation is generated
- **THEN** no heading for that scenario appears in the Markdown file

#### Scenario: Feature with no remaining scenarios is omitted
- **WHEN** all scenarios of a `@Feature` are omitted and Markdown documentation is generated
- **THEN** the feature heading does not appear either
