#!/bin/sh
# SPDX-FileCopyrightText: The AniKanso contributors
# SPDX-License-Identifier: GPL-3.0-or-later
#
# Installs one of the tools CI runs besides Gradle, from its GitHub release, Linux x64:
#
#   scripts/ci/install-tool.sh <maestro | git-cliff | actionlint>
#
# The download is checked against the checksum file the same release publishes, and unpacked into
# TOOLS_DIR (default ~/.local/share/anikanso-tools)/<tool>-<version>. In GitHub Actions the folder is added to
# GITHUB_PATH, so the later steps find the tool; elsewhere the script prints the folder to put on the PATH. The
# versions are pinned below, and Renovate bumps them (renovate.json5, customManagers).
set -eu

# renovate: datasource=github-releases depName=mobile-dev-inc/maestro extractVersion=^cli-(?<version>.+)$
maestro_version=2.14.0
# renovate: datasource=github-releases depName=orhun/git-cliff extractVersion=^v(?<version>.+)$
git_cliff_version=2.14.2
# renovate: datasource=github-releases depName=rhysd/actionlint extractVersion=^v(?<version>.+)$
actionlint_version=1.7.12

if [ "$#" -ne 1 ]; then
    echo "usage: $0 <maestro | git-cliff | actionlint>" >&2
    exit 2
fi
tool=$1
case "$tool" in
    maestro)
        version=$maestro_version
        base=https://github.com/mobile-dev-inc/maestro/releases/download/cli-$version
        asset=maestro.zip
        sums=checksums_sha256.txt
        sum=sha256sum
        bin=maestro/bin
        ;;
    git-cliff)
        version=$git_cliff_version
        base=https://github.com/orhun/git-cliff/releases/download/v$version
        asset=git-cliff-$version-x86_64-unknown-linux-gnu.tar.gz
        sums=$asset.sha512
        sum=sha512sum
        bin=git-cliff-$version
        ;;
    actionlint)
        version=$actionlint_version
        base=https://github.com/rhysd/actionlint/releases/download/v$version
        asset=actionlint_${version}_linux_amd64.tar.gz
        sums=actionlint_${version}_checksums.txt
        sum=sha256sum
        bin=.
        ;;
    *)
        echo "install-tool.sh: no tool named '$tool'; it installs maestro, git-cliff or actionlint." >&2
        exit 2
        ;;
esac

dir=${TOOLS_DIR:-$HOME/.local/share/anikanso-tools}/$tool-$version
if [ ! -d "$dir" ]; then
    download=$(mktemp -d)
    trap 'rm -rf "$download"' EXIT
    curl --fail --silent --show-error --location --retry 3 -o "$download/$asset" "$base/$asset"
    curl --fail --silent --show-error --location --retry 3 -o "$download/sums" "$base/$sums"
    # The line of the checksum file that names the asset, or its only line.
    expected=$(awk -v asset="$asset" '$2 == asset || $2 == "*" asset { print $1 }' "$download/sums")
    [ -n "$expected" ] || expected=$(awk 'NR == 1 && NF == 1 { print $1 }' "$download/sums")
    actual=$($sum "$download/$asset" | cut -d ' ' -f 1)
    if [ -z "$expected" ] || [ "$actual" != "$expected" ]; then
        echo "install-tool.sh: $asset doesn't match $sums of $tool $version (expected '${expected:-nothing}'," \
            "got '$actual'). Don't install it; download it again later, or report it to the project." >&2
        exit 1
    fi
    mkdir -p "$download/unpacked"
    case "$asset" in
        *.zip) unzip -q "$download/$asset" -d "$download/unpacked" ;;
        *) tar -xzf "$download/$asset" -C "$download/unpacked" ;;
    esac
    mkdir -p "$(dirname "$dir")"
    mv "$download/unpacked" "$dir"
fi

path=$(cd "$dir/$bin" && pwd)
if [ -n "${GITHUB_PATH:-}" ]; then
    echo "$path" >>"$GITHUB_PATH"
    echo "install-tool.sh: $tool $version is on the PATH of the next steps ($path)."
else
    echo "install-tool.sh: installed $tool $version; put it on the PATH with: export PATH=\"$path:\$PATH\""
fi
