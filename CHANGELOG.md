# Changelog

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/), and the project follows
[Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]

### Added

- Backups that can be restored, on Android and on computers: one file with all vehicles, journeys and rates, and the
  language and the theme. Before restoring, the application checks the whole file, shows what is in it, and asks whether
  to replace the log or to add what is missing. If restoring fails, the log stays as it was.
- [docs/data-formats.md](docs/data-formats.md) describes the backup file.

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
