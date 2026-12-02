package com.triprecorder.app

import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

object DistanceCalculator {

    private const val EARTH_RADIUS_METERS = 6_371_000.0

    /*
     * Ignore an individual GPS segment if its implied speed
     * is unrealistically high.
     *
     * 200 km/h gives some safety margin for GPS errors while
     * still allowing normal road travel.
     */
    private const val MAX_REASONABLE_SPEED_MPS = 200.0 / 3.6

    fun calculateMeters(
        points: List<LocationPoint>
    ): Double {

        if (points.size < 2) {
            return 0.0
        }

        var totalMeters = 0.0

        for (i in 1 until points.size) {

            val previous = points[i - 1]
            val current = points[i]

            val timeSeconds =
                (current.timestamp - previous.timestamp) / 1000.0

            /*
             * Ignore invalid or duplicate timestamps.
             */
            if (timeSeconds <= 0.0) {
                continue
            }

            val segmentMeters =
                haversineMeters(
                    previous.latitude,
                    previous.longitude,
                    current.latitude,
                    current.longitude
                )

            /*
             * Ignore obvious GPS jumps.
             */
            val impliedSpeed =
                segmentMeters / timeSeconds

            if (impliedSpeed > MAX_REASONABLE_SPEED_MPS) {
                continue
            }

            totalMeters += segmentMeters
        }

        return totalMeters
    }

    private fun haversineMeters(
        latitude1: Double,
        longitude1: Double,
        latitude2: Double,
        longitude2: Double
    ): Double {

        val lat1 = Math.toRadians(latitude1)
        val lat2 = Math.toRadians(latitude2)

        val deltaLat =
            Math.toRadians(latitude2 - latitude1)

        val deltaLon =
            Math.toRadians(longitude2 - longitude1)

        val a =
            sin(deltaLat / 2) * sin(deltaLat / 2) +
                    cos(lat1) *
                    cos(lat2) *
                    sin(deltaLon / 2) *
                    sin(deltaLon / 2)

        val c =
            2.0 * atan2(
                sqrt(a),
                sqrt(1.0 - a)
            )

        return EARTH_RADIUS_METERS * c
    }
}