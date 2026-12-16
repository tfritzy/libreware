package io.libreware.plainfastingtimer.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.libreware.plainfastingtimer.R
import io.libreware.plainfastingtimer.data.Fast
import io.libreware.plainfastingtimer.data.FastError

@Composable
fun TimerScreen(
    active: Fast?,
    lastFast: Fast?,
    defaultGoalMinutes: Int,
    now: Long,
    showNotificationBanner: Boolean,
    contentPadding: PaddingValues,
    onStart: () -> Unit,
    onEnd: () -> Unit,
    onChangeStart: (Long) -> FastError?,
    onChangeGoal: (Int) -> Unit,
    onChangeNote: (String) -> Unit,
    onChangeDefaultGoal: (Int) -> Unit,
    onOpenFast: (Fast) -> Unit,
    onEnableNotifications: () -> Unit,
    onError: (FastError) -> Unit,
) {
    val context = LocalContext.current
    var editingStart by remember { mutableStateOf(false) }
    var editingGoal by remember { mutableStateOf(false) }
    var editingNote by remember { mutableStateOf(false) }
    var confirmEnd by remember { mutableStateOf(false) }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(contentPadding)
            .padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (showNotificationBanner) {
            Banner(
                stringResource(R.string.banner_notifications_off),
                stringResource(R.string.turn_on),
                onEnableNotifications,
                Modifier.padding(top = 4.dp),
            )
        }
        Spacer(Modifier.height(24.dp))

        val sinceLast = lastFast?.end?.let { now - it }
        val elapsed = active?.duration(now) ?: sinceLast ?: 0L
        val label = when {
            active != null -> stringResource(R.string.fasting)
            sinceLast != null -> stringResource(R.string.since_last_fast)
            else -> stringResource(R.string.not_fasting)
        }
        val detail = when {
            active == null -> planTitle(context, defaultGoalMinutes)
            active.reachedGoal(now) -> stringResource(R.string.goal_reached)
            else -> stringResource(R.string.time_left, duration(context, active.goalAt - now + Fast.MINUTE - 1))
        }
        val clockText = if (active == null && sinceLast == null) clock(0) else clock(elapsed)

        Ring(
            progress = active?.progress(now) ?: 0f,
            modifier = Modifier
                .widthIn(max = 300.dp)
                .fillMaxWidth(0.82f)
                .aspectRatio(1f)
                .semantics { contentDescription = "$label, ${duration(context, elapsed)}, $detail" },
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(label, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(4.dp))
                Text(
                    localizeDigits(clockText),
                    style = ClockStyle,
                    letterSpacing = tightSpacing(clockText, (-1).sp),
                    maxLines = 1,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    detail,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = if (active?.reachedGoal(now) == true) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (active?.reachedGoal(now) == true) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }

        Spacer(Modifier.height(28.dp))

        Group {
            if (active != null) {
                ValueRow(
                    title = stringResource(R.string.started),
                    value = dayAndTime(context, active.start, now),
                    onClick = { editingStart = true },
                )
                GroupDivider()
                ValueRow(
                    title = stringResource(R.string.goal),
                    subtitle = dayAndTime(context, active.goalAt, now),
                    value = goalHours(context, active.goalMinutes),
                    onClick = { editingGoal = true },
                )
                GroupDivider()
                ValueRow(
                    title = stringResource(R.string.note),
                    subtitle = active.note.takeIf { it.isNotBlank() },
                    value = stringResource(if (active.note.isBlank()) R.string.add else R.string.edit),
                    onClick = { editingNote = true },
                )
            } else {
                ValueRow(
                    title = stringResource(R.string.plan),
                    subtitle = planSubtitle(context, defaultGoalMinutes),
                    value = planTitle(context, defaultGoalMinutes),
                    onClick = { editingGoal = true },
                )
                if (lastFast != null) {
                    GroupDivider()
                    ValueRow(
                        title = stringResource(R.string.last_fast),
                        subtitle = dayAndTime(context, lastFast.start, now),
                        value = duration(context, lastFast.duration(now)),
                        onClick = { onOpenFast(lastFast) },
                    )
                }
            }
        }

        Spacer(Modifier.height(20.dp))

        if (active == null) {
            Button(
                onClick = onStart,
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                shape = RoundedCornerShape(18.dp),
            ) { Text(stringResource(R.string.start_fast), style = MaterialTheme.typography.titleMedium) }
        } else {
            val reached = active.reachedGoal(now)
            val endModifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)
            val endClick = { if (reached) onEnd() else confirmEnd = true }
            if (reached) {
                Button(onClick = endClick, modifier = endModifier, shape = RoundedCornerShape(18.dp)) {
                    Text(stringResource(R.string.end_fast), style = MaterialTheme.typography.titleMedium)
                }
            } else {
                FilledTonalButton(
                    onClick = endClick,
                    modifier = endModifier,
                    shape = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHighest),
                ) { Text(stringResource(R.string.end_fast), style = MaterialTheme.typography.titleMedium) }
            }
        }
        Spacer(Modifier.height(24.dp))
    }

    if (editingStart && active != null) {
        DateTimeDialog(
            title = stringResource(R.string.started),
            initial = active.start,
            now = now,
            onDismiss = { editingStart = false },
            onConfirm = { millis ->
                val error = onChangeStart(millis)
                if (error != null) onError(error)
                editingStart = false
            },
        )
    }
    if (editingNote && active != null) {
        NoteDialog(active.note, { editingNote = false }) {
            onChangeNote(it)
            editingNote = false
        }
    }
    if (editingGoal) {
        PlanDialog(
            title = stringResource(if (active != null) R.string.goal else R.string.default_plan),
            goalMinutes = active?.goalMinutes ?: defaultGoalMinutes,
            onDismiss = { editingGoal = false },
            onConfirm = {
                if (active != null) onChangeGoal(it) else onChangeDefaultGoal(it)
                editingGoal = false
            },
        )
    }
    if (confirmEnd && active != null) {
        AlertDialog(
            onDismissRequest = { confirmEnd = false },
            title = { Text(stringResource(R.string.end_early_title)) },
            text = {
                Text(
                    stringResource(
                        R.string.end_early_body,
                        duration(context, active.duration(now)),
                        goalHours(context, active.goalMinutes),
                    ),
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmEnd = false
                    onEnd()
                }) { Text(stringResource(R.string.end_fast)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmEnd = false }) { Text(stringResource(R.string.keep_fasting)) }
            },
        )
    }
}

@Composable
private fun Ring(progress: Float, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val track = MaterialTheme.colorScheme.surfaceContainerHighest
    val fill = MaterialTheme.colorScheme.primary
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = size.minDimension * 0.055f
            val inset = stroke / 2
            val arcSize = Size(size.width - stroke, size.height - stroke)
            val topLeft = Offset(inset, inset)
            drawArc(track, 0f, 360f, false, topLeft, arcSize, style = Stroke(stroke))
            val sweep = 360f * progress.coerceIn(0f, 1f)
            if (sweep > 0f) {
                drawArc(fill, -90f, sweep, false, topLeft, arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
            }
        }
        Box(Modifier.padding(24.dp), contentAlignment = Alignment.Center) { content() }
    }
}
