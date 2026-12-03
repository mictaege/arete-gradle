# Design

## Context

See proposal.md. `MarkdownWriter` renders refs via `refList` (spec/container `Refs:` lines),
inline on steps, in the `## Links` section, in the YAML front matter and in `specs.json` — all
using `RefLink.value`. The HTML report already uses `RefLink.label` (`<project><delimiter><value>`,
plain value when project is blank).

## Decisions

- **Switch all Markdown/manifest ref rendering from `value` to `label`.** One-line change per
  site; `label` already implements the fallback, so project-less refs are unchanged. Alternative:
  a separate display field — rejected, `label` is exactly the required format.

## Risks / Trade-offs

- [Refs with blank project] → unchanged output (plain value), no migration concern.
