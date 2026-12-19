package io.libreware.daybreak.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import io.libreware.daybreak.R
import io.libreware.daybreak.data.Plans

@Composable
fun PlanDialog(
    title: String,
    goalMinutes: Int,
    onDismiss: () -> Unit,
    onConfirm: (goalMinutes: Int) -> Unit,
) {
    val startHours = Plans.clampHours((goalMinutes + 30) / 60)
    var hours by remember { mutableIntStateOf(startHours) }
    var custom by remember { mutableStateOf(!Plans.isPreset(startHours * 60)) }
    val scroll = rememberScrollState()
    LaunchedEffect(custom) { if (custom) scroll.animateScrollTo(scroll.maxValue) }
    val selected = if (custom) null else hours

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        val dark = isSystemInDarkTheme()
        val view = LocalView.current
        SideEffect {
            (view.parent as? DialogWindowProvider)?.window?.let { window ->
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = !dark
                    isAppearanceLightNavigationBars = !dark
                }
            }
        }
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.cancel))
                    }
                    Text(
                        title,
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.weight(1f).padding(start = 4.dp),
                    )
                    TextButton(onClick = { onConfirm(hours * 60) }) {
                        Text(stringResource(R.string.save), fontWeight = FontWeight.SemiBold)
                    }
                }
                Column(
                    Modifier
                        .weight(1f)
                        .verticalScroll(scroll)
                        .padding(horizontal = 16.dp)
                        .padding(bottom = 24.dp),
                ) {
                    Text(
                        stringResource(R.string.plan_intro),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 4.dp).padding(top = 4.dp, bottom = 8.dp),
                    )
                    SectionLabel(stringResource(R.string.plan_group_daily))
                    PlanGrid(Plans.DAILY_HOURS, selected) {
                        hours = it
                        custom = false
                    }
                    SectionLabel(stringResource(R.string.plan_group_long), Modifier.padding(top = 12.dp))
                    PlanGrid(Plans.LONG_HOURS, selected) {
                        hours = it
                        custom = false
                    }
                    Spacer(Modifier.height(12.dp))
                    CustomPlanCard(
                        hours = hours,
                        selected = custom,
                        onSelect = { custom = true },
                        onHours = {
                            hours = Plans.clampHours(it)
                            custom = true
                        },
                    )
                    if (hours > 24) {
                        Text(
                            stringResource(R.string.long_fast_note),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 12.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PlanGrid(hoursList: List<Int>, selected: Int?, onSelect: (Int) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        hoursList.chunked(2).forEach { row ->
            Row(
                Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                row.forEach { h ->
                    PlanCard(h, selected == h, { onSelect(h) }, Modifier.weight(1f).fillMaxHeight())
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun cardColors(selected: Boolean) = MaterialTheme.colorScheme.let {
    if (selected) it.primaryContainer to BorderStroke(2.dp, it.primary)
    else it.surfaceContainerLowest to BorderStroke(1.dp, it.outlineVariant)
}

@Composable
private fun PlanCard(hours: Int, selected: Boolean, onSelect: () -> Unit, modifier: Modifier) {
    val context = LocalContext.current
    val minutes = hours * 60
    val info = planInfo(context, minutes)
    val colors = MaterialTheme.colorScheme
    val (background, border) = cardColors(selected)
    Surface(
        modifier = modifier.selectable(selected = selected, role = Role.RadioButton, onClick = onSelect),
        shape = RoundedCornerShape(20.dp),
        color = background,
        border = border,
    ) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    planTitle(context, minutes),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    softWrap = false,
                    modifier = Modifier.weight(1f),
                )
                if (selected) {
                    Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = colors.primary, modifier = Modifier.size(22.dp))
                }
            }
            Spacer(Modifier.height(10.dp))
            DayBar(hours)
            Spacer(Modifier.height(6.dp))
            Text(
                planSubtitle(context, minutes),
                style = MaterialTheme.typography.labelMedium,
                color = colors.onSurfaceVariant,
            )
            if (info != null) {
                Spacer(Modifier.height(12.dp))
                Effort(info)
                Spacer(Modifier.height(4.dp))
                Text(
                    info.about,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (selected) colors.onPrimaryContainer else colors.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun DayBar(hours: Int) {
    val colors = MaterialTheme.colorScheme
    val days = if (hours <= 24) 1 else 3
    Row(Modifier.fillMaxWidth().height(8.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        repeat(days) { day ->
            val fill = ((hours - day * 24).coerceIn(0, 24)) / 24f
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .background(colors.outlineVariant, RoundedCornerShape(4.dp)),
            ) {
                if (fill > 0f) {
                    Box(
                        Modifier
                            .fillMaxWidth(fill)
                            .fillMaxHeight()
                            .background(colors.primary, RoundedCornerShape(4.dp)),
                    )
                }
            }
        }
    }
}

@Composable
private fun Effort(info: PlanInfo) {
    val colors = MaterialTheme.colorScheme
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (info.effort > 0) {
            repeat(4) { i ->
                Box(
                    Modifier
                        .padding(end = 3.dp)
                        .size(width = 12.dp, height = 5.dp)
                        .background(if (i < info.effort) colors.primary else colors.outlineVariant, RoundedCornerShape(3.dp)),
                )
            }
            Spacer(Modifier.width(4.dp))
        }
        Text(info.level, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = colors.onSurface)
    }
}

@Composable
private fun CustomPlanCard(hours: Int, selected: Boolean, onSelect: () -> Unit, onHours: (Int) -> Unit) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val (background, border) = cardColors(selected)
    Surface(
        modifier = Modifier.fillMaxWidth().selectable(selected = selected, role = Role.RadioButton, onClick = onSelect),
        shape = RoundedCornerShape(20.dp),
        color = background,
        border = border,
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.custom), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(
                    stringResource(R.string.plan_custom_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
            }
            FilledTonalIconButton(onClick = { onHours(hours - 1) }, enabled = hours > Plans.MIN_HOURS) {
                Icon(painterResource(R.drawable.ic_remove), contentDescription = stringResource(R.string.fewer_hours))
            }
            Text(
                goalHours(context, hours * 60),
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center,
                modifier = Modifier.widthIn(min = 64.dp).padding(horizontal = 4.dp),
            )
            FilledTonalIconButton(onClick = { onHours(hours + 1) }, enabled = hours < Plans.MAX_HOURS) {
                Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.more_hours))
            }
        }
    }
}
