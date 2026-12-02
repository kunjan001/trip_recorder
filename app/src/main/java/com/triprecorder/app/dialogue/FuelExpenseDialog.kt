package com.triprecorder.app.dialogs

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.triprecorder.app.PaymentMethod

@Composable
fun FuelExpenseDialog(
    onDismiss: () -> Unit,
    onSave: (
        amount: Double?,
        quantity: Double?,
        unitPrice: Double?,
        paymentMethod: PaymentMethod?,
        notes: String?
    ) -> Unit
) {
    var amountText by remember {
        mutableStateOf("")
    }

    var quantityText by remember {
        mutableStateOf("")
    }

    var unitPriceText by remember {
        mutableStateOf("")
    }

    var notesText by remember {
        mutableStateOf("")
    }

    var paymentMethod by remember {
        mutableStateOf<PaymentMethod?>(null)
    }

    AlertDialog(
        onDismissRequest = onDismiss,

        title = {
            Text("Fuel Stop")
        },

        text = {
            Column(
                modifier = Modifier.verticalScroll(
                    rememberScrollState()
                ),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = amountText,
                    onValueChange = {
                        amountText = it
                    },
                    label = {
                        Text("Amount (optional)")
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Decimal
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = quantityText,
                    onValueChange = {
                        quantityText = it
                    },
                    label = {
                        Text("Litres (optional)")
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Decimal
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = unitPriceText,
                    onValueChange = {
                        unitPriceText = it
                    },
                    label = {
                        Text("Price / litre (optional)")
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Decimal
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Payment method (optional)")

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PaymentMethod.entries.forEach { method ->

                        FilterChip(
                            selected = paymentMethod == method,

                            onClick = {
                                paymentMethod =
                                    if (paymentMethod == method) {
                                        null
                                    } else {
                                        method
                                    }
                            },

                            label = {
                                Text(method.name)
                            }
                        )
                    }
                }

                OutlinedTextField(
                    value = notesText,
                    onValueChange = {
                        notesText = it
                    },
                    label = {
                        Text("Notes (optional)")
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },

        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        amountText.toDoubleOrNull(),
                        quantityText.toDoubleOrNull(),
                        unitPriceText.toDoubleOrNull(),
                        paymentMethod,
                        notesText.ifBlank { null }
                    )
                }
            ) {
                Text("Save")
            }
        },

        dismissButton = {
            TextButton(
                onClick = onDismiss
            ) {
                Text("Skip")
            }
        }
    )
}