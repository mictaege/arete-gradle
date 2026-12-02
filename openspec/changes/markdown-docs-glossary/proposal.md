# Proposal

## Why

Narratives name the domain actors and terms of the system under test (Traveler, Accommodation, PaymentService), but an AI agent has to infer the vocabulary by reading every spec. A generated glossary gives agents the domain vocabulary up front.

## What Changes

- The plugin SHALL generate a `glossary.md` in the documentation directory mapping domain terms (actors and emphasized narrative terms) to their description and the spec files that use them.

## Capabilities

### Modified Capabilities
- `markdown-docs`: adds requirement for glossary generation

## Impact

- `MarkdownWriter.kt` / doc-generation pass over all narratives; validated against `arete-gradle-test`.
