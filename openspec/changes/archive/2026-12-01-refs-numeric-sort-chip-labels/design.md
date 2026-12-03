# Design

## Context

See proposal.md for motivation. `groupRefLinks` in `Refs.kt` builds the reference-page filter
groups; today every group's links are ordered with `RefLink.compareTo` (lexicographic by
project, url, value), so numeric values like `1008` sort before `356`. On spec pages,
`spec.ftlh` renders the see-also ref chip with `${link.value}` while `references.ftlh` renders
entry chips with `${link.label}` (`<project><delimiter><value>`, plain value when project is
blank).

## Goals / Non-Goals

**Goals:**
- Numeric ordering of filter buttons when all values in a group are numerical, for all three
  group kinds (project, url-prefix fallback, no-link).
- Spec-page chips render the same full label as the references-page entry list.

**Non-Goals:**
- Changing the grouping itself (which refs land in which group) — only display order changes.
- Changing filter semantics (`data-ref` keys stay the full label).
- Any change in `arete` or `arete-ktx`; report rendering only.

## Decisions

- **Numeric-aware comparator applied at group construction, not at pre-grouping sort.**
  The url-prefix fallback grouping is an adjacent-LCP walk over the lexicographically sorted
  link list; reordering that pre-sort numerically could change group membership. So the
  existing sorts that feed grouping stay untouched, and each `RefGroup`'s link list is
  re-sorted for display: if every value in the group parses via `toLongOrNull()`, sort by
  numeric value (ties broken lexicographically); otherwise keep `compareTo`. Alternative
  considered: a global numeric-aware `compareTo` on `RefLink` — rejected because it would
  also affect the LCP pre-grouping walk and could merge/split groups differently.
- **Mixed groups fall back wholesale to lexicographic**, per the confirmed scope: the check is
  "all values numerical", not per-value coercion.
- **Chip text switches from `value` to `label` in `spec.ftlh`.** `RefLink.label` already
  implements `<project><delimiter><value>` with plain-value fallback, so refs without a
  project render unchanged. Alternative considered: duplicating label logic in the template —
  rejected; the model property already exists and is used by `references.ftlh`.

## Risks / Trade-offs

- [Very large numeric values overflow `Long`] → `toLongOrNull()` returns null for values
  beyond Long range, so such groups silently fall back to lexicographic ordering; acceptable
  for issue/ticket ids.
- [Negative or decimal-looking values] → only pure integer values (optional sign) count as
  numerical; decimals like `1.5` stay lexicographic.

## Migration Plan

Not applicable — report-only rendering change, backward compatible; existing reports simply
render in the improved order on the next run.
