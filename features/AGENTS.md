# features/

One folder per Feature, with four Layer modules. `features/settings/` is the smallest complete one. Don't copy it:
`scripts/new-feature.sh <name> [--screen <Screen>]` writes the wiring.

## Anatomy

- `api`: `XxxKey` (`@Serializable`, its `@SerialName` is the deep link) and `XxxNavKeySerializers`, which registers
  every key with `subclass(…)` (`[AF-NAV-01]`). Cross-Feature contracts go here too, nothing else (`[AF-ARCH-03]`).
- `domain`: the `XxxRepository` interface and the models. A use case only when it spans repositories or is
  non-trivial, with one `operator fun invoke` (`[AF-DOMAIN-01]`, ADR-0012).
- `data`: `XxxRepositoryImpl`, DTOs and mappers, all `internal` (`[AF-ARCH-10]`), contributed to the graph by Metro.
  A remote data source's method takes a `lane: Lane = Lane.Now` and passes it on with `inLane` (ADR-0073).
- `presentation`: per screen `XxxContract.kt` (State, Event, SideEffect), `XxxViewModel.kt`, `XxxRoute.kt`,
  `XxxScreen.kt`, and an `EntryInstaller` that adds its entry to the navigation. A top-level destination is also
  wired in `app/shared`.
- `testing`: fakes of the `api`, made once another module's test needs one (`[AF-ARCH-09]`).
- To open another Feature, `presentation` puts its NavKey on the back stack, from its `api` alone (`[AF-ARCH-05]`).

## The Contract pattern

- One ViewModel per entry (ADR-0011) extends `core/ui`'s `ContractViewModel`. State is immutable (`[AF-UI-03]`).
- The Screen is stateless: State in, `(Event) -> Unit` out. Previews and tests render the Screen, not the Route.
- The Route gets the ViewModel and collects its side effects once (`[AF-UI-02]`): one-off instructions, such as
  navigate. Data that must survive is State.

## Settings

- Settings that several Features read are `DeviceSettings`, in `settings`'s `api`. A Feature's own stay out of it:
  `discover`'s Anime/Manga switch; `library`'s type, each type's last tab and its sort (ADR-0057).
- The Feature's `data` declares each of its own as a `Setting`, under a stored name no other Feature uses and that never
  changes, such as `discover_type`. It keeps them in the one `SettingsStore`, behind a `domain` interface.

## Tests and strings

- `domain`, `data`: common tests with fakes, the shared ones in `core/testing` (`[AF-TEST-01]`).
- `presentation`: a ViewModel test, a common UI test of the Screen, and a Roborazzi test with accessibility
  checks in `src/androidHostTest/`, its goldens in `presentation/screenshots/`.
- Coverage: 70% of `domain`, `data` and the ViewModels (`koverVerifyCoverage`).
- Strings: `src/commonMain/composeResources/values/strings.xml` (`[AF-L10N-02]`, `docs/TRANSLATING.md`).
