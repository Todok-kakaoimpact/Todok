package com.todok.app.feature.letterbox

import com.todok.app.core.ui.DEBUG_PANELS
import com.todok.app.core.designsystem.TodokToastHost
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
import com.todok.app.core.designsystem.fadeTopEdgeOnScroll
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.layout.requiredSize
import com.todok.app.core.designsystem.TodokModal
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.todok.app.BuildConfig
import com.todok.app.R
import com.todok.app.core.audio.AudioPlayer
import com.todok.app.core.audio.PlaybackState
import com.todok.app.core.designsystem.ErrorBox
import com.todok.app.core.designsystem.LoadingBox
import com.todok.app.core.designsystem.StatusBarIcons
import com.todok.app.core.designsystem.TodokColors
import com.todok.app.core.designsystem.TodokText
import com.todok.app.core.ui.CollectMessages
import com.todok.app.core.ui.Load
import com.todok.app.core.ui.PlaybackViewModel
import com.todok.app.core.ui.SecureScreen
import com.todok.app.core.ui.loadCatching
import com.todok.app.domain.model.BookmarkOwner
import com.todok.app.domain.model.BookmarkedLetter
import com.todok.app.domain.model.ReactionType
import com.todok.app.domain.model.ServiceConfig
import com.todok.app.domain.repository.CommonRepository
import com.todok.app.domain.repository.LetterRepository
import com.todok.app.feature.home.ListenReactionSheet
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.ZoneId
import javax.inject.Inject

@HiltViewModel
class BookmarksViewModel @Inject constructor(
    private val repo: LetterRepository,
    private val common: CommonRepository,
    player: AudioPlayer,
) : PlaybackViewModel(player) {
    private val _items = MutableStateFlow<Load<List<BookmarkedLetter>>>(Load.Loading)
    val items: StateFlow<Load<List<BookmarkedLetter>>> = _items.asStateFlow()
    private val _selected = MutableStateFlow<String?>(null)
    /** 아래 재생 카드에 올라와 있는(들을) 북마크 */
    val selected: StateFlow<String?> = _selected.asStateFlow()
    private val _reactionTypes = MutableStateFlow<List<ReactionType>>(emptyList())
    val reactionTypes: StateFlow<List<ReactionType>> = _reactionTypes.asStateFlow()

    fun reload() {
        viewModelScope.launch {
            _items.value = loadCatching { repo.bookmarks() }
            runCatching { _reactionTypes.value = common.reactionTypes() }
        }
    }

    /** 목록에서 하나를 고르면 재생 카드에 올린다(바로 재생하지는 않는다). 같은 것을 다시 고르면 그대로 둔다. */
    fun select(id: String) {
        if (_selected.value == id) return
        _selected.value = id
        launchCatching {
            val r = repo.open(id)
            player.playUrl(r.streamUrl, autoPlay = false)
        }
    }

    fun clearSelection() { _selected.value = null; pausePlayback() }

    /** 북마크를 해제한다. 해제하면 사라지는 편지는 목록에서도 빠지고, 재생 카드에 올라와 있었다면 고른 상태가 풀리고 재생이 멈춘다. */
    fun unbookmark(id: String) = launchCatching {
        repo.setBookmark(id, false)
        reload()
    }

    fun react(t: ReactionType) {
        val id = _selected.value ?: return
        launchCatching { repo.react(id, t.code); toast("마음을 전했어요 ${t.emoji}") }
    }
}

/** M5 북마크 (연결 화면): 상태는 ViewModel, 그리는 일은 [BookmarksContent] */
@Composable
fun BookmarksScreen(onBack: () -> Unit, vm: BookmarksViewModel = hiltViewModel()) {
    SecureScreen() // 다른 사람의 목소리를 재생하는 화면
    val items by vm.items.collectAsStateWithLifecycle()
    val selected by vm.selected.collectAsStateWithLifecycle()
    val playback by vm.playback.collectAsStateWithLifecycle()
    val types by vm.reactionTypes.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    CollectMessages(vm.messages, snackbar)
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { vm.reload() }
    var tab by rememberSaveable { mutableIntStateOf(0) } // 0 나의 목소리, 1 누군가의 목소리
    var showReaction by remember { mutableStateOf(false) }
    var confirmRemove by remember { mutableStateOf<BookmarkedLetter?>(null) }
    // 디버그 빌드 전용 시연: 북마크가 하나도 없는 화면(M5-03)을 바로 볼 수 있게 한다
    var demoEmpty by rememberSaveable { mutableStateOf(false) }
    val shown: Load<List<BookmarkedLetter>> = if (DEBUG_PANELS && demoEmpty) Load.Success(emptyList()) else items

    // 처음 들어오면 아무것도 고르지 않은 상태다. 사용자가 누른 줄만 재생 카드에 올라온다.
    // 탭을 옮기거나 고른 줄이 목록에서 없어지면 고른 상태를 풀고 재생을 멈춘다.
    val owner = if (tab == 0) BookmarkOwner.MINE else BookmarkOwner.OTHERS
    val inTab = (shown as? Load.Success)?.data?.filter { it.owner == owner }.orEmpty()
    LaunchedEffect(tab, inTab.map { it.id }) {
        if (selected != null && inTab.none { it.id == selected }) vm.clearSelection()
    }

    Box(Modifier.fillMaxSize()) {
        BookmarksContent(
            bookmarks = shown, tab = tab, onTab = { tab = it },
            selectedId = selected, onSelect = vm::select,
            playback = playback, onBack = onBack, onToggle = vm::togglePlay, onSeek = vm::seekTo,
            onReact = { showReaction = true }, onRetry = vm::reload,
            // 해제하면 편지가 바로 사라지는 경우에만 먼저 안내한다
            onRemove = { b -> if (b.disappearsOnRemove) confirmRemove = b else vm.unbookmark(b.id) },
        )
        TodokToastHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = 120.dp))
        if (DEBUG_PANELS) {
            Row(Modifier.align(Alignment.TopCenter).padding(top = 94.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("실제" to false, "비어 있음" to true).forEach { (label, v) ->
                    Text(
                        label, style = TodokText.Hint12Regular, maxLines = 1,
                        color = if (demoEmpty == v) Color.White else Color(0xFF333333),
                        modifier = Modifier.clip(RoundedCornerShape(12.dp))
                            .background(if (demoEmpty == v) Color(0xFF444444) else Color(0xCCFFFFFF))
                            .clickable { demoEmpty = v }
                            .padding(horizontal = 9.dp, vertical = 3.dp),
                    )
                }
            }
        }
    }
    confirmRemove?.let { b ->
        TodokModal(
            title = "북마크를 해제할까요?",
            body = "해제하면 이 편지는 사라져요.",
            dismissText = "취소", confirmText = "해제", centered = true,
            onDismiss = { confirmRemove = null },
            onConfirm = { confirmRemove = null; vm.unbookmark(b.id) },
        )
    }
    if (showReaction) ListenReactionSheet(
        types, onPick = { showReaction = false; vm.react(it) }, onDismiss = { showReaction = false },
        title = "보낸 분에게 응원을 보내요",
    )
}

/**
 * M5 북마크. 피그마 412×955 프레임 그대로: 헤더(y=44, 오른쪽에 n / 30) · [나의 목소리 | 누군가의 목소리] 탭(y=112) ·
 * 북마크 목록(y=188, 한 줄 80 · 간격 8) · 재생 카드(y=658) · [응원 보내기](y=781). 비어 있으면 안내 문구.
 * 헤더 아래는 화면 높이 비율(955 기준)로 같이 키우고 줄인다.
 */
@Composable
fun BookmarksContent(
    bookmarks: Load<List<BookmarkedLetter>>,
    tab: Int,
    onTab: (Int) -> Unit,
    selectedId: String?,
    onSelect: (String) -> Unit,
    playback: PlaybackState,
    onBack: () -> Unit,
    onToggle: () -> Unit,
    onSeek: (Long) -> Unit,
    onReact: () -> Unit,
    onRemove: (BookmarkedLetter) -> Unit,
    onRetry: () -> Unit,
) {
    StatusBarIcons(light = false)
    val topInset = maxOf(44.dp, WindowInsets.statusBars.asPaddingValues().calculateTopPadding())
    val all = (bookmarks as? Load.Success)?.data.orEmpty()
    val owner = if (tab == 0) BookmarkOwner.MINE else BookmarkOwner.OTHERS
    val list = all.filter { it.owner == owner }.sortedBy { it.date } // 받은(보낸) 날짜가 오래된 순서로 위에서부터
    val isEmpty = bookmarks is Load.Success && list.isEmpty()

    BoxWithConstraints(
        Modifier.fillMaxSize().background(Color.White)
            .background(Brush.verticalGradient(0.424f to Color.White, 1f to TodokColors.CoralLight)),
    ) {
        val k = maxHeight.value / 955f
        val base = LocalDensity.current
        CompositionLocalProvider(LocalDensity provides Density(base.density * k, base.fontScale)) {
            Box(Modifier.fillMaxSize()) {
                Box(Modifier.offset(y = 112.dp)) { SegmentedTabs(tab, onTab, listOf("나의 목소리", "누군가의 목소리")) }
                when (bookmarks) {
                    Load.Loading -> Box(Modifier.fillMaxSize().padding(top = 188.dp)) { LoadingBox() }
                    is Load.Error -> Box(Modifier.fillMaxSize().padding(top = 188.dp)) { ErrorBox(bookmarks.message, onRetry) }
                    is Load.Success -> if (isEmpty) {
                        // 빈 상태: 목록 자리에서 위로 80 비우고 · 캐릭터 160 · 제목 · 설명
                        Column(Modifier.fillMaxWidth().padding(top = 268.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Image(painterResource(R.drawable.mascot_empty_bookmark), contentDescription = null, modifier = Modifier.size(160.dp))
                            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                Text("아직 저장된 편지가 없어요", style = TodokText.EmptyHeading, color = TodokColors.G8, textAlign = TextAlign.Center)
                                Text("편지를 북마크하면 여기서 다시 들을 수 있어요", style = TodokText.EmptyBody14, color = Color(0xFF787878), textAlign = TextAlign.Center)
                            }
                        }
                    } else {
                        // 목록은 이 칸 안에서만 스크롤된다(재생 카드 위까지). 탭 바로 아래(y=172)에서 시작하고 첫 줄은 16 아래(y=188)에 놓이며,
                        // 스크롤하면 탭 아래 가장자리가 서서히 투명해진다.
                        val listState = rememberLazyListState()
                        LazyColumn(
                            // 재생 카드가 없을 때는 목록을 화면 아래쪽까지 쓴다
                            Modifier.offset(y = 172.dp).fillMaxWidth().height(if (selectedId != null) 478.dp else 716.dp).fadeTopEdgeOnScroll(listState),
                            state = listState,
                            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            items(list, key = { it.id }) { b -> BookmarkRow(b, selected = b.id == selectedId, onRemove = { onRemove(b) }) { onSelect(b.id) } }
                        }
                        // 재생 카드와 응원 보내기 버튼은 사용자가 어떤 줄을 눌렀을 때만 나타난다(처음 들어오면 보이지 않는다)
                        if (selectedId != null) {
                            // 재생 카드(y=658): 흰 바탕 · 모서리 18 · 안쪽 20 · 진행 막대 + 재생 버튼 38
                            Column(
                                Modifier.offset(y = 658.dp).padding(horizontal = 18.dp).fillMaxWidth()
                                    .clip(RoundedCornerShape(18.dp)).background(Color.White).padding(20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                LetterProgress(playback, onSeek)
                                Spacer(Modifier.height(10.dp))
                                SmallPlayButton(playback, onToggle)
                            }
                            // 나의 목소리(내가 보낸 편지)에는 응원 보내기가 없다. 누군가의 목소리에서만 보인다.
                            if (tab == 1) Box(
                                Modifier.align(Alignment.TopCenter).offset(y = 781.dp).width(362.dp).height(58.dp)
                                    .clip(RoundedCornerShape(16.dp)).background(TodokColors.CoralPrimary)
                                    .clickable(role = Role.Button, onClick = onReact),
                                contentAlignment = Alignment.Center,
                            ) { Text("응원 보내기", style = TodokText.ButtonLarge, color = Color.White, maxLines = 1) }
                        }
                    }
                }
            }
        }
        // 헤더는 상태바 바로 아래에 실제 크기 그대로
        Row(
            Modifier.padding(top = topInset).fillMaxWidth().height(48.dp).padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconTap(R.drawable.ic_chevron_left, "뒤로", onBack)
            Spacer(Modifier.width(10.dp))
            Text("북마크", style = TodokText.SheetHeading, color = TodokColors.Ink, maxLines = 1, modifier = Modifier.weight(1f))
            Text("${all.size} / ${ServiceConfig.BOOKMARK_MAX}", style = TodokText.Label13Medium, color = Color(0xFF8C7468), maxLines = 1)
        }
    }
}

/**
 * 북마크 한 줄(List): 높이 80 · 흰 바탕 · 테두리 #EAE9E8 · 모서리 18 · 안쪽 16. 제목 · "11/12 받음" · 오른쪽에 북마크 해제 버튼.
 * 피그마에는 이 자리에 우표(31×37)가 있지만, 우표는 빼고 채워진 북마크 아이콘을 둔다(2026-12-02 결정).
 * TODO(디자인팀): 줄을 누르면 편지 제목 · 보낸 사람 · 내용 · 우표가 모두 보이는 화면(M3처럼)으로 하는 안을 논의 중.
 */
@Composable
private fun BookmarkRow(b: BookmarkedLetter, selected: Boolean, onRemove: () -> Unit, onClick: () -> Unit) {
    val shape = RoundedCornerShape(18.dp)
    val date = b.date.atZone(ZoneId.systemDefault())
    Row(
        Modifier.fillMaxWidth().height(80.dp).clip(shape).background(Color.White)
            // 피그마에는 고른 줄 표시가 없다. 어느 것을 재생 카드에 올렸는지 알 수 있게 테두리만 코랄로 바꾼다.
            .border(1.dp, if (selected) TodokColors.CoralPrimary else TodokColors.G2, shape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(16.dp),
        horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.height(46.dp).weight(1f), verticalArrangement = Arrangement.SpaceBetween) {
            Text(b.title, style = TodokText.Body1SemiBold, color = TodokColors.G8, maxLines = 1)
            // 나의 목소리(내가 보낸 편지)는 "보냄", 누군가의 목소리는 "받음"
            Text("${date.monthValue}/${date.dayOfMonth} ${if (b.owner == BookmarkOwner.MINE) "보냄" else "받음"}", style = TodokText.BookAuthor, color = TodokColors.G4, maxLines = 1)
        }
        // 북마크 해제 버튼: 24 아이콘, 누름 효과는 아이콘을 감싸는 원(지름 40)
        Box(Modifier.size(24.dp), contentAlignment = Alignment.Center) {
            Box(Modifier.requiredSize(40.dp).clip(CircleShape).clickable(role = Role.Button, onClickLabel = "북마크 해제", onClick = onRemove))
            Image(painterResource(R.drawable.ic_bookmark_filled), contentDescription = "북마크 해제")
        }
    }
}

/** 재생 카드의 작은 재생 버튼: 지름 38 · #FF7D5E 단색 */
@Composable
internal fun SmallPlayButton(pb: PlaybackState, onToggle: () -> Unit, enabled: Boolean = true) {
    // 아직 아무것도 고르지 않았으면(enabled = false) 흐리게 보이고 눌러도 아무 일이 없다
    Box(
        Modifier.size(38.dp).clip(CircleShape).background(TodokColors.CoralPrimary.copy(alpha = if (enabled) 1f else 0.4f))
            .clickable(enabled = enabled, role = Role.Button, onClickLabel = if (pb.isPlaying) "일시정지" else "재생", onClick = onToggle),
        contentAlignment = Alignment.Center,
    ) {
        when {
            pb.failed || pb.isBuffering -> CircularProgressIndicator(Modifier.size(17.dp), color = Color.White, strokeWidth = 2.dp)
            pb.isPlaying -> Row(horizontalArrangement = Arrangement.spacedBy(3.4.dp)) {
                repeat(2) { Box(Modifier.width(4.dp).height(14.7.dp).clip(RoundedCornerShape(2.dp)).background(Color.White)) }
            }
            else -> Image(painterResource(R.drawable.ic_play_white), contentDescription = null, modifier = Modifier.size(19.2.dp))
        }
    }
}
