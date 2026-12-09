# <Feature>

Copy this file to `docs/plans/<feature>.md`. First version, from docs/project-plan.md; adjust it after the first feature.

## Goal
One sentence. Example: a Scout can move several squares in a straight line.

## Rules from docs/rules.md
- R-09 Scout (new)
- R-01.3 lakes, R-05 Movement, R-06 Attack (already built; used, not tested again)

## Allowed files
The files the feature is expected to change. Nothing enforces the list: if the build needs another file, the
builder adds it under "Deviations during the build" with the reason, and you see it in the pull request.
- backend/engine/src/main/java/.../Movement.java
- backend/engine/src/test/java/.../MovementTest.java

## Acceptance criteria (literal, only what is new)
Each criterion names the requirement criterion it implements, and is precise enough
to write examples from without guessing.
AC-1 (R-09.1) A Scout moves any number of empty squares in a straight line in one turn.
AC-2 (R-09.2) A Scout can attack an enemy piece at any distance in the same row or column, provided all squares in between are empty.
AC-3 (R-09.3) A Scout that moves more than one square produces the event "revealed". What the opponent then sees is the server's job (I-02).

## Examples
Not in this plan. They are written and approved in the golden repository, for criteria linked to a
game rule (R-xx) only. The builder never sees them.

## Security (only if the feature touches the server or messages)
- What may each player see? Which data must never reach the opponent?
- Which input comes from outside, and what is its maximum?
- What does the server compute itself instead of trusting the client?

## Tests
Which unit tests the builder writes. For a criterion that isn't linked to a game rule: an integration or
Playwright test with the criterion's ID in its name. The blind examples run in GoldenExamplesTest.

## Migrations
Only if the feature changes the schema: the file name, and why the previous release still works on the new
schema (add first, remove later). Take a manual Neon snapshot before merging a migration that drops or rewrites data.

## Steps
1. ... (each step ends with a green quick check and a commit)

## Assumptions and open questions
- Anything not in the requirements that still needs a choice. The builder doesn't decide these.

## Deviations during the build
- Filled in by the builder, with the reason: a file outside "Allowed files", a dependency it proposes, a choice
  the plan didn't make. A failing example the builder thinks is wrong goes here too, with its ID, the engine's
  outcome and the rule that supports it; the builder then stops until you decide.
