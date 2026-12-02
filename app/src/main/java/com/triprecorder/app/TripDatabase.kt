package com.triprecorder.app

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

class TripDatabase(context: Context) :
    SQLiteOpenHelper(context, DATABASE_NAME, null, DATABASE_VERSION) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("""CREATE TABLE trips (
            id TEXT PRIMARY KEY, name TEXT NOT NULL, status TEXT NOT NULL,
            current_day INTEGER NOT NULL, mode TEXT NOT NULL,
            start_date INTEGER, end_date INTEGER, planning_notes TEXT
        )""".trimIndent())
        db.execSQL("""CREATE TABLE events (
            id TEXT PRIMARY KEY, trip_id TEXT NOT NULL, day_number INTEGER NOT NULL,
            type TEXT NOT NULL, title TEXT NOT NULL, start_time INTEGER NOT NULL,
            end_time INTEGER, latitude REAL, longitude REAL, notes TEXT
        )""".trimIndent())
        createLocationPoints(db); createActivities(db); createStops(db); createExpenses(db)
        createDetectedStops(db); createStopPhotos(db); createTripPhotos(db); createPlanningDocuments(db)
        createTripDays(db)
    }

    private fun createLocationPoints(db: SQLiteDatabase) { db.execSQL("""CREATE TABLE location_points (
        id INTEGER PRIMARY KEY AUTOINCREMENT, trip_id TEXT NOT NULL, day_number INTEGER NOT NULL,
        timestamp INTEGER NOT NULL, latitude REAL NOT NULL, longitude REAL NOT NULL,
        accuracy REAL NOT NULL, speed REAL NOT NULL)""".trimIndent()) }

    private fun createActivities(db: SQLiteDatabase) { db.execSQL("""CREATE TABLE activities (
        id TEXT PRIMARY KEY, trip_id TEXT NOT NULL, day_number INTEGER NOT NULL, name TEXT NOT NULL,
        start_time INTEGER NOT NULL, end_time INTEGER, notes TEXT,
        track_gps INTEGER NOT NULL DEFAULT 0)""".trimIndent()) }

    private fun createStops(db: SQLiteDatabase) { db.execSQL("""CREATE TABLE stops (
        id TEXT PRIMARY KEY, trip_id TEXT NOT NULL, day_number INTEGER NOT NULL, type TEXT NOT NULL,
        start_time INTEGER NOT NULL, end_time INTEGER, latitude REAL, longitude REAL, notes TEXT)""".trimIndent()) }

    private fun createExpenses(db: SQLiteDatabase) { db.execSQL("""CREATE TABLE expenses (
        id TEXT PRIMARY KEY, trip_id TEXT NOT NULL, day_number INTEGER NOT NULL, stop_id TEXT,
        type TEXT NOT NULL, amount REAL, quantity REAL, unit_price REAL, payment_method TEXT,
        notes TEXT, timestamp INTEGER NOT NULL)""".trimIndent()) }

    private fun createDetectedStops(db: SQLiteDatabase) { db.execSQL("""CREATE TABLE detected_stops (
        id TEXT PRIMARY KEY, trip_id TEXT NOT NULL, day_number INTEGER NOT NULL,
        start_time INTEGER NOT NULL, end_time INTEGER, latitude REAL NOT NULL, longitude REAL NOT NULL,
        status TEXT NOT NULL, stop_id TEXT)""".trimIndent()) }

    private fun createStopPhotos(db: SQLiteDatabase) { db.execSQL("""CREATE TABLE stop_photos (
        id TEXT PRIMARY KEY, stop_id TEXT NOT NULL, uri TEXT NOT NULL, timestamp INTEGER NOT NULL)""".trimIndent()) }

    private fun createTripPhotos(db: SQLiteDatabase) { db.execSQL("""CREATE TABLE trip_photos (
        id TEXT PRIMARY KEY, trip_id TEXT NOT NULL, day_number INTEGER, stop_id TEXT,
        activity_id TEXT, uri TEXT NOT NULL, timestamp INTEGER NOT NULL,
        photo_timestamp INTEGER, latitude REAL, longitude REAL)""".trimIndent()) }

    private fun createPlanningDocuments(db: SQLiteDatabase) { db.execSQL("""CREATE TABLE planning_documents (
        id TEXT PRIMARY KEY, trip_id TEXT NOT NULL, uri TEXT NOT NULL,
        display_name TEXT NOT NULL, mime_type TEXT NOT NULL, timestamp INTEGER NOT NULL)""".trimIndent()) }

    private fun createTripDays(db: SQLiteDatabase) { db.execSQL("""CREATE TABLE trip_days (
        id TEXT PRIMARY KEY, trip_id TEXT NOT NULL, day_number INTEGER NOT NULL,
        start_time INTEGER NOT NULL, end_time INTEGER)""".trimIndent()) }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) db.execSQL("ALTER TABLE trips ADD COLUMN mode TEXT NOT NULL DEFAULT 'DRIVING'")
        if (oldVersion < 3) createLocationPoints(db)
        if (oldVersion < 4) createActivities(db)
        if (oldVersion < 5) db.execSQL("ALTER TABLE activities ADD COLUMN track_gps INTEGER NOT NULL DEFAULT 0")
        if (oldVersion < 6) createStops(db)
        if (oldVersion < 7) db.execSQL("""CREATE TABLE expenses (
            id TEXT PRIMARY KEY, trip_id TEXT NOT NULL, day_number INTEGER NOT NULL, stop_id TEXT,
            type TEXT NOT NULL, amount REAL NOT NULL, quantity REAL, unit_price REAL,
            payment_method TEXT, notes TEXT, timestamp INTEGER NOT NULL)""".trimIndent())
        if (oldVersion < 8) {
            db.execSQL("ALTER TABLE expenses RENAME TO expenses_old")
            createExpenses(db)
            db.execSQL("""INSERT INTO expenses (id,trip_id,day_number,stop_id,type,amount,quantity,unit_price,payment_method,notes,timestamp)
                SELECT id,trip_id,day_number,stop_id,type,amount,quantity,unit_price,payment_method,notes,timestamp FROM expenses_old""")
            db.execSQL("DROP TABLE expenses_old")
        }
        if (oldVersion < 9) createDetectedStops(db)
        if (oldVersion < 10) createStopPhotos(db)
        if (oldVersion < 11) db.execSQL("""CREATE TABLE trip_photos (
            id TEXT PRIMARY KEY, trip_id TEXT NOT NULL, day_number INTEGER, stop_id TEXT,
            activity_id TEXT, uri TEXT NOT NULL, timestamp INTEGER NOT NULL)""".trimIndent())
        if (oldVersion < 12) {
            db.execSQL("ALTER TABLE trips ADD COLUMN planned_start_date INTEGER")
            db.execSQL("ALTER TABLE trips ADD COLUMN planned_end_date INTEGER")
            db.execSQL("ALTER TABLE trips ADD COLUMN planning_notes TEXT")
            createPlanningDocuments(db)
        }
        if (oldVersion < 13) {
            db.execSQL("ALTER TABLE trip_photos ADD COLUMN photo_timestamp INTEGER")
            db.execSQL("ALTER TABLE trip_photos ADD COLUMN latitude REAL")
            db.execSQL("ALTER TABLE trip_photos ADD COLUMN longitude REAL")
        }
        if (oldVersion < 14) {
            // v13 used the temporary names planned_start_date/planned_end_date.
            // Rename them to reflect that these fields are actual lifecycle timestamps.
            try { db.execSQL("ALTER TABLE trips RENAME COLUMN planned_start_date TO start_date") } catch (_: Exception) { }
            try { db.execSQL("ALTER TABLE trips RENAME COLUMN planned_end_date TO end_date") } catch (_: Exception) { }
            createTripDays(db)
        }
    }

    companion object {
        private const val DATABASE_NAME = "trip_recorder.db"
        private const val DATABASE_VERSION = 14
    }
}
