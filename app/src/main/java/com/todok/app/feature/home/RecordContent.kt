package com.todok.app.feature.home

import com.todok.app.core.designsystem.figmaShadow
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import kotlin.math.exp
import kotlinx.coroutines.launch
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.todok.app.R
import com.todok.app.core.audio.RecState
import com.todok.app.core.audio.WAVE_STEP_MS
import com.todok.app.core.designsystem.NavBarScrim
import com.todok.app.core.designsystem.StatusBarIcons
import com.todok.app.core.designsystem.TodokColors
import com.todok.app.core.designsystem.TodokText
import com.todok.app.core.designsystem.TodokTheme
import com.todok.app.core.designsystem.verticalScrollbar
import com.todok.app.core.designsystem.ErrorBox
import com.todok.app.core.ui.Load
import com.todok.app.core.designsystem.LoadingBox
import com.todok.app.core.ui.formatDuration
import com.todok.app.core.ui.formatMs
import com.todok.app.domain.model.Difficulty
import com.todok.app.domain.model.Passage
import com.todok.app.domain.model.PassageCategory

/**
 * R3 녹음 화면(실시간 파장). 568 폭 프레임 값을 1.379 로 나눠 412 폭 기준으로 옮겼다.
 * 위에서부터: 제목 바(책 이름) · 프롬프터 카드(본문) · 파장 · 시간 · 안내 문구 · 녹음 버튼.
 * 배경은 흰색에서 아래로 갈수록 살구색이 번지는 그림.
 */
@Composable
fun RecordContent(
    state: Load<Passage>,
    rec: RecState,
    onBack: () -> Unit,
    onToggle: () -> Unit,
    onRetry: () -> Unit,
    candidateCount: Int = 0,
    onOpenCandidates: () -> Unit = {},
) {
    StatusBarIcons(light = false)
    val topInset = maxOf(44.dp, WindowInsets.statusBars.asPaddingValues().calculateTopPadding())
    val navInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    Box(Modifier.fillMaxSize().background(Color.White)) {
        Image(
            painterResource(R.drawable.bg_record), contentDescription = null,
            modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop,
        )
        Column(Modifier.fillMaxSize().padding(top = topInset, bottom = navInset)) {
            TitleBar(
                (state as? Load.Success)?.data?.bookTitle() ?: "", onBack,
                // 녹음해 둔 게 있고 지금 녹음 중이 아닐 때만, 오른쪽 위에 "녹음 목록 N" 알약을 보여 준다 (녹음 중 이동하면 끊기므로 숨김)
                trailing = if (candidateCount > 0 && !rec.recording) {
                    { CandidateListChip(candidateCount, onOpenCandidates) }
                } else null,
            )
            when (state) {
                Load.Loading -> LoadingBox()
                is Load.Error -> ErrorBox(state.message, onRetry)
                is Load.Success -> RecordBody(state.data, rec, onToggle)
            }
        }
        NavBarScrim() // 피그마 Navigation bar 의 회색 그라데이션
    }
}

@Composable
private fun RecordBody(p: Passage, rec: RecState, onToggle: () -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        // 화면이 낮으면 카드를 줄여서 아래 버튼이 밀려나지 않게 한다
        val cardHeight = minOf(432.dp, maxHeight - 290.dp)
        Column(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
            Prompter(p.body, Modifier.height(cardHeight))
            Spacer(Modifier.height(15.dp))
            // 파장 막대와 두 시간 글자가 같은 폭(막대 30개 = 346)을 쓰고 화면 가운데에 놓여서,
            // "0:00" 의 왼쪽 여백과 "최대 2:00" 의 오른쪽 여백이 같다.
            Column(Modifier.align(Alignment.CenterHorizontally).widthIn(max = 346.dp).fillMaxWidth()) {
                PaceWaveform(rec) // 녹음하는 속도에 맞춰 막대가 생기고 흘러간다(편지 녹음 W2 와 같다)
                Spacer(Modifier.height(2.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(formatMs(rec.elapsedMs), style = TodokText.TagSmall, color = TodokColors.G4)
                    Text("최대 ${formatDuration(p.limitSec)}", style = TodokText.TagSmall, color = TodokColors.G4)
                }
            }
            RecordControl(rec.recording, onToggle, Modifier.weight(1f).fillMaxWidth())
        }
    }
}

/** 보관 중인 녹음 목록으로 가는 알약. 눌림 효과도 알약 모양. */
@Composable
private fun CandidateListChip(count: Int, onClick: () -> Unit) {
    Box(
        Modifier.clip(RoundedCornerShape(16.dp)).background(TodokColors.CoralLight.copy(alpha = 0.5f))
            .clickable(role = Role.Button, onClickLabel = "녹음 목록 열기", onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text("녹음 목록 $count", style = TodokText.Hint12SemiBold, color = TodokColors.CoralPrimary, maxLines = 1)
    }
}

/**
 * Script/Prompter: 흰 카드 안에 본문. 길면 스크롤되고 아래쪽은 흰색으로 흐려진다.
 * 오른쪽에 스크롤바를 항상 보여서 글이 어디까지 있는지, 지금 어디쯤 읽고 있는지 알 수 있게 한다.
 */
@Composable
internal fun Prompter(body: String, modifier: Modifier = Modifier) {
    val scroll = rememberScrollState()
    val shape = RoundedCornerShape(16.dp)
    // 피그마에서는 흰 카드가 주변 배경보다 1~2단계 더 밝아 윤곽이 보인다. 폰 화면에서는 그 차이가 안 보여서,
    // 카드 둘레에 아주 옅은 그림자(검정 4%, 흐림 12)를 둬 같은 구분감이 나게 한다.
    Box(
        modifier.fillMaxWidth()
            .figmaShadow(shape, blur = 12.dp, color = Color(0x0A000000), offsetY = 1.dp)
            .clip(shape).background(Color.White).verticalScrollbar(scroll),
    ) {
        Text(
            body, style = TodokText.Prompter, color = TodokColors.Ink,
            modifier = Modifier.verticalScroll(scroll).padding(start = 34.dp, end = 34.dp, top = 33.dp, bottom = 74.dp),
        )
        Box(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(74.dp)
                .background(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0f), Color.White))),
        )
    }
}

private const val PACE_BARS = 30

/**
 * 편지 녹음(W2)의 실시간 파장. 막대가 **녹음하는 속도에 맞춰** 생긴다(미리 칸을 나눠 두지 않는다):
 * 말하는 동안 [WAVE_STEP_MS] 마다 막대가 한 개씩 늘어나 왼쪽에서 오른쪽으로 채워지고, 화면 끝까지 차면
 * 새 막대가 오른쪽에서 생기며 전체가 왼쪽으로 부드럽게 흘러간다(소리 녹음 앱의 파형처럼).
 * 가장 새로운 막대는 지금 소리 크기를 실시간으로 따라 출렁이고, 지나간 막대는 그 순간의 가장 큰 소리 높이로 남는다.
 * 녹음 전 · 아직 막대가 없는 자리는 작은 점(7×6). 점수 · 기준선 없음.
 */
@Composable
internal fun PaceWaveform(rec: RecState) {
    val redraw = remember { mutableIntStateOf(0) }
    val latest = rememberUpdatedState(rec)
    var live by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(rec.recording) {
        live = 0f
        var last = withFrameNanos { it }
        var tail = 0 // 녹음이 끝난 뒤 한 번 더 그리도록
        while (true) {
            val now = withFrameNanos { it }
            val dt = ((now - last) / 1_000_000_000f).coerceIn(0f, 0.05f)
            last = now
            val r = latest.value
            val level = Math.pow((r.amplitudes.lastOrNull() ?: 0f).coerceIn(0f, 1f).toDouble(), 0.75).toFloat() // 작은 소리도 보이게 살짝 키운다
            // 지금 소리 크기: 커질 땐 빠르게, 작아질 땐 천천히
            live += (level - live) * (1f - exp(-dt * (if (level > live) 30f else 10f)))
            redraw.intValue++
            if (!r.recording) { if (tail++ > 8) break }
        }
    }

    Canvas(Modifier.fillMaxWidth().height(40.dp)) {
        redraw.intValue // 값이 바뀔 때마다 다시 그린다
        val r = latest.value
        val barW = 7.dp.toPx()
        val pitch = (size.width - barW) / (PACE_BARS - 1)
        val minH = 6.dp.toPx()
        val centerY = size.height / 2f
        val t = if (r.recording) r.elapsedMs / WAVE_STEP_MS.toFloat() else 0f // 지금까지 만들어진 막대 수(소수점 포함)
        val newest = t.toInt()                                                  // 지금 자라고 있는 막대의 번호
        val scroll = maxOf(0f, t - (PACE_BARS - 1))                             // 화면이 가득 찬 뒤 왼쪽으로 밀린 양(막대 수)
        for (slot in -1..PACE_BARS) {
            val j = slot + scroll.toInt()                                        // 이 자리에 오는 막대 번호
            val x = (slot - (scroll - scroll.toInt())) * pitch
            if (x < -barW || x > size.width) continue
            val has = r.recording && j in 0..newest
            val v = when {
                !has -> -1f
                j == newest -> live
                else -> r.history.getOrNull(j) ?: 0f
            }
            val h = if (v < 0f) minH else maxOf(minH, v * size.height)
            drawRoundRect(
                color = if (v < 0f) TodokColors.CoralLight else TodokColors.CoralPrimary,
                topLeft = Offset(x, centerY - h / 2f),
                size = Size(barW, h),
                cornerRadius = CornerRadius(4.dp.toPx()),
            )
        }
    }
}

/** Button/RecordControl: 안내 문구 + 코랄 원(마이크, 녹음 중에는 멈춤 표시). 남은 공간의 가운데에 놓인다. */
@Composable
internal fun RecordControl(recording: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    // 녹음이 시작되면 안쪽 고리 → 바깥 고리 순서로 작은 원에서 큰 원까지 퍼져 나간다
    val mid = remember { androidx.compose.animation.core.Animatable(0f) }
    val outer = remember { androidx.compose.animation.core.Animatable(0f) }
    LaunchedEffect(recording) {
        if (recording) {
            kotlinx.coroutines.coroutineScope {
                launch { mid.snapTo(0f); mid.animateTo(1f, androidx.compose.animation.core.tween(380, easing = androidx.compose.animation.core.FastOutSlowInEasing)) }
                launch { outer.snapTo(0f); kotlinx.coroutines.delay(150); outer.animateTo(1f, androidx.compose.animation.core.tween(420, easing = androidx.compose.animation.core.FastOutSlowInEasing)) }
            }
        } else { mid.snapTo(0f); outer.snapTo(0f) }
    }
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Text(
            if (recording) "다 읽었다면 버튼을 눌러 마무리하세요" else "버튼을 눌러 낭독을 시작하세요",
            style = TodokText.RecordHint, color = TodokColors.CoralPrimary,
        )
        Spacer(Modifier.height(20.dp))
        Box(Modifier.size(135.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.size(135.dp)) {
                val c = center
                val r0 = 33.5.dp.toPx()
                val po = outer.value
                val pm = mid.value
                if (po > 0f) drawCircle(Color(0xFFFED6CC).copy(alpha = 0.6f * po), r0 + (67.5.dp.toPx() - r0) * po, c)
                if (pm > 0f) drawCircle(Color(0xFFFFB4A2).copy(alpha = 0.6f * pm), r0 + (49.5.dp.toPx() - r0) * pm, c)
            }
            Box(
                Modifier.size(67.dp).clip(CircleShape).background(TodokColors.CoralPrimary)
                    .clickable(role = Role.Button, onClickLabel = if (recording) "녹음 멈추기" else "녹음 시작", onClick = onClick),
                contentAlignment = Alignment.Center,
            ) {
                if (recording) {
                    Box(Modifier.size(22.dp).clip(RoundedCornerShape(5.dp)).background(Color.White))
                } else {
                    Image(painterResource(R.drawable.ic_record_mic), contentDescription = null)
                }
            }
        }
    }
}

@Preview(name = "R3 녹음", widthDp = 412, heightDp = 955)
@Composable
private fun RecordPreview() = TodokTheme {
    val p = Passage(
        "p", "헤르만 헤세 - 「데미안」",
        "\"새는 알에서 나오려고 투쟁한다.\n알은 세계이다.\n태어나려는 자는 하나의 세계를 깨뜨려야 한다.\"",
        PassageCategory.STORY, Difficulty.HARD, "공유마당", 120, 120,
    )
    RecordContent(Load.Success(p), RecState(), {}, {}, {})
}
