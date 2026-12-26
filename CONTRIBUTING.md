# Contributing

Bug reports, translations, documentation and code are welcome. Report security problems as [SECURITY.md](SECURITY.md)
tells, not in an issue.

## Development

You need JDK 21, and for the Android application the Android SDK with the platform 37.2. `-PdesktopOnly` leaves the
Android application out, so everything else works without the SDK.

```bash
MILEAGE_TRACKER_DATA=/tmp/mt ./gradlew -PdesktopOnly :desktopApp:run   # with a separate database
./gradlew -PdesktopOnly ktlintCheck :shared:jvmTest :desktopApp:test checkLicences
./gradlew :androidApp:phoneDebugAndroidTest                            # on an emulated phone that Gradle sets up
./gradlew -PdesktopOnly screenshots                                    # the README pictures, in both languages
./scripts/package.sh                                                   # the packages of this operating system, in dist/
```

## Releases

A tag `vX.Y.Z` of the version in `gradle.properties` publishes a release. `CHANGELOG.md` and
`.github/release-notes-vX.Y.Z.md` must have it first. The APK is signed with the key in the repository's secrets
`MILEAGE_TRACKER_KEYSTORE_BASE64`, `MILEAGE_TRACKER_KEYSTORE_PASSWORD`, `MILEAGE_TRACKER_KEY_ALIAS` and
`MILEAGE_TRACKER_KEY_PASSWORD`. Without them it gets a key made for that build only, and says so in its name.

## Guidelines

The lasting rules of the app, for people and for AI agents, are in
[.github/copilot-instructions.md](.github/copilot-instructions.md); [AGENTS.md](AGENTS.md) points to the same file.

- Small pull requests with tests and a line in the changelog.
- Rules belong to `shared`, without interface code. Distances are whole metres and money whole cents: never floating
  point.
- Never change a released version of the database in `Schema.kt`. Add the next one.
- Every text is in `Strings.kt` in both languages. A missing one does not compile.
- When the interface changes, draw the pictures again.
- A new library needs a licence that suits MIT, and a good reason. The applications show `notices/licences.txt`.
- The application must not send journeys or locations to third parties.
