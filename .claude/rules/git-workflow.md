# Git workflow

## Branches
- `main` is the reviewed baseline; no direct commits to `main`.
- One branch per YouTrack task, created from the current `main`: `WT-N-short-name`
  (lowercase, hyphens, 2-4 words). Example: `WT-14-db-schema`.
- Early commits use the old prefix `DIP`; history is not rewritten.

## Commits
- Format: `WT-N: <imperative summary>`, at most 72 characters.
  Example: `WT-14: Add ER diagram for MVP entities`.
- Small, focused commits: one logical change each.
- Never commit build output, IDE files, `.env`, keys, or personal data (interview data stays anonymised).
- No `--no-verify`, no force-push to `main`, no amending pushed commits.
- Commit and push only when the student asks.

## Pull requests
- One PR per task into `main`. Title: `WT-N: <summary>`.
- Body template:
  - **Task:** WT-N (YouTrack link)
  - **What changed:** short list
  - **Requirements:** affected FR/NFR IDs
  - **How verified:** tests run, manual checks (device, browser), rendered diagrams, link check
  - **Out of scope / follow-ups:** proposed new tasks
- Docs and diagrams change in the same PR as the code they describe.
- The student merges PRs. The task moves to Done only after merge and the student's confirmation.

## Checkpoints and supervisor review
- Every two weeks: a checkpoint for the supervisor (list of PRs merged since the last checkpoint,
  status of Pre-Defense 2 focus items, open questions).
- Prepare the summary before the checkpoint; open questions go to `docs/11-supervisor-feedback.md`.
- Supervisor comments are recorded in `docs/11-supervisor-feedback.md` and turned into YouTrack tasks
  (after the student's OK).

## Tags
- Each submitted stage gets an annotated tag (existing: `prob-period-1`, `pa1`).
  Names for next stages: ask the student before tagging.
- Submitted tags are never moved, deleted or re-created.
