# Strategize and Puzzle

@docs/brief.md

## Phase 0 (remove this section when phase 0 is done)
- There are no feature plans yet. Work from the user's instructions and the rounds in docs/phase0-checklist.md: within a round, go through the items in order, one commit per item, and stop at the end of the round.
- Sessions don't share memory, so the checklist is the hand-off between them. Start every phase 0 session by reading its Status section. End every round by updating it: what's done, what was tested and what wasn't, the open points, and anything still waiting for the user (such as a TODO(human)). Write down the reasons, not only the results: a new session sees only the files.
- For a protected path you can't write, put the draft in .drafts/ under the same path; the user copies it into place.
- You may add the dependencies the brief names. Propose any other dependency first.
- Files that don't exist yet (docs/INVARIANTS.md, docs/plans/, docs/protected-paths.txt, scripts/run-examples.sh, scripts/check-scope.sh) are built later in phase 0; ignore rules that refer to them until then.

## Rules
- The game rules are in docs/rules.md.
- While working, run only the tests for the code you change.
- A commit runs the quick check (scripts/gate.sh --quick). If the commit is refused, fix the cause and commit again. Never use git commit --no-verify.
- Build only the approved plan in docs/plans/<feature>/plan.md and never change it; scripts/check-scope.sh refuses a commit that does.
- Change only the files the plan names. If you need another file, or want to add or upgrade a dependency, stop and write the request and its reason in docs/plans/<feature>/deviations.md.
- Write every other deviation and its reason in deviations.md too.
- Answer every blocker and major finding V-n in docs/plans/<feature>/verification.md in deviations.md: "V-n fixed in <commit>" with a test named after the criterion, or "V-n disputed: <reason>" and stop for the user's decision.
- When a choice depends on versions, compatibility or release notes, check primary sources (registries, release notes, official docs; web search to find them), cite them, and mark what is unverified.
- Write code and unit tests together. The approved examples live in a separate repository that you can't read; scripts/run-examples.sh shows which fail, with your own outcome.
- For criteria that aren't linked to a game rule, write the test yourself (integration or Playwright), with the criterion's ID in its name.
- Never read files from tests or from engine; GoldenExamplesTest is the only exception, and you don't change it.
- If an example fails and you think your outcome is right, don't change the code to fit a guess. Stop, and write the example ID, your outcome and the rule that supports it in docs/plans/<feature>/deviations.md.
- When the user says the feature is ready, push the branch and open a pull request. If CI is red, read the failed checks (gh run list --branch <branch>, gh run view --log-failed), fix the cause in new commits and push again until CI is green. Never amend, rebase or force-push a pushed branch.
- No @Disabled or .skip without a reason and an issue number.
- See docs/INVARIANTS.md for rules that must never be broken.
