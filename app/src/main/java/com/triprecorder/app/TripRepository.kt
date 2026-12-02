package com.triprecorder.app

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import java.util.UUID

private object TripDatabaseHolder {
    @Volatile
    private var instance: TripDatabase? = null

    fun get(context: Context): TripDatabase {
        return instance ?: synchronized(this) {
            instance ?: TripDatabase(context.applicationContext).also {
                instance = it
            }
        }
    }
}

class TripRepository(context: Context) {

    private val database =
        TripDatabaseHolder.get(context)

    fun saveTrip(trip: Trip) {

        val values =
            ContentValues().apply {

                put("id", trip.id)
                put("name", trip.name)
                put("status", trip.status.name)
                put("current_day", trip.currentDay)
                put("mode", trip.mode.name)
                put("start_date", trip.startDate)
                put("end_date", trip.endDate)
                put("planning_notes", trip.planningNotes)
            }

        database.writableDatabase.insertWithOnConflict(
            "trips",
            null,
            values,
            SQLiteDatabase.CONFLICT_REPLACE
        )
    }

    fun getTrip(id: String): Trip? {

        val cursor =
            database.readableDatabase.query(
                "trips",
                null,
                "id = ?",
                arrayOf(id),
                null,
                null,
                null
            )

        cursor.use {

            if (!it.moveToFirst()) {
                return null
            }

            return readTrip(it)
        }
    }

    fun getAllTrips(): List<Trip> {

        val result =
            mutableListOf<Trip>()

        val cursor =
            database.readableDatabase.query(
                "trips",
                null,
                null,
                null,
                null,
                null,
                """
                CASE status
                    WHEN 'TRACKING' THEN 0
                    WHEN 'OVERNIGHT' THEN 1
                    WHEN 'PLANNING' THEN 2
                    WHEN 'NOT_STARTED' THEN 3
                    ELSE 4
                END,
                COALESCE(
                    start_date,
                    9223372036854775807
                ),
                name COLLATE NOCASE
                """.trimIndent()
            )

        cursor.use {

            while (it.moveToNext()) {
                result += readTrip(it)
            }
        }

        return result
    }

    private fun readTrip(
        cursor: android.database.Cursor
    ): Trip {

        fun nullableLong(
            column: String
        ): Long? {

            val index =
                cursor.getColumnIndexOrThrow(
                    column
                )

            return if (
                cursor.isNull(index)
            ) {
                null
            } else {
                cursor.getLong(index)
            }
        }

        return Trip(
            id =
                cursor.getString(
                    cursor.getColumnIndexOrThrow("id")
                ),
            name =
                cursor.getString(
                    cursor.getColumnIndexOrThrow("name")
                ),
            status =
                TripStatus.valueOf(
                    cursor.getString(
                        cursor.getColumnIndexOrThrow("status")
                    )
                ),
            currentDay =
                cursor.getInt(
                    cursor.getColumnIndexOrThrow("current_day")
                ),
            mode =
                TripMode.valueOf(
                    cursor.getString(
                        cursor.getColumnIndexOrThrow("mode")
                    )
                ),
            startDate =
                nullableLong("start_date"),
            endDate =
                nullableLong("end_date"),
            planningNotes =
                cursor.getString(
                    cursor.getColumnIndexOrThrow(
                        "planning_notes"
                    )
                )
        )
    }

    fun saveTripDay(day: TripDayRecord) {
        database.writableDatabase.insertWithOnConflict(
            "trip_days",
            null,
            ContentValues().apply {
                put("id", day.id)
                put("trip_id", day.tripId)
                put("day_number", day.dayNumber)
                put("start_time", day.startTime)
                put("end_time", day.endTime)
            },
            SQLiteDatabase.CONFLICT_REPLACE
        )
    }

    fun endTripDay(tripId: String, dayNumber: Int, endTime: Long) {
        database.writableDatabase.update(
            "trip_days",
            ContentValues().apply { put("end_time", endTime) },
            "trip_id = ? AND day_number = ? AND end_time IS NULL",
            arrayOf(tripId, dayNumber.toString())
        )
    }

    fun getTripDays(tripId: String): List<TripDayRecord> {
        val result = mutableListOf<TripDayRecord>()
        val cursor = database.readableDatabase.query(
            "trip_days", null, "trip_id = ?", arrayOf(tripId),
            null, null, "day_number ASC"
        )
        cursor.use {
            while (it.moveToNext()) {
                result += TripDayRecord(
                    id = it.getString(it.getColumnIndexOrThrow("id")),
                    tripId = tripId,
                    dayNumber = it.getInt(it.getColumnIndexOrThrow("day_number")),
                    startTime = it.getLong(it.getColumnIndexOrThrow("start_time")),
                    endTime = if (it.isNull(it.getColumnIndexOrThrow("end_time"))) null else it.getLong(it.getColumnIndexOrThrow("end_time"))
                )
            }
        }
        return result
    }

    fun getActivities(tripId: String): List<ActivityRecord> {
        val result = mutableListOf<ActivityRecord>()
        val cursor = database.readableDatabase.query("activities", null, "trip_id = ?", arrayOf(tripId), null, null, "start_time ASC")
        cursor.use { while (it.moveToNext()) result += ActivityRecord(
            id = it.getString(it.getColumnIndexOrThrow("id")),
            tripId = tripId,
            dayNumber = it.getInt(it.getColumnIndexOrThrow("day_number")),
            name = it.getString(it.getColumnIndexOrThrow("name")),
            startTime = it.getLong(it.getColumnIndexOrThrow("start_time")),
            endTime = if (it.isNull(it.getColumnIndexOrThrow("end_time"))) null else it.getLong(it.getColumnIndexOrThrow("end_time")),
            notes = it.getString(it.getColumnIndexOrThrow("notes")),
            trackGps = it.getInt(it.getColumnIndexOrThrow("track_gps")) == 1
        ) }
        return result
    }

    fun getStops(tripId: String): List<StopRecord> {
        val result = mutableListOf<StopRecord>()
        val cursor = database.readableDatabase.query("stops", null, "trip_id = ?", arrayOf(tripId), null, null, "start_time ASC")
        cursor.use { while (it.moveToNext()) result += StopRecord(
            id = it.getString(it.getColumnIndexOrThrow("id")),
            tripId = tripId,
            dayNumber = it.getInt(it.getColumnIndexOrThrow("day_number")),
            type = StopType.valueOf(it.getString(it.getColumnIndexOrThrow("type"))),
            startTime = it.getLong(it.getColumnIndexOrThrow("start_time")),
            endTime = if (it.isNull(it.getColumnIndexOrThrow("end_time"))) null else it.getLong(it.getColumnIndexOrThrow("end_time")),
            latitude = if (it.isNull(it.getColumnIndexOrThrow("latitude"))) null else it.getDouble(it.getColumnIndexOrThrow("latitude")),
            longitude = if (it.isNull(it.getColumnIndexOrThrow("longitude"))) null else it.getDouble(it.getColumnIndexOrThrow("longitude")),
            notes = it.getString(it.getColumnIndexOrThrow("notes"))
        ) }
        return result
    }

    private fun ensureExpensePhotoTable() {
        database.writableDatabase.execSQL("""
            CREATE TABLE IF NOT EXISTS expense_photos (
                id TEXT PRIMARY KEY,
                expense_id TEXT NOT NULL,
                uri TEXT NOT NULL,
                timestamp INTEGER NOT NULL
            )
        """.trimIndent())
    }

    fun getExpenses(tripId: String): List<ExpenseRecord> {
        ensureExpensePhotoTable()
        val result = mutableListOf<ExpenseRecord>()
        val cursor = database.readableDatabase.query("expenses", null, "trip_id = ?", arrayOf(tripId), null, null, "timestamp ASC")
        cursor.use { while (it.moveToNext()) result += ExpenseRecord(
            id = it.getString(it.getColumnIndexOrThrow("id")),
            tripId = tripId,
            dayNumber = it.getInt(it.getColumnIndexOrThrow("day_number")),
            stopId = it.getString(it.getColumnIndexOrThrow("stop_id")),
            type = ExpenseType.valueOf(it.getString(it.getColumnIndexOrThrow("type"))),
            amount = if (it.isNull(it.getColumnIndexOrThrow("amount"))) null else it.getDouble(it.getColumnIndexOrThrow("amount")),
            quantity = if (it.isNull(it.getColumnIndexOrThrow("quantity"))) null else it.getDouble(it.getColumnIndexOrThrow("quantity")),
            unitPrice = if (it.isNull(it.getColumnIndexOrThrow("unit_price"))) null else it.getDouble(it.getColumnIndexOrThrow("unit_price")),
            paymentMethod = it.getString(it.getColumnIndexOrThrow("payment_method"))?.let { v -> PaymentMethod.valueOf(v) },
            notes = it.getString(it.getColumnIndexOrThrow("notes")),
            timestamp = it.getLong(it.getColumnIndexOrThrow("timestamp")),
            photoUris = getExpensePhotoUris(it.getString(it.getColumnIndexOrThrow("id")))
        ) }
        return result
    }

    fun saveLocationPoint(
        tripId: String,
        dayNumber: Int,
        timestamp: Long,
        latitude: Double,
        longitude: Double,
        accuracy: Float,
        speed: Float
    ) {

        val values =
            ContentValues().apply {

                put("trip_id", tripId)
                put("day_number", dayNumber)
                put("timestamp", timestamp)
                put("latitude", latitude)
                put("longitude", longitude)
                put("accuracy", accuracy)
                put("speed", speed)
            }

        database.writableDatabase.insert(
            "location_points",
            null,
            values
        )
    }

    fun getLocationPointCount(
        tripId: String
    ): Int {

        val cursor =
            database.readableDatabase.rawQuery(
                "SELECT COUNT(*) FROM location_points WHERE trip_id = ?",
                arrayOf(tripId)
            )

        cursor.use {
            return if (it.moveToFirst()) {
                it.getInt(0)
            } else {
                0
            }
        }
    }

    fun getLatestLocation(
        tripId: String
    ): LocationPoint? {

        val cursor =
            database.readableDatabase.query(
                "location_points",
                arrayOf(
                    "latitude",
                    "longitude",
                    "timestamp"
                ),
                "trip_id = ?",
                arrayOf(tripId),
                null,
                null,
                "timestamp DESC",
                "1"
            )

        cursor.use {

            if (!it.moveToFirst()) {
                return null
            }

            return LocationPoint(
                it.getDouble(0),
                it.getDouble(1),
                it.getLong(2)
            )
        }
    }

    fun getLocationPoints(
        tripId: String,
        dayNumber: Int? = null
    ): List<LocationPoint> {

        val selection: String
        val args: Array<String>

        if (dayNumber == null) {
            selection = "trip_id = ?"
            args = arrayOf(tripId)
        } else {
            selection = "trip_id = ? AND day_number = ?"
            args = arrayOf(
                tripId,
                dayNumber.toString()
            )
        }

        val result = mutableListOf<LocationPoint>()

        val cursor =
            database.readableDatabase.query(
                "location_points",
                arrayOf(
                    "latitude",
                    "longitude",
                    "timestamp"
                ),
                selection,
                args,
                null,
                null,
                "timestamp ASC"
            )

        cursor.use {

            while (it.moveToNext()) {

                result += LocationPoint(
                    latitude = it.getDouble(0),
                    longitude = it.getDouble(1),
                    timestamp = it.getLong(2)
                )
            }
        }

        return result
    }

    fun getDistanceMeters(
        tripId: String,
        dayNumber: Int? = null
    ): Double {

        val points =
            getLocationPoints(
                tripId = tripId,
                dayNumber = dayNumber
            )

        return DistanceCalculator.calculateMeters(points)
    }

    fun saveActivity(
        activity: ActivityRecord
    ) {

        val values =
            ContentValues().apply {

                put("id", activity.id)
                put("trip_id", activity.tripId)
                put("day_number", activity.dayNumber)
                put("name", activity.name)
                put("start_time", activity.startTime)
                put("end_time", activity.endTime)
                put("notes", activity.notes)
                put(
                    "track_gps",
                    if (activity.trackGps) 1 else 0
                )
            }

        database.writableDatabase
            .insertWithOnConflict(
                "activities",
                null,
                values,
                SQLiteDatabase.CONFLICT_REPLACE
            )
    }

    fun getActiveActivity(
        tripId: String
    ): ActivityRecord? {

        val cursor =
            database.readableDatabase.query(
                "activities",
                null,
                "trip_id = ? AND end_time IS NULL",
                arrayOf(tripId),
                null,
                null,
                "start_time DESC",
                "1"
            )

        cursor.use {

            if (!it.moveToFirst()) {
                return null
            }

            return ActivityRecord(
                id =
                    it.getString(
                        it.getColumnIndexOrThrow("id")
                    ),
                tripId =
                    it.getString(
                        it.getColumnIndexOrThrow("trip_id")
                    ),
                dayNumber =
                    it.getInt(
                        it.getColumnIndexOrThrow("day_number")
                    ),
                name =
                    it.getString(
                        it.getColumnIndexOrThrow("name")
                    ),
                startTime =
                    it.getLong(
                        it.getColumnIndexOrThrow("start_time")
                    ),
                endTime = null,
                notes =
                    it.getString(
                        it.getColumnIndexOrThrow("notes")
                    ),
                trackGps =
                    it.getInt(
                        it.getColumnIndexOrThrow(
                            "track_gps"
                        )
                    ) == 1
            )
        }
    }

    fun endActivity(
        activityId: String,
        endTime: Long
    ) {

        database.writableDatabase.update(
            "activities",
            ContentValues().apply {
                put("end_time", endTime)
            },
            "id = ?",
            arrayOf(activityId)
        )
    }

    fun saveStop(
        stop: StopRecord
    ) {

        val values =
            ContentValues().apply {

                put("id", stop.id)
                put("trip_id", stop.tripId)
                put("day_number", stop.dayNumber)
                put("type", stop.type.name)
                put("start_time", stop.startTime)
                put("end_time", stop.endTime)
                put("latitude", stop.latitude)
                put("longitude", stop.longitude)
                put("notes", stop.notes)
            }

        database.writableDatabase
            .insertWithOnConflict(
                "stops",
                null,
                values,
                SQLiteDatabase.CONFLICT_REPLACE
            )
    }

    fun endStop(
        stopId: String,
        endTime: Long
    ) {

        database.writableDatabase.update(
            "stops",
            ContentValues().apply {
                put("end_time", endTime)
            },
            "id = ?",
            arrayOf(stopId)
        )
    }

    fun getActiveStop(
        tripId: String
    ): StopRecord? {

        val cursor =
            database.readableDatabase.query(
                "stops",
                null,
                "trip_id = ? AND end_time IS NULL",
                arrayOf(tripId),
                null,
                null,
                "start_time DESC",
                "1"
            )

        cursor.use {

            if (!it.moveToFirst()) {
                return null
            }

            return StopRecord(
                id =
                    it.getString(
                        it.getColumnIndexOrThrow("id")
                    ),
                tripId =
                    it.getString(
                        it.getColumnIndexOrThrow("trip_id")
                    ),
                dayNumber =
                    it.getInt(
                        it.getColumnIndexOrThrow("day_number")
                    ),
                type =
                    StopType.valueOf(
                        it.getString(
                            it.getColumnIndexOrThrow("type")
                        )
                    ),
                startTime =
                    it.getLong(
                        it.getColumnIndexOrThrow("start_time")
                    ),
                endTime = null,
                latitude =
                    if (
                        it.isNull(
                            it.getColumnIndexOrThrow(
                                "latitude"
                            )
                        )
                    ) {
                        null
                    } else {
                        it.getDouble(
                            it.getColumnIndexOrThrow(
                                "latitude"
                            )
                        )
                    },
                longitude =
                    if (
                        it.isNull(
                            it.getColumnIndexOrThrow(
                                "longitude"
                            )
                        )
                    ) {
                        null
                    } else {
                        it.getDouble(
                            it.getColumnIndexOrThrow(
                                "longitude"
                            )
                        )
                    },
                notes =
                    it.getString(
                        it.getColumnIndexOrThrow(
                            "notes"
                        )
                    )
            )
        }
    }

    fun saveExpense(
        expense: ExpenseRecord
    ) {
        ensureExpensePhotoTable()

        val values =
            ContentValues().apply {

                put("id", expense.id)
                put("trip_id", expense.tripId)
                put("day_number", expense.dayNumber)
                put("stop_id", expense.stopId)
                put("type", expense.type.name)
                put("amount", expense.amount)
                put("quantity", expense.quantity)
                put("unit_price", expense.unitPrice)
                put(
                    "payment_method",
                    expense.paymentMethod?.name
                )
                put("notes", expense.notes)
                put("timestamp", expense.timestamp)
            }

        database.writableDatabase
            .insertWithOnConflict(
                "expenses",
                null,
                values,
                SQLiteDatabase.CONFLICT_REPLACE
            )

        database.writableDatabase.delete(
            "expense_photos",
            "expense_id = ?",
            arrayOf(expense.id)
        )

        expense.photoUris.forEach { uri ->
            database.writableDatabase.insert(
                "expense_photos",
                null,
                ContentValues().apply {
                    put("id", UUID.randomUUID().toString())
                    put("expense_id", expense.id)
                    put("uri", uri)
                    put("timestamp", System.currentTimeMillis())
                }
            )
        }
    }

    private fun getExpensePhotoUris(expenseId: String): List<String> {
        val result = mutableListOf<String>()
        val cursor = database.readableDatabase.query(
            "expense_photos",
            arrayOf("uri"),
            "expense_id = ?",
            arrayOf(expenseId),
            null,
            null,
            "timestamp ASC"
        )
        cursor.use {
            while (it.moveToNext()) {
                result += it.getString(it.getColumnIndexOrThrow("uri"))
            }
        }
        return result
    }

    fun saveDetectedStop(
        stop: DetectedStopRecord
    ) {

        val values =
            ContentValues().apply {

                put("id", stop.id)
                put("trip_id", stop.tripId)
                put("day_number", stop.dayNumber)
                put("start_time", stop.startTime)
                put("end_time", stop.endTime)
                put("latitude", stop.latitude)
                put("longitude", stop.longitude)
                put("status", stop.status.name)
                put("stop_id", stop.stopId)
            }

        database.writableDatabase
            .insertWithOnConflict(
                "detected_stops",
                null,
                values,
                SQLiteDatabase.CONFLICT_REPLACE
            )
    }

    fun endDetectedStop(
        id: String,
        endTime: Long
    ) {

        database.writableDatabase.update(
            "detected_stops",
            ContentValues().apply {
                put("end_time", endTime)
            },
            "id = ?",
            arrayOf(id)
        )
    }

    fun getOpenDetectedStop(
        tripId: String
    ): DetectedStopRecord? {

        val cursor =
            database.readableDatabase.query(
                "detected_stops",
                null,
                "trip_id = ? AND end_time IS NULL AND status = ?",
                arrayOf(
                    tripId,
                    DetectedStopStatus.PENDING.name
                ),
                null,
                null,
                "start_time DESC",
                "1"
            )

        cursor.use {

            if (!it.moveToFirst()) {
                return null
            }

            return readDetectedStop(it)
        }
    }

    fun getPendingDetectedStops(
        tripId: String
    ): List<DetectedStopRecord> {

        val result =
            mutableListOf<DetectedStopRecord>()

        val cursor =
            database.readableDatabase.query(
                "detected_stops",
                null,
                "trip_id = ? AND status = ?",
                arrayOf(
                    tripId,
                    DetectedStopStatus.PENDING.name
                ),
                null,
                null,
                "start_time ASC"
            )

        cursor.use {

            while (it.moveToNext()) {
                result += readDetectedStop(it)
            }
        }

        return result
    }

    fun getPendingDetectedStopCount(
        tripId: String
    ): Int {

        val cursor =
            database.readableDatabase.rawQuery(
                "SELECT COUNT(*) FROM detected_stops WHERE trip_id = ? AND status = ?",
                arrayOf(
                    tripId,
                    DetectedStopStatus.PENDING.name
                )
            )

        cursor.use {

            return if (it.moveToFirst()) {
                it.getInt(0)
            } else {
                0
            }
        }
    }

    private fun readDetectedStop(
        c: android.database.Cursor
    ): DetectedStopRecord {

        return DetectedStopRecord(
            id =
                c.getString(
                    c.getColumnIndexOrThrow("id")
                ),
            tripId =
                c.getString(
                    c.getColumnIndexOrThrow("trip_id")
                ),
            dayNumber =
                c.getInt(
                    c.getColumnIndexOrThrow("day_number")
                ),
            startTime =
                c.getLong(
                    c.getColumnIndexOrThrow("start_time")
                ),
            endTime =
                if (
                    c.isNull(
                        c.getColumnIndexOrThrow(
                            "end_time"
                        )
                    )
                ) {
                    null
                } else {
                    c.getLong(
                        c.getColumnIndexOrThrow(
                            "end_time"
                        )
                    )
                },
            latitude =
                c.getDouble(
                    c.getColumnIndexOrThrow(
                        "latitude"
                    )
                ),
            longitude =
                c.getDouble(
                    c.getColumnIndexOrThrow(
                        "longitude"
                    )
                ),
            status =
                DetectedStopStatus.valueOf(
                    c.getString(
                        c.getColumnIndexOrThrow(
                            "status"
                        )
                    )
                ),
            stopId =
                c.getString(
                    c.getColumnIndexOrThrow(
                        "stop_id"
                    )
                )
        )
    }

    fun classifyDetectedStop(
        detectedStopId: String,
        stopId: String
    ) {

        database.writableDatabase.update(
            "detected_stops",
            ContentValues().apply {

                put(
                    "status",
                    DetectedStopStatus.CLASSIFIED.name
                )

                put(
                    "stop_id",
                    stopId
                )

            },
            "id = ?",
            arrayOf(detectedStopId)
        )
    }

    fun ignoreDetectedStop(
        detectedStopId: String
    ) {

        database.writableDatabase.update(
            "detected_stops",
            ContentValues().apply {

                put(
                    "status",
                    DetectedStopStatus.IGNORED.name
                )

            },
            "id = ?",
            arrayOf(detectedStopId)
        )
    }

    fun saveStopPhoto(
        photo: StopPhotoRecord
    ) {

        database.writableDatabase
            .insertWithOnConflict(
                "stop_photos",
                null,
                ContentValues().apply {

                    put("id", photo.id)
                    put("stop_id", photo.stopId)
                    put("uri", photo.uri)
                    put("timestamp", photo.timestamp)

                },
                SQLiteDatabase.CONFLICT_REPLACE
            )
    }

    fun getStopPhotos(
        stopId: String
    ): List<StopPhotoRecord> {

        val result =
            mutableListOf<StopPhotoRecord>()

        val cursor =
            database.readableDatabase.query(
                "stop_photos",
                null,
                "stop_id = ?",
                arrayOf(stopId),
                null,
                null,
                "timestamp ASC"
            )

        cursor.use {

            while (it.moveToNext()) {

                result +=
                    StopPhotoRecord(
                        it.getString(
                            it.getColumnIndexOrThrow("id")
                        ),
                        stopId,
                        it.getString(
                            it.getColumnIndexOrThrow("uri")
                        ),
                        it.getLong(
                            it.getColumnIndexOrThrow(
                                "timestamp"
                            )
                        )
                    )
            }
        }

        return result
    }

    /*
     * ---------------------------------------------------------
     * TRIP / DAY / ACTIVITY PHOTOS
     * ---------------------------------------------------------
     */

    fun saveTripPhoto(
        photo: TripPhotoRecord
    ) {

        database.writableDatabase
            .insertWithOnConflict(
                "trip_photos",
                null,
                ContentValues().apply {

                    put("id", photo.id)
                    put("trip_id", photo.tripId)
                    put("day_number", photo.dayNumber)
                    put("stop_id", photo.stopId)
                    put("activity_id", photo.activityId)
                    put("uri", photo.uri)
                    put("timestamp", photo.timestamp)
                    put(
                        "photo_timestamp",
                        photo.photoTimestamp
                    )
                    put(
                        "latitude",
                        photo.latitude
                    )
                    put(
                        "longitude",
                        photo.longitude
                    )

                },
                SQLiteDatabase.CONFLICT_REPLACE
            )
    }

    fun getTripPhotos(
        tripId: String,
        dayNumber: Int? = null
    ): List<TripPhotoRecord> {

        val selection: String
        val args: Array<String>

        if (dayNumber == null) {

            selection =
                "trip_id = ? AND day_number IS NULL"

            args =
                arrayOf(tripId)

        } else {

            selection =
                "trip_id = ? AND day_number = ?"

            args =
                arrayOf(
                    tripId,
                    dayNumber.toString()
                )
        }

        return getPhotos(
            selection = selection,
            args = args
        )
    }

    fun getAllTripPhotos(tripId: String): List<TripPhotoRecord> {
        return getPhotos(
            selection = "trip_id = ?",
            args = arrayOf(tripId)
        )
    }

    fun getActivityPhotos(
        activityId: String
    ): List<TripPhotoRecord> {

        return getPhotos(
            selection = "activity_id = ?",
            args = arrayOf(activityId)
        )
    }

    fun getStopTripPhotos(
        stopId: String
    ): List<TripPhotoRecord> {

        return getPhotos(
            selection = "stop_id = ?",
            args = arrayOf(stopId)
        )
    }

    private fun getPhotos(
        selection: String,
        args: Array<String>
    ): List<TripPhotoRecord> {

        val result =
            mutableListOf<TripPhotoRecord>()

        val cursor =
            database.readableDatabase.query(
                "trip_photos",
                null,
                selection,
                args,
                null,
                null,
                "timestamp ASC"
            )

        cursor.use {

            while (it.moveToNext()) {

                val dayIndex =
                    it.getColumnIndexOrThrow(
                        "day_number"
                    )

                val stopIndex =
                    it.getColumnIndexOrThrow(
                        "stop_id"
                    )

                val activityIndex =
                    it.getColumnIndexOrThrow(
                        "activity_id"
                    )

                val photoTimestampIndex =
                    it.getColumnIndexOrThrow(
                        "photo_timestamp"
                    )

                val latitudeIndex =
                    it.getColumnIndexOrThrow(
                        "latitude"
                    )

                val longitudeIndex =
                    it.getColumnIndexOrThrow(
                        "longitude"
                    )

                result +=
                    TripPhotoRecord(
                        id =
                            it.getString(
                                it.getColumnIndexOrThrow(
                                    "id"
                                )
                            ),
                        tripId =
                            it.getString(
                                it.getColumnIndexOrThrow(
                                    "trip_id"
                                )
                            ),
                        dayNumber =
                            if (
                                it.isNull(dayIndex)
                            ) {
                                null
                            } else {
                                it.getInt(dayIndex)
                            },
                        stopId =
                            if (
                                it.isNull(stopIndex)
                            ) {
                                null
                            } else {
                                it.getString(
                                    stopIndex
                                )
                            },
                        activityId =
                            if (
                                it.isNull(activityIndex)
                            ) {
                                null
                            } else {
                                it.getString(
                                    activityIndex
                                )
                            },
                        uri =
                            it.getString(
                                it.getColumnIndexOrThrow(
                                    "uri"
                                )
                            ),
                        timestamp =
                            it.getLong(
                                it.getColumnIndexOrThrow(
                                    "timestamp"
                                )
                            ),
                        photoTimestamp =
                            if (
                                it.isNull(
                                    photoTimestampIndex
                                )
                            ) {
                                null
                            } else {
                                it.getLong(
                                    photoTimestampIndex
                                )
                            },
                        latitude =
                            if (
                                it.isNull(latitudeIndex)
                            ) {
                                null
                            } else {
                                it.getDouble(
                                    latitudeIndex
                                )
                            },
                        longitude =
                            if (
                                it.isNull(longitudeIndex)
                            ) {
                                null
                            } else {
                                it.getDouble(
                                    longitudeIndex
                                )
                            }
                    )
            }
        }

        return result
    }

    fun savePlanningDocument(
        document: PlanningDocument
    ) {

        database.writableDatabase
            .insertWithOnConflict(
                "planning_documents",
                null,
                ContentValues().apply {

                    put("id", document.id)
                    put("trip_id", document.tripId)
                    put("uri", document.uri)
                    put(
                        "display_name",
                        document.displayName
                    )
                    put(
                        "mime_type",
                        document.mimeType
                    )
                    put(
                        "timestamp",
                        document.timestamp
                    )

                },
                SQLiteDatabase.CONFLICT_REPLACE
            )
    }

    fun getPlanningDocuments(
        tripId: String
    ): List<PlanningDocument> {

        val result =
            mutableListOf<PlanningDocument>()

        val cursor =
            database.readableDatabase.query(
                "planning_documents",
                null,
                "trip_id = ?",
                arrayOf(tripId),
                null,
                null,
                "timestamp ASC"
            )

        cursor.use {

            while (it.moveToNext()) {

                result +=
                    PlanningDocument(
                        id =
                            it.getString(
                                it.getColumnIndexOrThrow(
                                    "id"
                                )
                            ),
                        tripId = tripId,
                        uri =
                            it.getString(
                                it.getColumnIndexOrThrow(
                                    "uri"
                                )
                            ),
                        displayName =
                            it.getString(
                                it.getColumnIndexOrThrow(
                                    "display_name"
                                )
                            ),
                        mimeType =
                            it.getString(
                                it.getColumnIndexOrThrow(
                                    "mime_type"
                                )
                            ),
                        timestamp =
                            it.getLong(
                                it.getColumnIndexOrThrow(
                                    "timestamp"
                                )
                            )
                    )
            }
        }

        return result
    }
}
