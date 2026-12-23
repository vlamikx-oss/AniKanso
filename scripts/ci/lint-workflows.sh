#!/bin/sh
# SPDX-FileCopyrightText: The AniKanso contributors
# SPDX-License-Identifier: GPL-3.0-or-later
#
# Keeps the workflows thin (ADR-0019, ADR-0023): every piece of CI logic lives in a `./gradlew ci…` task or a
# scripts/ci script, so moving to another forge means rewriting only the YAML that calls them (docs/CI.md).
#
#   scripts/ci/lint-workflows.sh [workflow file…]       default: .github/workflows/*.yml and *.yaml
#
# It fails with one line per violation:
#
#   [AF-CI-01] a `run:` step, or the emulator runner's `script:`, that is more than one call of `./gradlew ci…` or
#              `scripts/ci/<name>.sh`: several lines (a block, or a plain value that goes on), shell syntax, a
#              `${{ }}` expression (pass it in `env:`),
#              another `shell:` or a `working-directory:`;
#   [AF-CI-02] a workflow without top-level `permissions:`, or a `uses:` that isn't on the allowlist below or isn't
#              pinned by its full commit SHA. A reusable workflow of this repository, `./.github/workflows/…`, needs
#              neither: it is this commit's own, and linted here.
#
# The YAML is read line by line, not parsed: write `run:` and `uses:` as plain `key: value` lines. When actionlint is
# on the PATH (scripts/ci/install-tool.sh actionlint), it checks the workflows' syntax and expressions too.
set -eu

# The actions a workflow may use. Add one only after reading its source, and pin it by commit SHA; Renovate keeps the
# SHAs current.
allowed="
actions/checkout
actions/cache/restore
actions/cache/save
actions/setup-java
gradle/actions/setup-gradle
actions/upload-artifact
actions/attest
reactivecircus/android-emulator-runner
"

repo=$(cd "$(dirname "$0")/../.." && pwd)
if [ "$#" -eq 0 ]; then
    cd "$repo"
    set --
    for workflow in .github/workflows/*.yml .github/workflows/*.yaml; do
        [ -f "$workflow" ] && set -- "$@" "$workflow"
    done
    [ "$#" -gt 0 ] || { echo "lint-workflows.sh: no workflows in $repo/.github/workflows" >&2; exit 2; }
fi

status=0
# One line: awk -v takes no newlines.
allowed=$(printf "%s" "$allowed" | tr "\n" " ")
LC_ALL=C awk -v allowed="$allowed" -v q="'" '
# One failure line. The Why is the ADR of the rule; the fix is the one for the case found.
function report(rule, what, where, fix,    why) {
    why = rule == "AF-CI-01" ? "docs/adr/0019-github-actions-only.md" : "docs/adr/0023-supply-chain.md"
    printf "[%s] %s, at %s. Fix: %s. Why: %s\n", rule, what, where, fix, why
    failed = 1
}
# The value of a `key: value` line: no trailing comment, no surrounding quotes.
function value(text) {
    sub(/[ \t]+#.*$/, "", text)
    sub(/^[ \t]+/, "", text)
    sub(/[ \t]+$/, "", text)
    if (text ~ /^".*"$/ || (substr(text, 1, 1) == q && substr(text, length(text)) == q && length(text) > 1)) text = substr(text, 2, length(text) - 2)
    return text
}
function is_sha(ref) { return length(ref) == 40 && ref ~ /^[0-9a-f]+$/ }
function gradle_flag(arg) { return arg ~ /^--[a-z-]+$/ || arg ~ /^-P[A-Za-z0-9_.]+(=[A-Za-z0-9_.,:-]*)?$/ }
function ci_task(arg) { return arg ~ /^:?([A-Za-z0-9_-]+:)*ci[A-Z][A-Za-z0-9]*$/ }
function script_arg(arg) { return arg ~ /^[A-Za-z0-9._\/=:,+@%-]+$/ && index(arg, "..") == 0 }
# Whether a run line is one call of an entry point.
function entry_point(cmd,    n, args, i, tasks) {
    if (cmd ~ /[^A-Za-z0-9 ._\/=:,+@%-]/) return 0
    n = split(cmd, args, / +/)
    if (args[1] == "./gradlew") {
        tasks = 0
        for (i = 2; i <= n; i++) {
            if (ci_task(args[i])) tasks++
            else if (!gradle_flag(args[i])) return 0
        }
        return tasks > 0
    }
    if (args[1] !~ /^(\.\/)?scripts\/ci\/[a-z0-9-]+\.sh$/) return 0
    for (i = 2; i <= n; i++) if (!script_arg(args[i])) return 0
    return 1
}
function check_run(key, cmd, where,    shown) {
    shown = cmd
    if (cmd == "" || cmd ~ /^[|>]/) {
        report("AF-CI-01", "`" key ":` is a block of several lines", where, FIX_LOGIC)
    } else if (index(cmd, "${{") > 0) {
        report("AF-CI-01", "`" key ": " shown "` holds a ${{ }} expression", where, FIX_LOGIC)
    } else if (!entry_point(cmd)) {
        report("AF-CI-01", "`" key ": " shown "` isn'"'"'t one call of ./gradlew ci… or scripts/ci/<name>.sh", where,
            FIX_LOGIC)
    }
}
function check_uses(action, where,    at, name, ref) {
    if (action ~ /^\.\/\.github\/workflows\/[a-z0-9-]+\.ya?ml$/) return
    at = index(action, "@")
    name = at > 0 ? substr(action, 1, at - 1) : action
    ref = at > 0 ? substr(action, at + 1) : ""
    if (!((" " name " ") in allow)) {
        report("AF-CI-02", "`uses: " action "` isn'"'"'t on the allowlist", where, FIX_ALLOW)
    } else if (!is_sha(ref)) {
        report("AF-CI-02", "`uses: " action "` isn'"'"'t pinned by its full commit SHA", where, FIX_PIN)
    }
}
function end_file() {
    if (file != "" && !permissions) report("AF-CI-02", "the workflow sets no top-level `permissions:`", file, FIX_PERMISSIONS)
}
BEGIN {
    FIX_LOGIC = "move the logic into a ci* Gradle task or a scripts/ci script, and pass values to it in the step" \
        q "s env block"
    FIX_PIN = "pin it as owner/repo@<40-character commit SHA> # vX.Y.Z; the action" q "s releases page names the SHA"
    FIX_ALLOW = "read the action" q "s source, then add it to the allowlist in scripts/ci/lint-workflows.sh and pin " \
        "it, or do the work in a scripts/ci script instead"
    FIX_PERMISSIONS = "add top-level permissions: {} (or contents: read), and give each job only the permissions it " \
        "needs"
    n = split(allowed, names, /[ \t\n]+/)
    for (i = 1; i <= n; i++) if (names[i] != "") allow[" " names[i] " "] = 1
}
FNR == 1 { end_file(); file = FILENAME; permissions = 0; command_column = 0 }
{
    line = $0
    sub(/\r$/, "", line)
    where = FILENAME ":" FNR
}
# A plain value may go on over the next lines, indented deeper than its key: `run: ./gradlew ciCheck` and then
# `  && curl …`. A command is one line, so any such line fails.
command_column > 0 && line !~ /^[ \t]*(#.*)?$/ {
    match(line, /^ */)
    if (RLENGTH >= command_column) {
        report("AF-CI-01", "the command of line " command_line " goes on over several lines", where, FIX_LOGIC)
    }
    command_column = 0
}
line ~ /^permissions:/ { permissions = 1 }
match(line, /^[ \t]*(-[ \t]+)?uses:/) { check_uses(value(substr(line, RLENGTH + 1)), where) }
match(line, /^[ \t]*(-[ \t]+)?(run|script):/) {
    key = line
    sub(/^[ \t]*(-[ \t]+)?/, "", key)
    sub(/:.*$/, "", key)
    command = value(substr(line, RLENGTH + 1))
    check_run(key, command, where)
    # The column of the key: a deeper line goes on with the value.
    if (command != "" && command !~ /^[|>]/) {
        match(line, /^[ \t]*(-[ \t]+)?/)
        command_column = RLENGTH + 1
        command_line = FNR
    }
}
match(line, /^[ \t]*(-[ \t]+)?shell:/) {
    shell = value(substr(line, RLENGTH + 1))
    if (shell != "bash" && shell != "sh") report("AF-CI-01", "`shell: " shell "` runs the step in another shell", where, FIX_LOGIC)
}
line ~ /^[ \t]*(-[ \t]+)?working-directory:/ {
    report("AF-CI-01", "`working-directory:` moves the step away from the repository root", where, FIX_LOGIC)
}
END { end_file(); exit failed }
' "$@" || status=1

if command -v actionlint >/dev/null 2>&1; then
    actionlint "$@" || status=1
else
    echo "lint-workflows.sh: actionlint isn't on the PATH, so the workflows' syntax wasn't checked" \
        "(scripts/ci/install-tool.sh actionlint)." >&2
fi
exit "$status"
