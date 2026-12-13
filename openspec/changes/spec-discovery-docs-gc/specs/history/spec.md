# Spec Delta

## ADDED Requirements

### Requirement: History of renamed or deleted spec classes is garbage-collected based on discovery
History spec directories whose spec class was renamed or deleted SHALL be pruned so they no
longer appear in `HistoryStore.overview()` and the report's history page. Liveness SHALL be
determined by JUnit Platform discovery of the project's test classpath (unfiltered), NOT by
which specs ran in the current test execution. The spec class name SHALL be stored in each run's
`run.properties` going forward; existing history directories without class metadata SHALL NOT be
pruned.

#### Scenario: Renamed spec class drops out of the history overview
- **WHEN** a spec class is renamed and a subsequent test run stores history
- **THEN** the history directory of the old class hash is deleted and the class no longer appears
  in `HistoryStore.overview()` / `history.html`

#### Scenario: Deleted spec class drops out of the history overview
- **WHEN** a spec class is deleted and a subsequent test run stores history
- **THEN** its history directory is deleted and it no longer appears in the history overview

#### Scenario: Single-class test run keeps the other specs' history
- **WHEN** `./gradlew test --tests SingleSpec` runs in a project with 20 spec classes with stored
  history
- **THEN** no other spec's history directory is pruned, because all 20 classes are still
  discovered on the test classpath

#### Scenario: Legacy history directories without class metadata survive
- **WHEN** a history directory contains runs whose `run.properties` has no spec class name
- **THEN** the directory is never pruned by the discovery-based garbage collection
