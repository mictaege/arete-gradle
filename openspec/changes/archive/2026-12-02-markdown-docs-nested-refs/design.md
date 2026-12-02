# Design

In `MarkdownWriter.kt`, emit a `Refs: ...` line at each heading level (feature, scenario, step) that has refs, reusing the existing spec-level ref link formatting. Step-level refs render inline after the step text.
