# MyFinance

[![Android CI](https://github.com/Sajith22/MyFinance/actions/workflows/android-ci.yml/badge.svg)](https://github.com/Sajith22/MyFinance/actions/workflows/android-ci.yml)

A personal finance tracker for Android, written in Kotlin. Record your income and expenses, set a monthly budget, and see where your money goes by category. All data stays on the device.

Built as a second-year university project for a Mobile Application Development module.

**[⬇ Download the latest APK](https://github.com/Sajith22/MyFinance/releases/latest)**

## Screenshots

| Home | Add transaction | Analysis | Budget | Settings |
|:---:|:---:|:---:|:---:|:---:|
| <img src="screenshots/home.jpg" width="160" alt="Home screen with balance and monthly budget"> | <img src="screenshots/add.jpg" width="160" alt="Add transaction form"> | <img src="screenshots/analysis.jpg" width="160" alt="Spending by category"> | <img src="screenshots/budget.jpg" width="160" alt="Monthly budget and currency setup"> | <img src="screenshots/settings.jpg" width="160" alt="Settings with data export and import"> |

## Features

- **Dashboard.** Shows your current balance (total income minus total expenses) and a progress bar for this month's spending against your budget.
- **Transactions.** Add, edit and delete income and expense entries, each with a title, amount, category and date (picked from a calendar). Delete asks you to confirm first.
- **Categories.** Income uses Salary, Freelance, Investments, Gift and Other. Expenses use Food, Transport, Bills, Entertainment, Shopping, Health, Education and Other.
- **Spending analysis.** Breaks down expenses by category with amounts and percentages. You can filter by This Month, Last Month, This Year or All Time.
- **Monthly budget.** Set a budget and choose a currency (USD, EUR, GBP, JPY, CAD, AUD, INR or LKR). The app sends a notification when you reach 90% of the budget and again when you go over it (it asks for notification permission on Android 13+).
- **Backup and restore.** Export all transactions to a JSON file, and import it again later or on another phone.
- **Navigation.** A bottom menu on every main screen: Home, Analysis, Budget and Settings.

## Install

1. On your Android phone (Android 5.0 or newer), open the [latest release](https://github.com/Sajith22/MyFinance/releases/latest) and download the `.apk` file under **Assets**.
2. Open the downloaded file. Android will ask you to allow installing apps from this source; allow it.
3. If you installed v1.0.0, uninstall it first. From v1.1.0 the app has a new package name, so the two would appear side by side.

The app isn't on the Google Play Store, so Android shows a warning for apps installed this way. That's expected.

## Tech stack

| | |
|---|---|
| Language | Kotlin 2.0 |
| UI | XML layouts, Material Components, RecyclerView, BottomNavigationView |
| Architecture | MVVM: Activities, ViewModels (StateFlow), repositories |
| Storage | Room (SQLite) database for transactions; settings in SharedPreferences; JSON (Gson) for backup files |
| Testing | JUnit and kotlinx-coroutines-test unit tests; instrumented tests for the database migration |
| CI | GitHub Actions: unit tests, lint, debug APK and emulator tests on every push |
| Build | Gradle (Kotlin DSL), Android Gradle Plugin 8.9 |
| Android | Min SDK 21 (Android 5.0), target SDK 35 (Android 15) |

## Project structure

```
app/src/main/java/com/sajith/myfinance/
├── MainActivity.kt              Dashboard: balance, budget progress, transaction list
├── AddTransactionActivity.kt    Add or edit a transaction
├── CategoryAnalysisActivity.kt  Spending by category, with time filters
├── BudgetSetupActivity.kt       Monthly budget and currency
├── SettingsActivity.kt          Backup export and import
├── BaseNavigationActivity.kt    Shared bottom navigation
├── MyFinanceApp.kt              Creates the database and repositories once
├── ui/                          A ViewModel for each screen
├── domain/                      Balance, budget and category calculations; form checks
├── data/
│   ├── AppDatabase.kt           Room database
│   ├── TransactionDao.kt        Database queries
│   ├── TransactionRepository.kt Reads and changes transactions; backup export and import
│   ├── SettingsRepository.kt    Budget and currency settings
│   └── LegacyJsonMigration.kt   One-time move of v1.1.0 data into the database
├── adapters/                    RecyclerView adapters for transactions and categories
└── models/                      Transaction, Category, CategorySummary
```

## Build from source

You need Android Studio (or the Android SDK with JDK 17).

```bash
git clone https://github.com/Sajith22/MyFinance.git
cd MyFinance
./gradlew assembleDebug
```

The APK is written to `app/build/outputs/apk/debug/app-debug.apk`. Or open the folder in Android Studio and press **Run**.

To run the tests:

```bash
./gradlew testDebugUnitTest          # unit tests, no phone needed
./gradlew connectedDebugAndroidTest  # instrumented tests, needs a phone or emulator
```

## Known limitations

- Data is stored only on the device. Uninstalling the app deletes it, so export a backup first.
- Importing a backup replaces all current transactions rather than merging them (the app asks you to confirm first).

## Changelog

**Unreleased**
- Transactions are now stored in a Room database. On first launch, existing data moves over from the old JSON file automatically, and the old file is kept as `transactions.json.migrated`.
- Importing a backup is all-or-nothing: if the file has an unreadable entry, nothing changes.
- The screens keep what you've entered when the phone is rotated, and budget alerts no longer repeat after a rotation.
- Code reorganised as MVVM, with unit tests and GitHub Actions CI.

**v1.1.0**
- New package name `com.sajith.myfinance`.
- Fixed: new or edited transactions didn't appear on Home until the app was restarted, and deleting a transaction could erase ones added in the meantime.
- Fixed: deleting a transaction crashed on Android 5 and 6.
- Bottom menu added to the Analysis, Budget and Settings screens.
- Asks for notification permission on Android 13+ so budget alerts work; each alert is sent once instead of every time Home opens.
- Import asks for confirmation and accepts backups that some phones don't label as JSON.

**v1.0.0**
- First release.

## Author

Sajith ([@Sajith22](https://github.com/Sajith22))
