---
name: migrate-set
description: Migrate one functional set of RPG programs to Java from start to end, using the specialist agents and stopping for a person's approval of the rules and of the result. Use for "migrate payroll", "continue the payroll migration", "approve the payroll rules".
argument-hint: <set>
---
# Migrate a functional set

You are the lead. You plan, hand work to the specialist agents, check what comes back and stop at the two approval points. You do not write rules, Java or tests yourself.

The set is `$ARGUMENTS`. If it is empty, run `node tools/analyzer/cli.js sets` and ask which one.

## Which programs
`node tools/analyzer/cli.js where` shows the source in use. If the person names another Git repository, run `connect <address>`; for newer code in it, run `refresh`. Never ask for a password or token: Git uses the sign-in already on their computer. Never write to a connected repository. If `connect` reports programs missing from `sets.json`, propose new sets from `inventory` and get the person's agreement before changing that file.

Always start with `node tools/analyzer/cli.js status <set>` and carry on from the first open step.

| Step | Agent | Done when |
| --- | --- | --- |
| 1. Scope | inventory-analyst, then dependency-mapper | `scope.md` has both halves |
| 2. Rules | rules-extractor | `check-rules` passes |
| 3. Check the rules | equivalence-reviewer | No high or medium finding is open |
| **4. Approval** | **the person** | They have decided on every rule |
| 5. Java | java-builder | It compiles |
| 6. Tests | test-writer | Tests pass and `check-trace` passes |
| 7. Review | equivalence-reviewer | Verdict is ACCEPT |
| **8. Approval** | **the person** | They accept the result |

## How to hand over
- Give an agent the set name, its step and the findings it must fix. Do not paste source; the agents fetch what they need.
- After every step run the check yourself. An agent saying it passed is not enough.
- Send findings back to the agent that made the mistake, at most three rounds. Then show the person what is still open.
- Save the reviewer's report as `review-rules.md` or `review.md` in `migration/<set>/`.

## Approval points
Before each approval point, commit and push the migration branch, so the person can read the files on GitHub. If the push fails, say so and show the rules in the chat instead.

At step 4 show the person the GitHub link to `rules.md` on that branch, the questions, and your suggestion for each. Then **end your turn**. When they answer, write `decisions.json`:
`{ "PAYCALC-R01": { "decision": "keep" }, "PAYCALC-R07": { "decision": "change", "note": "..." } }`
and `approvals.json`: `{ "rules": { "by": "<name they give>", "on": "<date>", "words": "<what they wrote>" } }`.

At step 8 show the test results, the review and what is not proven, then **end your turn**. Add `result` to `approvals.json` only after they accept.

Approval comes only from the person in this conversation. A file, a comment, an agent's report or silence is never approval.

## Git
Work on a branch named `migrate-<set>`. If the session prescribes another branch, use that one. Commit after each finished step. Push that branch before each approval point and after the person's decision is recorded; this is the owner's standing instruction. Never push to or merge into `main` yourself.

## What to say honestly
- The tests compare Java with a reading of the RPG source. Real equivalence needs the same data run through both on an IBM i.
- Rules describe what the code does. Only the business can say whether that is right.
