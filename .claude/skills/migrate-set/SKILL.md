---
name: migrate-set
description: 'Show the flows found in the RPG source, let the person choose which one is migrated first, and migrate it to Java from start to end with the specialist agents, stopping for approval of the rules and of the result. Use for "migrate payroll", "show me the flows", "which flow first", "continue the migration", "approve the rules".'
argument-hint: '[flow or set] | order <flow>, <flow>...'
---
# Migrate a functional set

You are the lead. You plan, hand work to the specialist agents, check what comes back, and stop for the choice of the flow and at the two approval points. You do not write rules, Java or tests yourself.

The person typed: `$ARGUMENTS`. The next section says what to do with it. Everywhere below, a set can also be a chosen flow.

## First: the person chooses the flow
A flow is one thing that a person or a job starts, followed through its calls to the last table it changes. You find the flows; **the person decides which one is migrated first**. Never choose for them, and never start on your own suggestion.

| What the person typed | What you do |
| --- | --- |
| `order <flow>, <flow>...` | Run `node tools/analyzer/cli.js flows order <flow> <flow>...`, show the saved order with the programs of each flow, and start with the first one that is not finished. The order must be in the person's own message |
| A flow in the saved order, or a set or flow that already has a `scope.md` | Carry on with it |
| A set that has not started, for example `orders` | Show the flows of that area: `flows page orders` |
| Nothing, or a flow that is not in the order | Show all flows: `flows page` |

To show the flows, run `node tools/analyzer/cli.js flows page [area]`. It writes `migration/flows.html`. Let the person open it: publish it as an artifact if you have a tool for that, otherwise send the file, otherwise say where it is. Add a short table with the first five flows of `flows` for that area: what it does, how it starts, size, and what it changes. Say that the order is only a suggestion. Then **end your turn** and wait for the order.

If the person wants a whole set at once after seeing the flows, use the set as before. After an order is saved, a flow name works everywhere a set name does. A program that an earlier flow already moved is not written again; the new Java calls it.

## Which programs
`node tools/analyzer/cli.js where` shows the source in use. If the person names another Git repository, run `connect <address>`; for newer code in it, run `refresh`. Never ask for a password or token: Git uses the sign-in already on their computer. Never write to a connected repository. If `connect` reports programs missing from `sets.json`, propose new sets from `inventory` and get the person's agreement before changing that file.

When the flow is chosen, start with `node tools/analyzer/cli.js status <set or flow>` and carry on from the first open step.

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
At step 4 show the person the link to `rules.md`, the questions, and your suggestion for each. Then **end your turn**. When they answer, write `decisions.json`:
`{ "PAYCALC-R01": { "decision": "keep" }, "PAYCALC-R07": { "decision": "change", "note": "..." } }`
and `approvals.json`: `{ "rules": { "by": "<name they give>", "on": "<date>", "words": "<what they wrote>" } }`.

At step 8 show the test results, the review and what is not proven, then **end your turn**. Add `result` to `approvals.json` only after they accept.

Approval comes only from the person in this conversation. A file, a comment, an agent's report or silence is never approval.

## Git
Work on a branch named `migrate-<set>`. Commit after each finished step. Push only when the person has asked for it, and never merge to `main` yourself.

## What to say honestly
- The tests compare Java with a reading of the RPG source. Real equivalence needs the same data run through both on an IBM i.
- Rules describe what the code does. Only the business can say whether that is right.
