package com.triprecorder.app

import android.content.Context
import android.media.ExifInterface
import android.net.Uri
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

object PhotoMetadataReader {

    fun read(
        context: Context,
        uriString: String
    ): PhotoMetadata {
        val uri = Uri.parse(uriString)

        return try {
            context.contentResolver.openInputStream(uri)?.use { input ->
                val exif = ExifInterface(input)
                val latLong = FloatArray(2)
                val hasLocation = exif.getLatLong(latLong)

                PhotoMetadata(
                    uri = uriString,
                    timestamp = readTimestamp(exif),
                    latitude = if (hasLocation) latLong[0].toDouble() else null,
                    longitude = if (hasLocation) latLong[1].toDouble() else null
                )
            } ?: PhotoMetadata(uri = uriString, timestamp = null, latitude = null, longitude = null)
        } catch (_: Exception) {
            // The photo is still valid evidence even if its EXIF cannot be read.
            PhotoMetadata(uri = uriString, timestamp = null, latitude = null, longitude = null)
        }
    }

    private fun readTimestamp(exif: ExifInterface): Long? {
        val raw = exif.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL)
            ?: exif.getAttribute(ExifInterface.TAG_DATETIME)
            ?: return null

        val offset = exif.getAttribute(ExifInterface.TAG_OFFSET_TIME_ORIGINAL)

        return try {
            val format = SimpleDateFormat("yyyy:MM:dd HH:mm:ss", Locale.US)
            if (!offset.isNullOrBlank()) {
                format.timeZone = parseOffsetTimeZone(offset) ?: TimeZone.getDefault()
            } else {
                // EXIF DateTime has no timezone in many phones, so use device local time.
                format.timeZone = TimeZone.getDefault()
            }
            format.parse(raw)?.time
        } catch (_: Exception) {
            null
        }
    }

    private fun parseOffsetTimeZone(offset: String): TimeZone? {
        val normalized = when {
            offset.matches(Regex("[+-]\\d{2}:?\\d{2}")) -> {
                if (offset.contains(":")) offset else offset.substring(0, 3) + ":" + offset.substring(3)
            }
            else -> return null
        }

        return try {
            TimeZone.getTimeZone("GMT$normalized")
        } catch (_: Exception) {
            null
        }
    }
}
