# Design

In `MarkdownWriter.kt`: narrative lines are emitted as plain blockquote lines (`> text`) without bullet prefixes; for steps, compare the lowercased step text prefix against the keyword and drop the bold prefix when they match.
