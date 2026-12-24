package com.sajith.myfinance.ui.screens

import android.content.ActivityNotFoundException
import androidx.activity.compose.ManagedActivityResultLauncher
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.CreateDocument
import androidx.activity.result.contract.ActivityResultContracts.OpenDocument
import androidx.annotation.DrawableRes
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.os.LocaleListCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sajith.myfinance.MyFinanceApp
import com.sajith.myfinance.R
import com.sajith.myfinance.background.DailyCheckWorker
import com.sajith.myfinance.data.AppSettings
import com.sajith.myfinance.data.BackupRepository.ImportMode
import com.sajith.myfinance.data.ThemeChoice
import com.sajith.myfinance.domain.TimeFrame
import com.sajith.myfinance.lock.AppLock
import com.sajith.myfinance.ui.Routes
import com.sajith.myfinance.ui.SettingsViewModel
import com.sajith.myfinance.ui.UiMessage
import com.sajith.myfinance.ui.UpdateViewModel
import com.sajith.myfinance.ui.components.ChoiceDialog
import com.sajith.myfinance.ui.components.LocalMessages
import com.sajith.myfinance.ui.components.Messages
import com.sajith.myfinance.ui.components.Screen
import com.sajith.myfinance.ui.components.SectionTitle
import com.sajith.myfinance.ui.components.ShowMessages
import com.sajith.myfinance.ui.components.SwitchRow
import com.sajith.myfinance.ui.components.TimeDialog
import com.sajith.myfinance.ui.components.openDownloadPage
import com.sajith.myfinance.ui.labelOf
import java.text.DateFormat
import java.util.Calendar
import java.util.Locale

private enum class Choosing { CURRENCY, THEME, LANGUAGE, REMINDER_TIME, IMPORT_MODE, CSV_PERIOD, PDF_PERIOD }

// Each language in its own words, so people can find theirs whatever the app is set to
private val languages = mapOf("" to null, "en" to "English", "si" to "සිංහල", "ta" to "தமிழ்")

/** The rest of the app: more tools, and the settings. */
@Composable
fun MoreScreen(onOpen: (route: String) -> Unit) {
    val viewModel: SettingsViewModel = viewModel(factory = SettingsViewModel.Factory)
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val messages = LocalMessages.current
    var choosing by rememberSaveable { mutableStateOf<Choosing?>(null) }
    ShowMessages(viewModel.messages)

    // Kept while the file picker is open, even if Android closes the app meanwhile
    var importMode by rememberSaveable { mutableStateOf(ImportMode.MERGE) }
    var period by rememberSaveable { mutableStateOf(TimeFrame.THIS_MONTH) }
    val saveBackup = rememberLauncherForActivityResult(CreateDocument("application/json")) { uri ->
        uri?.let { viewModel.exportBackup(it) }
    }
    val saveCsv = rememberLauncherForActivityResult(CreateDocument("text/csv")) { uri ->
        uri?.let { viewModel.exportCsv(it, period) }
    }
    val savePdf = rememberLauncherForActivityResult(CreateDocument("application/pdf")) { uri ->
        uri?.let { viewModel.exportPdf(it, period) }
    }
    val openBackup = rememberLauncherForActivityResult(OpenDocument()) { uri ->
        uri?.let { viewModel.importFrom(it, importMode) }
    }

    Screen(stringResource(R.string.more)) { padding ->
        Column(
            Modifier
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp)
        ) {
            ToolRow(R.drawable.ic_wallet, stringResource(R.string.accounts)) { onOpen(Routes.ACCOUNTS) }
            ToolRow(R.drawable.ic_goal, stringResource(R.string.goals)) { onOpen(Routes.GOALS) }
            ToolRow(R.drawable.ic_repeat, stringResource(R.string.recurring_title)) { onOpen(Routes.RECURRING) }
            ToolRow(R.drawable.ic_category, stringResource(R.string.categories)) { onOpen(Routes.CATEGORIES) }

            SectionTitle(stringResource(R.string.settings))
            SettingRow(stringResource(R.string.currency), settings.currency) { choosing = Choosing.CURRENCY }
            SettingRow(stringResource(R.string.language), languageName(currentLanguage())) {
                choosing = Choosing.LANGUAGE
            }
            SettingRow(stringResource(R.string.theme), themeName(settings.theme)) { choosing = Choosing.THEME }
            AppLockRow(settings, viewModel)
            SwitchRow(
                stringResource(R.string.daily_reminder),
                settings.dailyReminder,
                stringResource(R.string.daily_reminder_about)
            ) { isOn -> viewModel.change { it.copy(dailyReminder = isOn) } }
            SettingRow(stringResource(R.string.reminder_time), formatTime(settings.reminderMinutes)) {
                choosing = Choosing.REMINDER_TIME
            }

            SectionTitle(stringResource(R.string.backup_title))
            SettingRow(stringResource(R.string.export_backup), stringResource(R.string.export_backup_text)) {
                saveBackup.open("finance_backup.json", messages)
            }
            SettingRow(stringResource(R.string.import_backup), stringResource(R.string.import_backup_text)) {
                choosing = Choosing.IMPORT_MODE
            }

            SectionTitle(stringResource(R.string.reports))
            SettingRow(stringResource(R.string.export_csv), stringResource(R.string.export_csv_text)) {
                choosing = Choosing.CSV_PERIOD
            }
            SettingRow(stringResource(R.string.export_pdf), stringResource(R.string.export_pdf_text)) {
                choosing = Choosing.PDF_PERIOD
            }

            SectionTitle(stringResource(R.string.updates))
            UpdateRow()
            SwitchRow(
                stringResource(R.string.update_auto),
                settings.checkForUpdates,
                stringResource(R.string.update_auto_text)
            ) { isOn -> viewModel.change { it.copy(checkForUpdates = isOn) } }
        }
    }

    val app = LocalContext.current.applicationContext as MyFinanceApp
    val close = { choosing = null }
    when (choosing) {
        null -> {}
        Choosing.CURRENCY -> ChoiceDialog(
            stringResource(R.string.currency), AppSettings.SUPPORTED_CURRENCIES, settings.currency, { it }, close
        ) { currency -> viewModel.change { it.copy(currency = currency) } }
        Choosing.THEME -> ChoiceDialog(
            stringResource(R.string.theme), ThemeChoice.entries, settings.theme, { themeName(it) }, close
        ) { theme ->
            viewModel.change { it.copy(theme = theme) }
            MyFinanceApp.applyTheme(theme)
        }
        Choosing.LANGUAGE -> ChoiceDialog(
            stringResource(R.string.language), languages.keys.toList(), currentLanguage(), { languageName(it) }, close
        ) { language ->
            viewModel.change { it.copy(language = language) }
            AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(language))
        }
        Choosing.REMINDER_TIME -> TimeDialog(settings.reminderMinutes, close) { minutes ->
            viewModel.change { it.copy(reminderMinutes = minutes) }
            DailyCheckWorker.reschedule(app)
        }
        Choosing.IMPORT_MODE -> ImportDialog(close) { mode ->
            importMode = mode
            // Some phones don't label .json files as JSON, so accept similar types too
            openBackup.open(arrayOf("application/json", "application/octet-stream", "text/plain"), messages)
        }
        Choosing.CSV_PERIOD -> PeriodDialog(stringResource(R.string.export_csv), period, close) {
            period = it
            saveCsv.open("transactions.csv", messages)
        }
        Choosing.PDF_PERIOD -> PeriodDialog(stringResource(R.string.export_pdf), period, close) {
            period = it
            savePdf.open("finance_report.pdf", messages)
        }
    }
}

private fun <I> ManagedActivityResultLauncher<I, *>.open(input: I, messages: Messages) = try {
    launch(input)
} catch (e: ActivityNotFoundException) {
    messages.show(UiMessage(R.string.no_file_picker))
}

@Composable
private fun AppLockRow(settings: AppSettings, viewModel: SettingsViewModel) {
    val activity = LocalContext.current as FragmentActivity
    val messages = LocalMessages.current
    SwitchRow(stringResource(R.string.app_lock), settings.appLock, stringResource(R.string.app_lock_text)) { isOn ->
        if (AppLock.isAvailable(activity)) {
            // Asked for turning it off too, so someone else holding the phone can't
            AppLock.authenticate(activity) { viewModel.change { it.copy(appLock = isOn) } }
        } else if (isOn) {
            messages.show(UiMessage(R.string.app_lock_unavailable))
        } else {
            viewModel.change { it.copy(appLock = false) }
        }
    }
}

/** Checks for a newer version, or downloads the one that was found. */
@Composable
private fun UpdateRow() {
    val viewModel: UpdateViewModel = viewModel(factory = UpdateViewModel.Factory)
    val available by viewModel.available.collectAsStateWithLifecycle()
    val isChecking by viewModel.isChecking.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val messages = LocalMessages.current
    ShowMessages(viewModel.messages)

    val newVersion = available
    val installed = stringResource(R.string.update_current, viewModel.currentVersion)
    if (newVersion != null) {
        SettingRow(stringResource(R.string.update_download_version, newVersion), installed) {
            openDownloadPage(context, messages)
        }
    } else {
        SettingRow(
            stringResource(R.string.update_check),
            if (isChecking) stringResource(R.string.update_checking) else installed,
            viewModel::check
        )
    }
}

/** The language the app is set to, or empty when it follows the phone. */
private fun currentLanguage(): String =
    AppCompatDelegate.getApplicationLocales()[0]?.language?.takeIf { it in languages }.orEmpty()

@Composable
private fun languageName(code: String) = languages[code] ?: stringResource(R.string.follow_phone)

@Composable
private fun themeName(theme: ThemeChoice) = stringResource(
    when (theme) {
        ThemeChoice.SYSTEM -> R.string.follow_phone
        ThemeChoice.LIGHT -> R.string.theme_light
        ThemeChoice.DARK -> R.string.theme_dark
    }
)

private fun formatTime(minutesOfDay: Int): String {
    val time = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, minutesOfDay / 60)
        set(Calendar.MINUTE, minutesOfDay % 60)
    }
    return DateFormat.getTimeInstance(DateFormat.SHORT, Locale.getDefault()).format(time.time)
}

@Composable
private fun ToolRow(@DrawableRes icon: Int, text: String, onClick: () -> Unit) = Row(
    Modifier
        .fillMaxWidth()
        .clickable(onClick = onClick)
        .heightIn(min = 56.dp),
    Arrangement.spacedBy(16.dp),
    Alignment.CenterVertically
) {
    Icon(painterResource(icon), null, tint = MaterialTheme.colorScheme.primary)
    Text(text)
}

@Composable
private fun SettingRow(title: String, value: String, onClick: () -> Unit) = Column(
    Modifier
        .fillMaxWidth()
        .clickable(onClick = onClick)
        .heightIn(min = 56.dp)
        .padding(vertical = 8.dp),
    Arrangement.Center
) {
    Text(title)
    Text(
        value, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall
    )
}

@Composable
private fun PeriodDialog(title: String, period: TimeFrame, onDismiss: () -> Unit, onChoose: (TimeFrame) -> Unit) =
    ChoiceDialog(title, TimeFrame.entries, period, { stringResource(labelOf(it)) }, onDismiss, onChoose)

@Composable
private fun ImportDialog(onDismiss: () -> Unit, onChoose: (ImportMode) -> Unit) = AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(stringResource(R.string.import_backup)) },
    text = { Text(stringResource(R.string.import_question)) },
    confirmButton = {
        TextButton({ onDismiss(); onChoose(ImportMode.MERGE) }) { Text(stringResource(R.string.import_merge)) }
    },
    dismissButton = {
        Row {
            TextButton(onDismiss) { Text(stringResource(R.string.cancel)) }
            TextButton({ onDismiss(); onChoose(ImportMode.REPLACE) }) {
                Text(stringResource(R.string.import_replace), color = MaterialTheme.colorScheme.error)
            }
        }
    }
)
