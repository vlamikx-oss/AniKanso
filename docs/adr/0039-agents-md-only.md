# 0039. AGENTS.md as the one agent context, skills in .agents/skills

Status: accepted (2026-11-03), amended 2026-11-28 (ticket 25), amended 2026-11-28 (agent-agnostic)

## Context
Contributors use many different coding agents. Each vendor-specific context file would repeat the same rules and
drift from the others. `AGENTS.md` is the open, shared convention that most agents read. Nested AGENTS.md files may
not be loaded automatically.

## Decision
Ship `AGENTS.md` only, and no agent's own context file or settings folder. The root AGENTS.md lists each nested
AGENTS.md with "read before working in <dir>". The project's skills, and the Android skills that
`scripts/install-skills.sh` installs, live in `.agents/skills/`.

## Consequences
One file for all agents, and the template prefers no tool. An agent that doesn't read `AGENTS.md`, or looks for skills
elsewhere, is pointed at them by its user, in a file of their own that git ignores (a global gitignore, or
`.git/info/exclude`).

## Amendment (2026-11-28): ticket 25
- `scripts/ci/check-agent-context.sh` holds the rules, in the `check` job of `verify`, after `ciCheck`:
  `[AF-AGENT-02]`, the line limits of ADR-0035; `[AF-AGENT-03]`, that every rule ID, repository path, script, link and
  `./gradlew` task an AGENTS.md names exists, and that the root one names every nested one.
- It is a script, not a Gradle task, because it asks Gradle about the tasks with a dry run of them (`./gradlew tasks
  --all` fails on a Compose Preview task of `:app:android`). `--no-gradle` skips that part; `check-init.sh` runs it
  after init, so the files stay right without the sample.

## Amendment (2026-11-28): agent-agnostic
- `[AF-AGENT-01]`, which rejected one vendor's context file, is gone, and its ID isn't reused. The template no longer
  ships a vendor's settings folder or a link to `.agents/skills` for one.
