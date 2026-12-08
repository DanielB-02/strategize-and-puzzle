# Phase 0 checklist

Remaining phase 0 work, compared with `docs/project-plan.md` (Phases table, phase 0, and the chapter Working with Claude Code) on 2026-12-08. The plan now includes the deterministic hand-offs (Working with Claude Code, Deterministic hand-offs).

**Who:** *Claude* = Claude Code in this repository. *You* = everything on GitHub, in Google Cloud and with your signing key. *You (Claude drafts)* = a protected path: Claude writes the draft to `.drafts/` under the same path (for example `.drafts/scripts/check-skips.sh`), and you read it, copy it into place and commit it, signed. `.drafts/` is in `.gitignore`.

**Protected paths, in two steps.** Today the sandbox protects `.githooks/`, `scripts/`, `.github/`, the architecture tests, `GoldenExamplesTest`, the linter configs and `.gitleaks.toml`. Item 37 adds `.claude/`, `CLAUDE.md` and `docs/` (except a feature's `plan.md` and `deviations.md`, and this checklist until item 66 deletes it, so Claude can tick items off). So Claude writes those files before item 37, and only drafts them after it.

**Propose first** = a dependency or tool the brief doesn't name. Per `CLAUDE.md` phase 0, Claude proposes it before adding it.

## Rounds

Work in rounds, not one item per request. Each round ends where the next step needs your approval or your signing key. Within a round, Claude works through the items in order, one commit per item, without stopping.

| Round | Items | Stops for you |
|---|---|---|
| A. Proposal | One proposal for every "propose first" dependency (items 2, 3, 4, 11, 13, 14): versions, why, alternatives | One approval |
| B. Claude builds | 1–8, 11 (dependency), 13–21, 27–32 | None until the round is done |
| C. Drafts | 9, 10, 11 (config), 12, 22–25, 33–36, 67–70, written to `.drafts/`; 71 written directly | One sitting: you read, copy into place and commit, signed |
| D. Lock and dry run | 37, 38 | Your signed commit, then the dry run together |
| E. Golden repository, CI, deploy | 39–66 | Several; mostly your items, with drafts for the workflows |

You can do items 44, 48 and 51–55 any time, in parallel with rounds A to C: they don't depend on anything Claude builds. Don't run Claude sessions in parallel in phase 0: most items touch the same `pom.xml`, `package.json` and `gate.sh`.

## Status (end of 2026-12-08)

- **Round A done.** The proposal and its approval are in `docs/phase0-proposal.md`: Spring Boot 4.2.0 with springdoc 3.2.1; the image build (Jib or Buildpacks) is decided at item 56; the FSD skill is local and gitignored (option b).
- **Round B done:** items 1–8, 11, 13–21, one commit each on `phase0/sandbox`. Item 27 is committed only for `.learning/` in `.gitignore`.
- **Moved to round C:** Claude may not change its own settings, so items 27–32 are drafts in `.drafts/.claude/`: `settings.json` (adds only `autoMemoryEnabled: false`, the `SendMessage` and `Edit(~/.claude/**)` deny rules and the async Stop hook), `settings.plan.json`, `settings.review.json`, `settings.tutor.json`, `agents/plan-reviewer.md`, `skills/plan-feature/SKILL.md`, `output-styles/tutor.md`. Review them in the round C sitting.
- **Added:** session E, the verifier (items 67–71, plan section "Session E: the verifier").
- **Round C drafted (2026-12-08):** items 9, 10, 11 (config), 12, 22–25, 33–36 and 67–70 are in `.drafts/` under their real paths; item 71 and the `.verify/` line of item 69 are committed. Item 70 lives in `check-ids.sh` (`--complete`). What was tested: the ArchUnit drafts ran from a temporary package against deliberate violations; the whole quick gate ran green with every draft in place (38 s, gitleaks stubbed); the plan → review → approve → build → verify → reopen flow ran in a scratch repository with a fake `claude` and signed commits. Not tested: `dev.sh` (Docker), the full gate, and real `claude` runs (item 38).
- **Incoming messages (item 10, decided 2026-12-08):** incoming records live in `message.in`, outgoing records in `message.out`. `ServerRulesArchitectureTest` refuses a record anywhere else in `message`, so no record can skip the checks on incoming fields because of its name or place. A suffix such as `Request` would let a `MoveCommand` slip through without a warning. Tested with temporary records: a record directly in `message`, and one in `message.in` without limits and with a colour field, fail; valid ones pass. Session A names files in these subpackages in its allowed files.

### Open points for round C and later

1. **Item 10 vs item 16.** `OpenApiSpecTest` writes `frontend/src/shared/api/openapi.json` with `java.nio.file` (write only, never reads). The ArchUnit draft needs a second, write-only exception for that one test, or another way to write the spec.
2. **Item 25.** The gate must fail when `openapi.json` or `shared/api/schema.d.ts` differ after the tests and `npm run gen:api` (`git diff --exit-code`). The full gate runs `mvn -Pfull verify` (SpotBugs, CPD, Failsafe for `*IT`) and `npm run size`; the quick check needs `npm run build` before the Maven build, so the frontend is packaged.
3. **Item 37.** The Claude Code docs don't say whether sandbox `allowWrite` can make an exception inside a `denyWrite` folder (needed for `plan.md`, `deviations.md` and this checklist). Permission allow rules can't carve exceptions out of deny rules, which is why the drafts use `defaultMode: "dontAsk"` with narrow allow rules. Test it before relying on it.
4. **Item 36.** The Stop hook in the `settings.json` draft calls `scripts/learning-log.sh`, which doesn't exist yet, and it also fires in the tutor session; the script could skip plan mode.
5. **Sandbox enforcement.** `npx playwright install chromium` downloaded from a host that isn't in the network allowlist and wrote to `~/.cache`, which the sandbox settings don't allow. Check that the sandbox enforces as intended (the user, not Claude).
6. **Item 52.** The `neon-url` secret must be a JDBC URL: `jdbc:postgresql://<host>/<db>?user=<user>&password=<password>&sslmode=require`, not Neon's `postgresql://` URI.
7. **openapi-typescript 7.13.0** declares `typescript ^5.x` as a peer; an npm `overrides` entry in `frontend/package.json` points it at TypeScript 6. Generation was checked with a sample spec. Drop the override when upstream supports TypeScript 6.
8. **Not run yet:** the integration tests (`StrategizeAndPuzzleApplicationIT`, `FirstMigrationIT`; no Docker in the sandbox, so the first migration has never run on Postgres) and the Playwright smoke test (Chromium lacks system libraries on this machine: `sudo npx playwright install-deps`). CI is the first place both run.
9. **Steiger** runs without the FSD plugin until `frontend/steiger.config.js` (item 11, config) is in place.
10. **Item 49, undecided.** Claude recommends allowing only merge commits on `main` (no squash), so the user's signed commits on protected paths stay in `main`'s history.

Added in round C. Points 1, 2, 4 and 9 above are handled in the drafts: `ForbiddenAccessArchitectureTest` lets `OpenApiSpecTest` call only `Path.of`, `Path.getParent`, `Files.createDirectories` and `Files.writeString`; `gate.sh` builds the frontend before Maven and checks the contract drift; `learning-log.sh` skips plan mode and `LEARNING_LOG=off` (set by `session.sh tutor`, `review-plan.sh` and `verify-feature.sh`); `steiger.config.js` turns on the FSD plugin.

11. **Item 12 deviates from the plan:** ESLint's own `no-restricted-imports` instead of `import/no-restricted-paths`, which needs `eslint-plugin-import`, a new dependency. Claude couldn't read the current `eslint.config.js`, so the draft is a whole file: keep your base and copy the I-01 block if they differ.
12. **Item 25, `gate.sh` is a full replacement** for the same reason. gitleaks is not installed on this machine; once this gate is in place, every commit fails until it is. The gitleaks command line (`gitleaks git --staged`, `--log-opts`) is unverified: check it with `gitleaks git --help`.
13. **Test names for criteria without an R criterion:** `check-ids.sh --complete` looks for `<feature> AC-<n>` (for example `create-game AC-2`) in a test source, because AC numbers repeat across plans. `CLAUDE.md` and the template only say "the criterion's ID in its name". Decide before item 37 whether to write the exact form there.
14. **`check-scope.sh` lets branches other than `feature/*` and `dependabot/*` through** (needed in phase 0). Decide later whether CI refuses them.
15. **`approve-plan.sh --reopen <feature>`** is new: it removes `approved.sha256` (signed), so session A can change an approved plan, which is then reviewed and approved again. Without it, `check-scope.sh` refuses every change to an approved plan, including the one you asked for.
16. **Scheduling rule vs. idle sockets:** item 10 forbids `@Scheduled`, `@EnableScheduling` and `TaskScheduler`. Closing a socket after 10 minutes without a move (phase 2, guardrail 24) needs a timer that never touches the database; that feature's plan must name how (for example the WebSocket container's idle timeout).
17. **Session E, unverified until the dry run (item 38):** `verify-feature.sh` runs E with `--restricted`, so `settings.verify.json` holds the whole configuration (the base can't be narrowed by merging). Check that `--agent verifier` still finds the agent, that the sandbox reaches `localhost:8080`, and the settings keys (Claude couldn't compare them with the current `settings.json`). Also unverified: whether the Stop hook sends `last_assistant_message` (`learning-log.sh` falls back to the transcript).
18. **`ForbiddenAccessArchitectureTest` needs engine's test classes:** run the server tests from the root or with `-am`. The full gate passes `-Dgolden.dir`; item 42 can read that property.

## Notes from the comparison

- The plan puts the Maven parent at `backend/pom.xml`. The repository has it at the root `pom.xml`. The items below use the root `pom.xml`.
- The plan's first version of `CLAUDE.md` has a `## Structure` section. The current `CLAUDE.md` gets that from `docs/brief.md` instead (see item 61).

## Already in the repository

- Repository on `main` with an HTTPS remote. Maven Wrapper, root parent `pom.xml` with modules `engine` and `server`. Spring Boot 4.1.3 as a BOM; ArchUnit 1.5.1.
- `engine` (JDK only, `Player` + test) and `server` (Web MVC, WebSocket, Validation, application test).
- `EngineArchitectureTest` (it covers part of guardrail 04).
- Frontend skeleton: React, TypeScript `strict`, Vite, FSD layers `app`, `pages`, `shared`, and ESLint with `--max-warnings 0`.
- `scripts/gate.sh` and `.githooks/pre-commit`, with `core.hooksPath` set to `.githooks`. Their content isn't checked here: Claude can't read protected paths.
- `CLAUDE.md` with the brief, `docs/rules.md`, `docs/requirements.md`. The workflow sections are updated for the deterministic hand-offs.
- `.claude/settings.json`: sandbox, credentials, network allowlist and deny list (guardrail 21, first part).
- `.claude/settings.local.json` (holds `GH_TOKEN`) is in `.gitignore`. That suggests Claude's fine-grained token exists; item 26 checks it.

## Remaining items, in order

### 1. Build and backend foundation

| # | Item | Who | Plan section |
|---|---|---|---|
| 1 | Check once for newer patch releases of Spring Boot, the plugins, ArchUnit and the npm packages | Claude | Stack |
| 2 | Error Prone with `-Werror` in the root `pom.xml` (propose first) | Claude | Guardrails (03) |
| 3 | SpotBugs with FindSecBugs and PMD CPD in the root `pom.xml`, run in the full gate only (propose first) | Claude | Stack; Working with Claude Code (When the gate runs) |
| 4 | Add Data JPA, Flyway, the PostgreSQL driver, Testcontainers and springdoc-openapi to `server`. Propose first: Actuator (liveness probe) and Jib | Claude | Stack; Free hosting |
| 5 | Packages `api`, `game`, `store`, `message` in `server` | Claude | Backend: layers |
| 6 | Server config: Hikari `minimumIdle=0`, at most 3 connections, no keepalive; database health check off; only the health groups exposed; `/actuator/health/liveness`; JSON logging; `DATABASE_URL` from the environment | Claude | Free hosting (Points of attention) |
| 7 | Configuration test for item 6 (Hikari values, database health check off, exposed endpoints) | Claude | Backend: layers (static checks); Working with Claude Code (Deterministic hand-offs) |
| 8 | First Flyway migration | Claude | Phases (phase 0) |
| 9 | ArchUnit, layers: `api` → `game` → `store` with `message` at the bottom, no cycles, `message` free of `server`/`engine`, `api` never uses `store`/`engine` | You (Claude drafts) | Guardrails (04); Backend: layers |
| 10 | ArchUnit, other rules: no `java.io`/`java.nio.file`/`System.getenv`/reflection in `engine` or in tests except `GoldenExamplesTest`; no `@Scheduled`/`@EnableScheduling`/`TaskScheduler`; every incoming `message` record component has `@Size` or `@Max`; no incoming record has a colour field | You (Claude drafts) | Guardrails (10); Backend: layers (static checks) |

### 2. Frontend foundation and contract

| # | Item | Who | Plan section |
|---|---|---|---|
| 11 | Steiger, pinned (propose first), with `frontend/steiger.config.js` | Claude for the dependency; You (Claude drafts) for the config | Frontend: FSD; Guardrails (04) |
| 12 | ESLint `import/no-restricted-paths`: game types only from `shared/api` (I-01), in `eslint.config.js` | You (Claude drafts) | Backend: layers (static checks); Invariants I-01 |
| 13 | Frontend unit test runner and size-limit (propose first) | Claude | Working with Claude Code (When the gate runs) |
| 14 | Install the official FSD skill for Claude (propose first) | Claude | Frontend: FSD |
| 15 | Frontend build packaged into the server, with long cache headers for the hashed assets | Claude | Stack; Free hosting (Static files) |
| 16 | springdoc spec with the `message` records as schemas. A test writes the spec to a committed file and fails on drift; openapi-typescript generates the types into `shared/api` | Claude | Stack (API contract) |
| 17 | Playwright set up in `frontend` | Claude | Stack (Tests) |

### 3. Docs (before item 37 protects them)

| # | Item | Who | Plan section |
|---|---|---|---|
| 18 | `docs/INVARIANTS.md` with I-01 to I-03, each with its guard | Claude | Guardrails (06, Invariants) |
| 19 | `docs/position-format.md` (first version from the plan) | Claude | Working with Claude Code (Golden file format) |
| 20 | `docs/plans/TEMPLATE.md`: the new template, with Allowed files as `check-scope.sh` input, Destructive migrations, Q-n with `Answer:`, and F-n decisions | Claude | Working with Claude Code (Template) |
| 21 | `docs/protected-paths.txt`: the full list, in a format the guard and the consistency check can read | Claude | Guardrails (21); Repository structure |

### 4. Scripts for the gate

| # | Item | Who | Plan section |
|---|---|---|---|
| 22 | `scripts/check-skips.sh` | You (Claude drafts) | Guardrails (13) |
| 23 | `scripts/check-ids.sh` with `--plan` and `--complete`, for the `docs/plans/<feature>/` layout (AC-n, Q-n, F-n) | You (Claude drafts) | Working with Claude Code (Blind examples, Order per feature) |
| 24 | `scripts/check-scope.sh`: `plan.md` matches `approved.sha256`; changed files on the branch are within Allowed files; Dependabot branches exempt. Also `scripts/check-migrations.sh`: applied migrations unchanged; a destructive statement only if the plan lists it | You (Claude drafts) | Guardrails (20); Working with Claude Code (Deterministic hand-offs); Free hosting (Rollback) |
| 25 | Complete `scripts/gate.sh`: `--quick` (Error Prone build, unit tests, ArchUnit, ESLint, frontend tests, Steiger, check-skips, check-scope, check-migrations, gitleaks, ID format; plan-only commits run only gitleaks, IDs and check-scope), plus full mode with the protected-paths consistency check. Also `.gitleaks.toml`, and `scripts/dev.sh` (sets `core.hooksPath`; Postgres in Docker, server, frontend) | You (Claude drafts) | Guardrails (17, 21, 22); Working with Claude Code (When the gate runs) |

### 5. Claude Code workflow (sessions A, B, D and the tutor)

| # | Item | Who | Plan section |
|---|---|---|---|
| 26 | Check that the fine-grained token covers only this repository: Contents and Pull requests read/write; Actions and Commit statuses read; no Administration, Secrets or Workflows. Check that git and gh use it | You | Free hosting (Claude's GitHub access) |
| 27 | Base `.claude/settings.json`: auto memory off (check the key name), `SendMessage` denied, `Edit(~/.claude/**)` denied, async `Stop` hook for the learning log; `.learning/` in `.gitignore` | Claude | Guardrails (21); Working with Claude Code (Session launcher); Learning flow |
| 28 | `.claude/settings.plan.json`: Edit and Write only on `docs/plans/*/plan.md`; `Agent` and `SendMessage` denied | Claude | Working with Claude Code (Session A, Session launcher) |
| 29 | `.claude/settings.review.json` (read-only) and `.claude/settings.tutor.json` (plan mode, Tutor style, no edits, no sandbox writes in the checkout, no `Agent`/`SendMessage`) | Claude | Working with Claude Code (Session launcher); Learning flow |
| 30 | `.claude/agents/plan-reviewer.md` (numbered findings F-n, no hook) | Claude | Working with Claude Code (Plan reviewer) |
| 31 | `.claude/skills/plan-feature/SKILL.md` (ends with a commit and points you to `review-plan.sh`) | Claude | Working with Claude Code (Session A) |
| 32 | `.claude/output-styles/tutor.md` | Claude | Learning flow |
| 33 | `scripts/session.sh` (`plan`, `build`, `tutor`): `--setting-sources project,local`, the session's settings file, fixed first prompt, never resumes; `build` refuses an unapproved plan; `plan` creates `feature/<feature>` | You (Claude drafts) | Working with Claude Code (Session launcher, Order per feature) |
| 34 | `scripts/review-plan.sh`: refuses on a failing ID check; runs plan-reviewer headless (`-p`, `--agent`, `--tools Read,Grep,Glob`, `--no-session-persistence`) with only the path; writes `review.md` with the reviewed commit; commits it, signed | You (Claude drafts) | Working with Claude Code (Order per feature, step 2) |
| 35 | `scripts/approve-plan.sh`: refuses on a failing ID check, a missing review, or an open F-n or Q-n; shows the diff since the review; writes `approved.sha256`; commits it, signed | You (Claude drafts) | Working with Claude Code (Order per feature, step 3) |
| 36 | `scripts/learning-log.sh` | You (Claude drafts) | Learning flow |
| 67 | `.claude/agents/verifier.md` (session E, added 2026-12-08): the methods and report format from the plan, findings V-n with severity and steps to reproduce, no fixes | You (Claude drafts) | Working with Claude Code (Session E: the verifier) |
| 68 | `.claude/settings.verify.json`: headless, Read, Grep, Glob and a sandboxed Bash that writes only to `.verify/` and reaches only the local app; no Edit, Write, `Agent` or `SendMessage` | You (Claude drafts) | Working with Claude Code (Session launcher) |
| 69 | `scripts/verify-feature.sh`: refuses an unapproved plan or a red quick check; starts the app with `dev.sh`; runs the verifier headless (`-p`, `--agent verifier`, `--no-session-persistence`) with only the plan's path; writes `verification.md` with the verified commit; commits it, signed. Also `.verify/` in `.gitignore` | You (Claude drafts) | Working with Claude Code (Order per feature, step 5b) |
| 70 | `check-ids.sh --complete` (extends item 23): refuses a feature without `verification.md`, and a blocker or major V-n without an answer in `deviations.md` | You (Claude drafts) | Working with Claude Code (Deterministic hand-offs) |
| 71 | `CLAUDE.md` rule for D: answer every blocker and major V-n in `deviations.md` (fixed in a commit with a test, or disputed and stop). Before item 37 locks `CLAUDE.md` | Claude | Working with Claude Code (First version of CLAUDE.md) |
| 37 | Lock: add `.claude/`, `CLAUDE.md` and `docs/` (except `plan.md`, `deviations.md` and, until item 66, this checklist) to the sandbox `denyWrite` and the `Edit` deny rules, matching `docs/protected-paths.txt` | Claude writes it; You commit it, signed | Guardrails (21) |
| 38 | Dry run: plan a throwaway feature through `session.sh plan` → `review-plan.sh` → `approve-plan.sh` → `session.sh build`. Then run `verify-feature.sh` (session E) on it, and check that the verifier reaches the app on `localhost` from the sandbox without other network access (otherwise use the fallback in the plan). Check that each refusal fires (unanswered F-n, changed `plan.md`, file outside scope, unanswered blocker V-n). Then delete the branch | You, with Claude as sessions A and D | Working with Claude Code (Deterministic hand-offs) |

### 6. Golden repository and blind examples

| # | Item | Who | Plan section |
|---|---|---|---|
| 39 | Create the private repository `strategize-and-puzzle-golden` and check it out next to this one | You | Working with Claude Code (The golden repository) |
| 40 | In the golden repository: `/write-examples` skill, `example-reviewer` agent, `review-examples.sh`, `approve-examples.sh` (refuses unreviewed or changed examples), its own `.claude/settings.json` (no writes to this repository, `golden/` or the scripts; auto memory off) and `settings.review.json`. This session can't read it, so a Claude session started there drafts it | You (Claude in the golden repo drafts) | Working with Claude Code (The golden repository) |
| 41 | Add the golden repository's path to `denyRead` and `denyWrite` in `.claude/settings.json` | You (Claude drafts) | Guardrails (21) |
| 42 | `GoldenExamplesTest` (ID, criterion and D's outcome only; never the expected outcome) and `scripts/run-examples.sh` | You (Claude drafts) | Working with Claude Code (Blind examples) |
| 43 | Read-only deploy key on the golden repository, with its private half as a secret in this repository | You | Working with Claude Code (The golden repository, In CI) |

### 7. GitHub: signing, CI and protection

| # | Item | Who | Plan section |
|---|---|---|---|
| 44 | SSH signing key with a passphrase or touch, git set to sign with it, public key in `.github/allowed_signers` | You | Working with Claude Code (The golden repository); Guardrails (21) |
| 45 | `.github/workflows/ci.yml`: full gate, golden checkout with the deploy key, `check-ids.sh --complete`, protected-paths consistency check, Playwright (Chromium), CodeQL; `permissions: contents: read`; actions pinned to a commit hash; no golden artifacts | You (Claude drafts) | Working with Claude Code (When the gate runs); Stack (Build) |
| 46 | `.github/workflows/guard.yml` on `pull_request_target`: signatures on every path in `docs/protected-paths.txt`, read from `main`, metadata only | You (Claude drafts) | Working with Claude Code (The golden repository) |
| 47 | `.github/dependabot.yml` and Dependabot turned on | You (Claude drafts the file) | Guardrails (23) |
| 48 | Turn on push protection (secret scanning) | You | Guardrails (22) |
| 49 | Ruleset on `main`: no direct pushes, no force pushes, CI and guard required, no admin bypass. Second ruleset on all other branches: no force pushes, no deletions | You | Free hosting; Working with Claude Code (Deterministic hand-offs) |
| 50 | Protected GitHub environment for the deploy job | You | Free hosting (Deploy) |

### 8. Google Cloud and Neon

| # | Item | Who | Plan section |
|---|---|---|---|
| 51 | Google Cloud project with billing, a spend-cap budget on Cloud Run and a budget alert | You | Free hosting |
| 52 | Neon project; store the direct connection string (not `-pooler`) as Secret Manager secret `neon-url` | You | Free hosting (Secrets) |
| 53 | Artifact Registry repository with a cleanup policy that keeps the last 2 images | You | Free hosting |
| 54 | Runtime service account (secretAccessor on `neon-url`, logWriter) and deploy service account (run.developer, artifactregistry.writer, serviceAccountUser on the runtime account) | You | Free hosting (Google Cloud accounts) |
| 55 | Workload Identity Federation provider that accepts only this repository and `refs/heads/main`; an alert on errors in the logs | You | Free hosting (Deploy, Logging) |

### 9. Walking skeleton and deploy

| # | Item | Who | Plan section |
|---|---|---|---|
| 56 | Jib image build with the frontend inside, and Spring Boot's AOT cache | Claude | Free hosting (Deploy, Startup time) |
| 57 | Walking skeleton: create a game, get an invite link, see an empty board. Includes the integration test that refuses a WebSocket handshake from a foreign origin | Claude | Phases (phase 0); Appendix (A02) |
| 58 | `.github/deploy/service.yaml` (max instances 1, timeout 3600, startup CPU boost, liveness startup probe, `DATABASE_URL` from `neon-url`, runtime service account) and the deploy job in `ci.yml` that applies it on merge to `main`, through WIF, in the protected environment | You (Claude drafts) | Free hosting (Deploy) |
| 59 | `README.md`: how to run, deploy and roll back | Claude | Free hosting (Rollback); Repository structure |
| 60 | Weekly workflow: Playwright in Chromium, Firefox and WebKit, and the ZAP scan against the live link, which opens an issue on findings | You (Claude drafts) | Working with Claude Code (When the gate runs); Free hosting |

### 10. Done when

| # | Item | Who | Plan section |
|---|---|---|---|
| 61 | Remove the "Phase 0" section from `CLAUDE.md`, and add a `## Structure` section if the brief isn't enough | You (Claude drafts) | Working with Claude Code (First version of CLAUDE.md) |
| 62 | The gate is green in CI on a pull request | Claude opens it; You merge | Phases (phase 0) |
| 63 | A deliberately wrong import (backend and frontend) makes the gate fail, on a throwaway branch that is never merged | Claude | Phases (phase 0) |
| 64 | The server runs the first Flyway migration on Neon | You (check in Cloud Run logs or Neon) | Phases (phase 0) |
| 65 | The walking skeleton is live on a public link, and the weekly ZAP scan has run against it | You | Phases (phase 0) |
| 66 | Delete this checklist and remove its exception from the protected-path list | You (Claude drafts) | — |
