# Proposal

## Why

The HTML report renders refs as `<project><delimiter><value>` (e.g. `arete-gradle-14`), but the
generated Markdown specs show only the bare value (`14`), so the same ref looks different in the
living documentation than in the report and refs with the same value from different projects are
ambiguous.

## What Changes

- Markdown ref rendering (spec-level `Refs:` lines, inline step refs, `## Links` section) uses the
  full `<project><delimiter><value>` label, falling back to the plain value when `project` is
  blank — matching the HTML report.
- The YAML front matter `refs` list and the `specs.json` manifest `refs` list use the same full
  labels.

## Capabilities

### Modified Capabilities

- `markdown-docs`: ref rendering in Markdown files and in the specs.json manifest uses full labels.

## Impact

- `MarkdownWriter.kt` (`refList`, `renderLinks`, `frontMatter`, `writeManifest`), validated with
  `./gradlew test` and against `arete-gradle-test`.
