# AI use log

Tools: Claude (Anthropic) in the chat interface until 20.12.2026; Claude Code (Anthropic) in the repository from 25.12.2026.

| Date | Prompt (summary) | What the tool did | What I did with the result |
|------|------------------|-------------------|----------------------------|
| 20.12.2026 | Gave the project description (WorkTrack), the checklist for the 24 October pre-defense and the PA1 criteria. Asked for the PA1 materials: report, README, evidence of relevance, literature review, system and technology comparison, scope and success criteria. | Searched the web for sources and for features of Jibble, Connecteam, Buddy Punch and TimeCamp; drafted the report (Word), a README and this log. | Read and edited the text, opened the references by their DOI/URL, kept the scope and the technology choices that I had decided on. |
| 20.12.2026 | Gave the draft report, the draft README, the GitHub repository and the YouTrack link. Asked to fill in the placeholders, align the report with the repository and remove generic wording. | Filled the title page and Table 1 from my interview answers in `docs/evaluation/interview-transcripts.md`, changed task IDs from DIP to WT, fixed file paths, rewrote Appendix A from the repository branches, merged the two README versions. | Checked the filled-in data against my interviews and the supervisor review, added my group, reviewed the final README before the commit. |
| 20.12.2026 | Gave the PA1 assessment criteria and asked to check the report against them and to explain the Git tag. | Compared the report with each criterion, found the missing AI log and one reference that could not be found ([7]), explained the tag and the commands. | Verified reference [7], added this log to the repository, created tag `pa1`. |
| 25.12.2026 | "Help with this task draft the code for backenr/mobile", repeated for WT-13 to WT-21. For each task the tool showed a plan, I answered questions and approved it. | Wrote most of the backend and mobile draft code, the tests, migrations, diagrams and ADR-12 to ADR-19; help with the tests; updated YouTrack. | Chose the decisions for drafts, for example: no overnight shifts, break set by the administrator, wrote commit messages and pull request texts, changed drafted codes if something was wrong a rejected check-out keeps the time (I changed the proposal of the tool). Opened and merged the pull requests. |

Notes

- The interviews (Section 2.2 of the report) were collected by me in written form on 22–23.10.2026; the tool only summarised my anonymised answers.
- Competitor features were taken from public pages and reviews; checking them with trial accounts is a follow-up task in YouTrack.
