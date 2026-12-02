package com.triprecorder.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun AiReportHelpScreen(
    onBack: () -> Unit,
    onSelectEvidence: () -> Unit
) {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                "How to use AI Report",
                style = MaterialTheme.typography.headlineSmall
            )

            OutlinedButton(onClick = onBack) {
                Text("Back")
            }
        }

        Spacer(Modifier.height(16.dp))

        Text(
            "TripRecorder prepares your trip data and selected evidence. " +
                    "A separate AI service such as ChatGPT, Gemini or Claude creates the final report.",
            style = MaterialTheme.typography.bodyLarge
        )

        Spacer(Modifier.height(20.dp))

        AiHelpStep(
            number = "1",
            title = "Select AI Evidence",
            body = "Choose the photos, voice notes and planning documents you want the AI to analyze. " +
                    "You do not need to send everything."
        )

        AiHelpStep(
            number = "2",
            title = "Prepare & Share AI Evidence",
            body = "TripRecorder creates the trip JSON, AI instructions and the evidence you selected, " +
                    "then opens the Android share sheet."
        )

        AiHelpStep(
            number = "3",
            title = "Choose your AI app",
            body = "Choose an external AI service you use, such as ChatGPT, Gemini or Claude. " +
                    "The exact attachment workflow depends on that service."
        )

        AiHelpStep(
            number = "4",
            title = "Attach the generated files",
            body = "Provide the Trip JSON and the selected photos, voice recordings and planning documents " +
                    "to the AI. Keep the generated AI_Report_Prompt.txt with the same submission."
        )

        AiHelpStep(
            number = "5",
            title = "Use the generated instructions",
            body = "Tell the AI to follow AI_Report_Prompt.txt and analyze all supplied evidence. " +
                    "The prompt tells it to reconstruct the trip, use OCR, analyze audio and distinguish " +
                    "confirmed data from AI-derived information."
        )

        AiHelpStep(
            number = "6",
            title = "Review the report",
            body = "The AI can identify expense candidates, missing information, interesting discoveries " +
                    "and inconsistencies. Review AI-derived information before treating it as confirmed."
        )

        Spacer(Modifier.height(18.dp))

        Text(
            "What the AI can analyze",
            style = MaterialTheme.typography.titleLarge
        )

        Spacer(Modifier.height(8.dp))

        Text(
            "• Trip JSON: GPS, days, distance, activities, stops, expenses and timestamps\n" +
                    "• Photos: EXIF, visual context and OCR\n" +
                    "• Receipts: amounts, litres, prices, merchants and dates when readable\n" +
                    "• Voice notes: observations and additional trip details when the AI service supports audio\n" +
                    "• Planning documents: planned route, places, timings and other evidence\n\n" +
                    "AI-derived expenses are reported separately from confirmed app expenses so they are not " +
                    "silently double-counted.",
            style = MaterialTheme.typography.bodyMedium
        )

        Spacer(Modifier.height(18.dp))

        Text(
            "Privacy reminder",
            style = MaterialTheme.typography.titleLarge
        )

        Spacer(Modifier.height(8.dp))

        Text(
            "Only select evidence you are comfortable sending to the external AI service. " +
                    "TripRecorder does not require you to send every photo or voice note.",
            style = MaterialTheme.typography.bodyMedium
        )

        Spacer(Modifier.height(20.dp))

        Button(
            onClick = onSelectEvidence,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Select AI Evidence")
        }
    }
}

@Composable
private fun AiHelpStep(
    number: String,
    title: String,
    body: String
) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(bottom = 16.dp)
    ) {
        Text(
            "$number. $title",
            style = MaterialTheme.typography.titleMedium
        )
        Spacer(Modifier.height(4.dp))
        Text(
            body,
            style = MaterialTheme.typography.bodyMedium
        )
    }
}
