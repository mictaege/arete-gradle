# Spec Delta

## ADDED Requirements

### Requirement: Reference-page filter groups sort numerically when all values are numerical

The filter buttons of a group on `references.html` SHALL be ordered numerically by their `value`
when every value in that group parses as a number; groups with at least one non-numerical value
SHALL keep the default lexicographic ordering. This SHALL apply to all group kinds: project
groups, longest-common-prefix url fallback groups, and the no-link group.

#### Scenario: All-numerical project group sorts numerically
- **WHEN** a project group contains refs with values `1008`, `356`, `429` and `1147`
- **THEN** the filter buttons render in the order `356`, `429`, `1008`, `1147`

#### Scenario: Mixed group falls back to lexicographic ordering
- **WHEN** a group contains refs with values `1008`, `356` and `PA-3`
- **THEN** the filter buttons render in lexicographic order (`1008`, `356`, `PA-3`)

#### Scenario: Numerical sorting applies to url-prefix fallback groups
- **WHEN** refs without a `project` resolve to urls under one common prefix with values `20`, `3`, `100`
- **THEN** the group's filter buttons render in the order `3`, `20`, `100`

#### Scenario: Numerical sorting applies to the no-link group
- **WHEN** refs without `project` and without `url` have values `10`, `2`, `1`
- **THEN** the no-link group's filter buttons render in the order `1`, `2`, `10`

## MODIFIED Requirements

### Requirement: References render on spec pages below the see-also links

The system SHALL render the references declared on a step in `spec.ftlh` directly below the
`step.hasSeeAlsoRefs` block, as real HTML (no placeholder pass): an `<a class="see-also">` with a
`see-also-icon` rendering the bookmark icon (not the external-link icon),
`target="_blank"` when a url is present, and the full
`<project><delimiter><value>` label as link text (the plain `value` when `project` is blank),
matching the entry-list chips on `references.html`.

#### Scenario: Link with resolved url
- **WHEN** a spec page is generated for a step with `@GithubRef("14")`, where `@GithubRef` is
  meta-annotated with `@Ref(url = "https://github.com/mictaege/arete-gradle/issues/{0}", project = "arete-gradle")`
- **THEN** the page contains
  `<a href="https://github.com/mictaege/arete-gradle/issues/14" target="_blank" class="see-also">`
  with `<i class="see-also-icon"></i>` and text `arete-gradle-14`

#### Scenario: Reference without url
- **WHEN** a step has `@Ref("PROJ-123")` without url and without `project`
- **THEN** the anchor is rendered without `href`, showing `PROJ-123`
