#!/bin/sh
# SPDX-FileCopyrightText: The AniKanso contributors
# SPDX-License-Identifier: GPL-3.0-or-later
#
# Generates a Feature, or a screen in one, that is green in `./gradlew ciCheck` with no edits (ADR-0024).
#
#   scripts/new-feature.sh <feature> [--screen <Screen>]
#
# A new <feature> gets its four Layers (api, domain, data, presentation), registered in settings.gradle.kts and in
# app/shared, with a repository on a remote data source (AniList's, or the Offline sample's), their tests and the
# fakes those need, and one screen: <Screen>, or the Feature's name.
# For a Feature that exists, --screen adds the screen <Screen> to it.
#
# Each screen gets its NavKey and deep link, Contract, ViewModel, Route, Screen with @FormFactorPreviews, entry
# installer, ViewModel test, deep-link test and screenshot test, whose goldens the script records. It checks every
# name before it writes anything, so a refused run leaves the repository as it was. The templates are in
# scripts/templates: feature/ (a new Feature and its first screen), screen/ (a screen added to a Feature) and common/
# (what both get). The Kotlin ones end in .template, so that ktlint, detekt and Konsist don't read them as code.
set -eu

usage="Usage: scripts/new-feature.sh <feature> [--screen <Screen>]"
die() {
    printf 'new-feature.sh: %s\n' "$*" >&2
    exit 1
}

cd "$(dirname "$0")/.."
templates=scripts/templates

feature=
screen=
while [ $# -gt 0 ]; do
    case $1 in
        --screen)
            [ $# -ge 2 ] || die "--screen needs a name. $usage"
            screen=$2
            shift 2
            ;;
        --screen=*)
            screen=${1#--screen=}
            shift
            ;;
        -h | --help)
            echo "$usage"
            exit 0
            ;;
        -*) die "Unknown option $1. $usage" ;;
        *)
            [ -z "$feature" ] || die "One Feature at a time, so '$1' is one too many. $usage"
            feature=$1
            shift
            ;;
    esac
done
[ -n "$feature" ] || die "$usage"

# --- The names --------------------------------------------------------------------------------------------------------
# A Feature's name is a module name and a package segment (ADR-0027), so no capitals, dashes or underscores. The limits
# keep the generated lines within ktlint's 120 columns.
printf '%s\n' "$feature" | grep -Eq '^[a-z][a-z0-9]{0,19}$' ||
    die "The Feature name '$feature' isn't lowercase letters and digits, starting with a letter, at most 20" \
        "characters. Fix: name it like 'profile' or 'orders'; it becomes :features:$feature and part of the package."
# Kotlin's hard keywords can't be a package segment.
case " as break class continue do else false for fun if in interface is null object package return super this throw
true try typealias typeof val var when while " in
    *" $feature "*) die "The Feature name '$feature' is a Kotlin keyword, which can't be part of a package. Fix: pick" \
        "another name, such as '${feature}s'." ;;
esac
Feature=$(printf '%s' "$feature" | cut -c1 | tr '[:lower:]' '[:upper:]')$(printf '%s' "$feature" | cut -c2-)

screen_given=false
[ -n "$screen" ] && screen_given=true
[ -n "$screen" ] || screen=$Feature
printf '%s\n' "$screen" | grep -Eq '^[A-Z][A-Za-z0-9]{0,23}$' ||
    die "The screen name '$screen' isn't PascalCase, starting with a capital, at most 24 characters." \
        "Fix: name it like 'OrderDetail'; its classes are ${screen}Screen, ${screen}ViewModel and so on."

# OrderDetail: the deep link /order-detail, the strings order_detail_…, the title "Order Detail".
link=$(printf '%s' "$screen" | sed 's/\([a-z0-9]\)\([A-Z]\)/\1-\2/g' | tr '[:upper:]' '[:lower:]')
string_prefix=$(printf '%s' "$link" | tr '-' '_')
title=$(printf '%s' "$screen" | sed 's/\([a-z0-9]\)\([A-Z]\)/\1 \2/g')

project_ext=build-logic/convention/src/main/kotlin/dev/vlamikx/anikanso/buildlogic/ProjectExt.kt
[ -f "$project_ext" ] ||
    project_ext=$(grep -rl 'const val BASE_PACKAGE' build-logic --include=ProjectExt.kt 2>/dev/null | head -n 1 || true)
package=
[ -z "$project_ext" ] || package=$(sed -n 's/^internal const val BASE_PACKAGE = "\(.*\)"$/\1/p' "$project_ext")
[ -n "$package" ] || die "BASE_PACKAGE wasn't found in build-logic's ProjectExt.kt. Fix: restore the line" \
    "internal const val BASE_PACKAGE = \"<package>\" there."
package_dir=$(printf '%s' "$package" | tr '.' '/')

feature_dir=features/$feature
if [ -d "$feature_dir" ]; then
    $screen_given || die "Feature '$feature' already exists at $feature_dir. Fix: pick another name, or add a" \
        "screen to it with --screen <Screen>."
    mode=screen
else
    mode=feature
fi

# --- The plan: each template and the file it becomes ------------------------------------------------------------------
work=$(mktemp -d "${TMPDIR:-/tmp}/new-feature.XXXXXX")
trap 'rm -rf "$work"' EXIT
plan=$work/plan

substitute() {
    sed -e "s/__screen_key__/$string_prefix/g" \
        -e "s/__screen_link__/$link/g" \
        -e "s/__Screen_title__/$title/g" \
        -e "s/__Screen__/$screen/g" \
        -e "s/__Feature__/$Feature/g" \
        -e "s/__feature__/$feature/g" \
        -e "s/__PACKAGE__/$package/g"
}

# <set>/<layer>/<kind>/<name>: main, test and hostTest are the source sets' Kotlin, graphql the GraphQL operations,
# res the default strings, and a file right in <layer> goes next to the Layer's build file.
destination() {
    layer=${1%%/*}
    rest=${1#*/}
    name=$(printf '%s' "${rest##*/}" | sed 's/\.template$//' | substitute)
    kotlin=$package_dir/feature/$feature/$layer/$name
    case $rest in
        main/*) echo "$feature_dir/$layer/src/commonMain/kotlin/$kotlin" ;;
        test/*) echo "$feature_dir/$layer/src/commonTest/kotlin/$kotlin" ;;
        hostTest/*) echo "$feature_dir/$layer/src/androidHostTest/kotlin/$kotlin" ;;
        graphql/*) echo "$feature_dir/$layer/src/commonMain/graphql/$name" ;;
        res/strings.xml) echo "$feature_dir/$layer/src/commonMain/composeResources/values/strings.xml" ;;
        *) echo "$feature_dir/$layer/$name" ;;
    esac
}

: >"$plan"
for template_set in $mode common; do
    for template in $(cd "$templates/$template_set" && find . -type f | sed 's|^\./||' | sort); do
        printf '%s %s\n' "$templates/$template_set/$template" "$(destination "$template")" >>"$plan"
    done
done

# --- The checks, before anything is written ---------------------------------------------------------------------------
while read -r template target; do
    case $target in
        */strings.xml)
            [ -f "$target" ] || continue
            for name in $(substitute <"$template" | sed -n 's/.*name="\([^"]*\)".*/\1/p'); do
                ! grep -q "name=\"$name\"" "$target" ||
                    die "Screen '$screen' already exists in Feature '$feature': its string '$name' is in $target." \
                        "Fix: pick another screen name."
            done
            ;;
        *)
            [ ! -e "$target" ] ||
                die "Screen '$screen' already exists in Feature '$feature', at $target. Fix: pick another screen name."
            ;;
    esac
done <"$plan"

taken=$(grep -rlF "@SerialName(\"$link\")" features/*/api/src 2>/dev/null | head -n 1 || true)
[ -z "$taken" ] || die "The deep link '/$link' is taken, by $taken. Fix: pick another screen name; the link is the" \
    "name in kebab case."

app_build=app/shared/build.gradle.kts
if [ "$mode" = feature ]; then
    grep -q 'commonMain.dependencies {' "$app_build" ||
        die "$app_build has no commonMain.dependencies block to add the Feature to. Fix: add one."
fi

# --- The files --------------------------------------------------------------------------------------------------------
while read -r template target; do
    mkdir -p "$(dirname "$target")"
    case $target in
        */strings.xml)
            substitute <"$template" >"$work/strings"
            if [ -f "$target" ]; then
                awk -v add="$work/strings" '/<\/resources>/ { while ((getline line < add) > 0) print line } { print }' \
                    "$target" >"$work/merged"
                cat "$work/merged" >"$target"
            else
                {
                    echo '<?xml version="1.0" encoding="utf-8"?>'
                    echo '<resources>'
                    cat "$work/strings"
                    echo '</resources>'
                } >"$target"
            fi
            ;;
        *) substitute <"$template" >"$target" ;;
    esac
    echo "Wrote $target"
done <"$plan"

if [ "$mode" = feature ]; then
    {
        echo
        for layer in api domain data presentation; do echo "include(\":features:$feature:$layer\")"; done
    } >>settings.gradle.kts
    echo "Registered the four modules in settings.gradle.kts"

    # In the common dependencies of the Composition root: after the last Feature there, or at the top of the block.
    awk -v feature="$feature" '
        { lines[NR] = $0 }
        inside && /^[ \t]*\}/ && match($0, /[^ \t]/) == close_at { inside = 0 }
        inside && /implementation\(project\(":features:/ { last = NR }
        /commonMain\.dependencies \{/ && !block { block = NR; inside = 1; close_at = match($0, /[^ \t]/) }
        END {
            after = last ? last : block
            indent = last ? lines[last] : lines[block] "    "
            sub(/[^ ].*$/, "", indent)
            for (i = 1; i <= NR; i++) {
                print lines[i]
                if (i == after) {
                    split("api data presentation", layers, " ")
                    for (j = 1; j <= 3; j++) printf "%simplementation(project(\":features:%s:%s\"))\n", indent, feature, layers[j]
                }
            }
        }' "$app_build" >"$work/app-build"
    cat "$work/app-build" >"$app_build"
    echo "Added the Feature to $app_build"
fi

# --- Format, and record the screen's goldens --------------------------------------------------------------------------
# ktlint orders the imports for the base package and wraps lines for the names' lengths.
./gradlew --quiet spotlessApply ":features:$feature:presentation:recordRoborazziAndroidHostTest" \
    --tests "*.${screen}ScreenshotTest" ||
    die "The files are written, but formatting them or recording the goldens failed (above). Fix: correct what" \
        "Gradle reports and run the same Gradle command again, or undo the run with git restore and git clean."

# Only a new Feature gets a data Layer.
next_data=
[ "$mode" = screen ] || next_data="
- Replace what the data Layer asks for with the Feature's own: the operation in
  $feature_dir/data/src/commonMain/graphql, then ${Feature}RemoteDataSource with its Apollo,
  Sample and Scripted implementations, the repository, the domain's model, and their tests and fakes."

cat <<EOF

Generated the screen $screen in Feature '$feature'. Next:
- Open it: put ${screen}Key on the back stack, from a Feature that depends on :features:$feature:api, or add it to
  the destinations in app/shared's App.kt. Its deep link is /$link.$next_data
- Replace the placeholder screen with the Feature's own: the Contract, then the ViewModel, its test and the screen.
- Look at the goldens in $feature_dir/presentation/screenshots/, then run ./gradlew ciCheck.
EOF
