package com.todok.app.feature.home

import androidx.compose.runtime.remember
import androidx.compose.runtime.derivedStateOf
import androidx.compose.foundation.lazy.rememberLazyListState
import com.todok.app.core.designsystem.fadeTopEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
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
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.todok.app.R
import com.todok.app.core.designsystem.EmptyState
import com.todok.app.core.designsystem.ErrorBox
import com.todok.app.core.designsystem.LoadingBox
import com.todok.app.core.designsystem.ProfileAvatar
import com.todok.app.core.designsystem.StatusBarIcons
import com.todok.app.core.designsystem.TodokColors
import com.todok.app.core.designsystem.TodokText
import com.todok.app.core.designsystem.TodokTheme
import com.todok.app.core.designsystem.gnbTotalHeight
import com.todok.app.core.ui.Load
import com.todok.app.domain.model.Difficulty
import com.todok.app.domain.model.PassageCategory
import com.todok.app.domain.model.Reading

/** L1 청취 리스트 (연결 화면) */
@Composable
fun ListenListScreen(onBack: () -> Unit, onPlay: (String) -> Unit, onGoRead: () -> Unit, vm: ListenListViewModel = hiltViewModel()) {
    val filter by vm.filter.collectAsStateWithLifecycle()
    val items by vm.items.collectAsStateWithLifecycle()
    ListenListContent(
        filter = filter, state = items,
        onBack = onBack, onPlay = onPlay, onGoRead = onGoRead,
        onCategory = vm::setCategory, onLength = vm::setLength, onRetry = vm::reload,
    )
}

/** 피그마 L1 아래쪽 번짐: 투명 → #FFDDD0, 화면 높이의 아래 31%(606/893 지점부터) */
private val ListenBottomGlow = Brush.verticalGradient(listOf(Color(0x00FFDDD0), Color(0xFFFFDDD0)))

internal val AvatarColors = listOf(Color(0xFFFFB33A), Color(0xFFFC9D84), Color(0xFFFFD48F), Color(0xFFFDC28E))

private fun durationLabel(sec: Int) = when {
    sec < 60 -> "${sec}s"
    sec % 60 == 0 -> "${sec / 60}m"
    else -> "${sec / 60}m ${sec % 60}s"
}

/**
 * L1-01 청취 리스트 / L1-02 비어있음. 628 폭 프레임(높이 1362)은 412 폭 디자인(높이 893)의 1.5252 배라서 값을 나눠 옮겼다.
 * 위에서부터: 제목 바 · 카테고리 탭(65) · 낭독 길이 칩(34) · 카드 목록(카드 높이 96.9, 간격 15) · 하단 탭(홈 선택).
 */
@Composable
fun ListenListContent(
    filter: FilterState,
    state: Load<List<Reading>>,
    onBack: () -> Unit,
    onPlay: (String) -> Unit,
    onGoRead: () -> Unit,
    onCategory: (PassageCategory?) -> Unit,
    onLength: (Difficulty?) -> Unit,
    onRetry: () -> Unit,
) {
    StatusBarIcons(light = false)
    val topInset = maxOf(44.dp, WindowInsets.statusBars.asPaddingValues().calculateTopPadding())

    BoxWithConstraints(Modifier.fillMaxSize().background(Color.White)) {
        val k = maxHeight.value / 893f
        Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(maxHeight * (287f / 893f)).background(ListenBottomGlow))
        Column(Modifier.fillMaxSize().padding(top = topInset)) {
            TitleBar("청취", onBack)
            CategoryTabs(filter.category, onCategory)
            LengthChips(filter.difficulties.singleOrNull(), onLength)
            // 칩 아래 흰 여백(피그마 22.1) = 고정 8 + 목록 안쪽 위 14.1. 카드는 이 영역 안에서만 스크롤되고,
            // 위 경계 14 구간에서 서서히 투명해지며 사라진다(뚝 잘리지 않도록). 스크롤 전에는 첫 카드가 22.1 아래에서 온전히 보인다.
            Spacer(Modifier.height(8.dp))
            when (state) {
                Load.Loading -> LoadingBox()
                is Load.Error -> ErrorBox(state.message, onRetry)
                is Load.Success -> if (state.data.isNotEmpty()) {
                    // 스크롤한 만큼 위쪽 흐림을 키운다: 스크롤 전에는 흐림 없음(첫 카드 온전), 40dp 이상 올리면 가장 위가 완전히 투명해지는
                    // 넓은 구간(44dp)의 부드러운 흐림이 된다.
                    val listState = rememberLazyListState()
                    val fullFadePx = with(androidx.compose.ui.platform.LocalDensity.current) { 40.dp.toPx() } // 이만큼 스크롤하면 흐림이 최대
                    val fadeStrength = remember {
                        derivedStateOf {
                            if (listState.firstVisibleItemIndex > 0) 1f
                            else (listState.firstVisibleItemScrollOffset / fullFadePx).coerceIn(0f, 1f)
                        }
                    }
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize().fadeTopEdge(44.dp) { fadeStrength.value },
                        contentPadding = PaddingValues(start = 25.dp, end = 25.dp, top = 14.1.dp, bottom = gnbTotalHeight() + 16.dp),
                        verticalArrangement = Arrangement.spacedBy(15.dp),
                    ) {
                        items(state.data, key = { it.id }) { r -> ReadingCard(r) { onPlay(r.id) } }
                    }
                }
            }
        }
        // L1-02: 올라온 목소리가 없을 때. 위치는 피그마 y 값을 화면 높이 비율(k)로 옮겼다.
        if (state is Load.Success && state.data.isEmpty()) {
            EmptyListen(k, onGoRead)
        }
        // 하단 탭 위 회색 그라데이션은 하단 탭 위로 얹어야 하므로 앱 최상위(TodokApp)에서 그린다
    }
}

/** 낭독 길이 칩: 전체 · 짧게 · 보통 · 길게 (하나만 선택). 칩 52×34, 간격 11, 왼쪽 20 */
@Composable
private fun LengthChips(selected: Difficulty?, onSelect: (Difficulty?) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(start = 20.dp), horizontalArrangement = Arrangement.spacedBy(11.dp)) {
        ListenChip("전체", selected == null) { onSelect(null) }
        Difficulty.entries.forEach { d -> ListenChip(d.lengthLabel(), selected == d) { onSelect(d) } }
    }
}

@Composable
private fun ListenChip(label: String, on: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(17.dp)
    Box(
        Modifier.size(52.dp, 34.dp).clip(shape)
            .background(if (on) TodokColors.CoralPrimary else Color.White)
            .then(if (on) Modifier else Modifier.border(BorderStroke(1.dp, TodokColors.G2), shape))
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label, style = if (on) TodokText.ListenChipSelected else TodokText.ListenChip,
            color = if (on) Color.White else TodokColors.Ink, maxLines = 1, textAlign = TextAlign.Center,
        )
    }
}

/** 청취 카드: 낭독자 색 동그라미 · 제목 · "낭독자 · 길이" + 길이 태그 · 재생 버튼. 높이 96.9, 모서리 20.6, 테두리 #FFDDD0 */
@Composable
private fun ReadingCard(r: Reading, onClick: () -> Unit) {
    val shape = RoundedCornerShape(20.6.dp)
    Row(
        Modifier.fillMaxWidth().height(96.9.dp).clip(shape).background(Color.White)
            .border(0.93.dp, TodokColors.CoralLight, shape)
            .clickable(role = Role.Button, onClickLabel = "${r.passageTitle} 듣기", onClick = onClick)
            .padding(horizontal = 19.7.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ProfileAvatar(r.readerIconId, 53.dp) // 낭독자가 가입에서 고른 색 + 캐릭터
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.8.dp)) {
            Text(r.passageTitle, style = TodokText.ListTitle, color = TodokColors.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("${r.readerNickname} · ${durationLabel(r.durationSec)}", style = TodokText.ListSub, color = TodokColors.G5, maxLines = 1)
                SmallTag(r.difficulty.lengthLabel())
            }
        }
        Box(Modifier.size(49.5.dp).clip(CircleShape).background(Color(0xFFFFF2EE)), contentAlignment = Alignment.Center) {
            Image(painterResource(R.drawable.ic_play_coral), contentDescription = null, modifier = Modifier.size(28.dp))
        }
    }
}

/** 카드 안 길이 태그: 29.6×19.3 알약 · 테두리 #E6D5C3 · 글자 #562418 */
@Composable
private fun SmallTag(text: String) {
    Box(
        Modifier.size(29.6.dp, 19.3.dp).clip(RoundedCornerShape(10.dp)).background(Color.White)
            .border(0.57.dp, Color(0xFFE6D5C3), RoundedCornerShape(10.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = TodokText.TinyTag, color = Color(0xFF562418), maxLines = 1)
    }
}

/** L1-02: 달을 보는 아기 새 + 안내 문구 + [낭독하러 가기]. y 는 피그마 값(abs dp) × 화면 높이 비율 */
@Composable
private fun EmptyListen(k: Float, onGoRead: () -> Unit) {
    Box(Modifier.fillMaxSize()) {
        Image(
            painterResource(R.drawable.mascot_empty_listen), contentDescription = null,
            modifier = Modifier.align(Alignment.TopCenter).offset(x = 5.6.dp, y = (268f * k).dp).size((221.4f * k).dp),
        )
        Column(
            Modifier.align(Alignment.TopCenter).offset(y = (489.5f * k).dp).fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("아직 올라온 목소리가 없어요", style = TodokText.EmptyTitle, color = Color.Black, textAlign = TextAlign.Center)
            Spacer(Modifier.height(4.dp))
            Text("내가 첫번째 목소리가 되어볼까요?", style = TodokText.EmptySub, color = Color(0xFF787878), textAlign = TextAlign.Center)
            Spacer(Modifier.height(26.dp))
            Box(
                Modifier.clip(RoundedCornerShape(27.4.dp)).background(TodokColors.CoralPrimary)
                    .clickable(role = Role.Button, onClick = onGoRead)
                    .padding(horizontal = 18.3.dp, vertical = 9.1.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text("낭독하러 가기", style = TodokText.CtaChip, color = Color.White, maxLines = 1)
            }
        }
    }
}

@Preview(name = "L1-01 청취 리스트", widthDp = 412, heightDp = 893)
@Composable
private fun ListenListPreview() = TodokTheme {
    val sample = listOf(
        Reading("1", "p", "바람이 부는 자리", "", "", "새벽 고슴도치", 0, 42, difficulty = Difficulty.NORMAL),
        Reading("2", "p", "오늘을 견딘 너에게", "", "", "달빛 편지", 1, 12, difficulty = Difficulty.EASY),
        Reading("3", "p", "작은 창문 너머", "", "", "조용한 새싹", 2, 78, difficulty = Difficulty.HARD),
    )
    ListenListContent(FilterState(), Load.Success(sample), {}, {}, {}, {}, {}, {})
}

@Preview(name = "L1-02 비어있음", widthDp = 412, heightDp = 893)
@Composable
private fun ListenEmptyPreview() = TodokTheme {
    ListenListContent(FilterState(), Load.Success(emptyList()), {}, {}, {}, {}, {}, {})
}
