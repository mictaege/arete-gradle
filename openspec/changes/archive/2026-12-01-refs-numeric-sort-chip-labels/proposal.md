# Proposal

## Why

The references report page sorts ref filter buttons lexicographically, so purely numeric ref values render in the wrong order (1008 before 356). On spec pages, reference chips show only the bare `value` (e.g. `14`), while the references page entry list shows the full `<project><delimiter><value>` label — an inconsistent rendering of the same ref.

## What Changes

- Reference page filter groups sort numerically when every value in the group is numerical; mixed or non-numerical groups keep lexicographic ordering. Applies to all group kinds: project groups, url-prefix fallback groups, and the no-url group.
- Spec-page reference chips render `RefLink.label` (`<project><delimiter><value>`) instead of the bare `value`, matching the references page entry list. Refs without a project still render the plain value.

## Capabilities

### New Capabilities

(none)

### Modified Capabilities

- `refs`: numeric-aware ordering of reference-page filter groups and `<project><delimiter><value>` labels on spec-page reference chips.

## Impact

- `src/main/kotlin/com/github/mictaege/arete_gradle/Refs.kt` — numeric-aware comparator for group display order in `groupRefLinks` (display sort only; the LCP pre-grouping sort stays lexicographic).
- `src/main/resources/templates/spec.ftlh` — render `link.label` in the see-also ref chip.
- `src/test/kotlin/com/github/mictaege/arete_gradle/RefsGroupingTest.kt` — tests for numeric sort, mixed-group fallback, and all group kinds.
- No changes to `arete` or `arete-ktx`; report rendering only.
