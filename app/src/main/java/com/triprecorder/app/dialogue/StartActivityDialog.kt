package com.triprecorder.app.dialogs

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun StartActivityDialog(
    activityName: String,
    trackGps: Boolean,
    onActivityNameChange: (String) -> Unit,
    onTrackGpsChange: (Boolean) -> Unit,
    onDismiss: () -> Unit,
    onStart: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,

        title = {
            Text("Start Activity")
        },

        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = activityName,
                    onValueChange = onActivityNameChange,
                    label = {
                        Text("Activity name")
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                FilterChip(
                    selected = trackGps,
                    onClick = {
                        onTrackGpsChange(!trackGps)
                    },
                    label = {
                        Text(
                            if (trackGps)
                                "GPS tracking ON"
                            else
                                "GPS tracking OFF"
                        )
                    }
                )
            }
        },

        confirmButton = {
            Button(
                onClick = onStart,
                enabled = activityName.isNotBlank()
            ) {
                Text("Start")
            }
        },

        dismissButton = {
            TextButton(
                onClick = onDismiss
            ) {
                Text("Cancel")
            }
        }
    )
}