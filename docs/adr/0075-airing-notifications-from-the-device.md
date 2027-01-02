# 0075. Airing notifications come from the device; the Inbox drops social types and AniList's unread count

Status: accepted (2026-12-17), amends ADR-0072; amended 2026-12-20 and 2027-01-02 (three times, below)

## Context
The app keeps airing notifications and AniList's notifications minus the social ones. AniList's live schema
(2026-12-17) and posts by its staff show what the API offers:
- **22 notification types.** 14 are social: follows, follow requests, activity and forum. The other 8 are AIRING, four
  about media (a related media added, a data change, a merge, a deletion) and three about the Viewer's own submissions
  to AniList's database.
- **AIRING items.** Watching entries get every episode and Planning entries the premiere only, with no way to opt out
  per title.
  - Episodes that air at xx:x5 get none, a bug reported since 2023.
  - Duplicates are reported.
  - When an item is created relative to `airingAt` is undocumented.
- **No read state per item.** There is one unread counter, which counts social items too, and only a fetch with
  `resetNotificationCount: true` clears it.
- **No sort and no since-filter.** Items come 50 a page, newest first by convention.

The app already knows when episodes air: `library`'s airing step stores the episodes of Library anime from today to
7 days ahead (ADR-0072). On Android a Sync runs every 6 hours, and the desktop syncs only while it runs (ADR-0071).
Every AniList request goes through one throttle (ADR-0073).

## Decision
- **Airing notifications come from the device.** `notifications` posts one at an episode's `airingAt`. It works from
  the airing episodes that `library:api` exposes with each entry's status and progress. AniList's AIRING items are
  never posted; they appear only in the Inbox.
  - **Who gets one.** Watching and Rewatching entries get every episode, and Planning entries the premiere only.
  - **Never posted:** an episode the Viewer's progress already covers, or an adult title while adult content is off.
  - **Android:** a unique WorkManager one-time job set for the next due `airingAt`. It is replaced whenever the
    episodes change and after each run, and it needs no network.
  - **Desktop:** an in-process timer to the next `airingAt`. ADR-0071's 15-minute check also posts anything due.
  - **Every Sync:** the `notifications` SyncStep runs after the airing step, posts anything due and resets the job or
    timer.
- **Posted once, and only if recent.** A one-row `notification_state` holds the airing "posted through" time and the
  Inbox's "seen at".
  - Login sets "posted through" to now.
  - A run posts the episodes that aired after "posted through", in the last 24 hours, then moves the mark to now.
- **The Inbox keeps the 8 non-social types.** Every fetch sends `type_in` with them and `resetNotificationCount: false`.
  Social items never reach the app, and AniList's counter is neither read nor reset.
  - **When it's fetched.** The `notifications` SyncStep fetches it in the Later lane, walking back to the newest stored
    item, at most 3 pages. Opening the Inbox fetches its first page when the last fetch is over 15 minutes old. There
    is no polling between Syncs.
  - **What's posted.** An item is posted once, when its id first enters `notification`, if it isn't AIRING and was
    created in the last 24 hours. The first fetch after login posts nothing.
  - **The bell** counts the items newer than "seen at". Opening the Inbox moves "seen at" and cancels the posted Inbox
    notifications.
- **Combining.** At most 3 notifications of one kind are posted at once. Past that, one combined notification opens
  Home (airing) or the Inbox.
- **One posting seam.** `notifications:api` declares `SystemNotifier` (post, cancel, cancel all), and only
  `notifications` posts. The Composition root implements it:
  - **Android:** `NotificationManagerCompat` with two channels, "Airing" and "Inbox". A tap is a `PendingIntent` for
    the `anikanso://app/…` link that `DeepLinkCodec` makes from the target NavKey.
  - **Desktop:** `org.freedesktop.Notifications`, as ADR-0071 describes.
  - **Logout** cancels every notification through it. The Offline sample binds one that posts nothing.

## Considered options
- **AniList's AIRING items as the airing notifications.**
  - They would follow AniList's account switch.
  - But they miss xx:x5 episodes and sometimes come twice.
  - And they arrive with the next Sync, up to 6 hours late on Android, unless the app polls for them.
- **Both sources, matched by media and episode.** On time, with AniList as a backup, but two sources to reconcile for a
  gap the device doesn't have.
- **An exact alarm per episode on Android.**
  - On Android 14+ the Viewer must grant "Alarms & reminders".
  - `USE_EXACT_ALARM` is meant for alarm and calendar apps.
  - An inexact `AlarmManager` alarm is lost at reboot and needs a boot receiver.
- **AniList's unread counter on the bell.**
  - It counts the social items the app drops, so the bell would announce items the Inbox doesn't show.
  - Resetting it when the Inbox opens would mark those items read on AniList's site before the Viewer saw them.
- **Polling the inbox every 15 to 30 minutes** while the app is open costs a rate unit a poll, for items that aren't
  urgent.

## Consequences
- **The app's own switches.** Airing notifications ignore AniList's `airingNotifications` and `notificationOptions`.
  Settings has its own "Airing notifications" and "Inbox notifications" switches. AniList's switches only shape what
  the Inbox lists.
- **Late on an idle phone.** On Android an airing notification can wait for Android's next maintenance window, an hour
  or more overnight.
- **A stale schedule.** The schedule can be 6 hours old, so an episode AniList moved between Syncs still fires at the
  old time.
- **Two counts.** AniList's website keeps its own unread count, which still includes what the Viewer saw in the app.
- **A third WorkManager job (amends ADR-0072).** ADR-0072's 6-hour job no longer carries airing notifications. A third
  unique job, the airing job, joins the Sync and Outbox jobs. It needs no network, is scheduled at login and is
  cancelled at logout.
- **A new Viewer-owned table.** `notification_state` needs an owner and a line in the wipe transaction (ADR-0067).
- **No new dependency.** WorkManager (ADR-0072), dbus-java (ADR-0069) and Coil are already in the app.

## Amendment (2026-12-20): which Inbox items post, and the bell
- **Which Inbox items post.** Only items whose id is above the newest one stored before the walk. Pages fetched again
  after the walk starts over never post. The first fetch after login posts nothing.
- **The bell starts at 0 after login,** because login also sets "seen at" to now. What AniList already holds counts as
  seen.
- **Turning Airing notifications back on** moves "posted through" to now, so no backlog arrives.
- **Adult titles get no large icon** while "Blur adult covers" is on (ADR-0077's blur doesn't apply to a notification).
- **Episodes never notified:** a Planning entry whose premiere had passed before the app learned of it. "· Final
  episode" appears only when the episode count is known.

## Amendment (2027-01-02): when Android asks, and when the channels appear
- **Android 13 and later ask for the permission to post once,** after the first Sync that ends with a Viewer logged in, and
  while the app is in front. By then the Library shows what the notifications would be about. ADR-0057 keeps that it was
  asked, so neither a logout nor a new login asks again. Who allowed it before isn't asked at all, also not after turning
  it off. The Offline sample never asks.
- **The channels are made when a Viewer is logged in,** not with the first notification, so that Android's settings list
  them from the start. A logout leaves them, because they hold the user's own choices for this device.
- **A notification that waits for its cover is dropped** when its Viewer logs out meanwhile. After 10 seconds it is posted
  without the cover.

## Amendment (2027-01-02): runs without a mark, runs while switched off, and the combined notification
- **A run that finds no "posted through" posts nothing** and sets it to now, as a login would have. So no backlog arrives,
  however the mark got lost.
- **A run while Airing notifications are off** still moves the mark. Turning them on moves it once more, so what aired
  between that run and the switch stays silent too.
- **`notification_state` also holds when the Inbox was last fetched,** which opening the Inbox goes by.
- **The combined notification names each anime once,** the first to air first. It has no cover. A later one doesn't replace
  it, because that one is about other episodes.

## Amendment (2027-01-02): what the job and the timer wait for
- **They wait only for an episode that would post:** one the Viewer follows and hasn't watched yet, at the time it airs.
  Any other would wake the phone for nothing. An edit of the entry sets them again, and so does each run, a Sync's too.
- **One that is out and not posted yet is due at once on Android,** at a start of the app say, when a job was lost. It needs
  no network for that, while a Sync stops before it posts if there is none. On the desktop it waits for the launch's Sync,
  which knows what the Viewer watched elsewhere while the app was closed. Without a network the 15-minute check posts it.
- **One run at a time.** The Sync, the job and the timer share one lock, so they never post the same episode twice.
  A job that is replaced while it runs doesn't end its run. Only a logout does.
- **A lapsed Session posts nothing.** The job ends, and the next login sets it and starts anew.
- **A failed run is tried again on Android** after 5 minutes, doubling. The desktop's next check does that there.
- **The timer stands still while the computer is suspended,** and the 15-minute check posts what it is late for.
- **The Offline sample has neither,** and cancels a job that a live build left on the device.
- **How late the job can be.** While the app's process runs, the notification comes to the second. Once Android has ended
  it, Android 16 holds a job that needs no network back until three such jobs of any apps are ready, for up to 31 minutes,
  also on a phone in use. WorkManager has no say in that: its expedited work can't wait for a time. That is still better
  than the next Sync, and it adds to the wait for a maintenance window above. An alarm beside the job would be earlier; it
  stays out until this turns out to bother anyone.
