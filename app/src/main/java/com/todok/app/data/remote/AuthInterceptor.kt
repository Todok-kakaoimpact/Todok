package com.todok.app.data.remote

import com.todok.app.core.session.SessionManager
import com.todok.app.core.session.TokenStore
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import java.io.IOException

/**
 * 로그인이 필요한 요청에 Authorization: Bearer 를 붙이고, 서버가 401(AUTH_EXPIRED)을 주면
 * 저장된 Refresh 토큰으로 /auth/refresh 를 한 번 부른 뒤 원래 요청을 다시 보낸다 (토큰은 회전하므로 새 쌍을 저장).
 * Refresh 토큰까지 거절당하면 로그아웃 처리해서 처음 화면으로 보낸다. 인터넷 문제로 갱신을 못 한 경우는 로그아웃하지 않는다.
 *
 * 로그인 없이 부르는 경로: /auth/kakao, /auth/refresh, /policies/{type}, /auth/kakao/unlink
 */
class AuthInterceptor(
    private val tokens: TokenStore,
    private val session: SessionManager,
    private val json: Json,
    private val refreshClient: OkHttpClient,
    private val baseUrl: String,
) : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        if (isPublic(request.url.encodedPath)) return chain.proceed(request)

        val sent = tokens.accessToken
        val response = chain.proceed(request.withBearer(sent))
        if (response.code != 401 || sent == null) return response

        // 401: 갱신하고 한 번만 다시 시도
        val renewed = synchronized(this) {
            val now = tokens.accessToken
            when {
                now != null && now != sent -> now // 다른 요청이 이미 갱신했다
                else -> refresh()
            }
        } ?: return response
        response.close()
        return chain.proceed(request.withBearer(renewed))
    }

    private fun Request.withBearer(token: String?): Request =
        if (token == null) this else newBuilder().header("Authorization", "Bearer $token").build()

    /** 새 Access 토큰을 돌려준다. 갱신 불가면 null. */
    private fun refresh(): String? {
        val refresh = tokens.refreshToken ?: run { session.signOut(); return null }
        val body = json.encodeToString(RefreshReq(refresh)).toRequestBody("application/json".toMediaType())
        val req = Request.Builder().url(baseUrl + "auth/refresh").post(body).build()
        return try {
            refreshClient.newCall(req).execute().use { res ->
                when {
                    res.isSuccessful -> {
                        val t = json.decodeFromString<Env<TokensDto>>(res.body!!.string()).data
                        tokens.save(t.accessToken, t.refreshToken)
                        t.accessToken
                    }
                    res.code == 401 -> { session.signOut(); null } // Refresh 토큰도 만료 · 재사용 감지 → 다시 로그인
                    else -> null
                }
            }
        } catch (e: IOException) {
            null
        }
    }

    private fun isPublic(path: String): Boolean =
        path.endsWith("/auth/kakao") || path.endsWith("/auth/refresh") ||
            path.endsWith("/auth/kakao/unlink") || path.contains("/policies/")
}
