# Proposal

## Why

Scenarios without rendered steps currently appear as bare headings in the Markdown output (e.g. "## Scenario: Booking Process Interrupted" with no content), which looks like a rendering bug in living documentation.

## What Changes

- A scenario/feature section with no renderable content SHALL be omitted from the Markdown file, or explicitly marked as having no documented steps.

## Capabilities

### Modified Capabilities
- `markdown-docs`: adds requirement for empty-section handling

## Impact

- `MarkdownWriter.kt` section rendering, validated against `arete-gradle-test` (BookingProcessSpec has an empty scenario).
