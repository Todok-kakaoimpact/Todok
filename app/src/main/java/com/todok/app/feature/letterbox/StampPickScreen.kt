package com.todok.app.feature.letterbox

import com.todok.app.core.designsystem.TodokToastHost
import androidx.compose.foundation.Image
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PageSize
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.todok.app.R
import com.todok.app.core.audio.AudioPlayer
import com.todok.app.core.audio.PlaybackState
import com.todok.app.core.audio.decodeWave
import com.todok.app.core.designsystem.ErrorBox
import com.todok.app.core.designsystem.LoadingBox
import com.todok.app.core.designsystem.NavBarScrim
import com.todok.app.core.designsystem.StampArt
import com.todok.app.core.designsystem.StampCatalog
import com.todok.app.core.designsystem.StatusBarIcons
import com.todok.app.core.designsystem.TodokColors
import com.todok.app.core.designsystem.TodokText
import com.todok.app.core.ui.CollectMessages
import com.todok.app.core.ui.Load
import com.todok.app.core.ui.PlaybackViewModel
import com.todok.app.core.ui.SecureScreen
import com.todok.app.core.ui.loadCatching
import com.todok.app.core.ui.userMessage
import com.todok.app.domain.model.LetterRequest
import com.todok.app.domain.model.Stamp
import com.todok.app.domain.repository.LetterRepository
import com.todok.app.domain.repository.UserRepository
import com.todok.app.feature.home.TitleBar
import com.todok.app.navigation.Routes
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import java.io.File
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import kotlin.math.absoluteValue

@HiltViewModel
class StampPickViewModel @Inject constructor(
    handle: SavedStateHandle,
    private val letters: LetterRepository,
    private val users: UserRepository,
    player: AudioPlayer,
) : PlaybackViewModel(player) {
    private val args = handle.toRoute<Routes.StampPick>()
    val durationSec = args.durationSec
    /** 녹음할 때 만든 파장(칸마다 가장 큰 소리). 내 목소리 막대가 이 모양을 그대로 쓴다. */
    val waveform: List<Float> = decodeWave(args.wave)

    private val _stamps = MutableStateFlow<Load<List<Stamp>>>(Load.Loading)
    val stamps: StateFlow<Load<List<Stamp>>> = _stamps.asStateFlow()
    private val _selected = MutableStateFlow<String?>(null)
    val selected: StateFlow<String?> = _selected.asStateFlow()
    private val _sending = MutableStateFlow(false)
    val sending: StateFlow<Boolean> = _sending.asStateFlow()
    private val _request = MutableStateFlow<LetterRequest?>(null)
    /** 미리보기에 쓰는 요청(받는 사람 별명 · 읽은 문구) */
    val request: StateFlow<LetterRequest?> = _request.asStateFlow()
    private val _nickname = MutableStateFlow("")
    val nickname: StateFlow<String> = _nickname.asStateFlow()
    private val _sent = Channel<Unit>(Channel.BUFFERED)
    val sent = _sent.receiveAsFlow()
    private var delivered = false

    init {
        load()
        // 방금 녹음한 목소리를 미리 들어 볼 수 있게 준비해 둔다(재생하지는 않는다)
        player.playFile(File(args.filePath)); player.pause()
    }

    fun load() {
        _stamps.value = Load.Loading
        viewModelScope.launch {
            _stamps.value = loadCatching { letters.stamps() }
            runCatching { _request.value = letters.request(args.requestId) }
            runCatching { _nickname.value = users.me().nickname }
        }
    }

    fun select(id: String) { _selected.value = id }

    fun send() {
        if (_sending.value) return
        pausePlayback()
        _sending.value = true
        launchCatching(onError = { _sending.value = false; toast(it.userMessage()) }) {
            val file = File(args.filePath)
            letters.send(args.requestId, _selected.value, file, args.durationSec) // 검수 후 전달 (REVIEWING)
            file.delete()
            delivered = true
            _sending.value = false
            _sent.trySend(Unit)
        }
    }

    override fun onCleared() {
        // 보내지 않고 나가면(다시 녹음하려고 뒤로 갔거나 닫았을 때) 임시 녹음 파일을 지운다
        if (!delivered) File(args.filePath).delete()
        super.onCleared()
    }
}

/** W3 우표 고르기 (연결 화면) */
@Composable
fun StampPickScreen(onBack: () -> Unit, onSent: () -> Unit, vm: StampPickViewModel = hiltViewModel()) {
    SecureScreen()
    val stamps by vm.stamps.collectAsStateWithLifecycle()
    val selected by vm.selected.collectAsStateWithLifecycle()
    val sending by vm.sending.collectAsStateWithLifecycle()
    val request by vm.request.collectAsStateWithLifecycle()
    val nickname by vm.nickname.collectAsStateWithLifecycle()
    val playback by vm.playback.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    CollectMessages(vm.messages, snackbar)
    LaunchedEffect(Unit) { vm.sent.collect { onSent() } }

    Box(Modifier.fillMaxSize()) {
        StampPickContent(
            stamps = stamps, selectedId = selected, onSelect = vm::select,
            nickname = nickname, requesterNickname = request?.requesterNickname.orEmpty(), script = request?.body.orEmpty(), // 미리보기에도 요청한 사람이 읽어 달라고 한 문구가 들어간다
            durationSec = vm.durationSec, waveform = vm.waveform, playback = playback, onToggle = vm::togglePlay,
            sending = sending, onSend = vm::send, onBack = onBack, onRetry = vm::load,
        )
        TodokToastHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = 120.dp))
    }
}

@Composable
private fun StampImage(stamp: Stamp?, modifier: Modifier) = StampArt(StampCatalog.key(stamp?.id, stamp?.imageUrl), modifier, contentDescription = stamp?.name)

private val StampTitle = TodokText.PageTitle
private val StampSub = TodokText.style(FontWeight.Medium, 13f, 18.005f, 0.252f)
private val CardGradient = Brush.verticalGradient(0.44f to Color.White, 1f to Color(0xFFFFCEC2)) // 흰색 44% → #FFB4A2 (128%) 를 100% 지점 값으로 환산
private val VoiceBarBg = Color(0x99FED6CC) // Main_coral/100 60%
private const val VoiceBarCount = 24
private val VoiceBarHeights =listOf(5f, 7f, 10f, 15f, 9f, 18f, 23f, 16f, 12f, 21f, 26f, 19f, 14f, 10f, 18f, 10f, 14f, 19f, 10f, 14f, 4f, 4f, 4f, 4f)

/**
 * W3 우표 고르기. 568 폭 프레임 값을 1.379 로 나눠 412 폭 기준으로 옮겼고, 화면 높이 비율(955 기준)로 같이 키우고 줄인다.
 * 위에서부터: 제목(y=88) · 우표 넘겨 보기(y=141, 가운데 우표가 크고 옆 우표는 작고 흐리다) · 점(y=400) ·
 * 미리보기 카드(y=454: 보낸 사람 · 우표 · 내 목소리 막대 · 줄 노트. "미리보기" 글자는 없앴다) · [편지 보내기](y=825).
 */
@Composable
fun StampPickContent(
    stamps: Load<List<Stamp>>,
    selectedId: String?,
    onSelect: (String) -> Unit,
    nickname: String,
    requesterNickname: String,
    script: String,
    durationSec: Int,
    waveform: List<Float>,
    playback: PlaybackState,
    onToggle: () -> Unit,
    sending: Boolean,
    onSend: () -> Unit,
    onBack: () -> Unit,
    onRetry: () -> Unit,
) {
    StatusBarIcons(light = false)
    val topInset = maxOf(44.dp, WindowInsets.statusBars.asPaddingValues().calculateTopPadding())
    BoxWithConstraints(Modifier.fillMaxSize().background(Color.White)) {
        val k = maxHeight.value / 955f
        val base = LocalDensity.current
        CompositionLocalProvider(LocalDensity provides Density(base.density * k, base.fontScale)) {
            BoxWithConstraints(Modifier.fillMaxSize()) {
                val sideInset = (maxWidth - 196.dp) / 2
                // 제목 · 설명
                Column(Modifier.offset(y = 88.dp).fillMaxWidth().padding(horizontal = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("마음을 담은 우표를 골라요", style = StampTitle, color = TodokColors.Ink, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(5.dp))
                    Text("받는 사람의 편지에 이 우표가 보여요", style = StampSub, color = TodokColors.G5, textAlign = TextAlign.Center)
                }
                when (stamps) {
                    Load.Loading -> Box(Modifier.fillMaxSize().padding(top = 141.dp)) { LoadingBox() }
                    is Load.Error -> Box(Modifier.fillMaxSize().padding(top = 141.dp)) { ErrorBox(stamps.message, onRetry) }
                    is Load.Success -> {
                        val list = stamps.data
                        val pager = rememberPagerState { list.size }
                        val scope = rememberCoroutineScope()
                        // 가운데에 온 우표가 선택된 우표다
                        LaunchedEffect(pager.currentPage, list) { list.getOrNull(pager.currentPage)?.let { onSelect(it.id) } }
                        HorizontalPager(
                            state = pager, pageSize = PageSize.Fixed(196.dp),
                            contentPadding = PaddingValues(horizontal = sideInset),
                            modifier = Modifier.offset(y = 141.dp).fillMaxWidth().height(254.dp),
                            verticalAlignment = Alignment.Top,
                        ) { page ->
                            val dist = ((pager.currentPage - page) + pager.currentPageOffsetFraction).absoluteValue.coerceIn(0f, 1f)
                            Box(
                                Modifier.width(196.dp).height(254.dp)
                                    .graphicsLayer { val s = 1f - 0.275f * dist; scaleX = s; scaleY = s; alpha = 1f - 0.5f * dist }
                                    .clickable(role = Role.Button, onClickLabel = list[page].name) { scope.launch { pager.animateScrollToPage(page) } },
                                contentAlignment = Alignment.Center,
                            ) {
                                StampImage(list[page], Modifier.width(178.dp).height(224.dp))
                                if (dist < 0.5f) Image(painterResource(R.drawable.ic_stamp_check), contentDescription = "선택됨", modifier = Modifier.align(Alignment.BottomEnd))
                            }
                        }
                        // 점: 지금 우표는 노랑, 나머지는 회색
                        Row(Modifier.align(Alignment.TopCenter).offset(y = 400.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            repeat(list.size) { i ->
                                Box(Modifier.size(9.dp).clip(CircleShape).background(if (i == pager.currentPage) Color(0xFFFFCB2F) else TodokColors.G3))
                            }
                        }
                        PreviewCard(
                            stamp = list.getOrNull(pager.currentPage), nickname = nickname, requesterNickname = requesterNickname, script = script,
                            durationSec = durationSec, waveform = waveform, playback = playback, onToggle = onToggle,
                            modifier = Modifier.align(Alignment.TopCenter).offset(y = 454.dp),
                        )
                    }
                }
                Box(
                    Modifier.align(Alignment.TopCenter).offset(y = 825.dp).width(362.dp).height(58.dp)
                        .clip(RoundedCornerShape(16.dp)).background(TodokColors.CoralPrimary.copy(alpha = if (selectedId != null && !sending) 1f else 0.4f))
                        .clickable(enabled = selectedId != null && !sending, role = Role.Button, onClick = onSend),
                    contentAlignment = Alignment.Center,
                ) { Text(if (sending) "보내는 중…" else "편지 보내기", style = TodokText.ButtonLarge, color = Color.White, maxLines = 1) }
            }
        }
        Column(Modifier.fillMaxSize().padding(top = topInset)) { TitleBar("", onBack) }
        NavBarScrim() // 피그마 Navigation bar 의 회색 그라데이션
    }
}

/**
 * Card/LetterPreview: 받는 사람에게 이렇게 보여요. 324 폭 · 흰색에서 아래로 살구색 · 테두리 #FFDDD0 · 모서리 18 · 안쪽 26/20.
 * 보낸 사람(내 별명 · 오늘 날짜) · 오른쪽에 우표 76×96 · 내 목소리 막대(재생 · 파장 · 길이) · 줄 노트(받는 사람에게… + 읽은 문구).
 */
@Composable
private fun PreviewCard(
    stamp: Stamp?,
    nickname: String,
    requesterNickname: String,
    script: String,
    durationSec: Int,
    waveform: List<Float>,
    playback: PlaybackState,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val r18 = RoundedCornerShape(18.dp)
    Column(
        modifier.width(324.dp).clip(r18).background(CardGradient).border(1.dp, TodokColors.CoralLight, r18)
            .padding(horizontal = 27.dp, vertical = 21.dp).height(319.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(Modifier.fillMaxWidth().height(96.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
            // 별명이 길면 우표와 겹치지 않도록 이 칸이 우표 왼쪽까지만 쓰고, 넘치는 글자는 …으로 줄인다
            Row(Modifier.height(96.dp).weight(1f).padding(end = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Image(painterResource(R.drawable.avatar_sender), contentDescription = null, modifier = Modifier.size(42.dp).clip(CircleShape))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    // 별명이 길면 별명만 …으로 줄이고 " 님의 답변"은 그대로 보인다
                    Row {
                        Text(nickname, style = TodokText.LetterCardTitle, color = TodokColors.Ink, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                        Text(" 님의 답변", style = TodokText.LetterCardTitle, color = TodokColors.Ink, maxLines = 1, softWrap = false)
                    }
                    Text(LocalDate.now().format(DateTimeFormatter.ofPattern("yyyy.MM.dd")), style = TodokText.TagSmall, color = TodokColors.G8, maxLines = 1)
                }
            }
            StampImage(stamp, Modifier.width(76.dp).height(96.dp))
        }
        VoiceBar(durationSec, waveform, playback, onToggle)
        NoteBody(title = "${requesterNickname}에게... ", body = script, height = 153.dp)
    }
}

/**
 * 녹음한 파장을 막대 24개로 줄인다. 칸마다 큰 소리와 평균을 섞고, 큰 소리(상위 10%)를 기준으로 높이를 맞춘 뒤
 * 옆 칸과 부드럽게 섞어서 들쭉날쭉하지 않고 물결처럼 이어지는 모양으로 만든다. 파장이 없으면 기본 모양.
 */
private fun smoothBars(waveform: List<Float>): List<Float> {
    if (waveform.isEmpty()) return VoiceBarHeights.map { it / 26f }
    val n = VoiceBarCount
    val raw = List(n) { i ->
        val from = i * waveform.size / n
        val to = maxOf(from + 1, (i + 1) * waveform.size / n).coerceAtMost(waveform.size)
        val part = waveform.subList(from.coerceAtMost(waveform.size - 1), to)
        0.6f * part.max() + 0.4f * part.average().toFloat()
    }
    val p90 = raw.sorted()[((n - 1) * 0.9f).toInt()].coerceAtLeast(0.05f)
    val level = raw.map { Math.pow((it / p90).coerceIn(0f, 1f).toDouble(), 0.8).toFloat() }
    return List(n) { i ->
        val prev = level[maxOf(0, i - 1)]
        val next = level[minOf(n - 1, i + 1)]
        (0.25f * prev + 0.5f * level[i] + 0.25f * next).coerceAtLeast(0.14f)
    }
}

/** 재생 위치(0..1)를 프레임마다 이어서 돌려준다. 0.1초마다 오는 위치로는 뚝뚝 끊기므로, 흐른 시간만큼 직접 전진시키고 어긋남은 조금씩 맞춘다. */
@Composable
private fun rememberSmoothFraction(pb: PlaybackState, total: Long): State<Float> {
    val fraction = remember { mutableFloatStateOf(0f) }
    val pos = rememberUpdatedState(pb.positionMs)
    LaunchedEffect(pb.isPlaying, total, pb.speed) {
        fun at(ms: Float) = if (total > 0) (ms / total).coerceIn(0f, 1f) else 0f
        if (!pb.isPlaying || total <= 0) {
            snapshotFlow { pos.value }.collect { fraction.floatValue = at(it.toFloat()) }
        } else {
            var est = pos.value.toFloat()
            var last = withFrameNanos { it }
            while (true) {
                val now = withFrameNanos { it }
                est += (now - last) / 1_000_000f * pb.speed
                last = now
                val diff = pos.value - est
                est = if (kotlin.math.abs(diff) > 400f) pos.value.toFloat() else est + diff * 0.06f
                fraction.floatValue = at(est)
            }
        }
    }
    return fraction
}

/**
 * Player/Voice/Bar: 코랄 알약 안에 재생 버튼 · 내 목소리 파장 막대 24개 · 길이("00:18").
 * 재생하면 지나간 막대가 코랄로 물들고, 지금 재생 위치 근처 막대가 파도처럼 살짝 커지며 같이 흘러간다.
 */
@Composable
private fun VoiceBar(durationSec: Int, waveform: List<Float>, pb: PlaybackState, onToggle: () -> Unit) {
    val bars = remember(waveform) { smoothBars(waveform) }
    val total = if (pb.durationMs > 0) pb.durationMs else durationSec * 1000L
    val fraction = rememberSmoothFraction(pb, total)
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(52.dp)).background(VoiceBarBg).padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(24.dp).clip(CircleShape)
                .clickable(role = Role.Button, onClickLabel = if (pb.isPlaying) "일시정지" else "내 목소리 들어보기", onClick = onToggle),
            contentAlignment = Alignment.Center,
        ) {
            if (pb.isPlaying) Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                repeat(2) { Box(Modifier.width(4.dp).height(13.dp).clip(RoundedCornerShape(2.dp)).background(TodokColors.CoralPrimary)) }
            } else Image(painterResource(R.drawable.ic_play_coral), contentDescription = null)
        }
        Spacer(Modifier.width(3.dp))
        Canvas(Modifier.width((VoiceBarCount * 5 + (VoiceBarCount - 1) * 3).dp).height(26.dp)) {
            val barW = 5.dp.toPx()
            val gap = 3.dp.toPx()
            val pos = fraction.value * bars.size
            val maxH = size.height
            for (i in bars.indices) {
                val d = i + 0.5f - pos
                val pulse = if (pb.isPlaying) 1f + 0.25f * kotlin.math.exp(-(d * d) / (2f * 1.6f * 1.6f)) else 1f
                val h = (bars[i] * maxH * pulse).coerceIn(4.dp.toPx(), maxH)
                val mix = (pos - i).coerceIn(0f, 1f) // 지나간 정도에 따라 연한 코랄 → 진한 코랄
                drawRoundRect(
                    color = androidx.compose.ui.graphics.lerp(TodokColors.CoralSecondary, TodokColors.CoralPrimary, mix),
                    topLeft = Offset(i * (barW + gap), (maxH - h) / 2f),
                    size = Size(barW, h),
                    cornerRadius = CornerRadius(4.dp.toPx()),
                )
            }
        }
        Spacer(Modifier.weight(1f))
        Text(
            "%02d:%02d".format(durationSec / 60, durationSec % 60), style = TodokText.Hint12Regular, color = TodokColors.G6,
            maxLines = 1, textAlign = TextAlign.End,
        )
    }
}
