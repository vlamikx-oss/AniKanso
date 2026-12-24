# 0066. The Outbox: per-field merge, one save per request

Status: accepted (2026-12-12), amended 2026-12-13 by the Verify AniList mutation behaviour with a token ticket,
2026-12-23 by a Rewatch finished on the device and 2026-12-24 by how a flush runs (all below)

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
  Pending edit; a refused token keeps it until the Viewer signs in again; an edit AniList rejects is dropped and the
  entry is restored from AniList (amended below).

## Consequences
A flush costs one read plus one save per edited entry. A sync never overwrites a field with a Pending edit. The rules
that complete an entry or fill its dates belong to the Library, not the Outbox. The library behind the Android
background job is recorded in the library sync's ADR, ADR-0072. Partial updates, the media-id upsert and AniList's own
rewrites on a status change were inferred without a token, and then verified with one (amended below).

## Amendment (2026-12-13): Verify AniList mutation behaviour with a token
Signed-in probes of `graphql.anilist.co`, on a throwaway Library entry, checked what this ADR inferred. All of it held:
- **Partial updates.** An argument left out is left unchanged. That includes one declared in the document but missing
  from the variables, which is how Apollo sends an absent value. An explicit null clears a date.
- **The media-id upsert.** A save by media id with no entry id creates the entry, or updates the one that exists.
- **AniList's rewrites.** Progress reaching the total completes the entry. COMPLETED fills progress and an empty
  `completedAt` (today). REPEATING to COMPLETED adds 1 to `repeat`. PLANNING to CURRENT fills nothing. The save's
  response already replaces these fields locally.
- **Aliases.** A save aliased beside a failing one commits, while the response nulls it. Saves stay one per request.
- **Scores.** When `score` and `scoreRaw` are both sent, `score` wins, so a save carries `scoreRaw` alone.
- **No-op saves.** A save that changes nothing leaves `updatedAt` as it was and posts no list activity.

One fact was wrong: AniList refuses a revoked or malformed token with HTTP 400 and the message "Invalid token", not with
a 401. The Decision now says "a refused token", recognised as ADR-0073 says. A rejected save is a 400 too, so the
Outbox tells failures apart by the error, not the status:
- **A refused token:** HTTP 400, message "Invalid token". The Pending edit waits for the Viewer to sign in again.
- **An entry deleted elsewhere:** a save or delete by its id gets HTTP 400, message "validation", with
  `validation.id` "The selected id is invalid.". This is the deletion made elsewhere, which beats the Pending edit as
  decided above, not a rejected edit.
- **A rejected edit:** any other "validation" error.

## Amendment (2026-12-23): a Rewatch finished on the device
REPEATING to COMPLETED adds 1 to `repeat` on AniList. So a Rewatch finished here shows one more at once, but the count
is no field of the Pending edit: sending it too could count it twice, or look like a Conflict. The save's response brings
AniList's count. Two cases do send the count: one the Viewer typed, and a Rewatch both started and finished before
AniList heard of it, which AniList would not count.

## Amendment (2026-12-24): how a flush runs
- **One at a time.** Whoever asks for a flush during another one waits for that one. It looks again for edits before it
  ends, so none made meanwhile is missed. When a person waits, a flush that runs in the Later lane (ADR-0073) starts
  again in Now. That may send a save twice, which changes nothing.
- **In batches of 50 entries,** the longest waiting first. Each edit is read again just before it is sent, so a flush
  sends what the Viewer sees then.
- **A field edited while its save is on the way** stays pending, with the value that was sent as its base. One set back to
  its old value meanwhile is pending too, because AniList has the new one by then. A new entry deleted while
  its first save is on the way is deleted on AniList next.
- **Every 5xx is a temporary failure,** which stops the flush (ADR-0073). One that is neither temporary, nor a refused
  token, nor a validation error, such as an HTTP 403, keeps that one edit for the next flush, and the others are still
  sent. When it is the read that fails so, everything waits.
- **Conflicts and deletions made elsewhere aren't settled yet.** Until they are, the Viewer's value is sent whatever AniList
  has, a deletion too, and the edit of an entry that was deleted elsewhere waits.
- **When no answer comes,** AniList may have taken the save. So a field set back to its old value stays pending then, and
  a new entry that is deleted then waits to be deleted on AniList too. The app knows this only until it ends: after
  that, a Sync brings back what AniList took.
- **Whoever asks during a flush that ends offline** gets another try, because the network may have returned.
- **A rejected edit of a new entry** removes the entry again: AniList has none to restore it from.
- **A deletion** needs no request when AniList no longer has the entry.
- **A Sync can't undo a save.** What a Sync asked for before AniList answered an edit may be older than that edit. So a
  Sync leaves every entry alone whose edit was answered after it asked.
- **Closing the desktop app's window** hides it at once, and the process stays for up to 5 seconds while edits are sent.
  What is left then goes with the next launch.
- **Notes are cleared with an empty text,** not with a null, which AniList is only known to take for a date.
