# Design

## Context

See proposal.md. `MarkdownWriter.writeIndex` renders `index.md` entries with HTML comments;
`readIndex` parses them back for merging across runs. `specs.json` (added by
markdown-docs-agent-metadata) already stores id/path/module/package/class per spec and is merged
the same way.

## Goals / Non-Goals

**Goals:** plain link lines in `index.md`; single merge source of truth (`specs.json`).

**Non-Goals:** changing the grouping/ordering of the index; changing `specs.json` itself; deleting
support for reading legacy comment-based indexes.

## Decisions

- **Merge reads `specs.json` first, falls back to legacy HTML comments.** Keeps existing report
  directories mergeable without a migration step. Alternative: drop legacy parsing entirely —
  rejected, it would orphan entries in pre-specs.json doc dirs.
- **Entries render as `- [displayName](path)` only.** The display name and path carry all
  information the index shows; module/package/class remain grouping keys recoverable from
  specs.json.

## Risks / Trade-offs

- [Hand-edited index.md without specs.json] → legacy comment parsing still applies; plain
  hand-added links without comments are dropped on merge, same as before for malformed lines.
