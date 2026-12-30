# AniKanso

The shared vocabulary of AniKanso: the parts the app is built from and how they relate.

## Structure

**Feature**:
A vertical slice of user-facing functionality, split into the four Layers.
_Avoid_: module (a feature spans several modules), screen

**Layer**:
One of a Feature's four parts: `api`, `domain`, `data`, `presentation`.
_Avoid_: tier

**Presentation layer**:
The Layer that holds a Feature's screens, ViewModels and Contracts.
_Avoid_: ui layer (`ui` names the shared core module, not a Feature Layer)

**Composition root**:
The single place that sees every Feature and assembles them into the running app.
_Avoid_: main module, root graph

**Desktop shell**:
The desktop-only frame around the shared app: its window, menu bar and remembered window placement.
_Avoid_: desktop wrapper, window chrome

**Offline sample**:
A build of the app that runs on invented data with a made-up Viewer logged in. It never calls AniList and never touches the live app's data (ADR-0070).
_Avoid_: demo mode, mock mode, offline mode (offline behaviour of the live app comes from the Room cache)

**Template version**:
The template release and commit a project was initialized from, recorded in `.template-version`. Template updates merge from there (ADR-0025).
_Avoid_: base version, upstream version

## Presentation

**Contract**:
The State, Event and SideEffect types that one screen's ViewModel exchanges with its UI.
_Avoid_: MVI model, screen model

**Side effect**:
A one-off instruction from a ViewModel to its UI, such as navigate or show a snackbar. It never carries data that must survive.
_Avoid_: event (that's UI → ViewModel), action, effect

**Use case**:
Domain logic that spans several repositories or is non-trivial on its own. Code that only passes a call through to a repository is not a use case.
_Avoid_: interactor

## Releases

**Version code**:
The integer that identifies a release to stores. It always follows the version formula.
_Avoid_: build number

**Smoke test**:
A short run of a packaged build, as a Guest against live AniList, proving that what a release ships starts and talks to AniList. It is skipped while AniList isn't answering, except before a release (ADR-0060).
_Avoid_: end-to-end test, UI test, sanity check

## AniList

**Viewer**:
The AniList user logged in to the app. There is at most one.
_Avoid_: account, me, current user

**Guest**:
Someone using the app with no Viewer logged in. A Guest sees only the Catalogue, never adult content.
_Avoid_: anonymous user, logged-out user

**Session**:
The Viewer's login on this device. It begins at login and ends at logout. It lapses when AniList stops accepting it, a
year after login or once the Viewer revokes AniKanso on AniList. A lapsed Session keeps the Viewer's Library and
Pending edits until the same Viewer logs in again.
_Avoid_: token, auth, account, sign-in

**Setting**:
A choice kept on this device, the same for the Viewer and a Guest, such as the theme or the list layout. It stays
after logout.
_Avoid_: preference, config

**Viewer option**:
A choice saved in the Viewer's AniList account, which the app follows: the title and name languages, the Score format
and whether adult content shows. Unlike a Setting, it changes only online and leaves the device at logout.
_Avoid_: AniList setting, account setting, user option

**Library**:
The Viewer's anime and manga lists on AniList.
_Avoid_: list, collection, MediaList

**Library entry**:
One media in the Library, with its status, progress and score.
_Avoid_: list entry, media list

**Custom list**:
A list the Viewer named on AniList. A Library entry can be in any number of them as well as having its status; one
hidden from status lists shows only in its Custom lists.
_Avoid_: tag, folder, collection, shelf

**Rewatch**:
Watching a completed anime again, or rereading a completed manga. A Library entry counts the rewatches the Viewer
finished.
_Avoid_: repeat (AniList's word), rerun

**Score format**:
How the Viewer scores on AniList: out of 100, out of 10 with one decimal, out of 10, five stars or three smileys. It
changes how scores show, never the scores themselves.
_Avoid_: score type, rating scale

**Advanced scores**:
The scores a Viewer can give an entry's sections, such as Story or Visuals, when they turned that on at AniList and
score out of 100 or out of 10 with one decimal. The entry's score becomes the mean of those that aren't 0.
_Avoid_: sub-scores, categories

**Caught up**:
A Library entry being watched or read whose progress has reached every episode aired so far, or the known total. A
manga is caught up only at its known total, since AniList doesn't know when chapters come out.
Home shows the anime that are caught up and still airing under Airing.
_Avoid_: up to date, not behind

**Continue**:
The Library entries being watched, read, rewatched or reread that aren't Caught up: what the Viewer can pick up now.
Home shows them in three sections: Continue watching, New episodes (the airing anime) and Continue reading.
_Avoid_: watching, current, in progress (those name statuses)

**Pending edit**:
A change to a Library entry made in the app that AniList doesn't have yet. A Library entry has at most one.
_Avoid_: unsynced change, queue item, draft

**Outbox**:
Where Pending edits wait until AniList has them.
_Avoid_: queue, sync queue

**Conflict**:
A field of a Library entry changed both in a Pending edit and on AniList since the edit began.
_Avoid_: sync error, clash

**Sync**:
Bringing the app's copy of the Viewer's data in step with AniList: sending the Pending edits, then fetching what
changed there.
_Avoid_: refresh (reloading what one screen shows), update

**Lane**:
How urgent a request to AniList is. Now is what a person waits for, and it goes first; Later is automatic work, which
waits while little of the rate limit is left (ADR-0073).
_Avoid_: priority, queue

**Stats**:
AniList's figures about the Viewer's Library, per media type: totals, how entries spread over scores, formats,
statuses and years, and the genres, tags, staff, voice actors and studios with the most titles. AniList works them out;
the app shows them. A title has Stats too: its rankings, and how many people have it in each status and gave it each
score.
_Avoid_: statistics (in UI copy), analytics

**Catalogue**:
The public AniList data anyone can browse: media, characters, staff and studios.
_Avoid_: cache, browse data

**Chart**:
A ranked list of Catalogue media of one type that answers a fixed question, such as Trending or Top 100, or lists one
Season: the seasonal chart.
_Avoid_: ranking, top list

**Season**:
A quarter of the anime year (Winter, Spring, Summer or Fall) with its year, as AniList files anime. Only anime have
Seasons.
_Avoid_: cour (a broadcast run of about 12 episodes)

**Recommendation**:
A title AniList's users suggest to people who liked another title, ranked by their votes. The app only shows them.
_Avoid_: suggestion, similar titles, related (those are AniList's relations: sequels, adaptations and the like)

**Theme song**:
An anime's opening or ending, with its title, artists and the episodes it plays over, as AnimeThemes.moe lists it
(ADR-0079).
_Avoid_: theme (the app's colour scheme), OP/ED (in UI copy), soundtrack

**Favourite**:
A media, character, staff member or studio the Viewer marked on AniList, kept in the order the Viewer chose.
_Avoid_: like, star, bookmark

**Inbox**:
The AniList notifications the app keeps: about media and the Viewer's own submissions to AniList, never social ones
(likes, replies, follows, forum). The Viewer has seen the ones that came before the Viewer last opened it.
_Avoid_: notifications (those are what the app posts on the device), feed, activity

**Airing notification**:
What the app posts on the device when an episode of a Library anime airs.
_Avoid_: alert, reminder, AniList's airing notification (an Inbox item)
