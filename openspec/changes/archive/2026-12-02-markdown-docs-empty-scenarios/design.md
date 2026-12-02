# Design

In `MarkdownWriter.kt`, buffer each section's content and only write the heading when at least one content line exists. Apply bottom-up: scenarios first, then features.
