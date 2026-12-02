# Proposal

## Why

AI agents consuming the generated Markdown specs have to parse prose to learn what a spec is; the only structured metadata today is hidden in HTML comments in index.md. Giving agents a parseable per-file header, a corpus manifest, and an entry file makes the system under test machine-discoverable.

## What Changes

- Each generated spec Markdown file starts with a YAML front-matter block (id, module, package, class, tags, refs, seeAlso).
- The plugin writes a machine-readable `specs.json` manifest in the documentation directory listing every generated spec with its metadata and file path.
- The plugin writes an agent-facing entry file (`AGENTS.md`) in the documentation directory describing the format, front-matter schema, and manifest location.

## Capabilities

### Modified Capabilities
- `markdown-docs`: adds requirements for front matter, manifest, and entry file

## Impact

- `MarkdownWriter.kt` and the doc-generation entry point in `AretePlugin.kt`; validated against `arete-gradle-test`.
