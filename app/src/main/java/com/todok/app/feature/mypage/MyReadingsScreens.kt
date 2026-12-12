package com.todok.app.feature.mypage

import com.todok.app.core.designsystem.TodokToastHost
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Density
import com.todok.app.R
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.todok.app.core.audio.AudioPlayer
import com.todok.app.core.designsystem.*
import com.todok.app.core.ui.*
import com.todok.app.domain.model.*
import com.todok.app.domain.repository.PolicyType
import com.todok.app.domain.repository.ReadingRepository
import com.todok.app.feature.common.PlaybackControls
import com.todok.app.navigation.Routes
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

private fun ContentStatus.color() = when (this) {
    ContentStatus.PUBLISHED -> TodokColors.Orange
    ContentStatus.REJECTED -> TodokColors.Danger
    else -> TodokColors.BrownSoft
}

// ---------------- P2 내 낭독 관리 (P2-01 목록 · P2-02/03 숨겨진 낭독 · P2-04/05 삭제 확인/완료) ----------------

@HiltViewModel
class MyReadingsViewModel @Inject constructor(private val repo: ReadingRepository) : BaseViewModel() {
    private val _items = MutableStateFlow<Load<List<MyReading>>>(Load.Loading)
    val items: StateFlow<Load<List<MyReading>>> = _items.asStateFlow()
    fun reload() { viewModelScope.launch { if (_items.value !is Load.Success) _items.value = Load.Loading; _items.value = loadCatching { repo.myReadings() } } }

    /** 고른 낭독을 모두 지운다. 끝나면 목록을 새로 받고 [done] */
    fun deleteAll(ids: Collection<String>, done: () -> Unit) = launchCatching {
        ids.forEach { repo.delete(it) }
        _items.value = loadCatching { repo.myReadings() }
        done()
    }
}

/** 피그마 628 폭 프레임 값을 1.5252 로 나눠 옮겼다(412 폭 디자인 · 높이 893 기준으로 화면 높이에 비례해 키우고 줄인다). */
internal val P2Title = TodokText.style(FontWeight.SemiBold, 18f, 26f, 0f)
private val P2CardTitle = TodokText.style(FontWeight.SemiBold, 18f, 26f, 0f)
internal val P2CardSub = TodokText.style(FontWeight.Medium, 12f, 16f, 0.3f)
private val P2Chip = TodokText.style(FontWeight.Medium, 13.08f, 18.7f, 0.19f)
private val P2Link = TodokText.style(FontWeight.Medium, 10.58f, 14.1f, 0.27f)
private val P2BackText = TodokText.style(FontWeight.Normal, 30f, 43.5f, 0f)
private val P2Arrow = TodokText.style(FontWeight.Normal, 28.5f, 41.3f, 0f)
private val P2SheetTitle = TodokText.style(FontWeight.SemiBold, 20.55f, 28f, -0.4f)
private val P2SheetSub = TodokText.style(FontWeight.Medium, 12.15f, 16.8f, 0.24f)
private val P2SheetBtn = TodokText.style(FontWeight.Medium, 17f, 24f, 0f)
/** 내 낭독 상태 칩(공개중 · 비공개 · 확인중 · 신고됨). 내 낭독 상세와 청취 화면(내 낭독)이 같이 쓴다. */
@Composable
internal fun MyStatusChip(status: ContentStatus, modifier: Modifier = Modifier) {
    val chip = status.p2Chip()
    val bg = if (status == ContentStatus.WITHDRAWN) Color(0xFFDEDCDA) else chip.bg
    val fg = if (status == ContentStatus.WITHDRAWN) TodokColors.G6 else chip.fg
    Row(
        modifier.clip(RoundedCornerShape(22.42.dp)).background(bg).padding(horizontal = 14.95.dp, vertical = 7.47.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) { Text(chip.label, style = P2Chip, color = fg, maxLines = 1) }
}

private val P2Gray = Color(0xFF8B8B8B)
internal val P2G5 = Color(0xFF898683)
private val P2Orange = Color(0xFFEF662A)
private val P2Coral = Color(0xFFFF7C62)

/** 낭독 길이: 27s · 1m 18s */
private fun readingLength(sec: Int) = if (sec < 60) "${sec}s" else "${sec / 60}m ${sec % 60}s"

private class P2ChipData(val label: String, val bg: Color, val fg: Color)

private fun ContentStatus.p2Chip(): P2ChipData = when (this) {
    ContentStatus.PUBLISHED -> P2ChipData("공개중", Color(0xFFD2F8BF), Color(0xFF4C9A5B))
    ContentStatus.REVIEWING -> P2ChipData("확인중", Color(0xFFFFD48F), Color(0xFFAE761E))
    ContentStatus.REJECTED -> P2ChipData("신고됨", Color(0xFFFFB59D), Color(0xFFAD2525))
    else -> P2ChipData("비공개", Color(0xFFD4D4D4), Color(0xFF535353)) // 내림(회수)한 낭독
}

/** 첫 화면에 보이는 낭독(공개중 · 비공개) / 숨겨진 낭독(확인중 · 신고됨) */
private fun MyReading.isHidden() = status == ContentStatus.REVIEWING || status == ContentStatus.REJECTED

/** 마이페이지 계열 공통 바탕: 흰색 + 아래쪽 코랄 번짐. 하단 탭은 앱 공통 탭이 맡는다. */
@Composable
internal fun P2Page(ready: Boolean, content: @Composable BoxScope.(k: Float) -> Unit) {
    StatusBarIcons(light = false)
    BoxWithConstraints(Modifier.fillMaxSize().background(Color.White)) {
        val k = maxHeight.value / 893f
        val base = LocalDensity.current
        val shown by animateFloatAsState(if (ready) 1f else 0f, tween(220), label = "p2Fade") // 준비되면 화면 전체가 한꺼번에 나타난다
        CompositionLocalProvider(LocalDensity provides Density(base.density * k, base.fontScale)) {
            Box(Modifier.fillMaxSize().graphicsLayer { alpha = shown }) {
                Box(Modifier.offset(y = 606.3.dp).fillMaxWidth().height(280.3.dp).background(Brush.verticalGradient(listOf(Color(0x00FFDDD0), TodokColors.CoralLight))))
                content(k)
            }
        }
    }
}

@Composable
internal fun BoxScope.P2Back(onClick: () -> Unit) {
    Box(Modifier.offset(x = 10.dp, y = 43.3.dp).clip(CircleShape).clickable(role = Role.Button, onClickLabel = "뒤로", onClick = onClick).padding(horizontal = 10.dp, vertical = 2.dp)) {
        Text("‹", style = P2BackText, color = TodokColors.G4)
    }
}

/** 낭독 카드: 제목 · 날짜 · 길이 · 상태 칩 · 오른쪽 `›`(고르기 모드에서는 동그라미) */
@Composable
private fun ReadingRow(r: MyReading, selecting: Boolean, selected: Boolean, onClick: () -> Unit) {
    val chip = r.status.p2Chip()
    val zone = java.time.ZoneId.systemDefault()
    val date = r.uploadedAt.atZone(zone).toLocalDate()
    Box(
        Modifier.width(361.7.dp).height(96.9.dp).clip(RoundedCornerShape(20.55.dp)).background(Color.White)
            .border(0.93.dp, TodokColors.CoralLight, RoundedCornerShape(20.55.dp)).clickable(role = Role.Button, onClick = onClick),
    ) {
        Column(Modifier.offset(x = 23.82.dp, y = 26.17.dp).width(180.dp)) {
            Text(r.passageTitle, style = P2CardTitle, color = TodokColors.Ink, maxLines = 1)
            Text("${date.monthValue}월 ${date.dayOfMonth}일 업로드 ·  ${readingLength(r.durationSec)}", style = P2CardSub, color = P2G5, maxLines = 1)
        }
        Box(
            Modifier.offset(x = if (selecting) 244.3.dp else 252.7.dp, y = 31.3.dp).clip(RoundedCornerShape(22.42.dp)).background(chip.bg).padding(horizontal = 14.95.dp, vertical = 7.47.dp),
        ) { Text(chip.label, style = P2Chip, color = chip.fg, maxLines = 1) }
        if (selecting) {
            Box(
                Modifier.offset(x = 321.4.dp, y = 38.12.dp).size(20.dp).clip(CircleShape).background(if (selected) P2Orange else Color.White)
                    .border(1.5.dp, Color(0xFFC9B5A3), CircleShape),
            )
        } else Text("›", style = P2Arrow, color = P2Gray, modifier = Modifier.offset(x = 326.5.dp, y = 25.3.dp))
    }
}

@Composable
private fun EmptyP2(text: String, modifier: Modifier = Modifier) {
    Text(text, style = P2CardSub.copy(fontSize = androidx.compose.ui.unit.TextUnit(13f, androidx.compose.ui.unit.TextUnitType.Sp)), color = P2G5, textAlign = TextAlign.Center, modifier = modifier.fillMaxWidth())
}

/** P2-01 내 낭독 관리: 공개중 · 비공개 낭독 목록 + 오른쪽 위 [숨겨진 낭독 보기>] */
@Composable
fun MyReadingsScreen(onBack: () -> Unit, onOpen: (String) -> Unit, onHidden: () -> Unit, vm: MyReadingsViewModel = hiltViewModel()) {
    val items by vm.items.collectAsStateWithLifecycle()
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { vm.reload() }
    P2Page(ready = items !is Load.Loading) {
        P2Back(onBack)
        Text("내 낭독 관리", style = P2Title, color = TodokColors.Ink, modifier = Modifier.offset(x = 42.dp, y = 56.05.dp))
        Text(
            "숨겨진 낭독 보기>", style = P2Link, color = P2G5, maxLines = 1,
            modifier = Modifier.offset(x = 296.dp, y = 59.dp).clip(RoundedCornerShape(8.dp)).clickable(role = Role.Button, onClick = onHidden).padding(horizontal = 10.dp, vertical = 3.dp),
        )
        when (val st = items) {
            is Load.Success -> {
                val list = st.data.filter { !it.isHidden() }
                if (list.isEmpty()) EmptyP2("첫 낭독을 남겨볼까요?", Modifier.offset(y = 140.dp))
                else Column(
                    Modifier.align(Alignment.TopCenter).padding(top = 112.1.dp).width(361.7.dp).verticalScroll(rememberScrollState()).padding(bottom = 120.dp),
                    verticalArrangement = Arrangement.spacedBy(12.1.dp),
                ) { list.forEach { r -> ReadingRow(r, selecting = false, selected = false) { onOpen(r.id) } } }
            }
            is Load.Error -> ErrorBox(st.message, vm::reload, Modifier.offset(y = 140.dp))
            Load.Loading -> {}
        }
    }
}

private enum class DeleteSheet { NONE, CONFIRM, DONE }

/** P2-02 숨겨진 낭독(확인중 · 신고됨) / P2-03 고르기 / P2-04 삭제 확인 / P2-05 삭제 완료 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HiddenReadingsScreen(onBack: () -> Unit, onOpen: (String) -> Unit, vm: MyReadingsViewModel = hiltViewModel()) {
    val items by vm.items.collectAsStateWithLifecycle()
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { vm.reload() }
    var selecting by rememberSaveable { mutableStateOf(false) }
    var selected by rememberSaveable { mutableStateOf(setOf<String>()) }
    var sheet by rememberSaveable { mutableStateOf(DeleteSheet.NONE) }
    fun finishEdit() { selecting = false; selected = emptySet(); sheet = DeleteSheet.NONE }
    // 시스템 뒤로 가기: 고르는 중이면 고르기부터 끝낸다
    BackHandler(enabled = selecting && sheet == DeleteSheet.NONE) { finishEdit() }
    var screenK by remember { mutableStateOf(1f) }

    P2Page(ready = items !is Load.Loading) { k ->
        screenK = k
        P2Back { if (selecting) finishEdit() else onBack() }
        Text("숨겨진 낭독", style = P2Title, color = TodokColors.Ink, modifier = Modifier.align(Alignment.TopCenter).offset(y = 56.05.dp))
        val list = (items as? Load.Success)?.data?.filter { it.isHidden() }.orEmpty()
        // 오른쪽 위: [편집] → 고르는 중에는 [N 선택 삭제]
        if (!selecting) Text(
            "편집", style = P2Link, color = P2G5, textAlign = TextAlign.End, maxLines = 1,
            modifier = Modifier.offset(x = 304.7.dp, y = 59.dp).width(80.dp).clip(RoundedCornerShape(8.dp)).clickable(enabled = list.isNotEmpty(), role = Role.Button) { selecting = true }.padding(vertical = 3.dp),
        ) else {
            val n = selected.size
            Text(
                buildAnnotatedString {
                    if (n > 0) withStyle(SpanStyle(color = P2Orange)) { append("$n") }
                    append(if (n > 0) " 선택 삭제" else "선택 삭제")
                },
                style = P2Link, color = P2G5, textAlign = TextAlign.End, maxLines = 1,
                modifier = Modifier.offset(x = 264.7.dp, y = 59.dp).width(120.dp).clip(RoundedCornerShape(8.dp))
                    .clickable(enabled = n > 0, role = Role.Button) { sheet = DeleteSheet.CONFIRM }.padding(vertical = 3.dp),
            )
        }
        when (val st = items) {
            is Load.Success -> {
                if (list.isEmpty()) EmptyP2("숨겨진 낭독이 없어요", Modifier.offset(y = 140.dp))
                else Column(
                    Modifier.align(Alignment.TopCenter).padding(top = 109.06.dp).width(361.7.dp).verticalScroll(rememberScrollState()).padding(bottom = 120.dp),
                    verticalArrangement = Arrangement.spacedBy(12.1.dp),
                ) {
                    list.forEach { r ->
                        ReadingRow(r, selecting, r.id in selected) {
                            if (selecting) selected = if (r.id in selected) selected - r.id else selected + r.id else onOpen(r.id)
                        }
                    }
                }
            }
            is Load.Error -> ErrorBox(st.message, vm::reload, Modifier.offset(y = 140.dp))
            Load.Loading -> {}
        }
    }

    // P2-04 삭제 확인 / P2-05 삭제 완료 바텀시트
    if (sheet != DeleteSheet.NONE) MyDeleteSheet(
        done = sheet == DeleteSheet.DONE, k = screenK, confirmTitle = "선택된 내 목소리를 모두 지울까요?",
        onCancel = { sheet = DeleteSheet.NONE }, onConfirm = { vm.deleteAll(selected) { sheet = DeleteSheet.DONE } },
        onDone = { finishEdit() }, onDismiss = { if (sheet == DeleteSheet.CONFIRM) sheet = DeleteSheet.NONE else finishEdit() },
    )
}

/** 삭제 확인(P2-04 · P3) / 삭제 완료(P2-05 · P3) 바텀시트. 피그마 좌표(628 폭 ÷ 1.5252)를 [k] 로 키운다. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MyDeleteSheet(
    done: Boolean, k: Float, confirmTitle: String,
    onCancel: () -> Unit, onConfirm: () -> Unit, onDone: () -> Unit, onDismiss: () -> Unit,
) {
    val confirm = !done
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp), containerColor = Color.White,
        scrimColor = TodokColors.DimOverlay, tonalElevation = 0.dp, dragHandle = null,
    ) {
        val base = LocalDensity.current
        CompositionLocalProvider(LocalDensity provides Density(base.density * k, base.fontScale)) {
            Box(Modifier.fillMaxWidth().height(if (confirm) 308.4.dp else 175.8.dp)) {
                Box(Modifier.align(Alignment.TopCenter).offset(y = 9.3.dp).size(40.dp, 5.1.dp).clip(RoundedCornerShape(3.dp)).background(Color(0xFFE6D5C3)))
                if (confirm) Image(
                    painterResource(R.drawable.mascot_cry), contentDescription = null,
                    modifier = Modifier.align(Alignment.TopCenter).offset(x = 0.5.dp, y = 30.8.dp).size(209.3.dp, 157.dp),
                )
                Text(
                    if (confirm) confirmTitle else "삭제되었어요", style = P2SheetTitle, color = Color.Black, textAlign = TextAlign.Center,
                    modifier = Modifier.align(Alignment.TopCenter).offset(y = if (confirm) 180.4.dp else 42.1.dp),
                )
                Text(
                    if (confirm) "삭제하면 되돌릴 수 없어요" else "이 목소리는 더이상 보이지 않아요.", style = P2SheetSub, color = TodokColors.G6, textAlign = TextAlign.Center,
                    modifier = Modifier.align(Alignment.TopCenter).offset(y = if (confirm) 210.2.dp else 71.9.dp),
                )
                if (confirm) Row(Modifier.align(Alignment.TopCenter).offset(y = 250.4.dp), horizontalArrangement = Arrangement.spacedBy(7.5.dp)) {
                    Box(
                        Modifier.width(170.dp).height(58.dp).clip(RoundedCornerShape(16.dp)).background(Color.White).border(0.93.dp, P2Coral, RoundedCornerShape(16.dp))
                            .clickable(role = Role.Button, onClick = onCancel),
                        contentAlignment = Alignment.Center,
                    ) { Text("취소하기", style = P2SheetBtn, color = P2Coral) }
                    Box(
                        Modifier.width(170.dp).height(58.dp).clip(RoundedCornerShape(16.dp)).background(TodokColors.CoralPrimary)
                            .clickable(role = Role.Button, onClick = onConfirm),
                        contentAlignment = Alignment.Center,
                    ) { Text("삭제하기", style = P2SheetBtn, color = Color.White) }
                } else Box(
                    Modifier.align(Alignment.TopCenter).offset(y = 117.8.dp).width(362.dp).height(58.dp).clip(RoundedCornerShape(16.dp)).background(TodokColors.CoralPrimary)
                        .clickable(role = Role.Button, onClick = onDone),
                    contentAlignment = Alignment.Center,
                ) { Text("돌아가기", style = P2SheetBtn, color = Color.White) }
            }
        }
        Spacer(Modifier.windowInsetsPadding(WindowInsets.navigationBars).height(24.dp))
    }
}

/**
 * P3 설정 바텀시트: [낭독 공개] · [낭독 비공개] · 구분선 · [낭독 삭제하기].
 * 지금 상태(공개/비공개) 줄은 코랄색과 ✓ 로 표시한다. 확인중 · 신고됨 낭독은 상태를 바꿀 수 없어 삭제만 보여 준다.
 * 줄을 누를 때의 물결(눌림) 모양은 사각형이 아니라 둥근 모서리로 자른다.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ReadingSettingsSheet(status: ContentStatus?, onPublic: () -> Unit, onPrivate: () -> Unit, onDelete: () -> Unit, onDismiss: () -> Unit) {
    val changeable = status == ContentStatus.PUBLISHED || status == ContentStatus.WITHDRAWN
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp), containerColor = Color.White,
        scrimColor = TodokColors.DimOverlay, tonalElevation = 0.dp,
        dragHandle = { Box(Modifier.padding(top = 12.dp).size(40.dp, 5.dp).clip(RoundedCornerShape(3.dp)).background(Color(0xFFE6D5C3))) },
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
            Spacer(Modifier.height(24.dp))
            Text("설정", style = TodokText.SectionTitle, color = Color.Black, modifier = Modifier.padding(start = 12.dp))
            Spacer(Modifier.height(14.dp))
            if (changeable) {
                SettingsRow(R.drawable.ic_set_unlock, "낭독 공개", selected = status == ContentStatus.PUBLISHED, onClick = onPublic)
                SettingsRow(R.drawable.ic_set_lock, "낭독 비공개", selected = status == ContentStatus.WITHDRAWN, onClick = onPrivate)
                Box(Modifier.padding(horizontal = 12.dp, vertical = 8.dp).fillMaxWidth().height(1.dp).background(TodokColors.CoralLight))
            }
            SettingsRow(R.drawable.ic_set_cross, "낭독 삭제하기", selected = false, onClick = onDelete)
        }
        Spacer(Modifier.windowInsetsPadding(WindowInsets.navigationBars).height(28.dp))
    }
}

@Composable
private fun SettingsRow(@androidx.annotation.DrawableRes icon: Int, label: String, selected: Boolean, onClick: () -> Unit) {
    val tint = if (selected) TodokColors.CoralPrimary else Color(0xFF141414)
    Row(
        Modifier.fillMaxWidth().height(50.dp).clip(RoundedCornerShape(14.dp)).clickable(role = Role.Button, onClick = onClick).padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(24.dp), contentAlignment = Alignment.Center) { Icon(painterResource(icon), contentDescription = null, tint = tint) }
        Spacer(Modifier.width(18.dp))
        Text(label, style = TodokText.SheetItem, color = tint, modifier = Modifier.weight(1f))
        if (selected) Icon(painterResource(R.drawable.ic_set_check), contentDescription = "선택됨", tint = Color.Unspecified)
    }
}

// ---------------- P3 내 낭독 상세 (공개중/비공개 · 삭제 확인/완료) ----------------

@HiltViewModel
class MyReadingDetailViewModel @Inject constructor(
    handle: SavedStateHandle,
    private val repo: ReadingRepository,
    player: AudioPlayer,
) : PlaybackViewModel(player) {
    private val id = handle.toRoute<Routes.MyReadingDetail>().id

    private val _reading = MutableStateFlow<Load<MyReading>>(Load.Loading)
    val reading: StateFlow<Load<MyReading>> = _reading.asStateFlow()
    private val _reactions = MutableStateFlow<List<ReceivedReaction>>(emptyList())
    val reactions: StateFlow<List<ReceivedReaction>> = _reactions.asStateFlow()
    private var streamLoaded = false

    init { load() }

    fun load() {
        viewModelScope.launch {
            _reading.value = loadCatching { repo.myReading(id) }
            runCatching { _reactions.value = repo.myReadingReactions(id) }
        }
    }

    /** 처음 재생 버튼을 눌렀을 때 스트리밍 주소를 받는다 */
    fun play() = launchCatching {
        if (!streamLoaded) { player.playUrl(repo.streamUrl(id).url); streamLoaded = true } else togglePlay()
    }

    /** 설정 시트에서 [낭독 공개] · [낭독 비공개]를 고르면 공개 ↔ 비공개를 바꾼다(이미 그 상태면 아무 일도 없다). 바뀐 뒤 안내 문구를 [done] 으로 알린다. */
    fun setPublic(publish: Boolean, done: (String) -> Unit) = launchCatching {
        val r = (_reading.value as? Load.Success)?.data ?: return@launchCatching
        when {
            !publish && r.status == ContentStatus.PUBLISHED -> { pausePlayback(); repo.withdraw(id); load(); done("비공개처리 되었어요") }
            publish && r.status == ContentStatus.WITHDRAWN -> { repo.republish(id); load(); done("공개되었어요") }
        }
    }

    fun delete(done: () -> Unit) = launchCatching { pausePlayback(); repo.delete(id); done() }
}

private val P3Body = TodokText.style(FontWeight.Normal, 26.16f, 35.5f, -0.617f)
private val P3Time = TodokText.style(FontWeight.Normal, 11.2f, 16.2f, 0f)
private val P3Section = TodokText.style(FontWeight.Bold, 14f, 20.3f, 0f)
private val P3Reaction = TodokText.style(FontWeight.Normal, 12.15f, 17.6f, 0f)

/** P3 내 낭독 상세. 피그마 628 폭 프레임 값을 1.5252 로 나눴다. 글 카드 · 재생 줄 · 재생 버튼 · 받은 응원(아래로 스크롤). */
@Composable
fun MyReadingDetailScreen(onBack: () -> Unit, vm: MyReadingDetailViewModel = hiltViewModel()) {
    SecureScreen()
    val reading by vm.reading.collectAsStateWithLifecycle()
    val reactions by vm.reactions.collectAsStateWithLifecycle()
    val playback by vm.playback.collectAsStateWithLifecycle()
    var sheet by rememberSaveable { mutableStateOf(DeleteSheet.NONE) }
    var menu by rememberSaveable { mutableStateOf(false) }
    var toast by remember { mutableStateOf<String?>(null) }
    var screenK by remember { mutableStateOf(1f) }
    val snackbar = remember { SnackbarHostState() }
    CollectMessages(vm.messages, snackbar)
    LaunchedEffect(toast) { if (toast != null) { kotlinx.coroutines.delay(1800); toast = null } }
    LaunchedEffect(playback.failed) { if (playback.failed) toast = "재생하지 못했어요" }

    P2Page(ready = reading !is Load.Loading) { k ->
        screenK = k
        val r = (reading as? Load.Success)?.data
        if (r == null) {
            P2Back(onBack)
            (reading as? Load.Error)?.let { ErrorBox(it.message, vm::load, Modifier.offset(y = 140.dp)) }
            return@P2Page
        }
        val dur = if (playback.durationMs > 0) playback.durationMs else r.durationSec * 1000L
        val frac = (playback.positionMs.toFloat() / dur.coerceAtLeast(1)).coerceIn(0f, 1f)
        val contentH = (600.7f + maxOf(reactions.size, 1) * 57.9f + 170f).dp

        // 스크롤되는 본문
        Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            Box(Modifier.fillMaxWidth().height(contentH)) {
                // 글 카드 (6줄이 보이고 아래는 서서히 흐려진다. 카드 안에서 더 읽으려면 위로 밀어 올린다)
                Box(
                    Modifier.align(Alignment.TopCenter).offset(x = 0.5.dp, y = 119.6.dp).width(345.7.dp).height(290.6.dp)
                        .clip(RoundedCornerShape(11.2.dp)).background(Color.White).border(0.93.dp, TodokColors.CoralLight, RoundedCornerShape(11.2.dp)),
                ) {
                    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 34.6.dp, top = 39.2.dp, end = 20.dp, bottom = 100.dp)) {
                        Text(r.body, style = P3Body, color = TodokColors.Ink)
                    }
                    Box(
                        Modifier.align(Alignment.BottomCenter).offset(y = (-0.93).dp).width(321.4.dp).height(128.dp)
                            .background(Brush.verticalGradient(listOf(Color(0x00FFFFFF), Color.White))),
                    )
                }
                if (r.status == ContentStatus.REJECTED) {
                    Text(
                        "안전 기준에 맞지 않아 공개되지 않았어요.", style = P2CardSub.copy(fontSize = androidx.compose.ui.unit.TextUnit(13f, androidx.compose.ui.unit.TextUnitType.Sp)),
                        color = TodokColors.G6, textAlign = TextAlign.Center, modifier = Modifier.align(Alignment.TopCenter).offset(y = 440.dp).fillMaxWidth(),
                    )
                } else {
                    // 진행 줄 (x=55.1, y=430.7, 300.8 × 5.6) · 시간
                    Box(
                        Modifier.offset(x = 55.1.dp, y = 430.7.dp).width(300.8.dp).height(5.6.dp).clip(RoundedCornerShape(2.8.dp)).background(Color.White)
                            .border(0.93.dp, TodokColors.CoralLight, RoundedCornerShape(2.8.dp))
                            .pointerInput(dur) { detectTapGestures { o -> vm.seekTo((o.x / size.width * dur).toLong()) } },
                    ) { Box(Modifier.fillMaxHeight().fillMaxWidth(frac).background(P2Orange)) }
                    Text(formatDuration((playback.positionMs / 1000).toInt()), style = P3Time, color = P2Coral, modifier = Modifier.offset(x = 55.1.dp, y = 445.6.dp))
                    Text(formatDuration((dur / 1000).toInt()), style = P3Time, color = P2Coral, textAlign = TextAlign.End, modifier = Modifier.offset(x = 295.9.dp, y = 445.6.dp).width(60.dp))
                    // 재생 버튼 (지름 67.3, y=469.9)
                    Box(
                        Modifier.align(Alignment.TopCenter).offset(y = 469.9.dp).size(67.3.dp).clip(CircleShape)
                            .background(Brush.verticalGradient(listOf(Color(0xFFFF7D5E), Color(0xFFFF5937))))
                            .clickable(role = Role.Button, onClickLabel = if (playback.isPlaying) "일시정지" else "재생") { vm.play() },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (playback.isPlaying) Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            repeat(2) { Box(Modifier.size(5.5.dp, 22.dp).clip(RoundedCornerShape(2.dp)).background(Color.White)) }
                        } else androidx.compose.foundation.Canvas(Modifier.size(22.dp, 25.dp).offset(x = 2.dp)) {
                            val path = androidx.compose.ui.graphics.Path().apply { moveTo(0f, 0f); lineTo(0f, size.height); lineTo(size.width, size.height / 2); close() }
                            drawPath(path, Color.White)
                            drawPath(path, Color.White, style = androidx.compose.ui.graphics.drawscope.Stroke(width = 3.dp.toPx(), join = androidx.compose.ui.graphics.StrokeJoin.Round))
                        }
                    }
                }
                // 받은 응원: 개수 합계 없이 한 건씩
                Text("받은 응원", style = P3Section, color = Color.Black, modifier = Modifier.offset(x = 40.2.dp, y = 570.8.dp))
                if (reactions.isEmpty()) Text("응원이 도착하면 여기에서 볼 수 있어요", style = P3Reaction, color = P2G5, modifier = Modifier.offset(x = 40.2.dp, y = 606.dp))
                reactions.forEachIndexed { i, rx ->
                    Box(
                        Modifier.offset(x = 36.4.dp, y = (600.7f + 57.9f * i).dp).width(338.2.dp).height(48.6.dp).clip(RoundedCornerShape(13.1.dp))
                            .background(Color.White).border(0.93.dp, TodokColors.CoralLight, RoundedCornerShape(13.1.dp)),
                    ) {
                        Text(
                            "누군가 \"${rx.type.label}\"를 보냈어요 · ${rx.receivedAt.notificationTimeText()}", style = P3Reaction, color = Color.Black, maxLines = 1,
                            modifier = Modifier.offset(x = 15.dp, y = 14.dp).width(308.dp),
                        )
                    }
                }
            }
        }
        // 머리줄: 스크롤돼도 글자가 겹치지 않게 흰 바탕을 깐다
        Box(Modifier.fillMaxWidth().height(108.dp).background(Color.White))
        P2Back(onBack)
        com.todok.app.core.designsystem.FitText(r.passageTitle, P2Title, TodokColors.Ink, Modifier.offset(x = 42.dp, y = 56.05.dp).width(215.dp), maxLines = 1)
        val chip = r.status.p2Chip()
        val toggleable = r.status == ContentStatus.PUBLISHED || r.status == ContentStatus.WITHDRAWN
        val chipBg = if (r.status == ContentStatus.WITHDRAWN) Color(0xFFDEDCDA) else chip.bg
        val chipFg = if (r.status == ContentStatus.WITHDRAWN) TodokColors.G6 else chip.fg
        // 공개 상태 칩: 보여 주기만 한다(눌러도 바뀌지 않는다). 바꾸려면 오른쪽 점 세 개의 설정 시트를 쓴다.
        Row(
            Modifier.offset(x = 285.dp, y = 52.3.dp).clip(RoundedCornerShape(22.42.dp)).background(chipBg).padding(horizontal = 14.95.dp, vertical = 7.47.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) { Text(chip.label, style = P2Chip, color = chipFg, maxLines = 1) }
        Box(
            Modifier.offset(x = 357.dp, y = 55.5.dp).size(28.dp).clip(CircleShape).clickable(role = Role.Button, onClickLabel = "설정") { menu = true },
            contentAlignment = Alignment.Center,
        ) { Icon(painterResource(R.drawable.ic_set_dots), contentDescription = "설정", tint = Color.Unspecified) }
        // 짧은 안내 알약 (비공개처리 되었어요)
        toast?.let {
            Box(
                Modifier.align(Alignment.TopCenter).offset(y = 719.3.dp).shadow(3.7.dp, RoundedCornerShape(20.55.dp)).clip(RoundedCornerShape(20.55.dp))
                    .background(Color(0xFF787878)).padding(horizontal = 14.dp, vertical = 2.2.dp),
                contentAlignment = Alignment.Center,
            ) { Text(it, style = P3Reaction, color = Color.White, maxLines = 1) }
        }
    }
    val cur = (reading as? Load.Success)?.data?.status
    if (menu) ReadingSettingsSheet(
        status = cur,
        onPublic = { menu = false; vm.setPublic(true) { msg -> toast = msg } },
        onPrivate = { menu = false; vm.setPublic(false) { msg -> toast = msg } },
        onDelete = { menu = false; sheet = DeleteSheet.CONFIRM },
        onDismiss = { menu = false },
    )
    if (sheet != DeleteSheet.NONE) MyDeleteSheet(
        done = sheet == DeleteSheet.DONE, k = screenK, confirmTitle = "진짜로 목소리를 삭제할까요?",
        onCancel = { sheet = DeleteSheet.NONE }, onConfirm = { vm.delete { sheet = DeleteSheet.DONE } },
        onDone = { sheet = DeleteSheet.NONE; onBack() }, onDismiss = { if (sheet == DeleteSheet.CONFIRM) sheet = DeleteSheet.NONE else { sheet = DeleteSheet.NONE; onBack() } },
    )
}

// ---------------- P4 개인정보처리방침 · 이용약관 ----------------

private val P4Meta = TodokText.style(FontWeight.Normal, 11.2f, 16.3f, 0f)
private val P4Heading = TodokText.style(FontWeight.Bold, 14f, 20.3f, 0f)
private val P4Body = TodokText.style(FontWeight.Normal, 12f, 18.5f, 0f)

/**
 * P4 개인정보처리방침(이용약관도 같은 모양). 제목 아래 "시행일 · 버전 · 개정 이력 ›", 그 아래 번호 붙은 항목들(굵은 제목 + 본문).
 * 내용은 서버에서 받은 최신 버전을 그대로 보여 준다(앱 업데이트 없이 바뀐다). 피그마의 회색 줄은 본문 자리 표시라서 실제 글로 채웠다.
 */
@Composable
fun PolicyScreen(onBack: () -> Unit, vm: PolicyViewModel = hiltViewModel()) {
    val policy by vm.policy.collectAsStateWithLifecycle()
    val title = if (vm.type == PolicyType.TERMS) "이용약관" else "개인정보처리방침"
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    P2Page(ready = policy !is Load.Loading) {
        val st = policy
        if (st is Load.Success) {
            val p = st.data
            Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                Column(
                    Modifier.fillMaxWidth().padding(start = 41.1.dp, end = 41.1.dp, top = 119.6.dp, bottom = 170.dp),
                    verticalArrangement = Arrangement.spacedBy(30.dp),
                ) {
                    p.sections.forEach { (heading, text) ->
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(heading, style = P4Heading, color = Color.Black)
                            Text(text, style = P4Body, color = TodokColors.G6)
                        }
                    }
                }
            }
            Box(Modifier.fillMaxWidth().height(108.dp).background(Color.White))
            Text(
                "시행일 ${p.effectiveDate} · 버전 ${p.version.removePrefix("v")} · 개정 이력 ›", style = P4Meta, color = Color(0xFF717171), maxLines = 1,
                modifier = Modifier.offset(x = 31.1.dp, y = 80.dp).clip(RoundedCornerShape(8.dp))
                    .clickable(role = Role.Button) { scope.launch { snackbar.currentSnackbarData?.dismiss(); snackbar.showSnackbar("준비 중이에요") } }
                    .padding(horizontal = 10.dp, vertical = 2.2.dp),
            )
        } else Box(Modifier.fillMaxWidth().height(108.dp).background(Color.White))
        P2Back(onBack)
        Text(title, style = P2Title, color = TodokColors.Ink, maxLines = 1, modifier = Modifier.offset(x = 42.dp, y = 56.05.dp))
        if (st is Load.Error) ErrorBox(st.message, vm::load, Modifier.offset(y = 140.dp))
        TodokToastHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = 150.dp)) // 하단 탭(높이 약 136) 위에 뜨도록
    }
}
