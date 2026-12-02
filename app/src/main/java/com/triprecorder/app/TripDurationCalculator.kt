package com.triprecorder.app

data class DurationSummary(
    val dayDurationMillis: Long,
    val activityDurationMillis: Long,
    val stopDurationMillis: Long,
    val estimatedDrivingDurationMillis: Long
)

object TripDurationCalculator {

    fun calculateDaySummary(
        day: TripDayRecord,
        activities: List<ActivityRecord>,
        stops: List<StopRecord>,
        now: Long = System.currentTimeMillis()
    ): DurationSummary {

        val dayEnd = day.endTime ?: now

        val dayDuration =
            (dayEnd - day.startTime).coerceAtLeast(0L)

        val intervals = mutableListOf<LongRange>()

        activities
            .filter { it.dayNumber == day.dayNumber }
            .forEach { activity ->

                val start = activity.startTime
                val end = activity.endTime ?: now

                if (end > start) {
                    intervals += start..end
                }
            }

        stops
            .filter { it.dayNumber == day.dayNumber }
            .forEach { stop ->

                val start = stop.startTime
                val end = stop.endTime ?: now

                if (end > start) {
                    intervals += start..end
                }
            }

        val mergedIntervals =
            mergeIntervals(intervals)

        val activityDuration =
            activities
                .filter { it.dayNumber == day.dayNumber }
                .sumOf { activity ->
                    val end = activity.endTime ?: now
                    (end - activity.startTime).coerceAtLeast(0L)
                }

        val stopDuration =
            stops
                .filter { it.dayNumber == day.dayNumber }
                .sumOf { stop ->
                    val end = stop.endTime ?: now
                    (end - stop.startTime).coerceAtLeast(0L)
                }

        val nonDrivingDuration =
            mergedIntervals.sumOf { interval ->
                (interval.last - interval.first)
                    .coerceAtLeast(0L)
            }

        val estimatedDrivingDuration =
            (dayDuration - nonDrivingDuration)
                .coerceAtLeast(0L)

        return DurationSummary(
            dayDurationMillis = dayDuration,
            activityDurationMillis = activityDuration,
            stopDurationMillis = stopDuration,
            estimatedDrivingDurationMillis =
                estimatedDrivingDuration
        )
    }

    private fun mergeIntervals(
        intervals: List<LongRange>
    ): List<LongRange> {

        if (intervals.isEmpty()) {
            return emptyList()
        }

        val sorted =
            intervals.sortedBy { it.first }

        val result =
            mutableListOf<LongRange>()

        var currentStart = sorted.first().first
        var currentEnd = sorted.first().last

        for (i in 1 until sorted.size) {

            val next = sorted[i]

            if (next.first <= currentEnd) {
                currentEnd =
                    maxOf(currentEnd, next.last)
            } else {
                result += currentStart..currentEnd

                currentStart = next.first
                currentEnd = next.last
            }
        }

        result += currentStart..currentEnd

        return result
    }
}