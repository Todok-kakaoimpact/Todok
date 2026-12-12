package com.todok.app.feature.letterbox

import com.todok.app.core.ui.DEBUG_PANELS
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.Dp
import com.todok.app.core.designsystem.fadeTopEdge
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.todok.app.BuildConfig
import com.todok.app.R
import com.todok.app.core.designsystem.ErrorBox
import com.todok.app.core.designsystem.FrostedBox
import com.todok.app.core.designsystem.StampArt
import com.todok.app.core.designsystem.LoadingBox
import com.todok.app.core.designsystem.StatusBarIcons
import com.todok.app.core.designsystem.TutorialOverlay
import com.todok.app.core.designsystem.TutorialStep
import com.todok.app.core.designsystem.TutorialTargets
import com.todok.app.core.designsystem.tutorialTarget
import com.todok.app.core.designsystem.TodokColors
import com.todok.app.core.designsystem.TodokModal
import com.todok.app.core.designsystem.TodokText
import com.todok.app.core.designsystem.gnbTotalHeight
import com.todok.app.domain.model.ServiceConfig
import com.todok.app.core.ui.BaseViewModel
import com.todok.app.core.ui.Load
import com.todok.app.core.ui.agoText
import com.todok.app.core.ui.loadCatching
import com.todok.app.core.ui.remainingText
import com.todok.app.core.ui.remainingDetailText
import com.todok.app.domain.model.ContentStatus
import com.todok.app.domain.model.LetterRequest
import com.todok.app.domain.model.LetterRequestList
import com.todok.app.domain.model.MailLetter
import com.todok.app.domain.model.Mailbox
import com.todok.app.domain.model.MyLetterRequest
import com.todok.app.domain.repository.LetterRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.Instant
import javax.inject.Inject

@HiltViewModel
class LetterboxViewModel @Inject constructor(
    private val repo: LetterRepository,
    private val notifications: com.todok.app.domain.repository.NotificationRepository,
    private val handle: androidx.lifecycle.SavedStateHandle,
    seen: com.todok.app.core.session.LetterSeenStore,
    val tutorial: com.todok.app.core.session.TutorialStore,
) : BaseViewModel() {
    // 편지함에 들어오면(홈의 "편지가 도착했어요"를 눌러 온 경우도 같다) 지금까지 온 편지는 확인한 것으로 본다 → 홈의 알림이 사라진다
    init { seen.markSeen() }

    /** 다른 화면(보낸 편지의 "편지 요청함 보기")이 부탁한 탭. 0 받은 편지함, 1 편지 요청함. 적용하면 비운다. */
    val tabRequest: StateFlow<Int?> = handle.getStateFlow<Int?>("tabRequest", null)
    fun consumeTabRequest() { handle["tabRequest"] = null }

    private val _hasUnreadNoti = MutableStateFlow(false)
    /** 안 읽은 알림이 있으면 벨에 점(홈과 같다) */
    val hasUnreadNoti: StateFlow<Boolean> = _hasUnreadNoti.asStateFlow()

    private val _mailbox = MutableStateFlow<Load<Mailbox>>(Load.Loading)
    val mailbox: StateFlow<Load<Mailbox>> = _mailbox.asStateFlow()
    private val _requests = MutableStateFlow<Load<LetterRequestList>>(Load.Loading)
    val requests: StateFlow<Load<LetterRequestList>> = _requests.asStateFlow()
    private val _stamps = MutableStateFlow<Map<String, com.todok.app.domain.model.Stamp>>(emptyMap())
    val stamps: StateFlow<Map<String, com.todok.app.domain.model.Stamp>> = _stamps.asStateFlow()
    private val _pending = MutableStateFlow<MyLetterRequest?>(null)
    /** 내가 올린 요청 중 아직 답변을 기다리는 가장 최근 것 (위쪽 "답변을 기다리는 중이에요" 카드) */
    val pending: StateFlow<MyLetterRequest?> = _pending.asStateFlow()
    private val _completion = MutableStateFlow<MyLetterRequest?>(null)
    /** 답장을 정원(3명)만큼 다 받았는데 아직 안내 팝업을 안 본 내 요청. 있으면 팝업을 띄운다. */
    val completion: StateFlow<MyLetterRequest?> = _completion.asStateFlow()

    /** 팝업을 봤다고 기록한다(다시 뜨지 않도록) */
    fun ackCompletion(id: String) {
        _completion.value = null
        launchCatching { repo.ackRequestCompletion(id) }
    }

    /** 탭에 들어올 때마다 새로고침 (새 편지 · 마감 시간 반영) */
    fun refresh() {
        viewModelScope.launch {
            if (_mailbox.value !is Load.Success) _mailbox.value = Load.Loading
            _mailbox.value = loadCatching { repo.mailbox() }
            _requests.value = loadCatching { repo.requests() }
            runCatching { _hasUnreadNoti.value = notifications.notifications().any { !it.read } }
            runCatching { _stamps.value = repo.stamps().associateBy { it.id } }
            runCatching {
                val mine = repo.myRequests()
                // 답장을 기다리는 중인 것만 위쪽 카드에 보인다(3명 다 받아 끝난 요청은 제외 → 24시간 마감도 멈춘 상태)
                _pending.value = mine
                    .filter { it.status == ContentStatus.PUBLISHED || it.status == ContentStatus.REVIEWING }
                    .maxByOrNull { it.postedAt ?: Instant.EPOCH }
                _completion.value = mine.firstOrNull { it.status == ContentStatus.COMPLETED && !it.completionAcknowledged }
            }
        }
    }
}

/** 열어 본 편지의 남은 시간이 이보다 짧으면 "마감 임박" 카드(코랄 바탕)로 보여 준다 */
private val UrgentWithin: Duration = Duration.ofHours(3)

internal val CardYellow = Color(0xFFFFF0B6)
internal val CardYellowBorder = Color(0xFFFFE28A)
private val HourglassOrange = Color(0xFFEF662A)

/** 목록에 그릴 카드 한 장 (받은 편지와 요청을 같은 모양으로 보여 준다) */
private data class CardUi(val id: String, val title: String, val time: String, val urgent: Boolean, val stampId: String? = null, val read: Boolean = false)

private fun MailLetter.toCard(now: Instant = Instant.now()): CardUi {
    val exp = expiresAt
    val stamp = stampId.takeIf { it.isNotBlank() }
    return when {
        bookmarked -> CardUi(id, title, "북마크 보관 중", urgent = false, stampId = stamp, read = opened)
        opened && exp != null -> CardUi(id, title, exp.remainingText(now), urgent = Duration.between(now, exp) <= UrgentWithin, stampId = stamp, read = true)
        else -> CardUi(id, title, receivedAt.agoText(now), urgent = false, stampId = stamp)
    }
}

private fun LetterRequest.toCard(urgent: Boolean, now: Instant = Instant.now()) =
    if (urgent) CardUi(id, title, closesAt.remainingText(now), true) else CardUi(id, title, postedAt.agoText(now), false)

/** LT-00 편지함 (연결 화면): 상태는 ViewModel, 그리는 일은 [LetterboxContent] */
@Composable
fun LetterboxScreen(
    onOpenLetter: (String) -> Unit,
    onCompose: () -> Unit,
    onOpenRequest: (String) -> Unit,
    onSent: () -> Unit,
    onMyRequests: () -> Unit,
    onBookmarks: () -> Unit,
    onNotifications: () -> Unit = {}, // 알림(N1)으로 간다
    vm: LetterboxViewModel = hiltViewModel(),
) {
    val tutorialTargets = remember { TutorialTargets() }
    val mailbox by vm.mailbox.collectAsStateWithLifecycle()
    val requests by vm.requests.collectAsStateWithLifecycle()
    val pending by vm.pending.collectAsStateWithLifecycle()
    val completion by vm.completion.collectAsStateWithLifecycle()
    val tutorialOn = vm.tutorial.letterboxPending && completion == null
    val hasUnreadNoti by vm.hasUnreadNoti.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableIntStateOf(0) } // 0 받은 편지함, 1 편지 요청함
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { vm.refresh() }
    val tabRequest by vm.tabRequest.collectAsStateWithLifecycle()
    LaunchedEffect(tabRequest) { tabRequest?.let { tab = it; vm.consumeTabRequest() } }

    // 내가 올린 요청이 답장을 3명까지 다 받으면 알려 주는 팝업. 끝나면 요청함에서도 내려가고 24시간 마감은 멈춘다.
    completion?.let { done ->
        TodokModal(
            title = "답장을 모두 받았어요",
            body = "「${done.title}」에\n${ServiceConfig.REQUEST_REPLY_MAX}명이 음성 편지를 보냈어요.\n받은 편지함에서 들어보세요.",
            dismissText = "나중에", confirmText = "편지 듣기",
            onDismiss = { vm.ackCompletion(done.id) },
            onConfirm = { vm.ackCompletion(done.id); tab = 0 },
        )
    }

    // 디버그 빌드 전용 시연: 비어 있는 화면(M1-02 받은 편지함 / M1-04 편지 요청함)을 바로 볼 수 있게 한다
    var demo by rememberSaveable { mutableIntStateOf(0) } // 0 실제 데이터, 1 받은 편지함 비움, 2 요청함 비움
    val shownMailbox = if (DEBUG_PANELS && demo == 1) Load.Success(Mailbox(0, emptyList())) else mailbox
    val shownRequests = if (DEBUG_PANELS && demo == 2) Load.Success(LetterRequestList(emptyList(), emptyList())) else requests

    Box(Modifier.fillMaxSize()) {
        LetterboxContent(
            tab = tab, onTab = { tab = it },
            mailbox = shownMailbox, requests = shownRequests, pending = pending,
            onOpenLetter = onOpenLetter, onOpenRequest = onOpenRequest,
            onCompose = onCompose, onSent = onSent, onBookmarks = onBookmarks, onNotifications = onNotifications,
            onPending = onMyRequests, onRetry = vm::refresh, hasUnreadNoti = hasUnreadNoti,
            targets = tutorialTargets,
        )
        if (tutorialOn) {
            TutorialOverlay(
                targets = tutorialTargets, lastLabel = "시작하기", onFinish = vm.tutorial::finishLetterbox,
                steps = listOf(
                    TutorialStep("compose", "듣고 싶은 말을 부탁해요", "요청을 올리면 최대 3명이 목소리로 답장해 줘요"),
                    TutorialStep("tabInbox", "도착한 편지를 들어요", "답장으로 온 편지를 여기서 열어 들어요. 안 읽은 편지는 최대 5통까지예요"),
                    TutorialStep("tabRequests", "다른 사람의 부탁에 답해요", "다른 사람이 올린 요청을 읽고 내 목소리로 답장할 수 있어요"),
                    TutorialStep("bookmarks", "마음에 든 편지는 간직해요", "북마크한 편지는 사라지지 않고 언제든 다시 들을 수 있어요"),
                    TutorialStep("sent", "내가 보낸 편지를 확인해요", "답장한 편지와 요청한 편지를 여기서 볼 수 있어요"),
                ),
            )
        }
        if (DEBUG_PANELS && !tutorialOn) {
            Row(
                Modifier.align(Alignment.TopCenter).padding(top = 150.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                listOf("실제", "받은 비움", "요청 비움").forEachIndexed { i, label ->
                    Text(
                        label, style = TodokText.BarButton, maxLines = 1,
                        color = if (demo == i) Color.White else Color(0xFF333333),
                        modifier = Modifier.clip(RoundedCornerShape(14.dp))
                            .background(if (demo == i) Color(0xFF444444) else Color(0xCCFFFFFF))
                            .clickable { demo = i; if (i == 1) tab = 0 else if (i == 2) tab = 1 }
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                }
            }
        }
    }
}

/**
 * M1 편지함. 피그마 412×955 프레임 그대로.
 * 위: 어두운 노을 사진 배경 + 우체통(캐릭터) + 상단 바(로고 · 보낸 편지 · 북마크함 · 알림) + 답변 대기 카드.
 * 아래: 흰 시트(위쪽 모서리 32) 안에 [편지함 · 요청하기] · 받은 편지함/편지 요청함 탭 · 2열 카드 목록(여기만 스크롤).
 * 시트 위치와 우체통은 화면 높이 비율(955 기준)로 놓아 기종이 달라도 같은 비율이 나온다.
 */
@Composable
fun LetterboxContent(
    tab: Int,
    onTab: (Int) -> Unit,
    mailbox: Load<Mailbox>,
    requests: Load<LetterRequestList>,
    pending: MyLetterRequest?,
    onOpenLetter: (String) -> Unit,
    onOpenRequest: (String) -> Unit,
    onCompose: () -> Unit,
    onSent: () -> Unit,
    onBookmarks: () -> Unit,
    onNotifications: () -> Unit,
    onPending: () -> Unit,
    onRetry: () -> Unit,
    hasUnreadNoti: Boolean = false,
    targets: TutorialTargets = remember { TutorialTargets() },
) {
    StatusBarIcons(light = true) // 어두운 노을 사진 위라 상태바 아이콘은 흰색
    val topInset = maxOf(44.dp, WindowInsets.statusBars.asPaddingValues().calculateTopPadding())

    // 지금 탭에 보여 줄 카드들
    val now = Instant.now()
    val cards: Load<List<CardUi>> = if (tab == 0) {
        when (mailbox) {
            Load.Loading -> Load.Loading
            is Load.Error -> Load.Error(mailbox.message)
            is Load.Success -> Load.Success(mailbox.data.letters.map { it.toCard(now) }.sortedByDescending { it.urgent })
        }
    } else {
        when (requests) {
            Load.Loading -> Load.Loading
            is Load.Error -> Load.Error(requests.message)
            is Load.Success -> {
                // 서버의 items 에는 마감 임박 요청도 같이 들어 있으므로, 같은 요청이 두 번 나오지 않게 임박 쪽에 한 번만 둔다
                // (같은 key 가 두 번 쓰이면 목록이 비정상 종료된다)
                val urgentIds = requests.data.urgent.map { it.id }.toSet()
                Load.Success(
                    requests.data.urgent.map { it.toCard(true, now) } +
                        requests.data.items.filter { it.id !in urgentIds }.map { it.toCard(false, now) },
                )
            }
        }
    }
    val isEmpty = cards is Load.Success && cards.data.isEmpty()

    BoxWithConstraints(Modifier.fillMaxSize().background(Color.White)) {
        val screenWidth = maxWidth
        val screenHeight = maxHeight
        val k = screenHeight.value / 955f
        val bg = if (isEmpty) R.drawable.bg_letterbox_empty else R.drawable.bg_letterbox

        Image(painterResource(bg), contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        // 상태바 가독성용 위쪽 그라데이션: #772D2D 40% → 투명, 높이 110
        Box(
            Modifier.fillMaxWidth().height(110.dp)
                .background(Brush.verticalGradient(listOf(Color(0xFF772D2D).copy(alpha = 0.4f), Color(0x00772D2D)))),
        )

        // 우체통과 안의 캐릭터: 배경 사진처럼 화면 높이 비율(k)로 크기와 위치를 같이 줄이거나 늘린다
        val base = LocalDensity.current
        CompositionLocalProvider(LocalDensity provides Density(base.density * k, base.fontScale)) {
            Box(Modifier.fillMaxSize()) {
                Image(
                    painterResource(R.drawable.mailbox_body), contentDescription = null,
                    modifier = Modifier.align(Alignment.TopCenter).offset(y = 166.dp).size(178.dp, 221.dp),
                    contentScale = ContentScale.Crop,
                )
                Image(
                    painterResource(R.drawable.mascot_mailbox), contentDescription = null,
                    modifier = Modifier.align(Alignment.TopCenter).offset(y = 199.dp).size(112.dp, 126.dp),
                    contentScale = ContentScale.Crop,
                )
            }
        }

        // 상단 바 (피그마 y=41) + 답변 대기 카드 (y=95)
        Column(Modifier.fillMaxSize().padding(top = topInset - 3.dp)) {
            TopBar(onSent, onBookmarks, onNotifications, hasUnreadNoti, targets)
            if (pending != null) {
                Spacer(Modifier.height(10.dp))
                PendingCard(pending, bg, screenWidth, screenHeight, onPending)
            }
        }

        // 아래 흰 시트: 위쪽이 피그마 y=354 지점(화면 높이 비율)에서 시작해 화면 맨 아래까지
        val sheetTop = (354f * k).dp
        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(screenHeight - sheetTop)
                .clip(RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp))
                .background(Color.White)
                .border(BorderStroke(1.dp, TodokColors.G3), RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)),
        ) {
            Spacer(Modifier.height(16.dp))
            // 안 읽은 편지 개수(최대 5): 받은 편지를 불러왔을 때만 제목 옆에 연하게 보여 준다
            val unreadCount = (mailbox as? Load.Success)?.data?.letters?.count { !it.opened }
            SheetHeader(onCompose, unreadCount, targets)
            Spacer(Modifier.height(20.dp))
            // 튜토리얼이 두 탭을 따로 가리킬 수 있도록, 탭 바 전체 위치에서 왼쪽 · 오른쪽 칸 위치를 계산해 등록한다
            val tabDensity = LocalDensity.current
            Box(
                Modifier.onGloballyPositioned { c ->
                    val r = c.boundsInRoot()
                    with(tabDensity) {
                        val left = r.left + 26.dp.toPx(); val right = r.right - 26.dp.toPx()
                        val slot = (right - left - 8.dp.toPx()) / 2f
                        val top = r.top + 8.dp.toPx(); val bottom = r.bottom - 8.dp.toPx()
                        targets.rects["tabInbox"] = androidx.compose.ui.geometry.Rect(left, top, left + slot, bottom)
                        targets.rects["tabRequests"] = androidx.compose.ui.geometry.Rect(right - slot, top, right, bottom)
                    }
                },
            ) { SegmentedTabs(tab, onTab) }
            // 탭 아래 흰 여백(피그마 17) = 고정 8 + 목록 안쪽 위 9. 카드는 이 영역 안에서만 스크롤되고 위 경계에서 서서히 투명해진다.
            Spacer(Modifier.height(0.dp))
            when (cards) {
                Load.Loading -> LoadingBox()
                is Load.Error -> ErrorBox(cards.message, onRetry)
                is Load.Success -> if (cards.data.isEmpty()) {
                    if (tab == 0) EmptyLetters(R.drawable.mascot_empty_letter, "아직 받은 편지가 없어요", "듣고 싶은 말을 요청해 볼까요?")
                    else EmptyLetters(R.drawable.mascot_empty_listen, "아직 편지를 기다리는 중이에요", "누군가 목소리를 부탁하면 여기에서 알려드릴게요")
                } else {
                    // 스크롤한 만큼 위쪽 흐림을 키운다(스크롤 전에는 첫 카드 온전, 약 40dp 올리면 최대). 청취 리스트와 같은 방식.
                    val gridState = rememberLazyGridState()
                    val fullFadePx = with(LocalDensity.current) { 56.dp.toPx() }
                    val fadeStrength = remember {
                        derivedStateOf {
                            if (gridState.firstVisibleItemIndex > 0) 1f
                            else (gridState.firstVisibleItemScrollOffset / fullFadePx).coerceIn(0f, 1f)
                        }
                    }
                    LazyVerticalGrid(
                        state = gridState,
                        columns = GridCells.Fixed(2),
                        modifier = Modifier.fillMaxSize().fadeTopEdge(56.dp) { fadeStrength.value },
                        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 17.dp, bottom = gnbTotalHeight() + 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(20.dp),
                        verticalArrangement = Arrangement.spacedBy(17.dp),
                    ) {
                        items(cards.data, key = { it.id }) { c ->
                            LetterCard(c) {
                                when {
                                    tab == 0 -> onOpenLetter(c.id)
                                    c.id == pending?.id -> onPending() // 내가 올린 요청은 답장하는 화면이 아니라 내 요청으로
                                    else -> onOpenRequest(c.id)
                                }
                            }
                        }
                        item(span = { GridItemSpan(2) }) { Spacer(Modifier.height(1.dp)) }
                    }
                }
            }
        }
    }
}


/** 상단 바(Bar_letter): 로고 · [보낸 편지] [북마크함] 알약 · 알림 벨. 높이 44, 좌우 18 */
@Composable
private fun TopBar(
    onSent: () -> Unit, onBookmarks: () -> Unit, onNotifications: () -> Unit, hasUnread: Boolean = false,
    targets: TutorialTargets = TutorialTargets(),
) {
    Row(
        Modifier.fillMaxWidth().height(44.dp).padding(horizontal = 18.dp),
        horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically,
    ) {
        Image(painterResource(R.drawable.ic_todok_logo), contentDescription = "토독")
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinePill("내 편지 관리", R.drawable.ic_send_white, onSent, Modifier.tutorialTarget(targets, "sent"))
            OutlinePill("북마크함", R.drawable.ic_bookmark_white, onBookmarks, Modifier.tutorialTarget(targets, "bookmarks"))
            Box(
                Modifier.size(30.dp).clip(androidx.compose.foundation.shape.CircleShape).clickable(role = Role.Button, onClickLabel = "알림", onClick = onNotifications),
                contentAlignment = Alignment.Center,
            ) {
                Image(painterResource(R.drawable.ic_bell), contentDescription = "알림")
                if (hasUnread) Box(
                    Modifier.align(Alignment.TopEnd).padding(top = 3.dp, end = 3.dp).size(8.dp)
                        .clip(androidx.compose.foundation.shape.CircleShape).background(TodokColors.CoralPrimary),
                )
            }
        }
    }
}

@Composable
private fun OutlinePill(label: String, icon: Int, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(20.dp)
    Row(
        modifier.height(36.dp).clip(shape).border(1.dp, Color.White, shape)
            .clickable(role = Role.Button, onClick = onClick).padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        Image(painterResource(icon), contentDescription = null, modifier = Modifier.size(18.dp))
        Text(label, style = TodokText.BarButton, color = Color.White, maxLines = 1)
    }
}

/** 답변 대기 카드(Widget_2): 흐린 배경 + 흰색 50%. "답변을 기다리는 중이에요 / 내 요청 제목 … 몇 분 전" */
@Composable
private fun PendingCard(p: MyLetterRequest, bg: Int, w: androidx.compose.ui.unit.Dp, h: androidx.compose.ui.unit.Dp, onClick: () -> Unit) {
    FrostedBox(
        bg = bg, screenWidth = w, screenHeight = h, shape = RoundedCornerShape(28.dp),
        modifier = Modifier.padding(horizontal = 18.dp).fillMaxWidth(),
    ) {
        // 누름 효과가 카드 모양(모서리 28)대로 나오도록 clickable 을 둥글게 잘린 상자 "안쪽"에 둔다
        Row(
            Modifier.fillMaxWidth().clickable(role = Role.Button, onClickLabel = "내 요청 보기", onClick = onClick)
                .padding(horizontal = 18.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                val reviewing = p.status == com.todok.app.domain.model.ContentStatus.REVIEWING
                Text(if (reviewing) "검수 중이에요" else "답변을 기다리는 중이에요 (${p.replyCount}/${ServiceConfig.REQUEST_REPLY_MAX})", style = TodokText.WidgetSub, color = Color(0xFF999999), maxLines = 1)
                Text(p.title, style = TodokText.WidgetTitle, color = TodokColors.G7, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            // 검수 중이면 "검수 중", 검수를 통과했으면 통과한 시각부터 24시간의 남은 시간
            Text(
                if (p.status == com.todok.app.domain.model.ContentStatus.REVIEWING) "검수 중" else p.closesAt?.remainingDetailText() ?: p.postedAt?.agoText().orEmpty(),
                style = TodokText.WidgetSub, color = Color(0xFF999999), maxLines = 1)
        }
    }
}

/** 시트 맨 위: 제목 "편지함" + 코랄 [+ 요청하기] 알약 */
@Composable
private fun SheetHeader(onCompose: () -> Unit, unreadCount: Int? = null, targets: TutorialTargets = TutorialTargets()) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("편지함", style = TodokText.SheetHeading, color = Color.Black)
            // 안 읽은 편지 n/5 (연한 회색). 서버는 안 읽은 편지를 최대 5개까지만 보관한다.
            if (unreadCount != null) Text("$unreadCount/${ServiceConfig.UNREAD_LETTER_MAX}", style = TodokText.Label13Medium, color = TodokColors.G4, maxLines = 1)
        }
        Row(
            Modifier.tutorialTarget(targets, "compose").clip(RoundedCornerShape(20.dp)).background(TodokColors.CoralPrimary)
                .clickable(role = Role.Button, onClick = onCompose).padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            Image(painterResource(R.drawable.ic_plus_white), contentDescription = null, modifier = Modifier.size(14.dp))
            Text("요청하기", style = TodokText.BarButton, color = Color.White, maxLines = 1)
        }
    }
}

/** 받은 편지함 | 편지 요청함: 회색 바탕(#F5F4F2, 모서리 48, 안쪽 8) 안에서 선택된 쪽이 흰 알약(모서리 22) */
@Composable
internal fun SegmentedTabs(selected: Int, onSelect: (Int) -> Unit, labels: List<String> = listOf("받은 편지함", "편지 요청함")) {
    Box(Modifier.padding(horizontal = 18.dp).fillMaxWidth().clip(RoundedCornerShape(48.dp)).background(Color(0xFFF5F4F2)).padding(8.dp)) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val gap = 8.dp
            val slot = (maxWidth - gap) / 2
            // 한 덩어리 물방울이 통째로 이동: 머리(앞)는 알약 끝처럼 둥글고, 꼬리(뒤)는 가늘어지며 따라온다.
            // 꼬리도 출발 칸 가운데에 머물지 않고 머리를 따라 같은 방향으로 곧바로 밀려 나간다.
            val p by animateFloatAsState(if (selected == 1) 1f else 0f, tween(320, easing = LinearEasing), label = "pill")
            val q = if (selected == 1) p else 1f - p            // 지금 가는 방향 기준 진행도 0..1
            val lead = 1f - (1f - q) * (1f - q)                 // 머리: 먼저 나가 감속
            val trail = Math.pow(lead.toDouble(), 1.6).toFloat() // 꼬리: 머리를 바짝 따라옴(살짝 늦게)
            Canvas(Modifier.fillMaxWidth().height(44.dp)) {
                val w = size.width; val h = size.height
                val sl = slot.toPx(); val d = sl + gap.toPx()
                val mirror = selected == 0
                fun fx(x: Float) = if (mirror) w - x else x
                val xL = sl + d * lead
                val xT = d * trail
                val cy = h / 2f
                val r = h / 2f
                val tr = r * (1f - 0.68f * kotlin.math.sin(Math.PI.toFloat() * q))
                val hx = xL - r
                val tx = xT + tr
                val len = (hx - tx).coerceAtLeast(1f)
                val path = Path().apply {
                    moveTo(fx(hx), cy - r)
                    cubicTo(fx(hx + r * 0.5523f), cy - r, fx(hx + r), cy - r * 0.5523f, fx(hx + r), cy)
                    cubicTo(fx(hx + r), cy + r * 0.5523f, fx(hx + r * 0.5523f), cy + r, fx(hx), cy + r)
                    cubicTo(fx(hx - len * 0.45f), cy + r, fx(tx + len * 0.45f), cy + tr, fx(tx), cy + tr)
                    cubicTo(fx(tx - tr * 0.5523f), cy + tr, fx(tx - tr), cy + tr * 0.5523f, fx(tx - tr), cy)
                    cubicTo(fx(tx - tr), cy - tr * 0.5523f, fx(tx - tr * 0.5523f), cy - tr, fx(tx), cy - tr)
                    cubicTo(fx(tx + len * 0.45f), cy - tr, fx(hx - len * 0.45f), cy - r, fx(hx), cy - r)
                    close()
                }
                drawPath(path, Color.White)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                labels.forEachIndexed { i, label ->
                    val textColor by animateColorAsState(
                        if (i == selected) TodokColors.Ink else TodokColors.G4, tween(220), label = "tabText",
                    )
                    Box(
                        Modifier.weight(1f).height(44.dp).clip(RoundedCornerShape(22.dp))
                            // 누름(리플) 효과 없음: 물방울이 옮겨 가는 움직임만 보인다
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() }, indication = null,
                                role = Role.Tab, onClick = { onSelect(i) },
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(label, style = TodokText.SegTab, color = textColor, maxLines = 1)
                    }
                }
            }
        }
    }
}

/** 편지 카드(Card_letter): 178×110 · 모서리 20 · 테두리 1. 봉투 접힌 선(V 모양) · 제목 · 시간 · 우표. 마감 임박이면 코랄 바탕 + 모래시계 */
@Composable
private fun LetterCard(c: CardUi, onClick: () -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    val lineColor = if (c.urgent) TodokColors.CoralPrimary else TodokColors.G4
    if (c.read && !c.urgent) { ReadLetterCard(c, onClick); return }
    Box(
        Modifier.fillMaxWidth().height(110.dp).clip(shape)
            .background(if (c.urgent) TodokColors.CoralLight else Color.White)
            .border(1.dp, lineColor, shape)
            .clickable(role = Role.Button, onClick = onClick),
    ) {
        // 봉투 접힌 선: 왼쪽 위 → 가운데 아래(24) → 오른쪽 위, 카드 맨 위에서 41 아래
        Canvas(Modifier.fillMaxWidth().padding(top = 41.dp).height(25.dp)) {
            val path = Path().apply {
                moveTo(0f, 0.5.dp.toPx()); lineTo(size.width / 2f, 24.5.dp.toPx()); lineTo(size.width, 0.5.dp.toPx())
            }
            drawPath(path, lineColor, style = Stroke(width = 1.dp.toPx()))
        }
        Column(Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 14.dp), verticalArrangement = Arrangement.SpaceBetween) {
            Text(c.title, style = TodokText.LetterCardTitle, color = TodokColors.G8, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Row(Modifier.fillMaxWidth().height(37.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
                if (c.urgent) {
                    Row(Modifier.padding(bottom = 7.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Image(painterResource(R.drawable.ic_hourglass), contentDescription = null)
                        Text(c.time, style = TodokText.LetterCardTime, color = HourglassOrange, maxLines = 1)
                    }
                } else {
                    Text(c.time, style = TodokText.LetterCardTime, color = TodokColors.G4, maxLines = 1, modifier = Modifier.padding(bottom = 7.dp))
                }
                // 우표 31×37: 받은 편지만 보낸 사람이 붙인 우표가 있다. 편지 요청 카드에는 우표가 없다.
                if (c.stampId != null) StampArt(c.stampId, Modifier.size(31.dp, 37.dp))
            }
        }
    }
}

/** 읽은 편지(Card_recieved · Read): 열린 봉투 — 꺼낸 종이(제목) 위로 앞면이 덮인다. 시간 표기는 일반 카드와 같다 */
@Composable
private fun ReadLetterCard(c: CardUi, onClick: () -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    Box(
        Modifier.fillMaxWidth().height(110.dp).clip(shape).background(TodokColors.G1)
            .border(1.dp, TodokColors.G4, shape).clickable(role = Role.Button, onClick = onClick),
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width; val h = size.height
            val line = Stroke(width = 1.dp.toPx())
            // 뒤쪽 뚜껑(위로 열린 봉우리)
            val flap = Path().apply { moveTo(0f, 24.dp.toPx()); lineTo(w / 2f, 2.dp.toPx()); lineTo(w, 24.dp.toPx()) }
            drawPath(flap, TodokColors.G4, style = line)
            // 꺼낸 종이
            val px = 6.dp.toPx(); val py = 4.dp.toPx(); val pw = w - 12.dp.toPx(); val ph = 93.dp.toPx()
            drawRoundRect(Color.White, Offset(px, py), Size(pw, ph), CornerRadius(10.dp.toPx()))
            drawRoundRect(TodokColors.G2, Offset(px, py), Size(pw, ph), CornerRadius(10.dp.toPx()), style = line)
            // 앞면(V 모양)이 종이 아래쪽을 덮는다
            val front = Path().apply {
                moveTo(0f, 42.dp.toPx()); lineTo(w / 2f, 66.dp.toPx()); lineTo(w, 42.dp.toPx()); lineTo(w, h); lineTo(0f, h); close()
            }
            drawPath(front, TodokColors.G1)
            val v = Path().apply { moveTo(0f, 42.dp.toPx()); lineTo(w / 2f, 66.dp.toPx()); lineTo(w, 42.dp.toPx()) }
            drawPath(v, TodokColors.G4, style = line)
        }
        Text(c.title, style = TodokText.LetterCardTime, color = TodokColors.G4, maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp))
        Row(Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 14.dp), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.SpaceBetween) {
            Text(c.time, style = TodokText.LetterCardTime, color = TodokColors.G4, maxLines = 1, modifier = Modifier.padding(bottom = 7.dp))
            if (c.stampId != null) StampArt(c.stampId, Modifier.size(31.dp, 37.dp))
        }
    }
}

/** 빈 상태: 캐릭터 160 + 제목(22 SemiBold) + 설명(14). 위쪽 여백 20 */
@Composable
private fun EmptyLetters(image: Int, title: String, body: String) {
    Column(Modifier.fillMaxWidth().padding(top = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Image(painterResource(image), contentDescription = null, modifier = Modifier.size(160.dp))
        Spacer(Modifier.height(5.dp))
        Text(title, style = TodokText.EmptyHeading, color = TodokColors.G8, textAlign = TextAlign.Center)
        Spacer(Modifier.height(5.dp))
        Text(body, style = TodokText.EmptyBody14, color = TodokColors.G5, textAlign = TextAlign.Center)
    }
}
