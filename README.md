# Mileage Tracker

[![CI](https://github.com/JSP-IT/mileage-tracker/actions/workflows/ci.yml/badge.svg?branch=main)](https://github.com/JSP-IT/mileage-tracker/actions/workflows/ci.yml)
[![Release](https://img.shields.io/github/v/release/JSP-IT/mileage-tracker)](https://github.com/JSP-IT/mileage-tracker/releases)
[![License: MIT](https://img.shields.io/badge/license-MIT-blue.svg)](LICENSE)
![Kotlin](https://img.shields.io/badge/Kotlin-Compose%20Multiplatform-7F52FF?logo=kotlin&logoColor=white)
![Android 8.0+](https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&logoColor=white)
![Windows, macOS and Linux](https://img.shields.io/badge/desktop-Windows%20%7C%20macOS%20%7C%20Linux-lightgrey)

A mileage log for Android, Windows, macOS and Linux: vehicles, journeys, odometer
readings and compensation per kilometre. In Finnish, where the app is called *Ajopäiväkirja*, and in
English. Everything stays on the device: no account, no network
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
| Windows 10 or 11 | `…-windows-x64.zip` | Extract it and start `MileageTracker.exe` |
| macOS, Apple Silicon | `…-macos-arm64.dmg` | Drag the application to Applications |
| Debian, Ubuntu | `…_linux-x64.deb` | `sudo apt install ./mileage-tracker_0.1.1_linux-x64.deb` |
| Other Linux | `…-linux-x64.tar.gz` | Extract it and start `MileageTracker/bin/MileageTracker` |
| Android 8.0 or later | `….apk` | Open it on the phone and allow the installation |

The desktop packages have the Java runtime they need. They are not signed with a certificate that Windows or Apple knows:
Windows may ask you to choose *More info → Run anyway*, and macOS to allow the application in *System Settings → Privacy
& Security*. The application is not in Google Play. The release notes tell which key the APK is signed with, and what that
means for updates.

## Operating Modes and Deployment Options

Mileage Tracker works on its own on one device, without Business Suite, a server or an account. That is the
default and the only way to use it now.

| Mode | Support | In this app |
| --- | --- | --- |
| Standalone | Supported | The default. Install the application on a phone or a computer. |
| Server | Not supported | There is no server, and none has been decided. See [several devices](#several-devices). |
| Local | Not applicable | Meant for applications that run in a browser. This one is installed; see Offline. |
| Offline | Supported | Always offline. The Android application asks for no permissions, so Android gives it no network access. |
| Isolated | Not applicable | A setting for servers. This application never opens a network connection, so there is nothing to turn off. |
| Headless | Not supported | Journeys are written on the screen, and there is no command-line tool. |
| Suite-integrated | Partially supported | Installed from the download page of the suite's dashboard. There is no shared sign-in and no data connection. |

| | |
| --- | --- |
| Needs a server | No |
| Internet and local network | Not needed |
| Sign-in | None |
| Where the data is | In one file on the device; see [Your data](#your-data) |
| Data this app owns | Vehicles, journeys with their odometer readings, and the rates per kilometre |
| Synchronization | None |
| Backup and restore | On a computer, copy the file. **On a phone there is no backup that can be restored.** See [Backup and recovery](#backup-and-recovery). |

### Several devices

Each device has a log of its own. Journeys that you write on a phone do not appear on a computer, and two logs cannot be
combined. The CSV file cannot be imported.

- Choose **one device for one vehicle**. The warnings about the odometer and about writing a journey twice only know the
  journeys of the same device.
- To move the log from one computer to another, copy the file `mileage.db`. Do not use the same file from two
  computers at once, for example in a synchronized folder.
- A server of your own for several devices is a possible later project, separate from this application, which would stay
  fully usable without it. It has not been decided or started.

### When something is not available

- **No network**: no effect.
- **The suite's dashboard is away**: no effect; only the download page is there.
- **The phone is lost or broken, or the application is removed**: the journeys on it are lost. Only the CSV files that
  you have saved elsewhere are left.
- **An older version opens a newer log**: it refuses and changes nothing. Install the newer version.

### Examples

- **A driver with a phone**: install the APK, add the vehicle and the rate, and write each journey after driving. At the
  end of the month, export the CSV and send it to the bookkeeper.
- **On a computer, with the log on an encrypted drive**: `MILEAGE_TRACKER_DATA=/media/secure/mileage` before starting the
  application.

How the modes work in the whole suite:
[operating modes](https://github.com/JSP-IT/jsp-business-suite/blob/main/docs/operating-modes.md).

## Integrations with other JSP-IT applications

There are none now. The application does not connect to any other application, and has no sign-in, roles or settings for
it. Business Suite offers it only for download.

The [CSV file](#csv) goes out only, for a spreadsheet or a bookkeeper. For example, CSV and Excel Toolbox opens it like
any CSV file, but neither application has a special format for the other. The journeys belong to this application, and
a CSV file is a copy: changes in it do not come back.

How the applications of the suite work together:
[app connections](https://github.com/JSP-IT/jsp-business-suite/blob/main/docs/app-connections.md).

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

On a computer, the environment variable `MILEAGE_TRACKER_DATA` chooses another folder. See [SECURITY.md](SECURITY.md) for
how the data is protected.

### Backup and recovery

| | Computer | Android phone |
| --- | --- | --- |
| **Backup** | Close the application and copy `mileage.db` | None that can be restored. Export the CSV of each month and keep it elsewhere. |
| **Restore** | Close the application and put the file back | Not possible: the CSV cannot be imported |
| **Cloud backup** | Only if you back up the folder yourself | Turned off, so that journeys do not go to a cloud |
| **New device** | Copy the file | Android can copy the data straight from the old phone when you set up the new one. This has not been tested, so export the CSV first, and check the journeys before you empty the old phone. |
| **Lost or broken device** | Restore your copy | The journeys are lost; the CSV files that you saved are left |

**On a phone, export the CSV at least once a month** and save it somewhere else than on the phone. It has every journey
with its rate and compensation, which is what a bookkeeper needs, but it is not a backup of the application.

## Not yet

- PDF reports.
- A backup file that can be restored on a phone.
- Using the same log on several devices, and a data connection to
  [Business Suite](https://github.com/JSP-IT/jsp-business-suite). Both would need a server, which would be a
  project of its own and has not been decided. The records have permanent identifiers and versions, so that it is
  possible, but nothing uses them for this now.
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
