#!/usr/bin/env bash
# Runs the blind examples (docs/project-plan.md, Blind examples).
#
#   scripts/run-examples.sh [feature]
#
# Shows each failing example by ID, criterion, description and the engine's own outcome, never the expected outcome
# (GoldenExamplesTest makes sure of that).
#
# GOLDEN_DIR: the golden repository's checkout; default ../strategize-and-puzzle-golden next to this repository.
#
# Where it runs:
# - CI, job "examples": on every pull request, with only engine built next to the examples.
# - Your own terminal: any time.
# - A Claude session: the sandbox denies the golden repository, so the script says so and stops. The session reads
#   the job's result instead: gh run view --log --job <id>. Nothing runs outside the sandbox (review G-5).
set -euo pipefail
cd "$(git rev-parse --show-toplevel)"

feature=${1:-}
golden=${GOLDEN_DIR:-$(cd .. && pwd)/strategize-and-puzzle-golden}
if ! [ -d "$golden/golden" ] || ! [ -r "$golden/golden" ]; then
  echo "run-examples: can't read $golden/golden." >&2
  echo "run-examples: in a Claude session that is intended. Push the branch; the CI job \"examples\" runs them." >&2
  exit 2
fi

report=backend/engine/target/surefire-reports/TEST-io.github.danielb_02.strategizeandpuzzle.engine.GoldenExamplesTest.xml
rm -f "$report"
set +e
./mvnw --batch-mode --no-transfer-progress -q -pl backend/engine test -Dtest=GoldenExamplesTest \
  -Dsurefire.failIfNoSpecifiedTests=false -Dgolden.dir="$golden" -Dgolden.feature="$feature" >/dev/null 2>&1
status=$?
set -e

# The report holds the test names and the engine's outcomes only. Summarise it.
if ! [ -f "$report" ]; then
  echo "run-examples: no test report, so engine did not compile. Run ./mvnw -q -pl backend/engine test-compile to see why." >&2
  exit 1
fi
node --input-type=module - "$report" <<'JS'
import { readFileSync } from 'node:fs'
const xml = readFileSync(process.argv[2], 'utf8')
const unescape = (s) => s.replace(/&lt;/g, '<').replace(/&gt;/g, '>').replace(/&quot;/g, '"').replace(/&#39;|&apos;/g, "'")
  .replace(/&#10;/g, '\n').replace(/&#13;/g, '').replace(/&amp;/g, '&')
const cases = [...xml.matchAll(/<testcase name="([^"]*)"[^>]*?(\/>|>([\s\S]*?)<\/testcase>)/g)]
let failed = 0
for (const [, , , body = ''] of cases) {
  const failure = body.match(/<(failure|error) message="([^"]*)"/)
  if (!failure) continue
  failed++
  console.log(`FAIL ${unescape(failure[2]).replace(/\n/g, '\n  ')}\n`)
}
console.log(`examples: ${cases.length - failed} passed, ${failed} failed`)
JS
exit $status
