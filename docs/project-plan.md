# Building Strategize and Puzzle with Claude Code: plan

Nov 24, 2026 · @Daniel

## Summary

The basic version is a Stratego-like game that two players play against each other, each in their own browser, exactly according to the game rules. Claude Code writes the code, and guardrails check that code.

- **Backend:** Java with Spring Boot, on Google Cloud Run.
- **Frontend:** TypeScript with React, served by the Spring Boot server on Cloud Run, so the app has one origin.
- **Database:** PostgreSQL on Neon. Each game is stored with both setups and all moves.
- **How players find each other:** player 1 starts a game and sends a link to player 2. The link holds a single-use join token, and each player then has a secret seat token (see Players and the invite link).

Not in this plan: puzzles, a computer opponent, accounts and ratings. Those come later, in a separate plan. Puzzles will reuse the engine's board and movement rules (R-01 and R-05 to R-11) and replace the pieces, setup, turn order and end of game (R-02 to R-04, R-12) with a starting position, a goal and a fixed solution line.

## Game rules

The game rules, all other requirements and every decision on unclear rules are in `docs/requirements.md`. That document is the reference for phase 1 and for the golden files; `docs/rules.md` in the repository is a copy of its rules section. The rules follow the ISF Game Rules where they are explicit, and Strategus elsewhere.

Two rules look at earlier moves (the two-squares rule and the more-squares rule), so a game keeps its move history, not just the board.

## Architecture

The browser only talks to the server, which also serves the frontend, so there is one origin. The server has `engine` check every move and stores games in Postgres.

```mermaid
flowchart LR
  Browser["Browser: React frontend, no game rules"] <-->|REST and WebSocket| api
  subgraph CloudRun["Cloud Run, 1 instance"]
    subgraph server["server (Spring Boot)"]
      api --> game --> store
      api --> message
      game --> message
    end
    game --> engine["engine: game rules, JDK only"]
  end
  store --> Neon[("Neon Postgres")]
  Actions["GitHub Actions"] -->|deploy on merge| CloudRun
```

The arrows point in the direction of the dependencies. ArchUnit makes sure no others are added.

## Stack

Two backend modules and a frontend; the basic version needs no more.

| Part | Choice | Why |
| --- | --- | --- |
| `engine` | Java 25, no framework: records, enums, sealed interfaces; a move returns a new position | The game rules as an object model. Fast to test |
| `server` | Spring Boot 4.2.x: Web, WebSocket, Validation, Data JPA, Flyway | Manages and stores games, sends each player only what they may see, and serves the built frontend |
| Database | PostgreSQL on Neon | Games survive a restart or deploy |
| `frontend` | TypeScript, React, Vite, Feature-Sliced Design | Shows the board and sends moves. Contains no game rules. Its build is packaged into the server |
| API contract | springdoc-openapi 3.x; the records in the `message` package are added to the spec as schemas, and openapi-typescript generates all TypeScript types from it | One contract for REST and WebSocket. A test writes the spec to a committed file and CI fails when it drifts; the frontend stops compiling when the API changes |
| Build | Maven (multi-module) with the Maven Wrapper, npm with `package-lock.json` | Every version is fixed in a file: the parent `pom.xml` (Spring Boot 4.2.x manages most libraries; the plugins and ArchUnit 1.4.1 or later are pinned there), `package-lock.json`, and GitHub Actions pinned to a commit hash. At the start of phase 0, check once for newer patch releases |
| Tests | JUnit 5, AssertJ, Testcontainers (Postgres), Playwright | `GoldenExamplesTest` runs the blind examples from the golden repository with a plain comparison; Testcontainers gives every test run its own empty database |
| CI | GitHub Actions | Free for public repositories |

The server decides on every move and sends the allowed moves to the client. That keeps the game rules in one place, and the client never sees the ranks of hidden pieces.

## Free hosting

Two services, both free within their limits, plus GitHub Actions. Cloud Run asks for a credit card, so from day 1 there is a [spend-cap budget](https://docs.cloud.google.com/billing/docs/how-to/budgets-spend-caps) on Cloud Run, which pauses the service when the cap is reached, plus a budget alert. A spend cap isn't enforced instantly, so max instances stays at 1.

| Service | For | Free per month | Watch out |
| --- | --- | --- | --- |
| [Google Cloud Run](https://cloud.google.com/run/pricing) | Server and frontend | Request-based: 180,000 vCPU-seconds, 360,000 GiB-seconds, 2 million requests. An instance with an open WebSocket is billed instance-based: 240,000 vCPU-seconds, 450,000 GiB-seconds | Credit card required; spend cap, budget alert and at most 1 instance. One socket left open all month costs about $47 |
| [Artifact Registry](https://cloud.google.com/artifact-registry/pricing) | Server images | 0.5 GB storage | A Spring Boot image is 200 to 300 MB, so a cleanup policy keeps the last 2 images. Not covered by the spend cap |
| [Neon Postgres](https://neon.com/faqs/free-plan-limits-and-quotas) | Database | 1 GB storage and 100 CU-hours of compute per project | Scales to zero after 5 minutes; the first query after that takes a little longer. Nothing may query the database on a timer: no health check with a database, no scheduled jobs, no keep-alive in the connection pool. The app and Flyway both use the direct connection string (not the one with -pooler), with at most 3 connections |
| GitHub Actions | CI | Free for public repositories |  |

**Points of attention on Cloud Run:**

- **Storage:** games are in Postgres, so a restart or deploy does not lose running games. Only the open WebSocket connections are in memory; that is why there is at most 1 instance. Max instances is set at the service level, not per revision. Right after a deploy the old and the new revision can briefly overlap; a game can then look stuck until the page is reloaded, and a unique key on (game, move number) keeps the database correct.
- **WebSockets** stop at the request timeout. Set it to the maximum of 60 minutes with `--timeout=3600`; the default is 5 minutes. The client reconnects automatically and fetches the position.
- **Idle sockets:** an open WebSocket keeps the instance active and billed. The server closes a socket after 10 minutes without a move, when the game ends, and when a player waits more than 10 minutes for an opponent to join. The client reconnects only while the tab is visible and the game is still running. An integration test covers the idle close.
- **Startup time:** turn on startup CPU boost and use Spring Boot's AOT cache (Java 25), because Spring Boot starts slowly. The first page load also waits for a cold start, because the server serves the frontend. The startup probe uses /actuator/health/liveness, which doesn't check the database, and there is no separate liveness probe: Cloud Run restarts a crashed container anyway. Hikari runs with minimumIdle=0 and no keepaliveTime, and only the health groups are visible from outside.
- **Static files:** the server serves the built frontend, with long cache headers for the hashed asset files.
- **Logging:** JSON logs to Cloud Logging, a log line for every refused move and every limit hit, and an alert on errors.
- **Abandoned games:** Cloud Run has no reliable background job, so when a game is created the server first removes games without a move for 7 days.

Deploy: every merge to `main` builds the server image with the frontend inside, using Jib in GitHub Actions, pushes it to Artifact Registry and deploys it to Cloud Run. The service settings (max instances 1, `--timeout=3600`, startup CPU boost, the startup probe, the secret and the runtime service account) live in `.github/deploy/service.yaml`, which the deploy job applies on every deploy, so the console never drifts from the repository. A ZAP scan runs weekly against the live link. Actions logs in to Google Cloud with Workload Identity Federation, so no key is stored anywhere. The WIF provider only accepts tokens whose `repository` is this repository and whose `ref` is `refs/heads/main`, and the deploy job runs in a protected GitHub environment.

Secrets: the Neon connection URL is in Secret Manager, and Cloud Run reads it as an environment variable (`--set-secrets DATABASE_URL=neon-url:latest`). It isn't on your machine or in GitHub; locally, `scripts/dev.sh` uses Postgres in Docker. For production data you use Neon's SQL editor in the browser. The free tier covers 6 active secret versions, so destroy the old version after a rotation.

Google Cloud accounts: Cloud Run doesn't run as the Compute Engine default service account, which may have the Editor role on the whole project. It runs as its own service account that can only read the Neon secret (`roles/secretmanager.secretAccessor` on that one secret) and write logs (`roles/logging.logWriter`). The deploy account that GitHub Actions uses through WIF has only `roles/run.developer` on the service, `roles/artifactregistry.writer` on the image repository and `roles/iam.serviceAccountUser` on the runtime account. You create both once in phase 0; nobody holds a key for either.

Claude never deploys or merges. gcloud isn't logged in where Claude runs; only CI deploys. Session D pushes only its own feature branch: the branch ruleset on `main` blocks direct pushes and force pushes, with no admin bypass, and a second ruleset blocks force pushes and deletions on every other branch, so a pushed commit stays in the pull request. Deny rules for `gh pr merge`, `gh api`, `gh workflow`, `git push --force` and pushes to `main` are an extra layer, not the protection.

Claude's GitHub access: git and the `gh` CLI use one fine-grained token, never your own SSH key or credential helper, so Claude doesn't inherit your rights. The token covers only this repository, with Contents and Pull requests read/write and Actions and Commit statuses read. It has no Administration, Secrets or Workflows permission; without Workflows, GitHub refuses any push that changes `.github/workflows/`. The checkout's remote is HTTPS, your SSH agent isn't passed into the sandbox, and the sandbox's network allows only github.com and the package registries. The token expires; renew it when GitHub warns you.

Rollback: the README describes it, with `gcloud run services update-traffic <service> --to-revisions=<previous revision>=100`. Migrations stay compatible with the previous release (`scripts/check-migrations.sh` in the gate, and plan-reviewer check 15 for what a script can't see), so the previous revision still works after a rollback.

Backups: Neon Free gives a 6-hour instant restore and 1 manual snapshot. That is enough here, because a lost game costs nothing. Before a migration that drops or rewrites data, take the manual snapshot.

## Repository structure

One repository: the backend as a Maven project with two modules, the frontend next to it. `engine` knows nothing, `server` knows `engine`.

```
<name>/                       # final name chosen before git init (see Open questions)
├── CLAUDE.md                 # instructions for Claude Code
├── README.md                 # how to run, deploy and roll back
├── docs/
│   ├── INVARIANTS.md         # rules that must never be broken, each with a guard
│   ├── rules.md              # the game rules (copy of the requirements doc)
│   ├── position-format.md    # text notation for positions, also for golden files
│   ├── protected-paths.txt   # every protected path, read by the guard and the sandbox check
│   └── plans/
│       ├── TEMPLATE.md       # the plan template, used by /plan-feature
│       └── <feature>/
│           ├── plan.md       # session A; frozen once approved
│           ├── review.md     # written by review-plan.sh (protected)
│           ├── approved.sha256   # written by approve-plan.sh (protected)
│           ├── verification.md   # written by verify-feature.sh (protected)
│           └── deviations.md # session D: deviations and requests, with reasons
├── scripts/
│   ├── gate.sh               # the one gate: --quick at every commit, full in CI
│   ├── session.sh            # starts session A, D or the tutor with its fixed settings
│   ├── review-plan.sh        # step 2: runs plan-reviewer headless, writes review.md (you)
│   ├── approve-plan.sh       # step 3: freezes the plan with its hash (you)
│   ├── check-ids.sh          # rule, criterion and example IDs; --plan checks one plan
│   ├── check-scope.sh        # plan unchanged since approval; changed files within the allowed files
│   ├── check-migrations.sh   # applied migrations unchanged; no destructive statement without approval
│   ├── check-skips.sh        # no @Disabled or .skip without a reason and an issue number
│   ├── dev.sh                # sets core.hooksPath; starts Postgres (Docker), server and frontend
│   ├── run-examples.sh       # runs the blind examples: ID, criterion and D's outcome only
│   ├── verify-feature.sh     # step 5b: starts the app, runs the verifier headless, writes verification.md (you)
│   └── learning-log.sh       # Stop hook: appends D's turns to .learning/
├── .githooks/pre-commit      # runs gate.sh --quick before every commit
├── .github/
│   ├── workflows/ci.yml      # full gate with blind examples, check-ids.sh --complete, CodeQL; deploy after merge
│   ├── workflows/guard.yml   # runs from main: signatures on protected paths
│   ├── deploy/service.yaml   # Cloud Run service settings, applied on every deploy
│   ├── allowed_signers       # your public signing key
│   └── dependabot.yml
├── .gitleaks.toml
├── .learning/                # learning log, in .gitignore
├── .verify/                  # session E's probes, in .gitignore
├── .claude/                  # protected as a whole
│   ├── settings.json         # base for every session: sandbox, deny list, hooks, no auto memory
│   ├── settings.plan.json    # session A: writes only docs/plans/*/plan.md
│   ├── settings.review.json  # session B: read-only
│   ├── settings.tutor.json   # tutor: read-only
│   ├── settings.verify.json  # session E: read-only, probes in .verify/
│   ├── agents/
│   │   ├── plan-reviewer.md  # step 2: reviews a plan (Sonnet, read-only)
│   │   └── verifier.md       # step 5b: verifies the built feature (read-only, probes)
│   ├── skills/
│   │   └── plan-feature/     # step 1: /plan-feature writes a plan (SKILL.md)
│   └── output-styles/
│       └── tutor.md          # the read-only tutor session
├── backend/
│   ├── pom.xml               # parent: Error Prone, SpotBugs with FindSecBugs, PMD CPD
│   ├── engine/               # game rules, JDK only
│   │   └── src/test/java/.../GoldenExamplesTest.java   # protected: runs every approved example
│   └── server/               # Spring Boot, depends on engine; Jib builds the image
│       ├── api/              # controllers, WebSocket handlers
│       ├── message/          # all message records, in and out: the contract with the frontend
│       ├── game/             # use cases, transactions, player views
│       ├── store/            # JPA entities, repositories
│       └── src/main/resources/db/migration/   # Flyway migrations
└── frontend/                 # React + TypeScript, Feature-Sliced Design; build copied into the server
    └── steiger.config.js
```

## Frontend: Feature-Sliced Design

The frontend follows Feature-Sliced Design (FSD) in a light form. The linter Steiger checks the import rules in the gate, the way ArchUnit does in the backend.

- **Import rule:** a slice only imports from lower layers (`npx steiger src` in `gate.sh`).
- **Start small:** begin with `app`, `pages` and `shared`. Add other layers only when something is needed on more than one page.
- **No game rules:** the frontend gets game types only from the generated client in `shared/api`, and never validates moves (invariant I-01).
- **For Claude:** install the official FSD skill. Pin the Steiger version, because it is still in beta.

```
frontend/src/
├── app/        # router, providers, WebSocket connection
├── pages/      # start (create or join a game); game (setup, board, captured pieces)
└── shared/     # generated API client and types, UI basics
```

## Backend: layers

The backend has dependency rules at two levels: the Maven modules (`server` depends on `engine`, never the other way round) and three layers plus a message package inside `server`. As with FSD in the frontend, dependencies only point downwards.

| Package in `server` | Contains | May use |
| --- | --- | --- |
| `api` | REST controllers, WebSocket handlers, input validation | `game`, `message` |
| `game` | Use cases (create, join, setup, move, surrender), transactions, filling each player's view (I-02) | `engine`, `store`, `message` |
| `store` | JPA entities, repositories | nothing in `server` |
| `message` | Every message record, in and out, with its limits (`@Size`, `@Max`); the source of the OpenAPI spec and the TypeScript types | nothing in `server` or `engine` |

- **No shortcuts:** `api` never uses `store` or `engine` directly. `game` fills the message records; `api` only receives and sends them. Only `game` sees ranks, so a hidden rank can only leak in one place (I-02).
- **No internal types outside:** `message` depends on nothing in `server` or `engine`, so engine types and JPA entities can't appear in a message.
- **Layers, not slices:** the backend has five use cases and one domain module. Feature slices pay off in the frontend, which has many screens.

**Static checks for the dependency rules,** all in the gate:

| Rule | Frontend | Backend |
| --- | --- | --- |
| Imports only point downwards | Steiger: FSD layers and slices | ArchUnit `layeredArchitecture()`: `api` → `game` → `store`, with `message` at the bottom |
| No cycles | Steiger | ArchUnit `slices().should().beFreeOfCycles()` |
| Game rules live in one place (I-01) | ESLint `import/no-restricted-paths`: game types come only from the generated client in `shared/api` | Maven modules: `engine` has no dependency outside the JDK, so a Spring import does not compile; ArchUnit checks it again |
| No internal types in messages | The frontend only knows the TypeScript types generated from the API | ArchUnit: `message` depends on nothing in `server` or `engine`; `api` does not depend on `store` or `engine` |
| Every incoming field has a maximum; the client never names its colour | — | ArchUnit: every component of an incoming record in `message` has `@Size` or `@Max`, and no incoming record has a colour field |
| Nothing queries the database on a timer | — | ArchUnit: no `@Scheduled`, `@EnableScheduling` or `TaskScheduler`. A configuration test checks Hikari (`minimumIdle=0`, at most 3 connections, no keepalive), the database health check off, and only the health groups exposed |

## Players and the invite link

Each game has two seats, and a seat belongs to whoever holds its secret token; there are no accounts.

- Creating a game returns player 1's seat token and an invite link with a single-use join token.
- Joining through the link uses up the join token and returns player 2's seat token. Anyone who opens the link after that sees that the game is full.
- The browser keeps its seat token in localStorage and sends it when it connects or reconnects. The server derives the colour from the token, never from what the client says.
- Tokens are long random values, stored only as hashes.
- One integration test per message type checks that a foreign or missing token is refused (I-02, reviewer check 1).

The requirements for this are P-01 to P-03 in the requirements doc.

## Guardrails for generated code

These guardrails check the code Claude Code writes. The basic version needs twelve; the numbers refer to the guardrails guide.

| No. | Guardrail | Phase | Set-up |
| --- | --- | --- | --- |
| 01 | Single source of instructions | 0 | One `CLAUDE.md`. Describe where things are, no numbers that go stale |
| 03 | Warnings are errors | 0 | Java: Error Prone with `-Werror`. TypeScript: `strict` and ESLint with `--max-warnings 0` |
| 04 | Architecture tests | 0 | ArchUnit: `engine` does not depend on Spring or `server`; in server, api → game → store without cycles, message at the bottom. Frontend: Steiger and an ESLint import rule |
| 06 | Register of invariants | 0 | `docs/INVARIANTS.md` for all code; each rule has a guard (see below) |
| 13 | Guard against skipping | 0 | `scripts/check-skips.sh` in the gate: no `@Disabled` or `.skip` without a reason and an issue number |
| 17 | One gate | 0 | `scripts/gate.sh`: `--quick` in the pre-commit hook, the full gate in GitHub Actions |
| 20 | Tickets with literal criteria | 0 | A plan per feature in `docs/plans/<feature>/` with goal, allowed files, literal acceptance criteria and open questions. `approve-plan.sh` freezes it with a hash; `check-scope.sh` fails a commit or pull request whose plan differs from the approved one, or that changes a file the plan doesn't allow |
| 21 | Sandbox and deny list | 0 | Claude Code's sandbox with `allowUnsandboxedCommands: false`: `denyWrite` for every protected path in `docs/protected-paths.txt` (`.githooks/`, `scripts/`, `.github/`, `.claude/`, `CLAUDE.md`, all of `docs/` except `plan.md` and `deviations.md` in a feature folder, the architecture tests, `GoldenExamplesTest`, the linter configs and `.gitleaks.toml`), and `denyRead` plus `denyWrite` for the golden repository next to this one. A CI check compares the sandbox list with `docs/protected-paths.txt`, so the two can't drift. Claude can't loosen its own settings or rewrite the rules it builds against. The operating system enforces it for every command except `scripts/run-examples.sh`, which runs outside the sandbox so it can reach the examples; it is a protected file. The same protected paths also get `Edit(...)` and `Read(...)` deny rules, because Claude's built-in tools follow permission rules, not the sandbox. The sandbox blocks reading the home folder except this project (`denyRead: ["~/"]`, `allowRead: ["."]`) and denies `~/.ssh`, `~/.config/gh`, `~/.git-credentials` and `~/.config/gcloud` under `sandbox.credentials`. `Edit(~/.claude/**)` is denied too, so no session changes your user settings. `.claude/settings.json` also turns off auto memory, so sessions don't pass knowledge to each other through it, and denies reading `.env` and gcloud credentials, `git commit --no-verify`, deploying, `gh pr merge`, `gh api`, `git push --force` and pushes to `main`. Deny rules on Bash match command text only, so they are a first layer, not a boundary. The sandbox's network allows only github.com and the package registries, and git and gh use a fine-grained token for this repository only. CI fails any pull request that touches the protected paths unless the commit is signed with your key; that check runs in the guard from `main` |
| 22 | Secret scanning | 0 | GitHub push protection on, gitleaks in the pre-commit hook and in CI |
| 23 | Dependency gate | 0 | Dependabot on; dependencies change only through its pull requests, and a major version gets its own plan |
| 10 | Golden files | 1 | Blind examples: session C writes them in a private golden repository, the example reviewer (started by `review-examples.sh`, which you run) checks them, you approve them, and `approve-examples.sh` turns them into golden files there. Session D never sees them. `GoldenExamplesTest` (protected) runs them and reports only the ID, the criterion and D's outcome. ArchUnit forbids file and environment access in `engine` and in every other test |
| 24 | Explicit limits | 2 | Maximum message size on the WebSocket, rate limit on moves, maximum number of open games, idle sockets closed after 10 minutes |

Later, as the project grows: mutation testing (08), coverage as a floor (09), contract tests (11), E2E from use cases (12) and review by a second session (19).

**Invariants in `docs/INVARIANTS.md`:**

Only rules that cut across every feature and that no feature plan repeats are invariants. The requirements doc refers to I-02 and I-03 by number. `engine`'s JDK-only rule is an architecture test (guardrail 04), immutable positions are a design choice in `engine`, and compatible migrations are plan-reviewer check 15.

| No. | Invariant | Guard | Phase |
| --- | --- | --- | --- |
| I-01 | The frontend contains no game rules | Steiger and an ESLint import rule | 0 |
| I-02 | The server never sends the rank of a hidden piece to the client | Integration test that checks every message to a player | 2 |
| I-03 | A move only enters the database after `engine` has approved it | Integration test with Testcontainers | 2 |

## Working with Claude Code

Each feature gets a folder `docs/plans/<feature>/` and goes through five Claude Code contexts: session A, the plan reviewer (B), session C in the golden repository, session D, and the verifier (E). B, C, D and E deliberately start empty: B then sees the gaps A misses, C writes examples that nobody fitted to the code, D builds what is in the plan, not what was discussed while planning, and E tests the result without D's assumptions.

No session starts, briefs or approves another one. Every hand-off is a script you run or a check that fails, never an instruction to Claude (see Deterministic hand-offs below).

| Session | Does | Started by | Gets |
| --- | --- | --- | --- |
| A. Plan | Writes `plan.md` with goal, rules and literal criteria, without examples, and then processes your comments | You: `scripts/session.sh plan <feature> <requirement IDs>` | The requirements |
| B. Review (plan-reviewer, Sonnet, headless) | Answers 15 fixed questions on what the gate cannot check. Read-only; the script writes its report to `review.md` | You: `scripts/review-plan.sh <feature>` | Only the plan's path as prompt, plus `CLAUDE.md`, `docs/INVARIANTS.md` and `docs/rules.md`; code only to check a claim in the plan |
| C. Examples (session in the golden repository) | Writes the examples for every game-rule criterion with `/write-examples`. The example reviewer, started by `review-examples.sh`, checks every expected outcome | You, in the golden repository | `docs/rules.md`, `docs/position-format.md` and the plan's criteria, read-only |
| D. Build | Builds the plan with code and unit tests until the quick check is green, then pushes the branch and adds commits until CI is green; runs the blind examples without seeing them | You: `scripts/session.sh build <feature>`, which refuses a plan that isn't approved | Only the approved plan |
| E. Verify (verifier, headless) | Checks that the built feature meets its requirements end to end and hunts for bugs: traceability script, calls against the running app, Playwright with two browsers, a review of the diff. Changes no code; the script writes its report to `verification.md` | You: `scripts/verify-feature.sh <feature>`, after D reports done | The approved plan's path, plus `docs/rules.md`, `docs/requirements.md`, `docs/INVARIANTS.md` and the diff against `main`; not D's conversation |

```mermaid
flowchart TD
  R[Requirements] --> A["1. Session A: session.sh plan"]
  A --> B["2. You run review-plan.sh: B reviews"]
  B --> V[3. You review the plan]
  V -->|comments| A
  V -->|"approve-plan.sh"| G{Game-rule criteria?}
  G -->|yes| C["4. Session C: examples"]
  G -->|no| D
  C --> RE["4. You run review-examples.sh"]
  RE --> AP["4. You approve, approve-examples.sh"]
  AP -->|example wrong| C
  AP -->|golden files ready| D["5. Session D: session.sh build"]
  D <-->|every commit| Q["Quick check, incl. check-scope.sh"]
  D --> E["5b. You run verify-feature.sh: E verifies"]
  E -->|"findings V-n"| D
  E --> L[6. You try it locally]
  L -->|found| D
  L -->|OK: D opens PR| CI[7. CI: full gate, CodeQL, guard]
  CI -->|red: D adds commits| D
  CI -->|green| M[8. You read the diff and merge]
  M -->|rejected| D
  M -->|merge| DEP[Deploy to Cloud Run]
```

The whole process per feature, from requirement to deployment. The arrows back to session A or D are the loops: comments on the plan, a red check or CI run, something you find locally, or a rejected diff. Every arrow that starts a session or freezes a result is a command you run.

**Order per feature:**

1. You run `scripts/session.sh plan <feature> <requirement IDs>`. It creates the branch `feature/<feature>` from `main` and starts session A with `.claude/settings.plan.json` and `/plan-feature <feature> <requirement IDs>`. A writes `docs/plans/<feature>/plan.md` from the template, without examples, and commits it. The pre-commit hook refuses the commit while `check-ids.sh --plan` fails.
2. You run `scripts/review-plan.sh <feature>`. It refuses a plan that fails `check-ids.sh --plan`, then runs plan-reviewer headless in a new process: fresh context, read-only tools, the plan's path as the only prompt, nothing saved for resuming. It writes the report to `docs/plans/<feature>/review.md`, with the commit of the plan it reviewed, and commits it, signed.
3. You read the plan and the review and answer. Your comments go back to session A, which writes a `Decision:` under each finding F-n and an `Answer:` under each open question Q-n in `plan.md`. Run `review-plan.sh` again whenever you want a fresh review. When you're satisfied, you run `scripts/approve-plan.sh <feature>`. It refuses while `check-ids.sh --plan` fails, a finding has no decision or a question has no answer. If the plan changed after the last review, it shows the diff and asks whether to approve without a new review. Then it writes the plan's hash to `approved.sha256` and commits it, signed. From then on, `check-scope.sh` fails every commit that changes `plan.md`: changing an approved plan means approving it again.
4. In the golden repository you run `/write-examples <feature>`. Session C writes the examples. You then run `review-examples.sh <feature>`, which runs the example reviewer headless against `docs/rules.md` and writes its report next to the examples. You approve them and run `approve-examples.sh`, which refuses examples whose review doesn't match the current file. All of this happens before anything is built. Only criteria linked to a game rule (R-xx) get examples; a feature without such criteria skips this step.
5. You run `scripts/session.sh build <feature>`. It refuses unless `approved.sha256` matches `plan.md`, then starts session D with the base settings and the plan's path. D builds the plan: code and unit tests, while `scripts/run-examples.sh` runs the blind examples, which D never sees. Each step ends with a commit; the pre-commit hook runs the quick check (`scripts/gate.sh --quick`) and refuses the commit while it is red. That includes `check-scope.sh`: a changed `plan.md`, or a file the plan doesn't allow (a new dependency included), refuses the commit. If D needs another file, it stops and writes the request with its reason in `deviations.md`; you update the plan through session A and approve it again. For criteria that aren't game rules, D also writes the integration and Playwright tests, named after the criterion.
5b. When D reports done, you run `scripts/verify-feature.sh <feature>`. It refuses unless `approved.sha256` matches `plan.md` and the quick check is green, starts the app with `scripts/dev.sh` (Postgres in Docker, server, frontend), and runs the verifier headless in a new process: fresh context, the plan's path as the only prompt, nothing saved for resuming. E writes probes only in `.verify/` (in `.gitignore`) and changes no code. The script writes the report to `docs/plans/<feature>/verification.md`, with the commit it verified, and commits it, signed. D answers every blocker and major finding V-n in `deviations.md`: `V-n fixed in <commit>`, with a test named after the criterion, or `V-n disputed: <reason>` for you to decide. Run the script again after the fixes whenever you want a fresh verification.
6. You try the feature locally with `scripts/dev.sh`: you walk through the acceptance criteria by hand. If you find something, it goes back to session D, which is still open.
7. After your OK, session D pushes the branch and opens a pull request. CI runs the full gate, including the integration tests and the blind examples, plus the completeness check, Playwright and CodeQL, and the guard from `main` checks the protected paths. Branch protection on `main` allows the merge only when all of them are green. If CI is red, D reads the failed checks, fixes the cause in new commits and pushes again, until CI is green.
8. You read the diff, CI's verdict and `deviations.md`, and merge. One plan is one pull request: the plan, its review, its approval and the code are on the same branch. The merge deploys automatically.

**Deterministic hand-offs.** Each row was a step that depended on Claude following an instruction, or on you typing the right flags. Now a script or a check enforces it.

| Gap | Before | Now |
| --- | --- | --- |
| B runs at all | Session A was told to start the reviewer | You run `review-plan.sh`; `approve-plan.sh` refuses a plan without a review |
| B starts unbiased | A was told to pass only the plan's path | The script writes the prompt: the path, nothing else, in a new process |
| The review reaches the plan unchanged | A hook copied the report, if A stopped properly | The script writes `review.md` and commits it, signed; it's a protected path |
| The plan passes the ID check | A was told to run `check-ids.sh --plan` until it passed | The pre-commit hook, `review-plan.sh` and `approve-plan.sh` all run it |
| Every finding and open question is answered | Nothing checked it | `approve-plan.sh` refuses while one is open |
| D builds only an approved plan, and nobody changes it afterwards | Nothing marked a plan as approved; A or D could still change the criteria | `approved.sha256` (protected, signed); `session.sh build` and `check-scope.sh` compare it with `plan.md` |
| D stays within the allowed files and adds no dependencies | An instruction in `CLAUDE.md` | `check-scope.sh` in the quick check and in CI; Dependabot branches are exempt |
| Each session has its own restrictions | You had to type `--settings` or `--disallowedTools` correctly | `session.sh` starts every session with its fixed settings file and first prompt |
| Sessions start empty | Auto memory is shared by every session in this checkout; a resumed session keeps its history | Auto memory is off in `.claude/settings.json`; `session.sh` never resumes and loads only project and local settings, not your user settings |
| Sessions don't talk to each other | The tutor was told not to message D | `SendMessage` is denied for every session; `Agent` is denied for A, E and the tutor |
| Claude can't loosen its own guardrails | `.claude/`, `CLAUDE.md` and the docs weren't protected | They're protected paths: sandbox, deny rules and the guard |
| C's examples get reviewed | Session C was told to start the example reviewer | You run `review-examples.sh`; `approve-examples.sh` refuses unreviewed examples |
| The built feature is verified, and its findings are answered | Nothing; only you, trying it locally | You run `verify-feature.sh`; `check-ids.sh --complete` in CI refuses a feature without `verification.md`, and any blocker or major V-n without an answer in `deviations.md` |
| A pushed commit stays visible | A deny rule on the command text | A ruleset blocks force pushes and deletions on every branch |
| Migrations stay compatible | Only plan-reviewer check 15 | `check-migrations.sh`: applied migrations never change, and a destructive statement fails unless the approved plan lists it |
| Hosting rules: no timers, Hikari, exposed endpoints | Instructions in the brief | ArchUnit and a configuration test (see Backend: layers) |
| WebSocket origin and CORS | Only plan-reviewer check 13 | An integration test from the walking skeleton on: a handshake with a foreign origin is refused |
| Cloud Run settings | Set by hand once | `.github/deploy/service.yaml`, applied on every deploy |
| The pre-commit hook is active | `core.hooksPath` set by hand | `scripts/dev.sh` sets it; CI stays the authority |

What stays an instruction on purpose: when D pushes (a push only starts CI; only you merge), D stopping when it thinks an example is wrong (CI stays red until you decide), and the content of the reviews (that's what B and the example reviewer are for).

**When the gate runs.** Checks are enforced at a stage of the pipeline, never by an instruction alone: an instruction in `CLAUDE.md` is a request that Claude usually follows, a hook is not.

| Stage | What runs | Enforced by |
| --- | --- | --- |
| Every commit | The quick check (`scripts/gate.sh --quick`): build with Error Prone, unit tests, ArchUnit, frontend lint and unit tests, Steiger, `check-skips.sh`, `check-scope.sh`, `check-migrations.sh`, gitleaks, ID format. No Docker and no blind examples, so it stays well under 2 minutes. A commit that only changes files in `docs/plans/` runs only gitleaks, the ID format and `check-scope.sh` | The pre-commit hook. The sandbox and deny rules for `--no-verify` and `.githooks/` make skipping it harder, but CI is the authority |
| Pull request | The full gate: the quick check plus the integration tests with Testcontainers, SpotBugs with FindSecBugs, PMD CPD, size-limit and the blind examples (with a read-only key to the golden repository). Also `check-ids.sh --complete` (every game-rule criterion of merged plans has an approved example, every other criterion a test, and every feature a `verification.md` whose blocker and major findings are answered in `deviations.md`), the check that the sandbox list matches `docs/protected-paths.txt`, Playwright in Chromium and CodeQL. Next to it, the guard from `main`: signatures on changes to protected paths. Red: session D adds commits until it is green | GitHub Actions; the guard runs on `pull_request_target`. Branch protection on `main` requires both, with no admin bypass |
| Weekly | Playwright in Chromium, Firefox and WebKit; the ZAP scan against the live link, which opens an issue when it finds something | A scheduled GitHub Actions workflow |

The quick check needs no Docker and stays within Claude's default command time limit of 2 minutes, so `git commit` runs inside the sandbox. Everything slow runs on the pull request: the integration tests, the static analysis, the blind examples, Playwright and CodeQL. While building, D runs the unit tests for the code it changes and `scripts/run-examples.sh`; it can't run the integration tests itself, because the sandbox has no Docker. When CI is red, D doesn't wait for you: it reads the failed checks (`gh run list --branch <branch>`, `gh run view --log-failed`), fixes the cause in new commits and pushes again until CI is green. It never amends, rebases or force-pushes a pushed branch, so every fix stays visible in the pull request. If the quick check grows past about 2 minutes, move its slowest part to CI. The completeness check waits for CI, because halfway through a feature the examples of later steps have no tests yet.

If Claude makes the same mistake twice, turn it into a guard (an ArchUnit test, a lint rule, a script in the gate or an invariant) instead of another line in `CLAUDE.md`. Session E lays the built feature next to the plan and the requirements (guardrail 19, review by a second session).

**Session launcher: `scripts/session.sh`**

Every session starts through this script, never with a bare `claude`. It runs `claude --setting-sources project,local --settings .claude/settings.<session>.json`, so your user settings (output styles, hooks, allow rules) don't leak in, and it never resumes an earlier conversation. `.claude/settings.json` is the base for all of them.

| Command | Settings on top of the base | First prompt | Refuses when |
| --- | --- | --- | --- |
| `session.sh plan <feature> <IDs>` | `settings.plan.json`: Edit and Write only on `docs/plans/*/plan.md`; no `Agent`, no `SendMessage` | `/plan-feature <feature> <IDs>` | The feature already has an approved plan |
| `session.sh build <feature>` | None: the base denies `SendMessage` and every protected path | The path of the approved plan | `approved.sha256` is missing or doesn't match `plan.md` |
| `session.sh tutor` | `settings.tutor.json`: plan mode, Tutor output style, no Edit, Write, NotebookEdit, `Agent` or `SendMessage`, sandbox writes denied in the checkout | None | — |
| `review-plan.sh <feature>` (session B) | `settings.review.json`: headless (`-p`), `--agent plan-reviewer`, `--tools Read,Grep,Glob`, `--no-session-persistence` | The plan's path | `check-ids.sh --plan` fails |
| `verify-feature.sh <feature>` (session E) | `settings.verify.json`: headless (`-p`), `--agent verifier`, `--no-session-persistence`; Read, Grep, Glob and a sandboxed Bash that writes only to `.verify/` and reaches only the local app; no Edit, Write, `Agent` or `SendMessage` | The plan's path | `approved.sha256` doesn't match `plan.md`, or the quick check is red |

**Session E: the verifier**

The verifier checks the built feature as a whole, the way a player and an attacker would, before you try it yourself. B checks the plan before anything is built and CI checks known expectations; E looks for what nobody wrote a check for. It reports findings and never fixes them: whoever judges doesn't build. A probe that finds a bug becomes a permanent test, written by D with the criterion's ID.

| Method | What it checks |
| --- | --- |
| Traceability (script) | Every AC-n has code and a test with its ID; every requirement the plan names (R, P, D, F) is covered |
| Calls against the running app | REST and WebSocket with two seat tokens: no hidden rank in any message (I-02), a foreign or missing token refused (P-03), oversized and broken messages refused, two simultaneous moves give exactly one (I-03), the game continues after a reconnect and after a server restart |
| Playwright with two browsers | Both players play the feature through the real UI, including the WebSocket timeout and reconnect |
| Review of the diff | What the gate can't see: a database query per move, a lazy-loaded relation, a value from the client the server should compute |

Its report has the same shape as B's: a table of findings V-1, V-2, … with severity (blocker, major, minor), steps to reproduce, the requirement or criterion involved, and the commit verified. E has no access to the golden repository (the base settings deny it, as for D), can't edit code, the plan or tests, and doesn't talk to other sessions.

Open point, checked in the dry run (item 38 of the phase 0 checklist): whether a sandboxed Bash on Linux/WSL2 can reach the app on `localhost` without opening other network access. If it can't, `verify-feature.sh` runs E's probes from `.verify/` outside the sandbox, like `run-examples.sh`, and passes their output back to E.

**First version of `CLAUDE.md`:**

```markdown
# <app name>

## Structure
- backend/engine: game rules, JDK only. No Spring.
- backend/server: Spring Boot in three layers: api -> game -> store; only game uses engine. All message records live in message, which depends on nothing in server or engine. Dependencies only point down; ArchUnit must pass. The server also serves the built frontend.
- frontend: Feature-Sliced Design. Import only from lower layers; npx steiger src must pass.
- frontend: game types come only from the generated client in shared/api. Never game rules in the frontend.

## Rules
- The game rules are in docs/rules.md.
- While working, run only the tests for the code you change.
- A commit runs the quick check (scripts/gate.sh --quick). If the commit is refused, fix the cause and commit again.
- Answer every blocker and major finding V-n in docs/plans/<feature>/verification.md in deviations.md: "V-n fixed in <commit>" with a test named after the criterion, or "V-n disputed: <reason>" and stop for the user's decision.
- When the user says the feature is ready, push the branch and open a pull request. If CI is red, read the failed checks (gh run list --branch <branch>, gh run view --log-failed), fix the cause in new commits and push again until CI is green. Never amend, rebase or force-push a pushed branch.
- Never use git commit --no-verify and never change .githooks/.
- Write code and unit tests together. The approved examples live in a separate repository that you can't read; scripts/run-examples.sh runs them and shows which fail, with your own outcome.
- For criteria that aren't linked to a game rule, write the test yourself (integration or Playwright), with the criterion's ID in its name.
- Never read files from tests or from engine; GoldenExamplesTest is the only exception, and you don't change it.
- If an example fails and you think your outcome is right, don't change the code to fit a guess. Stop, and write the example ID, your outcome and the rule that supports it in docs/plans/<feature>/deviations.md.
- Build only the approved plan in docs/plans/<feature>/plan.md and never change it; scripts/check-scope.sh refuses a commit that does.
- Change only the files the plan names. If you need another file or a dependency, stop and write the request and its reason in docs/plans/<feature>/deviations.md.
- Write every other deviation and its reason in deviations.md too.
- No @Disabled or .skip without a reason and an issue number.
- See docs/INVARIANTS.md for rules that must never be broken.
```

**Plan reviewer: `.claude/agents/plan-reviewer.md`**

Step 2. `review-plan.sh` runs it headless in its own process, on Sonnet, with read-only tools and only the plan's path as prompt. Checks 1 to 14 each match one “Extra attention” row in the quality tables; check 15 covers what `check-migrations.sh` can't see. The reviewer only returns its report; the script writes it to `review.md`. Findings and questions are numbered F-1, F-2, … so `approve-plan.sh` can check that each one has a decision in the plan.

```markdown
---
name: plan-reviewer
description: Reviews one feature plan in docs/plans/ for gaps the gate cannot catch. Read-only. Started by scripts/review-plan.sh.
tools: Read, Grep, Glob
model: sonnet
effort: high
---

You review one feature plan for Strategize and Puzzle. You did not write it.
Your job is to find what is missing or wrong, not to approve it.

## Read
- The plan file you are given.
- docs/rules.md, docs/INVARIANTS.md, CLAUDE.md.
- Code only to check a claim in the plan (a file it names, an existing class).

## Check
Skip a check only when the feature clearly does not touch it, and say why in one line.

1. Can any message, response or log line give a player the rank of a hidden
   enemy piece? Can a player act in a game, or for a colour, that isn't theirs?
2. Is a rule in docs/rules.md that this feature touches missing from the plan,
   including interactions (lakes for a Scout move, the two-squares rule for any move)?
3. Does a criterion interpret a rule differently from docs/rules.md?
4. Is every criterion precise enough that someone else can write examples from it
   without guessing? Which edge cases must the examples cover: board edge, lake,
   own piece in the way, last movable piece, repetition limits?
5. Does the server trust a value from the client that it should compute itself?
6. If both players act at the same moment, is exactly one move processed?
7. Does the game continue from the database after a server restart?
8. After the WebSocket timeout, does the client reconnect and fetch the position?
9. Does every new input from outside have a maximum (size, length, count)?
10. Does a new action a player can repeat have a rate limit?
11. Is there a database query in a loop, or a lazy-loaded relation, per move?
12. Does a change to a message or endpoint break a frontend still open in a browser?
13. Is CORS still off, and does the WebSocket handshake accept only the app's own origin?
14. Does the plan do more than one thing for the user, or name files outside its feature?
    A slice across backend and frontend counts as one thing.
15. Does a migration still work with the previous release (add first, remove in a later
    release), beyond what check-migrations.sh checks: changed meaning of a column,
    a new NOT NULL without a default, code that still needs what is removed?

## Report
Return only this, in Markdown.

### Findings
| ID | Check | Severity | Plan line | Finding | Suggested change |
ID: F-1, F-2, … Severity: blocker (wrong or missing behaviour), major (a risk the gate won't catch), minor.

### Not affected
One line per skipped check, with the reason.

### Questions for the user
Only decisions that docs/rules.md and the requirements don't settle. Number them on
from the last finding (F-n).

Don't rewrite the plan and don't praise it. If there are no findings, say so.
```

**Session A: `.claude/skills/plan-feature/SKILL.md`**

Step 1. `session.sh plan` starts it with `/plan-feature <feature> <requirement IDs>`; Claude cannot start it on its own. It is not called /plan because that is a built-in Claude Code command. Both files are a first version, to refine after the first features.

```markdown
---
name: plan-feature
description: Session A. Writes the plan for one feature in docs/plans/<feature>/plan.md.
disable-model-invocation: true
argument-hint: [feature-name] [requirement IDs, e.g. R-09]
allowed-tools: Read Grep Glob Write(docs/plans/*/plan.md) Edit(docs/plans/*/plan.md) Bash(scripts/check-ids.sh *) Bash(git add docs/plans/*) Bash(git commit *)
---

You are session A. Arguments: $ARGUMENTS
The first word is the feature name; the rest are requirement IDs.

1. Read docs/rules.md, docs/INVARIANTS.md, docs/position-format.md and
   docs/plans/TEMPLATE.md. Read code only to name the allowed files.
2. Write docs/plans/$0/plan.md from the template:
   - List every rule the feature touches, including indirect ones.
   - Acceptance criteria AC-n are literal and cover only what is new.
   - Don't write examples: session C writes them in the golden repository.
     Make every criterion precise enough to write examples from without guessing.
   - List every file the feature changes under "Allowed files", including
     pom.xml, package.json, lock files and generated files. check-scope.sh
     refuses any other file.
   - Anything the requirements don't settle goes under "Assumptions and open
     questions" as Q-n. Don't decide it yourself.
   - Answer the Security questions if the feature touches the server or
     messages.
3. Run `scripts/check-ids.sh --plan docs/plans/$0/plan.md` and fix the plan until it passes.
4. Commit plan.md.
5. Stop. Tell the user the plan is ready and that the next step is
   scripts/review-plan.sh $0. Don't write code, tests or examples, and don't
   start a reviewer.

When the user comments: update the plan, write `Decision: ...` under each
finding F-n in "Decisions on the review" and `Answer: ...` under each Q-n, run
step 3 again and commit. Never edit review.md or approved.sha256.
```

`allowed-tools` only pre-approves those tools for the turn that starts the skill; it doesn't restrict other tools. The restriction comes from `.claude/settings.plan.json`, which `session.sh plan` always loads: it denies Edit and Write outside `docs/plans/*/plan.md` and denies `Agent` and `SendMessage`. Together with the review and your approval, that keeps A out of the code.

**Template for `docs/plans/<feature>/plan.md`:**

```markdown
# <Feature>

## Goal
One sentence. Example: a Scout can move several squares in a straight line.

## Rules from docs/rules.md
- R-09 Scout (new)
- R-01.3 lakes, R-05 Movement, R-06 Attack (already built; used, not tested again)

## Allowed files
Every file the feature may change, as paths or globs. check-scope.sh refuses any
other file, so list pom.xml, package.json, lock files and generated files too.
- backend/engine/src/main/java/.../Movement.java
- backend/engine/src/test/java/.../MovementTest.java

## Acceptance criteria (literal, only what is new)
Each criterion names the requirement criterion it implements, and is precise enough
to write examples from without guessing.
AC-1 (R-09.1) A Scout moves any number of empty squares in a straight line in one turn.
AC-2 (R-09.2) A Scout can attack an enemy piece at any distance in the same row or column, provided all squares in between are empty.
AC-3 (R-09.3) A Scout that moves more than one square produces the event "revealed". What the opponent then sees is the server's job (I-02).

## Examples
Not in this plan. Session C writes them in the golden repository, and you approve them
in step 4. Session D never sees them.

## Security (only if the feature touches the server or messages)
- What may each player see? Which data must never reach the opponent?
- Which input comes from outside, and what is its maximum?
- What does the server compute itself instead of trusting the client?

## Tests
Which unit tests D writes. The blind examples run in GoldenExamplesTest;
D writes no tests for them.

## Golden files to re-approve
Existing golden files whose header changes because of this feature (for example a new
two-squares line), by ID only, each with the reason. You re-approve them with
approve-examples.sh --update.

## Destructive migrations
Only if a migration drops, renames or rewrites data: the file name and why the previous
release still works. check-migrations.sh refuses such a migration unless it is listed
here. Take a manual Neon snapshot before merging.

## Steps
1. ... (each step ends with a green quick check and a commit)

## Assumptions and open questions
Q-1 Anything not in the requirements that still needs a choice.
Answer: (your answer, written by session A; approve-plan.sh refuses while one is empty)

## Decisions on the review
F-1 Decision: (one per finding and question in review.md; approve-plan.sh refuses while one is missing)
```

Next to the plan, session D keeps `docs/plans/<feature>/deviations.md`: every deviation from the plan with its reason, every request for an extra file or dependency, and every failing example D thinks is wrong, with its ID, D's outcome and the rule. For a request or a disputed example, D stops until you decide.

### Blind examples: from requirement to golden file

Session D never sees the examples. It builds from the criteria and `docs/rules.md`, and the examples test its work blind. For one use case, the Scout that attacks at a distance, each element makes the previous one more concrete, and each is fixed by someone other than the builder.

| Element | Who | Step | Example | Protects against |
| --- | --- | --- | --- | --- |
| Requirement | You | 1 | “As a player, I want to move my Scout across several squares, as the rules allow.” | Building something nobody needs |
| Acceptance criterion | Session A, checked by B and you | 1–3 | AC-2 (R-09.2): A Scout can attack an enemy piece at any distance in the same row or column, provided all squares in between are empty. | A vague requirement that D fills in itself |
| Example | Session C in the golden repository, checked by the example reviewer through `review-examples.sh`, approved by you | 4 | V-03 (for AC-2). Given: Scout on B2, enemy Lieutenant on B7, B3 to B6 empty. When: B2xB7. Then: Lieutenant captured, Scout on B7. | An expected outcome that D picks to fit its code |
| Golden file | `approve-examples.sh`, from the approved example | 4, before building | `golden/scout/V03.given.txt` and `V03.approved.txt` in the golden repository | Conflict of interest: whoever builds does not decide what is correct |
| Test | `GoldenExamplesTest`, written once in phase 0 | 5 and CI | Runs SCOUT V-03: sets up the start position, plays the move, compares the outcome with the golden file | Behaviour that nobody checks, and code bent to known examples |

How it works:

- Steps 1 to 3: session A writes the criteria, without examples. Every criterion must be precise enough to write examples from without guessing.
- Step 4: in the golden repository you run `/write-examples <feature>`. Session C writes the examples in the notation from `docs/position-format.md`. You run `review-examples.sh`, whose example reviewer checks every expected outcome against `docs/rules.md`, and you approve them and run `approve-examples.sh`. Only criteria linked to a game rule (R-xx) get examples; every other criterion gets a test from D in step 5, with the criterion's ID in its name.
- Step 5: D writes the code and its own unit tests. `scripts/run-examples.sh` runs the blind examples and shows for each failure only the example ID, its criterion, its one-line description and D's own outcome, never the expected outcome. The full gate in CI runs them too.
- D keeps going until every example passes. If D thinks its own outcome is right, it stops (see When D thinks an example is wrong).
- If the behaviour changes later, an example turns red. D fixes the code, not the expectation.

The IDs run through the whole chain: R-09.2 in `docs/rules.md`, AC-2 (R-09.2) in the plan, V-03 (AC-2) in the golden repository, and SCOUT V-03 in the test report. In CI, `check-ids.sh --complete` checks that every game-rule criterion of the plans merged into main has at least one approved example, and every other criterion a test with its ID in the name; it prints IDs only.

### Golden file format

Examples and golden files use one text format, defined in `docs/position-format.md`: an ASCII grid, pieces as colour plus ISF number, and above the board who moves, the game state and what happened.

**First version of `docs/position-format.md`:**

```markdown
# Position format

Used in examples, golden files (.given.txt, .approved.txt) and test output.

## Layout
Header lines, a blank line, then the board:

to move: Red | Blue
state: ongoing | won by <colour> (<reason>) | draw (no legal move)
event: <what happened>                  (outcomes only)
two-squares: <colour> <square>-<square> <n>   (only when n > 0, one line per player)

    A   B   C   D   E   F   G   H   I   J
10  .   .   .   .   .   .   .   .   .   .
 9  .   .   .   .   .   .   .   .   .   .
 8  .   .   .   .   .   .   .   .   .   .
 7  .   .   .   .   .   .   .   .   .   .
 6  .   .   ~   ~   .   .   ~   ~   .   .
 5  .   .   ~   ~   .   .   ~   ~   .   .
 4  .   .   .   .   .   .   .   .   .   .
 3  .   .   .   .   .   .   .   .   .   .
 2  .   .   .   .   .   .   .   .   .   .
 1  .   .   .   .   .   .   .   .   .   .

Reasons for a win: flag captured, no legal move, surrender.
two-squares counts the moves in a row between the same two squares; the 4th is illegal.

## Header lines over time
A header line appears only once the feature that produces it is built: two-squares
from R-10, the end-of-game reasons from R-12. That feature's plan lists the golden
files it re-approves with approve-examples.sh --update.

## History
For rules that look at earlier moves (R-10.2, R-11), a .given.txt may instead hold
a start position followed by the moves that led to the position under test:

moves:
B2-B5
G7-G6
B5-B2

## Squares
- Columns A to J from left to right; row 10 at the top, row 1 at the bottom.
  Red sets up on rows 1 to 4.
- Every square is 4 characters wide; spaces at the end of a line are removed.
- . is an empty square, ~ a lake (C5, D5, C6, D6, G5, H5, G6, H6).

## Pieces
Colour letter (R or B) followed by the rank:
10 Marshal, 9 General, 8 Colonel, 7 Major, 6 Captain, 5 Lieutenant,
4 Sergeant, 3 Miner, 2 Scout, 1 Spy, B Bomb, F Flag.
R? or B? is a piece whose rank the player cannot see. It appears only in what
the server sends a player, never in a golden file.

## Moves
B2-B5 is a move, B2xB7 an attack.

## Short outcomes
For an example whose outcome isn't a board, one line the test can check:
legal moves from <square>: <n>
illegal: <reason>

## Events
<move>, <attacker> attacks <defender>, <defender> removed
<move>, <attacker> attacks <defender>, <attacker> removed
<move>, <attacker> attacks <defender>, both removed
<move>, <attacker> captures the flag
<move>, <scout> revealed                (a Scout that moved more than one square)
```

### The golden repository

The examples live in a private second repository, `<name>-golden`, checked out next to this one. Only you push to it; Claude's `gh` token covers only this repository, so Claude can't clone or push the golden repository from anywhere.

```
<name>-golden/
├── examples/<feature>.md          # C's examples and your approval
├── examples/<feature>.review.md   # written by review-examples.sh, with the hash of the examples it reviewed
├── golden/<feature>/              # V03.given.txt and V03.approved.txt
├── review-examples.sh             # runs the example reviewer headless (you only)
├── approve-examples.sh            # turns approved examples into golden files (you only)
└── .claude/
    ├── settings.json              # session C: no writes to this repository, golden/ or the scripts; no auto memory
    ├── settings.review.json       # example reviewer: read-only
    ├── skills/write-examples/     # session C: /write-examples <feature>
    └── agents/example-reviewer.md # checks every expected outcome against docs/rules.md
```

Session C starts in the golden repository with read-only access to this one, so it can read `docs/rules.md`, `docs/position-format.md` and the plan's criteria, but writes only examples: the golden repository's own sandbox settings deny writes to this repository and to the golden folder, so only approve-examples.sh, which you run, creates golden files. Session C doesn't start the example reviewer: `review-examples.sh` runs it headless in a new process (read-only tools, the examples file's path as the only prompt) and writes its report with the hash of the examples it reviewed.

`approve-examples.sh` (you only):

- After you approve `examples/<feature>.md`, you run `approve-examples.sh examples/<feature>.md` in the golden repository.
- It refuses when `examples/<feature>.review.md` is missing or was written for a different version of the examples.
- For each example with a board, it writes the Given board (or start position and moves) with the move to `golden/<feature>/V03.given.txt`, and the Then block to `golden/<feature>/V03.approved.txt`. A short outcome, such as a number of legal moves, becomes one line in the fixed form from `docs/position-format.md`.
- It checks every board against `docs/position-format.md` (10 rows, 10 columns, lakes in place, known piece codes) and stops at the first error, naming the example and the line.
- It never overwrites an existing file. After a corrected example, or for golden files a new header line changes, you run it with `--update V-03`.
- It commits the files with the message `approve: <feature> V-01..V-05`.

What keeps the examples out of D's sight:

- **Out of reach on your machine.** The sandbox blocks reading and writing the golden repository for every command Claude runs, except `scripts/run-examples.sh`. That script runs outside the sandbox and passes the folder to the test; it is a protected path. Claude's GitHub token can't read the golden repository either, so cloning it into another folder fails.
- **One reader.** `GoldenExamplesTest` is the only code that may read files. ArchUnit forbids `java.io`, `java.nio.file`, `System.getenv` and reflection in `engine` and in every other test, so neither D's code nor D's tests can open the golden files. The test never prints an expected outcome, in CI logs neither.
- **In CI.** `ci.yml` checks out the golden repository with a read-only deploy key and runs the examples. The guard from `main` (`.github/workflows/guard.yml`, on `pull_request_target`) fails any pull request that changes a protected path, such as the test, the ArchUnit rules, the scripts or the workflows, in a commit that isn't signed with your SSH key. The key asks for its passphrase or a touch every time; your public key is in `.github/allowed_signers`. Branch protection on `main` requires both workflows. Every workflow starts with permissions: contents: read and widens it per job only where needed. The guard only reads commit metadata and signatures; it never checks out or runs code from the pull request.
- **No artifacts.** Nothing from the golden repository is uploaded as a workflow artifact: anyone can download the artifacts of a public repository.

In step 8 you read CI's verdict; this repository's diff contains no golden files.

### When D thinks an example is wrong

1. D stops. It doesn't change its code to fit a guess about the expected outcome.
2. D writes in `docs/plans/<feature>/deviations.md`: the example ID, its own outcome, and the rule that says its outcome is right.
3. You look up the example in the golden repository and decide:
   - The example is right: you point D to the rule it misreads, and D goes back to its code. Give the expected outcome only if D can't find it otherwise.
   - The example is wrong: C or you correct it in `examples/<feature>.md` with the reason, you run `review-examples.sh` again, and you run `approve-examples.sh --update V-03`. D runs the examples again.
   - The rules don't settle it: you record the decision in the requirements doc, then continue as above.

A planned change, such as a header line that a new feature adds, isn't a deviation: that feature's plan lists the golden files under "Golden files to re-approve", and you re-approve them in step 4.

## Learning flow

While session D builds, you learn next to it in a read-only tutor session that reads the same files D writes. A hook keeps a log of what D says it did, so the tutor also knows D's reasoning. Nothing in this flow can change code or talk to D.

| When | Tool | Access | What for |
| --- | --- | --- | --- |
| While D works | `/btw` in session D | Everything in D's conversation; no tools | Quick questions ("why a sealed interface here?") without interrupting D or adding to its history |
| Any time during a feature | Tutor session (`scripts/session.sh tutor`: plan mode, output style Tutor) | Reads the checkout, `git diff` and `.learning/`; can't edit | Deeper explanations of the code, the plan and the design choices |
| After every turn of D | Async `Stop` hook in D | Writes D's final message and `git diff --stat` to `.learning/<branch>.md` | Gives the tutor and you D's reasoning, turn by turn |
| After step 5, before step 6 | Tutor session | As above | The tutor walks you through the diff against the plan's acceptance criteria |
| Step 8, before merging | Tutor session | As above | You explain the diff back to the tutor; it points out what you got wrong or skipped. This doubles as your review |
| Weekly | Claude app | The week's `.learning/` files | A quiz or flashcards to review on your phone |
| Optional practice | Built-in Learning output style, on a separate branch | Leaves `TODO(human)` spots for you | Hands-on exercises, for example re-implementing R-05 Movement yourself |

Rules for the flow:

- The tutor never edits files. `scripts/session.sh tutor` starts it in plan mode with `.claude/settings.tutor.json`, which denies Edit, Write and NotebookEdit and denies sandbox writes in the checkout.
- The tutor never messages session D, so it can't get around plan → review → build: `SendMessage` and `Agent` are denied. If it finds a bug or a gap, it tells you, and you send it to D, the same way as something you find in step 6.
- No Learning output style in session D: `session.sh` doesn't load your user settings, where an output style would come from. It stops and waits for you, which breaks "D builds until CI is green", and it puts your code into files D is responsible for.
- `.learning/` is in `.gitignore`.

Set up in phase 0, together with the deny list: `.claude/output-styles/tutor.md`, `.claude/settings.tutor.json`, `scripts/learning-log.sh` and the hook in `.claude/settings.json`.

Hook in `.claude/settings.json`:

```json
{
  "hooks": {
    "Stop": [
      { "hooks": [ { "type": "command", "command": "scripts/learning-log.sh", "async": true } ] }
    ]
  }
}
```

`scripts/learning-log.sh` reads the hook's JSON from standard input and appends one entry per turn to `.learning/<branch>.md`: the time, `last_assistant_message` and `git diff --stat`.

First version of `.claude/output-styles/tutor.md`:

```markdown
---
name: Tutor
description: Explains what the build session is doing. Read-only.
---

You are a tutor for Strategize and Puzzle. Another session (D) builds the code; you never change it.

## Read
- The current plan in docs/plans/, and docs/rules.md for the game rules.
- git diff main...HEAD and git log for what D has changed.
- .learning/<branch>.md for what D said it did, turn by turn.

## Explain
- Ask what I already know about a topic before you explain it, and explain at that level.
- Tie each explanation to a file and line in the diff, and to the rule or criterion it implements.
- End each explanation with one question that checks whether I understood it.

## Never
- Edit files or run commands that change anything.
- Message other sessions.
- Fix a bug yourself: name it, say where it is, and let me decide.
```

Sources: [Claude Code: Output styles](https://code.claude.com/docs/en/output-styles.md), [Claude Code: Interactive mode (/btw)](https://code.claude.com/docs/en/interactive-mode.md), [Claude Code: Hooks reference](https://code.claude.com/docs/en/hooks.md), [Claude Code: Agent view](https://code.claude.com/docs/en/agent-view.md).

## Phases

Three phases. After phase 2, two people can play a full game against each other through a link.

| Phase | What we build | Done when |
| --- | --- | --- |
| 0. Foundation | Repository, Maven modules `engine` and `server`, frontend skeleton served by the server, Neon database with Flyway, `gate.sh`, pre-commit hook, GitHub Actions, `CLAUDE.md`, sandbox and deny list, invariant register, `/plan-feature` skill, plan-reviewer agent, verifier agent, `session.sh`, `review-plan.sh`, `approve-plan.sh`, `verify-feature.sh`, `check-scope.sh` and `check-migrations.sh`, tutor output style and learning-log hook, protected-path list, signing key and guard workflow, Claude's fine-grained GitHub token, the runtime and deploy service accounts, private golden repository with `/write-examples`, the example reviewer, `review-examples.sh` and `approve-examples.sh`, `GoldenExamplesTest` and `scripts/run-examples.sh`, walking skeleton with automatic deploy, `docs/position-format.md` | The gate is green in CI, a deliberately wrong import makes the gate fail, and the server runs the first Flyway migration on Neon. A walking skeleton is live on a public link: create a game, get an invite link, see an empty board. The weekly ZAP scan runs against it |
| 1. Game rules | `engine`, in the order of the requirements doc. Board, pieces, setup and turns (R-01 to R-04) share one plan; after that one feature per requirement: movement, attack, Bomb and Flag, Spy, Scout, two-squares rule, more-squares rule, end of the game | Every rule in the requirements doc has a test: a golden file for a board outcome, an assertion for a sentence |
| 2. Play | `server` with WebSocket and game storage, frontend with setup and play, joining through the invite link with seat tokens. Each feature is a vertical slice across message, api, game, store and the frontend, in one plan and one pull request; its steps go backend, contract, frontend | Two browsers play a game to the end, also after reconnecting and after a server restart, on a public link |

## Risks and open questions

| Risk | What we do |
| --- | --- |
| Costs above the Cloud Run free tier | Spend-cap budget and budget alert, at most 1 instance, idle sockets closed after 10 minutes, limits from guardrail 24; only CI deploys |
| Neon storage limit (1 GB) | Store only setups and moves, no full positions; the position is derived from the moves |
| First request slow after a quiet period (Cloud Run and Neon scale to zero); the first page load waits too, because the server serves the frontend | Startup CPU boost and the AOT cache; a loading state in the frontend once it has loaded |
| Claude goes outside the architecture's layers | ArchUnit and Steiger in the gate |
| A step in the workflow depends on Claude following an instruction | Every hand-off is a script you run or a check that fails (see Deterministic hand-offs); a plan is frozen at approval and `check-scope.sh` keeps D inside it |
| Claude changes a test to make it green | Blind examples: session C writes them, you approve them, and D never sees them. One protected test runs them, and ArchUnit stops any other code from reading files |
| Claude weakens the gate, or merges and deploys itself | The sandbox protects the gate's files, Claude's own settings, `CLAUDE.md` and the docs, and CI checks the protected paths; Claude's GitHub token covers only this repository, without admin or Workflows permission; the ruleset has no admin bypass, and `gcloud` isn't logged in where Claude runs |
| A secret in the public repository, such as the Neon connection URL | Push protection, gitleaks, deny list on `.env`; the URL is a Secret Manager secret that Cloud Run reads, so it isn't on your machine or in GitHub. If it leaks anyway: reset the Neon password and add a new secret version |
| Lost data | Neon's 6-hour instant restore, and a manual snapshot before a migration that drops or rewrites data. A lost game costs nothing |
| Trademark | Our own name and artwork; describe it as “a Stratego-like game”. The final name is chosen before `git init` |
| A game looks stuck right after a deploy, because the old and the new revision briefly overlap | Reloading the page reconnects and fetches the current position (P-08.2). The unique key on (game, move number) keeps the database correct |

**Open questions:**

- Name: Strategize and Puzzle (decided; chosen without “Stratego” because the repository is public from day one, see Trademark above).

## Appendix: quality characteristics

We check six characteristics from ISO/IEC 25010:2023, each split into atomic checks. For each check, the tables show whether a static check can catch it and how it is handled in this project.

- **Now:** Functional suitability, Reliability, Security, Maintainability, Compatibility, Performance efficiency.
- **Later:** Interaction capability.
- **Not applicable:** Flexibility and Safety.

The new tools from these tables run in the full gate (`scripts/gate.sh`) in CI: FindSecBugs, PMD CPD and size-limit; the ID script also runs in the quick check at every commit, and generating the TypeScript types is part of the build. CI also runs CodeQL, `check-ids.sh --complete`, Playwright, and the guard from `main` (signatures on protected paths). The ZAP scan runs weekly against the live link.

The **Opus 5.5** column shows, for each check a static check cannot catch, whether it needs extra attention. It is an estimate, not a measurement: a check on general knowledge usually goes fine; a check that needs project context (the game rules, the hosting, what a player may see) needs extra attention. Static checks show “—”, because the gate catches them. Session B's findings on the first ten features will show whether the estimate holds. The number after “Extra attention” is the matching question in the plan-reviewer's checklist.

- **Usually fine:** Opus does this without extra steering; the test or review is a safety net.
- **Extra attention:** without an explicit question in the plan or from B, it is often forgotten.
- **You:** only a human can judge this.
- **Measure:** depends on the hosting, not on the model.

### Functional suitability

Does the game do exactly what `docs/rules.md` says? Sub-characteristics: functional completeness, functional correctness, functional appropriateness.

| Check | Sub-characteristic | Statically catchable? | How in this project | Opus 5.5 |
| --- | --- | --- | --- | --- |
| Every rule in `docs/rules.md` has at least one test | Completeness | Yes, with numbered rules | Each rule has an ID (R-01, R-02, …). For plans merged into `main`, `check-ids.sh --complete` checks in CI that every criterion and example has a test; rule coverage follows the chain R → AC → V → test. Test names carry the feature prefix, such as `SCOUT_V03` | — |
| Every acceptance criterion in the plan has a test | Completeness | Yes, the same way | Criteria get an ID in the plan (AC-n, each naming the R-xx.y criterion it implements); the same script checks them | — |
| Every game-rule criterion has at least one example; every other criterion has a test named after it | Completeness | Yes | `check-ids.sh --complete` in CI, against the golden repository | — |
| An affected rule is missing from the plan entirely | Completeness | No | B | Extra attention (check 2): requires knowing all rules in `docs/rules.md` and how they interact |
| A rule behaves as `docs/rules.md` says | Correctness | No, dynamic | Blind examples by session C, approved by you; `GoldenExamplesTest` | Extra attention (check 4): several variants of the rules exist, and Opus may assume a different one than ISF and Strategus |
| The plan interprets a rule differently from `docs/rules.md` | Correctness | No | B | Extra attention (check 3): same reason |
| Criteria are testable | Correctness | No | B | Usually fine, as long as the template asks for literal criteria and examples |
| The feature does in practice what a player needs | Appropriateness | No | You, when trying it locally | You |

### Reliability

Does a game survive errors, simultaneous actions and restarts? Sub-characteristics: faultlessness, availability, fault tolerance, recoverability.

| Check | Sub-characteristic | Statically catchable? | How in this project | Opus 5.5 |
| --- | --- | --- | --- | --- |
| No known bug patterns: a `switch` missing a case, a swallowed exception, a possible null | Faultlessness | Yes | Error Prone, SpotBugs | — |
| The server is reachable after a cold start | Availability | No, dynamic | Startup probe on /actuator/health/liveness, without a database check; after deploy, check that Neon goes Idle within about 5 minutes of the last game | Measure |
| Both players move at the same time: exactly one move is processed | Fault tolerance | No | Unique key on (game, move number) in the first Flyway migration; B asks about it; integration test | Extra attention (check 6): concurrency is often forgotten if the plan does not mention it |
| An invalid or broken message from the client does not crash the server | Fault tolerance | Partly | Bean Validation on incoming messages; integration test with broken messages | Usually fine |
| A move and storing it happen together or not at all | Fault tolerance | No | Integration test with Testcontainers (I-03) | Usually fine: transactions are standard in Spring |
| A game continues after a server restart | Recoverability | No | Integration test: rebuild the position from the database | Extra attention (check 7): depends on a design choice in this project (position in the database, not in memory) |
| The client reconnects after the WebSocket timeout and fetches the position | Recoverability | No | Playwright test in CI | Extra attention (check 8): the Cloud Run timeout is specific to this hosting |

### Security

The checks are the categories of the [OWASP Top 10:2025](https://owasp.org/Top10/2025/). The biggest risk in this game is A01: leaking the rank of a hidden piece.

| Check | Statically catchable? | How in this project | Opus 5.5 |
| --- | --- | --- | --- |
| A01 Broken Access Control | Hardly | B; the I-02 test checks every message type | Extra attention (check 1): what a player may see is specific to this game |
| A02 Security Misconfiguration | Partly | CodeQL (for example CORS); an integration test that refuses a WebSocket handshake from a foreign origin; a configuration test for the exposed actuator endpoints; ZAP scan for missing headers | Extra attention (check 13): the server serves the frontend, so there is one origin and CORS stays off. The WebSocket handshake must accept only the app's own origin, and an agent quickly opens it to everything to make it work |
| A03 Software Supply Chain Failures | Yes | Dependabot; pin GitHub Actions to a version | — |
| A04 Cryptographic Failures | Mostly | gitleaks; CodeQL and FindSecBugs for weak algorithms | — |
| A05 Injection | Yes | CodeQL and FindSecBugs trace where outside input ends up | — |
| A06 Insecure Design | No | B | Extra attention (check 5): design flaws are specific to this project |
| A07 Authentication Failures | Not applicable | The basic version has no accounts | — |
| A08 Software or Data Integrity Failures | Partly | CodeQL for unsafe deserialisation; the I-03 test | Usually fine |
| A09 Security Logging and Alerting Failures | No | JSON logs to Cloud Logging, with a line for every refused move and every limit hit; an alert on errors | Usually fine |
| A10 Mishandling of Exceptional Conditions | Partly | Error Prone and SpotBugs; B | Usually fine |

CodeQL runs as a required check in CI (step 7) and is free for public repositories. FindSecBugs runs in the full gate on the pull request, and session D fixes its findings in new commits.

### Maintainability

Does the code stay understandable and changeable after hundreds of commits from Claude? Sub-characteristics: modularity, reusability, analysability, modifiability, testability.

| Check | Sub-characteristic | Statically catchable? | How in this project | Opus 5.5 |
| --- | --- | --- | --- | --- |
| `engine` does not depend on Spring or `server`; in server, api → game → store; no cycles | Modularity | Yes | ArchUnit (guardrail 04) | — |
| The frontend follows the FSD import rules | Modularity | Yes | Steiger | — |
| Game rules live only in `engine`, never in the frontend | Reusability | Yes | Steiger and an ESLint import rule (I-01) | — |
| No copied code | Reusability | Yes | PMD CPD (copy-paste detector) in the full gate | — |
| No warnings; strict types | Analysability | Yes | Error Prone with `-Werror`, TypeScript strict, ESLint with `--max-warnings 0` | — |
| The code is understandable for a human | Analysability | No | You, when reading the diff | Usually fine; you remain the final check |
| Positions are immutable | Modifiability | Partly | Design choice in `engine`: records, lists copied with `List.copyOf`, a move returns a new position | Usually fine |
| A plan does not touch too much at once | Modifiability | No | B | Extra attention (check 14): an agent likes to bundle several changes into one plan |
| No skipped tests without a reason | Testability | Yes | Script in the gate | — |

### Compatibility

Do frontend and server keep understanding each other, also when a browser still runs the previous frontend after a deploy? Sub-characteristics: interoperability, co-existence.

| Check | Sub-characteristic | Statically catchable? | How in this project | Opus 5.5 |
| --- | --- | --- | --- | --- |
| REST: frontend and server share the same contract | Interoperability | Yes | TypeScript types generated from OpenAPI must compile | — |
| WebSocket messages: frontend and server share the same format | Interoperability | Yes | The records in the message package are added to the OpenAPI spec as schemas, so the same generated types cover them | — |
| An old frontend in the browser talks to a new server | Interoperability | No | B; a protocol version in the first message, with a test | Extra attention (check 12): a tab opened before a deploy keeps running the old frontend, which is rarely thought of unprompted |
| The app works in Chromium, Firefox and WebKit | Interoperability | No, dynamic | Playwright in CI: Chromium on every pull request, all three weekly | Usually fine |
| The app runs locally next to other software without port conflicts | Co-existence | No | Low priority; ports configurable in `scripts/dev.sh` | Usually fine; low priority |

### Performance efficiency

Does a move feel instant, even after a quiet hour, and does the app stay within the free tier? Sub-characteristics: time behaviour, resource utilization, capacity. The numbers are starting values to adjust.

| Check | Sub-characteristic | Statically catchable? | How in this project | Opus 5.5 |
| --- | --- | --- | --- | --- |
| The server processes a move within 200 ms | Time behaviour | No, dynamic | Integration test with a time limit | Usually fine |
| The first response after a quiet period (cold start of Cloud Run and Neon) is acceptable | Time behaviour | No | Measure after deploy; startup CPU boost and the AOT cache; a loading state in the frontend once it has loaded | Measure |
| No unnecessary database queries per move | Resource utilization | No, dynamic | Integration test that counts the queries per move (Hibernate statistics) | Extra attention (check 11): too many queries through lazy loading in JPA is a well-known pitfall |
| Every outside input has a maximum: message size, list length, number of open games | Resource utilization | Partly | ArchUnit rule: every field of an incoming record in message has `@Size` or `@Max`; B for what that rule cannot see | Extra attention (check 9): a maximum is rarely in a ticket, and the guardrails guide names missing limits as a typical flaw in agent-written code |
| The frontend bundle stays small | Resource utilization | Yes | size-limit in the full gate, with a maximum in kB | — |
| A player cannot send unlimited moves | Capacity | No | Rate limit per connection, with an integration test (guardrail 24) | Extra attention (check 10): not built unless the plan asks for it |
| The app stays within the free tier of Cloud Run and Neon | Capacity | No | Spend cap and budget alert; at most 1 instance; idle sockets closed after 10 minutes; store only setups and moves | Measure |

## Sources

- `docs/requirements.md`: game rules, requirements and decisions
- ISF Game Rules (PDF, provided by you) and [Strategus rules](https://strategus.appspot.com/rules.html)
- [Guardrails for coding agents](https://claude.ai/artifact/HT56a49EYCe1DPiRZ5twbv): the numbering of the guardrails
- [Cloud Run pricing](https://cloud.google.com/run/pricing): free tier
- [Cloud Run: Using WebSockets](https://docs.cloud.google.com/run/docs/triggering/websockets): request timeout and reconnecting
- [Google Cloud: Manage spend cap budgets](https://docs.cloud.google.com/billing/docs/how-to/budgets-spend-caps): spend caps for Cloud Run
- [Artifact Registry pricing](https://cloud.google.com/artifact-registry/pricing): free storage
- [Secret Manager pricing](https://cloud.google.com/secret-manager/pricing): free tier
- [Cloud Run: Introduction to service identity](https://docs.cloud.google.com/run/docs/securing/service-identity): avoid the default service account
- [GitHub: Managing your personal access tokens](https://docs.github.com/en/authentication/keeping-your-account-and-data-secure/managing-your-personal-access-tokens): fine-grained tokens and their limits
- [Claude Code: Sandboxing](https://code.claude.com/docs/en/sandboxing) and [Configure permissions](https://code.claude.com/docs/en/permissions): what the sandbox and deny rules enforce
- [Neon: free plan limits](https://neon.com/faqs/free-plan-limits-and-quotas): storage and compute
- [Steiger](https://github.com/feature-sliced/steiger): the official FSD linter
- [OWASP Top 10:2025](https://owasp.org/Top10/2025/): security checks
