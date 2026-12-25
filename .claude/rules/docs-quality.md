---
paths: ["docs/**"]
---
# Documentation quality

## Sources and claims
- Never invent sources, authors, DOIs, quotes, statistics, legal articles, or features/prices of
  third-party systems.
- Verified claim: link plus access date, e.g. `([source](https://...), accessed 2026-12-25)`.
  Academic source: authors, year, title, venue, DOI or URL.
- Not checked against the primary source: mark `[UNVERIFIED]` at the claim or table cell.
  Remove the mark only after checking, and add the link and date.
- Prefer primary sources: official documentation, official legal texts, peer-reviewed papers.
  Secondary summaries of laws are not enough for legal claims.
- Systems comparison: every cell has a source with date or `[UNVERIFIED]`. Author judgement is
  labelled as such (as in docs/05, section 1).
- Interview evidence is cited as I1 to I5; no personal data.

## Requirements tables
Columns: `| ID | Requirement | Priority | Acceptance criterion | Evidence |`
- IDs: `FR-NN`, `NFR-NN`. Never renumber or reuse an ID; a dropped requirement becomes Won't
  with a short reason.
- Priority: MoSCoW (Must / Should / Could / Won't). Must = MVP.
- Acceptance criterion: observable and testable (input, expected result, numbers where possible).
- Evidence: `Verified (I1 to I5)`, `Partly verified`, or `Assumption`.
- A change of priority or criterion updates traceability (docs/06 section 7, docs/07 section 4)
  in the same PR.

## ADR style
- All ADRs live in `docs/05-technology-comparison.md`; numbering continues (next: ADR-14).
  Each new ADR also gets a row in the summary table (section 7).
- Structure: Status (Proposed / Accepted / Superseded by ADR-N) with date, Context (with FR/NFR IDs),
  Options (at least 2, table with + / ~ / −), Decision, Rationale, Trade-offs.
- Ratings are engineering judgement unless a source is given.
- Accepted ADRs are not rewritten; a new ADR supersedes them (after the student's OK).

## Style
- English, short sentences, no marketing language.
- Relative links; check that they resolve.
- Diagrams: PlantUML source in `diagrams/`, PNG and SVG export in `diagrams/exports/`,
  referenced from the relevant doc.
