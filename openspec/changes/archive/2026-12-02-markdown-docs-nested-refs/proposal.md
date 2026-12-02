# Proposal

## Why

The markdown-docs spec promises `@Ref` rendering for "the spec and its nested parts", but generated output only shows spec-level refs; refs on features, scenarios or steps are silently dropped.

## What Changes

- Render `@Ref` annotations on features, scenarios and steps at their respective sections in the Markdown file, not only at the spec top.

## Capabilities

### Modified Capabilities
- `markdown-docs`: adds requirement for nested ref rendering

## Impact

- `MarkdownWriter.kt` ref rendering, validated against `arete-gradle-test`.
