package io.libreware.plainfastingtimer.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.RadioButton
import androidx.compose.material3.TextButton
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.Role
import io.libreware.plainfastingtimer.data.WeightUnit
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.libreware.plainfastingtimer.BuildConfig
import io.libreware.plainfastingtimer.R
import io.libreware.plainfastingtimer.data.Prefs

const val SOURCE_URL = "https://github.com/tfritzy/libreware/tree/master/plain-fasting-timer"
const val PRIVACY_URL = "https://github.com/tfritzy/libreware/blob/master/plain-fasting-timer/store/privacy-policy.md"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    prefs: Prefs,
    snackbar: SnackbarHostState,
    onClose: () -> Unit,
    onChange: ((Prefs) -> Prefs) -> Unit,
    onExport: () -> Unit,
    onImport: () -> Unit,
    onExportWeight: () -> Unit,
    onImportWeight: () -> Unit,
    onReminderOn: () -> Unit,
) {
    val context = LocalContext.current
    var editingPlan by remember { mutableStateOf(false) }
    var editingTime by remember { mutableStateOf(false) }
    var editingDays by remember { mutableStateOf(false) }
    var editingUnit by remember { mutableStateOf(false) }

    fun open(url: String) {
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings)) },
                navigationIcon = {
                    IconButton(onClick = onClose) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
        ) {
            SectionLabel(stringResource(R.string.fasting_section))
            Group {
                ValueRow(
                    title = stringResource(R.string.default_plan),
                    subtitle = planSubtitle(context, prefs.goalMinutes),
                    value = planTitle(context, prefs.goalMinutes),
                    onClick = { editingPlan = true },
                )
            }

            Spacer(Modifier.height(12.dp))
            SectionLabel(stringResource(R.string.reminder))
            Group {
                SwitchRow(
                    title = stringResource(R.string.remind_start),
                    subtitle = stringResource(R.string.remind_start_sub),
                    checked = prefs.reminderOn,
                    onChange = { on ->
                        onChange { it.copy(reminderOn = on) }
                        if (on) onReminderOn()
                    },
                )
                if (prefs.reminderOn) {
                    GroupDivider()
                    ValueRow(stringResource(R.string.remind_time), formatMinuteOfDay(context, prefs.reminderMinute), { editingTime = true })
                    GroupDivider()
                    ValueRow(stringResource(R.string.remind_days), daysSummary(context, prefs.reminderDays), { editingDays = true })
                }
            }

            Spacer(Modifier.height(12.dp))
            SectionLabel(stringResource(R.string.notifications))
            Group {
                SwitchRow(
                    title = stringResource(R.string.notify_goal),
                    checked = prefs.notifyGoal,
                    onChange = { on -> onChange { it.copy(notifyGoal = on) } },
                )
                GroupDivider()
                SwitchRow(
                    title = stringResource(R.string.show_ongoing),
                    subtitle = stringResource(R.string.show_ongoing_sub),
                    checked = prefs.showOngoing,
                    onChange = { on -> onChange { it.copy(showOngoing = on) } },
                )
            }

            Spacer(Modifier.height(12.dp))
            SectionLabel(stringResource(R.string.tab_weight))
            Group {
                ValueRow(stringResource(R.string.weight_unit), unitName(prefs.weightUnit), { editingUnit = true })
            }

            Spacer(Modifier.height(12.dp))
            SectionLabel(stringResource(R.string.your_data))
            Group {
                ValueRow(
                    title = stringResource(R.string.export_history),
                    subtitle = stringResource(R.string.export_history_sub),
                    value = "",
                    onClick = onExport,
                )
                GroupDivider()
                ValueRow(
                    title = stringResource(R.string.import_history),
                    subtitle = stringResource(R.string.import_history_sub),
                    value = "",
                    onClick = onImport,
                )
                GroupDivider()
                ValueRow(
                    title = stringResource(R.string.export_weight),
                    subtitle = stringResource(R.string.export_weight_sub),
                    value = "",
                    onClick = onExportWeight,
                )
                GroupDivider()
                ValueRow(
                    title = stringResource(R.string.import_weight),
                    subtitle = stringResource(R.string.import_weight_sub),
                    value = "",
                    onClick = onImportWeight,
                )
            }

            Spacer(Modifier.height(12.dp))
            SectionLabel(stringResource(R.string.about))
            Group {
                Text(
                    stringResource(R.string.about_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
                )
                GroupDivider()
                ValueRow(stringResource(R.string.source_code), "GitHub", { open(SOURCE_URL) })
                GroupDivider()
                ValueRow(stringResource(R.string.privacy_policy), "", { open(PRIVACY_URL) })
                GroupDivider()
                ValueRow(stringResource(R.string.version), BuildConfig.VERSION_NAME, null)
            }
            Spacer(Modifier.height(32.dp))
        }
    }

    if (editingTime) {
        TimeDialog(stringResource(R.string.remind_time), prefs.reminderMinute, { editingTime = false }) { minute ->
            onChange { it.copy(reminderMinute = minute) }
            editingTime = false
        }
    }
    if (editingDays) {
        DaysDialog(stringResource(R.string.remind_days), prefs.reminderDays, { editingDays = false }) { days ->
            onChange { it.copy(reminderDays = days) }
            editingDays = false
        }
    }
    if (editingUnit) {
        AlertDialog(
            onDismissRequest = { editingUnit = false },
            title = { Text(stringResource(R.string.weight_unit)) },
            text = {
                Column {
                    WeightUnit.entries.forEach { unit ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .selectable(selected = prefs.weightUnit == unit, role = Role.RadioButton) {
                                    onChange { it.copy(weightUnit = unit) }
                                    editingUnit = false
                                }
                                .heightIn(min = 48.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(selected = prefs.weightUnit == unit, onClick = null)
                            Spacer(Modifier.width(16.dp))
                            Text(unitName(unit), style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { editingUnit = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
    if (editingPlan) {
        PlanDialog(
            title = stringResource(R.string.default_plan),
            goalMinutes = prefs.goalMinutes,
            onDismiss = { editingPlan = false },
            onConfirm = { minutes ->
                onChange { it.copy(goalMinutes = minutes) }
                editingPlan = false
            },
        )
    }
}

@Composable
private fun unitName(unit: WeightUnit): String =
    stringResource(if (unit == WeightUnit.Kg) R.string.kilograms else R.string.pounds)
