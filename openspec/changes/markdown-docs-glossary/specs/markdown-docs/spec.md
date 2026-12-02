# Spec Delta

## ADDED Requirements

### Requirement: A glossary maps domain terms to specs
The plugin SHALL write a `glossary.md` in the documentation directory containing one entry per distinct domain term found in narratives (actor names and emphasized terms), each with the spec files that mention it. Entries SHALL be ordered alphabetically and merged across runs like `index.md`.

#### Scenario: Glossary entry links mentioning specs
- **WHEN** the narrative of two specs mentions the term `PaymentService` and Markdown documentation is generated
- **THEN** `glossary.md` contains a `PaymentService` entry linking both spec files

#### Scenario: Glossary is deterministic
- **WHEN** the same specs are documented in two runs without source changes
- **THEN** `glossary.md` is byte-identical between the runs
