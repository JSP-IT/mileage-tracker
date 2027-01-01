Mileage Tracker 0.2.0 has backups that can be restored, an import of journeys, and customers and projects for journeys.

## Added

- Backups that can be restored, on Android and on computers: one file with all vehicles, journeys and rates, and the language and the theme. Before restoring, the application checks the whole file, shows what is in it, and asks whether to replace the log or to add what is missing. If restoring fails, the log stays as it was.
- Journeys can be imported from a CSV file with Finnish or English column names. The application first shows what would be added, the rows with mistakes, the journeys that are in the log already and the vehicles that are not. A compensation in the file stays as it was, even if the rates of the log differ, and an imported journey shows it.
- A business journey can have a customer and a project. They are chosen from a list that is imported from a file, in the common format of the Business Suite applications (`business-suite/project-references`, version 1). The journey keeps the names it was recorded with. The list is optional, and the application still connects to nothing.
- Customers and projects are in the backup, whose format is now version 3, and in five new columns of the CSV, which are written only when they are needed. Backups and CSV files made before can still be read.
- [docs/data-formats.md](https://github.com/JSP-IT/mileage-tracker/blob/v0.2.0/docs/data-formats.md) describes the backup file, the CSV file and the list of customers and projects.

## Changed

- The database has a new version, for the compensation of imported journeys and for customers and projects. The application updates it by itself. An earlier version of the application does not open it after that.
- In an exported CSV, a text that has an apostrophe before a formula gets another one, so that it can be read back as it was.

## Updating

Your journeys, rates and settings stay: they are in the same place as before. The database is updated at the first start, and **an earlier version does not open it after that**: export your journeys to CSV first if you want to be able to go back.

- **Android and DEB**: the new version installs over the earlier one.
- **Windows and macOS**: replace the earlier program.

## Installation

| Device | File |
| --- | --- |
| Windows 10 or 11 | `MileageTracker-0.2.0-windows-x64.zip`: extract it and start `MileageTracker.exe` |
| macOS, Apple Silicon | `MileageTracker-0.2.0-macos-arm64.dmg` |
| Debian, Ubuntu | `mileage-tracker_0.2.0_linux-x64.deb` |
| Other Linux | `MileageTracker-0.2.0-linux-x64.tar.gz` |
| Android 8.0 or later | the `.apk` file: open it on the phone |

Windows and macOS warn about an unknown publisher, because the packages are not signed with a certificate that they know. See the [README](https://github.com/JSP-IT/mileage-tracker#installation).

## Good to know

- The application does not know the official rates. Enter and check them yourself.
- The phone and the computer do not share a log, but a backup made on one can be restored on the other.
- Tested automatically on Linux and on an emulated Android phone. On Windows and macOS, only that the packaged application starts.
