# features/

One folder per Feature, with four Layer modules. `features/settings/` is the smallest complete one. Don't copy it:
`scripts/new-feature.sh <name> [--screen <Screen>]` writes the wiring.

- `api`: `XxxKey` (`@Serializable`, its `@SerialName` is the deep link) and `XxxNavKeySerializers`, which registers
  every key with `subclass(…)` (`[AF-NAV-01]`). Cross-Feature contracts go here too, nothing else (`[AF-ARCH-03]`).
- `domain`: the `XxxRepository` interface and the models. A use case only when it spans repositories or is
  non-trivial, with one `operator fun invoke` (`[AF-DOMAIN-01]`, ADR-0012).
- `data`: `XxxRepositoryImpl`, DTOs and mappers, all `internal` (`[AF-ARCH-10]`), contributed to the graph by Metro.
  A remote data source's method passes its `lane: Lane = Lane.Now` on with `inLane`, and sends `asViewer` what a Guest
  gets less of (ADR-0073). A `SyncStep` keeps the Viewer's data (ADR-0067). Viewer options come from `ViewerDao`.
- `presentation`: per screen `XxxContract.kt` (State, Event, SideEffect), `XxxViewModel.kt`, `XxxRoute.kt`,
  `XxxScreen.kt`, an `EntryInstaller` for the navigation, and `TestTags` for the smoke test (`docs/RELEASING.md`). A
  top-level destination is also wired in `app/shared`. Open another Feature by its `api`'s NavKey (`[AF-ARCH-05]`).
- `testing`: fakes of the `api`, made once another module's test needs one (`[AF-ARCH-09]`).

**The Contract pattern.** One ViewModel per entry (ADR-0011) extends `core/ui`'s `ContractViewModel`, with an immutable
State (`[AF-UI-03]`). The Screen is stateless, State in and `(Event) -> Unit` out; previews and tests render it, not the
Route. The Route collects the side effects once (`[AF-UI-02]`): one-off instructions. Data that must survive is State.

**The Offline sample** (ADR-0070). `ApolloXxxRemoteDataSource` and `SampleXxxRemoteDataSource` implement `data`'s
`XxxRemoteDataSource` with `@Inject` alone. This class binds one; without it the sample fails (`[AF-NET-02]`):

    @ContributesBinding(AppScope::class) @Inject
    internal class BoundXxxRemoteDataSource(
        buildInfo: BuildInfo, apollo: () -> ApolloXxxRemoteDataSource, sample: () -> SampleXxxRemoteDataSource,
    ) : XxxRemoteDataSource by if (buildInfo.offlineSample) sample() else apollo()

The sample one answers from `SampleData`, which only `data`'s `Sample*.kt` files import (`[AF-ARCH-17]`).

**Settings** several Features read are `DeviceSettings`, in `settings`'s `api`. A Feature's own (ADR-0057) are
`Setting`s of the one `SettingsStore`, in `data` behind a `domain` interface, under unique names that never change.

**Tests** (ADR-0078) use fakes, the shared ones in `core/testing` (`[AF-TEST-01]`). `domain`: common tests. `data`: the
repository on `ScriptedXxxRemoteDataSource` and the virtual clock, the Apollo source on Apollo's test transport.
`presentation`: a ViewModel test, a common UI test of the Screen, and a Roborazzi test with accessibility checks in
`src/androidHostTest/`, its goldens in `presentation/screenshots/`. Coverage: 70% (`koverVerifyCoverage`, ADR-0038).

**A Feature is done** when, besides the root's Definition of done: Works in the Offline sample. Tests per ADR-0078.
