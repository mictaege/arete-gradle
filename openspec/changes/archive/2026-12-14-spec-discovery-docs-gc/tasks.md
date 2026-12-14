# Tasks

## 1. Shared Discovery Helper

- [x] 1.1 Create `SpecDiscovery` helper wrapping `LauncherFactory.openSession()` →
  `discover()` with an UNFILTERED request, returning the discovered `TestPlan` plus the set of
  discovered spec classes, and verify it compiles with `./gradlew compileKotlin`
- [x] 1.2 Add a unit test that `SpecDiscovery` finds all spec classes of a sample module even
  when a JUnit include filter would limit execution to one class

## 2. Core Task Implementation

- [x] 2.1 Create `GenerateMarkdownDocsTask` class that uses `SpecDiscovery` to build the test plan
  without executing tests, and verify the task class compiles with `./gradlew compileKotlin`
- [x] 2.2 Wire the discovered `TestPlan` tree into `SpecificationPlan.add(...)` for each
  `TestIdentifier` node (mirroring `AreteTestListener.executionStarted` logic), then call
  `finishPlan()`, and verify with a unit test that a discovered plan produces the same
  `SpecificationPlan` structure as a simulated execution
- [x] 2.2a For `@TestTemplate` nodes (`@Examples`/`@ExampleGrid`/`@ExampleCsv`), invoke the
  `TestTemplateInvocationContextProvider` to enumerate individual example rows and feed them into
  the plan without executing test bodies, and verify with a unit test that the rows match a
  simulated execution
- [x] 2.3 Register the `generateMarkdownDocs` task in `AretePlugin.apply()` (independent of the
  `markdownDocsDir` from the extension, and verify `./gradlew tasks --group arete` lists it

## 3. Markdown Garbage Collection

- [x] 3.1 In `MarkdownWriter`, replace the merge-and-keep-stale logic in `writeManifest`/`mergeEntries`
  with a rebuild of `specs.json` and `index.md` from surviving generated files plus current specs
- [x] 3.2 Delete `<Name>-<hash>.md` files in the current module's docs subfolder whose spec class
  is not in the discovered set (GC runs in `generateMarkdownDocs` and at `finishPlan` when
  and verify with a unit test that a renamed class removes the old file
- [x] 3.3 Verify with a unit/integration test that a `--tests SingleSpec` run removes nothing

## 4. History Garbage Collection

- [x] 4.1 Store the spec class name in `run.properties` when `HistoryStore.save` writes a run
- [x] 4.2 Add a prune step to `HistoryStore` that deletes spec directories whose stored spec class
  is not in the discovered set (legacy directories without class metadata are never pruned), and
  verify with a unit test that renamed/deleted classes drop out of `overview()`
- [x] 4.3 Verify with a unit test that a single-class run keeps all other specs' history directories

## 5. Verification

- [x] 5.1 Add integration check in `arete-gradle-test` that `./gradlew generateMarkdownDocs`
  produces Markdown files, and verify `./gradlew generateMarkdownDocs` runs in arete-gradle-test
- [x] 5.2 Add integration check comparing dry-run output to full `./gradlew test` output
  (spec structure and example rows identical), and verify both runs produce
  matching Markdown for a sample spec with dynamic examples
- [x] 5.3 Add integration check in `arete-gradle-test` that renaming/deleting a sample spec removes
  its Markdown file and history entries on the next run
- [x] 5.4 Run `./gradlew test` in arete-gradle and verify all existing tests pass

## 6. Implementation-Phase Fixes (reconciled with the built result)

- [x] 6.1 Bytecode-level discovery for Java specs (`BytecodeDiscovery` + `ClassFileParser`,
  superclass walk for inherited members incl. correct declaring class for `order` keys) instead
  of Launcher discovery; ktlx specs via the arete-ktx engine; task input = union of ALL Test
  task classpaths
- [x] 6.2 Example-row enumeration via one shared child-first `providerLoader`; 1s timeout per
  `srcMethod` template; failure renders `- *Examples not available*`
- [x] 6.3 `markdownDocs` DSL flag removed; `MarkdownWriter` no longer a test-run writer
- [x] 6.4 Deterministic rendering: order-key sort tie-broken by `displayName`; TOC links use the
  unique `<a id>` anchor; explicit `desc` is the heading, no duplicate description line
- [x] 6.5 Manifest/index GC also drops current-module entries of undiscovered classes
- [x] 6.6 arete-ktx: consecutive same-type step counting; display name no longer duplicated into
  annotation `desc`
- [x] 6.7 Verified against arete-gradle-test (Java+Kotlin byte-parity) and ologis (all 4 jitter
  flavours Ati/Bmx/Dba/Mpk: index/manifest consistent, TOC links valid, ordering correct)
