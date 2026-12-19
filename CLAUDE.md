# Strategize and Puzzle

@docs/brief.md

## Phase 0 (remove this section when phase 0 is done)
- There are no feature plans yet. Work from the user's instructions, in small steps, one commit per step.
- You may add the dependencies the brief names. Propose any other dependency first.
- reports/phase0-rebuild.html says what phase 0 built, what it left out and why, and what is still untested.

## Rules
- The game rules are in docs/rules.md.
- While working, run only the tests for the code you change.
- A commit runs the quick check (scripts/gate.sh --quick). If the commit is refused, fix the cause and commit again. Never use git commit --no-verify.
- Work according to the feature plan in docs/plans/ and only in the files it names. Write every deviation and its reason in the plan.
- Don't add or upgrade dependencies yourself; propose it in the feature plan.
- Write code and unit tests together. The approved examples live in a separate repository that you can't read. They run in the CI job "examples" on every pull request; its log shows which fail, with your own outcome. scripts/run-examples.sh is the same run for the user's terminal.
- For criteria that aren't linked to a game rule, write the test yourself (integration or Playwright), with the criterion's ID in its name.
- Never read files from tests or from engine; GoldenExamplesTest is the only exception, and you don't change it.
- If an example fails and you think your outcome is right, don't change the code to fit a guess. Stop, and write the example ID, your outcome and the rule that supports it under "Deviations during the build" in the feature plan.
- When the user says the feature is ready, push the branch and open a pull request. If CI is red, read the failed checks (gh run list --branch <branch>, gh run view --log-failed), fix the cause in new commits and push again until CI is green. Never amend, rebase or force-push a pushed branch.
- No @Disabled or .skip without a reason and an issue number.
- When you change a message record or an endpoint, stage the regenerated frontend/src/shared/api/openapi.json and schema.d.ts; the quick check refuses a commit without them.
- A change to a build file, a script, a workflow, a linter config or an architecture test needs a reason in the plan; CI lists every such change for the user.
- See docs/INVARIANTS.md for rules that must never be broken.
