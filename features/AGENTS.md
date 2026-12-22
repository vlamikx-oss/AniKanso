# features/

One folder per Feature, `features/<name>/`, each with four Layer modules. `features/settings/` is the smallest
complete one. Don't copy it by hand: `scripts/new-feature.sh <name> [--screen <Screen>]` writes the wiring.

## Anatomy

- `api`: `XxxKey` (`@Serializable`, its `@SerialName` is the deep link) and `XxxNavKeySerializers`, which registers
  every key with `subclass(…)` (`[AF-NAV-01]`). Cross-Feature contracts go here too, nothing else (`[AF-ARCH-03]`).
- `domain`: the `XxxRepository` interface and the models. A use case only when it spans repositories or is
  non-trivial, with one `operator fun invoke` (`[AF-DOMAIN-01]`, ADR-0012).
- `data`: `XxxRepositoryImpl`, DTOs and mappers, all `internal` (`[AF-ARCH-10]`), contributed to the graph by Metro.
  A remote data source's method takes a `lane: Lane = Lane.Now` and passes it on with `inLane` (ADR-0073).
- `presentation`: per screen `XxxContract.kt` (State, Event, SideEffect), `XxxViewModel.kt`, `XxxRoute.kt`,
  `XxxScreen.kt`, and an `EntryInstaller` that adds its entry to the navigation.

## The Contract pattern

- The ViewModel extends `ContractViewModel` from `core/ui`; one ViewModel per entry (ADR-0011).
- The State and its collections are immutable (`[AF-UI-03]`).
- The Screen is stateless: State in, `(Event) -> Unit` out. Previews and tests render the Screen, not the Route.
- The Route gets the ViewModel and collects its side effects once, with `CollectSideEffects` (`[AF-UI-02]`).
- A side effect is a one-off instruction, such as navigate or show a snackbar. Data that must survive is State.

## Navigating to another Feature

Depend on its `api` from your `presentation` and put its NavKey on the back stack. Never depend on its `domain`,
`data` or `presentation` (`[AF-ARCH-05]`). A new top-level destination is wired in `app/shared`.

## Tests

- `domain` and `data`: common tests with fakes, never mocks (`[AF-TEST-01]`); shared fakes are in `core/testing`.
- `presentation`: a ViewModel test, a Compose UI test of the Screen (common, headless on the JVM), and a Roborazzi
  screenshot test with accessibility checks in `src/androidHostTest/`.
- Goldens are in `presentation/screenshots/`: `./gradlew recordRoborazziAndroidHostTest`, then review the diff.
- Coverage: 70% of the lines of `domain`, `data` and the ViewModels (`./gradlew koverVerifyCoverage`).

## Strings

Each module keeps its own strings in `src/commonMain/composeResources/values/strings.xml` (ADR-0015), never in code
(`[AF-L10N-02]`). A new language needs Android's side too (`[AF-L10N-01]`, `docs/TRANSLATING.md`).
