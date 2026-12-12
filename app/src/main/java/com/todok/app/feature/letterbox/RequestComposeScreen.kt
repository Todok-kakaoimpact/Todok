package com.todok.app.feature.letterbox

import com.todok.app.core.designsystem.TodokToastHost
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.todok.app.R
import com.todok.app.core.designsystem.NavBarScrim
import com.todok.app.core.designsystem.StatusBarIcons
import com.todok.app.core.designsystem.TodokColors
import com.todok.app.core.designsystem.TodokText
import com.todok.app.core.designsystem.figmaShadow
import com.todok.app.core.ui.BaseViewModel
import com.todok.app.core.ui.CollectMessages
import com.todok.app.core.ui.userMessage
import com.todok.app.domain.model.ErrorCode
import com.todok.app.domain.model.ServiceConfig
import com.todok.app.domain.model.TodokException
import com.todok.app.domain.model.errorMessage
import com.todok.app.domain.repository.LetterRepository
import com.todok.app.domain.repository.UserRepository
import com.todok.app.feature.home.TitleBar
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.Instant
import javax.inject.Inject

@HiltViewModel
class RequestComposeViewModel @Inject constructor(private val letters: LetterRepository, private val users: UserRepository) : BaseViewModel() {
    val title = MutableStateFlow("")
    val body = MutableStateFlow("")
    private val _examples = MutableStateFlow<List<String>>(emptyList())
    val examples: StateFlow<List<String>> = _examples.asStateFlow()
    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()
    private val _nextAt = MutableStateFlow<Instant?>(null)
    val nextAt: StateFlow<Instant?> = _nextAt.asStateFlow()
    private val _submitting = MutableStateFlow(false)
    val submitting: StateFlow<Boolean> = _submitting.asStateFlow()
    private val _done = Channel<Unit>(Channel.BUFFERED)
    val done = _done.receiveAsFlow()

    init {
        viewModelScope.launch {
            runCatching { _examples.value = letters.examples() }
            runCatching { _nextAt.value = users.me().quota.nextRequestAt }
        }
    }

    fun setTitle(v: String) { title.value = v.take(ServiceConfig.REQUEST_TITLE_MAX); _error.value = null }
    fun setBody(v: String) { body.value = v.take(ServiceConfig.REQUEST_BODY_MAX); _error.value = null }
    /** 예시 문구를 누르면 입력창에 이어서 추가한다(글자 수 제한까지) */
    fun useExample(text: String) {
        val current = body.value
        setBody(if (current.isBlank()) text else "$current $text")
    }

    fun submit() {
        if (_submitting.value) return
        _submitting.value = true
        launchCatching(onError = { e ->
            _submitting.value = false
            // 금지어 · 피싱 패턴은 입력창 아래에 이유를 안내, 나머지는 스낵바
            if ((e as? TodokException)?.code == ErrorCode.TEXT_BLOCKED) _error.value = e.errorMessage()
            else { toast(e.userMessage()); (e as? TodokException)?.retryAt?.let { _nextAt.value = it } }
        }) {
            letters.createRequest(title.value.trim(), body.value.trim())
            _submitting.value = false
            _done.trySend(Unit)
        }
    }
}

/** Q1 듣고 싶은 말 요청하기 (연결 화면). 요청을 보내면 [onDone] 에 보낸 요청의 제목을 넘긴다. */
@Composable
fun RequestComposeScreen(onBack: () -> Unit, onDone: (title: String) -> Unit, vm: RequestComposeViewModel = hiltViewModel()) {
    val title by vm.title.collectAsStateWithLifecycle()
    val body by vm.body.collectAsStateWithLifecycle()
    val examples by vm.examples.collectAsStateWithLifecycle()
    val error by vm.error.collectAsStateWithLifecycle()
    val nextAt by vm.nextAt.collectAsStateWithLifecycle()
    val submitting by vm.submitting.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    CollectMessages(vm.messages, snackbar)
    LaunchedEffect(Unit) { vm.done.collect { onDone(vm.title.value.trim()) } }

    val cooldown = nextAt?.takeIf { it.isAfter(Instant.now()) }
    Box(Modifier.fillMaxSize()) {
        RequestComposeContent(
            title = title, body = body, examples = examples, error = error,
            buttonText = when {
                cooldown != null -> "${Duration.between(Instant.now(), cooldown).toHours().coerceAtLeast(1)}시간 뒤에 다시 요청할 수 있어요"
                submitting -> "보내는 중…"
                else -> "요청 보내기"
            },
            canSubmit = cooldown == null && !submitting && title.isNotBlank() && body.isNotBlank(),
            onTitle = vm::setTitle, onBody = vm::setBody, onExample = vm::useExample, onSubmit = vm::submit, onBack = onBack,
        )
        TodokToastHost(snackbar, Modifier.align(Alignment.TopCenter).padding(top = 100.dp))
    }
}

private val InputText = TodokText.style(FontWeight.Medium, 17f, 24f, 0f)
private val ChipText = TodokText.style(FontWeight.Medium, 13f, 18.005f, 0.252f)
private val FieldBorder = TodokColors.G6

/**
 * Q1 듣고 싶은 말 요청하기. 568 폭 프레임 값을 1.379 로 나눠 412 폭 기준으로 옮겼고, 화면 높이 비율(955 기준)로 같이 키우고 줄인다.
 * 위에서부터: 제목(y=88) · 편지 제목 입력(y=141) · 듣고 싶은 말 입력(y=252, 글자 수만 보이고 "읽는 데 약 N초"는 뺐다) · 이런 말은 어때요? 예시 칩(y=417) · 안내 카드(y=581) · [요청 보내기](y=825).
 * 키보드가 올라와도 화면은 위로 올라가거나 줄지 않는다. 키보드가 아래쪽(안내 카드 · 버튼)을 잠깐 덮는다.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RequestComposeContent(
    title: String,
    body: String,
    examples: List<String>,
    error: String?,
    buttonText: String,
    canSubmit: Boolean,
    onTitle: (String) -> Unit,
    onBody: (String) -> Unit,
    onExample: (String) -> Unit,
    onSubmit: () -> Unit,
    onBack: () -> Unit,
) {
    StatusBarIcons(light = false)
    val topInset = maxOf(44.dp, WindowInsets.statusBars.asPaddingValues().calculateTopPadding())
    BoxWithConstraints(Modifier.fillMaxSize().background(Color.White)) {
        // 키보드가 올라와도 화면이 위로 밀리거나 작아지지 않는다: 키보드가 없을 때의 화면 높이를 기억해 두고 그 높이로 그린다.
        // 키보드는 화면 아래(안내 카드 · 버튼)를 잠깐 덮을 뿐이다.
        val imeVisible = WindowInsets.isImeVisible
        var fullHeight by remember { mutableStateOf(maxHeight) }
        if (!imeVisible) fullHeight = maxHeight
        val k = fullHeight.value / 955f
        val base = LocalDensity.current
        CompositionLocalProvider(LocalDensity provides Density(base.density * k, base.fontScale)) {
            Box(Modifier.fillMaxWidth().wrapContentHeight(Alignment.Top, unbounded = true).height(955.dp)) {
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
                    Spacer(Modifier.height(88.dp))
                    Text("어떤 위로와 응원이 필요한지 적어보세요", style = TodokText.PageTitle, color = TodokColors.Ink)
                    Spacer(Modifier.height(23.dp)) // → 편지 제목(y=141)
                    FieldLabel("편지 제목")
                    Spacer(Modifier.height(5.dp))
                    Box(
                        Modifier.fillMaxWidth().height(64.dp).clip(RoundedCornerShape(16.dp)).background(Color.White)
                            .border(1.dp, FieldBorder, RoundedCornerShape(16.dp)).padding(horizontal = 16.dp),
                    ) {
                        BasicTextField(
                            value = title, onValueChange = onTitle, singleLine = true,
                            textStyle = InputText.copy(color = TodokColors.Ink), cursorBrush = SolidColor(TodokColors.CoralPrimary),
                            modifier = Modifier.fillMaxWidth().align(Alignment.CenterStart).padding(end = 52.dp),
                            decorationBox = { inner ->
                                Box { if (title.isEmpty()) Text("예) 오늘 너무 지칠 때", style = InputText, color = TodokColors.G4, maxLines = 1); inner() }
                            },
                        )
                        Text("${title.length}/${ServiceConfig.REQUEST_TITLE_MAX}", style = TodokText.EmptyBody14, color = TodokColors.G4, modifier = Modifier.align(Alignment.CenterEnd))
                    }
                    Spacer(Modifier.height(22.dp)) // → 듣고 싶은 말(y=252)
                    FieldLabel("듣고 싶은 말")
                    Spacer(Modifier.height(5.dp))
                    Box(
                        Modifier.fillMaxWidth().height(120.dp).clip(RoundedCornerShape(16.dp)).background(Color.White)
                            .border(1.dp, FieldBorder, RoundedCornerShape(16.dp)).padding(horizontal = 16.dp, vertical = 20.dp),
                    ) {
                        BasicTextField(
                            value = body, onValueChange = onBody,
                            textStyle = InputText.copy(color = TodokColors.Ink), cursorBrush = SolidColor(TodokColors.CoralPrimary),
                            modifier = Modifier.fillMaxWidth(),
                            decorationBox = { inner ->
                                Box { if (body.isEmpty()) Text("예) 내일 면접 잘 볼 수 있어.\n지금까지 정말 열심히 했잖아, 힘내!", style = InputText, color = TodokColors.G4); inner() }
                            },
                        )
                        Text(
                            "${body.length}/${ServiceConfig.REQUEST_BODY_MAX}",
                            style = TodokText.EmptyBody14, color = TodokColors.G4, modifier = Modifier.align(Alignment.BottomEnd),
                        )
                    }
                    // 금지어 · 피싱 패턴에 걸리면 이유를 입력창 아래에 보여 준다(칸 높이는 늘 20)
                    Box(Modifier.fillMaxWidth().height(20.dp), contentAlignment = Alignment.CenterStart) {
                        if (error != null) Text(error, style = TodokText.Hint12Regular, color = TodokColors.Danger, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    if (examples.isNotEmpty()) {
                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.Bottom) {
                            Text("이런 말은 어때요?", style = TodokText.RecordHint, color = TodokColors.G7)
                            Text("누르면 입력창에 추가돼요", style = TodokText.TagSmall, color = TodokColors.G5)
                        }
                        Spacer(Modifier.height(9.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            examples.forEach { ex ->
                                Box(
                                    Modifier.clip(RoundedCornerShape(34.dp)).background(Color.White).border(1.dp, TodokColors.G3, RoundedCornerShape(34.dp))
                                        .clickable(role = Role.Button) { onExample(ex) }.padding(horizontal = 15.dp, vertical = 8.dp),
                                ) { Text(ex, style = ChipText, color = TodokColors.G7, maxLines = 1) }
                            }
                        }
                    }
                    Spacer(Modifier.height(58.dp))
                    // 안내 카드: 살구색 · 모서리 16 · 안쪽 20
                    Column(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(TodokColors.CoralLight).padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text("· 운영팀 확인 후 등록돼요 (보통 2시간 소요 · 10~23시 확인)", style = ChipText, color = TodokColors.G6)
                        Text("· 등록 후 24시간 동안 위로 편지를 받을 수 있어요", style = ChipText, color = TodokColors.G6)
                        Text("· 24시간 동안 답장이 없으면 요청은 자동으로 사라져요", style = ChipText, color = TodokColors.G6)
                    }
                    Spacer(Modifier.height(170.dp)) // 아래 버튼에 가리지 않게
                }
                Box(
                    Modifier.align(Alignment.BottomCenter).padding(bottom = 72.dp).width(362.dp).height(58.dp)
                        .clip(RoundedCornerShape(16.dp)).background(TodokColors.CoralPrimary.copy(alpha = if (canSubmit) 1f else 0.4f))
                        .clickable(enabled = canSubmit, role = Role.Button, onClick = onSubmit),
                    contentAlignment = Alignment.Center,
                ) { Text(buttonText, style = TodokText.ButtonLarge, color = Color.White, maxLines = 1) }
            }
        }
        Column(Modifier.fillMaxSize().padding(top = topInset)) { TitleBar("", onBack) }
        NavBarScrim() // 피그마 Navigation bar 의 회색 그라데이션
    }
}

@Composable
private fun FieldLabel(text: String) {
    Text(text, style = TodokText.RecordHint, color = TodokColors.G7)
}

/**
 * Q2 요청 확인 중. 568 폭 프레임 값을 1.379 로 나눠 412 폭 기준으로 옮겼고, 화면 높이 비율(955 기준)로 같이 키우고 줄인다.
 * 따뜻한 빛 배경 위에: 글을 쓰는 새 캐릭터(267, y=133) · "요청을 보냈어요"(y=444) · 안내 두 줄 · 메시지 카드(보낸 요청 제목 + 확인 중, y=717) · [편지함으로](y=825).
 */
@Composable
fun RequestSentScreen(title: String, onHome: () -> Unit) {
    StatusBarIcons(light = false)
    BoxWithConstraints(Modifier.fillMaxSize().background(Color.White)) {
        Image(painterResource(R.drawable.bg_letter_sent), contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        val k = maxHeight.value / 955f
        val base = LocalDensity.current
        CompositionLocalProvider(LocalDensity provides Density(base.density * k, base.fontScale)) {
            Box(Modifier.fillMaxSize()) {
                Image(
                    painterResource(R.drawable.mascot_request_writing), contentDescription = null,
                    modifier = Modifier.align(Alignment.TopCenter).offset(y = 133.dp).size(267.dp), contentScale = ContentScale.Crop,
                )
                Column(
                    Modifier.offset(y = 444.dp).fillMaxWidth().padding(horizontal = 35.dp),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text("요청을 보냈어요", style = SentTitle, color = TodokColors.Ink, textAlign = TextAlign.Center)
                    Text("운영팀이 확인하고 있어요.\n올라가면 알림으로 알려드릴게요.", style = SentBody, color = TodokColors.G5, textAlign = TextAlign.Center)
                }
                // Card/Message: 보낸 요청의 제목과 "확인 중". 흰빛 바탕 · 테두리 #FFDDD0 · 모서리 18 · 주황빛 그림자
                val shape = RoundedCornerShape(18.dp)
                Row(
                    Modifier.align(Alignment.TopCenter).offset(y = 717.dp).width(362.dp).height(97.dp)
                        .figmaShadow(shape, blur = 23.dp, color = Color(0x1CEF662A))
                        .clip(shape).background(Color(0xFFFCFCFF)).border(1.dp, TodokColors.CoralLight, shape)
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(34.dp), verticalAlignment = Alignment.CenterVertically,
                ) {
                    // 피그마는 캐릭터 그림을 칸(64×63) 안에서 확대해 얼굴만 보이게 잘랐다(가로 134% · 세로 169% · 왼쪽 -17% · 위 -8.5%)
                    Box(Modifier.size(64.dp, 63.dp).clip(androidx.compose.ui.graphics.RectangleShape)) {
                        Image(
                            painterResource(R.drawable.mascot_request_card), contentDescription = null,
                            modifier = Modifier.wrapContentSize(Alignment.TopStart, unbounded = true).offset(x = (-11).dp, y = (-5.4).dp).size(86.dp, 106.8.dp),
                            contentScale = ContentScale.FillBounds,
                        )
                    }
                    // 제목은 항상 같은 자리(캐릭터 오른쪽)에서 시작한다. 길면 제목만 …으로 줄고 "확인 중"은 그대로 보인다.
                    Row(Modifier.weight(1f), horizontalArrangement = Arrangement.Start, verticalAlignment = Alignment.CenterVertically) {
                        Text(title, style = InputText, color = TodokColors.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                        Text("  확인 중", style = InputText, color = TodokColors.Ink, maxLines = 1, softWrap = false)
                    }
                }
                Box(
                    Modifier.align(Alignment.TopCenter).offset(y = 825.dp).width(362.dp).height(58.dp)
                        .clip(RoundedCornerShape(16.dp)).background(TodokColors.CoralPrimary)
                        .clickable(role = Role.Button, onClick = onHome),
                    contentAlignment = Alignment.Center,
                ) { Text("편지함으로", style = TodokText.ButtonLarge, color = Color.White, maxLines = 1) }
            }
        }
        NavBarScrim() // 피그마 Navigation bar 의 회색 그라데이션
    }
}
