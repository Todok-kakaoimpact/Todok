package com.todok.app.feature.home

import androidx.compose.ui.unit.Density
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.runtime.CompositionLocalProvider
import com.todok.app.core.designsystem.NavBarScrim
import com.todok.app.core.designsystem.PassageCover
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import com.todok.app.core.designsystem.verticalScrollbar
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.todok.app.R
import com.todok.app.core.designsystem.StatusBarIcons
import com.todok.app.core.designsystem.TodokColors
import com.todok.app.core.designsystem.TodokText
import com.todok.app.core.designsystem.TodokTheme
import com.todok.app.core.ui.BaseViewModel
import com.todok.app.core.designsystem.ErrorBox
import com.todok.app.core.ui.Load
import com.todok.app.core.designsystem.LoadingBox
import com.todok.app.core.ui.loadCatching
import com.todok.app.domain.model.Difficulty
import com.todok.app.domain.model.Passage
import com.todok.app.domain.model.PassageCategory
import com.todok.app.domain.repository.PassageRepository
import com.todok.app.domain.repository.UserRepository
import com.todok.app.navigation.Routes
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class ReadDetailViewModel @Inject constructor(
    handle: SavedStateHandle,
    private val passages: PassageRepository,
    private val users: UserRepository,
) : BaseViewModel() {
    private val passageId = handle.toRoute<Routes.PassageDetail>().passageId

    private val _passage = MutableStateFlow<Load<Passage>>(Load.Loading)
    val passage: StateFlow<Load<Passage>> = _passage.asStateFlow()
    private val _uploadLeft = MutableStateFlow<Int?>(null)
    val uploadLeft: StateFlow<Int?> = _uploadLeft.asStateFlow()

    init { load() }

    fun load() {
        _passage.value = Load.Loading
        viewModelScope.launch {
            _passage.value = loadCatching { passages.passage(passageId) }
            runCatching { _uploadLeft.value = users.me().quota.uploadLeft }
        }
    }
}

/** R2 글 상세 (연결 화면) */
@Composable
fun ReadDetailScreen(onBack: () -> Unit, onStart: () -> Unit, vm: ReadDetailViewModel = hiltViewModel()) {
    val passage by vm.passage.collectAsStateWithLifecycle()
    val uploadLeft by vm.uploadLeft.collectAsStateWithLifecycle()
    ReadDetailContent(passage, uploadLeft, onBack, onStart, vm::load)
}

/** "작가 - 「책」" 형태의 제목을 책 이름과 지은이로 나눈다. 형식이 아니면 제목 그대로, 지은이는 출처. */
internal fun Passage.bookTitle() = title.substringAfter(" - ", title).removeSurrounding("「", "」")
private fun Passage.author() = if (" - " in title) title.substringBefore(" - ").trim() else ""

private fun approxTime(sec: Int) = if (sec < 60) "약 ${sec}초" else "약 ${(sec + 30) / 60}분"

/**
 * R2 글 상세. 568 폭 프레임 값을 1.379 로 나눠 412 폭 기준으로 옮겼다.
 * 가운데: 표지 + 제목 · 지은이 · 태그, 그 아래 본문 카드(출처 포함). 아래: 안내 문구 + [낭독하러 가기].
 */
@Composable
fun ReadDetailContent(
    state: Load<Passage>,
    uploadLeft: Int?,
    onBack: () -> Unit,
    onStart: () -> Unit,
    onRetry: () -> Unit,
) {
    StatusBarIcons(light = false)
    val topInset = maxOf(44.dp, WindowInsets.statusBars.asPaddingValues().calculateTopPadding())
    val navInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    BoxWithConstraints(Modifier.fillMaxSize().background(Color.White)) {
        // 피그마 프레임(R2 글 상세, 619:31232, 높이 955) 대비 이 화면의 높이 비율. 위치와 크기를 모두 이 비율로 줄이거나 늘려서
        // 기종이 달라도 피그마와 같은 비율의 자리에 나오게 한다. (표지 위쪽 y = 101.9, 본문 카드 높이 = 484.2 가 피그마 값)
        val k = maxHeight.value / 955f
        Column(Modifier.fillMaxSize().padding(top = topInset)) {
            TitleBar("낭독", onBack)
            when (state) {
                Load.Loading -> LoadingBox()
                is Load.Error -> ErrorBox(state.message, onRetry)
                is Load.Success -> {
                    val p = state.data
                    // 책 머리(표지 · 제목 · 지은이)와 본문 카드는 화면 높이 비율대로 자리를 잡는다.
                    //  - 표지 위쪽은 화면 높이의 101.9/955 지점 (상태바 · 제목 바 높이는 기기마다 달라서 그만큼을 빼고 빈칸을 둔다)
                    //  - 그 아래 표지 · 글자 · 카드는 같은 비율(k)로 크기도 줄이거나 늘린다
                    // 본문이 길면 본문 카드 "안에서만" 스크롤되고, 스크롤바도 카드 안에만 보인다.
                    Column(Modifier.weight(1f).fillMaxWidth()) {
                        Spacer(Modifier.height(((101.9f * k) - topInset.value - 44f).coerceAtLeast(0f).dp))
                        val base = LocalDensity.current
                        CompositionLocalProvider(LocalDensity provides Density(base.density * k, base.fontScale)) {
                            Column(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 20.dp)) {
                                BookInfo(p)
                                Spacer(Modifier.height(15.dp))
                                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
                                    ScriptCard(p, Modifier.fillMaxWidth().heightIn(max = 484.2.dp)) // 피그마 카드 높이 484.2
                                }
                                Spacer(Modifier.height(12.dp))
                            }
                        }
                    }
                    Column(Modifier.fillMaxWidth().padding(bottom = navInset + 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.Bottom) {
                            Text("천천히, 나만의 속도로 읽어보세요", style = TodokText.Hint12Regular, color = TodokColors.G5)
                            if (uploadLeft != null) {
                                Text("(남은 횟수 ${uploadLeft}회)", style = TodokText.Hint12SemiBold, color = TodokColors.CoralPrimary)
                            }
                        }
                        Spacer(Modifier.height(15.dp))
                        CoralButton("낭독하러 가기", onStart, Modifier.padding(horizontal = 20.dp).fillMaxWidth())
                    }
                }
            }
        }
        NavBarScrim() // 피그마 Navigation bar 의 회색 그라데이션
    }
}

/** Header/BookInfo: 표지 87×133 + (제목 20 · 지은이 13) + 태그 */
@Composable
private fun BookInfo(p: Passage) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
        PassageCover(p, 87.dp, 133.dp)
        Column(Modifier.weight(1f).height(124.dp)) {
            Column(Modifier.height(103.dp)) {
                // 제목은 표지 옆 왼쪽 정렬(아래 태그 칩과 같은 x), 최대 두 줄(넘치면 글자 크기를 줄여 맞춘다). 아래에는 지은이 이름만.
                com.todok.app.core.designsystem.FitText(
                    p.bookTitle(), TodokText.BookTitle, TodokColors.Ink, Modifier.fillMaxWidth(),
                    maxLines = 2, textAlign = androidx.compose.ui.text.style.TextAlign.Start, minSp = 12f, shrinkWhenWrapped = true,
                )
                if (p.author().isNotBlank()) Text(p.author(), style = TodokText.BookAuthor, color = TodokColors.G5, textAlign = androidx.compose.ui.text.style.TextAlign.Start, modifier = Modifier.fillMaxWidth())
            }
            Spacer(Modifier.height(1.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Tag(p.category.tabLabel())
                Tag(approxTime(p.estimatedSec))
            }
        }
    }
}

/**
 * Card/ReadingScript: 본문 + 아래 출처. 안쪽 여백 24/23, 모서리 16, 테두리 #FFDDD0.
 * 카드 높이가 정해져 있고, 본문이 넘치면 본문 부분만 스크롤된다(스크롤바는 본문 오른쪽에만). 출처는 맨 아래에 고정.
 */
@Composable
private fun ScriptCard(p: Passage, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(16.dp)
    val scroll = rememberScrollState()
    Column(
        modifier.clip(shape).background(Color.White).border(1.dp, TodokColors.CoralLight, shape)
            .padding(horizontal = 24.dp, vertical = 23.dp),
    ) {
        Box(Modifier.weight(1f).fillMaxWidth().verticalScrollbar(scroll, endPadding = 0.dp, verticalPadding = 4.dp)) {
            Text(
                p.body, style = TodokText.Script, color = TodokColors.G8,
                modifier = Modifier.verticalScroll(scroll).padding(end = 14.dp), // 오른쪽 14 는 스크롤바 자리
            )
        }
        Spacer(Modifier.height(12.dp))
        Text("출처: ${p.source}", style = TodokText.BookAuthor, color = TodokColors.G5)
    }
}

/** Button/Primary: 코랄 · 높이 58 · 모서리 16 · 글자 17 SemiBold 흰색 */
@Composable
internal fun CoralButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier.height(58.dp).clip(RoundedCornerShape(16.dp)).background(TodokColors.CoralPrimary)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = TodokText.ButtonLarge, color = Color.White, maxLines = 1)
    }
}

/** 흰 바탕 + 살구색 테두리 2 의 보조 버튼 (Button/Primary 의 흰색 변형) */
@Composable
internal fun OutlineButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(16.dp)
    Box(
        modifier.height(58.dp).clip(shape).background(Color.White).border(2.dp, TodokColors.CoralLight, shape)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = TodokText.ButtonLarge, color = TodokColors.Ink, maxLines = 1)
    }
}

@Preview(name = "R2 글 상세", widthDp = 412, heightDp = 955)
@Composable
private fun ReadDetailPreview() = TodokTheme {
    val p = Passage(
        "p", "헤르만 헤세 - 「데미안」",
        "\"새는 알에서 나오려고 투쟁한다.\n알은 세계이다.\n태어나려는 자는 하나의 세계를 깨뜨려야 한다.\"",
        PassageCategory.STORY, Difficulty.HARD, "공유마당", 120, 180, coverRes = R.drawable.cover_demian,
    )
    ReadDetailContent(Load.Success(p), 4, {}, {}, {})
}
