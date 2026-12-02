# Spec Delta

## ADDED Requirements

### Requirement: Spec files start with YAML front matter
Each generated Markdown file SHALL begin with a YAML front-matter block delimited by `---` containing at least `id`, `module`, `package`, `class`, `tags`, `refs` and `seeAlso` keys, so agents can index the corpus without parsing Markdown prose.

#### Scenario: Front matter is parseable
- **WHEN** Markdown documentation is generated for a spec with tags and refs
- **THEN** the file starts with a `---`-delimited YAML block listing its id, module, package, class name, tags, refs and see-also entries

### Requirement: A machine-readable manifest lists all spec documents
The plugin SHALL write a `specs.json` file in the documentation directory containing one entry per generated spec with id, file path, module, package, class, tags, refs and see-also, merged across runs like `index.md`.

#### Scenario: Manifest merges specs from different modules
- **WHEN** one run documents `:java-specs` and a later run `:kotlin-specs`
- **THEN** `specs.json` contains entries for both modules

### Requirement: An agent-facing entry file describes the documentation format
The plugin SHALL write an `AGENTS.md` file in the documentation directory that states where the spec files live, the front-matter schema, and the manifest file, and describes the documentation as a summary of acceptance tests that acts as an entry point and context provider — not as the single source of truth, since it may diverge from the implementation when behavioral changes are not kept in sync.

#### Scenario: Entry file exists and references the manifest
- **WHEN** Markdown documentation is generated
- **THEN** `AGENTS.md` exists in the documentation directory and mentions `specs.json` and the per-file front matter
