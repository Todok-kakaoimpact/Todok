package com.todok.app.core.session

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 첫 사용 안내(튜토리얼)를 아직 보여 줘야 하는지 기억한다. 홈 · 편지함 화면마다 따로 한 번씩 보인다.
 * 가입을 마친 직후와 마이페이지의 "이용 안내 다시 보기"에서 [startAll]로 켜고, 끝내거나 건너뛰면 끈다.
 * 로그아웃 후 다시 로그인한 경우에는 켜지 않는다(탈퇴 후 다시 가입하면 켜진다).
 */
@Singleton
class TutorialStore @Inject constructor(@ApplicationContext context: Context) {
    private val prefs = context.getSharedPreferences("todok_tutorial", Context.MODE_PRIVATE)

    var homePending by mutableStateOf(prefs.getBoolean("home", false))
        private set
    var letterboxPending by mutableStateOf(prefs.getBoolean("letterbox", false))
        private set

    fun startAll() {
        homePending = true; letterboxPending = true
        prefs.edit().putBoolean("home", true).putBoolean("letterbox", true).apply()
    }

    fun finishHome() { homePending = false; prefs.edit().putBoolean("home", false).apply() }
    fun finishLetterbox() { letterboxPending = false; prefs.edit().putBoolean("letterbox", false).apply() }
}
