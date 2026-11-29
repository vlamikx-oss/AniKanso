# 0045. Desktop release files: deb, rpm and tar.gz for Linux x64

Status: accepted (2026-11-14), amended 2026-11-28

## Context
The Compose plugin builds `.deb` and `.rpm` on Linux. Its `AppImage` format is an unpacked app folder, not an `.AppImage` file. Distributions that use neither package format need something else. Each operating system packages on its own runner.

## Decision
A release attaches `.deb`, `.rpm` and a `.tar.gz` of the app folder (packed by a small `Tar` task of our own), for Linux x64, built on the `ubuntu-24.04` runner. The package version comes from `versionName`. Package metadata carries no personal contact data.

## Consequences
Linux arm64, Windows and macOS are adaptation points. Desktop packages aren't checked for reproducibility in v1.

## Amendment (2026-11-28): what the files hold
The files are `<applicationId>-<versionName>-linux-x64.deb`, `.rpm` and `.tar.gz` in `build/release/desktop/`. Both packages install the app to `/opt/anikanso` (package `anikanso`) with a launcher entry, `AniKanso` with the app icon in the Utility menu, through `xdg-desktop-menu`. The `.tar.gz` holds the same `AniKanso/` folder. The maintainer and vendor fields name the app, never a person or an address.

The `.deb` depends on the X11, OpenGL and font libraries the runtime links (`libxi6`, `libxtst6`, `libgl1` and others). jpackage's `.rpm` lists only `xdg-utils`, so a minimal system without an X session can lack `libXi` and the app stops at start. Every desktop with X or XWayland has them; Fedora 43 with `libXi libXtst libXrender libXext libX11 fontconfig freetype mesa-libGL` runs it. Declaring them in the `.rpm` needs jpackage's spec template overridden, an adaptation point.
