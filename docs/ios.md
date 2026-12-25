# iOS: what it would take

There is no iOS application yet. This is an estimate of the work, not a promise.

**What is ready.** The modules `shared` (rules, storage, CSV) and `ui` (the whole interface) have only common Kotlin code
in them. The libraries they use, Compose Multiplatform, `androidx.sqlite` with its bundled SQLite and `kotlinx-datetime`,
also support iOS.

**What is needed**

1. The targets `iosArm64` and `iosSimulatorArm64` in both modules.
2. An iOS version of `Platform`: the version, the language, and saving a file through the system's share or file dialog.
3. An Xcode project that shows the interface, opens the database in the application's own folder, leaves it out of iCloud
   backups and protects it while the phone is locked.
4. The accessibility of the interface tried with VoiceOver.
5. A macOS runner in CI for the build and the tests on a simulator.
6. An Apple Developer Program membership, signing and the App Store's privacy details for distribution.

Measuring a distance by location would need its own iOS code and its own permission text.
