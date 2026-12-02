# Spec Delta

## ADDED Requirements

### Requirement: Headings carry stable unique-id anchors
Each spec, feature and scenario heading SHALL contain an explicit HTML anchor (`<a id="...">` or heading-id syntax) derived from the element's unique id, so links remain stable when display names change.

#### Scenario: Anchor survives display-name change
- **WHEN** a scenario's display name is renamed between two runs
- **THEN** its anchor id in the Markdown file is unchanged because it is derived from the unique id, not the display name

### Requirement: Markdown files contain a cross-link section
Each generated Markdown file SHALL contain a "Links" section listing see-also spec links (relative paths) and ref links (resolved URLs), so an agent can traverse from one spec to related specs and tickets.

#### Scenario: Links section lists see-also and refs
- **WHEN** a spec has one `@SeeAlso` to a generated spec and one `@Ref` and Markdown documentation is generated
- **THEN** the file's Links section contains the relative link to the see-also file and the resolved ref URL
