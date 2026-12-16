package io.libreware.plainfastingtimer

import android.Manifest
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.Settings as SystemSettings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import io.libreware.plainfastingtimer.data.Csv
import io.libreware.plainfastingtimer.data.Fast
import io.libreware.plainfastingtimer.data.FastHistory
import io.libreware.plainfastingtimer.data.FastStore
import io.libreware.plainfastingtimer.data.Settings
import io.libreware.plainfastingtimer.data.WeightCsv
import io.libreware.plainfastingtimer.data.WeightEntry
import io.libreware.plainfastingtimer.data.WeightStore
import io.libreware.plainfastingtimer.notify.Notifier
import io.libreware.plainfastingtimer.ui.AppTheme
import io.libreware.plainfastingtimer.ui.EditFastScreen
import io.libreware.plainfastingtimer.ui.HistoryScreen
import io.libreware.plainfastingtimer.ui.SettingsScreen
import io.libreware.plainfastingtimer.ui.TimerScreen
import io.libreware.plainfastingtimer.ui.WeightDialog
import io.libreware.plainfastingtimer.ui.WeightScreen
import io.libreware.plainfastingtimer.ui.duration
import io.libreware.plainfastingtimer.ui.errorText
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.ZoneId
import java.util.UUID

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        Notifier.sync(this)
        setContent { AppTheme { AppRoot() } }
    }

    override fun onResume() {
        super.onResume()
        ReviewPrompt.maybeAsk(this)
    }
}

private enum class Screen { Main, Edit, Settings }
private enum class Tab { Timer, History, Weight }

private const val APP_PREFS = "app"
private const val ASKED_NOTIFICATIONS = "asked_notifications"
private const val NEW_WEIGHT = "new"
private val CSV_TYPES = arrayOf("text/csv", "text/comma-separated-values", "text/plain", "application/octet-stream")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AppRoot() {
    val context = LocalContext.current
    val activity = LocalActivity.current
    val appPrefs = remember { context.getSharedPreferences(APP_PREFS, Context.MODE_PRIVATE) }
    val fasts by FastStore.fasts.collectAsState()
    val prefs by Settings.prefs.collectAsState()
    val weights by WeightStore.entries.collectAsState()
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }

    var screen by rememberSaveable { mutableStateOf(Screen.Main) }
    var tab by rememberSaveable { mutableStateOf(Tab.Timer) }
    var editingId by rememberSaveable { mutableStateOf<String?>(null) }
    var newFast by rememberSaveable { mutableStateOf<LongArray?>(null) }
    var weightDialog by rememberSaveable { mutableStateOf<String?>(null) }

    val now by produceState(System.currentTimeMillis()) {
        while (true) {
            value = System.currentTimeMillis()
            delay(1000 - value % 1000)
        }
    }

    var statusTick by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        statusTick++
        Notifier.sync(context)
    }
    val canNotify = remember(statusTick) { Notifier.canPost(context) }
    val askedNotifications = remember(statusTick) { appPrefs.getBoolean(ASKED_NOTIFICATIONS, false) }

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        statusTick++
        Notifier.sync(context)
    }

    fun requestNotifications() {
        if (Build.VERSION.SDK_INT < 33) return
        appPrefs.edit().putBoolean(ASKED_NOTIFICATIONS, true).apply()
        permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    fun enableNotifications() {
        val canAsk = Build.VERSION.SDK_INT >= 33 && activity != null &&
            (!askedNotifications || activity.shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS))
        if (canAsk && !canNotify) {
            requestNotifications()
        } else {
            val intent = Intent(SystemSettings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(SystemSettings.EXTRA_APP_PACKAGE, context.packageName)
            runCatching { context.startActivity(intent) }
        }
    }

    fun message(text: String, action: String? = null, onAction: () -> Unit = {}) {
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            val result = snackbar.showSnackbar(
                text,
                actionLabel = action,
                duration = if (action != null) SnackbarDuration.Long else SnackbarDuration.Short,
            )
            if (result == SnackbarResult.ActionPerformed) onAction()
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val ok = runCatching {
            context.contentResolver.openOutputStream(uri, "wt")!!.use {
                it.write(Csv.export(FastStore.all(context), ZoneId.systemDefault()).toByteArray())
            }
        }.isSuccess
        message(context.getString(if (ok) R.string.exported else R.string.export_failed))
    }

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val text = runCatching {
            context.contentResolver.openInputStream(uri)!!.use { it.readBytes().decodeToString() }
        }.getOrNull()
        val rows = text?.let { Csv.parse(it) }
        if (rows == null) {
            message(context.getString(R.string.import_failed))
            return@rememberLauncherForActivityResult
        }
        val merged = Csv.merge(FastStore.all(context), rows, System.currentTimeMillis()) { UUID.randomUUID().toString() }
        FastStore.replaceAll(context, merged.fasts)
        Notifier.sync(context)
        val added = context.resources.getQuantityString(R.plurals.imported, merged.added, merged.added)
        val summary = if (merged.skipped > 0) {
            context.getString(R.string.imported_with_skipped, added, context.resources.getQuantityString(R.plurals.skipped, merged.skipped, merged.skipped))
        } else added
        message(summary)
    }

    val exportWeightLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val ok = runCatching {
            context.contentResolver.openOutputStream(uri, "wt")!!.use {
                it.write(WeightCsv.export(WeightStore.all(context), ZoneId.systemDefault()).toByteArray())
            }
        }.isSuccess
        message(context.getString(if (ok) R.string.weight_exported else R.string.export_failed))
    }

    val importWeightLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val text = runCatching {
            context.contentResolver.openInputStream(uri)!!.use { it.readBytes().decodeToString() }
        }.getOrNull()
        val rows = text?.let { WeightCsv.parse(it) }
        if (rows == null) {
            message(context.getString(R.string.import_weight_failed))
            return@rememberLauncherForActivityResult
        }
        val merged = WeightCsv.merge(WeightStore.all(context), rows, System.currentTimeMillis()) { UUID.randomUUID().toString() }
        WeightStore.replaceAll(context, merged.entries)
        val added = context.resources.getQuantityString(R.plurals.imported_entries, merged.added, merged.added)
        val summary = if (merged.skipped > 0) {
            context.getString(
                R.string.imported_with_skipped,
                added,
                context.resources.getQuantityString(R.plurals.skipped_entries, merged.skipped, merged.skipped),
            )
        } else added
        message(summary)
    }

    fun openFast(fast: Fast) {
        editingId = fast.id
        newFast = null
        screen = Screen.Edit
    }

    fun addFast() {
        val end = (System.currentTimeMillis() / (5 * Fast.MINUTE)) * (5 * Fast.MINUTE)
        newFast = longArrayOf(end - prefs.goalMinutes * Fast.MINUTE, end, prefs.goalMinutes.toLong())
        editingId = null
        screen = Screen.Edit
    }

    BackHandler(enabled = screen != Screen.Main || tab != Tab.Timer) {
        if (screen != Screen.Main) screen = Screen.Main else tab = Tab.Timer
    }

    AnimatedContent(
        targetState = screen,
        transitionSpec = { fadeIn() togetherWith fadeOut() },
        label = "screen",
    ) { target ->
        when (target) {
            Screen.Main -> Scaffold(
                topBar = {
                    TopAppBar(
                        title = {
                            Text(
                                stringResource(
                                    when (tab) {
                                        Tab.Timer -> R.string.app_name
                                        Tab.History -> R.string.tab_history
                                        Tab.Weight -> R.string.tab_weight
                                    },
                                ),
                                style = MaterialTheme.typography.headlineSmall,
                            )
                        },
                        actions = {
                            IconButton(onClick = { screen = Screen.Settings }) {
                                Icon(Icons.Outlined.Settings, contentDescription = stringResource(R.string.settings))
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                    )
                },
                bottomBar = {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
                        NavigationBarItem(
                            selected = tab == Tab.Timer,
                            onClick = { tab = Tab.Timer },
                            icon = { Icon(painterResource(R.drawable.ic_timer), contentDescription = null) },
                            label = { Text(stringResource(R.string.tab_timer)) },
                        )
                        NavigationBarItem(
                            selected = tab == Tab.History,
                            onClick = { tab = Tab.History },
                            icon = { Icon(painterResource(R.drawable.ic_history), contentDescription = null) },
                            label = { Text(stringResource(R.string.tab_history)) },
                        )
                        NavigationBarItem(
                            selected = tab == Tab.Weight,
                            onClick = { tab = Tab.Weight },
                            icon = { Icon(painterResource(R.drawable.ic_weight), contentDescription = null) },
                            label = { Text(stringResource(R.string.tab_weight)) },
                        )
                    }
                },
                snackbarHost = { SnackbarHost(snackbar) },
                containerColor = MaterialTheme.colorScheme.background,
            ) { padding ->
                val active = FastHistory.active(fasts)
                when (tab) {
                    Tab.Timer -> TimerScreen(
                        active = active,
                        lastFast = FastHistory.completed(fasts).firstOrNull(),
                        defaultGoalMinutes = prefs.goalMinutes,
                        now = now,
                        showNotificationBanner = prefs.notifyGoal && !canNotify &&
                            (askedNotifications || Build.VERSION.SDK_INT < 33),
                        contentPadding = padding,
                        onStart = {
                            FastActions.start(context)
                            if (!canNotify && !askedNotifications) requestNotifications()
                        },
                        onEnd = {
                            val ended = FastActions.end(context)
                            if (ended != null) {
                                message(
                                    context.getString(R.string.fast_saved, duration(context, ended.duration(0))),
                                    context.getString(R.string.undo),
                                ) { FastActions.resume(context, ended) }
                            }
                        },
                        onChangeStart = { millis ->
                            active?.let { FastActions.save(context, it.copy(start = millis)) }
                        },
                        onChangeGoal = { minutes ->
                            active?.let { FastActions.save(context, it.copy(goalMinutes = minutes)) }
                        },
                        onChangeNote = { note ->
                            active?.let { FastActions.save(context, it.copy(note = note)) }
                        },
                        onChangeDefaultGoal = { minutes -> Settings.update(context) { it.copy(goalMinutes = minutes) } },
                        onOpenFast = ::openFast,
                        onEnableNotifications = ::enableNotifications,
                        onError = { error -> message(errorText(context, error)) },
                    )
                    Tab.History -> HistoryScreen(
                        fasts = fasts,
                        now = now,
                        contentPadding = padding,
                        onOpen = ::openFast,
                        onAdd = ::addFast,
                    )
                    Tab.Weight -> WeightScreen(
                        entries = weights,
                        unit = prefs.weightUnit,
                        now = now,
                        contentPadding = padding,
                        onLog = { weightDialog = NEW_WEIGHT },
                        onOpen = { weightDialog = it.id },
                    )
                }
                weightDialog?.let { id ->
                    val existing = weights.firstOrNull { it.id == id }
                    if (id != NEW_WEIGHT && existing == null) {
                        LaunchedEffect(id) { weightDialog = null }
                    } else {
                        WeightDialog(
                            initial = existing,
                            unit = prefs.weightUnit,
                            now = now,
                            onDismiss = { weightDialog = null },
                            onSave = { time, kg ->
                                WeightStore.upsert(context, WeightEntry(existing?.id ?: UUID.randomUUID().toString(), time, kg))
                                weightDialog = null
                            },
                            onDelete = existing?.let { entry ->
                                {
                                    WeightStore.delete(context, entry.id)
                                    weightDialog = null
                                    message(context.getString(R.string.weight_deleted), context.getString(R.string.undo)) {
                                        WeightStore.upsert(context, entry)
                                    }
                                }
                            },
                        )
                    }
                }
            }

            Screen.Edit -> {
                val draft = remember(editingId, newFast) {
                    editingId?.let { FastStore.get(context, it) }
                        ?: newFast?.let { Fast(UUID.randomUUID().toString(), it[0], it[1], it[2].toInt()) }
                }
                if (draft == null) {
                    LaunchedEffect(Unit) { screen = Screen.Main }
                } else {
                    EditFastScreen(
                        initial = draft,
                        isNew = editingId == null,
                        now = now,
                        onClose = { screen = Screen.Main },
                        onSave = { fast ->
                            val error = FastActions.save(context, fast)
                            if (error == null) screen = Screen.Main
                            error
                        },
                        onDelete = { fast ->
                            FastActions.delete(context, fast)
                            screen = Screen.Main
                            message(context.getString(R.string.fast_deleted), context.getString(R.string.undo)) {
                                FastActions.restore(context, fast)
                            }
                        },
                    )
                }
            }

            Screen.Settings -> SettingsScreen(
                prefs = prefs,
                snackbar = snackbar,
                onClose = { screen = Screen.Main },
                onChange = { transform ->
                    Settings.update(context, transform)
                    Notifier.sync(context)
                },
                onExport = { exportLauncher.launch("fasting-history.csv") },
                onImport = { importLauncher.launch(CSV_TYPES) },
                onExportWeight = { exportWeightLauncher.launch("weight-log.csv") },
                onImportWeight = { importWeightLauncher.launch(CSV_TYPES) },
                onReminderOn = { if (!canNotify) enableNotifications() },
            )
        }
    }
}
