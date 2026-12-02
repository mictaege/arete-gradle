# Spec Delta

## ADDED Requirements

### Requirement: Markdown files render refs of nested parts at their sections
Each generated Markdown file SHALL render `@Ref` annotations of features, scenarios and steps as Markdown links within the corresponding section, in addition to spec-level refs at the top.

#### Scenario: Scenario-level ref is rendered in the scenario section
- **WHEN** a `@Scenario` carries `@Ref(value = "PROJ-7", url = "https://tracker.example.com/browse/{0}")` and Markdown documentation is generated
- **THEN** the scenario section contains a link labeled `PROJ-7` pointing to `https://tracker.example.com/browse/PROJ-7`

#### Scenario: Feature-level ref is rendered in the feature section
- **WHEN** a `@Feature` carries a `@Ref` and Markdown documentation is generated
- **THEN** the feature section contains the corresponding Markdown link
