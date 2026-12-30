# 0080. Motion: Material's springs, a few shared animations, and what stays still

Status: accepted (2026-12-26), amended 2026-12-30 (below)

## Context
The owner wants the best possible UX, with animation where it makes sense, across the whole app. AniHyou, the client
AniKanso follows, is the reference: its spoiler tags grow and fade into their places.

Until now each screen that animated anything picked its own functions and speeds. Most changed at once.

What there is to build on:
- **Material 3's motion scheme** (`MaterialTheme.motionScheme`) is stable. It has six springs: a fast, a default and a
  slow one for what moves or changes size ("spatial"), and the same for colour and transparency ("effects"). Material's
  own components use them. The standard scheme hardly overshoots; the expressive one bounces.
- **"Remove animations" on Android** sets the system's animator duration scale to 0. Compose reads it and ends each of
  its animations at once.
- **On the desktop** Compose reads no such setting.

## Decision
- **The standard scheme, and no speeds of our own.** An animation takes its spec from `MaterialTheme.motionScheme`:
  spatial for what moves or changes size, effects for colour and transparency.
- **`core:designsystem`'s `motion` package** has the app's few patterns:
  - `Appearing`: something comes into a row or a column, and its neighbours make room;
  - `Swapping`: one content fades into another in the same place, such as a placeholder into what has loaded;
  - `unfolding`: a card grows and shrinks as it unfolds;
  - `movingItem`: an item of a lazy list or grid fades in and out, and slides to its new place.
- **What is animated:** a change the user caused or would otherwise miss, where it helps to see what went where.
- **What stays still:**
  - the first content of a screen, which is simply there;
  - values that only refresh, such as a countdown;
  - the size of a page whose content is swapped, which would cut the page off and lose the scroll position;
  - anything that loops, except a progress indicator.
- **Nothing waits for an animation.** A tap works while one runs, and the next change starts from where it is.
- **"Remove animations"** needs no code while an animation is Compose's own. A loop or a delay written by hand has to
  ask for it itself.

## Consequences
- The app moves as Material's components do, and a change of the scheme in `AniKansoTheme` changes it everywhere.
- Tests need no waiting: Compose's test clock runs an animation to its end, and a golden shows the first state.
- On the desktop the animations can't be turned off yet. GNOME's "Animation Effects" setting could be read through the
  settings portal, if someone needs it.
- No dependency is added.
- **Rejected:**
  - The expressive scheme: its bounce suits a few big moments, and this app is mostly lists.
  - Our own durations and easings: a second set beside the one Material's components already use.
  - A crossfade of the whole colour scheme when the theme changes: every frame would recompose the app.

## Amendment (2026-12-27): counts move, and rows on a shared ground don't fade in
- **`Counting`** joins the patterns: a number the user changes with a tap, such as +1 on Home, rises as it goes up and
  sinks as it goes down. It is for such a count only, not for numbers that refresh by themselves.
- **`movingItem(fadesIn = false)`** is for rows that share a ground, such as the blocks of Home. A row that fades in lets
  the page show through its block. Without the fade the rows below uncover it as they slide away.

## Amendment (2026-12-28): a cover flies into the page of its title
- **`CoverFlight`** joins the patterns. The cover of a card that someone opens flies into the page of the title, and Back
  flies it back. It is Compose's shared element transition, with a `CoverFlightLayout` around `NavDisplay`, and
  Navigation 3 runs it along with the change of the screen.
- **Only the opened cover flies.** A title can be in two rows of a screen, and two shared elements with one key don't
  work. So a card gets a key of its own when it is opened, and hands it to the page. A page that a link opened has none,
  and changes the ordinary way.
- **The picture is scaled on its way,** never measured anew, so no size in between is loaded. The page shows the card's
  picture until its own, larger one is there.
- **Every screen fades into the next on the desktop as well.** `NavDisplay` fades on Android, but changes at once on the
  desktop, which leaves a cover no screen to fly from. The app now fades there for 350 ms: half
  of Android's 700, since most changes carry no cover and a mouse is quick, but longer than a cover flies.
- **A page scrolled down past its cover** changes the ordinary way, or the cover would drop in over the bar.
- **Each `CoverImage` of a card can take part, but only an opened one costs anything:** the others get no modifier.

## Amendment (2026-12-30): a toggle pops
- **`popping`** joins the patterns: the icon of an `IconToggle` or a `PillToggle` shrinks and springs back when it is turned
  on or off, such as the heart. It starts from the size it has, so a second tap in between doesn't jump.
