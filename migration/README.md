# Migration agents

Run these with Claude Code from the root of this repository. Node 18 or later is needed; Java 17 and Maven from the Java step on.

```
claude
> /migrate-set payroll
```

The lead works through eight steps and stops twice for you: once to approve the business rules, once to approve the result. Start the same command again to carry on; it continues from the first open step.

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
