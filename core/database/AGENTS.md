# core/database/

The app's one Room database (ADR-0007, ADR-0053). A Feature reads it through its `data` Layer to work offline.

- Entities and DAOs live here, next to `AppDatabase`, because `@Database` has to list them. Only `data`, `core/*` and
  the Composition root import Room (`[AF-ARCH-13]`).
- Write media and people through `CatalogueDao.upsert`, and what Media details alone shows through `upsertDetail`. A
  query that gives out media filters `isAdult = 0 OR :showAdult`.
- Titles, names, scores and `showAdult` follow `ViewerDao.optionValues()`, which has a Guest's too.
- Stale rows are read through `cached`, JSON through `CatalogueSnapshot` or `StoredMediaSection` (ADR-0065, `CacheTtl`).
- `library_entry` includes the Viewer's Pending edits: write it through `library`'s stores, never around them (ADR-0066).
- A paged list is a `CatalogueList` under a `pagedListLabel` (ADR-0054); several from one request, `CatalogueListStarts`.
- `PlatformDatabaseBindings` is the only hand-written `actual` (`[AF-DB-01]`). It only decides where the file lives
  (ADR-0050). The offline sample's database is in memory, so it never replaces the live app's cache.

## Who owns a table

Any `data` reads any table. Only the owner's `data` writes it, through a DAO named `XxxWriteDao` (`[AF-ARCH-16]`,
ADR-0067), such as `auth`'s `ViewerWriteDao`. A table named here may not exist yet.

| Owner | Tables |
| :--- | :--- |
| the Catalogue: any `data` | `media`, `person`, `media_detail`, `media_section`, `snapshot`, `paged_list_item`, `remote_keys` |
| `auth` | `viewer` |
| `library` | `library_entry`, `library_media`, `library_media_genre`, `custom_list_membership`, `library_sync`, `pending_edit`, `airing_schedule` |
| `profile` | `favourite`, `favourite_sync`, and `snapshot`'s `viewer:stats` row |
| `notifications` | `notification`, `notification_state` |

A new table joins this list. One other writer exists, the logout wipe: `SessionDataDao.wipe()` deletes the Viewer's
tables and the paged lists, and `resetLists()` the latter at login. `SessionDataDaoTest` fails on a table not listed.

## Migrations

- No build has a destructive fallback (ADR-0078). Room writes each version's schema to `schemas/`: commit it.
- Until `v0.1.0` is tagged the schema stays at version 1 and its file is regenerated. Clear a dev install's data.
- From then on, an entity change raises `SCHEMA_VERSION` and adds an `AutoMigration`, or a `Migration` in
  `Migrations.all` for a rename or a split. A released schema file never changes (`[AF-DB-02]`).
- `MigrationTest` covers a new version by itself. A hand-written migration also gets a test of its data there.

Tests run on real Room in memory (`inMemoryAppDatabase`), and no DAO is faked.
