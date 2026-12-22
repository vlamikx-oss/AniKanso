# Translating

The app is written in English, and German is the first translation. Each module keeps its own strings (ADR-0015), so a
translation is a set of small files, one per module, plus a line for Android.

## Where the strings are

| What | File |
| :--- | :--- |
| A Feature's screens | `features/<name>/presentation/src/commonMain/composeResources/values/strings.xml` |
| Strings that several Features share | `core/resources/src/commonMain/composeResources/values/strings.xml` |
| The shared components, such as the login card | `core/designsystem/src/commonMain/composeResources/values/strings.xml` |
| The app shell and the desktop menu bar | `app/shared/src/commonMain/composeResources/values/strings.xml` |
| The app's name on Android | `app/android/src/main/res/values/strings.xml` |
| The store listing | `fastlane/metadata/android/<locale>/` |

The unqualified `values/` folder is English. A translation is the same file in `values-<language>/`, such as
`values-de/` or `values-pt-rBR/`, with the same string names. A string that is missing there falls back to English.

## Adding a language

1. Copy each module's `values/strings.xml` to `values-<language>/strings.xml` and translate the text. Keep the names,
   the placeholders (`%1$s`, `%1$d`) and the plurals' quantities.
2. Add `app/android/src/main/res/values-<language>/strings.xml` with the app's name. AGP writes the Android
   locales into the manifest's `localeConfig`, so Android offers the language in its per-app language settings.
3. Run `./gradlew checkLocales`. It fails with `[AF-L10N-01]` when the Android locales and the Compose locales
   differ, and names the side that lacks the language.
4. Look at the app in the language: switch the device's or the app's language on Android; on the desktop, run
   `JAVA_TOOL_OPTIONS=-Duser.language=<language> ./gradlew :app:desktop:run`. Long words wrap differently, so
   check the screens at phone width too.
5. Optionally translate the store listing: copy `fastlane/metadata/android/en-US/` to the locale's folder.

Screenshot goldens are recorded in English only, so a translation changes no golden.

## Writing strings

- No text in Kotlin code: `./gradlew checkHardcodedStrings` fails with `[AF-L10N-02]`. Put it in the module's
  `strings.xml` and read it with `stringResource`.
- Whole sentences, with placeholders: never glue a sentence together from pieces, because word order differs.
- Plurals with `<plurals>` and `pluralStringResource`, never `if (count == 1)`.
- A `<!-- comment -->` above a string tells translators where it shows, when the name doesn't.

## Weblate

Translations through a hosted Weblate (libre plan) are planned: one component per module, found by the glob
`**/composeResources/values-*/strings.xml`, one more for `app/android/src/main/res/values-*/strings.xml`, and
English as the source. The repository's owner connects it once the repository is public. Weblate then opens pull
requests with the translations, which go through `verify` like any other, so `checkLocales` catches a language that
is missing on one side. Until then, translations come as pull requests by hand, as above.
