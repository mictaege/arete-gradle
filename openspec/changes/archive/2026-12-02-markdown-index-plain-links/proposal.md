# Proposal

## Why

Now that `specs.json` is the machine-readable manifest of all generated spec documents, the HTML
comments in `index.md` (`<!-- module=... package=... class=... -->`) are a redundant second
persistence format. Plain Markdown links keep `index.md` clean in diffs and on GitHub, and merging
can read `specs.json` as the single source of truth.

## What Changes

- `index.md` entries render as plain `- [Display Name](path)` links without HTML comments.
- Index merging reads previous entries from `specs.json`; the legacy HTML-comment format is still
  parsed as a fallback for documentation directories written before `specs.json` existed.

## Capabilities

### Modified Capabilities

- `markdown-docs`: the summary index page requirement changes to plain links and specs.json-based merging.

## Impact

- `MarkdownWriter.kt` (`writeIndex`/`readIndex`/`mergeEntries`), validated with `./gradlew test`
  and against `arete-gradle-test`.
