package app.shilex.android.ui

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.shilex.android.task.Risk
import app.shilex.android.task.Task
import app.shilex.android.task.TaskState

/** The task in progress: its steps as they really happened, and what is true now. */
@Composable
fun TaskCard(task: Task, modifier: Modifier = Modifier) {
    val dark = isSystemInDarkTheme()
    val (label, color) = stateLabel(task.state)
    val shape = RoundedCornerShape(22.dp)
    val cardBg = if (dark) Color(0xC2121827) else Color(0xEEFFFFFF)
    val borderBrush = if (dark) {
        Brush.linearGradient(
            listOf(
                color.copy(alpha = 0.42f),
                Color(0xFFB399FF).copy(alpha = 0.24f),
                Color.White.copy(alpha = 0.06f),
            ),
        )
    } else {
        Brush.linearGradient(
            listOf(
                Color.White,
                color.copy(alpha = 0.26f),
                MaterialTheme.colorScheme.outlineVariant,
            ),
        )
    }

    Column(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(cardBg, shape)
            .drawBehind {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(color.copy(alpha = if (dark) 0.16f else 0.09f), Color.Transparent),
                        center = Offset(size.width * 0.15f, 0f),
                        radius = size.width * 0.72f,
                    ),
                    center = Offset(size.width * 0.15f, 0f),
                    radius = size.width * 0.72f,
                )
            }
            .border(1.dp, borderBrush, shape)
            .padding(16.dp)
            .animateContentSize(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                task.title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                modifier = Modifier.weight(1f),
            )
            if (task.risk >= Risk.High) {
                Pill(
                    if (task.risk == Risk.Financial) "Payment: you" else "Needs you",
                    Warning,
                    Modifier.padding(end = 6.dp),
                    dot = false,
                )
            }
            Pill(label, color)
        }
        task.steps.forEachIndexed { i, step ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        if (dark) Color(0x66172034) else Color(0xFFF3F6FB),
                        RoundedCornerShape(12.dp),
                    )
                    .padding(horizontal = 10.dp, vertical = 8.dp),
            ) {
                StepMark(step.done)
                Text(
                    "${i + 1}. ${step.label}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (step.done == false) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(start = 10.dp),
                )
            }
        }
        if (task.detail.isNotEmpty()) {
            Text(task.detail, style = MaterialTheme.typography.bodySmall, color = Muted)
        }
    }
}

@Composable
private fun StepMark(done: Boolean?) {
    Box(Modifier.size(16.dp), contentAlignment = Alignment.Center) {
        when (done) {
            null -> CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 2.dp, color = Accent)
            true -> Box(Modifier.size(10.dp).background(Accent, CircleShape))
            false -> Box(Modifier.size(10.dp).background(MaterialTheme.colorScheme.error, CircleShape))
        }
    }
}

@Composable
private fun stateLabel(state: TaskState): Pair<String, Color> = when (state) {
    TaskState.Understanding -> "Understanding" to Accent
    TaskState.Planning -> "Needs your answer" to Warning
    TaskState.AwaitingConfirmation -> "Awaiting your OK" to Warning
    TaskState.Executing -> "Working" to Accent
    TaskState.WaitingForYou -> "Your turn" to Warning
    TaskState.Completed -> "Done" to Accent
    TaskState.Failed -> "Didn't work" to MaterialTheme.colorScheme.error
}
