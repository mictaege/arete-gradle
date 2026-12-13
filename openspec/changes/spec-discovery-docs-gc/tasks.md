# Tasks

## 1. Shared Discovery Helper

- [ ] 1.1 Create `SpecDiscovery` helper wrapping `LauncherFactory.openSession()` →
  `discover()` with an UNFILTERED request, returning the discovered `TestPlan` plus the set of
  discovered spec classes, and verify it compiles with `./gradlew compileKotlin`
- [ ] 1.2 Add a unit test that `SpecDiscovery` finds all spec classes of a sample module even
  when a JUnit include filter would limit execution to one class

## 2. Core Task Implementation

- [ ] 2.1 Create `GenerateMarkdownDocsTask` class that uses `SpecDiscovery` to build the test plan
  without executing tests, and verify the task class compiles with `./gradlew compileKotlin`
- [ ] 2.2 Wire the discovered `TestPlan` tree into `SpecificationPlan.add(...)` for each
  `TestIdentifier` node (mirroring `AreteTestListener.executionStarted` logic), then call
  `finishPlan()`, and verify with a unit test that a discovered plan produces the same
  `SpecificationPlan` structure as a simulated execution
- [ ] 2.2a For `@TestTemplate` nodes (`@Examples`/`@ExampleGrid`/`@ExampleCsv`), invoke the
  `TestTemplateInvocationContextProvider` to enumerate individual example rows and feed them into
  the plan without executing test bodies, and verify with a unit test that the rows match a
  simulated execution
- [ ] 2.3 Register the `generateMarkdownDocs` task in `AretePlugin.apply()` (independent of the
  `markdownDocs` DSL flag), passing `markdownDocsDir`/`markdownDocsModule` via system properties
  as the test-task path does, and verify `./gradlew tasks --group arete` lists it

## 3. Markdown Garbage Collection

- [ ] 3.1 In `MarkdownWriter`, replace the merge-and-keep-stale logic in `writeManifest`/`mergeEntries`
  with a rebuild of `specs.json` and `index.md` from surviving generated files plus current specs
- [ ] 3.2 Delete `<Name>-<hash>.md` files in the current module's docs subfolder whose spec class
  is not in the discovered set (GC runs in `generateMarkdownDocs` and at `finishPlan` when
  `markdownDocs = true`), and verify with a unit test that a renamed class removes the old file
- [ ] 3.3 Verify with a unit/integration test that a `--tests SingleSpec` run removes nothing

## 4. History Garbage Collection

- [ ] 4.1 Store the spec class name in `run.properties` when `HistoryStore.save` writes a run
- [ ] 4.2 Add a prune step to `HistoryStore` that deletes spec directories whose stored spec class
  is not in the discovered set (legacy directories without class metadata are never pruned), and
  verify with a unit test that renamed/deleted classes drop out of `overview()`
- [ ] 4.3 Verify with a unit test that a single-class run keeps all other specs' history directories

## 5. Verification

- [ ] 5.1 Add integration check in `arete-gradle-test` that `./gradlew generateMarkdownDocs`
  produces Markdown files, and verify `./gradlew generateMarkdownDocs` runs in arete-gradle-test
- [ ] 5.2 Add integration check comparing dry-run output to full `./gradlew test` output
  (spec structure and example rows identical), and verify both runs produce
  matching Markdown for a sample spec with dynamic examples
- [ ] 5.3 Add integration check in `arete-gradle-test` that renaming/deleting a sample spec removes
  its Markdown file and history entries on the next run
- [ ] 5.4 Run `./gradlew test` in arete-gradle and verify all existing tests pass
