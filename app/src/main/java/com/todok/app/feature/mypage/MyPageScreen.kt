package com.todok.app.feature.mypage

import com.todok.app.core.designsystem.TodokToastHost
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.todok.app.core.designsystem.*
import com.todok.app.core.session.ProfileStore
import com.todok.app.core.session.SessionManager
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import com.todok.app.core.ui.*
import com.todok.app.domain.model.UserProfile
import com.todok.app.domain.repository.UserRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.Instant
import javax.inject.Inject

@HiltViewModel
class MyPageViewModel @Inject constructor(
    private val users: UserRepository,
    private val session: SessionManager,
    private val store: ProfileStore,
    private val tutorial: com.todok.app.core.session.TutorialStore,
) : BaseViewModel() {
    /** 홈 · 편지함 첫 사용 안내를 다시 보이게 켠다 */
    fun replayTutorial() = tutorial.startAll()

    /** 미리 받아 둔 프로필이 있으면 처음부터 Success, 없을 때만 Loading(이때는 화면 전체가 준비된 뒤 한꺼번에 나타난다) */
    val profile: StateFlow<Load<UserProfile>> = store.profile
        .map { if (it == null) Load.Loading else Load.Success(it) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, store.profile.value?.let { Load.Success(it) } ?: Load.Loading)

    fun refresh() { viewModelScope.launch { store.refresh() } }

    fun updateProfile(nickname: String, iconId: Int, done: () -> Unit) =
        launchCatching { users.updateProfile(nickname, iconId); store.refresh(); toast("프로필을 바꿨어요"); done() }

    fun deleteAllVoices() = launchCatching { users.deleteAllVoices(); toast("내 목소리를 모두 지웠어요") }

    fun logout() = launchCatching { users.logout(); store.clear(); session.signOut() }
}

private enum class MyConfirm { LOGOUT, DELETE_VOICES }

private val MyWhite = Color.White
private val RowText = TodokText.style(FontWeight.Medium, 14f, 20.3f, 0f)
private val ArrowText = TodokText.style(FontWeight.Normal, 16.8f, 24.4f, 0f)
private val NameText = TodokText.style(FontWeight.SemiBold, 18f, 26f, 0f)
private val DaysText = TodokText.style(FontWeight.Medium, 12f, 16f, 0.3f)
private val ChipText = TodokText.style(FontWeight.Medium, 13.08f, 18.7f, 0.19f)
private val TitleText = TodokText.style(FontWeight.SemiBold, 18f, 26f, 0f)
private val LinkText = TodokText.style(FontWeight.Normal, 12.15f, 17.6f, 0f)
private val SheetTitle = TodokText.style(FontWeight.SemiBold, 20.55f, 28f, -0.4f)
private val SheetSub = TodokText.style(FontWeight.Medium, 12.15f, 16.8f, 0.24f)
private val SheetBtn = TodokText.style(FontWeight.Medium, 17f, 24f, 0f)
private val CoralLine = Color(0xFFFF7C62)

/**
 * P1-01 마이페이지 / P1-02 로그아웃 확인. 피그마 628 폭 프레임(높이 1362)은 412 폭 디자인(높이 893)의 1.5252 배라서 값을 나눠 옮겼고,
 * 화면 높이 비율(893 기준)로 같이 키우고 줄인다. 하단 탭(마이페이지 선택)은 앱 공통 탭이 맡는다.
 * 위: 제목 · 프로필 카드(아이콘 · 닉네임 · 함께한 날 · [프로필 수정]) · 메뉴 8줄 · 아래 [로그아웃 · 회원탈퇴].
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MyPageScreen(
    onMyReadings: () -> Unit,
    onNotifications: () -> Unit,
    onEditProfile: () -> Unit,
    onTerms: () -> Unit,
    onPrivacy: () -> Unit,
    onAccount: () -> Unit,
    onReplayTutorial: () -> Unit = {},
    vm: MyPageViewModel = hiltViewModel(),
) {
    StatusBarIcons(light = false)
    val profile by vm.profile.collectAsStateWithLifecycle()
    var confirm by remember { mutableStateOf<MyConfirm?>(null) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    fun soon() { scope.launch { snackbar.currentSnackbarData?.dismiss(); snackbar.showSnackbar("준비 중이에요") } }
    CollectMessages(vm.messages, snackbar)
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { vm.refresh() }

    var screenK by remember { mutableStateOf(1f) }
    BoxWithConstraints(Modifier.fillMaxSize().background(MyWhite)) {
        val k = maxHeight.value / 893f
        screenK = k
        val base = LocalDensity.current
        val ready = profile is Load.Success
        val shown by animateFloatAsState(if (ready) 1f else 0f, tween(220), label = "pageFade") // 이미 준비돼 있으면 처음부터 1
        CompositionLocalProvider(LocalDensity provides Density(base.density * k, base.fontScale)) {
            Box(Modifier.fillMaxSize().graphicsLayer { alpha = shown }) {
                // 아래쪽 코랄 번짐 (피그마: y=606부터 흰 → #FFDDD0)
                Box(
                    Modifier.offset(y = 606.3.dp).fillMaxWidth().height(280.3.dp)
                        .background(Brush.verticalGradient(listOf(Color(0x00FFDDD0), TodokColors.CoralLight))),
                )
                Text("마이페이지", style = TitleText, color = TodokColors.Ink, modifier = Modifier.align(Alignment.TopCenter).offset(y = 52.dp))
                // 프로필 카드
                Box(
                    Modifier.offset(x = 25.22.dp, y = 105.57.dp).width(361.55.dp).height(103.7.dp)
                        .clip(RoundedCornerShape(20.55.dp)).background(MyWhite).border(0.93.dp, TodokColors.CoralLight, RoundedCornerShape(20.55.dp)),
                ) {
                    when (val st = profile) {
                        is Load.Success -> {
                            val p = st.data
                            ProfileAvatar(p.iconId, 65.4.dp, Modifier.offset(x = 20.09.dp, y = 19.15.dp))
                            Text(p.nickname, style = NameText, color = TodokColors.Ink, maxLines = 1, modifier = Modifier.offset(x = 104.17.dp, y = 28.5.dp).width(140.dp))
                            // 가입한 날이 1일째, 날짜가 바뀔 때마다 1씩 올라간다(달력 날짜 기준)
                            val zone = java.time.ZoneId.systemDefault()
                            val days = java.time.temporal.ChronoUnit.DAYS.between(p.joinedAt.atZone(zone).toLocalDate(), java.time.LocalDate.now(zone)) + 1
                            Text("토독과 함께한지 ${days}일째", style = DaysText, color = CoralLine, maxLines = 1, modifier = Modifier.offset(x = 104.17.dp, y = 59.68.dp))
                            Box(
                                Modifier.offset(x = 252.7.dp, y = 35.03.dp).clip(RoundedCornerShape(22.42.dp)).background(MyWhite)
                                    .border(0.93.dp, TodokColors.CoralLight, RoundedCornerShape(22.42.dp))
                                    .clickable(role = Role.Button, onClick = onEditProfile).padding(horizontal = 14.95.dp, vertical = 7.47.dp),
                            ) { Text("프로필 수정", style = ChipText, color = TodokColors.G7, maxLines = 1) }
                        }
                        is Load.Error -> ErrorBox(st.message, vm::refresh)
                        Load.Loading -> {}
                    }
                }
                // 메뉴: 글자 x=45.78, 줄 간격 41.1 (첫 줄 글자 위 y=229.8)
                val menu = listOf<Pair<String, () -> Unit>>(
                    "내 낭독 관리" to onMyReadings,
                    "알림 설정" to onNotifications,
                    "이용 안내 다시 보기" to { vm.replayTutorial(); onReplayTutorial() }, // 홈으로 가서 튜토리얼을 다시 보여 준다
                    "문의하기" to ::soon,
                    "이용약관" to onTerms,
                    "개인정보처리방침" to onPrivacy,
                    "계정관리" to onAccount, // 비밀번호 관리 · 회원탈퇴
                    // "내 음성 데이터 관리"(전체 삭제)는 서버 API(/users/me/voices)가 생길 때까지 숨긴다. 서버 지원 후 아래 줄의 주석을 풀면 된다.
                    // "내 음성 데이터 관리" to { confirm = MyConfirm.DELETE_VOICES },
                )
                Column(Modifier.offset(y = 219.4.dp).fillMaxWidth()) {
                    menu.forEach { (label, onClick) ->
                        Row(
                            Modifier.fillMaxWidth().height(41.1.dp).clickable(role = Role.Button, onClick = onClick).padding(start = 45.78.dp, end = 50.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(label, style = RowText, color = Color.Black, maxLines = 1, modifier = Modifier.weight(1f))
                            Text("›", style = ArrowText, color = Color(0xFF8B8B8B))
                        }
                    }
                }
                // 올리기 제한 안내(피그마에 없는 추가): 제재 중일 때만
                (profile as? Load.Success)?.data?.sanctionedUntil?.let {
                    Text(
                        "올리기가 잠시 제한되어 있어요. 듣기와 편지 받기는 그대로 쓸 수 있어요.", style = SheetSub, color = TodokColors.G6,
                        modifier = Modifier.offset(x = 45.78.dp, y = 520.dp).width(320.dp),
                    )
                }
                // 로그아웃 (x=45.78, y=564.3). 회원탈퇴는 계정관리 화면으로 옮겼다.
                Text(
                    "로그아웃", style = LinkText, color = Color(0xFF8B8B8B),
                    modifier = Modifier.offset(x = 45.78.dp, y = 564.3.dp).clip(RoundedCornerShape(8.dp)).clickable(role = Role.Button) { confirm = MyConfirm.LOGOUT }.padding(vertical = 2.dp),
                )
            }
        }
        TodokToastHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = gnbTotalHeight() + 8.dp))
    }

    // P1-02 로그아웃 확인 바텀시트
    if (confirm == MyConfirm.LOGOUT) {
        ModalBottomSheet(
            onDismissRequest = { confirm = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp), containerColor = Color.White,
            scrimColor = TodokColors.DimOverlay, tonalElevation = 0.dp,
            dragHandle = { Box(Modifier.padding(top = (9.6 * screenK).dp).size((40 * screenK).dp, (5.1 * screenK).dp).clip(RoundedCornerShape(3.dp)).background(Color(0xFFE6D5C3))) },
        ) {
            val base = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(base.density * screenK, base.fontScale)) {
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    Spacer(Modifier.height(38.8.dp))
                    Text("로그아웃할까요?", style = SheetTitle, color = Color.Black, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(1.9.dp))
                    Text("다시 로그인하면 이어쓸 수 있어요", style = SheetSub, color = TodokColors.G6, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(31.8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(7.5.dp)) {
                        Box(
                            Modifier.width(170.dp).height(58.dp).clip(RoundedCornerShape(16.dp)).background(Color.White).border(0.93.dp, CoralLine, RoundedCornerShape(16.dp))
                                .clickable(role = Role.Button) { confirm = null },
                            contentAlignment = Alignment.Center,
                        ) { Text("취소", style = SheetBtn, color = CoralLine) }
                        Box(
                            Modifier.width(170.dp).height(58.dp).clip(RoundedCornerShape(16.dp)).background(TodokColors.CoralPrimary)
                                .clickable(role = Role.Button) { confirm = null; vm.logout() },
                            contentAlignment = Alignment.Center,
                        ) { Text("로그아웃", style = SheetBtn, color = Color.White) }
                    }
                }
            }
            Spacer(Modifier.windowInsetsPadding(WindowInsets.navigationBars).height(24.dp))
        }
    }
    if (confirm == MyConfirm.DELETE_VOICES) ConfirmDialog("내 목소리를 모두 지울까요?\n지우면 되돌릴 수 없어요.", "모두 지우기", onConfirm = { confirm = null; vm.deleteAllVoices() }, onDismiss = { confirm = null })
}

/** 프로필 수정: 가입 화면(닉네임 · 아이콘 색)을 그대로 다시 쓴다. 지금 닉네임 · 색으로 채워져 있고, [저장]을 누르면 바뀐다. */
@Composable
fun ProfileEditScreen(onBack: () -> Unit, vm: MyPageViewModel = hiltViewModel()) {
    val profile by vm.profile.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { vm.refresh() }
    when (val st = profile) {
        is Load.Success -> com.todok.app.feature.onboarding.SignUpScreen(
            onExit = onBack,
            onStart = { nick, icon, _ -> vm.updateProfile(nick, icon, onBack) },
            editing = true, initialNickname = st.data.nickname, initialIconId = st.data.iconId,
        )
        is Load.Error -> Box(Modifier.fillMaxSize().background(Color.White)) { ErrorBox(st.message, vm::refresh) }
        Load.Loading -> Box(Modifier.fillMaxSize().background(Color.White)) { LoadingBox() }
    }
}
