# Screenshots

These are real screenshots of the finished app, captured with `adb exec-out screencap -p` from a physical Xiaomi 25080RABDG (Android 17 / API 37, 1280×2772, dark theme, Vietnamese system locale) running the final debug APK (SHA-256 `553B02E4640002EE40DC341763307662320C56CB747B7D9229387D79B733F44F`). No mockups, mockup generators, or edited images are included.

The expenses shown were entered manually during verification. They are not bundled or seeded with the app, and the app data was cleared after the manual pass.

| File | Description |
|------|-------------|
| `01-home-empty.png` | Fresh install: `$0.00`, `All categories`, `0 expenses`, “No expenses yet” |
| `02-add-form.png` | Empty Add expense form |
| `03-add-validation.png` | Inline validation errors after saving an empty form |
| `04-add-form-filled.png` | Filled form: `$12,50` (comma decimal), “Team Lunch”, Food & Drink selected |
| `05-home-first-expense.png` | Home after the first expense: `$12.50`, `1 expense` |
| `06-delete-confirm.png` | Delete confirmation dialog for temporary “Snack” (`$3.00`) |
| `07-home-expenses.png` | Five expenses, total `$145.45`, newest “Movie Night” at the top |
| `08-filter-food.png` | Food & Drink filter: `$21.25`, `Food & Drink only`, `2 expenses` |
| `09-filter-empty.png` | Shopping filter with no expenses: `$0.00`, `0 expenses`, “No Shopping expenses yet” |
| `10-currency-picker.png` | Display currency dialog with USD selected |
| `11-currency-eur-dialog.png` | Euro selected in the still-open dialog; background already shows `145,45 €` |
| `12-home-eur.png` | Home after Done in EUR: `145,45 €` total and rows, no conversion |
| `13-offline-airplane.png` | Airplane-mode icon in the status bar; offline-added “Local Note” `$1.00` at the top, total `$146.45`, `6 expenses` |

To recapture after a fresh install, repeat the manual session in [`../MANUAL_TESTING.md`](../MANUAL_TESTING.md) and use the same filenames. Do not add fabricated or mockup images here.
