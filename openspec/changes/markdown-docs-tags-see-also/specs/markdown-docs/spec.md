# Spec Delta

## ADDED Requirements

### Requirement: Markdown files render tags
Each generated Markdown file SHALL render the `@Tag` values of the spec and its nested parts (features, scenarios) as a visible tags list near the respective heading.

#### Scenario: Spec-level tags are rendered
- **WHEN** a `@Spec` class carries `@Tag("smoke")` and Markdown documentation is generated
- **THEN** the Markdown file contains `smoke` in a tags line under the spec title

#### Scenario: Scenario-level tags are rendered
- **WHEN** a `@Scenario` carries `@Tag("regression")` and Markdown documentation is generated
- **THEN** the scenario section contains `regression` in a tags list

### Requirement: Markdown files render see-also references as links
Each generated Markdown file SHALL render `@SeeAlso` references as Markdown links to the referenced spec's generated Markdown file when that file exists in the same documentation directory; otherwise as a plain code-formatted class name.

#### Scenario: See-also rendered as link to generated file
- **WHEN** a scenario has `@SeeAlso(OtherSpec.class)` and `OtherSpec`'s Markdown file is generated in the same run
- **THEN** the scenario section contains a Markdown link labeled with the other spec's display name pointing to the relative path of its file

#### Scenario: See-also without generated file falls back to class name
- **WHEN** a scenario has `@SeeAlso(ExternalSpec.class)` whose Markdown file is not generated
- **THEN** the scenario section contains the simple class name in code formatting, not a link
