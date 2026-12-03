# Design

## Context

`MarkdownWriter.writeAgentsMd` currently compares the existing `AGENTS.md` content with the generated template and overwrites the file whenever they differ. This destroys any user customizations. See proposal.md for motivation.

## Goals / Non-Goals

**Goals:**
- Write `AGENTS.md` only on first generation; never overwrite an existing file.

**Non-Goals:**
- Merging user content with template updates.
- Configurable overwrite behavior.

## Decisions

- **Write-once semantics**: Replace the content comparison (`if (file.exists() && file.readText() == content) return`) with a simple existence check (`if (file.exists()) return`). This is the minimal change and gives users full control over the file once it exists.
- **No merge strategy**: Attempting to merge template updates with user edits would add complexity without clear benefit. Users who want template updates can delete the file and let it regenerate.

## Risks / Trade-offs

- [Users won't get template improvements automatically] → Documented behavior; users can delete and regenerate.
