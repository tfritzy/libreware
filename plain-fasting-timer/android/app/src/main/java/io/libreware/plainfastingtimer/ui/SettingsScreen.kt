package io.libreware.plainfastingtimer.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Column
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
) {
    val context = LocalContext.current
    var editingPlan by remember { mutableStateOf(false) }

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
            SectionLabel(stringResource(R.string.fasting))
            Group {
                ValueRow(
                    title = stringResource(R.string.default_plan),
                    subtitle = planSubtitle(context, prefs.goalMinutes),
                    value = planTitle(context, prefs.goalMinutes),
                    onClick = { editingPlan = true },
                )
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
