package io.libreware.simplerepeatalarm

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import io.libreware.simplerepeatalarm.alarm.AlarmScheduler
import io.libreware.simplerepeatalarm.alarm.RingService
import io.libreware.simplerepeatalarm.data.Alarm
import io.libreware.simplerepeatalarm.data.AlarmStore
import io.libreware.simplerepeatalarm.ui.AlarmActions
import io.libreware.simplerepeatalarm.ui.AlarmListScreen
import io.libreware.simplerepeatalarm.ui.AppTheme
import io.libreware.simplerepeatalarm.ui.EditAlarmScreen
import io.libreware.simplerepeatalarm.ui.SetupScreen
import kotlinx.coroutines.launch
import java.util.UUID

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        // Idempotent: re-arms everything in case the app was force-stopped or restored from backup.
        AlarmScheduler.scheduleAll(this)
        setContent { AppTheme { AppRoot() } }
    }

    override fun onResume() {
        super.onResume()
        if (RingService.ringing.value == null) ReviewPrompt.maybeAsk(this)
    }
}

private enum class Screen { List, Edit, Setup }

@Composable
private fun AppRoot() {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("app", Context.MODE_PRIVATE) }
    val alarms by AlarmStore.alarms.collectAsState()

    // If an alarm rings while the app is open, show the ring screen right away instead of
    // relying on the heads-up notification.
    val ringing by io.libreware.simplerepeatalarm.alarm.RingService.ringing.collectAsState()
    androidx.compose.runtime.LaunchedEffect(ringing?.alarmId) {
        if (ringing != null) {
            context.startActivity(
                android.content.Intent(context, RingActivity::class.java)
                    .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        }
    }
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }

    var statusTick by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { statusTick++ }
    val status = remember(statusTick) { Permissions.status(context) }

    val onboarded = prefs.getBoolean("onboarded", false)
    var screen by rememberSaveable {
        mutableStateOf(if (!onboarded && !Permissions.status(context).requiredOk) Screen.Setup else Screen.List)
    }
    var firstRun by rememberSaveable { mutableStateOf(!onboarded) }
    var editingId by rememberSaveable { mutableStateOf<String?>(null) }
    var isNew by rememberSaveable { mutableStateOf(false) }

    fun finishSetup() {
        prefs.edit().putBoolean("onboarded", true).apply()
        firstRun = false
        screen = Screen.List
    }
    if (!onboarded && screen == Screen.List) {
        prefs.edit().putBoolean("onboarded", true).apply()
        firstRun = false
    }

    fun showMessage(msg: String?) {
        if (msg == null) return
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            snackbar.showSnackbar(msg)
        }
    }

    BackHandler(enabled = screen != Screen.List) {
        if (screen == Screen.Setup) finishSetup() else screen = Screen.List
    }

    AnimatedContent(
        targetState = screen,
        transitionSpec = { fadeIn() togetherWith fadeOut() },
        label = "screen",
    ) { target ->
        when (target) {
            Screen.List -> AlarmListScreen(
                alarms = alarms,
                status = status,
                snackbar = snackbar,
                onAdd = {
                    editingId = UUID.randomUUID().toString()
                    isNew = true
                    screen = Screen.Edit
                },
                onEdit = {
                    editingId = it.id
                    isNew = false
                    screen = Screen.Edit
                },
                onOpenSetup = { screen = Screen.Setup },
                onRaiseVolume = {
                    Permissions.raiseAlarmVolume(context)
                    statusTick++
                },
            )

            Screen.Edit -> {
                val id = editingId
                val initial = remember(id) {
                    id?.let { AlarmStore.get(context, it) } ?: Alarm(id = id ?: UUID.randomUUID().toString())
                }
                EditAlarmScreen(
                    initial = initial,
                    isNew = isNew,
                    onClose = { screen = Screen.List },
                    onSave = { alarm ->
                        showMessage(AlarmActions.save(context, alarm))
                        screen = Screen.List
                    },
                    onDelete = { alarm ->
                        AlarmActions.delete(context, alarm)
                        screen = Screen.List
                        scope.launch {
                            snackbar.currentSnackbarData?.dismiss()
                            val r = snackbar.showSnackbar(context.getString(R.string.alarm_deleted), actionLabel = context.getString(R.string.undo), duration = SnackbarDuration.Long)
                            if (r == SnackbarResult.ActionPerformed) AlarmActions.restore(context, alarm)
                        }
                    },
                )
            }

            Screen.Setup -> SetupScreen(
                status = status,
                firstRun = firstRun,
                onRefresh = { statusTick++ },
                onDone = ::finishSetup,
            )
        }
    }
}
