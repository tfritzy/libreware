package io.libreware.plainfastingtimer.ui

import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import io.libreware.plainfastingtimer.R
import io.libreware.plainfastingtimer.data.Csv
import io.libreware.plainfastingtimer.data.Fast
import io.libreware.plainfastingtimer.data.FastError

private enum class Picking { None, Start, End, Goal }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditFastScreen(
    initial: Fast,
    isNew: Boolean,
    now: Long,
    onClose: () -> Unit,
    onSave: (Fast) -> FastError?,
    onDelete: (Fast) -> Unit,
) {
    val context = LocalContext.current
    var start by rememberSaveable { mutableStateOf(initial.start) }
    var end by rememberSaveable { mutableStateOf(initial.end ?: now) }
    var goal by rememberSaveable { mutableStateOf(initial.goalMinutes) }
    var note by rememberSaveable { mutableStateOf(initial.note) }
    var error by rememberSaveable { mutableStateOf<FastError?>(null) }
    var picking by remember { mutableStateOf(Picking.None) }
    val draft = initial.copy(start = start, end = end, goalMinutes = goal, note = note.trim())

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(if (isNew) R.string.add_past_fast else R.string.edit_fast)) },
                navigationIcon = {
                    IconButton(onClick = onClose) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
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
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
            Group {
                ValueRow(stringResource(R.string.started), dayAndTime(context, start, now), { picking = Picking.Start })
                GroupDivider()
                ValueRow(stringResource(R.string.ended), dayAndTime(context, end, now), { picking = Picking.End })
                GroupDivider()
                ValueRow(stringResource(R.string.goal), goalHours(context, goal), { picking = Picking.Goal })
                GroupDivider()
                ValueRow(
                    title = stringResource(R.string.length),
                    value = if (end > start) duration(context, end - start) else "–",
                    onClick = null,
                    valueSubtitle = if (end > start) {
                        if (draft.reachedGoal(now)) stringResource(R.string.goal_met) else null
                    } else null,
                )
            }
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = note,
                onValueChange = { note = it.take(Csv.MAX_NOTE) },
                label = { Text(stringResource(R.string.note)) },
                placeholder = { Text(stringResource(R.string.note_hint)) },
                minLines = 2,
                maxLines = 6,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier.fillMaxWidth(),
            )
            val err = error
            if (err != null) {
                Text(
                    errorText(context, err),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                )
            } else {
                Spacer(Modifier.height(20.dp))
            }
            Button(
                onClick = { error = onSave(draft) },
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                shape = RoundedCornerShape(16.dp),
            ) { Text(stringResource(R.string.save)) }
            if (!isNew) {
                Spacer(Modifier.height(8.dp))
                TextButton(
                    onClick = { onDelete(initial) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).align(Alignment.CenterHorizontally),
                ) { Text(stringResource(R.string.delete_fast), color = MaterialTheme.colorScheme.error) }
            }
        }
    }

    when (picking) {
        Picking.Start -> DateTimeDialog(stringResource(R.string.started), start, now, { picking = Picking.None }) {
            start = it
            error = null
            picking = Picking.None
        }
        Picking.End -> DateTimeDialog(stringResource(R.string.ended), end, now, { picking = Picking.None }) {
            end = it
            error = null
            picking = Picking.None
        }
        Picking.Goal -> PlanDialog(stringResource(R.string.goal), goal, { picking = Picking.None }) {
            goal = it
            picking = Picking.None
        }
        Picking.None -> Unit
    }
}

fun errorText(context: Context, error: FastError): String = context.getString(
    when (error) {
        FastError.EndBeforeStart -> R.string.err_end_before_start
        FastError.InFuture -> R.string.err_future
        FastError.Overlaps -> R.string.err_overlap
        FastError.TooLong -> R.string.err_too_long
    },
)
