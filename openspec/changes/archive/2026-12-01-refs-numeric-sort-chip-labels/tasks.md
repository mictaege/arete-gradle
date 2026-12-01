# Tasks

## 1. Numeric sort of reference-page filter groups

- [x] 1.1 Add a numeric-aware display sort in `groupRefLinks` (Refs.kt): when every value in a group parses via `toLongOrNull()`, order links by numeric value with lexicographic tie-break, else keep `compareTo`; apply to project groups, url-prefix fallback groups and the no-link group while leaving the LCP pre-grouping sort unchanged. Verify with new cases in `RefsGroupingTest.kt` (all-numerical, mixed fallback, fallback-group and no-link-group ordering) — `./gradlew test --tests RefsGroupingTest` passes.

## 2. Full label on spec-page reference chips

- [x] 2.1 Render `${link.label}` instead of `${link.value}` in the see-also ref chip of `spec.ftlh`. Verify by generating the report in `arete-gradle-test` (`./gradlew areteReport` there) and checking a spec page chip shows `<project><delimiter><value>` (plain value when project is blank).

## 3. Integration verification

- [x] 3.1 Run `./gradlew test` in arete-gradle and the arete-gradle-test end-to-end build; all tests pass and the generated `references.html` filter buttons are numerically ordered for numerical groups.
