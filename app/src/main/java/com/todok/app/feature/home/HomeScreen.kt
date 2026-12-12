package com.todok.app.feature.home

import com.todok.app.core.ui.DEBUG_PANELS
import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.statusBars
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import com.todok.app.BuildConfig
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.round
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.todok.app.R
import com.todok.app.core.designsystem.StatusBarIcons
import com.todok.app.core.designsystem.TodokColors
import com.todok.app.core.designsystem.TodokModal
import com.todok.app.core.designsystem.TodokText
import com.todok.app.core.designsystem.TodokTheme
import com.todok.app.core.designsystem.tutorialTarget
import com.todok.app.core.ui.BaseViewModel
import com.todok.app.domain.repository.LetterRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject

/** 홈 화면의 세 가지 모습: 새 편지가 있을 때 / 처음 방문 / 편지가 없을 때 (피그마 H1 계열) */
enum class HomeMode { NewLetter, FirstVisit, NoLetter }

/** [loaded]=false 는 아직 서버 확인 전: 기본 모습(편지 없음)을 잠깐 보여 주지 않도록 화면 전체를 가려 둔다. */
data class HomeUiState(val mode: HomeMode = HomeMode.NoLetter, val loaded: Boolean = true, val hasUnreadNotifications: Boolean = false)

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val letters: LetterRepository,
    private val notifications: com.todok.app.domain.repository.NotificationRepository,
    private val seen: com.todok.app.core.session.LetterSeenStore,
    val tutorial: com.todok.app.core.session.TutorialStore,
) : BaseViewModel() {
    // 마지막으로 계산한 모습을 기억해 두었다가, 홈에 다시 들어올 때 바로 그린다
    private val _state = MutableStateFlow(seen.homeHasNew?.let { HomeUiState(if (it) HomeMode.NewLetter else HomeMode.NoLetter) } ?: HomeUiState(loaded = false))
    val state: StateFlow<HomeUiState> = _state.asStateFlow()

    /** 홈에 들어올 때마다 새 편지 여부를 다시 확인한다. */
    fun refresh() {
        launchCatching(onError = { /* 홈은 실패해도 기본(편지 없음) 모습을 유지한다 */ }) {
            // "편지가 도착했어요"는 아직 열지 않았고, 편지함을 마지막으로 확인한 뒤에 도착한 편지가 있을 때만 보인다
            val unread = letters.mailbox().letters.count { !it.opened && it.receivedAt.isAfter(seen.seenAt) }
            // 가입을 막 마친 사람의 첫 홈 진입이면 "처음 오셨군요"(한 번만). 로그아웃 후 재로그인은 해당 없음.
            val first = seen.consumeFirstVisit()
            val mode = when {
                first -> HomeMode.FirstVisit
                unread > 0 -> HomeMode.NewLetter
                else -> HomeMode.NoLetter
            }
            seen.homeHasNew = mode == HomeMode.NewLetter
            // 안 읽은 알림이 있으면 알림 벨에 점을 보여 준다(알림을 불러오지 못해도 홈은 그대로 둔다)
            val unreadNoti = runCatching { notifications.notifications().any { !it.read } }.getOrDefault(false)
            _state.value = HomeUiState(mode, hasUnreadNotifications = unreadNoti)
        }
    }

}

/**
 * H1 홈: 캐릭터 · 편지 위젯 · [낭독하기] [청취하기].
 * 낭독하기를 누르면 마이크 권한을 확인하고, 거부되어 있으면 안내 모달(H1/마이크 권한 필요)을 띄운다.
 */
@Composable
fun HomeScreen(
    onRead: () -> Unit,
    onListen: () -> Unit,
    onOpenLetterbox: () -> Unit = {},
    onNotifications: () -> Unit = {}, // TODO(알림): 알림 화면(N1)을 만들 때 연결
    onMyReadings: () -> Unit = {},
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LifecycleEventEffect(Lifecycle.Event.ON_START) { viewModel.refresh() }

    val context = LocalContext.current
    var showMicModal by rememberSaveable { mutableStateOf(false) }
    val micLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) onRead() else showMicModal = true
    }

    // 디버그 빌드 전용: 피그마 6개 프레임(상태 3 × 마이크 팝업 2)을 폰에서 직접 골라 볼 수 있다
    var debugMode by remember { mutableStateOf<HomeMode?>(null) }
    var debugMic by remember { mutableStateOf(false) }
    // [촬영용 임시 코드 - 주석 처리] 켜려면 아래 주석을 풀고 Common.kt 의 DEMO_REPLY_ARRIVAL 도 푼다.
    // 홈에 들어온 뒤 4초 지나면 실제 앱의 "새 편지 도착" 상태(책 읽는 캐릭터 · 상단 새 편지 메시지 · 벨 빨간 점)로 바뀐다.
    // var demoArrived by remember { mutableStateOf(false) }
    // if (DEMO_REPLY_ARRIVAL) { LaunchedEffect(Unit) { kotlinx.coroutines.delay(4000); demoArrived = true } }
    // val baseState = if (DEMO_REPLY_ARRIVAL && demoArrived) HomeUiState(HomeMode.NewLetter, hasUnreadNotifications = true) else state
    val baseState = state
    val shownState = if (DEBUG_PANELS) debugMode?.let { HomeUiState(it) } ?: baseState else baseState

    // 처음 한 번만(확인 전) 화면 전체를 한꺼번에 부드럽게 나타낸다. 이미 알고 있으면 처음부터 보인다.
    val shown by androidx.compose.animation.core.animateFloatAsState(if (shownState.loaded) 1f else 0f, androidx.compose.animation.core.tween(220), label = "homeFade")
    val tutorialTargets = remember { com.todok.app.core.designsystem.TutorialTargets() }
    val tutorialOn = viewModel.tutorial.homePending && shownState.loaded && !showMicModal
    Box(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().graphicsLayer { alpha = shown }) {
        HomeContent(
            targets = tutorialTargets, tutorialActive = tutorialOn,
            state = shownState,
            showMicModal = showMicModal || (DEBUG_PANELS && debugMic),
            onRead = {
                val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                if (granted) onRead() else micLauncher.launch(Manifest.permission.RECORD_AUDIO)
            },
            onListen = onListen,
            onOpenLetterbox = onOpenLetterbox,
            onMyReadings = onMyReadings,
            onNotifications = onNotifications,
            onDismissMicModal = { showMicModal = false; debugMic = false },
            onOpenSettings = {
                showMicModal = false
                debugMic = false
                context.startActivity(
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)),
                )
            },
        )
        }
        if (tutorialOn) {
            com.todok.app.core.designsystem.TutorialOverlay(
                targets = tutorialTargets, lastLabel = "알겠어요", onFinish = viewModel.tutorial::finishHome,
                steps = listOf(
                    com.todok.app.core.designsystem.TutorialStep("read", "글을 소리 내어 읽어봐요", "마음에 드는 글을 골라 읽으면 누군가에게 위로가 돼요"),
                    com.todok.app.core.designsystem.TutorialStep("listen", "다른 사람의 목소리를 들어요", "다른 사람이 읽은 글을 듣고 응원을 보낼 수 있어요"),
                    com.todok.app.core.designsystem.TutorialStep("myReadings", "내가 읽은 글을 모아봤어요", "올린 낭독을 다시 듣고 공개 여부를 바꿀 수 있어요"),
                    com.todok.app.core.designsystem.TutorialStep("bell", "새로운 소식을 알려드려요", "편지가 오거나 응원이 도착하면 빨간 점이 떠요"),
                ),
            )
        }
        if (DEBUG_PANELS && !(showMicModal || debugMic) && !tutorialOn) {
            DebugHomeSwitch(
                mode = debugMode, mic = debugMic,
                onMode = { debugMode = it },
                onMic = { debugMic = it },
                modifier = Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 210.dp),
            )
        }
    }
}

/** 디버그 전용 상태 선택 막대. 실제 앱(릴리스)에는 나타나지 않는다. */
@Composable
private fun DebugHomeSwitch(
    mode: HomeMode?, mic: Boolean,
    onMode: (HomeMode?) -> Unit, onMic: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    @Composable
    fun Chip(label: String, on: Boolean, onClick: () -> Unit) {
        Text(
            label, fontSize = 11.sp, color = if (on) Color.White else Color.Black,
            modifier = Modifier.clip(RoundedCornerShape(12.dp))
                .background(if (on) Color(0xFF393734) else Color.White.copy(alpha = 0.8f))
                .clickable(onClick = onClick).padding(horizontal = 8.dp, vertical = 4.dp),
        )
    }
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Chip("실제", mode == null) { onMode(null) }
        Chip("새편지", mode == HomeMode.NewLetter) { onMode(HomeMode.NewLetter) }
        Chip("첫방문", mode == HomeMode.FirstVisit) { onMode(HomeMode.FirstVisit) }
        Chip("편지없음", mode == HomeMode.NoLetter) { onMode(HomeMode.NoLetter) }
        Chip("마이크팝업", mic) { onMic(!mic) }
    }
}

@Composable
fun HomeContent(
    state: HomeUiState,
    showMicModal: Boolean,
    onRead: () -> Unit,
    onListen: () -> Unit,
    onOpenLetterbox: () -> Unit,
    onNotifications: () -> Unit,
    onDismissMicModal: () -> Unit,
    onOpenSettings: () -> Unit,
    onMyReadings: () -> Unit = {},
    targets: com.todok.app.core.designsystem.TutorialTargets = remember { com.todok.app.core.designsystem.TutorialTargets() },
    tutorialActive: Boolean = false,
) {
    StatusBarIcons(light = true) // 노을 배경 위라 상태바 아이콘은 흰색

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val screenWidth = maxWidth
        val screenHeight = maxHeight
        Image(
            painterResource(R.drawable.bg_home_sunset), contentDescription = null,
            modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop,
        )
        // 상태바 가독성용 위쪽 그라데이션: #772D2D 40% → 투명, 높이 110
        Box(
            Modifier.fillMaxWidth().height(110.dp)
                .background(Brush.verticalGradient(listOf(Color(0xFF772D2D).copy(alpha = 0.4f), Color(0x00772D2D)))),
        )

        // 배경(의자) 기준으로 놓는 장면: 캐릭터 · 말풍선 · 큰 카드 두 개
        SceneLayer(state.mode, screenWidth, screenHeight, onRead, onListen, targets)

        // 피그마 상태바 높이(44) 아래부터 상단 바 · 위젯. 기기 상태바가 더 높으면 그만큼 내린다.
        val topInset = maxOf(44.dp, WindowInsets.statusBars.asPaddingValues().calculateTopPadding())
        Column(Modifier.fillMaxSize().padding(top = topInset)) {
            HomeTopBar(onNotifications, state.hasUnreadNotifications, onMyReadings, targets)
            // 상단 메시지(새 편지 · 첫 방문)는 5초쯤 보인 뒤 서서히 사라진다. 새 편지는 알림 목록과 벨의 빨간 점으로도 알 수 있다.
            var widgetOn by remember(state.mode) { mutableStateOf(true) }
            // 튜토리얼이 떠 있는 동안은 메시지를 그대로 두고, 튜토리얼이 끝난 뒤부터 5초를 센다
            LaunchedEffect(state.mode, tutorialActive) {
                widgetOn = true
                if (!tutorialActive) { kotlinx.coroutines.delay(5000); widgetOn = false }
            }
            val widgetAlpha by androidx.compose.animation.core.animateFloatAsState(
                if (widgetOn) 1f else 0f, androidx.compose.animation.core.tween(if (widgetOn) 250 else 1200), label = "widgetFade",
            )
            if (state.mode != HomeMode.NoLetter && widgetAlpha > 0f) {
                Box(Modifier.graphicsLayer { alpha = widgetAlpha }) { LetterWidget(state.mode, screenWidth, screenHeight, onOpenLetterbox) }
            }
        }
    }

    if (showMicModal) {
        TodokModal(
            title = "마이크 권한이 필요해요",
            body = "목소리로 낭독하려면 설정에서\n마이크 접근을 허용해 주세요.",
            dismissText = "나중에",
            confirmText = "설정으로 이동",
            onDismiss = onDismissMicModal,
            onConfirm = onOpenSettings,
        )
    }
}

/** 상단 바(Bar_home): 왼쪽 토독 로고, 오른쪽 알림 벨. 높이 44 · 좌우 18 */
@Composable
private fun HomeTopBar(
    onNotifications: () -> Unit, hasUnread: Boolean = false, onMyReadings: () -> Unit = {},
    targets: com.todok.app.core.designsystem.TutorialTargets = com.todok.app.core.designsystem.TutorialTargets(),
) {
    Row(
        Modifier.fillMaxWidth().height(44.dp).padding(horizontal = 18.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Image(painterResource(R.drawable.ic_todok_logo), contentDescription = "토독")
        // [내 낭독 관리] 흰 테두리 알약 + 알림 벨: 간격 16, 벨 중앙 높이에 맞춘다(편지함 상단 바와 같다)
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
            val pill = androidx.compose.foundation.shape.RoundedCornerShape(20.dp)
            Row(
                Modifier.tutorialTarget(targets, "myReadings").height(36.dp).clip(pill).border(1.dp, Color.White, pill)
                    .clickable(role = Role.Button, onClick = onMyReadings).padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically,
            ) {
                Image(painterResource(R.drawable.ic_book_white), contentDescription = null, modifier = Modifier.size(18.dp))
                Text("내 낭독 관리", style = TodokText.BarButton, color = Color.White, maxLines = 1)
            }
            Box(
                // 누름 효과는 네모가 아니라 원 모양(편지함의 알림 벨과 같다)
                Modifier.tutorialTarget(targets, "bell").size(30.dp).clip(androidx.compose.foundation.shape.CircleShape).clickable(role = Role.Button, onClickLabel = "알림", onClick = onNotifications),
                contentAlignment = Alignment.Center,
            ) {
                Image(painterResource(R.drawable.ic_bell), contentDescription = "알림")
                // 안 읽은 알림 점(피그마에 없는 추가): 벨 오른쪽 위
                if (hasUnread) Box(
                    Modifier.align(Alignment.TopEnd).padding(top = 3.dp, end = 3.dp).size(8.dp)
                        .clip(androidx.compose.foundation.shape.CircleShape).background(TodokColors.CoralPrimary),
                )
            }
        }
    }
}

/**
 * 상단 편지 위젯(4x1 Widget): 배경 블러(6) + 흰색 50% 알약. 새 편지가 있으면 우편 아이콘 + 문구(누르면 편지함),
 * 처음 방문이면 작은 캐릭터 + 두 줄 환영 문구.
 *
 * 배경 블러(backdrop blur)는 Compose 에 기본 기능이 없어서, 같은 배경 그림을 화면과 똑같은 크기 · 위치로
 * 위젯 뒤에 한 번 더 깔고 그 그림만 블러 처리한다 (위젯 영역만 잘라 보이므로 진짜 배경 블러와 같아 보인다).
 * 블러(RenderEffect)는 Android 12(API 31)+ 에서만 되며, 그 아래에서는 흰색 50%만 적용된다.
 */
@Composable
private fun LetterWidget(mode: HomeMode, screenWidth: Dp, screenHeight: Dp, onClick: () -> Unit) {
    val newLetter = mode == HomeMode.NewLetter
    val shape = RoundedCornerShape(28.dp)
    var origin by remember { mutableStateOf(IntOffset.Zero) } // 위젯 왼쪽 위 모서리의 화면 좌표

    Box(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 10.dp)) {
        Box(
            Modifier.fillMaxWidth()
                .onGloballyPositioned { origin = it.positionInRoot().round() }
                .clip(shape)
                .then(if (newLetter) Modifier.clickable(role = Role.Button, onClickLabel = "편지함 열기", onClick = onClick) else Modifier),
        ) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                Box(Modifier.matchParentSize()) {
                    Image(
                        painterResource(R.drawable.bg_home_sunset), contentDescription = null,
                        contentScale = ContentScale.Crop,
                        // requiredSize 만 쓰면 부모보다 큰 그림이 가운데 정렬돼서 엉뚱한 부분(구름)이 비친다.
                        // 왼쪽 위 기준으로 고정한 뒤 위젯 위치만큼 당긴다.
                        modifier = Modifier.wrapContentSize(Alignment.TopStart, unbounded = true)
                            .size(screenWidth, screenHeight)
                            .offset { IntOffset(-origin.x, -origin.y) }
                            .blur(6.dp, BlurredEdgeTreatment.Unbounded),
                    )
                }
            }
            Row(
                Modifier.fillMaxWidth()
                    .background(Color.White.copy(alpha = 0.5f))
                    .padding(horizontal = 18.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (newLetter) {
                    Image(painterResource(R.drawable.ic_mail), contentDescription = null, modifier = Modifier.size(38.dp))
                    Text("새로운 편지가 도착했어요.", style = TodokText.Body1Medium, color = TodokColors.G7)
                } else {
                    // 원본 캐릭터 그림에서 얼굴 부분만 38×37 안에 잘라 보여준다 (피그마 크롭 값 그대로)
                    Box(Modifier.size(38.dp, 37.dp).clip(RectangleShape)) {
                        Image(
                            painterResource(R.drawable.mascot_small_widget), contentDescription = null,
                            contentScale = ContentScale.FillBounds,
                            modifier = Modifier.wrapContentSize(Alignment.TopStart, unbounded = true)
                                .size(51.06.dp, 62.70.dp).offset(x = (-6.53).dp, y = (-3.16).dp),
                        )
                    }
                    Text("처음 오셨군요, 반가워요.\n마음 가는 대로 듣거나 읽어보세요.", style = TodokText.Body1Medium, color = TodokColors.G7)
                }
            }
        }
    }
}

/**
 * 배경 그림 위에 놓이는 장면: 캐릭터(251×283) · 말풍선 · 큰 카드 두 개. 새 편지가 있으면 책 읽는 모습, 아니면 졸고 있는 모습.
 *
 * 의자는 배경 그림 안에 있고 배경은 화면 높이에 맞춰 늘어난다. 그래서 이 장면 전체를
 * 피그마(412×955) 좌표 그대로 그리되 배경이 늘어나는 비율(k)만큼 함께 키우거나 줄인다.
 * (dp 와 sp 가 모두 k 배가 되므로 글자·카드·말풍선 비율도 피그마와 같다.)
 */
@Composable
private fun SceneLayer(
    mode: HomeMode, screenWidth: Dp, screenHeight: Dp, onRead: () -> Unit, onListen: () -> Unit,
    targets: com.todok.app.core.designsystem.TutorialTargets = com.todok.app.core.designsystem.TutorialTargets(),
) {
    val reading = mode != HomeMode.NoLetter // 새 편지 · 첫 방문 모두 책 읽는 모습
    val k = maxOf(screenWidth.value / 941f, screenHeight.value / 1672f) / (955f / 1672f)
    val base = LocalDensity.current
    CompositionLocalProvider(LocalDensity provides Density(base.density * k, base.fontScale)) {
        Box(Modifier.fillMaxSize()) {
            Image(
                painterResource(if (reading) R.drawable.mascot_reading else R.drawable.mascot_sleeping),
                contentDescription = if (reading) "책을 읽는 아기 새" else "졸고 있는 아기 새",
                contentScale = ContentScale.Crop,
                modifier = Modifier.align(Alignment.TopCenter)
                    .offset(x = (if (reading) 6.5f else -0.5f).dp, y = (if (reading) 235f else 255f).dp)
                    .size(251.dp, 283.dp),
            )
            // 말풍선: 피그마 가로 255(새 편지) / 224(그 외) · 높이 40, 글자는 가운데
            Box(
                Modifier.align(Alignment.TopCenter).offset(x = 0.5.dp, y = 518.dp)
                    .size(if (reading) 255.dp else 224.dp, 40.dp)
                    .clip(RoundedCornerShape(24.dp)).background(Color.White),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    if (reading) "오늘은 어떤 목소리를 만나볼까요?" else "아직 도착한 메시지가 없어요.",
                    style = TodokText.Body1Medium, color = TodokColors.G7, maxLines = 1,
                )
            }
        }
    }

    // 큰 카드 두 개: 왼쪽 여백 = 카드 사이 = 오른쪽 여백 (피그마 카드 간격 19.633).
    // 세로 위치는 장면과 같은 비율(k)로, 카드 안쪽 글자·아이콘은 카드 폭에 맞춰 비율 확대/축소한다.
    val gap = 19.633.dp
    val cardWidth = (screenWidth - gap * 3) / 2
    val cardScale = cardWidth.value / 174.767f
    // 세로: 카드의 '가운데' 높이를 피그마 비율(613 + 174.77/2 = 700.4 × k)에 맞춘다.
    // 카드는 폭을 채워서 피그마(k 배)보다 조금 커졌으므로 위쪽 모서리가 아니라 가운데를 기준으로 삼아 배경과의 비율을 유지한다.
    val cardTop = 700.4.dp * k - cardWidth / 2
    Row(
        Modifier.fillMaxSize().padding(horizontal = gap).offset(y = cardTop),
        horizontalArrangement = Arrangement.spacedBy(gap),
        verticalAlignment = Alignment.Top,
    ) {
        CompositionLocalProvider(LocalDensity provides Density(base.density * cardScale, base.fontScale)) {
            HomeCard(
                title = "낭독하기", subtitle = "오늘의 한 문장", icon = R.drawable.ic_microphone,
                glow = Color(0xFFFFD8D3), borderWidth = 0.982.dp, onClick = onRead,
                modifier = Modifier.tutorialTarget(targets, "read").size(174.767.dp),
            )
            HomeCard(
                title = "청취하기", subtitle = "오늘의 한 문장", icon = R.drawable.ic_headphones,
                glow = Color(0xFFFFF7B9), borderWidth = 0.712.dp, onClick = onListen,
                modifier = Modifier.tutorialTarget(targets, "listen").size(174.767.dp),
            )
        }
    }
}

/**
 * 홈 큰 카드(Card_home): 174.77 정사각 · 모서리 27.49 · 흰 테두리 ·
 * 위쪽 가운데에서 퍼지는 원형 그라데이션(glow → 흰색 74%) 80% 투명도. 아이콘은 위, 글자는 아래.
 */
@Composable
private fun HomeCard(
    title: String,
    subtitle: String,
    @DrawableRes icon: Int,
    glow: Color,
    borderWidth: Dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(27.491.dp)
    Column(
        modifier.clip(shape)
            .drawBehind {
                drawRoundRect(
                    brush = Brush.radialGradient(
                        colorStops = arrayOf(0f to glow, 0.74115f to Color.White, 1f to Color.White),
                        center = Offset(size.width / 2f, 0f),
                        radius = size.width,
                    ),
                    cornerRadius = CornerRadius(27.491.dp.toPx()),
                    alpha = 0.8f,
                )
            }
            .border(borderWidth, Color.White, shape)
            .clickable(role = Role.Button, onClickLabel = title, onClick = onClick)
            .padding(17.673.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Image(painterResource(icon), contentDescription = null)
        Column(verticalArrangement = Arrangement.spacedBy(7.855.dp)) {
            Text(title, style = TodokText.HomeCardTitle, color = TodokColors.G7, maxLines = 1)
            Text(subtitle, style = TodokText.HomeCardSubtitle, color = TodokColors.G6, maxLines = 1)
        }
    }
}

// ---- 미리보기: 피그마 H1 계열 화면과 나란히 비교하는 용도 ----

@Preview(name = "H1 홈 (새 편지)", widthDp = 412, heightDp = 851)
@Composable
private fun HomeNewLetterPreview() = TodokTheme {
    HomeContent(HomeUiState(HomeMode.NewLetter), false, {}, {}, {}, {}, {}, {})
}

@Preview(name = "H1 홈 (첫 방문)", widthDp = 412, heightDp = 851)
@Composable
private fun HomeFirstVisitPreview() = TodokTheme {
    HomeContent(HomeUiState(HomeMode.FirstVisit), false, {}, {}, {}, {}, {}, {})
}

@Preview(name = "H1 홈 (편지 없음)", widthDp = 412, heightDp = 851)
@Composable
private fun HomeNoLetterPreview() = TodokTheme {
    HomeContent(HomeUiState(HomeMode.NoLetter), false, {}, {}, {}, {}, {}, {})
}
