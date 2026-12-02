VOICE NOTE BATCH

Modified:
- TripRecorderScreen.kt
- VoiceNoteRepository.kt
- VoiceNoteRecorder.kt
- TripHistoryScreen.kt
- TripJournalScreen.kt
- TripReportScreen.kt

No changes required to:
- TripRecorderViewModel.kt
- ActivityRecord.kt
- StopRecord.kt
- DetectedStopCard.kt
- DetectedStopsScreen.kt
- VoiceNoteRecord.kt

Behavior:
- PLANNING/future trips have trip-level voice notes.
- Active activities have activityId-linked voice notes.
- Active stops have stopId-linked voice notes.
- Completed days/trips remain editable through Journal/History/Report.
- Day voice notes are separated from activity/stop notes.
- History shows voice-note count and exposes trip-level recording.
- Journal shows trip/day/activity/stop voice notes.
- Report shows counts, recording access, and exports voice-note counts.
- No SQLite/Room migration is required.
