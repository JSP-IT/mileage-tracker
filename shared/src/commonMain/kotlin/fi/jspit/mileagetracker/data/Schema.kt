package fi.jspit.mileagetracker.data

/**
 * The database, one list of statements for each version. Never change a released one: add the next. Rules that must
 * always hold are here too, so that a mistake elsewhere cannot break the log.
 */
internal object Schema {
    private const val RATES_OVERLAP = """
        SELECT RAISE(ABORT, 'rates_overlap') WHERE EXISTS (
            SELECT 1 FROM rates r
             WHERE r.id <> NEW.id AND r.vehicle_id IS NEW.vehicle_id
               AND r.valid_from <= coalesce(NEW.valid_until, '9999-12-31')
               AND coalesce(r.valid_until, '9999-12-31') >= NEW.valid_from);"""

    val versions: List<List<String>> =
        listOf(
            listOf(
                """
                CREATE TABLE vehicles (
                    id TEXT PRIMARY KEY NOT NULL,
                    name TEXT NOT NULL CHECK (length(name) BETWEEN 1 AND 80),
                    plate TEXT NOT NULL CHECK (length(plate) <= 20),
                    archived INTEGER NOT NULL CHECK (archived IN (0, 1)),
                    version INTEGER NOT NULL CHECK (version > 0)
                ) STRICT
                """,
                """
                CREATE TABLE journeys (
                    id TEXT PRIMARY KEY NOT NULL,
                    vehicle_id TEXT NOT NULL REFERENCES vehicles (id) ON DELETE RESTRICT,
                    date TEXT NOT NULL CHECK (date IS date(date)),
                    origin TEXT NOT NULL CHECK (length(origin) BETWEEN 1 AND 120),
                    destination TEXT NOT NULL CHECK (length(destination) BETWEEN 1 AND 120),
                    purpose TEXT NOT NULL CHECK (length(purpose) <= 200),
                    kind TEXT NOT NULL CHECK (kind IN ('BUSINESS', 'PRIVATE')),
                    meters INTEGER NOT NULL CHECK (meters BETWEEN 1 AND 10000000),
                    odometer_start INTEGER CHECK (odometer_start BETWEEN 0 AND 9999999),
                    odometer_end INTEGER CHECK (odometer_end BETWEEN 0 AND 9999999),
                    notes TEXT NOT NULL CHECK (length(notes) <= 1000),
                    version INTEGER NOT NULL CHECK (version > 0),
                    CHECK ((odometer_start IS NULL) = (odometer_end IS NULL)),
                    CHECK (odometer_end IS NULL OR odometer_end >= odometer_start),
                    CHECK (kind = 'PRIVATE' OR length(purpose) > 0)
                ) STRICT
                """,
                "CREATE INDEX journeys_date ON journeys (date)",
                "CREATE INDEX journeys_vehicle ON journeys (vehicle_id, date)",
                """
                CREATE TABLE rates (
                    id TEXT PRIMARY KEY NOT NULL,
                    vehicle_id TEXT REFERENCES vehicles (id) ON DELETE CASCADE,
                    valid_from TEXT NOT NULL CHECK (valid_from IS date(valid_from)),
                    valid_until TEXT CHECK (valid_until IS date(valid_until)),
                    per_km INTEGER NOT NULL CHECK (per_km BETWEEN 1 AND 1000000),
                    version INTEGER NOT NULL CHECK (version > 0),
                    CHECK (valid_until IS NULL OR valid_until >= valid_from)
                ) STRICT
                """,
                "CREATE TRIGGER rates_insert BEFORE INSERT ON rates BEGIN $RATES_OVERLAP END",
                "CREATE TRIGGER rates_update BEFORE UPDATE ON rates BEGIN $RATES_OVERLAP END",
                "CREATE TABLE settings (key TEXT PRIMARY KEY NOT NULL, value TEXT NOT NULL) STRICT",
            ),
            // The compensation that came with an imported journey.
            listOf(
                """
                ALTER TABLE journeys ADD COLUMN recorded_cents INTEGER
                    CHECK (recorded_cents IS NULL OR (kind = 'BUSINESS' AND recorded_cents BETWEEN 0 AND 100000000))
                """,
                """
                ALTER TABLE journeys ADD COLUMN recorded_per_km INTEGER
                    CHECK (recorded_per_km IS NULL OR (recorded_cents IS NOT NULL AND recorded_per_km BETWEEN 1 AND 1000000))
                """,
            ),
            // The customers and projects of other applications: the list to choose from, and what a journey was recorded with.
            listOf(
                """
                CREATE TABLE customers (
                    app TEXT NOT NULL CHECK (length(app) BETWEEN 1 AND 40),
                    id TEXT NOT NULL CHECK (length(id) BETWEEN 1 AND 80),
                    name TEXT NOT NULL CHECK (length(name) BETWEEN 1 AND 200),
                    PRIMARY KEY (app, id)
                ) STRICT
                """,
                """
                CREATE TABLE projects (
                    app TEXT NOT NULL CHECK (length(app) BETWEEN 1 AND 40),
                    id TEXT NOT NULL CHECK (length(id) BETWEEN 1 AND 80),
                    code TEXT NOT NULL CHECK (length(code) <= 30),
                    name TEXT NOT NULL CHECK (length(name) BETWEEN 1 AND 200),
                    customer_app TEXT,
                    customer_id TEXT,
                    PRIMARY KEY (app, id),
                    CHECK ((customer_app IS NULL) = (customer_id IS NULL))
                ) STRICT
                """,
                "ALTER TABLE journeys ADD COLUMN customer_app TEXT CHECK (customer_app IS NULL OR kind = 'BUSINESS')",
                "ALTER TABLE journeys ADD COLUMN customer_id TEXT CHECK ((customer_id IS NULL) = (customer_app IS NULL))",
                """
                ALTER TABLE journeys ADD COLUMN customer_name TEXT
                    CHECK ((customer_name IS NULL) = (customer_app IS NULL) AND coalesce(length(customer_name), 1) BETWEEN 1 AND 200)
                """,
                "ALTER TABLE journeys ADD COLUMN project_app TEXT CHECK (project_app IS NULL OR kind = 'BUSINESS')",
                "ALTER TABLE journeys ADD COLUMN project_id TEXT CHECK ((project_id IS NULL) = (project_app IS NULL))",
                """
                ALTER TABLE journeys ADD COLUMN project_code TEXT
                    CHECK ((project_code IS NULL) = (project_app IS NULL) AND coalesce(length(project_code), 0) <= 30)
                """,
                """
                ALTER TABLE journeys ADD COLUMN project_name TEXT
                    CHECK ((project_name IS NULL) = (project_app IS NULL) AND coalesce(length(project_name), 1) BETWEEN 1 AND 200)
                """,
            ),
        )
}
