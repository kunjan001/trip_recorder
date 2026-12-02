# TripRecorder Bundle 2 — Expense & Fuel Capture

This bundle adds the next practical trip feature: recording expenses/fuel during the trip and reviewing them later.

## Replace
1. `TripRecorderScreen.kt`
2. `MainActivity.kt`
3. `TripHistoryScreen.kt`

## Add
4. `ExpenseScreen.kt`

No database migration is required. The existing `expenses` table and `TripRepository.saveExpense/getExpenses` are used.

## What you get
- `Expenses / Fuel` button on the active trip screen.
- Expense screen with total recorded spend.
- Add expense dialog.
- Types: FUEL, FOOD, TOLL, PARKING, OTHER.
- Optional amount, quantity/litres, unit price, payment method and notes.
- Expense list sorted by recorded time.
- Works offline.

## Test
1. Build/install.
2. Start a trip.
3. Tap `Expenses / Fuel`.
4. Add a fuel expense with amount, litres and ₹/litre.
5. Add a toll/food expense.
6. Go back and reopen Expenses; entries should persist.
7. Open Report / Export and confirm the totals include the saved expenses.

This is intentionally kept simple. Receipt/fuel photos and OCR will be the following evidence bundle.
