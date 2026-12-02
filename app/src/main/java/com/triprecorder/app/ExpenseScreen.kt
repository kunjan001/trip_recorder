package com.triprecorder.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.ui.unit.dp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import androidx.activity.result.PickVisualMediaRequest

@Composable
fun ExpenseScreen(
    tripId: String,
    onBack: () -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val repository = remember { TripRepository(context) }
    val voiceNoteRepository = remember { VoiceNoteRepository(context) }
    var expenses by remember { mutableStateOf<List<ExpenseRecord>>(emptyList()) }
    var editingExpense by remember { mutableStateOf<ExpenseRecord?>(null) }
    var showAdd by remember { mutableStateOf(false) }
    var newExpenseId by remember { mutableStateOf<String?>(null) }

    fun reload() {
        expenses = repository.getExpenses(tripId)
    }

    LaunchedEffect(tripId) { reload() }

    val total = expenses.mapNotNull { it.amount }.sum()

    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Expenses", style = MaterialTheme.typography.headlineSmall)
            OutlinedButton(onClick = onBack) { Text("Back") }
        }

        Spacer(Modifier.height(8.dp))
        Text("Total recorded: ${formatExpenseMoney(total)}")
        Spacer(Modifier.height(12.dp))

        Button(
            onClick = {
                newExpenseId = UUID.randomUUID().toString()
                showAdd = true
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Add Expense")
        }

        Spacer(Modifier.height(12.dp))

        if (expenses.isEmpty()) {
            Text("No expenses recorded yet.")
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(expenses, key = { it.id }) { expense ->
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(14.dp)) {
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    expense.type.name,
                                    style = MaterialTheme.typography.titleMedium
                                )
                                OutlinedButton(
                                    onClick = { editingExpense = expense }
                                ) {
                                    Text("Edit")
                                }
                            }

                            expense.amount?.let {
                                Text("Amount: ${formatExpenseMoney(it)}")
                            }
                            if (expense.quantity != null) {
                                Text(
                                    "Quantity: ${expense.quantity}${if (expense.type == ExpenseType.FUEL) " L" else ""}"
                                )
                            }
                            if (expense.unitPrice != null) {
                                Text("Unit price: ${formatExpenseMoney(expense.unitPrice)}")
                            }
                            expense.paymentMethod?.let {
                                Text("Payment: ${it.name}")
                            }
                            expense.notes?.let {
                                Text("Notes: $it")
                            }
                            if (expense.photoUris.isNotEmpty()) {
                                Text("Bill photos: ${expense.photoUris.size}")
                            }
                            val voiceNoteCount =
                                voiceNoteRepository.getForExpense(expense.id).size
                            if (voiceNoteCount > 0) {
                                Text("Voice notes: $voiceNoteCount")
                            }
                            Text(
                                formatExpenseDate(expense.timestamp),
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAdd) {
        ExpenseEditorDialog(
            title = "Add Expense",
            tripId = tripId,
            initialExpense = null,
            expenseId = newExpenseId,
            dayNumber = repository.getTrip(tripId)?.currentDay,
            onDismiss = {
                showAdd = false
                newExpenseId = null
            },
            onSave = { type, amount, quantity, unitPrice, payment, notes, selectedPhotoUris ->
                val trip = repository.getTrip(tripId) ?: return@ExpenseEditorDialog
                repository.saveExpense(
                    ExpenseRecord(
                        id = newExpenseId ?: UUID.randomUUID().toString(),
                        tripId = tripId,
                        dayNumber = trip.currentDay,
                        stopId = null,
                        type = type,
                        amount = amount ?: 0.0,
                        quantity = quantity,
                        unitPrice = unitPrice,
                        paymentMethod = payment,
                        notes = notes?.trim()?.ifBlank { null },
                        timestamp = System.currentTimeMillis(),
                        photoUris = selectedPhotoUris
                    )
                )
                showAdd = false
                newExpenseId = null
                reload()
            }
        )
    }

    editingExpense?.let { expense ->
        ExpenseEditorDialog(
            title = "Edit Expense",
            tripId = tripId,
            initialExpense = expense,
            expenseId = expense.id,
            dayNumber = expense.dayNumber,
            onDismiss = { editingExpense = null },
            onSave = { type, amount, quantity, unitPrice, payment, notes, selectedPhotoUris ->
                repository.saveExpense(
                    expense.copy(
                        type = type,
                        amount = amount ?: 0.0,
                        quantity = quantity,
                        unitPrice = unitPrice,
                        paymentMethod = payment,
                        notes = notes?.trim()?.ifBlank { null },
                        photoUris = selectedPhotoUris
                    )
                )
                editingExpense = null
                reload()
            }
        )
    }
}

@Composable
private fun ExpenseEditorDialog(
    title: String,
    tripId: String,
    initialExpense: ExpenseRecord?,
    expenseId: String?,
    dayNumber: Int?,
    onDismiss: () -> Unit,
    onSave: (
        ExpenseType,
        Double?,
        Double?,
        Double?,
        PaymentMethod?,
        String?,
        List<String>
    ) -> Unit
) {
    var type by remember(initialExpense?.id) {
        mutableStateOf(initialExpense?.type ?: ExpenseType.OTHER)
    }
    var amountText by remember(initialExpense?.id) {
        mutableStateOf(initialExpense?.amount?.toString() ?: "")
    }
    var quantityText by remember(initialExpense?.id) {
        mutableStateOf(initialExpense?.quantity?.toString() ?: "")
    }
    var unitPriceText by remember(initialExpense?.id) {
        mutableStateOf(initialExpense?.unitPrice?.toString() ?: "")
    }
    var payment by remember(initialExpense?.id) {
        mutableStateOf(initialExpense?.paymentMethod)
    }
    var notes by remember(initialExpense?.id) {
        mutableStateOf(initialExpense?.notes ?: "")
    }
    var photoUris by remember(initialExpense?.id) {
        mutableStateOf(initialExpense?.photoUris ?: emptyList())
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(10)
    ) { selected ->
        if (selected.isNotEmpty()) {
            photoUris = (photoUris + selected.map { it.toString() }).distinct().take(10)
        }
    }
    var typeExpanded by remember(initialExpense?.id) { mutableStateOf(false) }
    var paymentExpanded by remember(initialExpense?.id) { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Type: ${type.name}")
                    OutlinedButton(onClick = { typeExpanded = true }) {
                        Text("Change")
                    }
                    DropdownMenu(
                        expanded = typeExpanded,
                        onDismissRequest = { typeExpanded = false }
                    ) {
                        ExpenseType.values().forEach { option ->
                            DropdownMenuItem(
                                text = { Text(option.name) },
                                onClick = {
                                    type = option
                                    typeExpanded = false
                                    if (option != ExpenseType.FUEL) {
                                        quantityText = ""
                                        unitPriceText = ""
                                    }
                                }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("Amount ₹ (optional)") },
                    singleLine = true
                )

                if (type == ExpenseType.FUEL) {
                    OutlinedTextField(
                        value = quantityText,
                        onValueChange = { quantityText = it },
                        label = { Text("Litres (optional)") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = unitPriceText,
                        onValueChange = { unitPriceText = it },
                        label = { Text("₹ / litre (optional)") },
                        singleLine = true
                    )
                }

                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Payment: ${payment?.name ?: "Not specified"}")
                    OutlinedButton(onClick = { paymentExpanded = true }) {
                        Text("Change")
                    }
                    DropdownMenu(
                        expanded = paymentExpanded,
                        onDismissRequest = { paymentExpanded = false }
                    ) {
                        PaymentMethod.values().forEach { option ->
                            DropdownMenuItem(
                                text = { Text(option.name) },
                                onClick = {
                                    payment = option
                                    paymentExpanded = false
                                }
                            )
                        }
                    }
                }

                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            photoPicker.launch(
                                PickVisualMediaRequest(
                                    ActivityResultContracts.PickVisualMedia.ImageOnly
                                )
                            )
                        }
                    ) {
                        Text(if (photoUris.isEmpty()) "Add Bill Photo" else "Add Bill Photos")
                    }
                    if (photoUris.isNotEmpty()) {
                        OutlinedButton(onClick = { photoUris = emptyList() }) {
                            Text("Clear Photos")
                        }
                    }
                }
                if (photoUris.isNotEmpty()) {
                    Text("Bill photos attached: ${photoUris.size}")
                }

                if (expenseId != null) {
                    VoiceNoteRecorder(
                        tripId = tripId,
                        dayNumber = dayNumber,
                        expenseId = expenseId
                    )
                }

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes (optional)") },
                    minLines = 2
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        type,
                        amountText.toDoubleOrNull(),
                        if (type == ExpenseType.FUEL) quantityText.toDoubleOrNull() else null,
                        if (type == ExpenseType.FUEL) unitPriceText.toDoubleOrNull() else null,
                        payment,
                        notes,
                        photoUris
                    )
                }
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

private fun formatExpenseMoney(value: Double): String =
    "₹%.2f".format(Locale.getDefault(), value)

private fun formatExpenseDate(timestamp: Long): String =
    SimpleDateFormat("dd MMM yyyy HH:mm", Locale.getDefault()).format(Date(timestamp))
