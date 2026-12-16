package io.libreware.plainfastingtimer.ui

import android.content.Context
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.libreware.plainfastingtimer.R
import io.libreware.plainfastingtimer.data.Fast
import io.libreware.plainfastingtimer.data.FastHistory
import java.text.NumberFormat
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box

@Composable
fun HistoryScreen(
    fasts: List<Fast>,
    now: Long,
    contentPadding: PaddingValues,
    onOpen: (Fast) -> Unit,
    onAdd: () -> Unit,
) {
    val context = LocalContext.current
    val done = FastHistory.completed(fasts)
    val stats = FastHistory.stats(fasts, now, java.time.ZoneId.systemDefault())

    if (done.isEmpty()) {
        Column(
            Modifier.fillMaxSize().padding(contentPadding).padding(32.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(stringResource(R.string.no_fasts), style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(8.dp))
            Text(
                stringResource(R.string.no_fasts_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(20.dp))
            TextButton(onClick = onAdd) { Text(stringResource(R.string.add_past_fast), fontWeight = FontWeight.SemiBold) }
        }
        return
    }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = contentPadding.calculateTopPadding() + 4.dp,
            bottom = contentPadding.calculateBottomPadding() + 24.dp,
        ),
    ) {
        item(key = "stats") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatTile(
                        stringResource(R.string.stat_streak),
                        pluralStringResource(R.plurals.streak_days, stats.streak, stats.streak),
                        Modifier.weight(1f),
                    )
                    StatTile(
                        stringResource(R.string.stat_goals_met),
                        stringResource(R.string.goals_met_value, stats.goalsMet, stats.completed),
                        Modifier.weight(1f),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatTile(
                        stringResource(R.string.stat_average),
                        stats.averageRecent?.let { duration(context, it) } ?: "",
                        Modifier.weight(1f),
                    )
                    StatTile(
                        stringResource(R.string.stat_longest),
                        stats.longest?.let { duration(context, it) } ?: "",
                        Modifier.weight(1f),
                    )
                }
            }
        }
        item(key = "chart") {
            Spacer(Modifier.height(10.dp))
            Group {
                Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 12.dp)) {
                    Text(stringResource(R.string.last_fasts, FastHistory.RECENT), style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(16.dp))
                    RecentChart(FastHistory.recent(fasts))
                }
            }
            Spacer(Modifier.height(16.dp))
        }
        item(key = "list-header") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SectionLabel(stringResource(R.string.all_fasts), Modifier.weight(1f))
                TextButton(onClick = onAdd) { Text(stringResource(R.string.add_past_fast)) }
            }
        }
        itemsIndexed(done, key = { _, f -> f.id }) { index, fast ->
            val shape = when {
                done.size == 1 -> RoundedCornerShape(20.dp)
                index == 0 -> RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
                index == done.lastIndex -> RoundedCornerShape(bottomStart = 20.dp, bottomEnd = 20.dp)
                else -> RoundedCornerShape(0.dp)
            }
            Surface(shape = shape, color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
                Column {
                    if (index > 0) GroupDivider()
                    FastRow(context, fast, now) { onOpen(fast) }
                }
            }
        }
    }
}

@Composable
fun StatTile(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(modifier = modifier, shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(4.dp))
            Text(value.ifEmpty { "–" }, style = StatStyle, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun FastRow(context: Context, fast: Fast, now: Long, onClick: () -> Unit) {
    val met = fast.reachedGoal(now)
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .heightIn(min = 64.dp)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(dayName(context, fast.start, now), style = MaterialTheme.typography.bodyLarge)
            Text(
                stringResource(R.string.time_range, formatTime(context, fast.start), formatTime(context, fast.end ?: now)),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (fast.note.isNotBlank()) {
                Text(
                    fast.note.lineSequence().first { it.isNotBlank() }.trim(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(Modifier.width(16.dp))
        Column(horizontalAlignment = Alignment.End) {
            Text(duration(context, fast.duration(now)), style = MaterialTheme.typography.bodyLarge)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(if (met) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    if (met) stringResource(R.string.goal_met) else stringResource(R.string.goal_of, goalHours(context, fast.goalMinutes)),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

private fun hoursLabel(millis: Long): String {
    val format = NumberFormat.getNumberInstance()
    format.maximumFractionDigits = 1
    format.minimumFractionDigits = 0
    return format.format(millis.toDouble() / Fast.HOUR)
}

@Composable
private fun RecentChart(recent: List<Fast>) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val maxValue = recent.maxOfOrNull { maxOf(it.duration(0), it.goalMillis) }?.coerceAtLeast(Fast.HOUR) ?: Fast.HOUR
    val slots = FastHistory.RECENT
    val description = recent.joinToString(", ") { "${shortWeekday(it.start)} ${duration(context, it.duration(0))}" }

    Column(Modifier.semantics { contentDescription = description }) {
        Row(Modifier.fillMaxWidth()) {
            repeat(slots) { i ->
                val fast = recent.getOrNull(i - (slots - recent.size))
                Text(
                    fast?.let { hoursLabel(it.duration(0)) } ?: "",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        Canvas(Modifier.fillMaxWidth().height(120.dp)) {
            val slot = size.width / slots
            val barWidth = slot * 0.46f
            val dash = PathEffect.dashPathEffect(floatArrayOf(6f, 6f))
            recent.forEachIndexed { index, fast ->
                val i = index + (slots - recent.size)
                val left = slot * i + (slot - barWidth) / 2
                val h = size.height * (fast.duration(0).toFloat() / maxValue)
                val met = fast.reachedGoal(0)
                drawRoundRect(
                    color = if (met) colors.primary else colors.primary.copy(alpha = 0.35f),
                    topLeft = Offset(left, size.height - h),
                    size = Size(barWidth, h.coerceAtLeast(2f)),
                    cornerRadius = CornerRadius(barWidth / 4, barWidth / 4),
                )
                val goalY = size.height - size.height * (fast.goalMillis.toFloat() / maxValue)
                drawLine(
                    color = colors.onSurfaceVariant,
                    start = Offset(left - slot * 0.12f, goalY),
                    end = Offset(left + barWidth + slot * 0.12f, goalY),
                    strokeWidth = 1.5.dp.toPx(),
                    pathEffect = dash,
                )
            }
            drawLine(colors.outlineVariant, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx())
        }
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth()) {
            repeat(slots) { i ->
                val fast = recent.getOrNull(i - (slots - recent.size))
                Text(
                    fast?.let { shortWeekday(it.start) } ?: "",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Canvas(Modifier.width(18.dp).height(8.dp)) {
                drawLine(
                    colors.onSurfaceVariant,
                    Offset(0f, size.height / 2),
                    Offset(size.width, size.height / 2),
                    1.5.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f)),
                )
            }
            Spacer(Modifier.width(6.dp))
            Text(stringResource(R.string.goal), style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
            Spacer(Modifier.width(16.dp))
            Box(Modifier.size(8.dp).clip(RoundedCornerShape(2.dp)).background(colors.primary))
            Spacer(Modifier.width(6.dp))
            Text(stringResource(R.string.goal_met), style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
        }
    }
}
