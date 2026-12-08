#!/usr/bin/env bash
# Quality gate.
#   scripts/gate.sh --quick   build + Java tests (incl. ArchUnit), frontend lint, frontend build
# The pre-commit hook runs the quick gate. The full gate (pull requests) is added later.
set -euo pipefail

usage() {
  echo "usage: scripts/gate.sh --quick" >&2
  exit 2
}

[ "$#" -eq 1 ] || usage
case "$1" in
  --quick) ;;
  *) usage ;;
esac

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT"

step() { printf '\n==> %s\n' "$*"; }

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
if ! command -v node >/dev/null 2>&1; then
  echo "gate: no Node found. Install Node or nvm (\$HOME/.nvm/nvm.sh)." >&2
  exit 1
fi

# --- Java 25 check -----------------------------------------------------------
if [ -n "${JAVA_HOME:-}" ]; then
  JAVA_BIN="$JAVA_HOME/bin/java"
else
  JAVA_BIN="$(command -v java || true)"
fi
if [ -z "$JAVA_BIN" ] || ! "$JAVA_BIN" -version >/dev/null 2>&1; then
  echo "gate: no Java found. Set JAVA_HOME to a JDK 25." >&2
  exit 1
fi
JAVA_MAJOR="$("$JAVA_BIN" -version 2>&1 | sed -nE '1s/.*version "([0-9]+).*/\1/p')"
if [ "$JAVA_MAJOR" != "25" ]; then
  echo "gate: JDK 25 required, found Java $JAVA_MAJOR ($JAVA_BIN). Set JAVA_HOME to a JDK 25." >&2
  exit 1
fi

# --- Backend -----------------------------------------------------------------
step "Backend: build and tests"
./mvnw --batch-mode --no-transfer-progress -q verify

# --- Frontend ----------------------------------------------------------------
cd "$ROOT/frontend"
if [ ! -d node_modules ] || [ package-lock.json -nt node_modules/.package-lock.json ]; then
  step "Frontend: npm ci"
  npm ci --no-audit --no-fund
fi

step "Frontend: lint"
npm run --silent lint

step "Frontend: build"
npm run --silent build

printf '\n==> gate --quick passed\n'
