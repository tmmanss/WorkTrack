# Standards and national requirements check

Only the free public samples of the standards were read (scope, definitions, table of contents), not the full paid text. The guidance
below is therefore a summary and its exact wording is `[UNVERIFIED]`. This is a check of applicability, not a claim of conformity.

## 1. ISO/IEC/IEEE 29148:2018 (requirements engineering)

Source: [public sample](https://cdn.standards.iteh.ai/samples/72089/62bb2ea1ef8b4f33a80d984f826267c1/ISO-IEC-IEEE-29148-2018.pdf), accessed 2026-12-25.

| Guidance | Applied to | Result |
|---|---|---|
| Verifiable requirement | FR-14, FR-22, NFR-06, NFR-09 | Each has a number or an observable result and a test ID ([09](09-verification-plan.md)) |
| Unambiguous, singular | FR-15, FR-17 | FR-15 names the exact statuses; FR-17 lists three cases of one rule |
| Traceable | All Must | Requirement to test (docs/09, section 3), to component (docs/07, section 4), to task and pull request |
| Consistent set | FR-15 and FR-20 | A gap was found by the supervisor (SV-02) and closed: FR-20 is Must |
| Not applied | Stakeholder and system specifications as separate documents | One developer and one system: one specification is enough |

## 2. ISO/IEC/IEEE 42010:2022 (architecture description)

Source: [public sample](https://cdn.standards.iteh.ai/samples/74393/fc7b7f103d8446a4b87a3261e31370d3/ISO-IEC-IEEE-42010-2022.pdf), accessed 2026-12-25.

| Stakeholder | Concern | View |
|---|---|---|
| Employee | What the system does with location | Use cases; check-in sequence |
| Administrator | Which marks need a decision and what follows | State of a mark; review sequence |
| Developer | Modules and data | Component and ER diagrams |
| Supervisor, committee | Scope and reasons | System context; ADR-1 to ADR-19 |
| Operator | What is installed where | Deployment diagram |

Not applied: a formal architecture framework and a model of correspondences; the table in docs/07, section 4 is used instead.

## 3. National requirements (Republic of Kazakhstan)

Text used: English translation of the laws on zakon.uchet.kz, accessed 2026-12-25. The official site adilet.zan.kz could not be read
automatically, so the wording must be compared with it. The list is **to be confirmed with the supervisor**.

| Rule | Effect on WorkTrack | Status |
|---|---|---|
| Labour Code No. 414-V, Art. 79: the employer records the working hours actually worked ([text](https://zakon.uchet.kz/eng/docs/K1500000414)) | FR-12, FR-13, FR-22: server time, worked time per session | Implemented |
| Same article: overtime, night work and days off are recorded separately | FR-24 (Should); overnight shifts are outside the MVP | Limitation |
| Law No. 94-V on personal data, Art. 7 and 8: collection with the consent of the person ([text](https://zakon.uchet.kz/eng/docs/Z1300000094)) | A consent or notice text before the first use of location | Open, before real users |
| Law No. 94-V, Art. 12: only necessary and sufficient data | NFR-05: location is read once per mark | Implemented |
| Law No. 94-V, Art. 12: storage in a database located in Kazakhstan, storage period ends with the purpose | Hosting and a retention period | Open, the prototype runs locally with test data |
