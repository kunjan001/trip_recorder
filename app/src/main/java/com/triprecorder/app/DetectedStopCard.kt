package com.triprecorder.app

import android.content.Intent
import android.graphics.BitmapFactory
import android.location.Geocoder
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun DetectedStopCard(
    stop: DetectedStopRecord,
    onIgnore: () -> Unit,
    onClassify: (
        StopType,
        Double?,
        PaymentMethod?,
        String?,
        List<String>
    ) -> Unit,
    onFuelClassify: (
        Double?,
        Double?,
        Double?,
        PaymentMethod?,
        String?,
        List<String>
    ) -> Unit
) {

    var showTypes by remember {
        mutableStateOf(false)
    }

    var selectedType by remember {
        mutableStateOf<StopType?>(null)
    }

    var notes by remember {
        mutableStateOf("")
    }

    var amountText by remember { mutableStateOf("") }
    var quantityText by remember { mutableStateOf("") }
    var unitPriceText by remember { mutableStateOf("") }
    var payment by remember { mutableStateOf<PaymentMethod?>(null) }

    var selectedPhotos by remember {
        mutableStateOf<List<String>>(
            emptyList()
        )
    }

    var address by remember {
        mutableStateOf<String?>(null)
    }

    var loadingAddress by remember {
        mutableStateOf(false)
    }

    var photoBitmaps by remember {
        mutableStateOf<List<android.graphics.Bitmap>>(
            emptyList()
        )
    }

    val context = LocalContext.current

    /*
     * Android Photo Picker.
     *
     * No broad photo/storage permission.
     */
    val photoPickerLauncher =
        rememberLauncherForActivityResult(
            contract =
                ActivityResultContracts
                    .PickMultipleVisualMedia(
                        10
                    )
        ) { uris ->

            selectedPhotos =
                uris.map { uri ->

                    try {
                        context.contentResolver
                            .takePersistableUriPermission(
                                uri,
                                Intent.FLAG_GRANT_READ_URI_PERMISSION
                            )
                    } catch (_: SecurityException) {
                        /*
                         * Some Photo Picker providers don't
                         * support persistable permissions.
                         *
                         * The URI is still usable for the
                         * current selection.
                         */
                    }

                    uri.toString()
                }
        }

    /*
     * Load thumbnails whenever the selected photo list changes.
     */
    LaunchedEffect(selectedPhotos) {

        photoBitmaps =
            withContext(Dispatchers.IO) {

                selectedPhotos.mapNotNull { uriString ->

                    try {

                        val uri =
                            android.net.Uri.parse(
                                uriString
                            )

                        context.contentResolver
                            .openInputStream(uri)
                            ?.use { inputStream ->

                                BitmapFactory
                                    .decodeStream(
                                        inputStream
                                    )
                            }

                    } catch (_: Exception) {

                        null
                    }
                }
            }
    }

    /*
     * Reverse geocoding.
     */
    LaunchedEffect(
        stop.latitude,
        stop.longitude
    ) {
        loadingAddress = true

        address =
            reverseGeocode(
                context = context,
                latitude = stop.latitude,
                longitude = stop.longitude
            )

        loadingAddress = false
    }

    Card(
        modifier =
            Modifier.fillMaxWidth()
    ) {

        Column(
            modifier =
                Modifier.padding(16.dp)
        ) {

            Text(
                text =
                    formatTime(
                        stop.startTime
                    ),
                style =
                    MaterialTheme.typography.titleMedium
            )

            Spacer(
                modifier =
                    Modifier.height(6.dp)
            )

            val durationText =
                if (stop.endTime != null) {

                    val minutes =
                        (
                                stop.endTime -
                                        stop.startTime
                                ) / 60_000L

                    "$minutes minutes"

                } else {
                    "Still stopped"
                }

            Text(
                text =
                    "Duration: $durationText"
            )

            Spacer(
                modifier =
                    Modifier.height(8.dp)
            )

            if (loadingAddress) {

                Text(
                    text =
                        "Finding location..."
                )

            } else if (
                !address.isNullOrBlank()
            ) {

                Text(
                    text =
                        "📍 $address"
                )
            }

            Spacer(
                modifier =
                    Modifier.height(4.dp)
            )

            Text(
                text =
                    "GPS: " +
                            "%.5f, %.5f".format(
                                Locale.US,
                                stop.latitude,
                                stop.longitude
                            ),
                style =
                    MaterialTheme.typography.bodySmall
            )

            Spacer(
                modifier =
                    Modifier.height(12.dp)
            )

            if (!showTypes) {

                Row(
                    horizontalArrangement =
                        Arrangement.spacedBy(8.dp)
                ) {

                    Button(
                        onClick = {
                            showTypes = true
                        }
                    ) {
                        Text("Classify")
                    }

                    OutlinedButton(
                        onClick = onIgnore
                    ) {
                        Text("Ignore")
                    }
                }

            } else {

                if (
                    selectedType == null
                ) {

                    Text(
                        text =
                            "What was this stop?",
                        style =
                            MaterialTheme.typography
                                .titleSmall
                    )

                    Spacer(
                        modifier =
                            Modifier.height(8.dp)
                    )

                    StopType.values()
                        .forEach { type ->

                            OutlinedButton(
                                modifier =
                                    Modifier
                                        .fillMaxWidth(),
                                onClick = {
                                    selectedType =
                                        type
                                }
                            ) {

                                Text(
                                    type.name.replace(
                                        "_",
                                        " "
                                    )
                                )
                            }

                            Spacer(
                                modifier =
                                    Modifier.height(4.dp)
                            )
                        }

                } else {

                    Text(
                        text =
                            "Type: ${
                                selectedType!!
                                    .name
                                    .replace(
                                        "_",
                                        " "
                                    )
                            }",
                        style =
                            MaterialTheme.typography
                                .titleSmall
                    )

                    Spacer(
                        modifier =
                            Modifier.height(8.dp)
                    )

                    if (selectedType == StopType.FUEL) {
                        OutlinedTextField(
                            value = amountText,
                            onValueChange = { amountText = it },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("Amount ₹ (optional)") },
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = quantityText,
                            onValueChange = { quantityText = it },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("Litres (optional)") },
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = unitPriceText,
                            onValueChange = { unitPriceText = it },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("₹ / litre (optional)") },
                            singleLine = true
                        )
                    } else if (selectedType == StopType.TOLL) {
                        OutlinedTextField(
                            value = amountText,
                            onValueChange = { amountText = it },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("Toll amount ₹ (optional)") },
                            singleLine = true
                        )
                    }

                    if (selectedType == StopType.FUEL || selectedType == StopType.TOLL) {
                        Text("Payment method")
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            PaymentMethod.values().forEach { method ->
                                OutlinedButton(onClick = { payment = method }) {
                                    Text(if (payment == method) "✓ ${method.name}" else method.name)
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Notes (optional)") },
                        placeholder = { Text("What happened here?") },
                        minLines = 2,
                        maxLines = 4
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    /*
                     * PHOTO PICKER
                     */
                    PhotoEvidencePicker(
                        selectedPhotos = selectedPhotos,
                        onPhotosChanged = {
                            selectedPhotos = it
                        }
                    )

                    /*
                     * PHOTO THUMBNAILS
                     */
                    if (photoBitmaps.isNotEmpty()) {

                        Spacer(
                            modifier =
                                Modifier.height(10.dp)
                        )

                        Text(
                            text = "Selected photos",
                            style =
                                MaterialTheme.typography
                                    .labelLarge
                        )

                        Spacer(
                            modifier =
                                Modifier.height(6.dp)
                        )

                        LazyRow(
                            horizontalArrangement =
                                Arrangement.spacedBy(8.dp)
                        ) {

                            items(
                                count =
                                    photoBitmaps.size
                            ) { index ->

                                Image(
                                    bitmap =
                                        photoBitmaps[index]
                                            .asImageBitmap(),
                                    contentDescription =
                                        "Selected photo ${index + 1}",
                                    modifier =
                                        Modifier.size(90.dp)
                                )
                            }
                        }
                    }

                    Spacer(
                        modifier =
                            Modifier.height(10.dp)
                    )

                    Row(
                        horizontalArrangement =
                            Arrangement.spacedBy(8.dp)
                    ) {

                        Button(
                            onClick = {

                                if (selectedType == StopType.FUEL) {
                                    onFuelClassify(
                                        amountText.toDoubleOrNull(),
                                        quantityText.toDoubleOrNull(),
                                        unitPriceText.toDoubleOrNull(),
                                        payment,
                                        notes,
                                        selectedPhotos
                                    )
                                } else {
                                    onClassify(
                                        selectedType!!,
                                        amountText.toDoubleOrNull(),
                                        payment,
                                        notes,
                                        selectedPhotos
                                    )
                                }
                            }
                        ) {
                            Text("Save")
                        }

                        OutlinedButton(
                            onClick = {

                                selectedType =
                                    null

                                notes = ""
                                amountText = ""
                                quantityText = ""
                                unitPriceText = ""
                                payment = null

                                selectedPhotos =
                                    emptyList()

                                photoBitmaps =
                                    emptyList()
                            }
                        ) {
                            Text("Change Type")
                        }
                    }
                }
            }
        }
    }
}


private suspend fun reverseGeocode(
    context: android.content.Context,
    latitude: Double,
    longitude: Double
): String? {

    return withContext(
        Dispatchers.IO
    ) {

        try {

            if (
                !Geocoder.isPresent()
            ) {
                return@withContext null
            }

            val geocoder =
                Geocoder(
                    context,
                    Locale.getDefault()
                )

            @Suppress("DEPRECATION")
            val addresses =
                geocoder.getFromLocation(
                    latitude,
                    longitude,
                    1
                )

            addresses
                ?.firstOrNull()
                ?.getAddressLine(0)

        } catch (
            exception: Exception
        ) {

            null
        }
    }
}


private fun formatTime(
    timestamp: Long
): String {

    return SimpleDateFormat(
        "dd MMM yyyy, hh:mm a",
        Locale.getDefault()
    ).format(
        Date(timestamp)
    )
}
