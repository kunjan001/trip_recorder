package com.triprecorder.app

import android.content.Context
import java.util.UUID
import kotlin.math.roundToInt

/**
 * Creates deterministic trip data using the same repository used by the real app.
 * No GPS service is started and no real device location is read.
 */
object TripSimulationEngine {

    data class Result(
        val tripId: String,
        val days: Int,
        val gpsPoints: Int,
        val stops: Int,
        val activities: Int,
        val expenses: Int,
        val distanceKm: Double
    )

    private data class RoutePoint(
        val lat: Double,
        val lon: Double
    )

    fun run(context: Context, scenario: Scenario): Result {
        val repository = TripRepository(context)
        val now = System.currentTimeMillis()
        val tripId = UUID.randomUUID().toString()

        val trip = Trip(
            id = tripId,
            name = "SIM • ${scenario.label}",
            status = TripStatus.COMPLETED,
            currentDay = scenario.days,
            mode = TripMode.DRIVING,
            startDate = now,
            endDate = now + scenario.totalDurationMillis,
            planningNotes = "SIMULATED DATA — not a real trip. Scenario: ${scenario.label}."
        )
        repository.saveTrip(trip)

        var totalGps = 0
        var totalStops = 0
        var totalActivities = 0
        var totalExpenses = 0
        var totalDistanceMeters = 0.0

        val dayRoutes = buildDayRoutes(scenario)

        dayRoutes.forEachIndexed { index, route ->
            val day = index + 1
            val dayStart = now + day * 1_000L
            val dayDuration = scenario.dayDurationsMillis[index]
            val dayEnd = dayStart + dayDuration

            repository.saveTripDay(
                TripDayRecord(
                    id = UUID.randomUUID().toString(),
                    tripId = tripId,
                    dayNumber = day,
                    startTime = dayStart,
                    endTime = dayEnd
                )
            )

            val timestamps = route.mapIndexed { pointIndex, _ ->
                dayStart + ((dayDuration - 60_000L).coerceAtLeast(60_000L) * pointIndex / route.lastIndex.coerceAtLeast(1))
            }

            route.forEachIndexed { pointIndex, point ->
                val previous = route.getOrNull(pointIndex - 1)
                val speed = if (previous == null) 0f else 70f
                repository.saveLocationPoint(
                    tripId = tripId,
                    dayNumber = day,
                    timestamp = timestamps[pointIndex],
                    latitude = point.lat,
                    longitude = point.lon,
                    accuracy = 8f,
                    speed = speed
                )
                totalGps++
            }

            val dayPoints = route.mapIndexed { pointIndex, point ->
                LocationPoint(point.lat, point.lon, timestamps[pointIndex])
            }
            totalDistanceMeters += DistanceCalculator.calculateMeters(dayPoints)

            val stopsForDay = scenario.stopsPerDay[index]
            stopsForDay.forEach { stopSpec ->
                val stopStart = dayStart + (dayDuration * stopSpec.position).toLong()
                val stopEnd = stopStart + stopSpec.durationMillis
                val location = interpolate(route, stopSpec.position)
                val stopId = UUID.randomUUID().toString()

                repository.saveStop(
                    StopRecord(
                        id = stopId,
                        tripId = tripId,
                        dayNumber = day,
                        type = stopSpec.type,
                        startTime = stopStart,
                        endTime = stopEnd,
                        latitude = location.lat,
                        longitude = location.lon,
                        notes = "Simulated ${stopSpec.type.name.lowercase()} stop"
                    )
                )
                totalStops++

                if (stopSpec.type == StopType.FUEL) {
                    val litres = stopSpec.fuelLitres ?: 35.0
                    val price = stopSpec.fuelPrice ?: 104.0
                    repository.saveExpense(
                        ExpenseRecord(
                            id = UUID.randomUUID().toString(),
                            tripId = tripId,
                            dayNumber = day,
                            stopId = stopId,
                            type = ExpenseType.FUEL,
                            amount = litres * price,
                            quantity = litres,
                            unitPrice = price,
                            paymentMethod = PaymentMethod.UPI,
                            notes = "Simulated fuel purchase",
                            timestamp = stopStart
                        )
                    )
                    totalExpenses++
                } else if (stopSpec.type == StopType.TEA) {
                    repository.saveExpense(
                        ExpenseRecord(
                            id = UUID.randomUUID().toString(),
                            tripId = tripId,
                            dayNumber = day,
                            stopId = stopId,
                            type = ExpenseType.FOOD,
                            amount = 260.0,
                            quantity = null,
                            unitPrice = null,
                            paymentMethod = PaymentMethod.CASH,
                            notes = "Simulated food expense",
                            timestamp = stopStart
                        )
                    )
                    totalExpenses++
                } else if (stopSpec.type == StopType.TOLL) {
                    repository.saveExpense(
                        ExpenseRecord(
                            id = UUID.randomUUID().toString(),
                            tripId = tripId,
                            dayNumber = day,
                            stopId = stopId,
                            type = ExpenseType.TOLL,
                            amount = 180.0,
                            quantity = null,
                            unitPrice = null,
                            paymentMethod = PaymentMethod.UPI,
                            notes = "Simulated toll",
                            timestamp = stopStart
                        )
                    )
                    totalExpenses++
                }
            }

            scenario.activitiesPerDay[index].forEach { activitySpec ->
                val activityStart = dayStart + (dayDuration * activitySpec.position).toLong()
                val activityEnd = activityStart + activitySpec.durationMillis
                repository.saveActivity(
                    ActivityRecord(
                        id = UUID.randomUUID().toString(),
                        tripId = tripId,
                        dayNumber = day,
                        name = activitySpec.name,
                        startTime = activityStart,
                        endTime = activityEnd,
                        notes = "Simulated activity",
                        trackGps = activitySpec.trackGps
                    )
                )
                totalActivities++
            }
        }

        return Result(
            tripId = tripId,
            days = scenario.days,
            gpsPoints = totalGps,
            stops = totalStops,
            activities = totalActivities,
            expenses = totalExpenses,
            distanceKm = totalDistanceMeters / 1000.0
        )
    }

    enum class Scenario(
        val label: String,
        val days: Int,
        val totalDurationMillis: Long,
        val dayDurationsMillis: List<Long>,
        val stopsPerDay: List<List<StopSpec>>,
        val activitiesPerDay: List<List<ActivitySpec>>
    ) {
        QUICK(
            label = "Quick 1-Day",
            days = 1,
            totalDurationMillis = 10 * 60 * 60 * 1000L,
            dayDurationsMillis = listOf(10 * 60 * 60 * 1000L),
            stopsPerDay = listOf(
                listOf(
                    StopSpec(StopType.FUEL, .18, 20 * 60 * 1000L, 32.0, 103.0),
                    StopSpec(StopType.TEA, .52, 25 * 60 * 1000L),
                    StopSpec(StopType.TOLL, .78, 8 * 60 * 1000L)
                )
            ),
            activitiesPerDay = listOf(
                listOf(ActivitySpec("Sightseeing", .62, 75 * 60 * 1000L, false))
            )
        ),

        MULTI_DAY(
            label = "Multi-Day 3-Day",
            days = 3,
            totalDurationMillis = 27 * 60 * 60 * 1000L,
            dayDurationsMillis = listOf(
                9 * 60 * 60 * 1000L,
                9 * 60 * 60 * 1000L,
                9 * 60 * 60 * 1000L
            ),
            stopsPerDay = listOf(
                listOf(
                    StopSpec(StopType.FUEL, .20, 18 * 60 * 1000L, 34.0, 103.0),
                    StopSpec(StopType.TEA, .48, 25 * 60 * 1000L),
                    StopSpec(StopType.TOLL, .73, 8 * 60 * 1000L)
                ),
                listOf(
                    StopSpec(StopType.FUEL, .28, 20 * 60 * 1000L, 38.0, 101.5),
                    StopSpec(StopType.TEA, .58, 30 * 60 * 1000L),
                    StopSpec(StopType.TOLL, .82, 8 * 60 * 1000L)
                ),
                listOf(
                    StopSpec(StopType.FUEL, .34, 20 * 60 * 1000L, 30.0, 102.0),
                    StopSpec(StopType.TEA, .65, 25 * 60 * 1000L),
                    StopSpec(StopType.TOLL, .84, 8 * 60 * 1000L)
                )
            ),
            activitiesPerDay = listOf(
                listOf(ActivitySpec("Temple / Sightseeing", .61, 70 * 60 * 1000L, false)),
                listOf(ActivitySpec("Sanctuary Visit", .64, 100 * 60 * 1000L, false)),
                listOf(ActivitySpec("Final Sightseeing", .56, 80 * 60 * 1000L, false))
            )
        ),

        MESSY(
            label = "Messy / Edge Cases",
            days = 2,
            totalDurationMillis = 18 * 60 * 60 * 1000L,
            dayDurationsMillis = listOf(9 * 60 * 60 * 1000L, 9 * 60 * 60 * 1000L),
            stopsPerDay = listOf(
                listOf(
                    StopSpec(StopType.FUEL, .16, 18 * 60 * 1000L, 36.0, 105.0),
                    StopSpec(StopType.TEA, .47, 22 * 60 * 1000L)
                ),
                listOf(
                    StopSpec(StopType.FUEL, .33, 20 * 60 * 1000L, 20.0, 101.0),
                    StopSpec(StopType.OTHER, .71, 45 * 60 * 1000L),
                    StopSpec(StopType.TOLL, .88, 8 * 60 * 1000L)
                )
            ),
            activitiesPerDay = listOf(
                listOf(ActivitySpec("Long Activity", .62, 130 * 60 * 1000L, true)),
                listOf(ActivitySpec("Incomplete Activity Example", .60, 45 * 60 * 1000L, false))
            )
        )
    }

    data class StopSpec(
        val type: StopType,
        val position: Double,
        val durationMillis: Long,
        val fuelLitres: Double? = null,
        val fuelPrice: Double? = null
    )

    data class ActivitySpec(
        val name: String,
        val position: Double,
        val durationMillis: Long,
        val trackGps: Boolean
    )

    private fun buildDayRoutes(scenario: Scenario): List<List<RoutePoint>> {
        val anchors = when (scenario) {
            Scenario.QUICK -> listOf(
                RoutePoint(17.3850, 78.4867),
                RoutePoint(17.8500, 78.9000),
                RoutePoint(18.4000, 79.3500),
                RoutePoint(18.9000, 79.8500)
            )
            else -> listOf(
                RoutePoint(17.3850, 78.4867),
                RoutePoint(19.2500, 77.7000),
                RoutePoint(20.9000, 74.7700),
                RoutePoint(21.9500, 74.0000),
                RoutePoint(22.3000, 73.2000),
                RoutePoint(23.0200, 72.5700)
            )
        }

        if (scenario.days == 1) return listOf(interpolateRoute(anchors, 80))

        val result = mutableListOf<List<RoutePoint>>()
        for (day in 0 until scenario.days) {
            val startIndex = ((anchors.size - 1) * day / scenario.days).coerceAtMost(anchors.lastIndex - 1)
            val endIndex = (((anchors.size - 1) * (day + 1)) / scenario.days).coerceAtLeast(startIndex + 1).coerceAtMost(anchors.lastIndex)
            result += interpolateRoute(anchors.subList(startIndex, endIndex + 1), 90)
        }
        return result
    }

    private fun interpolateRoute(anchors: List<RoutePoint>, count: Int): List<RoutePoint> {
        val result = ArrayList<RoutePoint>(count)
        for (i in 0 until count) {
            val t = i.toDouble() / (count - 1).coerceAtLeast(1)
            val scaled = t * (anchors.size - 1)
            val index = scaled.toInt().coerceAtMost(anchors.size - 2)
            val local = scaled - index
            val a = anchors[index]
            val b = anchors[index + 1]
            result += RoutePoint(
                lat = a.lat + (b.lat - a.lat) * local,
                lon = a.lon + (b.lon - a.lon) * local
            )
        }
        return result
    }

    private fun interpolate(route: List<RoutePoint>, position: Double): RoutePoint {
        val index = (position.coerceIn(0.0, 1.0) * (route.size - 1)).roundToInt()
        return route[index.coerceIn(0, route.lastIndex)]
    }
}
