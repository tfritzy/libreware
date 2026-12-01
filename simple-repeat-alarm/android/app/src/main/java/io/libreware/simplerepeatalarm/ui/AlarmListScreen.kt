package io.libreware.simplerepeatalarm.ui

import io.libreware.simplerepeatalarm.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.libreware.simplerepeatalarm.Permissions
import io.libreware.simplerepeatalarm.data.Alarm
import io.libreware.simplerepeatalarm.data.nextTrigger
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.Instant
import java.time.ZonedDateTime

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlarmListScreen(
    alarms: List<Alarm>,
    status: Permissions.Status,
    snackbar: SnackbarHostState,
    onAdd: () -> Unit,
    onEdit: (Alarm) -> Unit,
    onOpenSetup: () -> Unit,
    onRaiseVolume: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val now by produceState(ZonedDateTime.now()) {
        while (true) {
            delay(15_000)
            value = ZonedDateTime.now()
        }
    }
    val scroll = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(rememberTopAppBarState())
    val next = alarms.mapNotNull { it.nextTrigger(now)?.first }.minOrNull()

    Scaffold(
        modifier = Modifier.nestedScroll(scroll.nestedScrollConnection),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.alarms), style = MaterialTheme.typography.headlineMedium) },
                actions = {
                    IconButton(onClick = onOpenSetup) {
                        Icon(Icons.Outlined.Settings, contentDescription = stringResource(R.string.permissions_and_setup))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    scrolledContainerColor = MaterialTheme.colorScheme.background,
                ),
                scrollBehavior = scroll,
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = onAdd,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                shape = RoundedCornerShape(20.dp),
            ) { Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.add_alarm)) }
        },
        snackbarHost = { SnackbarHost(snackbar) },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        if (alarms.isEmpty()) {
            Column(
                Modifier.fillMaxSize().padding(padding).padding(32.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (!status.requiredOk) {
                    Banner(stringResource(R.string.banner_setup_unfinished), stringResource(R.string.fix), onOpenSetup)
                    Spacer(Modifier.height(32.dp))
                }
                Text(stringResource(R.string.no_alarms), style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(8.dp))
                Text(
                    stringResource(R.string.empty_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(20.dp))
                TextButton(onClick = onAdd) { Text(stringResource(R.string.add_alarm), fontWeight = FontWeight.SemiBold) }
            }
            return@Scaffold
        }

        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item(key = "header") {
                Column(Modifier.padding(horizontal = 4.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        if (next != null) stringResource(R.string.next_alarm_in, shortDuration(context, Duration.between(now, next))) else stringResource(R.string.all_off),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (!status.requiredOk) {
                        Banner(stringResource(R.string.banner_unreliable), stringResource(R.string.fix), onOpenSetup)
                    } else if (status.alarmVolumeMuted) {
                        Banner(stringResource(R.string.banner_volume_off), stringResource(R.string.turn_up), onRaiseVolume)
                    }
                    Spacer(Modifier.height(2.dp))
                }
            }
            items(alarms, key = { it.id }) { alarm ->
                AlarmCard(
                    alarm = alarm,
                    now = now,
                    onClick = { onEdit(alarm) },
                    onToggle = { on ->
                        val msg = AlarmActions.setEnabled(context, alarm, on)
                        if (msg != null) scope.launch {
                            snackbar.currentSnackbarData?.dismiss()
                            snackbar.showSnackbar(msg)
                        }
                    },
                    onCancelSnooze = { AlarmActions.cancelSnooze(context, alarm) },
                    modifier = Modifier.animateItem(),
                )
            }
        }
    }
}

@Composable
private fun AlarmCard(
    alarm: Alarm,
    now: ZonedDateTime,
    onClick: () -> Unit,
    onToggle: (Boolean) -> Unit,
    onCancelSnooze: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val (time, period) = timeParts(context, alarm.hour, alarm.minute)
    val active = alarm.enabled
    val primaryText = if (active) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
    val snoozedUntil = alarm.snoozedUntil?.takeIf { it > now.toInstant().toEpochMilli() }

    Surface(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Row(Modifier.padding(start = 20.dp, end = 16.dp, top = 16.dp, bottom = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                if (alarm.label.isNotBlank()) {
                    Text(
                        alarm.label,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        color = primaryText,
                        maxLines = 1,
                    )
                }
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(time, style = TimeStyle, color = primaryText, letterSpacing = tightSpacing(time, (-1).sp))
                    if (period != null) {
                        Spacer(Modifier.width(4.dp))
                        Text(
                            period,
                            fontSize = 16.sp,
                            color = primaryText,
                            modifier = Modifier.padding(bottom = 8.dp),
                        )
                    }
                }
                Text(
                    scheduleSummary(context, alarm, now),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (snoozedUntil != null) {
                    val t = Instant.ofEpochMilli(snoozedUntil).atZone(now.zone)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            stringResource(R.string.snoozed_until, formatTime(context, t.hour, t.minute)),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Box(Modifier.weight(1f, fill = false)) {
                            TextButton(onClick = onCancelSnooze) { Text(stringResource(R.string.cancel)) }
                        }
                    }
                }
            }
            Switch(checked = active, onCheckedChange = onToggle)
        }
    }
}
