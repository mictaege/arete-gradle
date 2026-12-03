# Spec Delta

## ADDED Requirements

### Requirement: Headings carry stable unique-id anchors
Each spec, feature and scenario heading SHALL contain an explicit HTML anchor (`<a id="...">` or heading-id syntax) derived from the element's unique id, so links remain stable when display names change.

#### Scenario: Anchor survives display-name change
- **WHEN** a scenario's display name is renamed between two runs
- **THEN** its anchor id in the Markdown file is unchanged because it is derived from the unique id, not the display name
