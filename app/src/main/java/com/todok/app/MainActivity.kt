package com.todok.app

import androidx.activity.SystemBarStyle
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.todok.app.feature.onboarding.OnboardingScreen
import com.todok.app.feature.onboarding.SplashScreen
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.dp
import com.todok.app.core.designsystem.TodokToastHost
import kotlinx.coroutines.delay
import com.todok.app.core.designsystem.TodokTheme
import com.todok.app.core.session.SessionManager
import com.todok.app.domain.repository.NextStep
import com.todok.app.domain.model.errorMessage
import com.todok.app.feature.onboarding.LoginScreen
import com.todok.app.feature.onboarding.SignUpScreen
import com.todok.app.feature.onboarding.TermsScreen
import com.todok.app.navigation.TodokApp
import dagger.hilt.android.AndroidEntryPoint
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject lateinit var session: SessionManager
    @Inject lateinit var users: com.todok.app.domain.repository.UserRepository
    @Inject lateinit var auth: com.todok.app.domain.repository.AuthRepository
    @Inject lateinit var profileStore: com.todok.app.core.session.ProfileStore
    @Inject lateinit var letterSeen: com.todok.app.core.session.LetterSeenStore
    @Inject lateinit var tutorial: com.todok.app.core.session.TutorialStore

    /** 서버 오류를 공통 토스트로 잠깐 보여 준다(로그인 · 약관 · 가입 단계용). */
    private val toasts = kotlinx.coroutines.channels.Channel<String>(kotlinx.coroutines.channels.Channel.BUFFERED)
    private fun showError(e: Throwable) { toasts.trySend(e.errorMessage()) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // 상태바 · 내비게이션 바를 완전히 투명하게 한다(피그마는 배경 그림이 바 뒤까지 이어진다).
        // 3버튼 내비게이션에서 시스템이 자동으로 얹는 반투명 막(contrast scrim)도 끈다.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) window.isNavigationBarContrastEnforced = false
        setContent {
            TodokTheme {
                val loggedIn by session.loggedIn.collectAsStateWithLifecycle()
                // 앱을 켜면 스플래시(S1)를 잠깐 보여 준다. 그 뒤 로그인 상태면 앱, 로그아웃 상태면 온보딩(S2) → 카카오 로그인(S3).
                // 지금은 [카카오로 시작하기]가 바로 로그인 상태로 만든다. 약관(S4) · 가입(S5) 화면을 만들면 그쪽으로 이어진다.
                var splashDone by rememberSaveable { mutableStateOf(false) }
                var onboardingDone by rememberSaveable { mutableStateOf(false) }
                var signUpStep by rememberSaveable { mutableStateOf(false) } // 약관 뒤 닉네임 · 아이콘 색(S5)
                var termsStep by rememberSaveable { mutableStateOf(false) } // 카카오 로그인 뒤 약관 동의(S4)
                LaunchedEffect(Unit) { if (!splashDone) { delay(1500); splashDone = true } }
                // 로그인(가입) 상태가 되면 마이페이지에서 쓸 프로필을 미리 받아 둔다(스플래시 동안에도 받는다)
                LaunchedEffect(loggedIn) {
                    if (loggedIn) {
                        termsStep = false; signUpStep = false // 다음에 로그아웃해도 로그인 화면부터 다시 시작한다
                        profileStore.refresh()
                    }
                }
                val toastHost = remember { androidx.compose.material3.SnackbarHostState() }
                LaunchedEffect(Unit) {
                    for (m in toasts) { toastHost.currentSnackbarData?.dismiss(); launch { toastHost.showSnackbar(m) } }
                }
                androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.fillMaxSize()) {
                if (!splashDone) SplashScreen()
                else if (loggedIn) TodokApp()
                else if (!onboardingDone) OnboardingScreen(onFinish = { onboardingDone = true })
                else if (!termsStep) LoginScreen(onBack = { onboardingDone = false }, onKakaoLogin = {
                    // 카카오 로그인 → 서버 로그인. 서버가 알려 주는 다음 화면(약관 · 프로필 · 홈)으로 이어진다.
                    lifecycleScope.launch {
                        runCatching { auth.loginWithKakao() }
                            .onSuccess { r ->
                                when (r.next) {
                                    NextStep.HOME -> session.signIn()
                                    NextStep.CONSENT -> termsStep = true
                                    NextStep.PROFILE -> { termsStep = true; signUpStep = true } // 약관은 이미 동의함
                                }
                            }
                            .onFailure(::showError)
                    }
                })
                else if (!signUpStep) TermsScreen(onBack = { termsStep = false }, loadPolicy = { users.policy(it) }, onAgree = { marketing ->
                    lifecycleScope.launch {
                        runCatching { users.saveConsents(marketing) }
                            .onSuccess { signUpStep = true }
                            .onFailure(::showError)
                    }
                })
                else SignUpScreen(onExit = { signUpStep = false; termsStep = false }, onStart = { nick, icon, code ->
                    lifecycleScope.launch {
                        runCatching { users.completeSignUp(nick, icon) }
                            .onSuccess {
                                if (code.isNotEmpty()) runCatching { users.submitInviteCode(code) } // 선택 입력: 실패해도 가입은 그대로 진행
                                tutorial.startAll() // 홈 · 편지함 첫 사용 안내(튜토리얼)
                                letterSeen.markFirstVisit() // 가입을 마친 사람의 첫 홈 진입에 "처음 오셨군요" 메시지
                                session.signIn()
                            }
                            .onFailure(::showError) // 닉네임 금지어 · 중복 등
                    }
                })
                // 로그인 · 약관 · 가입 단계의 안내(앱 안에서는 각 화면이 같은 토스트를 쓴다)
                if (!loggedIn) TodokToastHost(toastHost, androidx.compose.ui.Modifier.align(androidx.compose.ui.Alignment.BottomCenter).padding(bottom = 96.dp))
                }
            }
        }
    }
}
