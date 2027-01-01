Mileage Tracker 0.3.0 makes a file of the journeys for customers and projects, and Invoicing 0.3.0 or later makes invoice rows of it.

## Added

- **Journeys for invoices**: the business journeys of a month or a year that have a customer or a project can be saved as a file for Invoicing, where a person chooses them for an invoice and gives the price of a kilometre. Before saving, the application tells what the file has, and how many business journeys are left out because they have neither. The file does not have the vehicle, the odometer, the notes, the compensation or private journeys. The format is `business-suite/customer-journeys`, version 1. The application still connects to nothing.

## Updating

Your journeys, rates and settings stay: they are in the same place as before. The database does not change from 0.2.0. From 0.1.1 or older it is updated at the first start, and an earlier version does not open it after that.

- **Android and DEB**: the new version installs over the earlier one.
- **Windows and macOS**: replace the earlier program.

## Installation

| Device | File |
| --- | --- |
| Windows 10 or 11 | `MileageTracker-0.3.0-windows-x64.zip`: extract it and start `MileageTracker.exe` |
| macOS, Apple Silicon | `MileageTracker-0.3.0-macos-arm64.dmg` |
| Debian, Ubuntu | `mileage-tracker_0.3.0_linux-x64.deb` |
| Other Linux | `MileageTracker-0.3.0-linux-x64.tar.gz` |
| Android 8.0 or later | the `.apk` file: open it on the phone |

Windows and macOS warn about an unknown publisher, because the packages are not signed with a certificate that they know. See the [README](https://github.com/JSP-IT/mileage-tracker#installation).

## Good to know

- The application does not know the official rates. Enter and check them yourself.
- The phone and the computer do not share a log, but a backup made on one can be restored on the other.
- Tested automatically on Linux and on an emulated Android phone. On Windows and macOS, only that the packaged application starts.
