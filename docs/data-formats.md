# File formats

## Backup

*Settings → Make a backup* writes one JSON file, `mileage-backup-2027-02-19.json`, in UTF-8. It is meant for restoring
into Mileage Tracker. Numbers are whole: metres, whole kilometres of the odometer, and ten-thousandths of a euro.

```json
{
"format":"jsp-it/mileage-tracker-backup",
"version":1,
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
| `version` | The version of the format, now 1 |
| `created`, `app` | The day, and the version of the application that made the file |
| `settings` | Optional. `language`: `fi`, `en` or empty for the device's own. `theme`: `system`, `light`, `dark` or empty |
| `vehicles` | `name` 1–80 characters, `plate` 0–20, `archived` |
| `rates` | `vehicleId` or null for all vehicles, `from`, `until` or null, `perKmTenThousandths` 1–1,000,000 (5500 is 0.55 €/km) |
| `journeys` | `vehicleId`, `date`, `origin` and `destination` 1–120 characters, `purpose` 0–200 (required for `business`), `kind` `business` or `private`, `meters` 1–10,000,000, `odometerStart` and `odometerEnd` 0–9,999,999 or both null, `notes` 0–1,000 |
| `id`, `version` of a record | The permanent identifier, 1–100 characters and unique in its list, and how many times the record has been saved |

Dates are like `2027-02-17`, from the year 1990 to 2099. The compensation is not in the file, because it is counted from
the distance and the rates, which are. A test restores a backup into an empty installation and compares every record and
every compensation.

### What is checked

The whole file is checked before anything is written, and one mistake is enough to refuse it: a missing or impossible
value, an identifier twice, a vehicle that is not in the file, or two rates in force on the same day. The largest file is
20 MB, with 50,000 journeys, 1,000 vehicles and 1,000 rates. The application does not write a file that it could not
restore; a log longer than that must be backed up by copying `mileage.db`.

### Later versions of the format

- **A later version is refused** by an application that does not know it, with the advice to update. The `version` is
  raised when an older application would lose something important by leaving out what it does not know.
- **Earlier versions are always read.** A test has a file of each one.
- **Unknown fields** of a known version are left out, and the preview names them, for example `journeys.colour`. So a field
  that can be left out without harm can be added without a new version.
- Nothing about customers or projects is in the file now. References to them would be fields of a journey, with a new
  version of the format.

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
