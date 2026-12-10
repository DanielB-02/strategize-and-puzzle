# Strategize and Puzzle

A two-player browser game in the spirit of Stratego, played exactly by [docs/rules.md](docs/rules.md). Player 1 creates a game and sends an invite link; each browser keeps a secret seat token. No accounts.

What it is and how it's built: [docs/brief.md](docs/brief.md). The full plan: [docs/project-plan.md](docs/project-plan.md).

**State:** a walking skeleton. You can create a game, copy the invite link and see an empty board. The invite link opens a page that says joining isn't built yet.

## Run it locally

Needs JDK 25, Node (version in `frontend/.nvmrc`), Docker and gitleaks 8.19 or newer.

```bash
git config core.hooksPath .githooks   # once: every commit runs the quick check
npm --prefix frontend ci
scripts/dev.sh                        # Postgres in Docker, the frontend built into the server, http://localhost:8080
```

| Command | What it does |
| --- | --- |
| `scripts/gate.sh --quick` | What every commit runs, in about a minute and without Docker: gitleaks, the skip check, ESLint, Steiger, the frontend tests and build, Maven with Error Prone, the unit and architecture tests, and the API contract check |
| `scripts/gate.sh` | The full gate, as in CI: the above plus the integration tests on Postgres (needs Docker), SpotBugs with FindSecBugs, PMD CPD and size-limit |
| `scripts/run-examples.sh [feature]` | The blind examples from the golden repository: failing ones by ID, criterion and the engine's own outcome. Runs in your terminal and in CI, not in a Claude session |
| `npm --prefix frontend run e2e -- --project=chromium` | Playwright against the jar on port 8080. Build the jar first and set `DATABASE_URL`; `scripts/dev.sh --background` does both |
| `scripts/check-live.sh <URL>` | Checks a running server from outside: liveness, security headers, creating a game, the invite link and the WebSocket handshake |

Never skip the commit hook with `--no-verify`.

## The API contract

A server test writes the OpenAPI spec to `frontend/src/shared/api/openapi.json`, and the frontend's types (`schema.d.ts`) are generated from it. Both are committed. When you change a message record or an endpoint, run the quick gate once: it regenerates both files and refuses the commit until you stage them.

## Continuous integration

`.github/workflows/ci.yml` runs on every pull request and on every push to `main`:

| Job | What it does |
| --- | --- |
| `gate` | `scripts/gate.sh`, the full gate. It also lists every changed build file or guard in the job summary |
| `e2e` | Playwright in Chromium against the jar, with Postgres as a service |
| `examples` | The blind examples, with only `engine` built next to them. Skipped until the variable `GOLDEN_REPOSITORY` is set, and for Dependabot |
| `codeql` | CodeQL for Java and TypeScript |
| `deploy` | Only on `main`, after `gate` and `e2e` are green. Skipped until the variable `GCP_PROJECT` is set |

## Deploy

Every merge to `main` deploys:

1. The job logs in to Google Cloud through Workload Identity Federation. Only this repository and `refs/heads/main` are accepted, and the job runs in the environment `production`.
2. Jib builds the server image, with the frontend inside, and pushes it to Artifact Registry as `server:<commit>`.
3. `gcloud run services replace` applies `.github/deploy/service.yaml`: one instance at most, a 60-minute timeout for WebSockets, startup CPU boost, the startup probe on `/actuator/health/liveness`, and `DATABASE_URL` from the secret `neon-url`.
4. `scripts/check-live.sh` checks the live service. If it fails, the job is red and the new revision is live anyway: roll back as below.

Flyway migrates the database when the new revision starts. Migrations stay compatible with the previous release (add first, remove later), so the previous revision still runs on the new schema.

## Roll back

**Preferred:** revert the change on a branch, open a pull request and merge it. CI checks the revert, and the deploy job puts the old code live. The repository and Cloud Run stay in step.

**When it can't wait:** send all traffic back to the previous revision, then revert as above.

```bash
gcloud run revisions list --service strategize-and-puzzle --region <region>
gcloud run services update-traffic strategize-and-puzzle --region <region> --to-revisions <previous revision>=100
```

The next merge to `main` sends traffic to the newest revision again. Never roll back a migration: write a new one.
