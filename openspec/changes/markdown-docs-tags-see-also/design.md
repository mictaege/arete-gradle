# Design

Extend `MarkdownWriter.kt` to walk tag and see-also metadata alongside the existing ref rendering. Tags render as a `Tags: a, b, c` line under each heading. See-also links resolve against the set of spec files generated in the current run (known after all specs are rendered, so see-also resolution happens in a second pass or via a pre-computed map of spec id to output path); unresolved references fall back to code-formatted class names.
