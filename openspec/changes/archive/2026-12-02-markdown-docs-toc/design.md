# Design

In `MarkdownWriter.kt`, generate GitHub-style anchor links (lowercase, spaces to hyphens, punctuation stripped) from the same heading texts used for sections. Render the Contents list only when the section count exceeds one; ordering follows the deterministic section ordering already used.
