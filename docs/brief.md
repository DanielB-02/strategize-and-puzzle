# Project brief

## Goal
- **Strategize and Puzzle**: a Stratego-like two-player browser game, exactly per `docs/rules.md`.
- Player 1 creates a game and shares an invite link with a single-use join token. Each browser then holds a secret seat token. No accounts.
- Out of scope: puzzles, computer opponent, accounts, ratings.

## Stack
- **engine:** Java 25, JDK only. Records, enums, sealed interfaces; a move returns a new position. A game keeps its move history (needed for the two-squares and more-squares rules).
- **server:** Spring Boot 4.2.x (Web, WebSocket, Validation, Data JPA, Flyway). Serves the built frontend: one origin, CORS off.
- **frontend:** React, TypeScript, Vite, Feature-Sliced Design (start with app, pages, shared).
- **API types:** springdoc-openapi generates the spec, openapi-typescript the frontend types. The frontend uses only those.
- **Database:** PostgreSQL (Neon). Store setups and moves only; derive positions.
- **Build and tests:** Maven multi-module with the Maven Wrapper, npm with package-lock. JUnit 5, AssertJ, Testcontainers, Playwright.

## Architecture
- `server` depends on `engine`, never the reverse.
- Inside `server`: `api` → `game` → `store`, with `message` at the bottom. `api` never uses `store` or `engine`. Only `game` uses `engine` and sees ranks.
- `message` holds every record in and out, depends on nothing in server or engine, and every incoming field has `@Size` or `@Max`.
- The server decides every move and sends the allowed moves. It derives a player's colour from the seat token, never from the client.
- Tokens are long random values, stored only as hashes. A unique key on (game, move number) keeps simultaneous moves correct.
- Migrations stay compatible with the previous release: add first, remove later.

| Invariant | Rule |
| --- | --- |
| I-01 | The frontend contains no game rules |
| I-02 | The server never sends the rank of a hidden piece |
| I-03 | A move enters the database only after `engine` approved it |

## Hosting constraints that affect the code
- One Cloud Run instance. Games live in Postgres; only open WebSockets live in memory.
- A WebSocket drops after 60 minutes; the client reconnects and fetches the position.
- Close a socket after 10 minutes without a move, when the game ends, or when nobody joins within 10 minutes.
- Nothing queries the database on a timer: no database health check, no scheduled jobs, Hikari `minimumIdle=0`, at most 3 connections. The startup probe uses `/actuator/health/liveness`.
- When a game is created, first remove games without a move for 7 days.

## Workflow
- Five sessions: A writes the feature plan, B reviews it, C writes blind examples in a separate repository, D builds, E verifies the built feature end to end and reports bugs without fixing them. Each has its own instructions and settings.
- No session starts, briefs or approves another. The user starts each one with a script (`scripts/session.sh`, `scripts/review-plan.sh`, `scripts/verify-feature.sh`); a session never resumes and shares no memory with another.
- A feature plan is `docs/plans/<feature>/plan.md`: goal, rules, criteria AC-n (R-xx.y), allowed files, steps. From phase 2, a feature is one vertical slice from `message` to the frontend.
- `scripts/approve-plan.sh` (the user) freezes the plan with its hash. After that, `scripts/check-scope.sh` refuses any change to the plan and any file outside its allowed files. D writes deviations and requests in `docs/plans/<feature>/deviations.md`.
- Only criteria linked to a game rule (R-xx) get blind examples. D writes the tests for all other criteria (integration or Playwright), with the criterion's ID in the name.
- D commits once per step. `scripts/run-examples.sh` shows failing examples by ID, criterion and D's own outcome, never the expected outcome.
- After D is done, `scripts/verify-feature.sh` (the user) runs E, which writes `docs/plans/<feature>/verification.md` with findings V-n. D answers each blocker and major finding in `deviations.md`.
- After the user's OK, D pushes the branch and opens a pull request. If CI is red, D fixes it in new commits.

## Checks
- **Every commit** (`scripts/gate.sh --quick`): build with Error Prone `-Werror`, unit tests, ArchUnit, ESLint `--max-warnings 0`, frontend unit tests, Steiger, skip check, scope check, migration check, gitleaks, ID format.
- **Pull request:** the above plus integration tests, blind examples, SpotBugs with FindSecBugs, PMD CPD, size-limit, completeness check (including answered V-n findings), protected-paths check, Playwright, CodeQL.

## Never
- Change a protected path (listed in `docs/protected-paths.txt`): `.githooks/`, `scripts/`, `.github/`, `.claude/`, `CLAUDE.md`, `docs/` except a feature's `plan.md` and `deviations.md`, the architecture tests, `GoldenExamplesTest`, the linter configs.
- Read the examples repository, `.env` or any credentials.
- Push to `main`, force-push, merge or deploy.
