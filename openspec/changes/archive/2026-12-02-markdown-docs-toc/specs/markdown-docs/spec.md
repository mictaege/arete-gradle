# Spec Delta

## ADDED Requirements

### Requirement: Markdown spec files contain a table of contents
Each generated Markdown file with at least two feature/scenario sections SHALL contain a "Contents" list after the spec title with anchor links to every feature and scenario heading. Files with a single section SHALL NOT contain a table of contents.

#### Scenario: TOC links all sections
- **WHEN** a spec has two features with one scenario each and Markdown documentation is generated
- **THEN** the file contains a Contents list with anchor links to both feature headings and both scenario headings

#### Scenario: Single-section file has no TOC
- **WHEN** a spec has exactly one scenario and no features and Markdown documentation is generated
- **THEN** no Contents list is rendered
