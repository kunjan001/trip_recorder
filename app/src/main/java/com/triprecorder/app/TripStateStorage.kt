package com.triprecorder.app

import android.content.Context

class TripStateStorage(context: Context) {

    private val preferences =
        context.getSharedPreferences(
            "trip_state",
            Context.MODE_PRIVATE
        )

    fun saveCurrentTripId(tripId: String) {
        preferences.edit()
            .putString("currentTripId", tripId)
            .apply()
    }

    fun getCurrentTripId(): String? {
        return preferences.getString(
            "currentTripId",
            null
        )
    }

    fun clearCurrentTripId() {
        preferences.edit()
            .remove("currentTripId")
            .apply()
    }
}