package com.triprecorder.app

import android.content.Context
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object AiReportPrompt {

    fun build(
        reconstruction: ReconstructedTrip,
        evidenceManifest: AiEvidenceManifest? = null
    ): String {
        val trip = reconstruction.trip
        val photoCount = reconstruction.tripPhotos.size + reconstruction.days.sumOf { it.photos.size }
        val voiceCount = reconstruction.tripVoiceNotes.size + reconstruction.days.sumOf { it.voiceNotes.size }

        return buildString {
            appendLine("TRIP REPORT GENERATION INSTRUCTIONS")
            appendLine("===================================")
            appendLine()
            appendLine("You are creating a factual, human-readable final report for a completed road trip.")
            appendLine("Use the attached TripRecorder JSON export as the primary structured source of truth.")
            appendLine("Also inspect any attached photos, voice notes/audio, planning documents, receipts, and other evidence.")
            appendLine()
            appendLine("TRIP CONTEXT")
            appendLine("Trip name: ${trip.name}")
            trip.startDate?.let { appendLine("Recorded start: ${formatDate(it)}") }
            trip.endDate?.let { appendLine("Recorded end: ${formatDate(it)}") }
            appendLine("Recorded days: ${reconstruction.days.size}")
            appendLine("Recorded distance: ${formatDistance(reconstruction.totalDistanceMeters)}")
            appendLine("Photos available in app export: $photoCount")
            appendLine("Voice notes available in app export: $voiceCount")
            evidenceManifest?.let {
                appendLine("Selected photos for this AI run: ${it.selectedPhotoCount}")
                appendLine("Selected voice notes for this AI run: ${it.selectedVoiceNoteCount}")
                appendLine("Selected planning documents for this AI run: ${it.selectedPlanningDocumentCount}")
            }
            appendLine()

            appendLine("IMPORTANT RULES")
            appendLine("1. Do not invent facts, places, events, expenses, timings, conversations, or experiences.")
            appendLine("2. Treat the JSON export as the authoritative structured record for times, GPS, activities, stops, expenses, and recorded metadata.")
            appendLine("3. Use photos and EXIF metadata to corroborate or enrich the record. Do not assume a photo's visual content is proof of an exact location unless the evidence supports it.")
            appendLine("4. Listen to attached voice notes when the model supports audio. Extract useful facts, observations, memories, explanations, and corrections, but distinguish spoken recollection from recorded system data.")
            appendLine("5. If sources disagree, explicitly report the discrepancy instead of silently choosing one.")
            appendLine("6. Clearly distinguish recorded facts, reasonable inferences, and uncertain/unknown information.")
            appendLine("7. Never fabricate missing values. Use phrases such as 'not recorded' or 'not available' when appropriate.")
            appendLine("8. Do not judge deviations from the plan as good or bad unless the evidence or user notes explicitly do so.")
            appendLine("9. Preserve the actual chronology. Do not reorder events merely to make the story more convenient.")
            appendLine("10. Do not expose internal database IDs, file paths, URI strings, or implementation details in the final report unless they are specifically useful as evidence references.")
            appendLine("11. Perform OCR on every supplied image that contains readable text, especially fuel receipts, toll receipts, parking slips, restaurant bills, tickets, signs, odometer/fuel-meter photos, booking documents, and handwritten notes.")
            appendLine("12. From OCR and visual evidence, extract useful structured facts such as merchant/place name, date/time, amount, currency, fuel litres, fuel price per litre, vehicle odometer, toll amount, parking amount, ticket details, addresses, landmarks, and other trip-relevant values.")
            appendLine("13. Reconcile OCR-derived expenses with expenses already present in the JSON. Do not double-count an expense that is already recorded.")
            appendLine("14. Any expense discovered only from a receipt/photo/voice note must be clearly marked as AI-derived and 'needs confirmation'; do not silently treat it as a confirmed app-recorded expense.")
            appendLine("15. When a receipt contains enough evidence, provide an expense-candidate record with: category, amount, quantity, unit price, merchant/location, timestamp/date, payment method if visible, source filename, and confidence.")
            appendLine("16. Extract other useful information from images/audio even if it is not an expense, but keep it separate from confirmed structured trip data.")
            appendLine("17. For OCR, preserve uncertainty for unreadable digits or ambiguous text. Never invent a digit, amount, date, or name.")
            appendLine("18. Use the evidence reference IDs from evidence_manifest_*.json when referring to supplied evidence.")
            appendLine("19. For every important OCR-derived fact or expense candidate, include its evidence reference ID and filename.")
            appendLine("20. Keep a clear chain from finding -> evidence reference -> source file. Do not cite a source that was not supplied.")
            appendLine("21. When multiple sources support the same fact, list the relevant reference IDs rather than duplicating the finding.")
            appendLine()

            appendLine("GENERATE THE REPORT WITH THESE SECTIONS")
            appendLine()
            appendLine("1. Executive Summary")
            appendLine("- Where the trip went and its overall purpose, based only on evidence.")
            appendLine("- Total days, recorded distance, major activities, and major highlights.")
            appendLine("- A concise narrative of the overall journey.")
            appendLine()
            appendLine("2. Plan vs Actual")
            appendLine("- Summarize what was planned from planning notes/documents and what actually happened.")
            appendLine("- Compare planned destinations, route intentions, overnight plans, activities, distances, and timing when the source material supports the comparison.")
            appendLine("- Highlight deviations neutrally and explain them only when evidence exists.")
            appendLine()
            appendLine("3. Day-by-Day Journey")
            appendLine("For every recorded day, provide:")
            appendLine("- Date/day number")
            appendLine("- Start and end time")
            appendLine("- Distance")
            appendLine("- Estimated driving time and non-driving time")
            appendLine("- Chronological driving, stops, fuel events, activities, and notable events")
            appendLine("- Places visited when supported by GPS, activity names, notes, photos, or voice notes")
            appendLine("- Important observations from photos and voice notes")
            appendLine()
            appendLine("4. Places and Activities")
            appendLine("- List meaningful places/activities, with timing and available location information.")
            appendLine("- Combine duplicate evidence referring to the same real-world place/event where appropriate, without losing uncertainty.")
            appendLine()
            appendLine("5. Expenses and Fuel")
            appendLine("- Total expense and category-wise breakdown.")
            appendLine("- First report confirmed/app-recorded expenses from the JSON.")
            appendLine("- Then provide a separate 'AI-derived expense candidates' table from OCR/photos/audio.")
            appendLine("- For each candidate include source, category, amount, quantity, unit price, merchant/location, date/time, confidence, and whether it appears to duplicate an existing expense.")
            appendLine("- Do not merge AI-derived candidates into confirmed totals unless the evidence is already represented in the JSON.")

            appendLine("- Fuel litres, fuel spend, average fuel price, and recorded expense per km when available.")
            appendLine("- Mention missing or incomplete expense information.")
            appendLine()
            appendLine("6. Photo and Voice Evidence")
            appendLine("- Use photos to enrich the story with visible places, signs, landmarks, receipts, scenery, or other relevant evidence.")
            appendLine("- Use voice notes for narrative context, memories, explanations, and corrections.")
            appendLine("- Do not describe visual/audio content that you cannot actually access.")
            appendLine()
            appendLine("7. Travel Diary / Story")
            appendLine("Write a natural chronological diary-style narrative using the evidence. Make it readable and personal, but do not add fictional details or emotional reactions that are not supported by the evidence.")
            appendLine()
            appendLine("8. Key Highlights")
            appendLine("- Most significant places, experiences, discoveries, scenic moments, or memorable events supported by the evidence.")
            appendLine()
            appendLine("9. Problems, Delays, and Unexpected Events")
            appendLine("- Traffic, route changes, delays, missed plans, vehicle/fuel issues, weather, closures, or other deviations only when recorded or evidenced.")
            appendLine()
            appendLine("10. Lessons and Future Trip Notes")
            appendLine("- Extract practical lessons only from the user's notes/evidence and actual trip experience.")
            appendLine("- Suggest what could be recorded or planned better next time, clearly labeling these as suggestions rather than facts.")
            appendLine()
            appendLine("11. Evidence / Uncertainty Notes")
            appendLine("- List important facts that are uncertain, inferred, incomplete, or supported by conflicting sources.")
            appendLine()

            appendLine("12. Evidence Traceability")
            appendLine("- For important findings, use the evidence reference IDs from the manifest.")
            appendLine("- For every AI-derived expense candidate, include evidence reference(s) and filename(s).")
            appendLine("- At the end, include a compact Evidence Index containing the reference ID, source filename, and the key finding supported by it.")
            appendLine()

            appendLine("OUTPUT STYLE")
            appendLine("- Produce a polished report suitable for saving as a permanent trip journal.")
            appendLine("- Use headings, tables where useful, and concise bullet points for factual summaries.")
            appendLine("- Keep the diary narrative more natural than the data sections.")
            appendLine("- Use human-readable local dates/times and kilometres/₹ where the source data supports them.")
            appendLine("- Do not mention that you are an AI unless specifically asked.")
            appendLine("- Do not claim to have accessed an attachment that is not actually provided.")
            appendLine()
            appendLine("ATTACHMENTS TO PROVIDE WITH THIS PROMPT")
            appendLine("1. TripRecorder JSON export — required")
            appendLine("2. Only the photos selected by the user — analyze all supplied images")
            appendLine("3. Only the voice notes selected by the user — analyze all supplied audio")
            appendLine("4. Only the planning documents selected by the user — inspect them for plan-vs-actual evidence")
            appendLine("5. Receipts and evidence photos are especially valuable because OCR can recover missing expense details.")
            appendLine()
            appendLine("Start by reading all supplied evidence. Then produce the complete report using the rules above.")
        }
    }

    private fun formatDate(timestamp: Long): String =
        SimpleDateFormat("dd MMM yyyy HH:mm", Locale.getDefault()).format(Date(timestamp))

    private fun formatDistance(meters: Double): String =
        if (meters >= 1000.0) "%.1f km".format(Locale.getDefault(), meters / 1000.0)
        else "%.0f m".format(Locale.getDefault(), meters)
}
