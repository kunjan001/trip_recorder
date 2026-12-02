package com.triprecorder.app.dialogs

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.triprecorder.app.StopType

@Composable
fun StopDetectionDialog(
    durationMinutes: Long,
    onDismiss: () -> Unit,
    onStopSelected: (StopType) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,

        title = {
            Text("Stop detected")
        },

        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    "Vehicle appears to have stopped " +
                            "for $durationMinutes minutes."
                )

                Button(
                    onClick = {
                        onStopSelected(StopType.FUEL)
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Fuel")
                }

                Button(
                    onClick = {
                        onStopSelected(StopType.TEA)
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Tea / Food")
                }

                Button(
                    onClick = {
                        onStopSelected(StopType.TOILET)
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Toilet")
                }

                Button(
                    onClick = {
                        onStopSelected(StopType.TOLL)
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Toll")
                }

                Button(
                    onClick = {
                        onStopSelected(StopType.TRAFFIC)
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Traffic")
                }

                Button(
                    onClick = {
                        onStopSelected(StopType.OTHER)
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Other")
                }
            }
        },

        confirmButton = {
            TextButton(
                onClick = onDismiss
            ) {
                Text("Ignore")
            }
        }
    )
}