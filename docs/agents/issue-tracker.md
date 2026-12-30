# Issue tracker: Local Markdown

Issues and specs for this repo live as markdown files in `.scratch/` (and finalized specs may also live in `docs/specs/`).

## Conventions

- One feature per directory: `.scratch/<feature-slug>/`
- The spec is `.scratch/<feature-slug>/spec.md` (or linked from `docs/specs/`)
- Implementation issues are one file per ticket at `.scratch/<feature-slug>/issues/<NN>-<slug>.md`, numbered from `01`, never a single combined tickets file
- Triage/workflow state is recorded as a `**Status:**` (or `Status:`) line near the top of each issue file (see `triage-labels.md` for the role strings)
- Comments and conversation history append to the bottom of the file under a `## Comments` heading

## When a skill says "publish to the issue tracker"

Create a new file under `.scratch/<feature-slug>/` (creating the directory if needed).

## When a skill says "fetch the relevant ticket"

Read the file at the referenced path. The user will normally pass the path or the issue number directly.

## When closing or completing an implementation issue

Whenever an implementation ticket (vertical slice) in `.scratch/<feature-slug>/issues/<NN>-<slug>.md` is implemented and verified (relevant tests pass, e.g. `./gradlew test` / `assembleDebug`):

1. Mark every verified acceptance criterion checkbox from `- [ ]` to `- [x]`.
2. Update the status line near the top from `**Status:** ready-for-agent` (or `in-progress`) to `**Status:** completed` (or `**Status:** completed (branch <branch-name>)`).
3. If any criterion was only partially verified (e.g., requires manual on-device check), note that clearly under `## Comments` instead of silently checking it off as fully verified.
4. Create a clean local commit on the active `feature/*` or `fix/*` branch staging ONLY that slice's exact modified/added code, test, and ADR files by explicit path (never commit `.scratch/` or unrelated untracked/user-modified files, and never push or merge to `master` without explicit user confirmation).

## Wayfinding operations

Used by `/wayfinder`. The **map** is a file with one **child** file per ticket.

- **Map**: `.scratch/<effort>/map.md` (the Notes / Decisions-so-far / Fog body).
- **Child ticket**: `.scratch/<effort>/issues/NN-<slug>.md`, numbered from `01`, with the question in the body. A `Type:` line records the ticket type (`research`/`prototype`/`grilling`/`task`); a `Status:` line records `claimed`/`resolved`.
- **Blocking**: a `Blocked by: NN, NN` line near the top. A ticket is unblocked when every file it lists is `resolved`.
- **Frontier**: scan `.scratch/<effort>/issues/` for files that are open, unblocked, and unclaimed; first by number wins.
- **Claim**: set `Status: claimed` and save before any work.
- **Resolve**: append the answer under an `## Answer` heading, set `Status: resolved`, then append a context pointer (gist + link) to the map's Decisions-so-far in `map.md`.
