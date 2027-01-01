# Instructions for developers and AI agents

Mileage Tracker is a mileage log for Android, Windows, macOS and Linux (Kotlin Multiplatform, Compose Multiplatform,
SQLite). It is one of the Business Suite apps.

## Build and test

```bash
MILEAGE_TRACKER_DATA=/tmp/mt ./gradlew -PdesktopOnly :desktopApp:run   # with a separate database
./gradlew -PdesktopOnly ktlintCheck :shared:jvmTest :desktopApp:test checkLicences
./gradlew :androidApp:phoneDebugAndroidTest                            # on an emulated phone
./gradlew -PdesktopOnly screenshots                                    # after a change to the interface
```

JDK 21 is needed, and the Android SDK for the Android application. Details: [CONTRIBUTING.md](../CONTRIBUTING.md).

## Lasting rules

- **Works alone**, without the suite, a server or an account.
- **Operating modes**: standalone and offline. **There is no server.** Do not add one, or a sign-in, synchronization or a
  command-line tool, without a decision by the maintainers. A server would be a separate, optional project, and the
  application must stay fully usable without it.
- **No network at all, and no Android permissions**: CI checks the APK. There is no gate for outbound connections and no
  `ISOLATED_MODE`, because nothing connects anywhere. Do not add HTTP code, telemetry, update checks, or content from
  the web.
- **Never send journeys or locations** to third parties, and never record a location without the person starting it.
- **Data**: the app owns vehicles, journeys and rates in its own SQLite file. Customers and projects belong to other apps:
  here is only an imported list to choose from, and the copy that each journey keeps. They are not edited here. No shared database and no two-way
  synchronization. The permanent ids and versions of the records are for a possible later use; keep them.
- **Integrations are optional** and never advertised before they exist. Both are files that the person moves, and their formats belong to
  the suite's contract: the list of customers and projects is read (`business-suite/project-references`), and the journeys for invoices are
  written (`business-suite/customer-journeys`), one way, with the stable ids. Never put the compensation, the vehicle, the notes or private journeys in the latter.
- **Backups**: the person makes and restores them; the CSV is not one, and Android's cloud backup stays off. A restore
  checks everything first and is one transaction. Whatever the database gets must go to the backup too, and the reader
  reads every earlier version: see [docs/data-formats.md](../docs/data-formats.md).
- **CSV**: the format is a contract with other programs, described in the same file. What the application exports it must be
  able to import. An imported compensation never changes by itself.
- **Rules** belong to `shared`, without interface code. Distances are whole metres and money whole cents, never floating
  point. A new rate never changes old journeys without telling.
- **Released versions of the database** in `Schema.kt` are never changed: add the next one.
- **Texts** in Finnish and English, always both, in `Strings.kt`: a missing one does not compile.
- **Accessibility**: large touch targets, descriptions for icons, and never colour alone. Check the light and dark themes,
  and both a phone and a computer.

## In the same change

- Tests for the changed behaviour, and a line under *Unreleased* in [CHANGELOG.md](../CHANGELOG.md).
- When a mode or an integration changes: the README sections *Operating Modes and Deployment Options* and
  *Integrations with other JSP-IT applications* with their tables, and the suite's registry (`internal/modules` in
  [jsp-business-suite](https://github.com/JSP-IT/jsp-business-suite)).
- Commit messages are plain English sentences, with no `Co-authored-by` or AI attribution lines.

## Rules of the whole suite

- [New app checklist](https://github.com/JSP-IT/jsp-business-suite/blob/main/docs/new-app-checklist.md)
- [Operating modes](https://github.com/JSP-IT/jsp-business-suite/blob/main/docs/operating-modes.md)
- [Data ownership](https://github.com/JSP-IT/jsp-business-suite/blob/main/docs/data-ownership.md)
- [Integration contract](https://github.com/JSP-IT/jsp-business-suite/blob/main/docs/integration.md)
