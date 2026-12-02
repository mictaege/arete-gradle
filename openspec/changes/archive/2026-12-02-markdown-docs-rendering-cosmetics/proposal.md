# Proposal

## Why

Two cosmetic defects hurt readability of the generated Markdown in diffs and on GitHub: the narrative renders as nested blockquotes with bullet dashes instead of clean prose, and steps print the Given/When/Then keyword twice when the step text already starts with it.

## What Changes

- Render the narrative as a single-level blockquote or plain prose paragraphs without leading bullet dashes.
- Suppress the bold step keyword when the step text already begins with the same keyword.

## Capabilities

### Modified Capabilities
- `markdown-docs`: adds requirements for narrative rendering and step keyword deduplication

## Impact

- `MarkdownWriter.kt` narrative and step rendering, validated against `arete-gradle-test`.
