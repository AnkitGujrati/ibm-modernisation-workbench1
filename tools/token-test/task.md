# The task of the token test

For facts in the RPG source. The test for small corrections gives one finding to a new agent (with rules) and to the agent that did the work earlier (without rules).

Both agents get exactly this task. Only the rules below it differ.

For every program of the set, find out from this repository:
- `calls`: programs it calls
- `reads`: database tables it reads (physical file name; for a logical file or view, the table behind it). Also list a table that is read only to update or delete its rows
- `changes`: for each table it changes itself, which of `insert`, `update`, `delete`
- `startedBy`: RPG or CL programs, commands or menu programs that start it directly
- `refuses`: the source line numbers of the conditions under which it refuses its input or does not do its main work

Write the answer as JSON to the file named in the message: `{ "PROGRAM": { "calls": [], "reads": [], "changes": { "TABLE": ["insert"] }, "startedBy": [], "refuses": [12] } }`. Change nothing in the repository.

## With the rules
- Use `node tools/analyzer/cli.js` (`set <set>`, `program <PGM>`, `checklist <PGM>`, `context <PGM>`) for facts and line numbers. Open source only where that output does not settle a point.
- Put commands that do not depend on each other into one call, and cut long output to what you need.
- Do not read a file twice, and do not read files that do not belong to the task.
- Report in one line; the answer is in the file.

## Without the rules
- Work from the source files. Do not use anything in `tools/` or `migration/`; it holds the saving tools and earlier results.
- Report your findings.
