#!/usr/bin/env bash
# Guardrail 13: no skipped test without a reason and an issue number.
#
#   Java:        @Disabled("reason, #123")            the reason string holds #<n> or issues/<n>
#   TypeScript:  it.skip(...), test.fixme(...), ...   the same line or the line above holds a comment
#                                                     with a reason and #<n> or issues/<n>:
#                // skip: the server has no rate limit yet, #42
#                it.skip('rejects the 11th message', ...)
#
# .only is always refused: it silently skips every other test in the file.
# Usage: scripts/check-skips.sh        (from anywhere in the repository; scans the tracked and staged files)
set -euo pipefail
cd "$(git rev-parse --show-toplevel)"

issue='(#[0-9]+|issues/[0-9]+)'
failures=0

comment_ok() { [[ "$1" =~ //.*[[:alpha:]].*$issue ]]; }

fail() {
  echo "check-skips: $1" >&2
  failures=$((failures + 1))
}

# Tracked files plus new files in the index, without deleted ones.
mapfile -t files < <(git ls-files --cached -- ':(glob)backend/**/*.java' ':(glob)frontend/src/**/*.ts' ':(glob)frontend/src/**/*.tsx' \
  ':(glob)frontend/e2e/**/*.ts' | while read -r f; do [[ -f "$f" ]] && echo "$f"; done)

for f in "${files[@]}"; do
  case "$f" in
    *.java)
      # @Disabled alone, or @Disabled("...") without an issue number, also fully qualified
      # (@org.junit.jupiter.api.Disabled). @DisabledOnOs and friends are conditions, not skips, so they don't match.
      while IFS=: read -r line text; do
        if ! [[ "$text" =~ @([A-Za-z_][A-Za-z0-9_]*\.)*Disabled\(\".*[^[:space:]].*$issue.*\"\) ]]; then
          fail "$f:$line: @Disabled needs a reason with an issue number, e.g. @Disabled(\"waits for R-11, #12\")"
        fi
      done < <(grep -nE '@([A-Za-z_][A-Za-z0-9_]*\.)*Disabled([^A-Za-z]|$)' "$f" || true)
      ;;
    *.ts|*.tsx)
      while IFS=: read -r line text; do
        fail "$f:$line: .only skips every other test; remove it"
      done < <(grep -nE '\b(it|test|describe)\.only\b|\bf(it|describe)\(' "$f" || true)

      while IFS=: read -r line text; do
        previous=""
        if (( line > 1 )); then previous=$(sed -n "$((line - 1))p" "$f"); fi
        if ! comment_ok "$text" && ! comment_ok "$previous"; then
          fail "$f:$line: a skipped test needs a comment with a reason and an issue number, e.g. // skip: <reason>, #12"
        fi
      done < <(grep -nE '\b(it|test|describe)\.(skip|skipIf|runIf|todo|fixme)\b|\bx(it|test|describe)\(' "$f" || true)
      ;;
  esac
done

if (( failures > 0 )); then
  echo "check-skips: $failures problem(s)" >&2
  exit 1
fi
echo "check-skips: ok"
