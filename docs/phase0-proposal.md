# Phase 0, round A: dependency proposal

The "propose first" items of `docs/phase0-checklist.md` (2, 3, 4, 11, 13, 14) in one proposal. Nothing is added until you approve; round B adds them. Delete this file with the checklist (item 66).

**Sources.** Every claim has a source in the last column or in a "Sources" line. *Registry* = read from Maven Central or npm on 2026-12-08. A claim marked *unverified* is from Claude's training knowledge only; round B's build will confirm or refute it.

## Decision first: Spring Boot 4.1.3 or 4.2.0

The brief says 4.1.x. 4.2.0 is out, released the same day as 4.1.3 (2026-11-19, registry).

| | 4.1.3 | 4.2.0 |
|---|---|---|
| Free support | at least 13 months from 4.1's release | at least 13 months from 2026-11-19 |
| springdoc | 3.2.0 (built against Boot 4.1.2) | 3.2.1 (built against Boot 4.2.0) |
| Spring Framework / Flyway | 7.0.11 / 12.4.0 | 7.1.0 / 12.11.0 |
| Hibernate, PostgreSQL driver, Testcontainers | 7.4.15 / 42.7.14 / 2.0.5 | same |
| Maturity | three patch releases | first release of the line |

What 4.2.0 changes that touches this project (release notes): APIs deprecated in 4.0 are removed (no code yet, so nothing to migrate); `RestTemplate` support is deprecated in favour of `RestClient` (we don't use it); the forwarded-header properties moved to `server.request.header.forwarded.*` (relevant: Cloud Run sits behind a proxy, so item 6 would use the new names). AMQP and Pulsar changes don't apply.

**Recommendation:** 4.2.0, now, while there is almost no code. If you agree, Claude updates "4.1.x" in `docs/brief.md` and round B item 1 bumps the version.

Sources: [Spring Boot 4.2.0 Release Notes](https://github.com/spring-projects/spring-boot/wiki/Spring-Boot-4.2-Release-Notes); [Spring support policy](https://spring.io/support-policy) ("Minor Releases will be supported for a minimum of 13 months"); versions and springdoc's Boot parent: registry.

## Summary

| Item | Proposed | Version | Source |
|---|---|---|---|
| 2 | Error Prone, plus `-Xlint:all -Werror` | `error_prone_core` 2.53.0 | registry |
| 3 | SpotBugs + FindSecBugs | `spotbugs-maven-plugin` 4.10.5.0 (SpotBugs 4.10.5), `findsecbugs-plugin` 1.14.0 | registry |
| 3 | PMD CPD | `maven-pmd-plugin` 3.28.0 with PMD 7.30.0 | registry |
| 4 | Spring Boot Actuator | from the Boot BOM | registry (BOM) |
| 4 | Jib | `jib-maven-plugin` 3.5.3 | registry |
| 11 | Steiger + FSD plugin, pinned exactly | `steiger` 0.10.0, `@feature-sliced/steiger-plugin` 0.8.2 | registry |
| 13 | Vitest, jsdom, Testing Library | `vitest` 5.1.2, `jsdom` 31.0.1, `@testing-library/react` 16.3.3, `@testing-library/dom` 10.4.2 | registry |
| 13 | size-limit, file plugin | `size-limit` 14.3.0, `@size-limit/file` 14.3.0 | registry |
| 14 | Official FSD skill | `feature-sliced/skills` tag 0.2.0 (commit `5e95aae`) | GitHub API |

The brief already names these, so they need no approval (item 4): `spring-boot-starter-data-jpa`, `spring-boot-starter-flyway` with `flyway-database-postgresql`, the `postgresql` driver, `spring-boot-testcontainers` with `testcontainers-postgresql`, all managed by the Boot BOM (Testcontainers through its imported `testcontainers-bom`), and springdoc-openapi 3.2.0 or 3.2.1, depending on the decision above. Source: registry (BOM 4.1.3 and 4.2.0).

## 2. Error Prone with `-Werror`

- **Why:** guardrail 03. Catches bug patterns at compile time (missing `switch` case, ignored return values, wrong `equals`).
- **How:** `-Xplugin:ErrorProne` on `maven-compiler-plugin` in the root `pom.xml`, with the two flags the install guide requires (`-XDcompilePolicy=simple`, `--should-stop=ifError=FLOW`) and `-Xlint:all -Werror`. Error Prone needs ten `--add-exports`/`--add-opens` lines for `jdk.compiler`; with the compiler running inside Maven (no `<fork>`), they go in `.mvn/jvm.config`, exactly as the guide lists them. Error Prone runs on JDK 21 or newer; we use 25.
- **Alternatives:** only `-Xlint:all -Werror` (finds far less); Checkstyle (style, not bugs); NullAway on top (needs `@Nullable` everywhere: not now).
- Sources: [Error Prone installation guide](https://github.com/google/error-prone/blob/gh-pages/docs/installation.md), Maven section.

## 3. SpotBugs with FindSecBugs, PMD CPD

- **Why:** the plan's full gate: FindSecBugs for OWASP A04/A05 (weak crypto for token hashes, injection), CPD for copied code.
- **How:** a Maven profile `full` binds `spotbugs:check` (with the FindSecBugs plugin) and `pmd:cpd-check` to `verify`. `gate.sh --quick` doesn't activate it; the full gate does (`-Pfull`). SpotBugs threshold Medium, effort Max; CPD minimum 100 tokens.
- **Java 25:** SpotBugs builds on JDK 25 since 4.9.7, and 4.10.0 fixed a Java 25 start-up error. Its changelog doesn't say in so many words that it *analyses* Java 25 class files; a downstream project calls 4.9.8 "Java 25 compatible". So: very likely, and round B's build proves it. If a false positive turns up, it goes in an exclude file with a reason, never a lower threshold.
- **Alternatives:** SonarQube/SonarCloud (an external service and a token); Semgrep (overlaps CodeQL); jscpd (also covers TypeScript, but the plan only puts CPD on Java).
- Sources: [SpotBugs changelog](https://github.com/spotbugs/spotbugs/blob/master/CHANGELOG.md) (4.9.7, 4.10.0); [Kafka PR #20704](https://github.com/apache/kafka/pull/20704) (secondary). CPD 100 tokens as plugin default: *unverified*.

## 4. Actuator and Jib

- **Actuator:** the startup probe uses `/actuator/health/liveness`, and the plan wants health groups with the database check off and only health exposed (item 6). Actuator gives that by configuration, and the configuration test (item 7) can assert it. Alternative: a hand-written `/health` controller (less code, but no liveness/readiness groups).
- **Jib:** builds the image in GitHub Actions without a Dockerfile or Docker daemon and pushes straight to Artifact Registry, with dependencies, resources and classes in separate layers. Alternatives: `spring-boot:build-image` (Buildpacks; needs Docker), or a hand-written Dockerfile.
- **Point of attention, bigger than in the first version of this proposal:** the plan wants Jib *and* Spring Boot's AOT cache (item 56).
  - Jib has no support for creating a CDS or AOT archive; the feature request has been open since 2020.
  - Spring Boot's documented way is a training run on the **extracted** jar (`java -Djarmode=tools -jar app.jar extract`, then `java -XX:AOTCacheOutput=app.aot -Dspring.context.exit=onRefresh -jar app.jar`), and "you have to use the cache file with the extracted form of the application, otherwise it has no effect". The cache also only holds for the same application build and Java version.
  - Jib doesn't run an extracted jar; it lays out classes and libraries itself. So a cache made from the extracted jar doesn't fit a Jib image. Making it fit means a training run against Jib's own layout, with the same JDK as the base image: possible, but custom work.
  - Buildpacks does it with one setting: `BP_JVM_AOTCACHE_ENABLED=true` (Java 25 or later) makes the buildpack do the training run and use the cache at start-up.
  - **Options for item 56:** (a) Jib without AOT cache, accepting a slower cold start; (b) Jib plus a custom training step; (c) Buildpacks instead of Jib, which needs Docker in GitHub Actions (available on its runners). **Recommendation:** decide at item 56, not now; approve Jib here only if you want to keep (a) or (b) open, otherwise approve neither and Claude proposes (c) at item 56.
- Sources: [Jib issue #2471](https://github.com/GoogleContainerTools/jib/issues/2471) (open, last update 2026-10-26); [Spring Boot 4.1 AOT cache](https://docs.spring.io/spring-boot/4.1/reference/packaging/aot-cache.html); [Spring Boot AOT cache how-to](https://docs.spring.io/spring-boot/how-to/aot-cache.html) (Buildpacks setting; seen as a search excerpt, page not read in full).

## 11. Steiger

- **Why:** the FSD import rule in the gate, like ArchUnit in the backend (guardrail 04, I-01).
- **How:** `steiger` and `@feature-sliced/steiger-plugin` with exact versions (no `^`), because Steiger is still 0.x. It needs Node 22.18 or newer; you have Node 26. The config `frontend/steiger.config.js` is protected, so it comes as a draft in round C.
- **Alternatives:** `eslint-plugin-boundaries` or dependency-cruiser (the FSD rules must be written by hand); item 12 adds an ESLint import rule for I-01 next to Steiger.
- Sources: registry (`engines`); the plan, Frontend: FSD ("Pin the Steiger version, because it is still in beta").

## 13. Frontend test runner and size-limit

- **Vitest + jsdom + Testing Library:** reuses `vite.config.ts`, so there is no second build configuration. `npm test` = `vitest run`. Vitest 5.1.2 accepts Vite 8 as a peer; `@testing-library/react` needs `@testing-library/dom` ^10 as a peer, so it's listed explicitly. Alternatives: Jest (needs ts-jest or Babel next to Vite), happy-dom instead of jsdom (faster, less complete: *unverified*).
- **size-limit with `@size-limit/file`:** checks the gzip size of the built JS against a limit in kB in `package.json`. The file plugin has no dependencies; `@size-limit/preset-app` adds `@size-limit/time`, which runs a browser. Full gate only. Starting limit: today's bundle is 68.5 kB gzip; the limit gets about 20% on top, set in round B. Alternative: `bundlesize` (no release since 0.18.2, last change March 2024).
- Sources: registry (peer dependencies, dependencies, publish dates); bundle size from the quick check's Vite output.

## 14. Official FSD skill

- **What:** `feature-sliced/skills`, from the FSD organisation on GitHub: "AI agent skills for applying Feature-Sliced Design (FSD) v2.1", one skill `feature-sliced-design` (`SKILL.md`, `references/`, `evals/`). Latest tag 0.2.0.
- **How:** copy `SKILL.md` and `references/` at commit `5e95aae` into `.claude/skills/feature-sliced-design/`, with the source and commit noted. No plugin marketplace: that would update by itself and needs network access the sandbox doesn't allow.
- **Open question:** the repository has **no licence** (GitHub API: `"license": null`). Copying it into this public repository is, strictly, redistribution without permission. Options: (a) copy it anyway and ask upstream for a licence; (b) copy it into `.claude/skills/` but keep that folder out of git (only Claude uses it; CI doesn't need it); (c) skip it and write our own short FSD skill. **Recommendation:** (b), until upstream adds a licence.
- Sources: GitHub API (repository, contents, tags, licence).

## Approval

Reply with "approved", or with changes per item, and choose:
1. Spring Boot 4.1.3 or 4.2.0.
2. Item 4: Jib now, or decide the image build at item 56.
3. Item 14: (a), (b) or (c).

**Approved on 2026-12-08:** Spring Boot 4.2.0 (with springdoc 3.2.1); item 4 adds Actuator only, the image build is decided at item 56; item 14 option (b); everything else as written.
