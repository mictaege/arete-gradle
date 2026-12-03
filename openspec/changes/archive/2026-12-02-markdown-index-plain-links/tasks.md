# Tasks

## 1. Plain index entries with specs.json-based merging

- [x] 1.1 Change `writeIndex` in MarkdownWriter.kt to render plain `- [name](path)` entries without HTML comments. Verify with `./gradlew test --tests MarkdownWriterTest`.
- [x] 1.2 Change `readIndex` to read previous entries from `specs.json` first, falling back to legacy HTML-comment parsing when `specs.json` is absent. Verify with `./gradlew test --tests MarkdownWriterTest`.
- [x] 1.3 Validate end-to-end in arete-gradle-test: run both spec modules, confirm `index.md` has no HTML comments and still lists both modules. `./gradlew test` in arete-gradle passes.
