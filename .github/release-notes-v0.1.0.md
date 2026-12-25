The first release of JSP-MileageTracker: a mileage log for Android, Windows, macOS and Linux, in Finnish and English. Everything stays on the device, without an account, network connections or location tracking.

## What it does

- **Journeys** with odometer readings, business or private use, and warnings about gaps, overlaps and the same journey twice.
- **Compensation** by your own rates per kilometre, for all vehicles or for one, with the days they are in force.
- **Totals** of a month or a year, and CSV for a spreadsheet.

## Installation

| Device | File |
| --- | --- |
| Windows 10 or 11 | `JSP-MileageTracker-0.1.0-windows-x64.zip`: extract it and start `JSP-MileageTracker.exe` |
| macOS, Apple Silicon | `JSP-MileageTracker-0.1.0-macos-arm64.dmg` |
| Debian, Ubuntu | `mileage-tracker_0.1.0_linux-x64.deb` |
| Other Linux | `JSP-MileageTracker-0.1.0-linux-x64.tar.gz` |
| Android 8.0 or later | the `.apk` file: open it on the phone |

Windows and macOS warn about an unknown publisher, because the packages are not signed with a certificate that they know. See the [README](https://github.com/JSP-IT/mileage-tracker#installation).

## Good to know

- The application does not know the official rates. Enter and check them yourself.
- The phone and the computer do not share a log yet, and a CSV file cannot be imported back. On a computer, copy `mileage.db` for a backup.
- Tested automatically on Linux and on an emulated Android phone. On Windows and macOS, only that the packaged application starts.
