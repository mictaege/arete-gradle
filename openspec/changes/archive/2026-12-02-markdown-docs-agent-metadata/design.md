# Design

In `MarkdownWriter.kt`, prepend a YAML front-matter block built from the spec's unique id and metadata already available to the writer. The manifest is accumulated alongside the existing `index.md` merge logic and written as JSON at the end of the run. `AGENTS.md` is a static template with the documentation directory and schema filled in.
