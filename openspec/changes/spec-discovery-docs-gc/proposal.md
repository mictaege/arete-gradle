# Proposal

## Why

Two related problems share one root cause: arete spec identity is the hash of the JUnit
uniqueId, which contains the class name, and nothing ever removes artifacts of a class that was
renamed or deleted.

1. Generating Markdown living documentation currently requires a full arete spec run, because the
   `MarkdownWriter` is driven by the JUnit Platform `TestExecutionListener` during test execution.
   Since arete specs are usually end-to-end tests, a full run can take hours. Teams want to
   regenerate documentation in seconds — e.g. in CI on every commit or locally during spec
   authoring — without waiting for test execution.
2. Renamed or deleted spec classes survive as orphaned artifacts: stale Markdown files,
   `specs.json`/`index.md` entries, and history directories (which feed `history.html`). Only the
   HTML report orphans too, but it lives in the build folder and is acceptable there. History
   survives `gradle clean` and Markdown docs are usually under version control, so those two must
   be garbage-collected. The trigger must NOT be "absent from the current run" — running a single
   spec class must not delete the history and docs of the other spec classes.

## What Changes

- Add a dedicated Gradle task `generateMarkdownDocs` that uses the JUnit Platform Launcher
  discovery-only mode (`launcher.discover()`) to build the test plan without executing any test
  bodies, feeds the discovered `TestIdentifier` tree into the existing `SpecificationPlan`, and
  calls `finishPlan()` so the existing `MarkdownWriter` pipeline produces identical Markdown output.
  The task runs independently of the `markdownDocs` DSL flag — it generates docs even when
  `markdownDocs = false`, because it is invoked explicitly by name.
- Extract the discovery-only mechanism into a shared helper (e.g. `SpecDiscovery`) that returns
  both the discovered `TestPlan` and the set of discovered spec classes. Both the
  `generateMarkdownDocs` task and the garbage collection use this one helper, so the "alive"
  definition cannot drift between them.
- Garbage-collect orphaned Markdown documentation: in `generateMarkdownDocs` (and at `finishPlan` when
  `markdownDocs = true`), delete generated `<Name>-<hash>.md` files in the current module's docs
  subfolder whose spec class was not discovered, and rebuild `specs.json` and `index.md` from the
  surviving files plus the current specs instead of merging old entries forward.
- Garbage-collect orphaned history: when history is saved, prune whole spec directories whose spec
  class was not discovered, so renamed/deleted classes drop out of `history.html` and
  `HistoryStore.overview()`. Legacy history directories without class metadata are left untouched.
- No changes to the `arete { }` extension DSL. No GC of the HTML report (build folder, cleanable
  at any time).

## Capabilities

### Modified Capabilities
- `markdown-docs`: New requirements — a `generateMarkdownDocs` Gradle task generates Markdown
  documentation from test-plan discovery without executing tests; orphaned Markdown files,
  manifest entries and index entries of renamed/deleted spec classes are removed.
- `history`: New requirement — history directories of renamed/deleted spec classes are pruned
  based on discovery, not on run participation.

## Impact

- `AretePlugin.kt`: register the new task, wire it to the Launcher discovery + SpecificationPlan.
- New `GenerateMarkdownDocsTask` class plus shared `SpecDiscovery` helper driving
  `LauncherFactory.openSession()` → `discover()` → walk `TestPlan` → `SpecificationPlan` →
  `finishPlan()`.
- `MarkdownWriter.kt`: replace merge-and-keep-stale manifest/index logic with rebuild-from-alive;
  delete orphaned `.md` files scoped to the current module's subfolder.
- `History.kt` / `HtmlWriter.kt`: prune spec directories whose class is not in the discovered set;
  store the spec class name in `run.properties` going forward (legacy dirs without it are never
  pruned).
- Kotlin DSL specs (`arete-ktx`) are fully discoverable — `AreteKtxEngine.discover()` builds the
  complete descriptor tree statically.
- Dynamic tests (`@Examples`, `@ExampleGrid`, `@ExampleCsv`): the dry-run enumerates individual
  example rows by invoking the `TestTemplateInvocationContextProvider` without executing test
  bodies, so generated Markdown matches full-run output including example rows.
- Garbage collection of orphaned Markdown docs and history is unconditional — no opt-in/opt-out
  flag in the DSL.
- `arete-gradle-test`: add a sample/integration check that `./gradlew generateMarkdownDocs`
  produces the same Markdown as a full test run, and that renaming/deleting a sample spec removes
  its Markdown file and history entries on the next run while a `--tests`-filtered run removes
  nothing.
