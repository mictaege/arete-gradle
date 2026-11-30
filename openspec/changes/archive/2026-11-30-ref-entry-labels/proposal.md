# Proposal

## Why

On the `references.html` report page, the entries list shows ref chips with only the raw ref
`value` (e.g. `4`, `5`, `14`). When multiple projects contribute refs (e.g. `arete` and
`arete-gradle`), the bare values are ambiguous in the list — the project context is only visible
in the filter bar above. The entries list should disambiguate by rendering `<project>-<value>`.

## What Changes

- The `@Ref` annotation (arete core) gains a `delimiter` attribute, default `"-"`, used to join
  `project` and `value` when rendering entry labels.
- `RefLink` in arete-gradle carries the delimiter; `expandRefs()` propagates it from `@Ref`
  (direct, container, and meta-annotated composed annotations).
- In `references.ftlh`, the entries-list chips (`card-ref`) render
  `<project><delimiter><value>` when `project` is non-blank, otherwise just `<value>`.
- Filtering keys on the full label: filter buttons still display only `<value>`, but their
  `data-ref` and the list items' `data-refs` carry `<project><delimiter><value>` (raw `<value>`
  when `project` is blank), and the `?r=` URL parameter expects the full label — so refs with
  the same value from different projects filter independently.
- The arete-ktx Kotlin DSL `ref(...)` / `PlainRef` gains a `delimiter` parameter (Java/Kotlin
  parity).

## Capabilities

### New Capabilities
- (none)

### Modified Capabilities
- `refs`: entries-list ref chips on `references.html` render as `<project><delimiter><value>`
  with a configurable delimiter on `@Ref` (default `-`); filtering (button `data-ref`, item
  `data-refs`, `?r=` parameter) keys on the same full label while button text stays `<value>`.

## Impact

- `arete`: `com.github.mictaege.arete.Ref` gains `delimiter()` (source-compatible, default value).
- `arete-gradle`: `Refs.kt` (`RefLink`, `expandRefs`, `toComposedRefLink`),
  `templates/references.ftlh` (`specCardContent` macro), `refs` spec delta.
- `arete-ktx`: `KtxDsl.kt` `PlainRef`/`ref(...)` gain `delimiter`.
- Consumers see the new attribute with a default, so existing annotations are unaffected.
