# MyFinance

A personal finance tracker for Android, written in Kotlin. Record your income and expenses, set a monthly budget, and see where your money goes by category. All data stays on the device.

Built as a second-year university project for a Mobile Application Development module.

**[⬇ Download the APK (v1.0.0)](https://github.com/Sajith22/MyFinance/releases/latest)**

<!--
## Screenshots

To add screenshots: create a `screenshots/` folder, add PNGs with these names, then remove this comment's start and end lines.

| Home | Add transaction | Analysis | Budget |
|:---:|:---:|:---:|:---:|
| <img src="screenshots/home.png" width="200"> | <img src="screenshots/add.png" width="200"> | <img src="screenshots/analysis.png" width="200"> | <img src="screenshots/budget.png" width="200"> |
-->

## Features

- **Dashboard.** Shows your current balance (total income minus total expenses) and a progress bar for this month's spending against your budget.
- **Transactions.** Add, edit and delete income and expense entries, each with a title, amount, category and date (picked from a calendar). Delete asks you to confirm first.
- **Categories.** Income uses Salary, Freelance, Investments, Gift and Other. Expenses use Food, Transport, Bills, Entertainment, Shopping, Health, Education and Other.
- **Spending analysis.** Breaks down expenses by category with amounts and percentages. You can filter by This Month, Last Month, This Year or All Time.
- **Monthly budget.** Set a budget and choose a currency (USD, EUR, GBP, JPY, CAD, AUD, INR or LKR). The app sends a notification when you reach 90% of the budget and again when you go over it.
- **Backup.** Export all transactions to a JSON file you choose the location of.

## Install

1. On your Android phone (Android 5.0 or newer), open the [latest release](https://github.com/Sajith22/MyFinance/releases/latest) and download `MyFinance-v1.0.0.apk`.
2. Open the downloaded file. Android will ask you to allow installing apps from this source; allow it.
3. If you already have an older app called "My Finance" installed, uninstall it first.

The app isn't on the Google Play Store, so Android shows a warning for apps installed this way. That's expected.

## Tech stack

| | |
|---|---|
| Language | Kotlin 2.0 |
| UI | XML layouts, Material Components, RecyclerView, BottomNavigationView |
| Storage | Transactions saved as JSON in app-private storage (Gson); settings in SharedPreferences |
| Build | Gradle (Kotlin DSL), Android Gradle Plugin 8.9 |
| Android | Min SDK 21 (Android 5.0), target SDK 35 (Android 15) |

## Project structure

```
app/src/main/java/com/example/myfinance/
├── MainActivity.kt              Dashboard: balance, budget progress, transaction list
├── AddTransactionActivity.kt    Add or edit a transaction
├── CategoryAnalysisActivity.kt  Spending by category, with time filters
├── BudgetSetupActivity.kt       Monthly budget and currency
├── SettingsActivity.kt          Data export
├── BaseNavigationActivity.kt    Shared bottom navigation and back handling
├── adapters/                    RecyclerView adapters for transactions and categories
├── models/                      Transaction, Category, CategorySummary
└── utils/
    ├── TransactionManager.kt    Loads, saves and exports transactions (JSON file)
    └── PrefsManager.kt          Budget and currency settings
```

## Build from source

You need Android Studio (or the Android SDK with JDK 17).

```bash
git clone https://github.com/Sajith22/MyFinance.git
cd MyFinance
./gradlew assembleDebug
```

The APK is written to `app/build/outputs/apk/debug/app-debug.apk`. Or open the folder in Android Studio and press **Run**.

## Known limitations

- **Import Data** in Settings is not implemented yet; the button does nothing.
- On Android 13 and newer, the app doesn't ask for notification permission, so budget alerts only appear if you enable notifications for the app in system settings.
- Deleting a transaction crashes on Android 5 and 6 (it uses an API added in Android 7).
- Data is stored only on the device. Uninstalling the app deletes it, so export a backup first.

## Author

Sajith ([@Sajith22](https://github.com/Sajith22))
