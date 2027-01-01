# Changelog

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/), and the project follows
[Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]

## [0.3.0] - 2027-01-01

### Added

- **Journeys for invoices**: the business journeys of a month or a year that have a customer or a project can be saved as a file for
  Invoicing, where a person chooses them for an invoice and gives the price of a kilometre. Before saving, the application tells what the
  file has, and how many business journeys are left out because they have neither. The file does not have the vehicle, the odometer, the
  notes, the compensation or private journeys. The format is `business-suite/customer-journeys`, version 1. The application still connects to nothing.

## [0.2.0] - 2027-01-01

### Added

- Backups that can be restored, on Android and on computers: one file with all vehicles, journeys and rates, and the
  language and the theme. Before restoring, the application checks the whole file, shows what is in it, and asks whether
  to replace the log or to add what is missing. If restoring fails, the log stays as it was.
- Journeys can be imported from a CSV file with Finnish or English column names. The application first shows what would be
  added, the rows with mistakes, the journeys that are in the log already and the vehicles that are not. A compensation in
  the file stays as it was, even if the rates of the log differ, and an imported journey shows it.
- A business journey can have a customer and a project. They are chosen from a list that is imported from a file, in the
  common format of the Business Suite applications (`business-suite/project-references`, version 1). The journey keeps the
  names it was recorded with. The list is optional, and the application still connects to nothing.
- Customers and projects are in the backup, whose format is now version 3, and in five new columns of the CSV, which are
  written only when they are needed. Backups and CSV files made before can still be read.
- [docs/data-formats.md](docs/data-formats.md) describes the backup file, the CSV file and the list of customers and
  projects.

### Changed

- The database has a new version, for the compensation of imported journeys and for customers and projects. The
  application updates it by itself. An earlier version of the application does not open it after that.
- In an exported CSV, a text that has an apostrophe before a formula gets another one, so that it can be read back as it was.

## [0.1.1] - 2026-12-26

### Changed

- The app is called **Mileage Tracker**, and **Ajopäiväkirja** when its language is Finnish. Before it was JSP-MileageTracker. The journeys and
  settings stay where they are, and the update installs over the earlier one on Android and with the DEB package. On Windows and macOS the
  program has a new file name: delete the old one after installing.

- The README tells which operating modes there are, what using several devices means today, and how to take a backup and
  what happens if a phone is lost.

## [0.1.0] - 2026-12-25

### Added

- Android and desktop applications with the same interface and rules, in Finnish and English, light and dark.
- Vehicles, and journeys with a date, places, purpose, business or private use, distance, odometer readings and notes.
- Warnings before saving: the same journey twice, a gap or an overlap in the odometer, and a distance that differs from
  the odometer.
- Compensation rates per kilometre with the days they are in force, for all vehicles or for one.
- Totals of a month or a year, and their export as CSV.
- Packages for Windows, macOS and Linux, and an APK for Android.
- Everything is kept on the device in SQLite. No network connections, no location and no Android permissions.
