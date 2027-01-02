# Privacy policy

**The app collects no data.** It has no analytics, no telemetry, no crash reporting, no advertising and no accounts
(ADR-0018). Nothing you do in the app is sent to its developers or to anyone else.

## What stays on your device

- **Settings**, such as the theme you chose.
- **A cache of what the app downloaded**, so that it works offline.
- **Logs** of warnings and errors, in the system log of Android (logcat) or in the console on Linux. They stay on the
  device.

On Android, uninstalling the app deletes them. On Linux they stay in your home folder, under `anikanso` in
`~/.local/share`, `~/.config` and `~/.cache` (or where `XDG_DATA_HOME`, `XDG_CONFIG_HOME` and `XDG_CACHE_HOME`
point); delete those folders to remove them.

## What goes over the network

The app downloads the data it shows, and nothing else, from the service it displays. The still of a trailer comes from
the site that hosts the video, YouTube or Dailymotion, when you open the page of a title that has one.
The openings and endings of an anime come from AnimeThemes.moe, which the app asks with the number AniList gives the
anime, when you visit or refresh its page.
Like any web server, each of them sees your device's IP address when the app asks it for data. The app sends no
identifier of you or of your device.

**Report a problem**, in the settings, opens GitHub's bug form in your browser. Its link holds the app's version and your
device and system, such as "Google Pixel 8, Android 16", so that the form is already filled in. You can change them
before you send the form. A report you send is a public issue.

## Permissions

On Android 12 and later:

| Permission | Why |
|---|---|
| `INTERNET` | To download what the app shows, and to sync your list when you are logged in. |
| `ACCESS_NETWORK_STATE` | To know whether there is a network, so that the app syncs once it is back. |
| `POST_NOTIFICATIONS` | To tell you that an episode aired, or that AniList has news for you. The app asks you once, after your first sync. This version posts about episodes alone. |
| `RECEIVE_BOOT_COMPLETED` | To go on syncing every 6 hours after the device restarts, while you are logged in. |
| `WAKE_LOCK` | To keep the device awake until such a sync is done. |
| `FOREGROUND_SERVICE` | Comes with the Android library that runs the background sync. The app doesn't use it. |

Android grants all of them without asking you, except `POST_NOTIFICATIONS`. On Linux there is nothing to grant.

## Changes

A change to this policy is a commit to this file, so its history shows every version.
