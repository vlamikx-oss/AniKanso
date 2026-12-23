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

The app downloads the data it shows, and nothing else, from the service it displays:
Like any web server, that service sees your device's IP address when the app asks it for data. The app sends no
identifier of you or of your device.

**Report a problem**, in the settings, opens GitHub's bug form in your browser. Its link holds the app's version and your
device and system, such as "Google Pixel 8, Android 16", so that the form is already filled in. You can change them
before you send the form. A report you send is a public issue.

## Permissions

On Android the app asks for two permissions:

- **Internet access**, to download that data;
- **View network connections**, to know when the network is back.

## Changes

A change to this policy is a commit to this file, so its history shows every version.
