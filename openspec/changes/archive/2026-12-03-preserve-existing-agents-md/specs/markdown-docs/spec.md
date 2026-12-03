# Spec Delta

## MODIFIED Requirements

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
