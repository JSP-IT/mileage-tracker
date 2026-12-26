The application is now called **Mileage Tracker**, and **Ajopäiväkirja** when its language is Finnish. Before it was JSP-MileageTracker. Nothing else in the application has changed, and updating is optional.

## Updating

Your journeys, rates and settings stay: they are in the same place as before.

- **Android and DEB**: the new version installs over the earlier one.
- **Windows and macOS**: the program has a new file name, so the earlier one stays beside it. Delete it after installing.

## Installation

| Device | File |
| --- | --- |
| Windows 10 or 11 | `MileageTracker-0.1.1-windows-x64.zip`: extract it and start `MileageTracker.exe` |
| macOS, Apple Silicon | `MileageTracker-0.1.1-macos-arm64.dmg` |
| Debian, Ubuntu | `mileage-tracker_0.1.1_linux-x64.deb` |
| Other Linux | `MileageTracker-0.1.1-linux-x64.tar.gz` |
| Android 8.0 or later | the `.apk` file: open it on the phone |

Windows and macOS warn about an unknown publisher, because the packages are not signed with a certificate that they know. See the [README](https://github.com/JSP-IT/mileage-tracker#installation).

## Good to know

- The application does not know the official rates. Enter and check them yourself.
- The phone and the computer do not share a log yet, and a CSV file cannot be imported back. On a computer, copy `mileage.db` for a backup.
- Tested automatically on Linux and on an emulated Android phone. On Windows and macOS, only that the packaged application starts.
