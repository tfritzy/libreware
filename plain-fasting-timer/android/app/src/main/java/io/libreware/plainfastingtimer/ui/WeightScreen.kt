package io.libreware.plainfastingtimer.ui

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.libreware.plainfastingtimer.R
import io.libreware.plainfastingtimer.data.Fast
import io.libreware.plainfastingtimer.data.WeightEntry
import io.libreware.plainfastingtimer.data.WeightLog
import io.libreware.plainfastingtimer.data.WeightUnit

@Composable
fun WeightScreen(
    entries: List<WeightEntry>,
    unit: WeightUnit,
    now: Long,
    contentPadding: PaddingValues,
    onLog: () -> Unit,
    onOpen: (WeightEntry) -> Unit,
) {
    val context = LocalContext.current
    val sorted = WeightLog.sorted(entries)

    if (sorted.isEmpty()) {
        Column(
            Modifier.fillMaxSize().padding(contentPadding).padding(32.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(stringResource(R.string.no_weights), style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(8.dp))
            Text(
                stringResource(R.string.no_weights_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(20.dp))
            Button(onClick = onLog, shape = RoundedCornerShape(18.dp), modifier = Modifier.heightIn(min = 52.dp)) {
                Text(stringResource(R.string.log_weight))
            }
        }
        return
    }

    val latest = sorted.first()
    val change = WeightLog.change(sorted)
    val recent = WeightLog.recent(sorted, now)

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
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatTile(stringResource(R.string.weight_current), weight(context, latest.kg, unit), Modifier.weight(1f))
                StatTile(
                    stringResource(R.string.weight_change),
                    change?.let { weightChange(context, it.kg, unit) } ?: "",
                    Modifier.weight(1f),
                )
            }
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = onLog,
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                shape = RoundedCornerShape(18.dp),
            ) { Text(stringResource(R.string.log_weight), style = MaterialTheme.typography.titleMedium) }
        }
        if (recent.size >= 2) {
            item(key = "chart") {
                Spacer(Modifier.height(12.dp))
                Group {
                    Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 16.dp)) {
                        Text(stringResource(R.string.weight_trend), style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.height(16.dp))
                        WeightChart(recent, unit)
                    }
                }
            }
        }
        item(key = "list-header") {
            Spacer(Modifier.height(16.dp))
            SectionLabel(stringResource(R.string.all_entries))
        }
        itemsIndexed(sorted, key = { _, e -> e.id }) { index, entry ->
            val shape = when {
                sorted.size == 1 -> RoundedCornerShape(20.dp)
                index == 0 -> RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
                index == sorted.lastIndex -> RoundedCornerShape(bottomStart = 20.dp, bottomEnd = 20.dp)
                else -> RoundedCornerShape(0.dp)
            }
            Surface(shape = shape, color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
                Column {
                    if (index > 0) GroupDivider()
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable { onOpen(entry) }
                            .heightIn(min = 56.dp)
                            .padding(horizontal = 20.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(dayAndTime(context, entry.time, now), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                        Spacer(Modifier.width(16.dp))
                        Text(weight(context, entry.kg, unit), style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        }
    }
}

@Composable
private fun WeightChart(points: List<WeightEntry>, unit: WeightUnit) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val values = points.map { unit.fromKg(it.kg) }
    val low = values.min()
    val high = values.max()
    val pad = ((high - low) * 0.15).coerceAtLeast(0.5)
    val minY = low - pad
    val maxY = high + pad
    val first = points.first().time
    val span = (points.last().time - first).coerceAtLeast(Fast.DAY)
    val description = stringResource(
        R.string.weight_range,
        weight(context, unit.toKg(low), unit),
        weight(context, unit.toKg(high), unit),
    )

    Column(Modifier.semantics { contentDescription = description }) {
        Row(Modifier.fillMaxWidth()) {
            Text(
                weight(context, unit.toKg(high), unit),
                style = MaterialTheme.typography.labelSmall,
                color = colors.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
        }
        Spacer(Modifier.height(6.dp))
        Canvas(Modifier.fillMaxWidth().height(120.dp)) {
            val radius = 3.5.dp.toPx()
            fun x(t: Long) = radius + (size.width - 2 * radius) * ((t - first).toFloat() / span)
            fun y(v: Double) = radius + (size.height - 2 * radius) * (1f - ((v - minY) / (maxY - minY)).toFloat())
            drawLine(colors.outlineVariant, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx())
            val path = Path()
            points.forEachIndexed { i, p ->
                val px = x(p.time)
                val py = y(values[i])
                if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
            }
            drawPath(path, colors.primary, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
            points.forEachIndexed { i, p -> drawCircle(colors.primary, radius, Offset(x(p.time), y(values[i]))) }
        }
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth()) {
            Text(
                weight(context, unit.toKg(low), unit),
                style = MaterialTheme.typography.labelSmall,
                color = colors.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            Text(
                stringResource(
                    R.string.time_range,
                    formatDate(localDate(points.first().time), "MMMd"),
                    formatDate(localDate(points.last().time), "MMMd"),
                ),
                style = MaterialTheme.typography.labelSmall,
                color = colors.onSurfaceVariant,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WeightDialog(
    initial: WeightEntry?,
    unit: WeightUnit,
    now: Long,
    onDismiss: () -> Unit,
    onSave: (time: Long, kg: Double) -> Unit,
    onDelete: (() -> Unit)?,
) {
    val context = LocalContext.current
    var text by rememberSaveable { mutableStateOf(initial?.let { weightNumber(it.kg, unit) } ?: "") }
    var time by rememberSaveable { mutableStateOf(initial?.time ?: now) }
    var showError by rememberSaveable { mutableStateOf(false) }
    var pickingTime by remember { mutableStateOf(false) }
    val focus = remember { FocusRequester() }
    val parsed = WeightLog.parse(text, unit)

    fun save() {
        if (parsed == null) showError = true else onSave(time, parsed)
    }

    if (pickingTime) {
        DateTimeDialog(stringResource(R.string.date_and_time), time, now, { pickingTime = false }) {
            time = it.coerceAtMost(now)
            pickingTime = false
        }
        return
    }

    BasicAlertDialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
            Column(Modifier.padding(24.dp)) {
                Text(
                    stringResource(if (initial == null) R.string.log_weight else R.string.edit_weight),
                    style = MaterialTheme.typography.headlineSmall,
                )
                Spacer(Modifier.height(20.dp))
                OutlinedTextField(
                    value = text,
                    onValueChange = {
                        text = it.take(8)
                        showError = false
                    },
                    label = { Text(stringResource(R.string.weight)) },
                    suffix = { Text(unitLabel(context, unit)) },
                    singleLine = true,
                    isError = showError,
                    supportingText = if (showError) {
                        {
                            Text(
                                stringResource(
                                    R.string.err_weight,
                                    weight(context, WeightLog.MIN_KG, unit),
                                    weight(context, WeightLog.MAX_KG, unit),
                                ),
                            )
                        }
                    } else null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { save() }),
                    modifier = Modifier.fillMaxWidth().focusRequester(focus).testTag("weight_input"),
                )
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        stringResource(R.string.date_and_time),
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = { pickingTime = true }) { Text(dayAndTime(context, time, now)) }
                }
                Spacer(Modifier.height(12.dp))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    if (onDelete != null) {
                        TextButton(onClick = onDelete) {
                            Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error)
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
                    TextButton(onClick = ::save) { Text(stringResource(R.string.save), fontWeight = FontWeight.SemiBold) }
                }
            }
        }
    }
    LaunchedEffect(Unit) { if (initial == null) focus.requestFocus() }
}
