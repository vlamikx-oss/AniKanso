# 0063. No store listings for the template's own app

Status: accepted (2026-11-28), withdraws ADR-0046

## Context
The template's app exists to show the template at work, not to be installed from a store. `docs/RELEASING.md` held
step-by-step recipes for listing it on F-Droid and Flathub, and the README promised an F-Droid listing. Neither will
happen, and the recipes were long, unchecked in CI and dated quickly.

## Decision
- The F-Droid and Flathub recipes are removed from `docs/RELEASING.md`, and nothing says the app is or will be listed
  in a store. The template's releases are the files of a GitHub Release (ADR-0020).
- What any app made from the template can use stays: reproducible APKs (`-Panikanso.reproducible=true`,
  `checkReproducibleRelease`, ADR-0034), no encrypted dependency block, the baseline profile compiled on the device,
  universal APKs, the fastlane metadata layout (ADR-0032) and the store changelog. Their docs and comments speak of
  stores in general.

## Consequences
An app that goes to a store writes its listing from that store's documentation; the reproducible-build check already
gives it the hard part.
