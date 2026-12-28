# Migration agents

Run these with Claude Code from the root of this repository. Node 18 or later is needed; Java 17 and Maven from the Java step on.

```
claude
> /migrate-set payroll
```

The lead works through nine steps and stops twice for you: once to approve the business rules, once to approve the result. Before each stop it pushes its branch, so you can read `migration/<set>/rules.md` or the review on GitHub before you decide. Start the same command again to carry on; it continues from the first open step.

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

## Dashboard: test RPG and Java side by side

```
node tools/dashboard/server.js
```

Open http://localhost:4173. The page tests every rule of a set through the RPG source and through the Java, shows both results next to each other, and has forms to try your own input in both at once. It needs Node 18 and a Java 17 JDK; Maven only for "Run the Java tests". The server listens on your own computer only.

`node tools/dashboard/server.js check <set>` does the same in the terminal, `export <set>` writes `migration/<set>/dashboard.html`, a page with the last results that opens in any browser. `export all` puts every set on one page, `migration/dashboard.html`; that page is published as a private web page, whose address is in `migration/dashboard-link.json`.

| Result | Meaning |
| --- | --- |
| Same | Every line on the screens, in the report and in the tables is equal |
| Changed as approved | They differ exactly where you approved a change |
| Different | An unexpected difference: something is wrong |
| Not compared | The reason is given; the Java tests may still cover the rule |

Each set describes its tests in `migration/<set>/scenarios.js`: `scenarios` (input, the rules it tests, and lines worked out from the RPG source that must appear), `notCompared` (rules without a scenario, with the reason), `approved` (differences on the screens that an approved change causes everywhere), `forms`, `random`, and `rpg`, `javaInput`, `javaOutput` and `before`, which run both sides and turn their output into the same kind of lines.

`node tools/tokens.js` reads Claude Code's logs and writes `tokens.json`: how many tokens the agents of each set used, how many were reused, and how many were sent again. The dashboard shows it. Run it in the session that did the migration, because the logs stay on that machine.

### Token test: with and without the saving rules
Two agents get the same task, one with the saving rules and one without. `tools/token-test/task.md` holds the task and both sets of rules. To repeat it, ask Claude Code: "Run the token test for <set>". The first words of each agent's message must be `Token test: <set>, with rules` or `Token test: <set>, without rules`; `node tools/tokens.js` finds the runs by them. Then `node tools/token-test/grade.js <folder>` checks the answers against `answers.json`, which was read from the source by hand. What the answers were worth goes into `tools/token-test/results.json`, and the dashboard shows both. More runs of the same task are averaged.

## Ask the system
The dashboard of all sets has a second tab, "Ask the system". It covers programs, tables, scheduled jobs, commands, CL programs, screens, reports, triggers, data areas and documents. It answers questions such as "What happens if I change ITEMMAST?" with the source lines, and draws clickable diagrams. In the terminal: `node tools/analyzer/cli.js ask "When does ARPAYP run?"`. The answers are looked up without AI. For open questions, ask Claude Code.

**Your own documents:** put `.md` or `.txt` files in `migration/documents/`. Word and PDF files must be saved as text first.

**What is really used:** only the IBM i knows. Run this there, with your library name, and save the result with its header line as `migration/usage.csv`:

```sql
SELECT OBJNAME AS OBJECT, OBJTYPE AS TYPE,
       VARCHAR_FORMAT(LAST_USED_TIMESTAMP, 'YYYY-MM-DD') AS LAST_USED,
       DAYS_USED_COUNT AS DAYS_USED
  FROM TABLE(QSYS2.OBJECT_STATISTICS('YOURLIB', '*PGM *FILE *CMD *DTAARA'))
```

Git ignores that file, because it describes a real system. A program without recorded use is a question for the people who know the work, not proof that it can go: some run once a year.

## Proof that Java and RPG match

| Command | What it proves |
| --- | --- |
| `mvn -f java/payroll/pom.xml test` | Unit, flow and database tests (H2) |
| `tools/java-check.sh payroll` | The same without Maven; database tests are skipped |
| `node tools/compare-payroll.js 200 1` | Random payrolls through the RPG source and through the Java; every row must be equal |
| `node tools/analyzer/cli.js run PAYCALC <folder> <yyyymmdd> <week>` | Runs the RPG source itself on CSV tables |
| `node --test tools/analyzer/run.test.js` | The emulator against results worked out by hand |

GitHub runs the Maven tests, the comparisons and the emulator checks on every push (`.github/workflows/migration-checks.yml`).

`tools/analyzer/run.js` is a small RPG emulator written from the language rules. It executes the original source and stops at any operation it does not know. Screen programs get their input from a script; the screen is modelled from the display file, including capitals and values that stay, which still needs a check on an IBM i. It is not IBM's compiler, so agreement with it is good evidence for the calculations and postings of PAYCALC, PAYREG and GLPOST, not final proof. EMPMNT (a screen program) and AUDLOGR are covered by tests with hand-worked results only. Locks, output buffering, page overflow and compile options are outside it; it assumes the default `TRUNCNBR(*YES)`. For that, export the same tables from an IBM i before and after a real run and compare.
