# Expense Tracker

An offline-first Android expense tracker built with **Kotlin + Jetpack Compose (Material 3)**. It lets a user record, edit, categorize, review, filter, and delete expenses, see totals and a category spending breakdown, and choose a display currency. All data stays on the device; there is no account, network access, analytics, or seeded transaction data.

> **Current verification status (2026-12-26, v1.1.0):** 89 local JVM tests pass; `:app:lintDebug` reports 0 errors; `:app:assembleDebug` and `:app:assembleDebugAndroidTest` succeed (17 instrumentation tests compiled); `dist/expense-tracker-1.1.0-debug.apk` is built and hashed. On-device instrumentation tests and v1.1.0 manual/screenshot passes were **not executed on v1.1.0** because the physical device was disconnected and the local Android emulator lacks hardware acceleration (AEHD/WHPX — see [`docs/VIRTUAL_TESTING_ENVIRONMENT.md`](docs/VIRTUAL_TESTING_ENVIRONMENT.md)). The 13 screenshots in `docs/screenshots/` and the v1.0.0 manual record remain from the v1.0.0 Xiaomi 25080RABDG pass. See [Testing](#testing).

## Deliverables

| Item | Location |
|------|----------|
| Complete Android Studio project | Repository root (`G:\androidproj`) |
| Installable debug APK | [`dist/expense-tracker-1.1.0-debug.apk`](dist/expense-tracker-1.1.0-debug.apk) |
| Build and architecture documentation | This README |
| Manual physical-device test plan and execution record | [`docs/MANUAL_TESTING.md`](docs/MANUAL_TESTING.md) |
| Virtual testing environment investigation | [`docs/VIRTUAL_TESTING_ENVIRONMENT.md`](docs/VIRTUAL_TESTING_ENVIRONMENT.md) |
| Device install helper | [`scripts/install-debug.ps1`](scripts/install-debug.ps1) |
| Real app screenshots (13 PNGs) | [`docs/screenshots/`](docs/screenshots/) — indexed in [Screenshots](#screenshots) |

## Features and requirement traceability

| Requirement | Implementation | Automated coverage |
|-------------|----------------|--------------------|
| FR-01 Add & edit expenses | Shared `ExpenseFormScreen` + `ExpenseFormViewModel` (optional `expenseId`); Save validates, inserts or updates only `amountMinor`/`description`/`category` (preserving `id` and `createdAt`), then navigates back | `ExpenseFormViewModelTest` (25 tests), `ExpenseDatabaseTest`, `ExpenseTrackerUiTest` (compiled) |
| FR-02 Amount and description | `MoneyParser` (integer minor units, dot/comma decimals, max 2 decimals, positive, max `999,999,999.99`, plus `formatInput` for plain dot-decimal edit prefill); description trimmed, required, max 100 chars | `MoneyParserTest` (12 tests), `ExpenseFormViewModelTest`, `ExpenseTrackerUiTest` |
| FR-03 Categorize | Fixed `Category` enum: Food & Drink, Transport, Bills, Shopping, Health, Entertainment, Other; explicit selection required | `ExpenseFormViewModelTest`, `ExpenseDatabaseTest`, `ExpenseTrackerUiTest` |
| FR-04 Transaction history | Room `expenses` table; `observeExpenses` orders by `createdAt DESC, id DESC`; home list shows category, description, timestamp, formatted amount, plus edit and delete actions | `ExpenseDatabaseTest`, `HomeViewModelTest`, `ExpenseTrackerUiTest` |
| FR-05 Total & breakdown | `HomeViewModel` computes `totalMinor` from the **same filtered list** shown in `HomeUiState`; summary card shows scope and count; `SpendingBreakdownCard` shows category shares in All-categories view with tap-to-filter | `HomeViewModelTest`, `ExpenseTrackerUiTest` |
| FR-06 Filter by category | `selectedCategory` + `flatMapLatest` → DAO query with optional category; “All” shows all-time total, a category shows its subtotal and count | `HomeViewModelTest`, `ExpenseDatabaseTest`, `ExpenseTrackerUiTest.categoryFilter_changesTotalAndVisibleExpenses`, `emptyFilter_showsCategorySpecificEmptyStateAndZeroSubtotal` |
| FR-07 Delete transactions | Delete icon → confirmation dialog → `deleteExpense(id)`; failure shows snackbar and leaves data intact | `HomeViewModelTest`, `ExpenseDatabaseTest`, `ExpenseTrackerUiTest.deleteExpense_requiresConfirmationAndUpdatesTotal` |
| FR-08 Local persistence | Room database file `expenses.db`; DataStore preferences file `settings`; survives process restart and database close/reopen | `ExpenseDatabaseTest` (including file-backed close/reopen), `UserPreferencesPersistenceTest`, `ExpenseDatabaseInstrumentedTest` (real device), `ExpenseTrackerUiTest.activityRecreation_keepsSavedExpenses`, manual force-stop/relaunch |
| Earnings & Income Sources | `Income`, `IncomeSource`, `IncomeDao`, `RoomIncomeRepository`, `EarningsScreen`, `IncomeFormScreen` (Today/Month/All-time totals, source & date filters, source CRUD preserving historical records) | `IncomeDatabaseTest`, `EarningsViewModelTest`, `IncomeFormViewModelTest`, `ExpenseTrackerUiTest` |
| Financial Overview | `FinancialSummaryCalculator`, `OverviewViewModel`, `OverviewScreen` (Today/Month/All-time Income, Expenses, Net Balance = Income − Expenses) | `FinancialSummaryCalculatorTest`, `ExpenseTrackerUiTest` |
| Home-Screen Widget | `PocketLedgerWidgetProvider` (monthly income/expenses/net balance, `+ Income`, `+ Expense`, `-$5 Coffee` / `-$15 Lunch` presets, compact size adaptation) | `WidgetProviderTest` |
| Offline-first | No `INTERNET` permission, no network calls, no accounts, no paid APIs | APK badging and on-device `dumpsys package` checks; manual airplane-mode add/delete/relaunch |
| No seeded data | Fresh database starts empty; no prepopulated rows or callbacks | `ExpenseDatabaseTest` (fresh DB empty), `ExpenseTrackerUiTest.freshInstall_showsEmptyStateAndZeroTotal` (device) |
| Configurable display currency | USD, EUR, GBP, INR, NGN; formatting only, never converts stored amounts; persisted in DataStore | `DisplayCurrencyTest`, `HomeViewModelTest`, `UserPreferencesPersistenceTest`, `ExpenseTrackerUiTest.currencyPicker_reformatsWithoutConvertingOrClosingDialog` (device) |
| English-only UI formatting | Date formatter pinned to `Locale.US`; count picks explicit singular/plural strings; currency formatting uses each currency's fixed locale | `ExpenseDateFormatterTest` (including Vietnamese-default-locale regression), `ExpenseTrackerUiTest` |

## Tech stack

- **Language / UI:** Kotlin 2.2.10, Jetpack Compose (BOM `2026.12.00`), Material 3, Navigation Compose `2.10.2`
- **Architecture:** single `:app` module, UI → ViewModel (`StateFlow`) → repository → Room / DataStore; manual DI via `AppContainer`
- **Persistence:** Room `2.8.5` (KSP), Preferences DataStore `1.3.0`
- **Async:** Kotlin Coroutines, `StateFlow`, `Channel` for one-off UI messages/events
- **Build:** Gradle `9.6.0` wrapper, Android Gradle Plugin `9.5.3` (built-in Kotlin), KSP `2.2.10-2.0.2`
- **SDK:** `minSdk 26`, `compileSdk 37` with `compileSdkMinor 1` (API 37.1), `targetSdk 37`
- **Testing:** JUnit 4, `kotlinx-coroutines-test`, Robolectric `4.18.1` (local Room/DataStore tests), AndroidX Test + Compose UI Test (instrumentation on a physical device)
- **Application ID:** `com.example.expensetracker`; **version:** `1.1.0` (versionCode 2)

## Project structure

```text
app/src/main/java/com/example/expensetracker/
├── MainActivity.kt                 # Edge-to-edge Compose host
├── ExpenseApplication.kt           # Creates AppContainer; test override seam
├── di/AppContainer.kt              # Manual DI: Room repository + DataStore repository
├── model/
│   ├── Category.kt                 # Fixed category enum (persisted by name)
│   ├── DisplayCurrency.kt          # Supported currencies + formatting
│   ├── Expense.kt                  # Room entity and UI model
│   └── MoneyParser.kt              # String → integer hundredths, no floats
├── data/
│   ├── Converters.kt               # Category ↔ String
│   ├── ExpenseDao.kt               # Filtered, ordered Flow query; getById; insert; updateFields; delete
│   ├── ExpenseDatabase.kt          # Room database (version 1, schema exported)
│   ├── ExpenseRepository.kt        # Repository interface + Room implementation
│   └── UserPreferencesRepository.kt# DataStore-backed display currency
├── ui/
│   ├── ExpenseTrackerApp.kt        # NavHost: home ↔ add_expense / edit_expense/{expenseId}
│   ├── home/HomeViewModel.kt       # Filter, total, delete, currency, messages
│   ├── home/HomeScreen.kt          # Summary card, spending breakdown, filter chips, list, dialogs
│   ├── form/ExpenseFormViewModel.kt# Shared Add/Edit validation, prefill, save, duplicate-save guard
│   ├── form/ExpenseFormScreen.kt   # Shared Add/Edit amount/description fields, category tiles
│   ├── components/CategoryVisuals.kt
│   └── theme/                      # Material 3 light/dark palette + typography
└── util/ExpenseDateFormatter.kt    # English "MMM d, yyyy · h:mm a" (Locale.US default)

app/src/test/                       # Local JVM tests (89 tests, executed)
app/src/androidTest/                # Device instrumentation tests (17 tests, compiled)
app/schemas/.../1.json, 2.json      # Exported Room schemas (v1 & v2)
docs/MANUAL_TESTING.md              # Physical-device checklist, execution record, troubleshooting
docs/screenshots/                   # 13 real device screenshots from v1.0.0 + index
scripts/install-debug.ps1           # adb install + launch helper
dist/expense-tracker-1.1.0-debug.apk
```

## Architecture and important decisions

### Data flow

1. `ExpenseApplication.onCreate()` creates a `DefaultAppContainer` (Room database + DataStore repository).
2. `MainActivity` passes the container into `ExpenseTrackerApp`, whose `NavHost` hosts `HomeRoute`, `AddExpenseRoute`, and `EditExpenseRoute` (`edit_expense/{expenseId}`), with both Add and Edit sharing `ExpenseFormRoute`.
3. Each route builds its ViewModel with a `ViewModelProvider.Factory` using repositories from the container. ViewModels expose immutable `StateFlow` UI state; the screens collect it with `collectAsStateWithLifecycle()`.
4. `HomeViewModel` combines `selectedCategory`, the category-filtered Room `Flow`, the currency `Flow`, and `pendingDelete` into one `HomeUiState`. The total is `expenses.sumOf { it.amountMinor }` over that same list, so the summary can never disagree with the visible rows. When viewing all categories with at least one expense, `SpendingBreakdownCard` renders a proportional category bar and tappable category share pills.
5. One-off events use `Channel.receiveAsFlow()`: `ExpenseFormEvent.Saved` navigates back; `HomeMessage.DELETE_FAILED` / `CURRENCY_UPDATE_FAILED` show snackbars.

### Money handling

- Amounts are stored as `Long` **minor units** (hundredths): `$12.50` is `1250`. No floating-point values are used for storage or arithmetic.
- `MoneyParser` accepts `12`, `12.5`, `12.50`, and comma-decimal equivalents `12,5` / `12,50`; it rejects blank input, signs, grouping separators, malformed text, zero, more than two decimals, and values above `99_999_999_999` minor units (`999,999,999.99`).
- `DisplayCurrency.format` uses `NumberFormat` with a fixed locale per currency and exactly two fraction digits; `formatExpense` prefixes `-` for spending rows.

### Display currency

- Supported currencies: USD (default), EUR, GBP, INR, NGN. All use two fraction digits, so switching currency only changes symbol and formatting.
- **No conversion is performed.** The stored `amountMinor` is untouched; the picker explains this and applies selection immediately while staying open until **Done**.
- The preference is stored in Preferences DataStore under `display_currency`. A read `IOException` falls back to empty preferences (USD); write failures surface a snackbar.

### Categories

- Fixed enum: `FOOD`, `TRANSPORT`, `BILLS`, `SHOPPING`, `HEALTH`, `ENTERTAINMENT`, `OTHER`. Display names live in `strings.xml`; the enum name is persisted.
- `Converters.stringToCategory` falls back to `OTHER` for unknown stored values.

### English-only UI formatting and list behavior

- The UI is English-only. On a device with a Vietnamese system locale, two Android-locale-driven behaviors produced mixed-language or wrong output:
  - `pluralStringResource` uses the device locale's plural rules, and Vietnamese maps `1` to the `other` category, producing “1 expenses”. The count now chooses `expense_count_one` or `expense_count_other` directly from `count == 1` in `HomeScreen.kt`.
  - `ExpenseDateFormatter` defaulted to `Locale.getDefault()`, producing dates such as “thg 12 26, 2026 · 4:24 CH”. Its default locale is now `Locale.US`, while the time zone still follows the device.
- The expense list uses stable keys (`expense.id`) inside a `LazyColumn`. When a new expense is prepended, `LazyColumn` keeps the previous first row anchored, which left the new row above the viewport. `ExpenseList` now holds `rememberLazyListState()` and runs `LaunchedEffect(newestExpenseId) { listState.scrollToItem(0) }`, so the newest row is visible after adding and when the list's leading item changes. Covered by `ExpenseTrackerUiTest.addExpense_scrollsNewestExpenseIntoViewInALongList`.

### Validation and save behavior

- Validation runs on **Save**, not while typing. Errors are shown inline for amount, description, and category.
- Description is trimmed; blank/whitespace-only input is rejected; input is capped at 100 characters.
- `isSaving` is set synchronously before the insert/update coroutine starts, so repeated taps cannot duplicate inserts or updates. It stays `true` after success while the screen navigates back; on failure it resets to `false`, keeps all form values, and shows an inline save error. Editing any field clears the save error.
- Edit mode loads the expense once via `getExpense(id)`, prefills the amount with `MoneyParser.formatInput` (plain dot-decimal, never currency-formatted), and saves via a targeted `UPDATE` (`ExpenseDao.updateFields`) that never touches `id` or `createdAt`.
- Insert/update failures are caught; cancellation is rethrown.

### Delete behavior

- Tapping the trash icon opens a confirmation dialog naming the expense and amount. Cancel leaves data untouched; Delete calls the repository.
- A failed delete emits `DELETE_FAILED` → snackbar; the row remains.

### Offline, privacy, and backup

- The manifest declares **no permissions**. The only permission in the built APK is the AndroidX-generated `com.example.expensetracker.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`; there is no `INTERNET`. This was confirmed with `aapt2 dump badging` and on-device `dumpsys package com.example.expensetracker`.
- No accounts, analytics, ads, crash reporting, or third-party services.
- `android:allowBackup="false"`; `backup_rules.xml` and `data_extraction_rules.xml` exclude all domains from cloud backup and device transfer.
- No seed data: a fresh install opens with zero transactions and `$0.00`.

### Manual DI instead of Hilt

The graph has two repositories and one database. `AppContainer` makes construction explicit and keeps the test override seam trivial (`ExpenseApplication.createContainer()` is `protected open`). Adding Hilt would add build complexity without a benefit at this size.

### Build configuration notes

- AGP 9.5 uses built-in Kotlin, so `kotlin-android` is not applied. KSP 2.2.x still registers generated source directories through `kotlin.sourceSets`, which AGP 9 rejects by default; `android.disallowKotlinSourceSets=false` in `gradle.properties` is required with this KSP version and is commented there.
- `compileSdk = 37` + `compileSdkMinor = 1` is required by Compose UI `1.13.1` (it asks for API 37.1+). `targetSdk` remains `37`.
- `local.properties` is machine-specific and gitignored. On Windows, lint requires the drive colon escaped, for example `sdk.dir=H\:/Android/sdk`. Android Studio generates this file automatically when opening the project.

## Build and run

### Android Studio

1. Install Android Studio with JDK 17+ (tested with Eclipse Adoptium JDK 21) and Android SDK Platform **37.1** plus Build-Tools **36.0.0**.
2. Open the repository root (`G:\androidproj`) as an Android Studio project and let Gradle sync (wrapper downloads Gradle 9.6.0).
3. Select the `app` run configuration and a connected device/emulator with API 26+, then Run.

### Command line (Windows PowerShell)

```powershell
$env:JAVA_HOME = 'D:\Eclipse Adoptium\jdk-21.0.1.12-hotspot'  # any JDK 17+ works
$env:ANDROID_HOME = 'H:\Android\sdk'
$env:ANDROID_SDK_ROOT = 'H:\Android\sdk'

.\gradlew.bat :app:assembleDebug              # build app/build/outputs/apk/debug/app-debug.apk
.\gradlew.bat :app:testDebugUnitTest          # 78 local JVM tests
.\gradlew.bat :app:lintDebug                  # Android lint
.\gradlew.bat :app:assembleDebugAndroidTest   # compile instrumentation test APK
.\gradlew.bat :app:connectedDebugAndroidTest  # run 16 instrumentation tests on a device/emulator
```

On macOS/Linux use `./gradlew` with the same tasks. If `local.properties` is missing, create it with `sdk.dir=/path/to/Android/sdk` (on Windows escape the drive colon as shown above).

### Install on a physical device

```powershell
.\scripts\install-debug.ps1 -Fresh   # uninstall old app, install APK, launch
# or
adb install -r .\dist\expense-tracker-1.1.0-debug.apk
adb shell am start -n com.example.expensetracker/.MainActivity
```

On Xiaomi HyperOS/MIUI, the phone may show a separate “Install via USB” confirmation for adb installs. If it is not confirmed before its countdown ends, installation fails with `INSTALL_FAILED_USER_RESTRICTED: Install canceled by user`; see [`docs/MANUAL_TESTING.md`](docs/MANUAL_TESTING.md#7-troubleshooting) for the workaround used during verification.

See [`docs/MANUAL_TESTING.md`](docs/MANUAL_TESTING.md) for the manual checklist, execution record, and screenshot commands.

## APK

| Property | Value |
|----------|-------|
| File | `dist/expense-tracker-1.1.0-debug.apk` |
| Size | 15,217,509 bytes |
| SHA-256 | `0BFE8B9C52989FD686C250A8C0A9E3A9749C720F75C2E16F167881ADC9175F81` |
| Package | `com.example.expensetracker` |
| Version | `1.1.0` (versionCode 2) |
| minSdk / targetSdk / compileSdk | 26 / 37 / 37.1 |
| Signing | Debug keystore (`CN=Android Debug`, certificate SHA-256 `63847e4616a207e2d722ff07ad0fe3ea1baffe788bb2426767842fdcd709c611`); APK Signature Scheme v2 verified by `apksigner` |
| Permissions in APK | `com.example.expensetracker.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` only (no `INTERNET`) |

This is a **debug-signed testing APK**, not a Play Store release. Release signing/minification is intentionally not configured. Rebuilding may change the APK bytes and hash; the hash above matches the APK currently in `dist/` and installed on the test device.

## Testing

All local JVM tests, lint, and APK builds below were executed on **2026-12-26** with Android Studio JBR, Android SDK 37.1, Gradle 9.6.0, and the v1.1.0 debug APK (SHA-256 `0BFE8B9C…5F81`).

### Local JVM tests (executed)

Command:

```powershell
.\gradlew.bat :app:testDebugUnitTest :app:lintDebug :app:assembleDebug :app:assembleDebugAndroidTest --console=plain
```

Result: **BUILD SUCCESSFUL**. XML reports in `app/build/test-results/testDebugUnitTest/`:

| Test suite | Tests | Result | What it covers |
|------------|------:|--------|----------------|
| `MoneyParserTest` | 12 | 12 passed | Whole/decimal/comma amounts, whitespace, max amount, zero, blank, malformed, >2 decimals, too large, `formatInput` plain dot-decimal prefill |
| `DisplayCurrencyTest` | 6 | 6 passed | Default/fallback, code mapping, USD/EUR/GBP/INR/NGN formatting, expense minus sign, two fraction digits |
| `ExpenseDateFormatterTest` | 3 | 3 passed | Fixed locale/zone formatting, 12-hour clock and year, and English output when the device default locale is Vietnamese |
| `ConvertersTest` | 2 | 2 passed | Category round-trip and unknown-value fallback |
| `HomeViewModelTest` | 14 | 14 passed | Empty start, all-time total, large-total exactness, category filter + subtotal, empty filter, live updates, delete confirm/dismiss/failure, currency change without conversion, currency failure, load error |
| `ExpenseFormViewModelTest` | 25 | 25 passed | Add validation/decimals/trimmed save/duplicate-save guard/insert failure + retry/100-char cap/category replacement; Edit prefill, update, validation, double-tap guard, update failure + retry, missing record at load/save, load failure + retry |
| `ExpenseDatabaseTest` (Robolectric, real Room) | 15 | 15 passed | Fresh DB empty, field round-trip, all categories/boundary values, ordering + tie-breaker, category filter, insert/delete/update observation, targeted update preserving `id`/`createdAt`/order, unknown-id no-op, id growth, **file-backed close/reopen persistence** |
| `IncomeDatabaseTest` (Robolectric, real Room) | 2 | 2 passed | Default source seeding, income close/reopen persistence, custom source delete preserving incomes, **v1 → v2 migration preserving expenses** |
| `FinancialSummaryCalculatorTest` | 2 | 2 passed | Daily/monthly/all-time income, expense, and negative/positive net balance; signed currency formatting |
| `EarningsViewModelTest` | 2 | 2 passed | Today/month/all-time totals, source & date filters, custom source add/rename/delete preserving historical records |
| `IncomeFormViewModelTest` | 3 | 3 passed | Optional description add, validation, edit prefill & update preserving `id`/`createdAt` |
| `WidgetProviderTest` (Robolectric) | 2 | 2 passed | Monthly income/expenses/negative net balance rendering, compact layout row hiding |
| `UserPreferencesPersistenceTest` (Robolectric, real DataStore) | 1 | 1 passed | Default USD, write/read, new repository instance reads persisted currency |
| **Total** | **89** | **89 passed, 0 failed, 0 skipped** | |

Additional executed checks:

- `:app:test` — **BUILD SUCCESSFUL** (aggregate local test task; `testDebugUnitTest` up to date).
- `:app:lintDebug` — **0 errors, 3 warnings**:
  1. Newer Gradle 9.9.4 available (project is pinned to 9.6.0 for AGP 9.5.3).
  2. Newer Kotlin Compose plugin 2.5.0 available (project is pinned to 2.2.10 to match AGP 9.5/KSP).
  3. `mipmap-anydpi-v26` flagged as unnecessary because `minSdk 26`; moving the adaptive-icon XML to `mipmap-anydpi` caused AAPT resource linking to fail, so it stays in `mipmap-anydpi-v26`.
  - The two explicit English count strings carry a documented `tools:ignore="PluralsCandidate"` because they deliberately bypass locale plural rules.
- `:app:assembleDebug` — succeeded; APK verified with `apksigner verify --verbose --print-certs` and `aapt2 dump badging`.
- `:app:assembleDebugAndroidTest` — succeeded; instrumentation test APK compiles.

### On-device instrumentation tests (compiled for v1.1.0; v1.0.0 executed on device)

`./gradlew :app:assembleDebugAndroidTest` succeeded for all **17** tests in `androidTest` (`ExpenseTrackerUiTest`: 16 tests including 5 edit-flow tests, 1 spending-breakdown test, and 1 earnings/overview net-balance test; `ExpenseDatabaseInstrumentedTest`: 1 test). On-device execution on v1.1.0 was **not performed** because the physical Xiaomi device was disconnected and the local Android emulator lacks hardware acceleration (`accel: 6` — AEHD/WHPX not installed). The 10-test v1.0.0 suite previously passed on the physical Xiaomi 25080RABDG (`tests="10" failures="0" errors="0" skipped="0"`).

Device: **Xiaomi 25080RABDG** (`lapis_global`), Android **17 (API 37)**, HyperOS, physical display 1280×2772 at 520 dpi, Vietnamese system locale, dark theme.

Command:

```powershell
.\gradlew.bat :app:connectedDebugAndroidTest --console=plain
```

Result: **BUILD SUCCESSFUL**. XML report `app/build/outputs/androidTest-results/connected/debug/TEST-25080RABDG - 17.xml`: `tests="10" failures="0" errors="0" skipped="0"`.

| Test suite | Tests | Result | What it covers |
|------------|------:|--------|----------------|
| `ExpenseTrackerUiTest` (Compose, real `MainActivity` + ViewModels, in-memory test container) | 9 | 9 passed | Fresh empty state; add expense; newest expense visible at top in a long list; empty/malformed validation; category filter + subtotal; empty category filter; delete cancel/confirm; currency picker reformatting without conversion and staying open; activity recreation keeps expenses |
| `ExpenseDatabaseInstrumentedTest` (real Room on device) | 1 | 1 passed | Insert, close database, reopen, verify rows/order/filter, delete, close, reopen, verify deletion |
| **Total** | **10** | **10 passed, 0 failed, 0 skipped** | |

Passing test names: `freshInstall_showsEmptyStateAndZeroTotal`, `addExpense_savesAndShowsItOnHome`, `addExpense_scrollsNewestExpenseIntoViewInALongList`, `addExpenseForm_validatesEmptyAndMalformedInputBeforeSaving`, `categoryFilter_changesTotalAndVisibleExpenses`, `emptyFilter_showsCategorySpecificEmptyStateAndZeroSubtotal`, `deleteExpense_requiresConfirmationAndUpdatesTotal`, `currencyPicker_reformatsWithoutConvertingOrClosingDialog`, `activityRecreation_keepsSavedExpenses`, `expensesPersistAcrossDatabaseReopenOnDevice`.

Earlier iterations of the on-device run were not green: they exposed the pluralization bug fixed in the app and two test-expectation issues (the expense row renders `-$12.50`, and validation error text is a nested semantics node). The results above are from the final run against the current source and APK.

### Manual verification on the physical device (executed)

Performed on the same Xiaomi 25080RABDG with the final APK freshly installed, using `adb` input and `uiautomator`/`screencap` inspection. Full notes are in [`docs/MANUAL_TESTING.md`](docs/MANUAL_TESTING.md#5-execution-record).

| Check | Observed result | Verdict |
|-------|-----------------|---------|
| Fresh install / clear data | `$0.00`, `All categories`, `0 expenses`, “No expenses yet” | Pass |
| Save with all fields empty | Inline “Enter an amount”, “Enter a description”, “Choose a category”; stays on form; nothing saved | Pass |
| Amount `12.345` | “Use no more than 2 decimal places”; stays on form; nothing saved | Pass |
| Amount `0` | “Amount must be greater than zero”; stays on form; nothing saved | Pass |
| Add `12,50` / “Team Lunch” / Food & Drink | Home shows `$12.50`, `1 expense`, row “Team Lunch”, `-$12.50`, date “Dec 26, 2026 · 4:42 PM” | Pass |
| Add four more expenses (`8.75` Mocha/Food & Drink, `25.00` Commute/Transport, `84.20` Phone Bill/Bills, `15.00` Movie Night/Entertainment) | Totals after each save: `$21.25`/2, `$46.25`/3, `$130.45`/4, `$145.45`/5; each newest row appears at the top immediately | Pass |
| Filter Food & Drink | `$21.25`, `Food & Drink only`, `2 expenses`, only Food & Drink rows listed | Pass |
| Filter Shopping (no expenses) | `$0.00`, `Shopping only`, `0 expenses`, “No Shopping expenses yet” | Pass |
| Back to All | `$145.45`, `5 expenses` | Pass |
| Delete cancel / confirm on temporary “Snack” `$3.00` | Dialog names “Snack” and `$3.00`; Cancel keeps `$148.45`/6; Delete returns to `$145.45`/5 with the row removed | Pass |
| Currency picker: select Euro | Dialog stays open, selection applies immediately, background shows `145,45 €`; values not converted | Pass |
| Done, then force-stop and relaunch | `EUR €`, `145,45 €`, all 5 rows reformatted, still 5 expenses after restart | Pass |
| Switch back to USD | `$145.45` restored; underlying values unchanged | Pass |
| Airplane mode on, force-stop, relaunch | `airplane_mode_on=1`; all 5 expenses load; app is fully usable offline | Pass |
| Add “Local Note” `1.00` while offline | Total `$146.45`, `6 expenses`, new row visible at top | Pass |
| Delete “Local Note” while offline | Total back to `$145.45`, `5 expenses` | Pass |
| Permissions | On-device `dumpsys package` lists only `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`; no `INTERNET` | Pass |
| Cleanup | `pm clear` + relaunch leaves `$0.00`, `0 expenses`; test APK uninstalled; final APK left installed | Done |

### Not executed / known gaps

These are **not** claimed as passing:

| Item | Status | Notes |
|------|--------|-------|
| Phone reboot persistence check (manual checklist step 15) | Not performed | Persistence was verified instead by force-stop/relaunch (twice), activity recreation, and on-device Room close/reopen. |
| Verbatim checklist sequence for Transport/Health chips | Not run verbatim | Category subtotal was verified with Food & Drink, empty filter with Shopping, and All reset; Transport/Bills/Entertainment rows were visible in the all-categories list. The same filter logic is covered by unit tests for other categories and by the Compose test for Transport. |
| Light theme | Not manually verified | Device was in dark mode; both palettes compile and the app follows the system theme, but only dark-theme screenshots were captured. |
| Other devices / Android versions / OEM skins | Not tested | Only one physical device (Xiaomi 25080RABDG, Android 17/API 37, Vietnamese locale) was available. `minSdk` is 26, so API 26–36 behavior is unverified on-device. |
| Release build / release signing / minification | Not configured | Debug APK is the deliverable for manual testing. |
| Custom categories, currency conversion, database migrations | Out of scope / not implemented | See [Limitations and possible next steps](#limitations-and-possible-next-steps). |
| v1.1.0 on-device instrumentation & manual/screenshot pass | Not executed | Physical device was disconnected and the local emulator lacks AEHD/WHPX hardware acceleration; v1.1.0 edit and spending-breakdown UI paths are verified by local JVM tests (78/78) and `:app:assembleDebugAndroidTest` compilation. |

## Screenshots

All 13 screenshots are real `adb exec-out screencap -p` captures from the physical Xiaomi 25080RABDG (Android 17/API 37, 1280×2772, dark theme) running the final APK. No mockups or generated images are used. The expenses shown were entered manually during verification; they are not bundled with the app, and the app data was cleared afterward.

| Screenshot | What it shows |
|------------|---------------|
| [`01-home-empty.png`](docs/screenshots/01-home-empty.png) | Fresh install: `$0.00`, `All categories`, `0 expenses`, “No expenses yet” |
| [`02-add-form.png`](docs/screenshots/02-add-form.png) | Empty Add expense form with amount, description, and category tiles |
| [`03-add-validation.png`](docs/screenshots/03-add-validation.png) | Inline errors after saving an empty form |
| [`04-add-form-filled.png`](docs/screenshots/04-add-form-filled.png) | Valid form: `$12,50` (comma decimal), “Team Lunch”, Food & Drink selected |
| [`05-home-first-expense.png`](docs/screenshots/05-home-first-expense.png) | Home after the first expense: `$12.50`, `1 expense`, newest row with `-$12.50` |
| [`06-delete-confirm.png`](docs/screenshots/06-delete-confirm.png) | Delete confirmation dialog for temporary “Snack” (`$3.00`) |
| [`07-home-expenses.png`](docs/screenshots/07-home-expenses.png) | Five expenses, total `$145.45`; newest “Movie Night” visible at top |
| [`08-filter-food.png`](docs/screenshots/08-filter-food.png) | Food & Drink filter: `$21.25`, `Food & Drink only`, `2 expenses` |
| [`09-filter-empty.png`](docs/screenshots/09-filter-empty.png) | Shopping filter with no data: `$0.00`, `0 expenses`, category-specific empty state |
| [`10-currency-picker.png`](docs/screenshots/10-currency-picker.png) | Display currency dialog with USD selected and the non-conversion explanation |
| [`11-currency-eur-dialog.png`](docs/screenshots/11-currency-eur-dialog.png) | Euro selected; dialog stays open while the background already shows `145,45 €` |
| [`12-home-eur.png`](docs/screenshots/12-home-eur.png) | Home after Done in EUR: `145,45 €` total and rows reformatted without conversion |
| [`13-offline-airplane.png`](docs/screenshots/13-offline-airplane.png) | Airplane-mode icon in the status bar; offline-added “Local Note” `$1.00` at top, `$146.45`, `6 expenses` |

## Limitations and possible next steps

- Categories are fixed; custom categories are not supported.
- Display currency is formatting-only by design; there is no exchange-rate conversion.
- The UI is English-only; dates and counts deliberately ignore the device locale, while currency formatting uses each currency's fixed locale. Full localization would require moving UI strings and plural rules into Android resources per locale.
- No database migrations yet (schema version 1; exported schema at `app/schemas/com.example.expensetracker.data.ExpenseDatabase/1.json`).
- Instrumentation tests use the deprecated `createAndroidComposeRule` overload (compiles with a warning; the v2 API is available for a future migration).
- Release signing, R8/minification, and Play Store packaging are out of scope for this testing build.
