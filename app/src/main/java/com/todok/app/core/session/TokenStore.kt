package com.todok.app.core.session

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 서버가 준 로그인 토큰(Access 30분 / Refresh 14일)을 저장한다. 앱을 껐다 켜도 유지돼 자동 로그인에 쓴다.
 * TODO(출시 전): 지금은 일반 SharedPreferences. EncryptedSharedPreferences 또는 Keystore 로 바꾼다.
 */
@Singleton
class TokenStore @Inject constructor(@ApplicationContext context: Context) {
    private val prefs = context.getSharedPreferences("todok_auth", Context.MODE_PRIVATE)

    @Volatile var accessToken: String? = prefs.getString("access", null)
        private set
    @Volatile var refreshToken: String? = prefs.getString("refresh", null)
        private set

    /** 약관 동의 · 가입(닉네임)까지 끝났는지. 끝나기 전에는 토큰이 있어도 자동 로그인 하지 않는다(이 값이 없던 예전 로그인은 끝난 것으로 본다). */
    @Volatile var onboarded: Boolean = prefs.getBoolean("onboarded", true)
        private set

    val hasTokens: Boolean get() = !refreshToken.isNullOrEmpty() && onboarded

    @Synchronized fun setOnboarded(done: Boolean) {
        onboarded = done
        prefs.edit().putBoolean("onboarded", done).apply()
    }

    @Synchronized fun save(access: String, refresh: String) {
        accessToken = access; refreshToken = refresh
        prefs.edit().putString("access", access).putString("refresh", refresh).apply()
    }

    @Synchronized fun clear() {
        accessToken = null; refreshToken = null; onboarded = true
        prefs.edit().clear().apply()
    }
}
