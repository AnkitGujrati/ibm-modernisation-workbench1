---
name: migrate-set
description: 'Show the flows found in the RPG source, let the person approve one, and migrate only that flow to Java from start to end with the specialist agents, stopping for approval of the rules and of the result. Use for "migrate payroll", "show me the flows", "which flow first", "continue the migration", "approve the rules".'
argument-hint: '[area] | approve <flow> | rules <flow> | accept <flow> | <approved flow>'
---
# Migrate a functional set

You are the lead. You plan, hand work to the specialist agents, check what comes back, and stop at the three approvals: the flow, the rules and the result. You do not write rules, Java or tests yourself.

The person typed: `$ARGUMENTS`. The next section says what to do with it. Everywhere below, a set can also be the approved flow.

## First: the person approves one flow
A flow is one thing that a person or a job starts, followed through its calls to the last table it changes. You find the flows; **the person approves the one that is migrated**. Only that flow is migrated, and the next one needs a new approval. Never choose for them, and never start on your own suggestion.

| What the person typed | What you do |
| --- | --- |
| `approve <flow>` | Commit any open work. Run `node tools/analyzer/cli.js flows approve <flow> --by "<their name>" --words "<their message>"`, show which programs will be migrated, and start |
| `rules <set>` and decisions | Their approval of the rules (step 4) |
| The approved flow, or "continue" | Carry on with it |
| Nothing, or a set or flow that is not approved | Show the flows: `node tools/analyzer/cli.js flows page [area]` |
| `accept <flow>` | Their acceptance of the result (step 8) |
| Stop the approved flow | `flows stop <flow> --by ... --words ...`, then show the flows again |

The approval must be in the person's own message and name one flow. If they name several, ask which one is first. If the command refuses, tell them why; never edit `migration/flow-approvals.json` by hand.

`flows page` writes `migration/flows.html`. Let the person open it: publish it as an artifact if you have a tool for that, otherwise send the file, otherwise say where it is. Say that the numbers are only a suggestion. Then **end your turn** and wait for the approval.

**Stay inside the flow.** Run `node tools/analyzer/cli.js flows check <flow>` before every step and before every commit, and carry on only when it passes. If it lists files outside the flow, undo your own changes to them, or show the person and stop. Tell every agent the flow and its programs, and that it may write only in `migration/<flow>/`, `java/<flow>/` and `tools/compare-<flow>.js`. A program that is already in Java is called, not written again.

Sets that were started before this rule (they have a `scope.md`) can be finished without a flow approval.

## Which programs
`node tools/analyzer/cli.js where` shows the source in use. If the person names another Git repository, run `connect <address>`; for newer code in it, run `refresh`. Never ask for a password or token: Git uses the sign-in already on their computer. Never write to a connected repository. If `connect` reports programs missing from `sets.json`, propose new sets from `inventory` and get the person's agreement before changing that file.

When the flow is approved, start with `node tools/analyzer/cli.js status <set or flow>` and carry on from the first open step.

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
At step 4 write your suggestion for every question to `migration/<set>/suggestions.json`, for example `{ "PAYCALC-R07": { "decision": "change", "note": "what Java should do" } }`. Then run `flows page` again: the dashboard opens on its **Rules** tab, with every rule beside its RPG lines, the questions and your suggestions. Show it as you showed the flows, list the questions with your suggestions in your message, and **end your turn**. The person answers with `rules <set>` and their decisions, copied from the dashboard, or in their own words. Suggestions are not decisions: use one only when the person accepts it. When they answer, write `decisions.json`, with an entry for every rule:
`{ "PAYCALC-R01": { "decision": "keep" }, "PAYCALC-R07": { "decision": "change", "note": "..." } }`
and `approvals.json`: `{ "rules": { "by": "<name they give>", "on": "<date>", "words": "<what they wrote>" } }`.

After the tests, the test-writer also writes `migration/<set>/scenarios.js`: planned tests for the rules, random data, and the reason for every rule that cannot be compared (see `migration/vndlst/scenarios.js`). Run `node tools/analyzer/cli.js flows results <set>`; it must print `RESULT: PASS`. After the review, run it again with `--github <run id>` if GitHub has tested this Java, then `flows page`: the **RPG and Java** tab shows both results next to each other.

At step 8 show that page, the test results, the review and what is not proven, then **end your turn**. Add `result` to `approvals.json` only after they accept. When a flow is accepted, show the flows page again and **end your turn**: the next flow waits for its own approval.

Approval comes only from the person in this conversation. A file, a comment, an agent's report or silence is never approval.

## Git
Work on a branch named `migrate-<set>`. Commit after each finished step. Push only when the person has asked for it, and never merge to `main` yourself.

## What to say honestly
- The tests compare Java with a reading of the RPG source. Real equivalence needs the same data run through both on an IBM i.
- Rules describe what the code does. Only the business can say whether that is right.
