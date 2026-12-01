package io.libreware.simplerepeatalarm.ui

import io.libreware.simplerepeatalarm.R
import androidx.compose.ui.res.stringResource
import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import io.libreware.simplerepeatalarm.Permissions

const val PRIVACY_POLICY_URL = "https://github.com/tfritzy/libreware/blob/master/simple-repeat-alarm/store/privacy-policy.md"

private const val PREFS = "setup"
private const val KEY_ASKED_NOTIFICATIONS = "asked_notifications"

private fun Context.findActivity(): Activity? {
    var c = this
    while (c is ContextWrapper) {
        if (c is Activity) return c
        c = c.baseContext
    }
    return null
}

/**
 * Walks the user through each permission an alarm needs. [status] is refreshed by the caller
 * every time the app resumes, so steps tick off as soon as the user comes back from Settings.
 */
@Composable
fun SetupScreen(
    status: Permissions.Status,
    firstRun: Boolean,
    onRefresh: () -> Unit,
    onDone: () -> Unit,
) {
    val context = LocalContext.current
    val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    val notificationLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { onRefresh() }

    fun requestNotifications() {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            val activity = context.findActivity()
            val asked = prefs.getBoolean(KEY_ASKED_NOTIFICATIONS, false)
            val canAsk = !asked || (activity != null &&
                ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.POST_NOTIFICATIONS))
            if (canAsk) {
                prefs.edit().putBoolean(KEY_ASKED_NOTIFICATIONS, true).apply()
                notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                return
            }
        }
        // Permanently denied, or turned off in system settings.
        Permissions.openNotificationSettings(context)
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp),
    ) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Spacer(Modifier.height(32.dp))
            Text(
                stringResource(if (firstRun) R.string.setup_title_first else R.string.setup_title),
                style = MaterialTheme.typography.headlineMedium,
            )
            Text(
                stringResource(R.string.setup_intro),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(8.dp))

            Step(
                title = stringResource(R.string.step_notifications),
                body = stringResource(R.string.step_notifications_body),
                done = status.notifications,
                action = stringResource(R.string.allow),
                onAction = ::requestNotifications,
            )
            if (status.notifications && !status.alarmChannel) {
                Step(
                    title = stringResource(R.string.step_channel),
                    body = stringResource(R.string.step_channel_body, stringResource(R.string.channel_ringing)),
                    done = false,
                    action = stringResource(R.string.open),
                    onAction = { Permissions.openAlarmChannelSettings(context) },
                )
            }
            if (Permissions.fullScreenApplies) {
                Step(
                    title = stringResource(R.string.step_lock),
                    body = stringResource(R.string.step_lock_body) +
                        if (status.fullScreen) "" else " " + stringResource(R.string.turn_on_switch),
                    done = status.fullScreen,
                    action = stringResource(R.string.open),
                    onAction = { Permissions.openFullScreenSettings(context) },
                )
            }
            if (Permissions.exactApplies && !status.exactAlarms) {
                Step(
                    title = stringResource(R.string.step_exact),
                    body = stringResource(R.string.step_exact_body) + " " + stringResource(R.string.turn_on_switch),
                    done = false,
                    action = stringResource(R.string.open),
                    onAction = { Permissions.openExactAlarmSettings(context) },
                )
            }
            Step(
                title = stringResource(R.string.step_battery),
                body = stringResource(R.string.step_battery_body),
                done = status.batteryUnrestricted,
                action = stringResource(R.string.allow),
                onAction = { Permissions.requestBatteryExemption(context) },
                optional = true,
            )
            if (status.alarmVolumeMuted) {
                Step(
                    title = stringResource(R.string.step_volume),
                    body = stringResource(R.string.step_volume_body),
                    done = false,
                    action = stringResource(R.string.turn_up),
                    onAction = { Permissions.raiseAlarmVolume(context); onRefresh() },
                    optional = true,
                )
            }
            Text(
                stringResource(R.string.privacy_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .padding(top = 8.dp)
                    .clickable {
                        runCatching {
                            context.startActivity(
                                android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(PRIVACY_POLICY_URL))
                                    .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK),
                            )
                        }
                    }
                    .padding(vertical = 8.dp),
            )
            Spacer(Modifier.height(16.dp))
        }

        Button(
            onClick = onDone,
            modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp).height(56.dp),
            shape = RoundedCornerShape(18.dp),
        ) {
            Text(
                when {
                    status.requiredOk -> stringResource(if (firstRun) R.string.get_started else R.string.done)
                    else -> stringResource(R.string.skip_for_now)
                },
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@Composable
private fun Step(
    title: String,
    body: String,
    done: Boolean,
    action: String,
    onAction: () -> Unit,
    optional: Boolean = false,
) {
    Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(
                        when {
                            done -> MaterialTheme.colorScheme.primary
                            else -> MaterialTheme.colorScheme.surfaceContainerHighest
                        },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                if (done) {
                    Icon(Icons.Filled.Check, null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(18.dp))
                }
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (!done) {
                Spacer(Modifier.width(12.dp))
                if (optional) {
                    FilledTonalButton(onClick = onAction) { Text(action) }
                } else {
                    Button(onClick = onAction) { Text(action) }
                }
            }
        }
    }
}
