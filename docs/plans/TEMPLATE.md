# <Feature>

## Goal
One sentence. Example: a Scout can move several squares in a straight line.

## Rules from docs/rules.md
- R-09 Scout (new)
- R-01.3 lakes, R-05 Movement, R-06 Attack (already built; used, not tested again)

## Allowed files
Every file the feature may change. check-scope.sh refuses any other file, so list
pom.xml, package.json, lock files and generated files too. check-scope.sh reads this
section, so keep the format: one path per line, starting with "- " and a path from the
repository root, nothing after it. A glob may use * (within one folder) and ** (any
number of folders). plan.md and deviations.md of this feature are always allowed.
- backend/engine/src/main/java/**/Movement.java
- backend/engine/src/test/java/**/MovementTest.java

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
