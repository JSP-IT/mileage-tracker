# File formats

## Backup

*Settings → Make a backup* writes one JSON file, `mileage-backup-2027-02-19.json`, in UTF-8. It is meant for restoring
into Mileage Tracker. Numbers are whole: metres, whole kilometres of the odometer, and ten-thousandths of a euro.

```json
{
"format":"jsp-it/mileage-tracker-backup",
"version":2,
"created":"2027-02-19",
"app":"0.2.0",
"settings":{"language":"en","theme":"system"},
"vehicles":[
{"id":"6f0c…","name":"Van","plate":"ABC-123","archived":false,"version":1}
],
"rates":[
{"id":"91aa…","vehicleId":null,"from":"2027-01-01","until":null,"perKmTenThousandths":5500,"version":1}
],
"journeys":[
{"id":"c2d4…","vehicleId":"6f0c…","date":"2027-02-17","origin":"Office","destination":"Customer, Newport","purpose":"Visit for a quote","kind":"business","meters":41000,"odometerStart":48372,"odometerEnd":48413,"notes":"","version":1}
]
}
```

| Field | Content |
| --- | --- |
| `format` | Always `jsp-it/mileage-tracker-backup` |
| `version` | The version of the format, now 2 |
| `created`, `app` | The day, and the version of the application that made the file |
| `settings` | Optional. `language`: `fi`, `en` or empty for the device's own. `theme`: `system`, `light`, `dark` or empty |
| `vehicles` | `name` 1–80 characters, `plate` 0–20, `archived` |
| `rates` | `vehicleId` or null for all vehicles, `from`, `until` or null, `perKmTenThousandths` 1–1,000,000 (5500 is 0.55 €/km) |
| `journeys` | `vehicleId`, `date`, `origin` and `destination` 1–120 characters, `purpose` 0–200 (required for `business`), `kind` `business` or `private`, `meters` 1–10,000,000, `odometerStart` and `odometerEnd` 0–9,999,999 or both null, `notes` 0–1,000 |
| `recordedCents`, `recordedPerKmTenThousandths` | Only in imported business journeys: the compensation in cents that came from the file, 0–100,000,000, and its rate or null. Since version 2 |
| `id`, `version` of a record | The permanent identifier, 1–100 characters and unique in its list, and how many times the record has been saved |

Dates are like `2027-02-17`, from the year 1990 to 2099. The compensation of other journeys is not in the file,
because it is counted from the distance and the rates, which are. A test restores a backup into an empty installation and compares every record and
every compensation.

### What is checked

The whole file is checked before anything is written, and one mistake is enough to refuse it: a missing or impossible
value, an identifier twice, a vehicle that is not in the file, or two rates in force on the same day. The largest file is
20 MB, with 50,000 journeys, 1,000 vehicles and 1,000 rates. The application does not write a file that it could not
restore; a log longer than that must be backed up by copying `mileage.db`.

### Later versions of the format

- **A later version is refused** by an application that does not know it, with the advice to update. The `version` is
  raised when an older application would lose something important by leaving out what it does not know.
- **Earlier versions are always read.** A test has a file of version 1. Version 2 added the compensation of imported
  journeys: without it, the rates of the log would change what had been paid.
- **Unknown fields** of a known version are left out, and the preview names them, for example `journeys.colour`. So a field
  that can be left out without harm can be added without a new version.
- Nothing about customers or projects is in the file now. References to them would be fields of a journey, with a new
  version of the format.

## Journeys as CSV

The application writes this file from *Journeys → Export CSV* and reads it in *Settings → Import journeys from CSV → Choose a file*. What it
writes it can read, and every journey comes back with its compensation. Other programs can write the same format.

The first row has the names of the columns, and each of the others is one journey. The order of the columns is free, and
unknown columns are left out. Upper and lower case, spaces and marks in the names do not matter: `Distance (km)` is
`Distance km`, and `€` is `EUR`.

| English | Finnish | Also | Needed | Content |
| --- | --- | --- | --- | --- |
| `Date` | `Päivä` | `Päivämäärä`, `Pvm` | Yes | `2027-02-17`, `17.2.2027` or `17/02/2027`, from 1990 to today |
| `Vehicle` | `Ajoneuvo` | `Car`, `Auto` | One of these, or chosen for the rest in the preview | Name, at most 80 characters |
| `Plate` | `Rekisteritunnus` | `Registration number`, `Rekisterinumero` | 〃 | At most 20 characters. `ABC-123`, `abc 123` and `ABC123` are the same |
| `From` | `Mistä` | `Origin`, `Lähtöpaikka` | Yes | 1–120 characters |
| `To` | `Minne` | `Destination`, `Määränpää` | Yes | 1–120 characters |
| `Purpose` | `Tarkoitus` | | For business journeys | At most 200 characters |
| `Type` | `Laji` | `Kind`, `Tyyppi` | If the column is there | `business`, `työ`, `työajo`, `työmatka`, `private`, `yksityinen` or `yksityisajo`. Without the column, every journey is for business |
| `Distance km` | `Matka km` | `Distance`, `Matka`, `Kilometres`, `Kilometers`, `Kilometrit`, `Km` | Yes, or both readings | 0.001–10,000, at most 3 decimals |
| `Odometer start` | `Mittari alussa` | `Odometer at start` | Both or neither | Whole kilometres, 0–9,999,999 |
| `Odometer end` | `Mittari lopussa` | `Odometer at end` | 〃 | Not less than the start |
| `Rate EUR/km` | `Korvaus EUR/km` | `Euros per kilometre`, `Euroa kilometriltä` | No | 0–100, at most 4 decimals |
| `Compensation EUR` | `Korvaus EUR` | `Compensation`, `Korvaus` | No | 0–1,000,000, at most 2 decimals. Empty or zero for private journeys |
| `Notes` | `Muistiinpanot` | | No | At most 1,000 characters |

**The file.** UTF-8, with or without a byte order mark. A file that is not UTF-8 is read as Windows-1252, which Excel can
write. At most 5 MB and 10,000 journeys. The delimiter is a semicolon, a comma or a tab. A cell with the delimiter, a
quotation mark or a line break is in quotation marks, and a quotation mark in it is doubled (RFC 4180). A row with more
cells than there are names is a mistake, because then its cells are not where the names say.

**Numbers** have no units. The decimal separator is a comma or a point, the same in the whole file, and it is found from
the numbers. If they do not tell, it is a point in a file with commas between the columns, and otherwise a comma. Spaces
between thousands are fine. `1.234,5` is understood, but `1.234` in a file with decimal commas is not guessed: it is told
as a mistake. The one who writes the file avoids this by leaving out the marks between thousands.

**Dates** never have the month first. If a file has a day such as `02/17/2027`, none of its days with slashes are read.

**Compensation.** If the file has both the rate and the compensation, the compensation must be the distance times the rate
to a cent. With only the rate, the compensation is counted from it. With only the compensation, it stays without a rate.
In each case it stays as it is, whatever the rates of the log are. With neither, the rates of the log are used.

**The same journey twice** means the same vehicle with the same odometer readings, or else with the same day, distance and
places. It is looked for in the log and in the file.

**Formulas.** A text that a spreadsheet would run as a formula, so one that begins with `=`, `+`, `-`, `@`, a tab or a line
break, is written with an apostrophe in front, and so is one that has apostrophes before such a mark. The reader takes one
apostrophe away from such texts, and from no others. A program that writes files for this application should do the same.

**Not in the CSV:** the rates and the days they are in force, the vehicles without journeys, the settings, and the
permanent identifiers. For those, use a backup.

## Planned: Travel Expenses

Not made, and not supported. Travel Expenses is a planned application that does not exist yet. The idea, so that nothing
here prevents it:

- A **one-time transfer** of journeys that the person has **chosen one by one or for a period**, as a file. Nothing goes
  by itself, and there is no synchronization or connection.
- The file would have a format and a version of its own, and for each journey its permanent identifier, day, places,
  purpose, distance, rate and compensation as they were at the time of the transfer. The identifier lets the receiver
  notice a journey that comes twice.
- Mileage Tracker would still own its journeys, and later changes would not follow to the other application.
- The backup is not meant for this: it has the whole log, private journeys too.
