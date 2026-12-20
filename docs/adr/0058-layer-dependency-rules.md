# 0058. The Layer dependency table

Status: accepted (2026-11-22), by ticket 15; amended 2026-12-20 by the Spec assembly ticket (below). It records the module rules the checks enforce; ADR-0043 and ADR-0013 hold two of them.

## Context
Each `[AF-ARCH-…]` failure cites an ADR, but the table of which module may depend on which lived only in the blueprint, which doesn't ship with the template.

## Decision
| Module | May depend on |
| :--- | :--- |
| `app:shared` | every Feature's `api`, `data` and `presentation`, every core module. It is the Composition root |
| `app:android` | `app:shared`, `core:designsystem` |
| `app:desktop` | `app:shared`, `core:designsystem`, `core:common` |
| `features:x:api` | `core:navigation`, `core:model`, `core:common` |
| `features:x:domain` | `core:common`, `core:model`. Never an `api` (ADR-0043) |
| `features:x:data` | its own `domain` and `api`, `core:network`, `core:database`, `core:datastore`, `core:di`, `core:common`, `core:model`, `core:sample` (only for its sample bindings, `[AF-ARCH-17]`) |
| `features:x:testing` | its own `api`, `core:model`, `core:common`. Only test source sets depend on it (`[AF-ARCH-09]`) |
| `features:x:presentation` | its own `domain` and `api`, other Features' `api`, `core:designsystem`, `core:ui`, `core:resources`, `core:navigation`, `core:di`, `core:common`, `core:model` |
| `core:navigation` | `core:di` |
| `core:designsystem` | `core:resources` |
| `core:ui` | `core:designsystem`, `core:resources`, `core:common`, `core:model` |
| `core:network`, `core:database` | `core:common`, `core:di`, `core:model` |
| `core:datastore` | `core:common`, `core:di` |
| `core:sample` | `core:model` |
| `core:common`, `core:model`, `core:di`, `core:resources` | no project module |
| `core:testing` | any core module, from test source sets only |

- `data` and `presentation` may also see `core:common` and `core:model`, which the blueprint's table left out. Their `domain` already gives them `core:common`, and the types a cross-feature contract shares live in `core:model` (ADR-0043), so forbidding either would only force workarounds.
- No core module depends on a Feature or an app module.
- A `domain` imports no Compose, Metro, Android, Ktor, Apollo or Room. The graph can't see libraries, so `:architecture-tests` checks the imports.
- Everything a `data` Layer declares at the top level is `internal` or `private`. Metro's `generateContributionProviders` lets the graph see internal contributions, so other modules only see the `domain`'s interfaces.
- `*Dto` types live in `data`, and ViewModels in `presentation`.
- Only `data`, `core:*` and the Composition root import Apollo, Ktor or Room (ADR-0026).

`assertModuleGraph` checks the table over the main configurations of every module (`commonMain`, `androidMain` and `jvmMain`, `api` and `implementation`, plus the app modules' `api` and `implementation`). `:architecture-tests` checks the bullets (ADR-0036).

## Consequences
A new dependency between modules starts with a change to this table and to the rules in `build-logic`'s `ModuleGraphRules.kt`. `docs/RULES.md` names the rule each row maps to.

## Amendment (2026-12-20): Spec assembly
The v1 spec adds modules and two shared kinds of code, so the table above gains these rows and dependencies:
- **`core:ui` gains `core:model`.** The media UI that five Features share lives there: the Standard and Compact items,
  the poster and catalogue cards, and the score display. `core:designsystem` stays free of `core:model`.
- **`core:network` and `core:database` gain `core:model`.** The card values (`MediaCard`, `PersonCard`) live in
  `core:model`. `core:network` maps the shared card fragments to them, and `core:database`'s Catalogue upsert maps
  them to entities. Neither depends on the other.
- **`core:sample`,** the Offline sample's invented catalogue (ADR-0070), depends only on `core:model`. A `data` Layer
  uses it only for its sample bindings, and `[AF-ARCH-17]` keeps it out of `presentation`.
- **`features:x:testing`** holds a Feature's `api` fakes (ADR-0078). It depends on its own `api`, `core:model` and
  `core:common`, and only test source sets may depend on it (`[AF-ARCH-09]`).
- **`features:x:api` gains `core:common`,** because contracts such as `ViewerOptions.update` fail with `AppError`.
