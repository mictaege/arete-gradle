# Proposal

## Why

The plugin currently overwrites `AGENTS.md` on every run whenever its content differs from the generated template. This prevents users from extending or customizing the file with project-specific guidance for AI agents — any manual edits are silently lost on the next build.

## What Changes

- `AGENTS.md` is written only when it does not already exist; an existing file is left untouched so users can extend or modify it.
- The generated content remains the same when the file is first created.

## Capabilities

### Modified Capabilities
- `markdown-docs`: The "agent-facing entry file" requirement changes from unconditional overwrite to write-once semantics.

## Impact

- `src/main/kotlin/com/github/mictaege/arete_gradle/MarkdownWriter.kt` — the `writeAgentsMd` method skips writing when `AGENTS.md` already exists.
