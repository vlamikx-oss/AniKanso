# 0066. The Outbox: per-field merge, one save per request

Status: accepted (2026-12-12), amended 2026-12-13 by the Verify AniList mutation behaviour with a token ticket,
2026-12-23 by a Rewatch finished on the device and 2026-12-24 by how a flush runs, by how Conflicts end and by a
Rewatch picked by mistake (all below)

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

## Amendment (2026-12-24): how Conflicts end, and what the Viewer is told
- **When both changed at the same time, the Viewer's edit wins.** AniList tells its times in whole seconds, its clock
  too, so the comparison is only that exact.
- **An entry added on both sides** is compared with no entry. A field that has what every new entry has, such as no score,
  was nobody's choice there, so the Viewer's value is no Conflict. The status always is somebody's choice.
- **A deletion isn't lost to the app's own save.** When the entry is deleted here while its save is on the way, AniList can
  have the save later than the deletion was made. So only a change that this device hasn't heard of counts as one.
- **A save that got no answer is no Conflict.** AniList may have taken it, even after the Viewer's next edit. So a value
  that this device sent without hearing back counts as its own, as long as the app runs.
- **When AniList rejects an edit** of which some fields lost as well, the Viewer is only told that it couldn't be saved.
- **An entry that the app can't read,** such as one with a status it doesn't know, can't be compared. Its edit is sent as
  it is.
- **The app offers to do it again.** When the Viewer's values lost, "Use mine" makes a new edit of them on top of
  AniList's, except of a field they have edited again. "Add back" adds an entry that was removed elsewhere as a new one,
  with the Viewer's values. "Remove anyway" deletes an entry that a later change had kept. All three are ordinary Pending
  edits. What was dropped is kept in the message alone, so it is gone once the message is.
- **All the Conflicts of a flush are one message,** also when the flush fails after them.
- **Every snackbar goes through one channel,** `AppMessages` in `core/ui`, and one host in the Composition root. A message
  shows only while a window is visible and is never stored. One posted while none is counts as dismissed. A failure that
  is posted again takes the place of the first, and a message about a screen goes when that screen is closed.

## Amendment (2026-12-24): a Rewatch picked by mistake
The edit sheet takes back what a status pick filled in when the Viewer picks another in the same opening. A completed
entry that was set to Rewatching by mistake and back to Completed keeps its count here. If AniList has heard of the
Rewatch meanwhile, it would add 1. So that is a third case in which the count is sent: the one it had before.

## Amendment (2026-12-25): an add never replaces an entry that nobody here has seen
The device may not know of an entry that AniList has: the Library was never fetched, or another device added it since the
last Sync. An add went over such an entry when that one was older, as any later edit does. But the Viewer hadn't chosen
to change it, so this amends "An entry added on both sides":
- **AniList's entry wins every Conflict with an add,** however old it is. A field that has what every new entry has is
  still no Conflict. When the status loses, so does what a status fills in: the progress, the count and the dates.
- **The Viewer is told** that the title was already in the Library, once per title, also when both entries say the same.
  When values of theirs lost, "Use mine" puts those on top.
- **An add is known by its missing base,** not by the missing entry id: a Sync before the flush brings the id.
- **Removing what was only added here never deletes AniList's entry.** If a Sync or a flush has found that one meanwhile,
  it comes back, and the message about a lost deletion offers "Remove anyway".
- **An undo of an add deletes only the entry that this add made.** That is known when AniList had none just before, and
  answered with what was added and no more. Any other entry may be another device's, so it stays. The app remembers the
  ones it made until it ends, which is longer than an undo is offered.
- **When the app can't read the entry that is there,** the add is dropped like a rejected edit, not sent.
- **An add that got no answer isn't such an entry** when AniList has just what was sent. The app knows that only until it
  ends. After that, a value edited since then can lose too, and the Viewer is told.
