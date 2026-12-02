# Proposal

## Why

The generated Markdown docs omit `@Tag` and `@SeeAlso` metadata that the HTML report renders, so the living documentation cannot be filtered by tag or navigated across related specs.

## What Changes

- Render `@Tag` values of the spec and its nested parts as a tags line/badges in the Markdown file.
- Render `@SeeAlso` references as Markdown links to the referenced spec's generated file (when resolvable) or as plain class references otherwise.

## Capabilities

### Modified Capabilities
- `markdown-docs`: adds requirements for tag and see-also rendering

## Impact

- `MarkdownWriter.kt` (tag and see-also rendering), validated against `arete-gradle-test` demo specs which already use `@Tag` and `@SeeAlso`.
