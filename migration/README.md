# Migration agents

Run these with Claude Code from the root of this repository. Node 18 or later is needed; Java 17 and Maven from the Java step on.

```
claude
> /migrate-set payroll
```

The lead works through eight steps and stops twice for you: once to approve the business rules, once to approve the result. Start the same command again to carry on; it continues from the first open step.

## You approve what is migrated

`/migrate-set` never starts a migration by itself. It shows the flows found in the RPG source and waits. A flow is one thing that a person or a job starts, for example menu option 5, followed through its calls to the last table it changes.

Open `migration/flows.html`, press "Approve this flow", and paste the text into Claude Code:

```
/migrate-set approve vndlst
```

Only that flow is migrated. When its rules are ready, the **Rules** tab of the same dashboard shows each rule beside its RPG lines. You keep, change or drop each rule there and copy your approval. The **RPG and Java** tab runs both on the same data and shows the results next to each other. It stops again for your approval of the result, and then waits until you approve the next flow.

| Command | What it does |
| --- | --- |
| `node tools/analyzer/cli.js flows` | Lists the flows, smallest and safest first |
| `node tools/analyzer/cli.js flows page [area]` | Writes the dashboard `migration/flows.html` |
| `node tools/analyzer/cli.js flows approve <flow> --by <name> --words <message>` | Records your approval in `migration/flow-approvals.json` |
| `node tools/analyzer/cli.js flows results <flow>` or `all` | Runs RPG and Java on the same tests and saves `migration/<flow>/results.json` for the dashboard. `--github <run id>` takes the Java tests from a GitHub run of the same Java |
| `node tools/analyzer/cli.js flows check <flow>` | Fails if the flow is not approved or if anything outside it was changed |
| `node tools/analyzer/cli.js flows stop <flow> --by <name> --words <message>` | Ends an approved flow, so that you can approve another |

Each flow describes its tests in `migration/<flow>/scenarios.js`: `scenarios` (data, the rules they test, and lines worked out from the RPG that both must give), `random`, `notCompared` (the reason for each rule that cannot be compared), for an approved change `approved` (works out from the RPG output what Java must give instead; `approvedTables` does the same for the tables) with `changed: true`, `expectRpg` and `expectJava` on the tests that show it, and `rpg`, `javaInput`, `javaOutput` and `before`, which run both sides and turn their output into the same kind of lines.

The flows come from reading the source. How often each one is really used is only known on the IBM i, so take that into account when you approve.

## Where the programs come from

By default the agents read the programs in this repository, so `git pull` brings in the newest ones. To work on another repository:

```
node tools/analyzer/cli.js connect https://github.com/owner/name
node tools/analyzer/cli.js refresh
node tools/analyzer/cli.js connect this
```

`connect` downloads a read-only working copy into `.sources/`, which is not committed. It works with GitHub, GitLab, Bitbucket, Azure DevOps or a company server, private ones included, because it uses the Git sign-in already on your computer. Nothing is written back to that repository. In Claude Code you can also just say "connect to https://github.com/owner/name and list the programs".

## The agents

| Agent | Job |
| --- | --- |
| Lead (`/migrate-set`) | Plans, checks and stops for approval |
| inventory-analyst | What belongs to the set and what is missing |
| dependency-mapper | Calls, shared tables, build order, cut-over |
| rules-extractor | Business rules tied to source lines |
| java-builder | Java for the approved rules |
| test-writer | Tests with expected values taken from the RPG |
| equivalence-reviewer | Independent check; cannot edit |

The sets are in `sets.json`, the Java choices in `target.md`. Each set gets a folder here with its scope, rules, decisions, trace and reviews.

The analyzer in `tools/analyzer` is the same engine as the RPG IV program analyzer page. `node tools/analyzer/cli.js help` lists its commands. `check-rules` fails if a rule cites a line that does not exist, quotes text that is not there, or leaves out a decision or calculation. It proves coverage, not that the wording is right; that is what the reviewer and your approval are for.

## Proof that Java and RPG match

| Command | What it proves |
| --- | --- |
| `mvn -f java/payroll/pom.xml test` | Unit, flow and database tests (H2) |
| `tools/java-check.sh payroll` | The same without Maven; database tests are skipped |
| `node tools/compare-payroll.js 200 1` | Random payrolls through the RPG source and through the Java; every row must be equal |
| `node tools/analyzer/cli.js run PAYCALC <folder> <yyyymmdd> <week>` | Runs the RPG source itself on CSV tables |
| `node --test tools/analyzer/run.test.js` | The emulator against results worked out by hand |

GitHub runs the Maven tests, the comparison and the emulator checks on every push (`.github/workflows/migration-checks.yml`).

`tools/analyzer/run.js` is a small RPG emulator written from the language rules. It executes the original source of fixed-format batch programs and stops at any operation it does not know. It is not IBM's compiler, so agreement with it is good evidence for the calculations and postings of PAYCALC, PAYREG and GLPOST, not final proof. EMPMNT (a screen program) and AUDLOGR are covered by tests with hand-worked results only. Locks, output buffering, page overflow and compile options are outside it; it assumes the default `TRUNCNBR(*YES)`. For that, export the same tables from an IBM i before and after a real run and compare.
