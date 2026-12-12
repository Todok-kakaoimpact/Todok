package com.todok.app.core.session

import com.todok.app.BuildConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 로그인 상태. 서버 연동 모드에서는 저장된 토큰이 있으면 로그인 상태로 시작한다(자동 로그인).
 * 목 데이터 모드(USE_FAKE_DATA)에서는 예전처럼 로그인 상태로 시작한다.
 * 로그아웃 · 탈퇴 · 토큰 갱신 실패 시 [signOut] 이 토큰을 지우고 처음 화면으로 돌려보낸다.
 */
@Singleton
class SessionManager @Inject constructor(private val tokens: TokenStore) {
    private val _loggedIn = MutableStateFlow(if (BuildConfig.USE_FAKE_DATA) true else tokens.hasTokens)
    val loggedIn: StateFlow<Boolean> = _loggedIn.asStateFlow()

    fun signIn() { tokens.setOnboarded(true); _loggedIn.value = true }
    fun signOut() { tokens.clear(); _loggedIn.value = false }
}
