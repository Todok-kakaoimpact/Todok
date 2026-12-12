package com.todok.app.core.session

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 홈의 "편지가 도착했어요" 알림을 언제까지 봤는지 기억한다.
 * 사용자가 편지함에 들어가면(홈의 알림을 눌러 들어가는 것도 같다) 그 시각까지 도착한 편지는 "확인한 것"으로 보고 홈에서 알림을 지운다.
 * 그 뒤에 새로 도착한 편지가 있을 때만 다시 알림이 뜬다. 앱을 껐다 켜도 유지한다.
 */
@Singleton
class LetterSeenStore @Inject constructor(@ApplicationContext context: Context) {
    private val prefs = context.getSharedPreferences("todok_letter_seen", Context.MODE_PRIVATE)

    /** 편지함을 마지막으로 확인한 시각 */
    var seenAt: Instant = Instant.ofEpochMilli(prefs.getLong("seenAt", 0L))
        private set

    /** 홈이 마지막으로 계산한 "새 편지 알림 표시 여부"(홈에 다시 들어올 때 바로 그리려고 기억). 모르면 null */
    @Volatile var homeHasNew: Boolean? = null

    /**
     * 가입(닉네임·아이콘 저장)을 막 끝낸 사람에게 홈의 "처음 오셨군요" 메시지를 한 번 보이기 위한 표시.
     * 로그아웃 후 다시 로그인한 경우에는 켜지지 않고, 탈퇴 후 다시 가입하면 켜진다.
     */
    fun markFirstVisit() { prefs.edit().putBoolean("firstVisitPending", true).apply() }

    /** 첫 방문 표시를 읽고 바로 끈다(한 번만 true). */
    fun consumeFirstVisit(): Boolean {
        val pending = prefs.getBoolean("firstVisitPending", false)
        if (pending) prefs.edit().putBoolean("firstVisitPending", false).apply()
        return pending
    }

    fun markSeen() {
        seenAt = Instant.now()
        homeHasNew = false
        prefs.edit().putLong("seenAt", seenAt.toEpochMilli()).apply()
    }
}
