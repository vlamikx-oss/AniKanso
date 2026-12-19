# 0026. Coil 3 for images

Status: accepted (2026-11-03), amended 2026-11-14 by ADR-0040, amended 2026-11-16 on where the image loader is set up,
amended 2026-12-19 by ADR-0077 and by the Template residue ticket (below)

## Context
Images on Android and desktop, sharing the Ktor stack.

## Decision
Coil 3.6.3 + `coil-network-ktor3`.

The Composition root sets up the one image loader. Putting Coil on the shared Ktor client needs both libraries, and no other module may see both: `core:network` has no UI library, and the design system and the Presentation layers have no network library.

## Consequences
Image loading stays in designsystem and presentation only. They show images and never see the network stack.

`app:shared` imports Ktor for that one binding. The rule that keeps Ktor imports inside `data` and `core:*` exempts the Composition root.

The alternative was to build the loader in `core:designsystem`. That would have made the design system depend on an HTTP client. The owner left the choice to the implementer of ticket 02 on 2026-11-16.

## Amendment (2026-12-19): ADR-0077
- **Caches.** The loader keeps Coil's cache sizes. On the desktop its disk cache lives in `AppDirs.cache/images`, not
  in Coil's default `/tmp/coil3_disk_cache`, which every Coil app shares and a reboot wipes.
- **One cover component.** A component in `core:designsystem` draws every AniList image:
  - it picks the stored size from the drawn width;
  - it draws the colour placeholder;
  - it blurs adult covers.

  ADR-0077 has the rules.

## Amendment (2026-12-19): Template residue
- **Coil is Ktor's only user.** AniList has no REST API, so the shared Ktor client now serves pictures alone, trimmed
  to what they need (ADR-0031). Coil stays on it rather than on its OkHttp fetcher, which would put the binding in
  platform source sets.
- **`[AF-ARCH-13]` narrows for Ktor.** Ktor is imported only in `core:network` and the Composition root, no longer in a
  Feature's `data` Layer or another `core:*` module: there, it could only mean a REST call AniList doesn't offer.
  Apollo and Room keep their places.
