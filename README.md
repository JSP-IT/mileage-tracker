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
- **Importing journeys from CSV**, with a look at the result first. Mistakes and journeys that are in the log already are
  told, and what was paid before stays as it was.
- **A customer and a project** for a business journey, if you want: chosen from a list that you import from a file made
  by another Business Suite application.
- **A backup file** that can be restored on a phone or a computer, after a look at what it has and a choice between
  replacing the log and adding what is missing.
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

| | |
| --- | --- |
| <img src="docs/screenshots/fi/restore-phone.png" alt="Varmuuskopion ja puhelimen tiedot sekä valinta, säilytetäänkö vai korvataanko päiväkirja" width="260"> | <img src="docs/screenshots/fi/import-phone.png" alt="Mitä tiedostosta tuotaisiin, ja rivi, joka jää pois, koska päivää ei ole" width="260"> |
| **Varmuuskopion palauttaminen** | **Matkojen tuonti** |

| | |
| --- | --- |
| <img src="docs/screenshots/fi/project-phone.png" alt="Matkan projektin valinta tuodusta luettelosta" width="260"> | <img src="docs/screenshots/fi/invoices-phone.png" alt="Montako matkaa, asiakasta ja kilometriä laskutukseen menevässä tiedostossa olisi" width="260"> |
| **Projektin valinta** | **Matkat laskutukseen** |

</details>

## Installation

Download the file for your device from the [latest release](https://github.com/JSP-IT/mileage-tracker/releases/latest).
`SHA256SUMS` has the checksums.

| Device | File | How |
| --- | --- | --- |
| Windows 10 or 11 | `…-windows-x64.zip` | Extract it and start `MileageTracker.exe` |
| macOS, Apple Silicon | `…-macos-arm64.dmg` | Drag the application to Applications |
| Debian, Ubuntu | `…_linux-x64.deb` | `sudo apt install ./mileage-tracker_0.2.0_linux-x64.deb` |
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
| Suite-integrated | Partially supported | Installed from the download page of the suite's dashboard. There is no shared sign-in and no data connection. A list of customers and projects can be brought in as a file. |

| | |
| --- | --- |
| Needs a server | No |
| Internet and local network | Not needed |
| Sign-in | None |
| Where the data is | In one file on the device; see [Your data](#your-data) |
| Data this app owns | Vehicles, journeys with their odometer readings, and the rates per kilometre |
| Data owned by others | Customers and projects. This app has a copy of their names, codes and identifiers, and does not change them. |
| Synchronization | None |
| Backup and restore | A file that you save and restore yourself, on a phone and on a computer. Nothing is backed up by itself. See [Backup and recovery](#backup-and-recovery). |

### Several devices

Each device has a log of its own. Journeys that you write on a phone do not appear on a computer by themselves. You can
make a backup on one device and add it to the log of another by hand, but that is not synchronization: changes and
deletions do not follow, and what differs stays as it is on the device.

- Choose **one device for one vehicle**. The warnings about the odometer and about writing a journey twice only know the
  journeys of the same device.
- To move the log to another device, make a backup and restore it there. Do not use the same `mileage.db` from two
  computers at once, for example in a synchronized folder.
- A server of your own for several devices is a possible later project, separate from this application, which would stay
  fully usable without it. It has not been decided or started.

### When something is not available

- **No network**: no effect.
- **The suite's dashboard is away**: no effect; only the download page is there.
- **The phone is lost or broken, or the application is removed**: the journeys on it are lost, except the ones in the
  backups that you have saved elsewhere.
- **An older version opens a newer log or backup**: it refuses and changes nothing. Install the newer version.

### Examples

- **A driver with a phone**: install the APK, add the vehicle and the rate, and write each journey after driving. At the
  end of the month, export the CSV and send it to the bookkeeper.
- **On a computer, with the log on an encrypted drive**: `MILEAGE_TRACKER_DATA=/media/secure/mileage` before starting the
  application.

How the modes work in the whole suite:
[operating modes](https://github.com/JSP-IT/jsp-business-suite/blob/main/docs/operating-modes.md).

## Integrations with other JSP-IT applications

All of them are optional files that you move yourself. The application does not connect to any other application, and has no
sign-in, roles or addresses for it. Business Suite offers it only for download.

| From | What | How |
| --- | --- | --- |
| A Business Suite application that exports `business-suite/project-references`, version 1 | [Customers and projects](#customers-and-projects) to choose from | A JSON file, imported in the settings |
| Any program | [Journeys](#importing-journeys) | A CSV file, imported in the settings |

| To | What | How |
| --- | --- | --- |
| Invoicing | [Journeys for invoices](#journeys-for-invoices) | A JSON file, chosen there when an invoice is made |
| Any program | [Journeys](#csv) | A CSV file |

### Customers and projects

*Settings → Customers and projects → Import a list* reads the file and shows how many customers and projects are new, how many
have changed and how many are in the list already. After that, a business journey has the fields *Customer* and *Project*.
Choosing a project also chooses its customer, if the list tells it.

<img src="docs/screenshots/project-phone.png" alt="Choosing the project of a journey from the imported list" width="260">

- **Who owns them**: the application that made the file. Here they cannot be edited. Correct a name there, and import a new
  list.
- **Importing again** updates names and adds new ones. It removes nothing. *Remove the list* does.
- **A journey keeps the names it was recorded with**, whatever happens to the list or to the other application.
- **Without a list** everything else works as before, and the fields are not shown.
- **Which applications**: the format is meant for Project Management, Customer Management and Timesheet, whose exports are not in a
  published version yet. The tests here read files in the format of the last two.
- Journeys go nowhere from here by themselves. You can save a [file for invoices](#journeys-for-invoices). The customer and the project are in the exported [CSV](#csv), with their
  identifiers. There is no list or total by project in the application.

### Journeys for invoices

When the customer pays for the kilometres, choose the month in *Journeys* and then *Journeys for invoices*. The application tells how many journeys, customers and
kilometres the file would have, and how many business journeys are left out because they have no customer and no project.

<img src="docs/screenshots/invoices-phone.png" alt="How many journeys, customers and kilometres the file for invoices would have" width="260">

Give the file to the one who invoices. In Invoicing, *Add journeys* reads it, shows the journeys of the invoice's customer or project, and makes them rows.

- **In the file**: the day, the places, the purpose, the distance, the customer and the project of each journey, and its permanent identifier.
- **Not in the file**: private journeys, the vehicle, the odometer, the notes, the rates and your compensation. The price for the customer is
  another thing, and is given in Invoicing.
- **Each journey is invoiced once.** Invoicing knows a journey by its identifier and tells on which invoice it is, also when the
  same file or a file of a longer period is chosen again.
- **Nothing comes back**: this application does not know what has been invoiced. If you correct a journey after that, tell the one who invoices.
- The button is shown when there is a list of customers and projects, or a journey of the period has one.

The [CSV file](#csv) goes to a spreadsheet or a bookkeeper, and journeys can be [imported](#importing-journeys) from one,
whichever program made it. The person moves the file; no application sends it to another. The journeys belong to this
application, and a CSV file is a copy: importing adds journeys, and never changes or deletes the ones in the log.

A [one-time transfer to Travel Expenses](docs/data-formats.md#planned-travel-expenses) is planned for later. That
application does not exist yet, and nothing of the transfer has been made.

How the applications of the suite work together:
[app connections](https://github.com/JSP-IT/jsp-business-suite/blob/main/docs/app-connections.md).

## How the compensation is calculated

- Distance × the rate of the day, rounded to a cent for each journey, half a cent upwards. The total is the sum of the
  rounded journeys, so it matches the rows of the CSV.
- A vehicle's own rate comes before the common one.
- **An imported compensation stays as it was in the file.** The rates of the log do not change it, until you open the
  journey and choose *Count it from the rates*.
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

If some journey has a customer or a project, there are five more columns at the end: `Customer`, `Customer ID`, `Project code`,
`Project` and `Project ID`.

### Importing journeys

*Settings → Import journeys from CSV → Choose a file* reads such a file, and also ones from elsewhere. Before anything is added, you see
what would be:

- The columns are recognized by their Finnish or English names, in any order. You can choose the others yourself, and
  change the delimiter and the decimal separator if they were guessed wrong.
- **Rows with mistakes** are left out. Each is told with its line and reason, and the list can be saved as a file.
- **Journeys that seem to be in the log already** are left out, unless you want them.
- **Vehicles** are found by their registration number, or by their name if there is none. The ones that are not in the log
  can be added, or their journeys left out.
- **Compensation**: if the file has one, it stays as it is. Otherwise the rates of the log are used.

<img src="docs/screenshots/import-phone.png" alt="What would be imported from a file, with a row left out because of a day that does not exist" width="260">

The import is written all at once or not at all. [docs/data-formats.md](docs/data-formats.md#journeys-as-csv) has the
columns and what is accepted in them.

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

*Settings → Make a backup* saves one file with all vehicles, journeys and rates, the list of customers and projects, and the
language and the theme. The same
file works on Android, Windows, macOS and Linux.

*Settings → Restore a backup* first checks the whole file and shows what is in it. Nothing changes before you choose:

| | |
| --- | --- |
| **Keep the log and add what is missing** | Nothing on the device is changed or deleted. Left out, with their numbers shown first: records that are there already, journeys that seem to be the same drive, and rates that overlap with one on the device. A vehicle with the same registration number is taken as the same. The list of customers and projects gets the ones that are missing. You are told if the compensation of a journey would change. |
| **Replace the log with the backup** | Everything on the device is deleted, and the records, the language and the theme of the backup take its place. You are asked once more, and can back up the present log first. |

<img src="docs/screenshots/restore-phone.png" alt="What is in a backup and on the phone, and the choice between keeping the log and replacing it" width="260">

On a device with an empty log there is nothing to choose. The restore is written all at once: if it fails, the log is as
it was. A file with a mistake, a damaged one, or one from a later version of the application is not restored at all, and
you are told why.

| | |
| --- | --- |
| **How often** | At least once a month, **somewhere else than on the same device**. The application does not remind you, and nothing is backed up by itself. |
| **Privacy** | The file is not encrypted, and tells where you have been. Keep it as safely as the log. It has no passwords or keys, because the application has none. |
| **Cloud backup** | On Android turned off, so that journeys do not go to a cloud. On a computer, only if you back up the folder yourself. |
| **New device** | Make a backup on the old one and restore it on the new one. Check the journeys before you empty the old one. |
| **Lost or broken device** | Restore your latest backup on another one. What was written after it is lost. |
| **Copying the file `mileage.db`** | Still works on a computer, when the application is closed. |

The CSV is not a backup: it has the journeys of one period, for a spreadsheet or a bookkeeper. The format of the backup is
in [docs/data-formats.md](docs/data-formats.md).

## Not yet

- PDF reports, and totals by customer or project.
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
| `shared` | The model, rules, forms, number formats, CSV in and out, backups and storage. No interface. |
| `ui` | The interface, in Compose Multiplatform. |
| `desktopApp`, `androidApp` | What differs: the start, the file dialogs and the data folder. |

## Licence

[MIT](LICENSE). The libraries of the applications have licences that suit it, mostly Apache License 2.0; CI checks them.
