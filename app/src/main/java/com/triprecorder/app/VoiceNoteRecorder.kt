package com.triprecorder.app

import android.Manifest
import android.content.pm.PackageManager
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import java.io.File
import java.util.UUID

@Composable
fun VoiceNoteRecorder(
    tripId: String,
    dayNumber: Int? = null,
    activityId: String? = null,
    stopId: String? = null,
    expenseId: String? = null
) {
    val context = LocalContext.current
    val repository = remember { VoiceNoteRepository(context) }

    var isRecording by remember { mutableStateOf(false) }
    var recordingStartTime by remember { mutableLongStateOf(0L) }
    var elapsedMillis by remember { mutableLongStateOf(0L) }

    var recorder by remember { mutableStateOf<MediaRecorder?>(null) }
    var currentFile by remember { mutableStateOf<File?>(null) }

    fun loadNotes(): List<VoiceNoteRecord> =
        when {
            activityId != null ->
                repository.getForActivity(activityId)

            stopId != null ->
                repository.getForStop(stopId)

            expenseId != null ->
                repository.getForExpense(expenseId)

            dayNumber != null ->
                repository.getForDayUnattached(tripId, dayNumber)

            else ->
                repository.getForTripUnattached(tripId)
        }

    var notes by remember(tripId, dayNumber, activityId, stopId, expenseId) {
        mutableStateOf(loadNotes())
    }

    var playingId by remember { mutableStateOf<String?>(null) }
    var player by remember { mutableStateOf<MediaPlayer?>(null) }

    /*
     * Actually start recording after permission has been granted.
     */
    fun startRecordingNow() {
        if (isRecording) return

        val file = File(
            context.filesDir,
            "voice_${UUID.randomUUID()}.m4a"
        )

        val newRecorder = MediaRecorder(context)

        try {
            newRecorder.setAudioSource(MediaRecorder.AudioSource.MIC)
            newRecorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            newRecorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            newRecorder.setAudioEncodingBitRate(128_000)
            newRecorder.setAudioSamplingRate(44_100)
            newRecorder.setOutputFile(file.absolutePath)

            newRecorder.prepare()
            newRecorder.start()

            recorder = newRecorder
            currentFile = file
            recordingStartTime = System.currentTimeMillis()
            elapsedMillis = 0L
            isRecording = true

        } catch (exception: Exception) {
            try {
                newRecorder.reset()
            } catch (_: Exception) {
            }

            newRecorder.release()

            file.delete()

            Toast.makeText(
                context,
                "Unable to start recording: ${exception.message}",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    /*
     * Ask Android for microphone permission only when
     * the user actually taps Record.
     */
    val microphonePermissionLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) { granted ->

            if (granted) {
                startRecordingNow()
            } else {
                Toast.makeText(
                    context,
                    "Microphone permission is required to record voice notes.",
                    Toast.LENGTH_LONG
                ).show()
            }
        }

    fun startRecording() {
        if (ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
        ) {
            startRecordingNow()
        } else {
            microphonePermissionLauncher.launch(
                Manifest.permission.RECORD_AUDIO
            )
        }
    }

    fun stopRecording() {
        if (!isRecording) return

        val activeRecorder = recorder
        val file = currentFile
        val duration =
            System.currentTimeMillis() - recordingStartTime

        try {
            activeRecorder?.stop()
        } catch (_: Exception) {
            file?.delete()

            activeRecorder?.release()
            recorder = null
            currentFile = null
            isRecording = false
            return
        }

        activeRecorder?.release()
        recorder = null
        isRecording = false

        if (file != null && file.exists() && file.length() > 0) {

            val note = VoiceNoteRecord(
                id = UUID.randomUUID().toString(),
                tripId = tripId,
                dayNumber = dayNumber,
                activityId = activityId,
                stopId = stopId,
                expenseId = expenseId,
                filePath = file.absolutePath,
                timestamp = recordingStartTime,
                durationMillis = duration
            )

            repository.save(note)

            notes = loadNotes()
        } else {
            file?.delete()
        }

        currentFile = null
    }

    /*
     * Update recording timer.
     */
    LaunchedEffect(isRecording) {
        if (!isRecording) return@LaunchedEffect

        while (isRecording) {
            elapsedMillis =
                System.currentTimeMillis() - recordingStartTime

            kotlinx.coroutines.delay(500L)
        }
    }

    /*
     * Clean up recorder/player if screen disappears.
     */
    DisposableEffect(Unit) {
        onDispose {

            try {
                recorder?.stop()
            } catch (_: Exception) {
            }

            recorder?.release()
            recorder = null

            currentFile?.delete()
            currentFile = null

            player?.release()
            player = null
        }
    }

    fun play(note: VoiceNoteRecord) {

        player?.release()
        player = null
        playingId = null

        try {
            val newPlayer = MediaPlayer().apply {

                setDataSource(note.filePath)

                setOnCompletionListener {
                    playingId = null
                    release()
                    player = null
                }

                prepare()
                start()
            }

            player = newPlayer
            playingId = note.id

        } catch (_: Exception) {
            playingId = null

            Toast.makeText(
                context,
                "Unable to play voice note.",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    fun stopPlayback() {
        try {
            player?.stop()
        } catch (_: Exception) {
        }

        player?.release()
        player = null
        playingId = null
    }

    Card(
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {

            Text("Voice notes")

            if (isRecording) {

                Text(
                    "Recording: ${
                        formatVoiceDuration(elapsedMillis)
                    }"
                )

                Button(
                    onClick = { stopRecording() },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Stop Recording")
                }

            } else {

                Button(
                    onClick = { startRecording() },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("🎙 Record Voice Note")
                }
            }

            if (notes.isNotEmpty()) {

                Spacer(
                    modifier = Modifier.height(4.dp)
                )

                notes.forEach { note ->

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement =
                            Arrangement.SpaceBetween
                    ) {

                        Column(
                            modifier = Modifier.weight(1f)
                        ) {

                            Text(
                                formatVoiceDuration(
                                    note.durationMillis
                                )
                            )

                            Text(
                                formatVoiceDate(
                                    note.timestamp
                                )
                            )
                        }

                        if (playingId == note.id) {

                            OutlinedButton(
                                onClick = {
                                    stopPlayback()
                                }
                            ) {
                                Text("Stop")
                            }

                        } else {

                            OutlinedButton(
                                onClick = {
                                    play(note)
                                }
                            ) {
                                Text("Play")
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun formatVoiceDuration(
    millis: Long
): String {

    val totalSeconds = millis / 1000L
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L

    return "%02d:%02d".format(
        minutes,
        seconds
    )
}

private fun formatVoiceDate(
    timestamp: Long
): String {

    return java.text.SimpleDateFormat(
        "dd MMM, HH:mm",
        java.util.Locale.getDefault()
    ).format(
        java.util.Date(timestamp)
    )
}