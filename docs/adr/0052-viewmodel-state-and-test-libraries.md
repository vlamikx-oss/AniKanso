# 0052. Metro's ViewModel library, immutable collections and Turbine

Status: accepted (2026-11-16), amended 2026-12-19 by ADR-0077 (below)

## Context
The first ViewModel needs three libraries that the blueprint names and no ADR records. The definition of done asks for an ADR whenever a dependency is added.

## Decision
- `metrox-viewmodel-compose` creates ViewModels from the dependency graph. A ViewModel is contributed with `@ContributesIntoMap` and `@ViewModelKey`, and a screen gets it with `metroViewModel()`.
- `kotlinx-collections-immutable` holds every list in a Contract's State, so Compose can treat the State as stable.
- Turbine backs the ViewModel test helper in `core:testing`, with one Turbine per stream (ADR-0011). It is a test dependency only.

## Consequences
`metrox-viewmodel-compose` takes Metro's version, so it moves with the `kotlin` Renovate group (ADR-0029). `kotlinx-collections-immutable` is still a 0.x release, so an update can change its API.

## Amendment (2026-12-19): ADR-0077
- **A check enforces it.** A Konsist rule (`[AF-UI-…]`) requires that a Contract's State is `@Immutable` and that its
  collection properties are `ImmutableList`, `ImmutableSet` or `ImmutableMap`.
- **A stability configuration file,** applied by build-logic to every Compose module, declares these stable:
  `core:model`'s types, `kotlin.time.Instant` and kotlinx-datetime's date types. `core:model` is compiled without
  Compose, so without the file rows that take its types never skip.
- **`kotlinx-collections-immutable` stays.** Google's stability guidance (December 2026) warns against swapping
  `List` for `ImmutableList` by reflex. Here a State holds small collections, and long lists come through Paging.
