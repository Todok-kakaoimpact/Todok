package com.todok.app.feature.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.Image
import com.todok.app.core.designsystem.ProfileIcons
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.todok.app.domain.repository.NicknameCheck
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.todok.app.R
import com.todok.app.core.designsystem.NavBarScrim
import com.todok.app.core.designsystem.StatusBarIcons
import com.todok.app.core.designsystem.TodokColors
import com.todok.app.core.designsystem.TodokModal
import com.todok.app.core.designsystem.TodokText

private val SignBase = Color(0xFFFFF8E9)
private val G1 = Color(0xFFF5F4F2)
private val G5 = Color(0xFF898683)
private val GreenDark = Color(0xFF709E35)
private val ErrorRed = Color(0xFFE5342B)
private val HeaderTitle = TodokText.style(FontWeight.SemiBold, 20f, 28f, -0.24f)
private val NickText = TodokText.style(FontWeight.Medium, 17f, 24f, 0f)
private val HintText = TodokText.style(FontWeight.Medium, 13f, 18.005f, 0.2522f)

/** 아이콘 색 5가지(피그마 Profile_bg): 기본(크림) · 코랄 · 노랑 · 연두 · 회색 */
private val IconColors = com.todok.app.core.designsystem.ProfileIcons.Colors

/**
 * 닉네임 상태. EMPTY · TOO_SHORT · BAD_CHAR 는 앱이 바로 판단하고,
 * 그 검사를 통과하면 서버에 물어서 CHECKING(확인 중) → OK / TAKEN(이미 사용 중) / BANNED(금지어) / INVALID(형식 오류) / CHECK_FAILED(확인 실패)가 된다.
 */
private enum class NickState { EMPTY, TOO_SHORT, BAD_CHAR, CHECKING, TAKEN, BANNED, INVALID, CHECK_FAILED, OK }

/** 앱이 바로 판단하는 검사. 통과하면 OK(서버 확인 전). 내 지금 닉네임은 그대로 써도 된다(프로필 수정). */
private fun checkNickname(s: String): NickState = when {
    s.isEmpty() -> NickState.EMPTY
    !s.all { it.isLetterOrDigit() } -> NickState.BAD_CHAR // 공백 · 특수문자 불가
    s.length < 2 -> NickState.TOO_SHORT
    else -> NickState.OK
}

/**
 * S5 가입(+ S5-02 닉네임 미입력 · S5-03 닉네임 오류 · S5-04 사용 가능 · D2 가입 중 나가기 확인).
 * 피그마 412×955 프레임 그대로 화면 높이 비율로 키우고 줄인다(키보드가 올라와도 화면은 밀리지 않는다).
 * 닉네임 2~10자, 특수문자 · 공백 불가. 사용할 수 있을 때만 [토독 시작하기]가 코랄이 된다.
 * 뒤로가기(<)와 시스템 뒤로 가기는 "가입을 그만둘까요?" 팝업을 띄우고, [나가기]면 [onExit].
 * 아이콘 색 5가지 중 하나를 고르면 아래 큰 동그라미 배경이 바뀐다(처음은 코랄).
 * 가입 때만: 동그라미 아래에 [기관 초대코드](선택) 입력칸(피그마에 없는 추가). 비워 두면 그냥 가입된다.
 * [editing]=true 면 마이페이지의 프로필 수정: 제목 「프로필 수정」 · 지금 닉네임/색으로 채워짐 · 버튼 [저장] · 초대코드 칸 없음 · 나가기 확인 없음.
 */
/** 서버 닉네임 확인 상태. 입력이 400ms 멈추면 서버에 묻고, 입력이 바뀌면 이전 확인은 취소한다. */
sealed interface NicknameCheckState {
    data object Idle : NicknameCheckState
    data class Checking(val nickname: String) : NicknameCheckState
    data class Done(val nickname: String, val result: NicknameCheck) : NicknameCheckState
    data class Failed(val nickname: String) : NicknameCheckState
}

@dagger.hilt.android.lifecycle.HiltViewModel
class NicknameCheckViewModel @javax.inject.Inject constructor(
    private val users: com.todok.app.domain.repository.UserRepository,
) : androidx.lifecycle.ViewModel() {
    private val _state = kotlinx.coroutines.flow.MutableStateFlow<NicknameCheckState>(NicknameCheckState.Idle)
    val state: kotlinx.coroutines.flow.StateFlow<NicknameCheckState> = _state
    private var job: kotlinx.coroutines.Job? = null

    fun check(nickname: String) {
        job?.cancel()
        _state.value = NicknameCheckState.Checking(nickname)
        job = viewModelScope.launch {
            kotlinx.coroutines.delay(400) // 글자를 칠 때마다 서버를 부르지 않도록 잠깐 기다린다
            _state.value = try {
                NicknameCheckState.Done(nickname, users.checkNickname(nickname))
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                NicknameCheckState.Failed(nickname)
            }
        }
    }

    fun reset() { job?.cancel(); _state.value = NicknameCheckState.Idle }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SignUpScreen(
    onExit: () -> Unit, onStart: (nickname: String, iconId: Int, inviteCode: String) -> Unit,
    editing: Boolean = false, initialNickname: String = "", initialIconId: Int = ProfileIcons.DEFAULT_ID,
) {
    StatusBarIcons(light = false)
    val topInset = maxOf(44.dp, WindowInsets.statusBars.asPaddingValues().calculateTopPadding())
    var nickname by rememberSaveable { mutableStateOf(initialNickname) }
    var colorIndex by rememberSaveable { mutableStateOf(initialIconId) }
    var inviteCode by rememberSaveable { mutableStateOf("") }
    val inviteInteraction = remember { MutableInteractionSource() }
    val inviteFocused by inviteInteraction.collectIsFocusedAsState()
    var confirmExit by rememberSaveable { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    // 닉네임 확인: 앱이 바로 판단할 수 있는 것은 바로, 그 검사를 통과하면 입력이 잠깐 멈췄을 때 서버에 묻는다(금지어 · 중복)
    val nickVm: NicknameCheckViewModel = hiltViewModel()
    val server by nickVm.state.collectAsStateWithLifecycle()
    val local = checkNickname(nickname)
    val needsServer = local == NickState.OK && nickname != initialNickname
    LaunchedEffect(nickname) { if (needsServer) nickVm.check(nickname) else nickVm.reset() }
    val state = if (!needsServer) local else when (val sv = server) {
        is NicknameCheckState.Done -> if (sv.nickname != nickname) NickState.CHECKING else when (sv.result) {
            NicknameCheck.AVAILABLE -> NickState.OK
            NicknameCheck.DUPLICATE -> NickState.TAKEN
            NicknameCheck.BANNED -> NickState.BANNED
            NicknameCheck.INVALID_FORMAT -> NickState.INVALID
        }
        is NicknameCheckState.Failed -> if (sv.nickname == nickname) NickState.CHECK_FAILED else NickState.CHECKING
        else -> NickState.CHECKING
    }
    val ok = state == NickState.OK
    fun requestExit() { if (editing) onExit() else confirmExit = true }
    BackHandler { requestExit() }

    BoxWithConstraints(
        Modifier.fillMaxSize().background(SignBase).background(Brush.verticalGradient(0.424f to SignBase, 1f to TodokColors.CoralLight)),
    ) {
        // 키보드가 올라와도 화면이 밀리거나 작아지지 않게, 키보드가 없을 때의 높이를 기억해 그 높이로 그린다
        val imeVisible = WindowInsets.isImeVisible
        var fullHeight by remember { mutableStateOf(maxHeight) }
        if (!imeVisible) fullHeight = maxHeight
        val k = fullHeight.value / 955f
        val base = LocalDensity.current
        CompositionLocalProvider(LocalDensity provides Density(base.density * k, base.fontScale)) {
            // 초대코드 칸을 누르면 키보드에 가리지 않게 화면 내용을 위로 올린다
            val shift by animateDpAsState(if (inviteFocused) (-340).dp else 0.dp, label = "shift")
            Box(Modifier.fillMaxWidth().height(955.dp).offset(y = shift).clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { focusManager.clearFocus() }) {
                // 닉네임 입력 (y=128, 높이 65) + 안내/오류 문구
                Column(Modifier.align(Alignment.TopCenter).offset(y = 128.dp).width(372.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    val borderColor = when {
                        state == NickState.BAD_CHAR || state == NickState.TOO_SHORT && !focused || state == NickState.TAKEN || state == NickState.BANNED ||
                            state == NickState.INVALID || state == NickState.CHECK_FAILED -> ErrorRed
                        focused || ok -> TodokColors.G8
                        else -> TodokColors.G3
                    }
                    Row(
                        Modifier.fillMaxWidth().height(65.dp).clip(RoundedCornerShape(16.dp)).background(Color.White)
                            .border(1.dp, borderColor, RoundedCornerShape(16.dp)).padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(Modifier.weight(1f)) {
                            if (nickname.isEmpty()) Text("닉네임", style = NickText, color = TodokColors.G4, maxLines = 1)
                            BasicTextField(
                                value = nickname, onValueChange = { if (it.length <= 10) nickname = it.filter { c -> c != '\n' } },
                                singleLine = true, interactionSource = interaction,
                                textStyle = NickText.copy(color = TodokColors.G8), cursorBrush = SolidColor(TodokColors.CoralPrimary),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        if (focused || nickname.isNotEmpty()) Text("${nickname.length}/10", style = TodokText.Label13Medium, color = TodokColors.G4, maxLines = 1)
                    }
                    val (hint, hintColor) = when (state) {
                        NickState.BAD_CHAR -> "특수문자와 공백은 사용할 수 없어요" to ErrorRed
                        NickState.TOO_SHORT -> (if (focused) "2~10자, 특수문자 불가능" to TodokColors.G4 else "2자 이상 입력해 주세요" to ErrorRed)
                        NickState.CHECKING -> "닉네임을 확인하고 있어요" to TodokColors.G4
                        NickState.TAKEN -> "이미 사용 중인 닉네임이에요" to ErrorRed
                        NickState.BANNED -> "사용할 수 없는 닉네임이에요" to ErrorRed
                        NickState.INVALID -> "2~10자, 글자와 숫자만 쓸 수 있어요" to ErrorRed
                        NickState.CHECK_FAILED -> "닉네임을 확인하지 못했어요. 인터넷 연결을 확인해 주세요" to ErrorRed
                        NickState.OK -> "사용할 수 있는 닉네임이에요" to GreenDark
                        NickState.EMPTY -> "2~10자, 특수문자 불가능" to TodokColors.G4
                    }
                    Text(hint, style = HintText, color = hintColor, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.fillMaxWidth())
                }
                // 아이콘 색 고르기 (제목 y=277, 동그라미 5개 48×48 · 간격 13)
                Column(Modifier.align(Alignment.TopCenter).offset(y = 277.dp).width(372.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Text("아이콘 색 고르기", style = TodokText.Body1SemiBold, color = TodokColors.G6)
                    Row(horizontalArrangement = Arrangement.spacedBy(13.dp)) {
                        IconColors.forEachIndexed { i, c ->
                            Box(
                                Modifier.size(48.dp).clip(CircleShape).background(c)
                                    .border(1.5.dp, if (i == colorIndex) G5 else TodokColors.G3, CircleShape)
                                    .clickable(role = Role.RadioButton, onClickLabel = "아이콘 색 선택") { colorIndex = i },
                            )
                        }
                    }
                }
                // 미리보기 동그라미 (160, y=418): 고른 색 배경 + 새 캐릭터(144)
                com.todok.app.core.designsystem.ProfileAvatar(colorIndex, 160.dp, Modifier.align(Alignment.TopCenter).offset(y = 418.dp))
                if (!editing) Column(Modifier.align(Alignment.TopCenter).offset(y = 602.dp).width(372.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("기관 초대코드 (선택)", style = TodokText.Body1SemiBold, color = TodokColors.G6)
                    Row(
                        Modifier.fillMaxWidth().height(65.dp).clip(RoundedCornerShape(16.dp)).background(Color.White)
                            .border(1.dp, if (inviteFocused) TodokColors.G8 else TodokColors.G3, RoundedCornerShape(16.dp)).padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(Modifier.weight(1f)) {
                            if (inviteCode.isEmpty()) Text("지원기관에서 받은 코드", style = NickText, color = TodokColors.G4, maxLines = 1)
                            BasicTextField(
                                value = inviteCode, onValueChange = { if (it.length <= 20) inviteCode = it.filter { c -> c != '\n' && c != ' ' } },
                                singleLine = true, interactionSource = inviteInteraction,
                                textStyle = NickText.copy(color = TodokColors.G8), cursorBrush = SolidColor(TodokColors.CoralPrimary),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
                // [토독 시작하기] (y=781) · 프로필 수정에서는 [저장]
                Box(
                    Modifier.align(Alignment.TopCenter).offset(y = 781.dp).width(362.dp).height(58.dp).clip(RoundedCornerShape(16.dp))
                        .background(if (ok) TodokColors.CoralPrimary else G1)
                        .clickable(enabled = ok, role = Role.Button) { onStart(nickname, colorIndex, inviteCode.trim()) },
                    contentAlignment = Alignment.Center,
                ) { Text(if (editing) "저장" else "토독 시작하기", style = TodokText.ButtonLarge, color = if (ok) Color.White else TodokColors.G4, maxLines = 1) }
            }
        }
        // 위쪽 바: [<] 가입하기
        Row(Modifier.padding(top = topInset).fillMaxWidth().height(48.dp).padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.size(24.dp), contentAlignment = Alignment.Center) {
                Box(Modifier.requiredSize(40.dp).clip(CircleShape).clickable(role = Role.Button, onClickLabel = "뒤로") { requestExit() })
                Image(painterResource(R.drawable.ic_chevron_left), contentDescription = "뒤로", colorFilter = ColorFilter.tint(TodokColors.G6))
            }
            Text(if (editing) "프로필 수정" else "가입하기", style = HeaderTitle, color = TodokColors.Ink, maxLines = 1)
        }
        NavBarScrim()
    }
    // D2 가입 중 나가기 확인
    if (confirmExit) TodokModal(
        title = "가입을 그만둘까요?", body = "입력한 닉네임과 아이콘 색은\n저장되지 않아요.",
        dismissText = "나가기", confirmText = "계속하기",
        onDismiss = { confirmExit = false; onExit() }, onConfirm = { confirmExit = false }, onOutside = { confirmExit = false },
    )
}
