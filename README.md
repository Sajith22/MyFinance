<img src="screenshots/logo.png" width="96" alt="MyFinance logo: a wallet with a rising chart">

# MyFinance

[![Android CI](https://github.com/Sajith22/MyFinance/actions/workflows/android-ci.yml/badge.svg)](https://github.com/Sajith22/MyFinance/actions/workflows/android-ci.yml)

A personal finance tracker for Android, written in Kotlin. Record your income and expenses in seconds, set budgets, split costs with roommates, and see where your money goes. In English, Sinhala and Tamil. All data stays on the device.

Built as a second-year university project for a Mobile Application Development module.

**[⬇ Download the latest APK](https://github.com/Sajith22/MyFinance/releases/latest)**

## Screenshots

The app comes in light and dark.

| Home | Quick add | Analysis | Split costs |
|:---:|:---:|:---:|:---:|
| <img src="screenshots/home.jpg" width="180" alt="Home screen with the balance, accounts, monthly budget and transactions"> | <img src="screenshots/quick-add.jpg" width="180" alt="Quick add: an amount and a category to tap"> | <img src="screenshots/analysis.jpg" width="180" alt="Six-month chart of income and expenses, and spending by category"> | <img src="screenshots/split.jpg" width="180" alt="Who owes whom, and the shared expenses"> |

| Budgets | Saving goals | In Sinhala | Settings |
|:---:|:---:|:---:|:---:|
| <img src="screenshots/budget.jpg" width="180" alt="Monthly budget and a budget for food"> | <img src="screenshots/goals.jpg" width="180" alt="Progress towards a laptop, and how much to save each month"> | <img src="screenshots/sinhala.jpg" width="180" alt="Split costs in Sinhala"> | <img src="screenshots/settings.jpg" width="180" alt="Language, theme, app lock, reminders, backup and reports"> |

## Features

**Every day**
- **Quick add.** Type an amount and tap a category to save an expense. The categories you use most come first.
- **Transactions.** Add, edit and delete income, expenses and transfers. Swipe to delete, with undo.
- **Bank messages.** Share a bank's SMS with the app and it fills in the amount and the shop. The app never reads your messages itself.
- **Search and filters.** Find transactions by text, type, category, date or amount, with totals for what's found.
- **Recurring transactions.** Rent, an allowance or a subscription is added for you every day, week, month or year.

**Staying in control**
- **Budgets.** One for the whole month and one for each category. You're notified at 90% and again when a budget is used up.
- **Analysis.** Income and expenses for the last six months in a chart, and spending by category.
- **Accounts.** Cash, bank and card accounts, each with its own balance, and transfers between them.
- **Saving goals.** Follow your progress, see how much to save each month, and get reminders.
- **Custom categories.** Add your own to the built-in ones.

**With roommates**
- **Split costs.** Share an expense equally or by amount. The app works out who owes whom with the fewest payments it can, and you can send the summary to the others.

**The app itself**
- **English, Sinhala and Tamil**, and a light or dark theme.
- **App lock** with the phone's fingerprint or PIN.
- **Home-screen widget** with your balance and a quick-add button.
- **Backup.** Save everything to a file. When you open it again, merge it with your data or replace your data.
- **Reports** as a spreadsheet (CSV) or PDF.
- **Update check.** Tells you when there's a newer version. You can turn it off.
- **8 currencies:** USD, EUR, GBP, JPY, CAD, AUD, INR and LKR.

## Install

1. On your Android phone (Android 5.0 or newer), open the [latest release](https://github.com/Sajith22/MyFinance/releases/latest) and download the `.apk` file under **Assets**.
2. Open the downloaded file. Android will ask you to allow installing apps from this source; allow it.
3. From v2.1.0, the app tells you when there's a newer version. Install it over the old one and your data stays.

**Updating from v2.0.0 or older:** v2.1.0 is signed with a new key, so Android won't install it over an older version. This is needed only once:

1. In the old app, save a backup file. In v2.0.0 it's under **More → Save a backup**.
2. Uninstall the old app. This deletes its data, so check that you have the backup file first.
3. Install the new version, then choose **More → Open a backup** and pick the file.

The app isn't on the Google Play Store, so Android shows a warning for apps installed this way. That's expected.

## Tech stack

| | |
|---|---|
| Language | Kotlin 2.0 |
| UI | Jetpack Compose with Material 3, Navigation Compose |
| Architecture | MVVM: Compose screens, ViewModels (StateFlow), repositories |
| Storage | Room (SQLite) database; settings in SharedPreferences; JSON (Gson) for backup files |
| Background work | WorkManager for recurring transactions and reminders |
| Security | AndroidX Biometric for the app lock |
| Testing | JUnit and kotlinx-coroutines-test unit tests; instrumented tests for the database, its migrations and backups |
| CI | GitHub Actions: unit tests, lint, debug APK and emulator tests on every push |
| Build | Gradle (Kotlin DSL), Android Gradle Plugin 8.9 |
| Android | Min SDK 21 (Android 5.0), target SDK 35 (Android 15) |

## Project structure

```
app/src/main/java/com/sajith/myfinance/
├── MainActivity.kt    The only activity; opens the right screen for widgets and shared text
├── MyFinanceApp.kt    Creates the database and repositories once
├── ui/                Navigation, theme and a ViewModel for each screen
│   ├── screens/       The Compose screens
│   └── components/    Parts that several screens share
├── domain/            Calculations with no Android code: balances, budgets, splitting, goals
├── data/              Room database, backups, settings, and the move from v1.1.0's JSON file
├── models/            What the database stores
├── background/        The daily check and notifications
├── export/            CSV and PDF reports
├── lock/              App lock
└── widget/            Home-screen widget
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

## Making a release

Releases are signed, and Android only installs an update that's signed with the same key as the app it replaces.

Once, on the PC that makes the releases, create the key:

```powershell
powershell -ExecutionPolicy Bypass -File scripts\create-release-key.ps1
```

Keep a copy of the key file and its password somewhere safe. If they're lost, the app can't be updated any more. Neither belongs in git.

For each release:

1. Raise `versionCode` and `versionName` in `app/build.gradle.kts`, and add the changes to the changelog.
2. Run `./gradlew assembleRelease`. The signed APK is `app/build/outputs/apk/release/app-release.apk`. If it's called `app-release-unsigned.apk`, the key wasn't found.
3. Publish a GitHub release with the APK attached. Its tag must be `v` and the version name, such as `v2.1.0`: the app reads the newest version from the tag. Don't mark it as a pre-release, or the app won't see it.

## Privacy

Everything you enter stays on your phone. The app uses the internet for one thing: once a day, when it's opened, it asks GitHub for the number of the newest version. Like any website, GitHub sees the phone's IP address, but nothing from the app is sent. To stop this, turn off **More → Tell me about new versions**.

## Known limitations

- Data is stored only on the device. Uninstalling the app deletes it, so export a backup first.
- Bank messages have to be shared with the app one at a time. Reading them automatically needs SMS access, which Google Play allows only for a few kinds of app.
- Shared costs are kept on your phone only; roommates don't see them unless you send the summary.
- Backups made by v2.0.0 can't be opened in v1.1.0. Older backups still open in v2.0.0.
- The Sinhala and Tamil translations haven't been checked by native speakers yet.

## Changelog

**v2.1.0**
- New: the app tells you when there's a newer version, and you can check for one under More. This needs internet access, which the app didn't use before.
- Signed with a new release key. To update from an older version, save a backup and reinstall (see [Install](#install)).

**v2.0.0**
- New: quick add, search and filters, recurring transactions, category budgets, custom categories, accounts and transfers, saving goals, splitting costs, reports, app lock, and a home-screen widget.
- New: Sinhala and Tamil, and a choice of light or dark theme.
- New design, rebuilt with Jetpack Compose and Material 3, with a six-month chart on Analysis.
- New logo and app icon, and a welcome page the first time you open the app.
- Backups now hold everything in the app, and can be merged with your data instead of replacing it.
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
