#!/usr/bin/env bash
# The one gate.
#
#   scripts/gate.sh --quick   every commit (.githooks/pre-commit): no Docker, about a minute
#   scripts/gate.sh           full gate (CI, job "gate"): the quick check plus the integration tests (Testcontainers,
#                             so it needs Docker), SpotBugs with FindSecBugs, PMD CPD and size-limit
#
# Quick: gitleaks on the staged changes, the skip check, ESLint, Steiger, the frontend unit tests, the frontend
# build (packaged into the server), Maven verify (Error Prone with -Werror, unit tests, ArchUnit), a check that the
# architecture tests really ran, and the API contract drift check. A commit that changes only Markdown files and
# reports runs only gitleaks.
#
# The tools are called directly, not through the "scripts" block of frontend/package.json, so an edit there can't
# switch a check off (review G-4). The blind examples, Playwright and CodeQL are their own jobs in ci.yml.
#
# Needs JDK 25, Node (frontend/.nvmrc) and gitleaks 8.19 or newer.
set -euo pipefail

mode=full
case "${1:-}" in
  --quick) mode=quick ;;
  "") ;;
  *) echo "usage: scripts/gate.sh [--quick]" >&2; exit 2 ;;
esac

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT"

step() { printf '\n==> gate (%s): %s\n' "$mode" "$*"; }
fail() { echo "gate: $*" >&2; exit 1; }

# --- Toolchain for non-interactive shells (IDE commit hooks, cron, ...) -------
# Those shells skip ~/.bashrc, so SDKMAN and nvm are not on PATH. Load them here.
if ! command -v java >/dev/null 2>&1 && [ -z "${JAVA_HOME:-}" ] \
    && [ -s "$HOME/.sdkman/bin/sdkman-init.sh" ]; then
  set +u
  # shellcheck disable=SC1091
  . "$HOME/.sdkman/bin/sdkman-init.sh"
  set -u
fi
if ! command -v node >/dev/null 2>&1 && [ -s "$HOME/.nvm/nvm.sh" ]; then
  set +u
  export NVM_DIR="${NVM_DIR:-$HOME/.nvm}"
  # shellcheck disable=SC1091
  . "$NVM_DIR/nvm.sh"
  # nvm.sh activates the default alias only when one is set; fall back to the newest installed.
  command -v node >/dev/null 2>&1 || nvm use --silent node >/dev/null 2>&1 || true
  set -u
fi
command -v node >/dev/null 2>&1 || fail "no Node found. Install Node or nvm (\$HOME/.nvm/nvm.sh)."
command -v gitleaks >/dev/null 2>&1 || fail "gitleaks is not installed. See https://github.com/gitleaks/gitleaks#installing"

if [ -n "${JAVA_HOME:-}" ]; then
  JAVA_BIN="$JAVA_HOME/bin/java"
else
  JAVA_BIN="$(command -v java || true)"
fi
if [ -z "$JAVA_BIN" ] || ! "$JAVA_BIN" -version >/dev/null 2>&1; then
  fail "no Java found. Set JAVA_HOME to a JDK 25."
fi
JAVA_MAJOR="$("$JAVA_BIN" -version 2>&1 | sed -nE '1s/.*version "([0-9]+).*/\1/p')"
[ "$JAVA_MAJOR" = "25" ] || fail "JDK 25 required, found Java $JAVA_MAJOR ($JAVA_BIN). Set JAVA_HOME to a JDK 25."

# --- Secrets -------------------------------------------------------------------
step "secrets (gitleaks)"
if [ "$mode" = quick ]; then
  gitleaks git --staged --redact --no-banner --config .gitleaks.toml
else
  # The commits of this branch that main doesn't have; everything when there is no main to compare with.
  base=""
  for ref in origin/main main; do
    if git rev-parse --verify -q "$ref^{commit}" >/dev/null; then base="$(git merge-base HEAD "$ref")"; break; fi
  done
  if [ -n "$base" ] && [ "$base" != "$(git rev-parse HEAD)" ]; then
    gitleaks git --redact --no-banner --config .gitleaks.toml --log-opts="$base..HEAD"
  else
    gitleaks git --redact --no-banner --config .gitleaks.toml
  fi
fi

# A commit with only Markdown files and reports can't break the build.
if [ "$mode" = quick ]; then
  mapfile -t staged < <(git diff --cached --name-only)
  docs_only=1
  [ "${#staged[@]}" -gt 0 ] || docs_only=0
  for f in "${staged[@]}"; do
    case "$f" in
      *.md | reports/*.html) ;;
      *) docs_only=0 ;;
    esac
  done
  if [ "$docs_only" = 1 ]; then
    printf '\n==> gate (quick): green (only Markdown files and reports staged: gitleaks only)\n'
    exit 0
  fi
fi

# --- Skipped tests ---------------------------------------------------------------
step "no skipped test without a reason and an issue number"
scripts/check-skips.sh

# --- Frontend --------------------------------------------------------------------
cd "$ROOT/frontend"
if [ "$mode" = full ] || [ ! -d node_modules ] || [ package-lock.json -nt node_modules/.package-lock.json ]; then
  step "frontend: npm ci"
  npm ci --no-audit --no-fund
fi

step "frontend: ESLint"
npx --no-install eslint . --max-warnings 0

step "frontend: Steiger"
npx --no-install steiger src --fail-on-warnings

step "frontend: unit tests"
npx --no-install vitest run

# The build comes before Maven, so the server jar contains the frontend.
step "frontend: build"
npx --no-install openapi-typescript src/shared/api/openapi.json -o src/shared/api/schema.d.ts
npx --no-install tsc -b
npx --no-install vite build

# --- Backend ---------------------------------------------------------------------
cd "$ROOT"
# Old reports would hide a test class that no longer runs.
rm -rf backend/engine/target/surefire-reports backend/server/target/surefire-reports
if [ "$mode" = quick ]; then
  step "backend: Maven verify (Error Prone, unit tests, ArchUnit)"
  ./mvnw --batch-mode --no-transfer-progress -q verify
else
  step "backend: Maven verify with the full profile (integration tests, SpotBugs, PMD CPD)"
  command -v docker >/dev/null 2>&1 || fail "the full gate needs Docker: the integration tests use Testcontainers."
  ./mvnw --batch-mode --no-transfer-progress verify -Pfull
fi

# A change to a pom.xml (a Surefire exclude, a skip flag) could keep the architecture tests from running and leave
# the build green. So: each of them must have run, with tests, none skipped (review G-4).
step "the architecture tests ran"
for class in EngineArchitectureTest ForbiddenAccessArchitectureTest LayerArchitectureTest ServerRulesArchitectureTest; do
  report="backend/server/target/surefire-reports/TEST-io.github.danielb_02.strategizeandpuzzle.architecture.$class.xml"
  [ -f "$report" ] || fail "$class did not run (no $report)"
  suite="$(grep -m1 '<testsuite ' "$report")"
  tests="$(sed -nE 's/.* tests="([0-9]+)".*/\1/p' <<<"$suite")"
  skipped="$(sed -nE 's/.* skipped="([0-9]+)".*/\1/p' <<<"$suite")"
  [ "${tests:-0}" -gt 0 ] || fail "$class ran no tests"
  [ "${skipped:-0}" -eq 0 ] || fail "$class skipped $skipped test(s)"
  echo "$class: $tests tests"
done

# OpenApiSpecTest rewrote openapi.json; regenerate the types and refuse any difference with what is staged.
step "API contract drift"
API_FILES=(frontend/src/shared/api/openapi.json frontend/src/shared/api/schema.d.ts)
(cd frontend && npx --no-install openapi-typescript src/shared/api/openapi.json -o src/shared/api/schema.d.ts >/dev/null)
if ! git diff --exit-code --stat -- "${API_FILES[@]}"; then
  fail "the API contract changed. The tests regenerated ${API_FILES[*]}; review and stage them."
fi

if [ "$mode" = full ]; then
  step "frontend: size-limit"
  (cd frontend && npx --no-install size-limit)
fi

printf '\n==> gate (%s): green\n' "$mode"
