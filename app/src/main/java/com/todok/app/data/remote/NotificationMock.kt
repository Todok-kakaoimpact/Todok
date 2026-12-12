package com.todok.app.data.remote

import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.HttpUrl
import java.time.Duration
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 계약서 형식(서버에 추가를 요청 중인 알림 목록 API)으로 답하는 가짜 서버 — 알림 편.
 *  GET  /users/me/notifications            → { data: { items: [...], meta: { nextCursor } } }, 최신순
 *  POST /users/me/notifications/{id}/read  → 204
 * 알림이 가리키는 id 는 다른 가짜 서버(편지 · 낭독)의 데이터 id 와 같아서, 눌렀을 때 해당 화면이 열린다.
 * 앱을 껐다 켜면 상태가 초기화된다.
 */
@Singleton
class NotificationMock @Inject constructor() {
    private class N(val id: String, val type: String, val title: String, val message: String, val createdAt: Instant, var read: Boolean, val targetId: String?)

    private val items = mutableListOf(
        N(uid(1), "REPLY_ARRIVED", "새로운 편지가 도착했어요", "‘시험 전날 응원 부탁’에 답장이 왔어요", Instant.now().minus(Duration.ofMinutes(3)), false, LETTER_UNREAD),
        N(uid(2), "REQUEST_COMPLETED", "답장을 모두 받았어요", "‘시험 전날 응원 부탁’ 요청이 완료됐어요", Instant.now().minus(Duration.ofHours(1)), false, REQUEST_OPEN),
        N(uid(3), "READING_PUBLISHED", "낭독 검수가 끝났어요", "‘바람이 머무는 자리’가 공개되었어요", Instant.now().minus(Duration.ofHours(30)), true, MY_READING),
        N(uid(4), "REQUEST_EXPIRING", "요청 기한이 곧 끝나요", "‘시험 응원’ 요청이 2시간 남았어요", Instant.now().minus(Duration.ofDays(20)), true, null),
    )

    @Synchronized
    fun handle(method: String, path: String, url: HttpUrl, auth: String?, body: String): MockReply {
        if (auth.isNullOrBlank()) return error(401, "AUTH_EXPIRED", "다시 로그인해 주세요")
        val seg = path.split("/")
        return when {
            method == "GET" && path == "users/me/notifications" -> {
                val all = items.sortedByDescending { it.createdAt }
                val limit = (url.queryParameter("limit")?.toIntOrNull() ?: 20).coerceIn(1, 50)
                val start = url.queryParameter("cursor")?.toIntOrNull() ?: 0
                val next = if (start + limit < all.size) (start + limit).toString() else null
                data(200) {
                    put("items", buildJsonArray { all.drop(start).take(limit).forEach { n -> add(buildJsonObject { notiJson(this, n) }) } })
                    put("meta", buildJsonObject { put("nextCursor", next) })
                }
            }
            method == "POST" && seg.size == 5 && seg[2] == "notifications" && seg[4] == "read" -> {
                val n = items.firstOrNull { it.id == seg[3] } ?: return error(404, "CONTENT_UNAVAILABLE", "알림을 찾을 수 없어요")
                n.read = true
                MockReply(204)
            }
            else -> error(404, "CONTENT_UNAVAILABLE", "가짜 서버에 없는 경로예요: $method $path")
        }
    }

    private fun notiJson(b: JsonObjectBuilder, n: N) {
        b.put("id", n.id); b.put("type", n.type); b.put("title", n.title); b.put("message", n.message)
        b.put("createdAt", n.createdAt.toString()); b.put("read", n.read); b.put("targetId", n.targetId)
    }

    private fun data(code: Int, block: JsonObjectBuilder.() -> Unit) =
        MockReply(code, buildJsonObject { put("data", buildJsonObject(block)) }.toString())

    private fun error(code: Int, errorCode: String, message: String) =
        MockReply(code, buildJsonObject { put("error", buildJsonObject { put("code", errorCode); put("message", message) }) }.toString())

    private companion object {
        fun uid(n: Int) = "%08d-0000-0000-0000-%012d".format(10, n)
        // 다른 가짜 서버(LetterMock · ReadingMock)의 id 와 같은 값
        const val LETTER_UNREAD = "00000004-0000-0000-0000-000000000003"   // 받은 편지 "수고했어"
        const val REQUEST_OPEN = "00000006-0000-0000-0000-000000000001"    // 읽어줄 요청 "시험 전날"
        const val MY_READING = "00000003-0000-0000-0000-000000000001"      // 내 낭독 "바람이 머무는 자리"
    }
}
