# Tasks

## 1. Implementation

- [x] 1.1 Change `writeAgentsMd` in `MarkdownWriter.kt` to skip writing when `AGENTS.md` already exists (replace content comparison with existence check) and verify `./gradlew test` passes

## 2. Verification

- [x] 2.1 Add/adjust a test covering the preserve-existing behavior and verify it passes with `./gradlew test`
- [x] 2.2 Exercise the change end-to-end against `arete-gradle-test` and verify an existing `AGENTS.md` is not overwritten
