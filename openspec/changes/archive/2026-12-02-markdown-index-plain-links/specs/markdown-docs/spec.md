# Spec Delta

## MODIFIED Requirements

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
