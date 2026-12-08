# Phase 0, round A: dependency proposal

The "propose first" items of `docs/phase0-checklist.md` (2, 3, 4, 11, 13, 14) in one proposal. Versions are the latest releases on Maven Central and npm on 2026-12-08. Nothing is added until you approve; round B adds them. Delete this file with the checklist (item 66).

## Summary

| Item | Proposed | Version | Where |
|---|---|---|---|
| 2 | Error Prone, plus `-Xlint:all -Werror` | `error_prone_core` 2.53.0 | root `pom.xml`, `.mvn/jvm.config` |
| 3 | SpotBugs + FindSecBugs | `spotbugs-maven-plugin` 4.10.5.0 (SpotBugs 4.10.5), `findsecbugs-plugin` 1.14.0 | root `pom.xml`, profile `full` |
| 3 | PMD CPD | `maven-pmd-plugin` 3.28.0 with PMD 7.30.0 | root `pom.xml`, profile `full` |
| 4 | Spring Boot Actuator | from the Boot 4.1.3 BOM | `server` |
| 4 | Jib | `jib-maven-plugin` 3.5.3 | `server` (used from item 56) |
| 11 | Steiger + FSD plugin, pinned exactly | `steiger` 0.10.0, `@feature-sliced/steiger-plugin` 0.8.2 | `frontend` devDependencies |
| 13 | Vitest, jsdom, Testing Library | `vitest` 5.1.2, `jsdom` 31.0.1, `@testing-library/react` 16.3.3, `@testing-library/dom` (its peer) | `frontend` devDependencies |
| 13 | size-limit, file preset | `size-limit` 14.3.0, `@size-limit/file` 14.3.0 | `frontend` devDependencies |
| 14 | Official FSD skill | `feature-sliced/skills` tag 0.2.0 (commit `5e95aae`) | `.claude/skills/feature-sliced-design/` |

For reference, the brief already names these, so they need no approval (item 4): Data JPA, Flyway (`flyway-core` + `flyway-database-postgresql`), the PostgreSQL driver and Testcontainers (`testcontainers-postgresql`, `spring-boot-testcontainers`), all from the Boot BOM; and springdoc-openapi **3.2.0**, not the newest 3.2.1, because 3.2.0 is built against Boot 4.1.2 and 3.2.1 already against Boot 4.2.0.

## 2. Error Prone with `-Werror`

- **Why:** guardrail 03. Catches real bug patterns at compile time (missing `switch` case, ignored return values, wrong `equals`), which matter in the engine's sealed types and records.
- **How:** `-Xplugin:ErrorProne` on `maven-compiler-plugin` in the root `pom.xml`, with `-Xlint:all -Werror`, so every module gets it. Error Prone needs the `jdk.compiler` exports, so `.mvn/jvm.config` gets the `--add-exports`/`--add-opens` lines from the Error Prone install guide. Generated sources (none yet) would be excluded with `-XepExcludedPaths`.
- **Alternatives:** only `-Xlint:all -Werror` (free, but finds far less); Checkstyle (style, not bugs); NullAway on top of Error Prone (strong, but needs `@Nullable` annotations everywhere: not now).

## 3. SpotBugs with FindSecBugs, PMD CPD

- **Why:** the plan's full gate: FindSecBugs for OWASP A04/A05 (weak crypto for token hashes, injection), CPD for copied code.
- **How:** a Maven profile `full` binds `spotbugs:check` (with the FindSecBugs plugin) and `pmd:cpd-check` to `verify`. `gate.sh --quick` doesn't activate it; the full gate does (`-Pfull`). SpotBugs threshold Medium, effort Max; CPD minimum 100 tokens (plugin default) for Java.
- **Alternatives:** SonarQube/SonarCloud (an external service and a token); Semgrep (overlaps CodeQL, which CI runs anyway); jscpd (it also covers TypeScript, but adds an npm tool for a check the plan only puts on Java).
- **Risk:** SpotBugs on Java 25 class files. 4.10.x reads them; if a false positive turns up, it goes in an exclude file with a reason, never a lower threshold.

## 4. Actuator and Jib

- **Actuator:** the startup probe uses `/actuator/health/liveness`, and the plan wants health groups with the database check off and only health exposed (item 6). Actuator gives that by configuration, and the configuration test (item 7) can assert it. Alternative: a hand-written `/health` controller, which is less code but loses liveness/readiness groups and Cloud Run conventions.
- **Jib:** builds the image in GitHub Actions without a Dockerfile or Docker daemon and pushes straight to Artifact Registry, with layers split into dependencies, resources and classes, so a code change pushes a small layer. Alternatives: `spring-boot:build-image` (Buildpacks; needs Docker, but supports the AOT cache with one flag), or a hand-written Dockerfile.
- **Point of attention:** the plan wants Jib *and* Spring Boot's AOT cache (item 56). Jib has no built-in training run, so item 56 needs an extra step: run the app once with `-XX:AOTCacheOutput` during the build, then add the cache file through Jib's `extraDirectories` and set `-XX:AOTCache` in the JVM flags. If that turns out fragile, Buildpacks is the fallback; that would be a new proposal then.

## 11. Steiger

- **Why:** the FSD import rule in the gate, like ArchUnit in the backend (guardrail 04, I-01).
- **How:** `steiger` and `@feature-sliced/steiger-plugin` with exact versions (no `^`), because Steiger is still 0.x. The config `frontend/steiger.config.js` is protected, so it comes as a draft in round C. `npm run lint:fsd` = `steiger src`.
- **Alternatives:** `eslint-plugin-boundaries` or dependency-cruiser (more general, but the FSD rules must be written by hand); item 12 already adds an ESLint import rule for I-01 next to Steiger.

## 13. Frontend test runner and size-limit

- **Vitest + jsdom + Testing Library:** reuses `vite.config.ts` (same TypeScript and React transform), so there is no second build configuration. `npm test` = `vitest run`. Vitest 5.1.2 supports Vite 8. Alternatives: Jest (needs ts-jest or Babel next to Vite), happy-dom instead of jsdom (faster, less complete).
- **size-limit with `@size-limit/file`:** checks the gzip size of the built `dist/assets/*.js` against a limit in kB in `package.json`, without a headless browser. Run in the full gate only. Starting limit: the current bundle size plus about 20%, set in round B. Alternatives: `@size-limit/preset-app` (adds load time, needs Chrome in CI), `bundlesize` (unmaintained).

## 14. Official FSD skill

- **What:** `feature-sliced/skills`, the FSD organisation's repository "AI agent skills for applying Feature-Sliced Design (FSD) v2.1", with one skill `feature-sliced-design` (`SKILL.md`, `references/`, `evals/`). Latest tag 0.2.0.
- **How:** copy `feature-sliced-design/SKILL.md` and `references/` at commit `5e95aae` into `.claude/skills/feature-sliced-design/`, with the source and commit in a comment, so it's reviewed, versioned and loaded by every session through `--setting-sources project`. No plugin marketplace: that would update by itself and needs network access the sandbox doesn't allow. `evals/` stays out.
- **Open question:** the repository has **no licence file**. Copying it into this public repository is, strictly, redistribution without permission. Options: (a) copy it anyway and ask upstream for a licence; (b) keep it out of git: copy it into `.claude/skills/` but add that folder to `.gitignore` (then CI and other checkouts don't have it, which is fine: only Claude uses it); (c) skip it and write our own short FSD skill from the FSD docs. I recommend (b) until upstream adds a licence.

## Approval

Reply with "approved", or with changes per item. For item 14, also choose (a), (b) or (c).
