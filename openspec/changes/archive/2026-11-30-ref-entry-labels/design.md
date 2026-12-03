# Design

## Context

`references.html` renders two kinds of ref UI: filter buttons (top bar) and entry-list chips
(`card-ref` divs inside `#specList`). Both currently show the raw `RefLink.value`. The filter
bar groups by `project`, so bare values are unambiguous there; the entries list mixes projects,
so chips need the project prefix. See proposal.md for motivation.

## Goals / Non-Goals

**Goals:**
- Entry-list chips show `<project><delimiter><value>` when `project` is non-blank.
- Delimiter is configurable per `@Ref`, default `-`.
- Java/Kotlin parity: arete-ktx `ref(...)` exposes the same attribute.

**Non-Goals:**
- Changing filter-button display text (stays the bare `value`).
- Changing the grouping logic (`groupRefLinks`) or spec-page chips in `spec.ftlh`.

## Decisions

- **Delimiter lives on `@Ref` as `String delimiter() default "-"`** — alongside the existing
  `project()` attribute, keeping all label-shaping attributes in one place. Alternative:
  a global plugin DSL setting; rejected because the delimiter is naturally per-tracker
  (e.g. `PROJ-123` vs `PROJ:123`) and per-ref keeps it local. Source-compatible: existing
  annotations get the default.
- **`RefLink` carries `delimiter` plus a computed full label** — `Refs.kt` `expandRefs()` maps
  `delimiter` from direct `@Ref`, `@Refs` container entries, and meta-annotated composed
  annotations (`toComposedRefLink` reads it from the meta `@Ref`, same as `url` and `project`).
  `RefLink` exposes a `label` (`project + delimiter + value` when `project` is non-blank, else
  `value`) used for both display and filtering.
- **Template renders display text and filter key separately** — `references.ftlh` shows
  `link.value` as button text but `link.label` in `data-ref` / `data-refs`, so the `?r=`
  parameter and click filtering key on the full label. Entry chips display `link.label`.
  Keeps presentation logic in the template where the rest of the markup lives.
- **Kotlin DSL**: `PlainRef(value, url, project, delimiter = "-")` and
  `ref(value, url, project, delimiter)` gain the parameter with a default, and the annotation
  map in `KtxDsl.kt` passes `delimiter` through. Backward compatible via default parameter.

## Risks / Trade-offs

- [Risk] Composed annotations whose meta `@Ref` omits `delimiter` silently fall back to `-`
  → acceptable: that is the documented default.
- [Risk] Blank `project` with a custom delimiter would render a dangling delimiter → mitigated
  by only joining when `project` is non-blank (spec scenario covers this).

## Migration Plan

No migration needed: the new annotation attribute has a default, so existing `@Ref` usages
compile and render unchanged. Entry chips simply gain the project prefix.

## Open Questions

None.
