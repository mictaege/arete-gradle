# Proposal

## Why

Agents need unambiguous, stable references to cite spec elements, and need to hop between related specs. Today anchors are implicit GitHub slugs of display names and cross-spec links only exist as proposed see-also rendering; refs to external trackers are not connected to spec-to-spec navigation.

## What Changes

- Expose each spec/scenario's stable unique id as an explicit HTML anchor in its heading, so agents can link to it deterministically.
- Render see-also and refs as a cross-link section per file, enabling agent navigation between specs and to external tickets.

## Capabilities

### Modified Capabilities
- `markdown-docs`: adds requirements for stable anchors and cross-link navigation

## Impact

- `MarkdownWriter.kt`; depends on the see-also rendering from `markdown-docs-tags-see-also`; validated against `arete-gradle-test`.
