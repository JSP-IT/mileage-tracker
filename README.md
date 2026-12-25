# JSP-MileageTracker

[![CI](https://github.com/JSP-IT/mileage-tracker/actions/workflows/ci.yml/badge.svg?branch=main)](https://github.com/JSP-IT/mileage-tracker/actions/workflows/ci.yml)
[![Release](https://img.shields.io/github/v/release/JSP-IT/mileage-tracker)](https://github.com/JSP-IT/mileage-tracker/releases)
[![License: MIT](https://img.shields.io/badge/license-MIT-blue.svg)](LICENSE)
![Kotlin](https://img.shields.io/badge/Kotlin-Compose%20Multiplatform-7F52FF?logo=kotlin&logoColor=white)
![Android 8.0+](https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&logoColor=white)
![Windows, macOS and Linux](https://img.shields.io/badge/desktop-Windows%20%7C%20macOS%20%7C%20Linux-lightgrey)

A mileage log for Android, Windows, macOS and Linux: vehicles, journeys, odometer
readings and compensation per kilometre. In Finnish and English. Everything stays on the device: no account, no network
connections and no location tracking.

By JSP-IT Solutions.

![The journeys of a month with their total distance and compensation](docs/screenshots/journeys.png)

## Features

- **Journeys** with a date, places, purpose, business or private use, notes, and a distance that is typed or comes from
  the odometer readings.
- **Warnings before saving**, which you can accept: the same journey twice, a gap or an overlap in the odometer, and a
  distance that differs from the odometer.
- **Compensation rates** with the days they are in force, for all vehicles or for one. A new rate does not change old
  journeys, and you are told if an edit would.
- **Totals** of a month or a year, business and private apart, and their **export as CSV** for a spreadsheet.
- **Deleting** a journey, or everything at once.
- **Light and dark** theme, and an interface that fits both a phone and a computer.

| | | |
| --- | --- | --- |
| <img src="docs/screenshots/journeys-phone.png" alt="The journeys on a phone" width="260"> | <img src="docs/screenshots/journey-phone.png" alt="Adding a journey on a phone" width="260"> | <img src="docs/screenshots/check-phone.png" alt="A question about 12 missing kilometres of the odometer" width="260"> |
| **Journeys** | **Adding a journey** | **A gap in the odometer** |

| | |
| --- | --- |
| ![The rates per kilometre with the days they are in force](docs/screenshots/rates.png) | ![The journeys in the dark theme](docs/screenshots/journeys-dark.png) |
| **Rates** | **Dark theme** |

<details>
<summary>Kuvat suomeksi (in Finnish)</summary>

![Kuukauden matkat, kilometrit ja korvaus](docs/screenshots/fi/journeys.png)

| | | |
| --- | --- | --- |
| <img src="docs/screenshots/fi/journeys-phone.png" alt="Matkat puhelimessa" width="260"> | <img src="docs/screenshots/fi/journey-phone.png" alt="Matkan lisääminen puhelimessa" width="260"> | <img src="docs/screenshots/fi/check-phone.png" alt="Kysymys mittarista puuttuvista 12 kilometristä" width="260"> |
| **Matkat** | **Matkan lisääminen** | **Aukko mittarissa** |

| | |
| --- | --- |
| ![Korvaustasot ja niiden voimassaolo](docs/screenshots/fi/rates.png) | ![Matkat tummalla teemalla](docs/screenshots/fi/journeys-dark.png) |
| **Korvaukset** | **Tumma teema** |

</details>

## Installation

Download the file for your device from the [latest release](https://github.com/JSP-IT/mileage-tracker/releases/latest).
`SHA256SUMS` has the checksums.

| Device | File | How |
| --- | --- | --- |
| Windows 10 or 11 | `…-windows-x64.zip` | Extract it and start `JSP-MileageTracker.exe` |
| macOS, Apple Silicon | `…-macos-arm64.dmg` | Drag the application to Applications |
| Debian, Ubuntu | `…_linux-x64.deb` | `sudo apt install ./mileage-tracker_0.1.0_linux-x64.deb` |
| Other Linux | `…-linux-x64.tar.gz` | Extract it and start `JSP-MileageTracker/bin/JSP-MileageTracker` |
| Android 8.0 or later | `….apk` | Open it on the phone and allow the installation |

The desktop packages have the Java runtime they need. They are not signed with a certificate that Windows or Apple knows:
Windows may ask you to choose *More info → Run anyway*, and macOS to allow the application in *System Settings → Privacy
& Security*. The application is not in Google Play. The release notes tell which key the APK is signed with, and what that
means for updates.

## How the compensation is calculated

- Distance × the rate of the day, rounded to a cent for each journey, half a cent upwards. The total is the sum of the
  rounded journeys, so it matches the rows of the CSV.
- A vehicle's own rate comes before the common one.
- Private journeys have no compensation. Business journeys on a day without a rate are not in the sum, and the
  application says how many there are.

**The application does not know the official rates.** Enter and check them yourself, for example from your tax authority.
The result is not tax advice.

## CSV

One row for each journey, UTF-8. In Finnish with semicolons and decimal commas, in English with commas and decimal
points. Dates are always like `2027-02-19`.

```csv
Date,Vehicle,Plate,From,To,Purpose,Type,Distance km,Odometer start,Odometer end,Rate EUR/km,Compensation EUR,Notes
2027-02-17,Van,ABC-123,Office,"Customer, Newport",Visit for a quote,business,41,48372,48413,0.61,25.01,
```

## Your data

| System | Where it is |
| --- | --- |
| Android | The application's private storage. Not in cloud backups. |
| Linux | `~/.local/share/mileage-tracker` |
| macOS | `~/Library/Application Support/JSP-MileageTracker` |
| Windows | `%LOCALAPPDATA%\JSP-MileageTracker` |

On a computer, the environment variable `MILEAGE_TRACKER_DATA` chooses another folder. For a backup, close the
application and copy the file `mileage.db`. On Android the CSV files are the only copy that you can take for now, and
removing the application deletes the journeys. See [SECURITY.md](SECURITY.md) for how the data is protected.

## Not yet

- PDF reports.
- An optional server of your own, for using the same log on several devices, and the connection to
  [JSP-IT Business Suite](https://github.com/JSP-IT/jsp-business-suite). The records already have permanent identifiers
  and versions for this.
- Measuring a distance by location: only when you start it, with your consent, and without storing the route.
- iOS: see [what it would take](docs/ios.md).

## Building

JDK 21 is enough for the desktop application:

```bash
./gradlew -PdesktopOnly :desktopApp:run
```

With the Android SDK, `./gradlew :androidApp:assembleDebug` builds the APK. See [CONTRIBUTING.md](CONTRIBUTING.md) for
tests and the rest.

| Module | What it has |
| --- | --- |
| `shared` | The model, rules, forms, number formats, CSV and storage. No interface. |
| `ui` | The interface, in Compose Multiplatform. |
| `desktopApp`, `androidApp` | What differs: the start, the file dialogs and the data folder. |

## Licence

[MIT](LICENSE). The libraries of the applications have licences that suit it, mostly Apache License 2.0; CI checks them.
