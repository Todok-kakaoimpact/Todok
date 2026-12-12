package com.todok.app.feature.home

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.todok.app.R
import com.todok.app.core.designsystem.PassageCover
import com.todok.app.core.designsystem.fadeTopEdgeOnScroll
import com.todok.app.core.designsystem.StatusBarIcons
import com.todok.app.core.designsystem.TodokColors
import com.todok.app.core.designsystem.TodokText
import com.todok.app.core.designsystem.TodokTheme
import com.todok.app.core.designsystem.gnbTotalHeight
import com.todok.app.core.designsystem.EmptyState
import com.todok.app.core.designsystem.ErrorBox
import com.todok.app.core.ui.Load
import com.todok.app.core.designsystem.LoadingBox
import com.todok.app.domain.model.Difficulty
import com.todok.app.domain.model.Passage
import com.todok.app.domain.model.PassageCategory

/** 피그마 용어: 글 종류는 탭, 낭독 길이는 칩. 길이는 쉬움/보통/어려움 난이도에 대응한다. */
internal fun Difficulty.lengthLabel() = when (this) {
    Difficulty.EASY -> "짧게"
    Difficulty.NORMAL -> "보통"
    Difficulty.HARD -> "길게"
}

internal fun PassageCategory.tabLabel() = when (this) {
    PassageCategory.POEM -> "시"
    PassageCategory.QUOTE -> "명언"
    PassageCategory.STORY -> "소설"
}

/** R1 낭독 리스트 (연결 화면): 상태는 ViewModel, 그리는 일은 [ReadListContent] */
@Composable
fun ReadListScreen(onBack: () -> Unit, onPick: (String) -> Unit, vm: PassageListViewModel = hiltViewModel()) {
    val filter by vm.filter.collectAsStateWithLifecycle()
    val items by vm.items.collectAsStateWithLifecycle()
    ReadListContent(
        filter = filter, state = items,
        onBack = onBack, onPick = onPick,
        onCategory = vm::setCategory, onLength = vm::setLength, onRetry = vm::reload,
    )
}

/**
 * R1 낭독 리스트. 피그마 568 폭 프레임은 412 폭 디자인을 1.379 배 한 것이라 모든 값을 1.379 로 나눠 옮겼다.
 * 위에서부터: 상태바 영역(44) · 제목 바(44) · 카테고리 탭(65) · 길이 필터(38) · 카드 목록 · 하단 탭.
 * 배경은 흰색 위에 #FFDDD0 이 아래로 갈수록 진해지는 그라데이션.
 */
@Composable
fun ReadListContent(
    filter: FilterState,
    state: Load<List<Passage>>,
    onBack: () -> Unit,
    onPick: (String) -> Unit,
    onCategory: (PassageCategory?) -> Unit,
    onLength: (Difficulty?) -> Unit,
    onRetry: () -> Unit,
) {
    StatusBarIcons(light = false) // 흰 배경이라 어두운 상태바 아이콘
    val topInset = maxOf(44.dp, WindowInsets.statusBars.asPaddingValues().calculateTopPadding())

    Box(Modifier.fillMaxSize().background(Color.White)) {
        // 제목 바 아래부터 아래로 갈수록 진해지는 살구색
        Box(
            Modifier.fillMaxSize().padding(top = topInset + 44.dp)
                .background(Brush.verticalGradient(listOf(TodokColors.CoralLight.copy(alpha = 0f), TodokColors.CoralLight))),
        )
        Column(Modifier.fillMaxSize().padding(top = topInset)) {
            TitleBar("낭독", onBack)
            CategoryTabs(filter.category, onCategory)
            LengthFilter(filter.difficulties.singleOrNull(), onLength)

            when (state) {
                Load.Loading -> LoadingBox()
                is Load.Error -> ErrorBox(state.message, onRetry)
                is Load.Success -> if (state.data.isEmpty()) {
                    EmptyState("조건에 맞는 글이 없어요")
                } else {
                    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize().fadeTopEdgeOnScroll(listState, 72.dp), // 스크롤하면 넓은 구간에서 서서히 사라져 상단 바가 딱 잘려 보이지 않는다
                        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 19.dp, bottom = gnbTotalHeight() + 16.dp),
                        verticalArrangement = Arrangement.spacedBy(15.dp),
                    ) {
                        items(state.data, key = { it.id }) { p -> PassageCard(p) { onPick(p.id) } }
                    }
                }
            }
        }
    }
}

/** 제목 바(Bar_낭독): 가운데 제목, 왼쪽 뒤로가기. 높이 44 */
@Composable
internal fun TitleBar(title: String, onBack: () -> Unit, trailing: (@Composable () -> Unit)? = null) {
    Box(Modifier.fillMaxWidth().height(44.dp), contentAlignment = Alignment.Center) {
        Text(title, style = TodokText.Title18, color = TodokColors.Ink)
        Box(
            Modifier.align(Alignment.CenterStart).padding(start = 6.dp).size(44.dp)
                .clip(CircleShape) // 눌렀을 때 퍼지는 효과가 네모가 아니라 원 모양
                .clickable(role = Role.Button, onClickLabel = "뒤로", onClick = onBack),
            contentAlignment = Alignment.Center,
        ) {
            Image(painterResource(R.drawable.ic_back_arrow), contentDescription = "뒤로")
        }
        if (trailing != null) Box(Modifier.align(Alignment.CenterEnd).padding(end = 16.dp)) { trailing() }
    }
}

/**
 * 카테고리 탭: 전체 · 시 · 명언 · 소설. 선택된 탭은 Bold + 아래 코랄 밑줄(35×3).
 * 피그마(÷1.379): 전체 높이 65 · 글자 위 여백 18 · 글자 칸 높이 27 · 밑줄 중심 y=45 · 구분선 y=47(1dp, #DEDCDA).
 * 글자 칸은 선택 여부와 상관없이 폭 28 · 간격 69 로 고정하고 글자는 칸 가운데에 놓아서,
 * 굵기가 바뀌어도(Bold 가 더 넓다) 위치가 옆으로 움직이지 않는다.
 */
@Composable
internal fun CategoryTabs(selected: PassageCategory?, onSelect: (PassageCategory?) -> Unit) {
    val tabs: List<Pair<String, PassageCategory?>> =
        listOf("전체" to null) +
            listOf(PassageCategory.POEM, PassageCategory.QUOTE, PassageCategory.STORY).map { it.tabLabel() to it }
    Box(Modifier.fillMaxWidth().height(65.dp)) {
        // 누름 효과(ripple)는 알약 모양: 칸 좌우에 10씩 여유를 줘서 글자보다 조금 크게 퍼진다 (간격은 69-20=49 로 줄여 전체 간격 유지)
        Row(
            Modifier.fillMaxWidth().padding(top = 15.dp), // 글자 위 여백 18 = 알약 위 여백 3 + 15
            horizontalArrangement = Arrangement.spacedBy(49.dp, Alignment.CenterHorizontally),
        ) {
            tabs.forEach { (label, category) ->
                val on = selected == category
                Box(
                    Modifier.clip(RoundedCornerShape(16.dp))
                        .clickable(role = Role.Tab, onClick = { onSelect(category) })
                        .padding(horizontal = 10.dp, vertical = 3.dp), // 글자(높이 22) 위아래 3씩 같은 여백
                ) {
                    Box(Modifier.width(28.dp).height(22.dp)) {
                        Text(
                            label,
                            style = if (on) TodokText.TabSelected else TodokText.TabNormal,
                            color = if (on) TodokColors.Ink else TodokColors.G5,
                            maxLines = 1, softWrap = false,
                            modifier = Modifier.align(Alignment.Center).wrapContentWidth(Alignment.CenterHorizontally, unbounded = true),
                        )
                    }
                }
            }
        }
        // 밑줄: 선택된 칸의 글자 아래(칸 아래 모서리가 중심). 칸 위치를 계산하지 않고 같은 Row 구조를 그려서 정확히 겹친다.
        Row(
            Modifier.fillMaxWidth().padding(top = 18.dp),
            horizontalArrangement = Arrangement.spacedBy(49.dp, Alignment.CenterHorizontally),
        ) {
            tabs.forEach { (_, category) ->
                Box(Modifier.padding(horizontal = 10.dp).width(28.dp).height(27.dp), contentAlignment = Alignment.BottomCenter) {
                    if (selected == category) {
                        Box(
                            Modifier.offset(y = 1.5.dp).requiredWidth(35.dp).height(3.dp)
                                .clip(RoundedCornerShape(2.dp)).background(TodokColors.CoralPrimary),
                        )
                    }
                }
            }
        }
        Box(Modifier.offset(y = 47.dp).fillMaxWidth().height(1.dp).background(TodokColors.G3))
    }
}

/** 낭독 길이 필터: "낭독 길이 | (전체)(짧게)(보통)(길게)". 하나만 고른다. 높이 38 */
@Composable
private fun LengthFilter(selected: Difficulty?, onSelect: (Difficulty?) -> Unit) {
    Row(
        Modifier.fillMaxWidth().height(38.dp).padding(start = 25.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("낭독 길이", style = TodokText.FilterLabel, color = TodokColors.Ink, maxLines = 1)
        Spacer(Modifier.width(9.dp))
        Box(Modifier.width(1.dp).height(36.dp).background(TodokColors.G4))
        Spacer(Modifier.width(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            LengthChip("전체", selected == null) { onSelect(null) }
            Difficulty.entries.forEach { d -> LengthChip(d.lengthLabel(), selected == d) { onSelect(d) } }
        }
    }
}

@Composable
private fun LengthChip(label: String, on: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(24.dp)
    Box(
        Modifier.clip(shape)
            .background(if (on) TodokColors.CoralPrimary else Color.White)
            .then(if (on) Modifier else Modifier.border(BorderStroke(1.dp, TodokColors.G4), shape))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            style = if (on) TodokText.FilterChipSelected else TodokText.FilterChipNormal,
            color = if (on) Color.White else TodokColors.G7,
            maxLines = 1, textAlign = TextAlign.Center,
        )
    }
}

/** 낭독 카드(Card/ReadingList): 표지 71×92 + 태그 2개 + 제목 + 한 줄 미리보기. 표지가 없으면 글자만. */
@Composable
private fun PassageCard(p: Passage, onClick: () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    Row(
        Modifier.fillMaxWidth().clip(shape).background(Color.White)
            .border(1.dp, TodokColors.CoralLight, shape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(13.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PassageCover(p, 71.dp, 92.dp)
        Column(Modifier.width(263.dp), verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically)) {
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Tag(p.category.tabLabel())
                Tag(p.difficulty.lengthLabel())
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(p.title, style = TodokText.CardTitle, color = TodokColors.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    p.summary ?: p.body.lineSequence().first(),
                    style = TodokText.CardQuote, color = TodokColors.G5, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
internal fun Tag(text: String) {
    Box(
        Modifier.clip(RoundedCornerShape(24.dp)).background(TodokColors.G3).padding(horizontal = 8.dp, vertical = 3.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = TodokText.TagSmall, color = TodokColors.G7, maxLines = 1)
    }
}

// ---- 미리보기 (피그마 R1 과 나란히 비교) ----

@Preview(name = "R1 낭독 리스트", widthDp = 412, heightDp = 955)
@Composable
private fun ReadListPreview() = TodokTheme {
    val sample = listOf(
        Passage("a", "윤동주 - 「서시」", "죽는 날까지", PassageCategory.POEM, Difficulty.EASY, "", 45, 120, coverRes = R.drawable.cover_seosi, coverBias = -0.314f,
            summary = "“죽는 날까지 하늘을 우러러 한 점 부끄럼이 없기를...”"),
        Passage("b", "나태주 - 「풀꽃」", "자세히", PassageCategory.POEM, Difficulty.NORMAL, "", 20, 120, coverRes = R.drawable.cover_pulkkot,
            summary = "“내가 그의 이름을 불러 주기 전에는 그는 다만... ”"),
        Passage("c", "이순신 장군", "죽고자", PassageCategory.QUOTE, Difficulty.EASY, "", 12, 30,
            summary = "\"죽고자 하면 살 것이고, 살고자 하면 죽을 것이다.\""),
    )
    ReadListContent(FilterState(), Load.Success(sample), {}, {}, {}, {}, {})
}
