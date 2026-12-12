package com.todok.app.feature.common

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.todok.app.core.audio.PlaybackState
import com.todok.app.core.designsystem.TodokChip
import com.todok.app.core.designsystem.TodokColors
import com.todok.app.core.ui.formatMs

/** 진행 바 + 재생/일시정지 + 속도 조절(H-10). 숫자 비교용 정보는 없다. */
@Composable
fun PlaybackControls(
    state: PlaybackState,
    onToggle: () -> Unit,
    onSeek: (Long) -> Unit,
    onSpeed: ((Float) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        val duration = state.durationMs.coerceAtLeast(1)
        Slider(
            value = (state.positionMs.toFloat() / duration).coerceIn(0f, 1f),
            onValueChange = { onSeek((it * duration).toLong()) },
            colors = SliderDefaults.colors(thumbColor = TodokColors.Orange, activeTrackColor = TodokColors.Orange, inactiveTrackColor = TodokColors.Line),
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(formatMs(state.positionMs), style = MaterialTheme.typography.bodySmall, color = TodokColors.BrownSoft)
            Text(if (state.durationMs > 0) formatMs(state.durationMs) else "--:--", style = MaterialTheme.typography.bodySmall, color = TodokColors.BrownSoft)
        }
        FilledIconButton(
            onClick = onToggle,
            modifier = Modifier.size(72.dp),
            shape = CircleShape,
            colors = IconButtonDefaults.filledIconButtonColors(containerColor = TodokColors.Orange, contentColor = androidx.compose.ui.graphics.Color.White),
        ) {
            if (state.isBuffering) CircularProgressIndicator(Modifier.size(28.dp), color = androidx.compose.ui.graphics.Color.White, strokeWidth = 3.dp)
            else Icon(
                if (state.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                contentDescription = if (state.isPlaying) "일시정지" else "재생",
                modifier = Modifier.size(36.dp),
            )
        }
        if (state.failed) Text("다시 불러올게요", style = MaterialTheme.typography.bodySmall, color = TodokColors.Danger)
        if (onSpeed != null) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("속도", style = MaterialTheme.typography.bodySmall, color = TodokColors.BrownSoft)
                listOf(0.75f, 1f, 1.25f, 1.5f).forEach { s ->
                    TodokChip(if (s == 1f) "1.0" else s.toString(), selected = state.speed == s, onClick = { onSpeed(s) })
                }
            }
        }
    }
}
