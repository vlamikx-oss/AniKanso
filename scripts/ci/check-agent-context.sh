#!/bin/sh
# SPDX-FileCopyrightText: The AniKanso contributors
# SPDX-License-Identifier: GPL-3.0-or-later
#
# Checks the agent context files (ADR-0035, ADR-0039), printing one [AF-AGENT-…] line per problem:
#
#   AF-AGENT-02  the root AGENTS.md is at most 120 lines, every nested one at most 40;
#   AF-AGENT-03  what an AGENTS.md names exists: each rule ID in docs/RULES.md, each repository path and script in
#                backticks or a link, and each task of a `./gradlew …` command; the root one names every nested one.
#
#   scripts/ci/check-agent-context.sh [--no-gradle]
#
# The Gradle tasks are looked up with a dry run of them, which configures the build; --no-gradle skips them.
set -eu

gradle=1
case "${1:-}" in
    '') ;;
    --no-gradle) gradle=0 ;;
    *)
        echo "Usage: scripts/ci/check-agent-context.sh [--no-gradle]" >&2
        exit 2
        ;;
esac

cd "$(dirname "$0")/../.."
status=0

# report <rule ID> <what> <where> <fix> <adr>: one AF-style line.
report() {
    echo "[$1] $2, at $3. Fix: $4. Why: docs/adr/$5"
    status=1
}

# The AGENTS.md files, tracked or new, root first.
contexts=$(git ls-files --cached --others --exclude-standard -- ':(glob)**/AGENTS.md' | sort -u |
    awk '$0 == "AGENTS.md" { print; next } { rest = rest $0 "\n" } END { printf "%s", rest }')

# --- AF-AGENT-02: their length ----------------------------------------------------------------------------------------
for file in $contexts; do
    limit=40
    [ "$file" = AGENTS.md ] && limit=120
    lines=$(wc -l <"$file" | tr -d ' ')
    if [ "$lines" -gt "$limit" ]; then
        report AF-AGENT-02 "$file is $lines lines long, over $limit" "$file" \
            "shorten it to $limit lines: cite rule IDs and ADRs instead of restating them, and move detail to docs/" \
            0035-agent-rule-ids.md
    fi
done

# --- AF-AGENT-03: what they name exists -------------------------------------------------------------------------------
for file in $contexts; do
    [ "$file" = AGENTS.md ] && continue
    if ! grep -qF "\`$file\`" AGENTS.md; then
        report AF-AGENT-03 "the root AGENTS.md doesn't name $file" AGENTS.md \
            "add \`$file\` to its pointers, with when to read it" 0035-agent-rule-ids.md
    fi
done

rules=$(sed -n 's/^## \(AF-[A-Z0-9]*-[0-9]*\)$/\1/p' docs/RULES.md)
tasks_file=$(mktemp "${TMPDIR:-/tmp}/check-agent-context.XXXXXX")
trap 'rm -f "$tasks_file" "$tasks_file.all" "$tasks_file.names"' EXIT

# One line per thing a file names: "<kind> <line> <name>", where kind is rule, path or task.
names() {
    awk '
        {
            line = $0
            while (match(line, /AF-[A-Z0-9]+-[0-9]+/)) {
                print "rule", NR, substr(line, RSTART, RLENGTH)
                line = substr(line, RSTART + RLENGTH)
            }
            line = $0
            while (match(line, /\]\([^)#]+/)) {
                target = substr(line, RSTART + 2, RLENGTH - 2)
                if (target !~ /^[a-z]+:/) print "link", NR, target
                line = substr(line, RSTART + RLENGTH)
            }
            line = $0
            while (match(line, /`[^`]+`/)) {
                span = substr(line, RSTART + 1, RLENGTH - 2)
                line = substr(line, RSTART + RLENGTH)
                count = split(span, word, " ")
                if (word[1] == "./gradlew") {
                    for (i = 2; i <= count; i++) {
                        if (word[i] == "--tests" || word[i] == "-x" || word[i] == "-P") { i++; continue }
                        if (word[i] ~ /^-/ || word[i] ~ /^[<"]/) continue
                        print "task", NR, word[i]
                    }
                } else if (word[1] ~ /^[A-Za-z0-9_.-]+\/[A-Za-z0-9_.\/-]*$/) {
                    print "path", NR, word[1]
                }
            }
        }
    ' "$1"
}

for file in $contexts; do
    dir=$(dirname "$file")
    names "$file" >"$tasks_file.names"
    while read -r kind line name; do
        case $kind in
            rule)
                printf '%s\n' "$rules" | grep -qx "$name" ||
                    report AF-AGENT-03 "$name isn't a rule in docs/RULES.md" "$file:$line" \
                        "cite an ID that docs/RULES.md lists, or declare the rule in AgentRules.kt" \
                        0035-agent-rule-ids.md
                ;;
            link)
                [ -e "$dir/$name" ] ||
                    report AF-AGENT-03 "the link target $name doesn't exist" "$file:$line" \
                        "point the link at an existing file, relative to $file" 0035-agent-rule-ids.md
                ;;
            path)
                # A path is the nested file's own when its first folder is there, such as src/ in core/database,
                # else the repository's when its first folder is at the root. Others are examples, such as a Feature's
                # presentation/screenshots/, and aren't checked.
                if [ "$dir" != . ] && [ -e "$dir/${name%%/*}" ]; then
                    base=$dir/
                elif [ -e "${name%%/*}" ]; then
                    base=
                else
                    continue
                fi
                [ -e "$base${name%/}" ] ||
                    report AF-AGENT-03 "$name doesn't exist" "$file:$line" \
                        "name an existing path, relative to ${base:-the repository root}" 0035-agent-rule-ids.md
                ;;
            task) printf '%s\t%s:%s\n' "$name" "$file" "$line" >>"$tasks_file" ;;
        esac
    done <"$tasks_file.names"
done

if [ "$gradle" = 1 ] && [ -s "$tasks_file" ]; then
    # A dry run of the named tasks: it configures the build and lists every task it would run as "<path> SKIPPED".
    # Gradle stops at the first name it can't find, so that one is set aside and the rest run again. A name Gradle
    # only took as an abbreviation of another, such as ciChk for ciCheck, isn't in the list, so it fails too.
    pending=$(cut -f1 "$tasks_file" | sort -u)
    missing=
    while [ -n "$pending" ]; do
        # shellcheck disable=SC2086 # One argument per task.
        ./gradlew --dry-run --console=plain $pending >"$tasks_file.all" 2>&1 && break
        # "Cannot locate tasks that match ':a:b' as task 'b' not found in project ':a'." for a path, or for a
        # project that doesn't exist; "Task 'b' not found in root project …" for a name alone.
        match=$(sed -n -e "s/.*Cannot locate tasks that match '\([^']*\)' as .* not found in .*/\1/p" \
            -e "s/.*Task '\([^']*\)' not found in .*/\1/p" "$tasks_file.all" | head -n 1)
        if [ -z "$match" ] || ! printf '%s\n' "$pending" | grep -qxF -- "$match"; then
            cat "$tasks_file.all"
            echo "check-agent-context.sh: './gradlew --dry-run $pending' failed, so the tasks weren't checked."
            exit 1
        fi
        missing="$missing $match"
        pending=$(printf '%s\n' "$pending" | grep -vxF "$match" || true)
    done
    while IFS="$(printf '\t')" read -r task where; do
        found=0
        case " $missing " in
            *" $task "*) ;;
            *)
                case $task in
                    :*) grep -qxF "$task SKIPPED" "$tasks_file.all" && found=1 ;;
                    *) grep -qE "^(:[A-Za-z0-9_-]+)*:$task SKIPPED\$" "$tasks_file.all" && found=1 ;;
                esac
                ;;
        esac
        [ "$found" = 1 ] || report AF-AGENT-03 "./gradlew has no task $task" "$where" \
            "name an existing task by its full name, or drop the command" 0035-agent-rule-ids.md
    done <"$tasks_file"
fi

count=$(printf '%s' "$contexts" | grep -c . || true)
[ "$status" = 0 ] && echo "check-agent-context.sh: $count AGENTS.md files hold."
exit "$status"
