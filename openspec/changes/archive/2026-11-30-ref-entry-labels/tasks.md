# Tasks

## 1. Core annotation (arete)

- [x] 1.1 Add `String delimiter() default "-"` to `com.github.mictaege.arete.Ref` in
  ~/projects/arete — verify with `./gradlew test` in arete (existing Ref tests still pass).

## 2. Plugin model (arete-gradle)

- [x] 2.1 Add `delimiter: String = "-"` and a computed `label` to `RefLink`, propagate
  `delimiter` in `expandRefs()` / `toComposedRefLink()` in `Refs.kt` — verify with
  `./gradlew test` (extend `RefsGroupingTest` with delimiter/label cases).

## 3. Report template (arete-gradle)

- [x] 3.1 In `templates/references.ftlh`, render entry chips as `link.label`; filter buttons
  display `link.value` but use `link.label` for `data-ref`, `data-refs`, and the `?r=` parameter
  — verify with `./gradlew test` and by generating the report in arete-gradle-test and
  inspecting `references.html`.

## 4. Kotlin DSL parity (arete-ktx)

- [x] 4.1 Add `delimiter: String = "-"` to `PlainRef` and `ref(...)` in `KtxDsl.kt`, pass it
  into the `Ref`/`Refs` annotation map — verify with `./gradlew test` in arete-ktx.

## 5. Integration check

- [x] 5.1 Run arete-gradle-test end-to-end (`./gradlew areteReport` there) and confirm entry
  chips show `arete-4`, `arete-gradle-14` etc. while filter buttons still show bare values.
