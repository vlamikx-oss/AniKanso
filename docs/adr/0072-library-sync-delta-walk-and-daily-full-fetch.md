# 0072. Library sync: a delta walk, a daily full fetch, WorkManager on Android

Status: accepted (2026-12-13), amended 2026-12-13 by the Library ticket (below), amended 2026-12-17 by ADR-0075, 2026-12-22, twice on 2026-12-23 and on 2026-12-24 (below)

## Context
The Viewer's Library lives in Room (ADR-0065). A Sync brings it in step with AniList: it sends the Outbox first
(ADR-0066), then runs every Feature's SyncSteps in order (ADR-0067). AniList makes a cheap, exact delta impossible:
- It has no change token and no filter on `updatedAt`. `Page.mediaList(userId, sort: UPDATED_TIME_DESC)` does sort
  by it, and without a `type` one walk returns anime and manga together. A walk stops at 5,000 entries, AniList's page
  depth.
- A deleted entry leaves no trace.
- A media changing, such as its episode total or airing status, doesn't touch its entry's `updatedAt`.
- `MediaListCollection` returns a whole list per media type, in chunks of up to 500.

Every request spends the shared rate budget (ADR-0073). On Android the 6-hour Sync and the Outbox's background flush
run with the app closed, and ADR-0066 left the library for that background job to this ADR. The desktop's triggers are
ADR-0071's.

## Decision
- **A delta walk on every Sync.** It walks `Page.mediaList(userId, sort: UPDATED_TIME_DESC)`, 50 entries a page, both
  media types at once. It stops once it passes the newest `updatedAt` stored last time. That is AniList's clock, so
  the device's plays no part. Usually it is one request.
- **A full fetch sometimes.** It is `MediaListCollection(userId, type, perChunk: 500)` for each media type, and it
  runs:
  - at login;
  - when the last full fetch is more than 24 hours old;
  - on a Sync a person started: pull-to-refresh, Ctrl+R or "Sync now";
  - when the delta walk would pass 5,000 entries.

  Only the full fetch removes entries AniList no longer has, after checking the ones it didn't receive (amended
  below). An entry with a Pending edit is left to the Outbox's rules (ADR-0066). The full fetch also refreshes the
  card fields of every Library media.
- **Where the walk stops.** A one-row `library_sync` table, owned by `library`, holds the newest `updatedAt` seen and
  the time of the last full fetch. It is written in the same transaction as the entries, so a Sync stopped halfway
  never moves the marker past entries it didn't store. The logout wipe clears it.
- **One Sync at a time.** A trigger that comes during a Sync books one follow-up Sync, which merges every such
  trigger. The follow-up counts as a person's if any of them was, and does a full fetch if any of them asked for one.
  An automatic trigger during a Sync is dropped, because that Sync is already fetching.
- **A failed Sync** stops at the first temporary failure: no network, or AniList not answering (ADR-0073).
  - When one step's own request is rejected, that is logged and the next step runs.
  - There is no retry loop inside a Sync. The triggers retry it, and the network coming back also starts a Sync when
    the last one failed.
  - An automatic Sync fails silently. One a person started shows a snackbar with the reason and Retry: "Couldn't sync.
    You're offline", "Couldn't sync. AniList isn't answering" or "Couldn't sync".
- **Android's triggers.**
  - Every cold start, and every return to the foreground once the last Sync in this process is more than 15 minutes
    old. That time is kept in memory, as on the desktop (ADR-0071).
  - A unique periodic WorkManager job every 6 hours. It is scheduled at login, keeping an existing one, and cancelled
    at logout (ADR-0069). It needs a connected network and nothing else, so the Inbox's notifications don't wait for
    a charger. Airing notifications have a job of their own (ADR-0075). A temporary failure returns `retry()`.
  - Pull-to-refresh.
- **The Outbox's background flush** (ADR-0066) is a unique one-time WorkManager job.
  - It is queued whenever a Pending edit is written.
  - It needs a connected network and backs off exponentially.
  - It calls `LibraryOutbox.flush()`, which finds nothing when the app has already sent everything.
  - It isn't expedited work, which Android rations; while the app is open, the app flushes the Outbox itself.
- **WorkManager.** `androidx.work:work-runtime` is added in the Composition root's Android side.
  - It starts on demand with a `WorkerFactory` from the Metro graph, and the manifest removes its default initializer.
  - Each worker calls the same Sync runner as the in-process triggers, so "one Sync at a time" covers both.

## Considered options
- **A full fetch on every Sync** is the simplest: deletions show after one Sync. But it rewrites every Library row and
  downloads a few hundred KB each time, on an API that already runs degraded.
- **A full fetch only at login and on a person's Sync** would leave a deletion made elsewhere showing indefinitely.
- **JobScheduler directly.** WorkManager is built on it and adds unique work, backoff and a test harness.
- **AlarmManager** is exact but costs battery, and exact alarms need a permission. Nothing in the Sync needs that
  exactness.

## Consequences
- **Delays.** A deletion on another device shows within a day, or at once after a pull-to-refresh. Between
  pull-to-refreshes, the card fields of Library media are at most a day old; the airing step keeps the next episodes
  current.
- **A new Viewer-owned table.** `library_sync` needs an owner and a line in the wipe transaction (ADR-0067).
- **Android only.** WorkManager is Android-only, so the desktop's runtime image doesn't change.
- **An extra Sync.** A cold start soon after the 6-hour job ran syncs again, for about 5 rate units.

## Amendment (2026-12-13): Library
Probes of `graphql.anilist.co` without a token, on three public Libraries, showed how `MediaListCollection` groups
entries:
- An entry in a Custom list comes back twice or more: in its status group and in each Custom list's group.
- An entry hidden from status lists comes back only in its Custom lists' groups. One hidden and in no Custom list
  would not come back at all, so the full fetch would delete it and the next delta walk, which does return it, would
  add it again, Sync after Sync. This case couldn't be checked without a token.
- A Viewer who splits Completed by format gets one group per format.

So the full fetch:
- sends `forceSingleCompletedList: true`, loops while `hasNextChunk` is true and deduplicates entries by entry id;
- reads the entries it didn't receive with `Page.mediaList(userId, mediaId_in)`, 50 a request, one rate unit each.
  It deletes only those AniList doesn't return. Usually there are none, so there is no request.

Both walks also carry each media's `genres` and `synonyms` for the Library's filters and search: about 17% more than
the card fields alone. A 3,500-entry Library's full fetch is about 8 requests and 410 KB compressed.

## Amendment (2026-12-22): how a Sync ends
- **A refused token** stops a Sync, as a temporary failure does: the later steps would be refused too. So does a Session
  that ends or lapses while a step runs.
- **A step that throws** counts as rejected, so a bug in one Feature's step doesn't keep the others from running.
- **A Sync has finished** unless a temporary failure or a logout stopped it, and the time it did is what the
  triggers count from. One that a refused token stopped counts too: only a new login helps, and
  that starts a Sync of its own.
- **Whoever started a Sync** can stop waiting for it, such as a screen that closes. It runs on, because others may wait
  for the same one.

## Amendment (2026-12-22): how a full fetch ends
- **The entries are stored first,** as soon as both types are here, and the ones AniList didn't list are asked about
  after that. An entry that AniList then returns is stored too, because it may have changed.
- **The time of the last full fetch moves only once that check is done.** When the check fails, the daily full fetch is as
  due as it was, so a deletion made elsewhere never waits for a second day. The very first full fetch sets the time
  with its entries.
- **An entry the app can't read,** such as one with a status it doesn't know, isn't stored, but it isn't deleted either.
  An answer that lacks its list is a failure, not an empty Library.
- **It is always asked as the Viewer.** AniList answers a Guest too, without the private entries, and those would look
  deleted. So once the Session lapses, the requests that are left aren't sent (ADR-0073), and nothing is removed.
- **It stores nothing for a Viewer who logged out meanwhile:** each transaction first checks that the `viewer` row is
  still theirs.
- **One entry for each media.** When a media was removed and added again between two chunks, the newer entry stays.

## Amendment (2026-12-23): how a delta walk ends
- **It stops at the first entry older than the marker,** the newest `updatedAt` stored. One exactly as old is read
  again, because another entry may have changed in the same second. An entry whose time AniList doesn't know is older
  than any marker. With no marker, after a full fetch of an empty Library, it walks to the last page.
- **Each page is stored as it comes,** and the marker moves in the last page's transaction. A walk that stops halfway
  keeps its entries, and the next one starts again from the newest.
- **After AniList's 100th page,** with no older entry found, the same Sync runs the full fetch, which moves the marker.
  AniList's word that no page follows isn't trusted there, since none can.
- **The marker never moves back,** such as when the newest entry was deleted. Only a full fetch that got to its end can
  lower it.
- **A full fetch sets the marker back by as long as it took.** An anime can change after its answer came, and a manga
  after that but before its own did. A marker at the manga's change would hide the anime's from the next walk. Only that
  length comes from the device's clock, never the time.
- **A full fetch whose check fails leaves the marker too.** An entry it couldn't ask about may have changed before the
  newest one it stored did, and the next delta walk has to reach it.
- **A page that lacks an entry, or whether more pages follow, is a failure:** the walk would pass a change it didn't
  store.
- **A deletion while a walk is between two pages** moves the later entries up, so the walk can miss one. The daily full
  fetch brings it.

## Amendment (2026-12-23): how the triggers run
- **Returning to the foreground** is the whole app's, not one Activity's, so a rotation isn't a return. AndroidX's
  `ProcessLifecycleOwner` tells it, from `androidx.lifecycle:lifecycle-process`. AndroidX libraries already brought it
  in; `app:shared` now declares it. Its version has to match the Lifecycle that the template uses, so it is in
  `gradle/libs.versions.toml` (ADR-0029). Counting started Activities ourselves would redo what it does, its wait for a
  rotation included.
- **A cold start is the first return.** WorkManager can start the process with no screen, and then the first return
  follows the 15-minute rule too.
- **No Sync finished yet** counts as due, on a return and at the desktop's 15-minute check. So the check tries a failed
  launch Sync again.
- **The network returning** waits for a Sync that still runs, which may have begun without a network and be about to fail.
- **Knowing whether there is a network** is `Connectivity` in `core:common`. Android follows the default network and asks
  for the `ACCESS_NETWORK_STATE` permission, which Android grants without asking anyone. An app that Android
  itself keeps off the network, as it does in the background from Android 15 on, counts as offline. So coming back to the
  app retries a Sync that failed there, whatever the 15-minute rule says. The desktop follows its own requests
  (ADR-0071).

## Amendment (2026-12-23): how the 6-hour job runs
- **The first run comes 6 hours after the job is scheduled.** WorkManager would otherwise run it at once, next to the
  Sync that the login, or the start of the app, brings.
- **Every start of the app with a Viewer logged in schedules it too,** keeping the one that is there. So it comes back
  when it was lost, and an update from a version without it gets it.
- **Only a temporary failure returns `retry()`.** A refused token, a rejected step and a lapsed Session return
  `success()`: trying again sooner would change nothing. The retries back off from 5 minutes, doubling.
  WorkManager's default of 30 seconds is shorter than the pause that the throttle makes after a failure, from 2 to 30
  minutes (ADR-0073), so a retry would only keep the device awake until the pause ends.
- **A run that finds a Guest cancels the job.** Logging out does so already, unless the app dies halfway through it.
- **The Offline sample has no job,** and cancels one that a live build left on the device.
- **`work-testing` runs on Robolectric** (ADR-0078), so host tests drive the job and its worker.

## Amendment (2026-12-24): how the Outbox's job runs
- **It waits a minute.** The app itself sends an edit 3 seconds after the last one (ADR-0066). WorkManager would run the
  job at once, and so send the first of five quick edits by itself.
- **An edit that finds the job scheduled leaves it as it is.** So does a start of the app or a new login with edits still
  waiting; without the job, they schedule it.
- **Its retries back off from 5 minutes,** as the 6-hour job's do and for the same reason.
- **Only a temporary failure returns `retry()`.** A lapsed Session returns `success()`, and the next login sends what
  waits. A run that finds a Guest cancels the job.
- **The Offline sample has no job.** Its edits last until the app ends.
