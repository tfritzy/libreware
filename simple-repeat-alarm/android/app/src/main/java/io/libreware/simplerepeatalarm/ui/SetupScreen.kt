package io.libreware.simplerepeatalarm.ui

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
                if (firstRun) "Let's make sure your alarms ring" else "Setup",
                style = MaterialTheme.typography.headlineMedium,
            )
            Text(
                "Android needs your permission for a few things so alarms go off on time, even when your phone is locked or asleep.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(8.dp))

            Step(
                title = "Notifications",
                body = "Shows the ringing alarm with Snooze and Dismiss.",
                done = status.notifications,
                action = "Allow",
                onAction = ::requestNotifications,
            )
            if (status.notifications && !status.alarmChannel) {
                Step(
                    title = "Alarm notifications",
                    body = "The \"Ringing alarms\" category is turned off. Turn it back on.",
                    done = false,
                    action = "Open",
                    onAction = { Permissions.openAlarmChannelSettings(context) },
                )
            }
            if (Permissions.fullScreenApplies) {
                Step(
                    title = "Show on lock screen",
                    body = "When your phone is locked, alarms fill the screen. While you're using it, they appear as a banner." +
                        if (status.fullScreen) "" else " Turn on the switch on the next screen.",
                    done = status.fullScreen,
                    action = "Open",
                    onAction = { Permissions.openFullScreenSettings(context) },
                )
            }
            if (Permissions.exactApplies && !status.exactAlarms) {
                Step(
                    title = "Alarms & reminders",
                    body = "Lets alarms ring at the exact minute. Turn on the switch on the next screen.",
                    done = false,
                    action = "Open",
                    onAction = { Permissions.openExactAlarmSettings(context) },
                )
            }
            Step(
                title = "Run in background (recommended)",
                body = "Some phones pause apps to save battery, which can silence alarms. Tap Allow, then Allow again on the prompt.",
                done = status.batteryUnrestricted,
                action = "Allow",
                onAction = { Permissions.requestBatteryExemption(context) },
                optional = true,
            )
            if (status.alarmVolumeMuted) {
                Step(
                    title = "Alarm volume",
                    body = "Your alarm volume is set to zero.",
                    done = false,
                    action = "Turn up",
                    onAction = { Permissions.raiseAlarmVolume(context); onRefresh() },
                    optional = true,
                )
            }
            Text(
                "Simple Repeat Alarm collects no data and never uses the internet. Privacy policy",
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
                    status.requiredOk -> if (firstRun) "Get started" else "Done"
                    else -> "Skip for now"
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
