# Changelog

## 2026.11

- Markdown living docs: never overwrite an existing `AGENTS.md` so users can extend it
- Markdown living docs: cosmetics, nested refs, tags/see-also, anchors, TOC, agent metadata, plain index, full ref labels
- Render ref entry chips and filtering as `<project><delimiter><value>`
- Numeric sort of ref filter groups; full labels and bookmark icon on spec-page ref chips
- Filter hidden steps and sort children deterministically in MarkdownWriter

## 2026.10

- Fix cross-family dependency versions: reference shared version via project.version instead of hardcoded literals (2026.9 POMs pointed at 2026.8)

# Changelog

## 2026.9

- Render `@Ref` references as links on specification pages
- Render `references.html` report page grouped by `Ref#project`
- Treat `@Ref` url without `{0}` as prefix when resolving links
- Render `are-attach` step attachments and `arete-narrative-attach` narrative attachments in the HTML report
- Support arete-ktx Kotlin DSL spec nodes (ClassSource with KtxNodeRegistry metadata)
- Add opt-in Markdown living documentation writer (markdownDocs)
