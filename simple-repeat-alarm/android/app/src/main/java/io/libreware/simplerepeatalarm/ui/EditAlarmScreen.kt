package io.libreware.simplerepeatalarm.ui

import android.app.Activity
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.IntentCompat
import io.libreware.simplerepeatalarm.data.Alarm
import io.libreware.simplerepeatalarm.data.nextTrigger
import io.libreware.simplerepeatalarm.data.occurrencesStartingOn
import io.libreware.simplerepeatalarm.data.ringsPerSeries
import java.time.Duration
import java.time.ZonedDateTime

private enum class Picker { None, Start, End, Interval, Snooze, Ring }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditAlarmScreen(
    initial: Alarm,
    isNew: Boolean,
    onClose: () -> Unit,
    onSave: (Alarm) -> Unit,
    onDelete: (Alarm) -> Unit,
) {
    val context = LocalContext.current
    var draft by remember(initial.id) { mutableStateOf(initial) }
    var picker by rememberSaveable { mutableStateOf(if (isNew) Picker.Start else Picker.None) }

    val ringtoneLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val uri = result.data?.let { IntentCompat.getParcelableExtra(it, RingtoneManager.EXTRA_RINGTONE_PICKED_URI, Uri::class.java) }
            draft = draft.copy(
                soundUri = when {
                    uri == null -> ""
                    uri == Settings.System.DEFAULT_ALARM_ALERT_URI -> null
                    else -> uri.toString()
                },
            )
        }
    }

    val soundName = remember(draft.soundUri) {
        when (draft.soundUri) {
            null -> "Default"
            "" -> "Silent"
            else -> runCatching {
                RingtoneManager.getRingtone(context, Uri.parse(draft.soundUri))?.getTitle(context)
            }.getOrNull() ?: "Custom"
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onClose) { Icon(Icons.Filled.Close, contentDescription = "Cancel") }
                },
                title = { Text(if (isNew) "New alarm" else "Edit alarm", style = MaterialTheme.typography.titleLarge) },
                actions = {
                    TextButton(onClick = { onSave(draft.copy(label = draft.label.trim())) }) {
                        Text("Save", fontWeight = FontWeight.SemiBold)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Time
            val (time, period) = timeParts(context, draft.hour, draft.minute)
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp, bottom = 4.dp)
                    .clickable { picker = Picker.Start }
                    .padding(vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(time, fontSize = 72.sp, fontWeight = FontWeight.Light, letterSpacing = (-2).sp)
                    if (period != null) {
                        Spacer(Modifier.width(6.dp))
                        Text(period, fontSize = 22.sp, modifier = Modifier.padding(bottom = 14.dp))
                    }
                }
                val preview = draft.copy(enabled = true, snoozedUntil = null)
                val now = ZonedDateTime.now()
                val nextAt = remember(preview) { preview.nextTrigger(now)?.first }
                // Plain-language description of exactly what this alarm will do.
                Text(
                    describeAlarm(context, draft),
                    style = MaterialTheme.typography.bodyLarge,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                )
                if (nextAt != null) {
                    Text(
                        "Next in ${shortDuration(Duration.between(now, nextAt))}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // Days
            SectionLabel("Days")
            DayToggles(selected = draft.days, onChange = { draft = draft.copy(days = it) })
            Text(
                if (draft.days.isEmpty()) "No days selected: rings once, then turns off." else daysSummary(draft.days),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 4.dp),
            )
            Spacer(Modifier.height(4.dp))

            // Interval
            Group {
                ValueRow(
                    "Ring every",
                    if (draft.intervalEnabled) intervalLabel(draft.intervalMinutes) else "Off",
                    { picker = Picker.Interval },
                )
                AnimatedVisibility(draft.intervalEnabled) {
                    Column {
                        GroupDivider()
                        ValueRow("Until", formatTime(context, draft.endHour, draft.endMinute), { picker = Picker.End })
                        val rings = draft.ringsPerSeries()
                        val last = remember(draft) { lastRingTime(draft) }
                        Text(
                            "$rings ${if (rings == 1) "ring" else "rings"}, " +
                                "${formatTime(context, draft.hour, draft.minute)} to ${formatTime(context, last.first, last.second)}" +
                                if (endsNextDay(draft)) " (next day)" else "",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 14.dp),
                        )
                    }
                }
            }

            // Details
            Group {
                TextField(
                    value = draft.label,
                    onValueChange = { draft = draft.copy(label = it.take(60)) },
                    placeholder = { Text("Label") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent,
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent,
                    ),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                )
                GroupDivider()
                ValueRow("Sound", soundName, {
                    val existing = when (draft.soundUri) {
                        null -> Settings.System.DEFAULT_ALARM_ALERT_URI
                        "" -> null
                        else -> Uri.parse(draft.soundUri)
                    }
                    val intent = Intent(RingtoneManager.ACTION_RINGTONE_PICKER)
                        .putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_ALARM)
                        .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
                        .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, true)
                        .putExtra(RingtoneManager.EXTRA_RINGTONE_DEFAULT_URI, Settings.System.DEFAULT_ALARM_ALERT_URI)
                        .putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, existing)
                        .putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, "Alarm sound")
                    runCatching { ringtoneLauncher.launch(intent) }
                })
                GroupDivider()
                SwitchRow("Vibrate", draft.vibrate, { draft = draft.copy(vibrate = it) })
                GroupDivider()
                SwitchRow("Gradually increase volume", draft.gradualVolume, { draft = draft.copy(gradualVolume = it) })
                GroupDivider()
                ValueRow("Snooze", if (draft.snoozeMinutes == 0) "Off" else "${draft.snoozeMinutes} min", { picker = Picker.Snooze })
                GroupDivider()
                ValueRow("Ring for", Alarm.ringLabel(draft.ringSeconds), { picker = Picker.Ring })
            }

            if (!isNew) {
                TextButton(
                    onClick = { onDelete(initial) },
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                    shape = RoundedCornerShape(16.dp),
                ) {
                    Text("Delete alarm", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Medium)
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    when (picker) {
        Picker.Start -> TimeDialog("Alarm time", draft.hour, draft.minute, { picker = Picker.None }) { h, m ->
            draft = draft.copy(hour = h, minute = m)
            picker = Picker.None
        }
        Picker.End -> TimeDialog("Ring until", draft.endHour, draft.endMinute, { picker = Picker.None }) { h, m ->
            draft = draft.copy(endHour = h, endMinute = m)
            picker = Picker.None
        }
        Picker.Interval -> OptionDialog(
            "Ring every",
            listOf(0) + Alarm.INTERVAL_OPTIONS,
            if (draft.intervalEnabled) draft.intervalMinutes else 0,
            { if (it == 0) "Off (ring once)" else intervalLabel(it) },
            { picker = Picker.None },
        ) {
            draft = if (it == 0) draft.copy(intervalEnabled = false) else draft.copy(intervalEnabled = true, intervalMinutes = it)
            picker = Picker.None
        }
        Picker.Snooze -> OptionDialog(
            "Snooze length", Alarm.SNOOZE_OPTIONS, draft.snoozeMinutes,
            { if (it == 0) "Off" else "$it min" }, { picker = Picker.None },
        ) { draft = draft.copy(snoozeMinutes = it); picker = Picker.None }
        Picker.Ring -> OptionDialog(
            "Ring for", Alarm.RING_OPTIONS, draft.ringSeconds, Alarm::ringLabel, { picker = Picker.None },
        ) { draft = draft.copy(ringSeconds = it); picker = Picker.None }
        Picker.None -> Unit
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 4.dp, top = 4.dp),
    )
}

private fun lastRingTime(alarm: Alarm): Pair<Int, Int> {
    val occ = alarm.occurrencesStartingOn(java.time.LocalDate.of(2001, 1, 1), java.time.ZoneOffset.UTC)
    val t = occ.last().time
    return t.hour to t.minute
}

private fun endsNextDay(alarm: Alarm): Boolean {
    val occ = alarm.occurrencesStartingOn(java.time.LocalDate.of(2001, 1, 1), java.time.ZoneOffset.UTC)
    return occ.last().time.toLocalDate() != occ.first().time.toLocalDate()
}
