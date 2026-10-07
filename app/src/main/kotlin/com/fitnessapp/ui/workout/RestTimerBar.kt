package com.fitnessapp.ui.workout

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.fitnessapp.ui.common.formatDuration
import kotlinx.coroutines.delay

@Composable
fun RestTimerBar(
    state: RestTimer.State,
    onAdjust: (Int) -> Unit,
    onSkip: () -> Unit,
) {
    val remainingMillis by produceState(state.endsAt - System.currentTimeMillis(), state) {
        while (value > 0) {
            delay(200)
            value = state.endsAt - System.currentTimeMillis()
        }
    }
    val remainingSeconds = (remainingMillis.coerceAtLeast(0) + 999) / 1000

    Surface(tonalElevation = 3.dp, color = MaterialTheme.colorScheme.secondaryContainer) {
        Column(
            Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
            LinearProgressIndicator(
                progress = { (remainingMillis.toFloat() / (state.totalSeconds * 1000f)).coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth(),
            )
            Row(
                Modifier.fillMaxWidth().padding(top = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("休息", style = MaterialTheme.typography.labelLarge)
                Text(
                    formatDuration(remainingSeconds),
                    style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.weight(1f),
                )
                OutlinedButton(onClick = { onAdjust(-15) }) { Text("-15") }
                OutlinedButton(onClick = { onAdjust(15) }) { Text("+15") }
                TextButton(onClick = onSkip) { Text("略過") }
            }
        }
    }
}
