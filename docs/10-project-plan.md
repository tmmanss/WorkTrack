# Project plan and risks

Data date: 25.12.2026. Individual project: the student owns every task and risk. Effort is in hours.

## 1. Milestones

| Milestone | Date | Content |
|---|---|---|
| Pre-Defense 1 | 24.10.2026, done | Analysis, requirements, architecture, prototype, verification plan |
| PA1 | 20.12.2026, done (tag `pa1`) | Problem definition and related work |
| PA2 and MTR | Weeks 4 and 5, exact dates in Moodle | Specification, design, working core scenario |
| Web panel | End of week 9 | Employees, workplaces, schedules, review, attendance, reports |
| Final version | End of week 10 | Tests, evaluation report, documentation, demonstration |

Week 5 is taken as 21 to 27.12.2026 (the week of the MTR). Moodle dates have priority.

## 2. Weekly plan

Capacity: 15 hours per week (150 hours in 10 weeks, PA1).

| Week | Dates | Tasks | Estimate, h | Result |
|---|---|---|---|---|
| 1 to 4 | until 20.12.2026 | WT-1 to WT-12 | 35 (PA1 plan) | Analysis, design, prototype, PA1 |
| 5 | 21 to 27.12 | WT-13 to WT-20, WT-21; PA2 and MTR reports | 82 (WT-21 and reports were not estimated) | Core scenario works |
| 6 | 28.12 to 03.01 | WT-20 check on a phone and field test EXP-3 (5), WT-22 attendance and statistics API (10) | 15 | FR-27, FR-28 on the server |
| 7 | 04 to 10.01 | Organization settings FR-03 (5), history screen FR-26 (4), web panel: project, login (6) | 15 | All Must functions on the server |
| 8 | 11 to 17.01 | Web panel: employees, workplaces, schedules (10), review queue (5) | 15 | Administrator works without Swagger |
| 9 | 18 to 24.01 | Web panel: attendance and reports (8), load test EXP-5 (3), threat model and login rate limit (4) | 15 | MVP complete |
| 10 | 25 to 31.01 | End-to-end and usability checks (6), final report and demonstration (8), reserve (1) | 15 | Final version |

Remaining effort: 75 hours. Tasks without a WT number are created in YouTrack at the start of their week.

Dependencies: WT-22 before the web reports; FR-03 before the settings page; web login before all web pages; phone check before EXP-3;
MVP complete before end-to-end checks.

## 3. Progress, 25.12.2026

| Task | Estimate, h | Due in YouTrack | Accepted |
|---|---|---|---|
| WT-13 Dev setup | 8 | 30.12.2026 | 25.12, 04:08 |
| WT-14 Database schema | 6 | 03.01.2027 | 25.12, 04:46 |
| WT-15 Authentication | 12 | 10.01.2027 | 25.12, 05:10 |
| WT-16 Admin API | 10 | 15.01.2027 | 25.12, 05:26 |
| WT-17 Check-in/out API | 14 | 21.01.2027 | 25.12, 05:41 |
| WT-18 Worked time | 8 | 24.01.2027 | 25.12, 06:00 |
| WT-19 Flutter login | 10 | 31.01.2027 | 25.12, 06:18 |
| WT-20 Check-in screen | 14 | 07.02.2027 | Merged, phone check open: counted as 0 |
| WT-21 Review of marks | not estimated | none | 25.12, 07:09, not counted |

| Measure | Value | Explanation |
|---|---|---|
| Planned value (PV) | 0 h | No task was due by 25.12 |
| Earned value (EV) | 68 h, 204,000 KZT | WT-13 to WT-19 |
| Actual cost (AC) | more than 8 h, more than 24,000 KZT | Student's estimate; hours were not logged |
| Schedule variance (EV - PV) | +68 h | Ahead of the due dates |
| Cost variance (EV - AC) | less than +60 h, less than +180,000 KZT | Upper limit, because AC is a lower limit |
| Velocity | 68 h of estimates in one iteration | One data point, not used as a forecast |

Rate: 3,000 KZT per hour, an assumption for the calculation; nobody is paid. The estimates were made for manual work, while most code was
drafted with Claude Code ([ai-log.md](ai-log.md)). The variance therefore shows the effect of the tool and of generous estimates, not
personal productivity. From week 6 the time spent is logged in YouTrack.

## 4. Risk register

Probability and hours are the author's estimates. Cost = hours x 3,000 KZT, unless stated otherwise. Exposure = probability x cost.
Owner of all risks: the student.

| ID | Risk | Probability | Impact | Cost, KZT | Exposure, KZT | Response | Status |
|---|---|---|---|---|---|---|---|
| R1 | GPS error indoors causes false rejections | 50% | High | 24,000 (8 h) | 12,000 | Reduce: status NEEDS_REVIEW, review by the administrator; field test | Reduced by EXP-2, field data missing |
| R2 | Not enough time for the web panel and tests | 40% | High | 45,000 (15 h) | 18,000 | Reduce: frozen MVP, cut list ([06](06-requirements.md), section 8) | Open |
| R3 | GPS spoofing (mock location) | 30% | Medium | 18,000 (6 h) | 5,400 | Accept in the MVP, documented limit; FR-41 later | Accepted |
| R4 | Personal data rules are not met (consent, retention, storage place) | 20% | High | 30,000 (10 h) | 6,000 | Avoid: only test data; notice and retention rule before real users | Open |
| R5 | Too few devices and users for the field and usability tests | 40% | Medium | 12,000 (4 h) | 4,800 | Reduce: ask test users in week 6; state the limits | Open |
| R6 | Three technology stacks for one developer | 35% | High | 30,000 (10 h) | 10,500 | Reduce: backend and mobile first, minimal web panel | Reduced: two of three work |
| R7 | Android background limits break presence checks | 60% | Medium | 30,000 (10 h) | 18,000 | Avoid: presence checks are outside the MVP; spike first | Avoided for the MVP |
| R8 | The author cannot explain AI-drafted code at the defence | 40% | High | 30,000 (10 h) | 12,000 | Reduce: read the code by module, rehearse questions before each review | Open |
| R9 | Unplanned expenses (financial): hosting with HTTPS, a second test phone | 10% | Medium | 60,000 (assumed limit) | 6,000 | Avoid: local demonstration, borrowed phone | Open |

Total exposure: 92,700 KZT, about 31 hours. The reserve in the plan is 1 hour, so R2 is answered by the cut list and not by extra time.
R7 is outside the MVP; without it the exposure is 74,700 KZT, about 25 hours.
