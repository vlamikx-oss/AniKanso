# 0066. The Outbox: per-field merge, one save per request

Status: accepted (2026-12-12)

## Context
AniKanso is offline first (ADR-0065): an edit to a Library entry is written to Room at once and sent to AniList later.
AniList has no conditional update and keeps no trace of a deletion. Its rate limit of 30 a minute counts every
top-level field of a request, and one failing field nulls every aliased field in the response. Batching queued saves as
aliases saves round trips but no rate-limit budget, and one rejected edit hides the results of the others. Sending a
queued edit blindly would overwrite a newer change made on another device. `ToggleFavourite` flips a favourite, and no
mutation sets one, so a replayed toggle can flip it the wrong way.

## Decision
- Only Library entry writes go through the Outbox: every field of the edit sheet, adding and removing. Favourites and
  the Viewer's AniList settings are online-only: applied at once, rolled back on failure, unavailable offline.
- A Library entry is keyed by its media id and has at most one Pending edit. A new edit merges into it field by field;
  a Pending edit equal to AniList's last state is dropped. Each field keeps its base, the Viewer's value and the time
  it was edited.
- A flush first reads the entries it will send, in one `Page.mediaList(userId, mediaId_in)`. Then it sends one
  `SaveMediaListEntry` per request carrying only the Pending edit's fields: by entry id once known, by media id for the
  first save, scores as `scoreRaw`. Per field, AniList still at the base takes the Viewer's value; a third value is a
  Conflict, won by the later of the edit time (corrected by the clock offset from AniList's `Date` header) and the
  entry's `updatedAt`. The save's response replaces every field not edited again meanwhile.
- A deletion made elsewhere beats a Pending edit. A Pending delete loses to a change made elsewhere after it.
- A flush runs 3 seconds after the last edit, and at once when the app goes to the background, the network returns, a
  sync starts or the Viewer logs out; on Android also from a unique background job. A temporary failure keeps the
  Pending edit; a 401 keeps it until the Viewer signs in again; an edit AniList rejects is dropped and the entry is
  restored from AniList.

## Consequences
A flush costs one read plus one save per edited entry. A sync never overwrites a field with a Pending edit. The rules
that complete an entry or fill its dates belong to the Library, not the Outbox. The library behind the Android
background job is recorded in the library sync's ADR, ADR-0072. Partial updates, the media-id upsert and AniList's own
rewrites on a status change were inferred without a token; they are verified before the spec is final, and this ADR is
revisited if one turns out false.
