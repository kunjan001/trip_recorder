package com.triprecorder.app

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.ExifInterface
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class PhotoMetadata(
    val uri: String,
    val timestamp: Long?,
    val latitude: Double?,
    val longitude: Double?
)

private data class PhotoPreview(
    val uri: String,
    val bitmap: Bitmap?,
    val metadata: PhotoMetadata
)

@Composable
fun PhotoEvidencePicker(
    selectedPhotos: List<String>,
    onPhotosChanged: (List<String>) -> Unit,
    maxPhotos: Int = 10,
    onPhotoMetadataChanged: (List<PhotoMetadata>) -> Unit = {}
) {

    val context = LocalContext.current

    var photoPreviews by remember {
        mutableStateOf<List<PhotoPreview>>(emptyList())
    }

    val photoPickerLauncher =
        rememberLauncherForActivityResult(
            contract =
                ActivityResultContracts
                    .PickMultipleVisualMedia(maxPhotos)
        ) { uris ->

            if (uris.isEmpty()) {
                return@rememberLauncherForActivityResult
            }

            /*
             * Add newly selected photos to existing photos.
             *
             * Avoid duplicates and respect maxPhotos.
             */
            val mergedPhotos =
                (
                        selectedPhotos +
                                uris.map { it.toString() }
                        )
                    .distinct()
                    .take(maxPhotos)

            /*
             * Persist read permission where supported.
             */
            uris.forEach { uri ->

                try {
                    context.contentResolver
                        .takePersistableUriPermission(
                            uri,
                            Intent.FLAG_GRANT_READ_URI_PERMISSION
                        )
                } catch (_: SecurityException) {
                    /*
                     * Some providers don't support
                     * persistable permissions.
                     */
                }
            }

            onPhotosChanged(mergedPhotos)
        }

    /*
     * Load thumbnails + EXIF metadata.
     */
    LaunchedEffect(selectedPhotos) {

        photoPreviews =
            withContext(Dispatchers.IO) {

                selectedPhotos.mapNotNull { uriString ->

                    try {

                        val uri =
                            Uri.parse(uriString)

                        val metadata =
                            readPhotoMetadata(
                                context = context,
                                uri = uri
                            )

                        val bitmap =
                            loadThumbnail(
                                context = context,
                                uri = uri
                            )

                        PhotoPreview(
                            uri = uriString,
                            bitmap = bitmap,
                            metadata = metadata
                        )

                    } catch (_: Exception) {
                        null
                    }
                }
            }

        onPhotoMetadataChanged(
            photoPreviews.map { it.metadata }
        )
    }

    Column(
        modifier =
            Modifier.fillMaxWidth()
    ) {

        OutlinedButton(
            modifier =
                Modifier.fillMaxWidth(),
            onClick = {

                val remaining =
                    maxPhotos - selectedPhotos.size

                if (remaining <= 0) {
                    return@OutlinedButton
                }

                photoPickerLauncher.launch(
                    PickVisualMediaRequest(
                        ActivityResultContracts
                            .PickVisualMedia
                            .ImageOnly
                    )
                )
            }
        ) {

            Text(
                when {
                    selectedPhotos.isEmpty() ->
                        "Add Photos (optional)"

                    selectedPhotos.size >= maxPhotos ->
                        "${selectedPhotos.size} photo(s) selected — maximum reached"

                    else ->
                        "${selectedPhotos.size} photo(s) selected — Add More"
                }
            )
        }

        if (photoPreviews.isNotEmpty()) {

            Spacer(
                modifier =
                    Modifier.size(8.dp)
            )

            LazyRow(
                horizontalArrangement =
                    Arrangement.spacedBy(12.dp)
            ) {

                items(
                    items = photoPreviews,
                    key = { it.uri }
                ) { preview ->

                    Column(
                        horizontalAlignment =
                            Alignment.CenterHorizontally,
                        modifier =
                            Modifier.size(
                                width = 120.dp,
                                height = 170.dp
                            )
                    ) {

                        Row(
                            modifier =
                                Modifier.fillMaxWidth(),
                            horizontalArrangement =
                                Arrangement.End
                        ) {

                            IconButton(
                                modifier =
                                    Modifier.size(28.dp),
                                onClick = {

                                    val updatedPhotos =
                                        selectedPhotos
                                            .filter {
                                                it != preview.uri
                                            }

                                    onPhotosChanged(
                                        updatedPhotos
                                    )
                                }
                            ) {
                                Text("×")
                            }
                        }

                        if (preview.bitmap != null) {

                            Image(
                                bitmap =
                                    preview.bitmap
                                        .asImageBitmap(),
                                contentDescription =
                                    "Selected photo",
                                modifier =
                                    Modifier
                                        .size(90.dp)
                                        .padding(2.dp)
                            )
                        }

                        Spacer(
                            modifier =
                                Modifier.size(4.dp)
                        )

                        val timestamp =
                            preview.metadata.timestamp

                        if (timestamp != null) {

                            Text(
                                text =
                                    formatPhotoTimestamp(
                                        timestamp
                                    )
                            )
                        } else {

                            Text(
                                text = "No EXIF time"
                            )
                        }

                        val latitude =
                            preview.metadata.latitude

                        val longitude =
                            preview.metadata.longitude

                        if (
                            latitude != null &&
                            longitude != null
                        ) {

                            Text(
                                text =
                                    String.format(
                                        Locale.US,
                                        "%.5f, %.5f",
                                        latitude,
                                        longitude
                                    )
                            )
                        } else {

                            Text(
                                text = "No GPS"
                            )
                        }
                    }
                }
            }
        }
    }
}


/**
 * Reads useful EXIF information from the selected photo.
 */
private fun readPhotoMetadata(
    context: android.content.Context,
    uri: Uri
): PhotoMetadata {

    var timestamp: Long? = null
    var latitude: Double? = null
    var longitude: Double? = null

    context.contentResolver
        .openFileDescriptor(uri, "r")
        ?.use { parcelFileDescriptor ->

            val exif =
                ExifInterface(
                    parcelFileDescriptor.fileDescriptor
                )

            /*
             * Prefer DateTimeOriginal.
             */
            val dateTime =
                exif.getAttribute(
                    ExifInterface.TAG_DATETIME_ORIGINAL
                )
                    ?: exif.getAttribute(
                        ExifInterface.TAG_DATETIME
                    )

            if (dateTime != null) {

                timestamp =
                    parseExifDateTime(
                        dateTime
                    )
            }

            /*
             * Read GPS coordinates.
             */
            val latLong =
                FloatArray(2)

            if (
                exif.getLatLong(latLong)
            ) {

                latitude =
                    latLong[0].toDouble()

                longitude =
                    latLong[1].toDouble()
            }
        }

    return PhotoMetadata(
        uri = uri.toString(),
        timestamp = timestamp,
        latitude = latitude,
        longitude = longitude
    )
}


/**
 * Loads a small thumbnail instead of the full-resolution photo.
 *
 * This prevents large camera images from consuming
 * excessive memory.
 */
private fun loadThumbnail(
    context: android.content.Context,
    uri: Uri
): Bitmap? {

    val boundsOptions =
        BitmapFactory.Options().apply {
            inJustDecodeBounds = true
        }

    context.contentResolver
        .openInputStream(uri)
        ?.use { inputStream ->
            BitmapFactory.decodeStream(
                inputStream,
                null,
                boundsOptions
            )
        }

    val sampleSize =
        calculateSampleSize(
            width = boundsOptions.outWidth,
            height = boundsOptions.outHeight,
            targetSize = 300
        )

    val decodeOptions =
        BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig =
                Bitmap.Config.RGB_565
        }

    return context.contentResolver
        .openInputStream(uri)
        ?.use { inputStream ->
            BitmapFactory.decodeStream(
                inputStream,
                null,
                decodeOptions
            )
        }
}


/**
 * Calculates a reasonable downsampling factor.
 */
private fun calculateSampleSize(
    width: Int,
    height: Int,
    targetSize: Int
): Int {

    if (
        width <= 0 ||
        height <= 0
    ) {
        return 1
    }

    var sampleSize = 1

    while (
        width / (sampleSize * 2) >= targetSize &&
        height / (sampleSize * 2) >= targetSize
    ) {
        sampleSize *= 2
    }

    return sampleSize
}


/**
 * EXIF commonly stores dates as:
 *
 * yyyy:MM:dd HH:mm:ss
 */
private fun parseExifDateTime(
    value: String
): Long? {

    return try {

        val formatter =
            SimpleDateFormat(
                "yyyy:MM:dd HH:mm:ss",
                Locale.US
            )

        formatter.isLenient = false

        formatter
            .parse(value)
            ?.time

    } catch (_: Exception) {
        null
    }
}


private fun formatPhotoTimestamp(
    timestamp: Long
): String {

    return SimpleDateFormat(
        "dd MMM HH:mm",
        Locale.getDefault()
    ).format(
        Date(timestamp)
    )
}