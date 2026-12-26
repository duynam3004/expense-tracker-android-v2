# Manual Testing on a Physical Android Device

The app is installed from `dist/expense-tracker-1.1.0-debug.apk` (debug-signed, `minSdk 26`, `targetSdk 37`). The v1.0.0 checklist was executed on 2026-12-26 on a physical Xiaomi 25080RABDG; those results are recorded in [Execution record](#5-execution-record).

## 1. Connect a device

1. On the phone, open **Settings → About phone** and tap **Build number** seven times to enable Developer options.
2. In **Settings → System → Developer options**, enable **USB debugging**. On Xiaomi HyperOS/MIUI, also enable **Install via USB** if present, so adb installs are not blocked or left waiting for a prompt.
3. Connect the phone by USB, choose **File transfer / Android Auto** if prompted, and accept the **Allow USB debugging?** prompt on the phone.
4. Confirm the computer sees an authorized device:

   ```powershell
   adb devices
   ```

   Expected: one line ending in `device` (not `unauthorized` or `offline`).

## 2. Install and launch

From the repository root, either run the helper script:

```powershell
# Preserve existing app data
.\scripts\install-debug.ps1

# Or start from a clean install (recommended for the first manual pass)
.\scripts\install-debug.ps1 -Fresh
```

Or use adb directly:

```powershell
adb install -r .\dist\expense-tracker-1.1.0-debug.apk
adb shell am start -n com.example.expensetracker/.MainActivity
```

If `adb` is not on `PATH`, use `H:\Android\sdk\platform-tools\adb.exe` on this machine or add `platform-tools` to `PATH`.

If installation fails with `INSTALL_FAILED_USER_RESTRICTED: Install canceled by user` on Xiaomi HyperOS/MIUI, see [Troubleshooting](#7-troubleshooting).

## 3. Manual checklist

Record pass/fail and any notes while working through these steps. The app starts with **zero transactions**; there is no seeded data.

| # | Steps | Expected result | Requirement |
|---|-------|-----------------|-------------|
| 1 | Install with `-Fresh`, launch, and wait for the home screen. | Summary shows `$0.00`, `All categories`, `0 expenses`, and the empty state “No expenses yet”. No transactions exist. | FR-05, FR-08 |
| 2 | Tap **Add expense**, then tap **Save expense** with every field empty. | Inline errors: “Enter an amount”, “Enter a description”, “Choose a category”. The screen stays open and nothing is saved. | FR-01, FR-02, FR-03 |
| 3 | Enter amount `12.345`, description `Coffee`, choose **Food & Drink**, tap **Save expense**. | Amount error “Use no more than 2 decimal places”. Nothing is saved. | FR-02 |
| 4 | Enter amount `0`, description `Coffee`, choose **Food & Drink**, tap **Save expense**. | Amount error “Amount must be greater than zero”. Nothing is saved. | FR-02 |
| 5 | Enter amount `12,50` (comma decimal), description `Lunch with team`, choose **Food & Drink**, tap **Save expense**. | Returns to home. Total is `$12.50`, count is `1 expense`, and the row shows “Lunch with team”, “Food & Drink”, `-$12.50`, and a timestamp. | FR-01, FR-02, FR-03, FR-04, FR-05 |
| 6 | Add `2.50`, description `Metro ticket`, category **Transport**. | Total is `$15.00`, count is `2 expenses`; newest row appears first, and the **Spending breakdown** card shows proportional bars/shares for Food & Drink and Transport. | FR-04, FR-05 |
| 6a | Tap the edit (pencil) icon on “Lunch with team”, verify prefill (`12.50`, `Lunch with team`, Food & Drink), change to `15.00` / `Team dinner` / **Entertainment**, tap **Save changes**. | Returns to home. Total updates to `$17.50`, count stays `2 expenses`, row updates in place without jumping sort order, and breakdown updates. | FR-01, FR-04, FR-05 |
| 6b | Reopen edit on “Team dinner”, change text, then tap **Back**. | Returns to home; original `15.00` / `Team dinner` / Entertainment is untouched. | FR-01 |
| 7 | Tap the **Food & Drink** filter chip. | Total changes to `$12.50`, scope label reads `Food & Drink only`, count is `1 expense`, and only “Lunch with team” is listed. | FR-05, FR-06 |
| 8 | Tap **Transport**, then **Health**, then **All**. | Transport shows `$2.50` and one row. Health shows `$0.00`, `0 expenses`, and “No Health expenses yet”. All shows `$15.00` and both rows. | FR-05, FR-06 |
| 9 | Tap the trash icon on “Metro ticket”, then tap **Cancel**. | Dialog closes; the expense and `$15.00` total remain. | FR-07 |
| 10 | Tap the trash icon on “Metro ticket” again, then tap **Delete**. | Expense disappears; total becomes `$12.50`; count becomes `1 expense`. | FR-07 |
| 11 | Tap the currency button (top right, `USD $`), choose **Euro**, then tap **Done**. | Dialog stays open while selecting; total immediately shows `12,50 €`; the stored amount is unchanged (formatting only, no conversion). After **Done**, the currency button shows `EUR €` and the expense row is reformatted. | Configurable currency |
| 12 | Reopen the currency picker and choose **US Dollar**, then **Done**. | Total returns to `$12.50`; the stored amount is still unchanged. | Configurable currency |
| 13 | Force-stop the app (`adb shell am force-stop com.example.expensetracker`) and launch it again. | “Lunch with team” and `$12.50` are still present. | FR-08 |
| 14 | Turn on airplane mode (or disable Wi-Fi and mobile data), force-stop, and launch again. Add another expense. | Everything works offline; the new expense is saved and included in the total. | Offline-first |
| 15 | Reboot the phone and launch the app. | Previously saved expenses and the selected display currency are still present. | FR-08 |
| 16 | Optional: run `adb shell dumpsys package com.example.expensetracker`, then search the output for `INTERNET` (for example pipe it to `Select-String -Pattern "INTERNET"`). | No `android.permission.INTERNET` entry. | Offline/privacy |
| 17 | Switch to **Earnings** tab, add `100.00` (`Freelance`, optional blank description). | Monthly, Today, and All-time totals show `$100.00`; row shows `+$100.00`. | 6.1, 6.2 |
| 18 | Open **Sources**, add custom source `Tutoring`, rename it, then delete it after logging an entry. | Custom source is removed from the list, but the historical income record remains intact. | 6.3 |
| 19 | Switch to **Overview** tab and toggle **Today / This month / All time**. | Net balance equals `Total income − Total expenses` (including negative balances when expenses exceed income). | 6.4 |
| 20 | Add the **PocketLedger** home-screen widget and tap `-$5 Coffee` / `+ Income`. | Widget shows monthly income, expenses, net balance, adapts when resized smaller, and refreshes after changes. | 6.5 |

## 4. Automated tests on a device

The instrumentation tests use a custom runner (`ExpenseTestRunner`) that swaps in an in-memory container, so they do not touch the app's real database or preferences. The database instrumentation test uses a separate temporary database file and deletes it afterward.

```powershell
.\gradlew.bat :app:connectedDebugAndroidTest
```

Current suite (17 tests, compiled for v1.1.0):

- `ExpenseTrackerUiTest` — 16 Compose end-to-end tests: fresh empty state, add, newest row visible at top in a long list, validation, category filter + subtotal, empty filter, delete cancel/confirm, currency picker, activity recreation, 5 edit-flow tests, spending breakdown share/tap-to-filter, and earnings + financial overview net balance.
- `ExpenseDatabaseInstrumentedTest` — 1 real-device Room test: insert, close, reopen, verify rows/order/filter, update preserving `id`/`createdAt`, close, reopen, delete, close, reopen, verify deletion.

Last executed on-device result (v1.0.0): **10 tests, 0 failures, 0 errors, 0 skipped** on `25080RABDG - 17` (see `app/build/outputs/androidTest-results/connected/debug/TEST-25080RABDG - 17.xml`). v1.1.0 tests were compiled via `:app:assembleDebugAndroidTest` but not executed on-device because the physical device was disconnected and the local emulator lacks AEHD/WHPX acceleration.

If you want to run the instrumentation tests and then use the app manually, reinstall the normal debug APK afterward (the test runner is only used by the test APK). The connected-test task uninstalls the app and test packages when it finishes.

## 5. Execution record

- **Date:** 2026-12-26
- **Device:** Xiaomi 25080RABDG (`lapis_global`), Android 17 (API 37), HyperOS, 1280×2772 at 520 dpi, Vietnamese system locale, dark theme
- **Build verified:** `dist/expense-tracker-1.0.0-debug.apk`, 15,159,273 bytes, SHA-256 `553B02E4640002EE40DC341763307662320C56CB747B7D9229387D79B733F44F`
- **Method:** clean install, then interaction via `adb shell input` and state inspection via `uiautomator dump`, `dumpsys`, and `adb exec-out screencap -p`. The text shown below is the actual on-device output. Demo values differ from some checklist examples because the dataset was expanded to five expenses so that every category filter and a longer list could be exercised.

| Step | Status | Actual result / notes |
|------|--------|-----------------------|
| 1 | Pass | After fresh install / `pm clear`: `$0.00`, `All categories`, `0 expenses`, “No expenses yet”. Screenshot `01-home-empty.png`. |
| 2 | Pass | Empty Save showed “Enter an amount”, “Enter a description”, “Choose a category”; stayed on Add expense; nothing saved. Screenshot `03-add-validation.png`. |
| 3 | Pass | `12.345` + `Tea` + Food & Drink → “Use no more than 2 decimal places”; stayed on Add expense; nothing saved. (`Tea` was used instead of `Coffee` because the phone's Vietnamese Telex keyboard altered `Coffee` during adb text injection; see Troubleshooting.) |
| 4 | Pass | `0` + `Tea` + Food & Drink → “Amount must be greater than zero”; stayed on Add expense; nothing saved. Backed out to home, which still showed `$0.00` / `0 expenses`. |
| 5 | Pass | `12,50` + `Team Lunch` + Food & Drink → home showed `$12.50`, `1 expense`, “Team Lunch”, `Dec 26, 2026 · 4:42 PM`, `-$12.50`. Screenshots `04-add-form-filled.png`, `05-home-first-expense.png`. |
| 6 | Pass (expanded) | Instead of one `2.50` row, four rows were added: `8.75` Mocha (Food & Drink) → `$21.25` / `2 expenses`; `25.00` Commute (Transport) → `$46.25` / `3 expenses`; `84.20` Phone Bill (Bills) → `$130.45` / `4 expenses`; `15.00` Movie Night (Entertainment) → `$145.45` / `5 expenses`. Each newest row was visible at the top immediately. Screenshot `07-home-expenses.png`. |
| 7 | Pass (expanded) | Food & Drink filter showed `$21.25`, scope `Food & Drink only`, `2 expenses`, and only Mocha and Team Lunch. Screenshot `08-filter-food.png`. |
| 8 | Partial | Shopping (empty category) was verified: `$0.00`, `Shopping only`, `0 expenses`, “No Shopping expenses yet” (screenshot `09-filter-empty.png`). Returning to All restored `$145.45` / `5 expenses`. The Transport and Health chips were not tapped individually in this session; the filter logic is covered by unit tests and the Compose test. |
| 9 | Pass | On a temporary 6th row “Snack” (`$3.00`, total `$148.45`): trash icon opened “Delete expense? ‘Snack’ ($3.00) will be permanently removed.” Cancel kept the row and `$148.45` / `6 expenses`. Screenshot `06-delete-confirm.png`. |
| 10 | Pass | Reopened the dialog on “Snack” and tapped Delete: row removed, total `$145.45`, `5 expenses`. |
| 11 | Pass (expanded) | Currency picker opened with USD selected (`10-currency-picker.png`). Choosing Euro kept the dialog open, marked EUR selected, and immediately changed the background to `145,45 €` (`11-currency-eur-dialog.png`). Tapping Done showed `EUR €`, `145,45 €`, and all 5 rows reformatted (`12-home-eur.png`); underlying amounts were not converted. |
| 12 | Pass (sequence adjusted) | After step 11 the app was force-stopped and relaunched twice (EUR and all data persisted), then the picker was used to return to US Dollar: `$145.45` and all 5 rows were restored with no conversion. |
| 13 | Pass (with EUR selected) | `am force-stop` (process gone) then relaunch showed `EUR €`, `145,45 €`, `5 expenses`, and all rows. After returning to USD, another force-stop/relaunch and the offline relaunch both kept all 5 expenses. |
| 14 | Pass | Airplane mode on (`airplane_mode_on=1`), force-stop, relaunch: `$145.45` / `5 expenses` loaded normally. Adding `1.00` “Local Note” (Food & Drink) while offline produced `$146.45` / `6 expenses` with the new row at the top (`13-offline-airplane.png`). Deleting that row while still offline returned to `$145.45` / `5 expenses`. Airplane mode was then disabled (`airplane_mode_on=0`). |
| 15 | **Not executed** | Phone reboot was not performed on the user's device. Persistence was verified instead via force-stop/relaunch, activity recreation (instrumentation test), and on-device database close/reopen (instrumentation test). |
| 16 | Pass | `dumpsys package com.example.expensetracker` lists only `com.example.expensetracker.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`; no `INTERNET`. `aapt2 dump badging` on the APK shows the same. |

**Instrumentation tests on this device:** `.\gradlew.bat :app:connectedDebugAndroidTest` → `BUILD SUCCESSFUL`, `tests=10 failures=0 errors=0 skipped=0`.

**Cleanup:** `adb shell pm clear com.example.expensetracker` followed by launch showed `$0.00`, `All categories`, `0 expenses`, “No expenses yet”. The test APK was uninstalled and the final debug APK was left installed with empty data.

**Not covered by manual testing:** phone reboot (step 15), verbatim Transport/Health chip taps (step 8), light theme (device was in dark mode), and any device other than the Xiaomi 25080RABDG on Android 17.

## 6. Capturing screenshots

The 13 real screenshots in `docs/screenshots/` were captured from the installed app on the device above with:

```powershell
New-Item -ItemType Directory -Force docs\screenshots | Out-Null
adb exec-out screencap -p > docs\screenshots\01-home-empty.png
# ...navigate to each screen, then capture again...
```

They were all taken from the final APK, in dark theme. To recapture after a fresh install, the same manual session can be repeated; suggested names are the existing ones in [`screenshots/README.md`](screenshots/README.md). Avoid fabricated or mockup images. Do not add generated images as app screenshots.

## 7. Troubleshooting

- **Xiaomi HyperOS/MIUI: `INSTALL_FAILED_USER_RESTRICTED: Install canceled by user`.** HyperOS launches its own `AdbInstallActivity` confirmation dialog for adb installs (text observed in Vietnamese: “Cài đặt qua USB” / “Cài đặt ứng dụng này qua USB?” with a countdown). If nobody taps **Install** before the countdown ends, installation fails with this error. Confirm the prompt on the phone while `adb install` or Gradle is running, or enable **Developer options → Install via USB** so the prompt does not block unattended installs. Ticking “Remember my choice” in the dialog was not consistently sufficient across later installs during verification.
- **`connectedDebugAndroidTest` can report `BUILD SUCCESSFUL` with zero tests when installation fails.** During verification, Gradle printed `Failed to install APK ... INSTALL_FAILED_USER_RESTRICTED` followed by `BUILD SUCCESSFUL`, and the XML report contained `tests="0"`. Always check `app/build/outputs/androidTest-results/connected/debug/TEST-*.xml` for a non-zero test count and `failures="0"`.
- **`adb shell input text` and the Vietnamese Telex keyboard.** On the test device, the active Telex input method transformed injected text (for example `Cafe` → `Càe`, `Metro` → `Mẻto`, `Coffee` → `Cofee`). This is keyboard behavior, not app behavior; `uiautomator dump` was used to verify the actual field contents before saving. Use descriptions without Telex tone-key sequences or verify/replace text before tapping Save.
- **`apksigner.bat` on Windows reports `JAVA_HOME is not set`.** Set `JAVA_HOME` in the same PowerShell session before running `apksigner` (for example `$env:JAVA_HOME = 'D:\Eclipse Adoptium\jdk-21.0.1.12-hotspot'`).
- **Clean app data without reinstalling.** `adb shell pm clear com.example.expensetracker` resets the database and DataStore preference; relaunching shows the empty state.
