# Spec Delta

## ADDED Requirements

### Requirement: Narrative is rendered as clean prose
The narrative of a spec SHALL be rendered in the Markdown file as a single-level blockquote or plain paragraphs, without nested `> >` quoting and without leading `- ` bullet dashes on narrative lines.

#### Scenario: Narrative lines are not bullets
- **WHEN** a `@Narrative` contains multiple actor lines and Markdown documentation is generated
- **THEN** the narrative section contains each line as prose without a leading `- `

### Requirement: Step keyword is not duplicated
The bold Given/When/Then prefix of a step SHALL be omitted when the step text already starts with that keyword (case-insensitive), so the keyword appears exactly once.

#### Scenario: Keyword prefix suppressed for matching step text
- **WHEN** a step's text is `Given a registered traveler` and Markdown documentation is generated
- **THEN** the rendered line is `**Given** a registered traveler`, not `**Given** Given a registered traveler`

#### Scenario: Keyword prefix kept for non-matching step text
- **WHEN** a step's text is `a registered traveler exists` and Markdown documentation is generated
- **THEN** the rendered line is `**Given** a registered traveler exists`
