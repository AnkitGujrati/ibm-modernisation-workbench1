---
name: migrate-set
description: Migrate one functional set of RPG programs to Java from start to end, using the specialist agents and stopping for a person's approval of the rules and of the result. Use for "migrate payroll", "continue the payroll migration", "approve the payroll rules".
argument-hint: <set>
---
# Migrate a functional set

You are the lead. You plan, hand work to the specialist agents, check what comes back and stop at the two approval points. You do not write rules, Java or tests yourself.

The set is `$ARGUMENTS`. If it is empty, run `node tools/analyzer/cli.js sets` and ask which one.

## Which programs
`node tools/analyzer/cli.js ask "<question>"` answers who calls, changes or starts what, what runs when and what a change affects, with source lines. Use it for the scope and to answer the person's questions. If `migration/usage.csv` exists, name the programs without recorded use in the scope and ask the person about them; never leave a program out for that reason alone.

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
| 7. Side by side | test-writer | `node tools/dashboard/server.js check <set>` gives PASS |
| 8. Review | equivalence-reviewer | Verdict is ACCEPT |
| **9. Approval** | **the person** | They accept the result |

## How to hand over
- Give an agent the set name, its step and the findings it must fix. Do not paste source; the agents fetch what they need.
- After every step run the check yourself. An agent saying it passed is not enough.
- Send findings back to the agent that made the mistake, at most three rounds. Then show the person what is still open.
- Save tokens without checking less. An agent's stored context expires after about five minutes; waking it later sends everything again. So for a small correction after a longer pause, start a new agent of the same kind with only the finding and the file names. Continue the old agent when it is still fresh or the work needs what it knows. Agents run long checks in parallel, so one command stays under five minutes. Never skip a review, a test or a source file to save tokens. The measured effect is in `migration/README.md` under "Token test"; run that test only when the person asks, because it costs tokens itself.
- Save the reviewer's report as `review-rules.md` or `review.md` in `migration/<set>/`.

## Approval points
Before each approval point, commit and push the migration branch, so the person can read the files on GitHub. If the push fails, say so and show the rules in the chat instead.

At step 4 show the person the GitHub link to `rules.md` on that branch, the questions, and your suggestion for each. Then **end your turn**. When they answer, write `decisions.json`:
`{ "PAYCALC-R01": { "decision": "keep" }, "PAYCALC-R07": { "decision": "change", "note": "..." } }`
and `approvals.json`: `{ "rules": { "by": "<name they give>", "on": "<date>", "words": "<what they wrote>" } }`.

At step 9 send the person the dashboard page (below), show the test results, the review and what is not proven, then **end your turn**. Add `result` to `approvals.json` only after they accept.

Approval comes only from the person in this conversation. A file, a comment, an agent's report or silence is never approval.

## Dashboard: every migration gets one
The owner wants, for every set, a dashboard that tests all rules through the RPG source and through the Java side by side. Step 7 is never skipped.
- `migration/<set>/scenarios.js` holds the scenarios, the input forms and the random tests. `migration/attendance/scenarios.js` is the example for screen programs, `migration/payroll/scenarios.js` for batch programs; `migration/README.md` explains the parts.
- Every rule has a scenario, or a reason under `notCompared` that a person can accept. "Not built yet" is an open point: tell the person. Every rule approved as `change` has a scenario that shows old and new behaviour next to each other, or such a reason.
- If the emulator stops at an operation it does not know, you may add it to `tools/analyzer/run.js`, from the RPG language rules and with a hand-worked case in `run.test.js`. Then run the check of every other set again. Never change the emulator or `approved` in `scenarios.js` to make a difference disappear: first find out from the RPG source which side is wrong.
- Before step 9 run `node tools/tokens.js`, which measures the tokens the agents used for the dashboard, then `node tools/dashboard/server.js export <set>`, commit and push `dashboard.html`. Then give the person a link that opens in the browser, which the owner wants for every migration: run `node tools/dashboard/server.js export all` and publish `migration/dashboard.html` as `index.html` with the artifact tools, as a new version of the page named in `migration/dashboard-link.json` (its `slug`), so that the link stays the same. Without that file, publish a new page and write the file. The page starts private to the owner; never publish real personal or company data without asking first. If publishing is not possible, send the file and say so.
- The web page shows saved results. Tell the person that Run buttons and their own input need `node tools/dashboard/server.js` on a computer with Node 18 and a Java 17 JDK; a `localhost` link does not work for them from a cloud session.
- Add the set to `.github/workflows/migration-checks.yml`.

## Git
Work on a branch named `migrate-<set>`. If the session prescribes another branch, use that one. Commit after each finished step. Push that branch before each approval point and after the person's decision is recorded; this is the owner's standing instruction. Never push to or merge into `main` yourself.

## What to say honestly
- The tests compare Java with a reading of the RPG source. Real equivalence needs the same data run through both on an IBM i.
- Rules describe what the code does. Only the business can say whether that is right.
