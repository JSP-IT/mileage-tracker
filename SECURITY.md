# Security policy

Please do not open a public issue for a security problem. Report it through GitHub's
[private vulnerability reporting](https://github.com/JSP-IT/mileage-tracker/security/advisories/new) with the version,
the operating system, a description and, if possible, steps to reproduce. Do not include real journeys.

## How the application protects the journeys

A mileage log tells where a person has been and when.

- **No connections:** the application has no network code. The Android application asks for no permissions, so Android
  itself prevents network access, and CI checks that the APK has none.
- **No location:** the application does not read the location of the device.
- **Storage on Android:** in the application's private storage, left out of cloud backups.
- **Storage on a computer:** in a folder that other users cannot open (on Linux and macOS with the mode `0700`, on
  Windows in the user's own `%LOCALAPPDATA%`).
- **Deleting everything** also clears the free space of the database file. Copies made by backups or by the file system
  are outside the application.
- **Backups:** only when the person makes one. The file is not encrypted, and the application says so. A file to be
  restored is limited in size and checked as a whole before anything is written, and the restore is one transaction.
- **List of customers and projects:** a file that the person chooses. It is limited in size and records and checked as a
  whole before anything is written. It has names, codes and identifiers, and nothing is asked from the application that made it.
- **CSV:** a text that a spreadsheet would run as a formula gets an apostrophe in front. An imported file is limited in
  size and rows, every cell is checked, and nothing in it is run.
- **Database:** only bound parameters, and the rules that must always hold are in the database too.
- **Repository:** gitleaks scans the full history on every change, and OSV-Scanner the libraries, next to GitHub's own
  scanning.
- **Packages:** GitHub Actions builds them from the tagged source and publishes their SHA-256 checksums.

The database is not encrypted by the application. Use the encryption of the phone or the computer.
