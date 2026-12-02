# Proposal

## Why

Longer spec documents are hard to navigate on GitHub or in an editor; a per-file table of contents linking to all feature and scenario sections improves review and reading.

## What Changes

- Each generated Markdown spec file SHALL contain a table of contents after the title linking to all feature and scenario headings, when the file has more than one section.

## Capabilities

### Modified Capabilities
- `markdown-docs`: adds requirement for a per-file table of contents

## Impact

- `MarkdownWriter.kt`, validated against `arete-gradle-test`.
