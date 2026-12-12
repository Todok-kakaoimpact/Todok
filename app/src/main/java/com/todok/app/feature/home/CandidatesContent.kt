package com.todok.app.feature.home

import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.LaunchedEffect
import com.todok.app.core.designsystem.StarShape
import com.todok.app.core.designsystem.NavBarScrim
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.indication
import androidx.compose.foundation.LocalIndication
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.todok.app.R
import com.todok.app.core.audio.PlaybackState
import com.todok.app.core.designsystem.StatusBarIcons
import com.todok.app.core.designsystem.TodokColors
import com.todok.app.core.designsystem.TodokText
import com.todok.app.core.designsystem.TodokTheme
import com.todok.app.core.designsystem.figmaShadow
import com.todok.app.core.designsystem.EmptyState
import com.todok.app.core.ui.formatDuration
import com.todok.app.data.local.RecordingCandidate
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * R4 들어보기 · 다시 녹음. 568 폭 프레임 값을 1.379 로 나눠 412 폭 기준으로 옮겼다.
 * 제목("들어보고 골라요") · 안내 · 녹음 카드 목록(별 · 이름 · 날짜 · 재생 버튼 · 진행 막대) · 아래 두 버튼.
 * 고른 카드는 코랄 테두리 2, 재생 중이면 진행 막대가 채워지고 재생 버튼이 멈춤 모양이 된다.
 */
@Composable
fun CandidatesContent(
    list: List<RecordingCandidate>,
    selectedId: String?,
    playingId: String?,
    playback: PlaybackState,
    uploading: Boolean,
    onBack: () -> Unit,
    onSelect: (String) -> Unit,
    onPlay: (RecordingCandidate) -> Unit,
    onStar: (String) -> Unit,
    onRerecord: () -> Unit,
    onUpload: () -> Unit,
) {
    StatusBarIcons(light = false)
    val topInset = maxOf(44.dp, WindowInsets.statusBars.asPaddingValues().calculateTopPadding())
    val navInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    Box(Modifier.fillMaxSize().background(Color.White)) {
    Column(Modifier.fillMaxSize().padding(top = topInset, bottom = navInset)) {
        TitleBar("", onBack)
        Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text("들어보고 골라요", style = TodokText.PageTitle, color = TodokColors.Ink)
            Text("연습 녹음은 이 폰에만 저장돼요.", style = TodokText.BookAuthor, color = TodokColors.G5)
        }
        Spacer(Modifier.height(27.dp))
        if (list.isEmpty()) {
            Box(Modifier.weight(1f).fillMaxWidth()) { EmptyState("보관 중인 녹음이 없어요") }
        } else {
            LazyColumn(
                Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp), // 그림자(약 10dp)가 목록 경계에서 잘리지 않도록 여백을 둔다
                verticalArrangement = Arrangement.spacedBy(15.dp),
            ) {
                items(list.size, key = { list[it].id }) { i ->
                    val c = list[i]
                    val playing = playingId == c.id
                    CandidateCard(
                        title = "녹음 ${i + 1}", candidate = c,
                        selected = selectedId == c.id, isCurrent = playing,
                        isPlaying = playing && playback.isPlaying,
                        positionMs = if (playing) playback.positionMs else 0L,
                        onSelect = { onSelect(c.id) }, onPlay = { onPlay(c) }, onStar = { onStar(c.id) },
                    )
                }
            }
        }
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlineButton("다시 녹음하기", onRerecord, Modifier.fillMaxWidth())
            CoralButton(
                if (uploading) "올리는 중…" else "이 녹음 올리기",
                { if (selectedId != null && !uploading) onUpload() },
                Modifier.fillMaxWidth(),
            )
        }
    }
    NavBarScrim() // 피그마 Navigation bar 의 회색 그라데이션
    }
}

/** Card_play: 별 · 이름 · 날짜 · 재생 버튼, 아래에 진행 막대와 시간. 높이는 안쪽 위아래 10 + 41 + 4 + 막대 7 + 4 + 시간 */
@Composable
private fun CandidateCard(
    title: String,
    candidate: RecordingCandidate,
    selected: Boolean,
    isCurrent: Boolean,
    isPlaying: Boolean,
    positionMs: Long,
    onSelect: () -> Unit,
    onPlay: () -> Unit,
    onStar: () -> Unit,
) {
    val shape = RoundedCornerShape(22.dp)
    val totalSec = candidate.durationSec
    val target = if (isCurrent && totalSec > 0) (positionMs / 1000f / totalSec).coerceIn(0f, 1f) else 0f
    // 재생 위치는 일정 간격(0.1초)으로만 들어오므로 그대로 쓰면 막대가 뚝뚝 끊긴다.
    // 그래서 마지막으로 받은 위치에서 "그 뒤로 흐른 시간"을 화면 프레임(약 60번/초)마다 더해 막대를 이어서 그린다.
    // 새 위치가 들어오면 그 값으로 다시 맞추고(오차 수 ms), 재생 중이 아니거나 처음으로 돌아갈 때는 바로 그 자리로 간다.
    var progress by remember { mutableFloatStateOf(target) }
    LaunchedEffect(target, isPlaying, totalSec) {
        progress = target
        if (isPlaying && totalSec > 0) {
            val startNanos = withFrameNanos { it }
            while (true) {
                val now = withFrameNanos { it }
                val extraMs = (now - startNanos) / 1_000_000f
                progress = ((positionMs + extraMs) / 1000f / totalSec).coerceIn(0f, 1f)
            }
        }
    }
    val elapsedSec = if (isCurrent) (positionMs / 1000).toInt() else 0
    Column(
        Modifier.fillMaxWidth()
            .figmaShadow(shape, blur = 8.8.dp, color = TodokColors.Gray100.copy(alpha = 0.9f), offsetY = 1.dp)
            .clip(shape).background(Color.White)
            .then(
                if (selected) Modifier.border(
                    2.dp,
                    Brush.verticalGradient(listOf(Color(0xFFFE9D86), Color(0xFFFBE6E0), Color(0xFFFE9A82))),
                    shape,
                ) else Modifier,
            )
            .clickable(role = Role.RadioButton, onClick = onSelect)
            .padding(horizontal = 21.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Row(Modifier.fillMaxWidth().height(41.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            StarButton(candidate.starred, onStar)
            Column(Modifier.weight(1f)) {
                Text(title, style = TodokText.CandidateTitle, color = TodokColors.Ink)
                Text(SimpleDateFormat("yyyy.MM.dd", Locale.KOREA).format(Date(candidate.createdAt)), style = TodokText.BookAuthor, color = TodokColors.G4)
            }
            PlayToggle(isPlaying, onPlay)
        }
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Box(Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(37.dp)).background(TodokColors.G2)) {
                if (progress > 0f) {
                    Box(
                        Modifier.fillMaxHeight().fillMaxWidth(progress).clip(RoundedCornerShape(37.dp))
                            .background(Brush.horizontalGradient(listOf(Color(0xFFFFECE7), TodokColors.CoralPrimary))),
                    )
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(formatDuration(elapsedSec), style = TodokText.TagSmall, color = TodokColors.G4)
                Text(formatDuration(totalSec), style = TodokText.TagSmall, color = TodokColors.G4) // 녹음된 전체 시간
            }
        }
    }
}

/**
 * 별(고정) 버튼. 터치 영역은 40×40 으로 넉넉하게 두되, 누를 때 퍼지는 효과는 별 모양(StarShape)으로만 보이게 한다.
 * (바깥 상자가 눌림을 받고, 안쪽 별 모양 상자가 같은 눌림 상태를 받아 효과를 그린다.)
 */
@Composable
private fun StarButton(starred: Boolean, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    Box(
        Modifier.size(40.dp).clickable(
            interactionSource = source, indication = null,
            role = Role.Button, onClickLabel = if (starred) "고정 해제" else "고정", onClick = onClick,
        ),
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(24.dp).clip(StarShape).indication(source, LocalIndication.current), contentAlignment = Alignment.Center) {
            Image(painterResource(if (starred) R.drawable.ic_star_filled else R.drawable.ic_star_outline), contentDescription = null)
        }
    }
}

/** Button/PlayToggle: 지름 38 연한 살구 원 + 재생(▶) 또는 멈춤(❚❚) */
@Composable
private fun PlayToggle(isPlaying: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.size(38.dp).clip(CircleShape).background(TodokColors.CoralLight.copy(alpha = 0.5f))
            .clickable(role = Role.Button, onClickLabel = if (isPlaying) "일시정지" else "듣기", onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (isPlaying) {
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                repeat(2) { Box(Modifier.width(5.dp).height(16.dp).clip(RoundedCornerShape(2.dp)).background(TodokColors.CoralPrimary)) }
            }
        } else {
            Image(painterResource(R.drawable.ic_play_coral), contentDescription = null)
        }
    }
}

@Preview(name = "R4 들어보고 골라요", widthDp = 412, heightDp = 955)
@Composable
private fun CandidatesPreview() = TodokTheme {
    val now = System.currentTimeMillis()
    val list = listOf(
        RecordingCandidate("a", "p", "", 31, true, now - 3000),
        RecordingCandidate("b", "p", "", 16, false, now - 2000),
        RecordingCandidate("c", "p", "", 31, true, now - 1000),
    )
    CandidatesContent(list, "b", "b", PlaybackState(isPlaying = true, positionMs = 8000, durationMs = 16000), false, {}, {}, {}, {}, {}, {})
}
