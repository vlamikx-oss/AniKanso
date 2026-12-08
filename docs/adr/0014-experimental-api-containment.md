# 0014. Experimental Compose APIs confined to core:designsystem

Status: accepted (2026-11-03), amended 2026-11-14 by ADR-0040, amended 2026-11-16 by the owner's ruling on other opt-ins, amended 2026-11-28 (the rule is opt-in), amended 2026-12-07 (Grid and FlexBox are stable)

## Context
Styles (`@ExperimentalFoundationStyleApi`), `mediaQuery`, `Grid` and `FlexBox` are experimental. Styles' shape changes in CMP 1.13. Styles is a user requirement. CMP 1.12.2 declares `mediaQuery` on desktop but ships no implementation.

## Decision
Only `core:designsystem` may opt in to these four (`[AF-UI-01]`). Features see token-based components and `rememberDeviceTraits()`. That function has a per-platform implementation: Android reads `mediaQuery`, with heuristics if S5 shows wrong values, and desktop returns fine pointer plus physical keyboard. A breaking CMP bump touches designsystem only, and screenshot tests are the regression net.

Any other `@OptIn` is allowed in any module, wherever an API needs it. The owner ruled so on 2026-11-16: "Whole template app can have @OptIn where it is required." The first two are in test code: `ExperimentalCoroutinesApi` for `Dispatchers.setMain`, and `ApolloExperimental` for Apollo's test transport.

## Consequences
One ADR covers experimental use, not one per bump. API churn is absorbed in one module.

`[AF-UI-01]` checks the four opt-ins named above and no others. A feature never needs one of the four, because it uses the design system's components instead of those APIs.

## Amendment (2026-11-28): the rule is opt-in
- For a template, confining the four APIs costs contributors more than it saves. `[AF-UI-01]` now runs only with
  `anikanso.strictExperimentalApis=true` in `gradle.properties`; the template sets it to `false`. Any module may opt
  in to any experimental API where it needs it.
- The design system's wrappers stay and remain the recommended way: a breaking Compose Multiplatform bump then
  touches one module. The screens keep using them.
- A production app that wants the containment back sets the property to `true`; `ciCheck` then fails on each opt-in
  outside `core:designsystem`. `scripts/ci/selftest-rules.sh` runs with it on, so the check is proven either way.

## Amendment (2026-12-07): Grid and FlexBox are stable
- Compose Multiplatform 1.13 makes `Grid` and `FlexBox` stable: `ExperimentalGridApi` and `ExperimentalFlexBoxApi` no
  longer exist. `[AF-UI-01]` now checks the two opt-ins left, `ExperimentalFoundationStyleApi` and
  `ExperimentalMediaQueryApi`, and its self-test plants a `mediaQuery` opt-in.
- `WrappingRow` and `LabeledValues` stay in the design system as its components; they need no opt-in now.
- `mediaQuery`'s posture changed shape in the same release: `UiMediaScope.WindowPosture` lists the window's folds, so
  `rememberDeviceTraits()` reads book posture as a half-opened fold with an upright hinge. The change stayed in
  `core:designsystem`, as this ADR intended.
