package com.triprecorder.app

import android.content.ContentResolver
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.MediaStore
import android.provider.OpenableColumns
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import android.widget.Toast
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun AiEvidenceSelectionScreen(
    tripId: String,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val repository = remember { TripRepository(context) }
    val voiceRepository = remember { VoiceNoteRepository(context) }

    val photos = remember(tripId) {
        val recordedPhotos = repository.getAllTripPhotos(tripId)
        // Expense receipts/photos are stored in expense_photos, not trip_photos.
        // Wrap them as in-memory evidence records so they can be selected, copied,
        // and linked back to their originating expense without changing the DB schema.
        val expensePhotos = repository.getExpenses(tripId).flatMap { expense ->
            expense.photoUris.mapIndexed { index, uri ->
                TripPhotoRecord(
                    id = "expense-photo-${expense.id}-$index",
                    tripId = tripId,
                    dayNumber = expense.dayNumber,
                    stopId = expense.stopId,
                    uri = uri,
                    timestamp = expense.timestamp,
                    expenseId = expense.id
                )
            }
        }
        (recordedPhotos + expensePhotos).sortedBy { it.timestamp }
    }
    val voiceNotes = remember(tripId) {
        voiceRepository.getForTrip(tripId).sortedBy { it.timestamp }
    }
    val planningDocuments = remember(tripId) {
        repository.getPlanningDocuments(tripId).sortedBy { it.timestamp }
    }

    var selectedPhotos by remember(tripId) {
        mutableStateOf(photos.map { it.id }.toSet())
    }
    var selectedVoiceNotes by remember(tripId) {
        mutableStateOf(voiceNotes.map { it.id }.toSet())
    }
    var selectedPlanningDocuments by remember(tripId) {
        mutableStateOf(planningDocuments.map { it.id }.toSet())
    }
    var exporting by remember { mutableStateOf(false) }

    fun selectAllPhotos() {
        selectedPhotos = photos.map { it.id }.toSet()
    }

    fun selectAllVoiceNotes() {
        selectedVoiceNotes = voiceNotes.map { it.id }.toSet()
    }

    fun selectAllPlanningDocuments() {
        selectedPlanningDocuments = planningDocuments.map { it.id }.toSet()
    }

    fun clearAll() {
        selectedPhotos = emptySet()
        selectedVoiceNotes = emptySet()
        selectedPlanningDocuments = emptySet()
    }

    Column(
        Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                "AI Evidence",
                style = MaterialTheme.typography.headlineSmall
            )
            OutlinedButton(onClick = onBack) {
                Text("Back")
            }
        }

        Spacer(Modifier.height(8.dp))

        Text(
            "Select only the evidence you want to send to the external AI. " +
                    "JSON trip data and the AI instructions are always included.",
            style = MaterialTheme.typography.bodyMedium
        )

        Spacer(Modifier.height(10.dp))

        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(onClick = {
                selectAllPhotos()
                selectAllVoiceNotes()
                selectAllPlanningDocuments()
            }) {
                Text("Select all")
            }
            OutlinedButton(onClick = { clearAll() }) {
                Text("Clear")
            }
        }

        Spacer(Modifier.height(10.dp))

        Text(
            "Selected: ${selectedPhotos.size} photos • " +
                    "${selectedVoiceNotes.size} voice • " +
                    "${selectedPlanningDocuments.size} documents",
            style = MaterialTheme.typography.titleMedium
        )

        Spacer(Modifier.height(8.dp))

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                EvidenceSectionHeader(
                    title = "Photos",
                    count = photos.size,
                    selectedCount = selectedPhotos.size,
                    onSelectAll = { selectAllPhotos() },
                    onClear = {
                        selectedPhotos = emptySet()
                    }
                )
            }

            items(
                items = photos,
                key = { "photo-${it.id}" }
            ) { photo ->
                EvidenceCheckboxRow(
                    checked = selectedPhotos.contains(photo.id),
                    onCheckedChange = {
                        selectedPhotos =
                            if (it) selectedPhotos + photo.id
                            else selectedPhotos - photo.id
                    },
                    title = photoDisplayName(context, photo.uri),
                    detail = buildString {
                        append(formatEvidenceDate(photo.timestamp))
                        photo.photoTimestamp?.let {
                            append(" • photo ${formatEvidenceDate(it)}")
                        }
                        if (photo.latitude != null && photo.longitude != null) {
                            append(
                                " • %.5f, %.5f".format(
                                    Locale.US,
                                    photo.latitude,
                                    photo.longitude
                                )
                            )
                        }
                    }
                )
            }

            item {
                EvidenceSectionHeader(
                    title = "Voice notes",
                    count = voiceNotes.size,
                    selectedCount = selectedVoiceNotes.size,
                    onSelectAll = { selectAllVoiceNotes() },
                    onClear = {
                        selectedVoiceNotes = emptySet()
                    }
                )
            }

            items(
                items = voiceNotes,
                key = { "voice-${it.id}" }
            ) { note ->
                EvidenceCheckboxRow(
                    checked = selectedVoiceNotes.contains(note.id),
                    onCheckedChange = {
                        selectedVoiceNotes =
                            if (it) selectedVoiceNotes + note.id
                            else selectedVoiceNotes - note.id
                    },
                    title = "Voice note",
                    detail = buildString {
                        append(formatEvidenceDate(note.timestamp))
                        append(" • ${formatEvidenceDuration(note.durationMillis)}")
                        note.dayNumber?.let { append(" • Day $it") }
                        when {
                            note.activityId != null -> append(" • Activity")
                            note.stopId != null -> append(" • Stop")
                            note.expenseId != null -> append(" • Expense")
                            else -> append(" • Trip")
                        }
                    }
                )
            }

            item {
                EvidenceSectionHeader(
                    title = "Planning documents",
                    count = planningDocuments.size,
                    selectedCount = selectedPlanningDocuments.size,
                    onSelectAll = { selectAllPlanningDocuments() },
                    onClear = {
                        selectedPlanningDocuments = emptySet()
                    }
                )
            }

            items(
                items = planningDocuments,
                key = { "document-${it.id}" }
            ) { document ->
                EvidenceCheckboxRow(
                    checked = selectedPlanningDocuments.contains(document.id),
                    onCheckedChange = {
                        selectedPlanningDocuments =
                            if (it) selectedPlanningDocuments + document.id
                            else selectedPlanningDocuments - document.id
                    },
                    title = document.displayName ?: "Planning document",
                    detail = "${document.mimeType} • ${formatEvidenceDate(document.timestamp)}"
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        Button(
            enabled = !exporting &&
                    (
                            selectedPhotos.isNotEmpty() ||
                                    selectedVoiceNotes.isNotEmpty() ||
                                    selectedPlanningDocuments.isNotEmpty()
                            ),
            onClick = {
                exporting = true
                try {
                    val reconstruction =
                        TripReconstructionBuilder.build(context, tripId)
                            ?: throw IllegalStateException("Trip not found")

                    val selectedPhotoRecords =
                        photos.filter { selectedPhotos.contains(it.id) }
                    val selectedVoiceRecords =
                        voiceNotes.filter { selectedVoiceNotes.contains(it.id) }
                    val selectedPlanningRecords =
                        planningDocuments.filter {
                            selectedPlanningDocuments.contains(it.id)
                        }

                    val result = AiEvidenceExporter.exportAndShare(
                        context = context,
                        reconstruction = reconstruction,
                        photos = selectedPhotoRecords,
                        voiceNotes = selectedVoiceRecords,
                        planningDocuments = selectedPlanningRecords
                    )

                    Toast.makeText(
                        context,
                        "AI evidence prepared: ${result.fileCount} files",
                        Toast.LENGTH_LONG
                    ).show()
                } catch (error: Exception) {
                    Toast.makeText(
                        context,
                        "AI evidence export failed: ${error.message}",
                        Toast.LENGTH_LONG
                    ).show()
                } finally {
                    exporting = false
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                if (exporting) "Preparing…" else "Prepare & Share AI Evidence"
            )
        }
    }
}

@Composable
private fun EvidenceSectionHeader(
    title: String,
    count: Int,
    selectedCount: Int,
    onSelectAll: () -> Unit,
    onClear: () -> Unit
) {
    Card(Modifier.fillMaxWidth()) {
        Column(
            Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    "$title ($selectedCount/$count)",
                    style = MaterialTheme.typography.titleMedium
                )

                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    OutlinedButton(onClick = onSelectAll) {
                        Text("All")
                    }
                    OutlinedButton(onClick = onClear) {
                        Text("None")
                    }
                }
            }
        }
    }
}

@Composable
private fun EvidenceCheckboxRow(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    title: String,
    detail: String
) {
    Card(Modifier.fillMaxWidth()) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(8.dp)
        ) {
            Checkbox(
                checked = checked,
                onCheckedChange = onCheckedChange
            )
            Column(
                Modifier
                    .weight(1f)
                    .padding(top = 6.dp)
            ) {
                Text(
                    title,
                    style = MaterialTheme.typography.bodyLarge
                )
                Text(
                    detail,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}

private fun photoDisplayName(
    context: Context,
    uriString: String
): String {
    val uri = Uri.parse(uriString)
    return try {
        context.contentResolver.query(
            uri,
            arrayOf(OpenableColumns.DISPLAY_NAME),
            null,
            null,
            null
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (index >= 0) {
                    cursor.getString(index)?.takeIf { it.isNotBlank() }
                        ?: "Photo"
                } else {
                    "Photo"
                }
            } else {
                "Photo"
            }
        } ?: "Photo"
    } catch (_: Exception) {
        "Photo"
    }
}

private fun formatEvidenceDate(timestamp: Long): String =
    SimpleDateFormat(
        "dd MMM yyyy HH:mm",
        Locale.getDefault()
    ).format(Date(timestamp))

private fun formatEvidenceDuration(millis: Long): String {
    val totalSeconds = millis.coerceAtLeast(0L) / 1000L
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return "%02d:%02d".format(Locale.US, minutes, seconds)
}

object AiEvidenceExporter {

    data class ExportResult(
        val fileCount: Int
    )

    fun exportAndShare(
        context: Context,
        reconstruction: ReconstructedTrip,
        photos: List<TripPhotoRecord>,
        voiceNotes: List<VoiceNoteRecord>,
        planningDocuments: List<PlanningDocument>
    ): ExportResult {
        val exportUris = ArrayList<Uri>()

        // These two files are always included.
        exportUris += TripExport.exportJson(context, reconstruction).uri

        val manifest = buildManifest(
            reconstruction = reconstruction,
            photos = photos,
            voiceNotes = voiceNotes,
            planningDocuments = planningDocuments,
            resolver = context.contentResolver
        )

        val prompt = AiReportPrompt.build(
            reconstruction = reconstruction,
            evidenceManifest = manifest
        )

        val manifestFile = TripExport.exportText(
            context = context,
            displayName = "evidence_manifest_${safeFolderName(reconstruction.trip.name)}.json",
            text = EvidenceTraceability.toJson(
                trip = reconstruction.trip,
                references = manifest.references
            )
        )
        exportUris += manifestFile.uri

        val promptFile = TripExport.exportText(
            context = context,
            displayName = TripExport.aiPromptFileName(reconstruction.trip.name),
            text = prompt
        )
        exportUris += promptFile.uri

        val folder =
            "Download/TripRecorder/AI_Report/${safeFolderName(reconstruction.trip.name)}"

        photos.forEachIndexed { index, photo ->
            exportUris += copyContentUriToDownloads(
                context = context,
                sourceUri = Uri.parse(photo.uri),
                displayName = buildEvidenceFileName(
                    "photo",
                    index + 1,
                    photo.uri,
                    context.contentResolver
                ),
                relativePath = folder
            )
        }

        voiceNotes.forEachIndexed { index, note ->
            exportUris += copyFileToDownloads(
                context = context,
                sourceFile = File(note.filePath),
                displayName = "voice_${"%03d".format(index + 1)}.m4a",
                mimeType = "audio/mp4",
                relativePath = folder
            )
        }

        planningDocuments.forEachIndexed { index, document ->
            exportUris += copyContentUriToDownloads(
                context = context,
                sourceUri = Uri.parse(document.uri),
                displayName = buildEvidenceFileName(
                    "planning_${index + 1}",
                    0,
                    document.uri,
                    context.contentResolver
                ),
                relativePath = folder
            )
        }

        val shareIntent = Intent(Intent.ACTION_SEND_MULTIPLE).apply {
            type = "*/*"
            putParcelableArrayListExtra(Intent.EXTRA_STREAM, exportUris)
            putExtra(
                Intent.EXTRA_SUBJECT,
                "AI Trip Report Evidence - ${reconstruction.trip.name}"
            )
            putExtra(
                Intent.EXTRA_TEXT,
                "TripRecorder AI evidence package. " +
                        "Use the attached JSON and AI prompt with the selected evidence."
            )
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }

        val chooser = Intent.createChooser(
            shareIntent,
            "Share AI trip evidence"
        ).apply {
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }

        context.startActivity(chooser)

        return ExportResult(exportUris.size)
    }

    private fun buildManifest(
        reconstruction: ReconstructedTrip,
        photos: List<TripPhotoRecord>,
        voiceNotes: List<VoiceNoteRecord>,
        planningDocuments: List<PlanningDocument>,
        resolver: ContentResolver
    ): AiEvidenceManifest {
        val photoNames = photos.mapIndexed { index, photo ->
            buildEvidenceFileName(
                "photo",
                index + 1,
                photo.uri,
                resolver
            )
        }
        val voiceNames = voiceNotes.mapIndexed { index, _ ->
            "voice_${"%03d".format(index + 1)}.m4a"
        }
        val planningNames = planningDocuments.mapIndexed { index, document ->
            buildEvidenceFileName(
                "planning_${index + 1}",
                0,
                document.uri,
                resolver
            )
        }

        val references = EvidenceTraceability.build(
            photos = photos,
            voiceNotes = voiceNotes,
            planningDocuments = planningDocuments,
            fileNameForPhoto = { index, photo ->
                buildEvidenceFileName(
                    "photo",
                    index,
                    photo.uri,
                    resolver
                )
            },
            fileNameForVoice = { index, _ ->
                "voice_${"%03d".format(index)}.m4a"
            },
            fileNameForPlanning = { index, document ->
                buildEvidenceFileName(
                    "planning_$index",
                    0,
                    document.uri,
                    resolver
                )
            }
        )

        return AiEvidenceManifest(
            selectedPhotoCount = photos.size,
            selectedVoiceNoteCount = voiceNotes.size,
            selectedPlanningDocumentCount = planningDocuments.size,
            photoNames = photoNames,
            voiceNoteNames = voiceNames,
            planningDocumentNames = planningNames,
            references = references
        )
    }

    private fun copyContentUriToDownloads(
        context: Context,
        sourceUri: Uri,
        displayName: String,
        relativePath: String
    ): Uri {
        val mimeType =
            context.contentResolver.getType(sourceUri)
                ?: "application/octet-stream"

        val values = android.content.ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, displayName)
            put(MediaStore.Downloads.MIME_TYPE, mimeType)
            put(MediaStore.Downloads.RELATIVE_PATH, relativePath)
            put(MediaStore.Downloads.IS_PENDING, 1)
        }

        val collection =
            MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)

        val outputUri =
            context.contentResolver.insert(collection, values)
                ?: throw IllegalStateException(
                    "Could not create download file: $displayName"
                )

        try {
            context.contentResolver.openOutputStream(outputUri)?.use { output ->
                context.contentResolver.openInputStream(sourceUri)?.use { input ->
                    input.copyTo(output)
                } ?: throw IllegalStateException(
                    "Could not read source: $sourceUri"
                )
            } ?: throw IllegalStateException(
                "Could not open destination: $outputUri"
            )

            context.contentResolver.update(
                outputUri,
                ContentValues().apply {
                    put(MediaStore.Downloads.IS_PENDING, 0)
                },
                null,
                null
            )

            return outputUri
        } catch (error: Exception) {
            context.contentResolver.delete(outputUri, null, null)
            throw error
        }
    }

    private fun copyFileToDownloads(
        context: Context,
        sourceFile: File,
        displayName: String,
        mimeType: String,
        relativePath: String
    ): Uri {
        if (!sourceFile.exists()) {
            throw IllegalStateException(
                "Voice note file not found: ${sourceFile.name}"
            )
        }

        val values = android.content.ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, displayName)
            put(MediaStore.Downloads.MIME_TYPE, mimeType)
            put(MediaStore.Downloads.RELATIVE_PATH, relativePath)
            put(MediaStore.Downloads.IS_PENDING, 1)
        }

        val collection =
            MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)

        val outputUri =
            context.contentResolver.insert(collection, values)
                ?: throw IllegalStateException(
                    "Could not create download file: $displayName"
                )

        try {
            context.contentResolver.openOutputStream(outputUri)?.use { output ->
                sourceFile.inputStream().use { input ->
                    input.copyTo(output)
                }
            } ?: throw IllegalStateException(
                "Could not open destination: $outputUri"
            )

            context.contentResolver.update(
                outputUri,
                ContentValues().apply {
                    put(MediaStore.Downloads.IS_PENDING, 0)
                },
                null,
                null
            )

            return outputUri
        } catch (error: Exception) {
            context.contentResolver.delete(outputUri, null, null)
            throw error
        }
    }

    private fun buildEvidenceFileName(
        prefix: String,
        index: Int,
        originalNameOrUri: String,
        resolver: ContentResolver?
    ): String {
        val originalName =
            if (resolver != null) {
                queryDisplayName(resolver, Uri.parse(originalNameOrUri))
            } else {
                originalNameOrUri
            }

        val cleaned =
            originalName
                .substringAfterLast('/')
                .replace(Regex("[^A-Za-z0-9._-]"), "_")
                .ifBlank { "evidence" }

        return if (index > 0) {
            "${prefix}_${"%03d".format(index)}_$cleaned"
        } else {
            "${prefix}_$cleaned"
        }
    }

    private fun queryDisplayName(
        resolver: ContentResolver,
        uri: Uri
    ): String {
        return try {
            resolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val index =
                        cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (index >= 0) {
                        cursor.getString(index)
                            ?.takeIf { it.isNotBlank() }
                            ?: "photo"
                    } else {
                        "photo"
                    }
                } else {
                    "photo"
                }
            } ?: "photo"
        } catch (_: Exception) {
            "photo"
        }
    }

    private fun safeFolderName(name: String): String =
        name.replace(Regex("[^A-Za-z0-9._-]"), "_")
            .trim('_')
            .ifBlank { "trip" }
}

data class AiEvidenceManifest(
    val selectedPhotoCount: Int,
    val selectedVoiceNoteCount: Int,
    val selectedPlanningDocumentCount: Int,
    val photoNames: List<String>,
    val voiceNoteNames: List<String>,
    val planningDocumentNames: List<String>,
    val references: List<EvidenceReference>
)
