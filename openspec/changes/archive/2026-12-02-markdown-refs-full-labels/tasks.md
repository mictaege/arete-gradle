# Tasks

## 1. Full ref labels in Markdown output and metadata

- [x] 1.1 Render `RefLink.label` instead of `value` in `refList`, inline step refs, `## Links`, YAML front matter and `specs.json` in MarkdownWriter.kt. Verify with `./gradlew test`.
- [x] 1.2 Validate against arete-gradle-test: generated spec files and specs.json show `arete-gradle-14`-style labels; project-less refs stay plain.
