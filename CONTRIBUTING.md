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
```

## Guidelines

- Small pull requests with tests and a line in the changelog.
- Rules belong to `shared`, without interface code. Distances are whole metres and money whole cents: never floating
  point.
- Never change a released version of the database in `Schema.kt`. Add the next one.
- Every text is in `Strings.kt` in both languages. A missing one does not compile.
- When the interface changes, draw the pictures again.
- A new library needs a licence that suits MIT, and a good reason.
- The application must not send journeys or locations to third parties.
