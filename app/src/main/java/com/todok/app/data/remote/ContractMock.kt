package com.todok.app.data.remote

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import javax.inject.Inject
import javax.inject.Singleton

class MockReply(val code: Int, val json: String = "")

/**
 * 계약서(openapi_app_all_v0.2_11-30.yaml)의 응답 형식 그대로 답하는 가짜 서버(인증 · 회원 · 공용).
 * 앱을 껐다 켜면 상태가 초기화된다. 서버에 추가를 요청 중인 필드(hasUnreadNotifications 등)도 같이 내려서 앱 쪽을 먼저 확인한다.
 */
@Singleton
class ContractMock @Inject constructor() {
    private val json = Json { ignoreUnknownKeys = true }

    // ---- 상태 ----
    private var consented = false
    private var nickname: String? = null
    private var avatarCode: String = "CORAL"
    private var joinedDate: LocalDate = LocalDate.now(ZoneId.of("Asia/Seoul"))
    private var reactionEnabled = true
    private var letterEnabled = true
    private var noticeEnabled = true
    private var seq = 0
    private val reported = mutableSetOf<String>()
    private val takenNicknames = setOf("춘식", "토독이", "다정한고양이")
    private val bannedNicknames = setOf("관리자", "운영자", "송금", "계좌", "비속어예시") // 서버의 금지어 목록 흉내(포함하면 금지)

    @Synchronized
    fun handle(method: String, path: String, url: okhttp3.HttpUrl, auth: String?, body: String): MockReply {
        val nicknameQuery = url.queryParameter("nickname")
        val isPublic = path == "auth/kakao" || path == "auth/refresh" || path.startsWith("policies/")
        if (!isPublic && auth.isNullOrBlank()) return error(401, "AUTH_EXPIRED", "다시 로그인해 주세요")
        val req: JsonObject = runCatching { json.parseToJsonElement(body).jsonObject }.getOrDefault(JsonObject(emptyMap()))

        return when ("$method $path") {
            "POST auth/kakao" -> {
                if (req["kakaoAccessToken"]?.jsonPrimitive?.contentOrNull.isNullOrBlank()) return error(401, "AUTH_EXPIRED", "카카오 인증 토큰이 올바르지 않습니다.")
                val isNew = !consented && nickname == null
                val next = when { !consented -> "CONSENT"; nickname == null -> "PROFILE"; else -> "HOME" }
                data(200) { tokens(this); put("next", next); put("isNew", isNew) }
            }
            "POST auth/refresh" -> {
                val r = req["refreshToken"]?.jsonPrimitive?.contentOrNull.orEmpty()
                if (!r.startsWith("mock-refresh-")) error(401, "AUTH_EXPIRED", "다시 로그인해 주세요") else data(200) { tokens(this) }
            }
            "POST auth/logout" -> MockReply(204)
            "GET policies/TERMS" -> policy("TERMS", "서비스 이용약관", com.todok.app.data.PolicyTexts.TERMS, required = true)
            "GET policies/PRIVACY" -> policy("PRIVACY", "개인정보처리방침", com.todok.app.data.PolicyTexts.PRIVACY, required = true)
            "GET policies/MARKETING" -> policy("MARKETING", "마케팅 정보 수신 동의", "토독의 소식과 이벤트를 알려 드려요.", required = false)
            "POST users/me/consents" -> {
                val agreed = req["consents"]?.jsonArray?.filter { it.jsonObject["agreed"]?.jsonPrimitive?.booleanOrNull == true }
                    ?.mapNotNull { it.jsonObject["type"]?.jsonPrimitive?.contentOrNull }.orEmpty()
                val over14 = req["over14"]?.jsonPrimitive?.booleanOrNull == true
                if (!over14 || "TERMS" !in agreed || "PRIVACY" !in agreed) error(422, "CONSENT_REQUIRED", "필수 약관에 동의해 주세요.")
                else { consented = true; MockReply(204) }
            }
            "GET nicknames/availability" -> {
                val n = nicknameQuery.orEmpty().trim()
                when {
                    n.length < 2 || n.length > 10 || !n.all { it.isLetterOrDigit() } -> data(200) { put("available", false); put("reason", "INVALID_FORMAT") }
                    bannedNicknames.any { n.contains(it) } -> data(200) { put("available", false); put("reason", "BANNED") }
                    n in takenNicknames && n != nickname -> data(200) { put("available", false); put("reason", "DUPLICATE") }
                    else -> data(200) { put("available", true) }
                }
            }
            "PATCH users/me/profile" -> {
                req["nickname"]?.jsonPrimitive?.contentOrNull?.trim()?.let { n ->
                    if (n.isEmpty() || n.length > 10 || bannedNicknames.any { n.contains(it) }) return error(409, "NICKNAME_BANNED", "사용할 수 없는 닉네임입니다.")
                    if (n in takenNicknames && n != nickname) return error(409, "NICKNAME_DUPLICATE", "이미 사용 중인 닉네임입니다.")
                    nickname = n
                }
                req["avatarCode"]?.jsonPrimitive?.contentOrNull?.let { avatarCode = it }
                data(200) { me(this) }
            }
            "GET users/me" -> data(200) { me(this) }
            "DELETE users/me" -> { consented = false; nickname = null; joinedDate = LocalDate.now(ZoneId.of("Asia/Seoul")); MockReply(202) }
            "GET users/me/notification-settings" -> data(200) { settings(this) }
            "PATCH users/me/notification-settings" -> {
                req["reactionEnabled"]?.jsonPrimitive?.booleanOrNull?.let { reactionEnabled = it }
                req["letterEnabled"]?.jsonPrimitive?.booleanOrNull?.let { letterEnabled = it }
                req["noticeEnabled"]?.jsonPrimitive?.booleanOrNull?.let { noticeEnabled = it }
                data(200) { settings(this) }
            }
            "PUT users/me/push-token", "DELETE users/me/push-token" -> MockReply(204)
            "GET reaction-types" -> list(
                Triple("WARM", "목소리가 따뜻해요", "💗"), Triple("STRENGTH", "덕분에 힘이 났어요", "🔥"),
                Triple("SLOW", "천천히 읽어주셔서 좋아요", "🐢"), Triple("REPLAY", "또 듣고 싶어요", "🔁"),
            ) { (c, l, e), i -> put("code", c); put("label", l); put("emoji", e); put("sortOrder", i + 1) }
            "GET report-reasons" -> list(
                Triple("ABUSE", "욕설·비하", 2), Triple("SEXUAL", "성적인 내용", 3),
                Triple("PERSONAL_INFO", "개인정보 노출", 3), Triple("PHISHING", "사기·피싱 의심", 3),
                Triple("NOT_MATCHING", "글과 다른 내용", 1), Triple("ETC", "기타", 1),
            ) { (c, l, s), _ -> put("code", c); put("label", l); put("severity", s) }
            "POST reports" -> {
                val key = "${req["targetType"]?.jsonPrimitive?.contentOrNull}:${req["targetId"]?.jsonPrimitive?.contentOrNull}"
                if (!reported.add(key)) error(409, "ALREADY_REPORTED", "이미 신고한 내용이에요")
                else data(201) { put("reportId", reported.size); put("hiddenForReporter", true) }
            }
            else -> error(404, "CONTENT_UNAVAILABLE", "가짜 서버에 없는 경로예요: $method $path")
        }
    }

    // ---- 응답 조각 ----
    private fun tokens(b: JsonObjectBuilder) {
        seq++
        b.put("accessToken", "mock-access-$seq"); b.put("refreshToken", "mock-refresh-$seq"); b.put("tokenType", "Bearer")
    }

    private fun me(b: JsonObjectBuilder) {
        val days = ChronoUnit.DAYS.between(joinedDate, LocalDate.now(ZoneId.of("Asia/Seoul"))).toInt() + 1
        // 가짜 서버는 로그인한 사용자를 "이미 가입한 사람"으로 보고, 가입 화면을 거치지 않았으면 기본 닉네임을 쓴다.
        b.put("id", "00000000-0000-0000-0000-000000000001")
        b.put("nickname", nickname ?: "토독이")
        b.put("avatarCode", avatarCode)
        b.put("joinedDays", days.coerceAtLeast(1))
        b.put("profileCompleted", true)
        b.put("sanctionedUntil", null as String?)
        b.put("remainingUploads", 5)
        b.put("remainingLetters", 10)
        b.put("nextRequestAvailableAt", null as String?)
        b.put("hasUnreadNotifications", false)
    }

    private fun settings(b: JsonObjectBuilder) {
        b.put("reactionEnabled", reactionEnabled); b.put("letterEnabled", letterEnabled); b.put("noticeEnabled", noticeEnabled)
    }

    private fun policy(type: String, title: String, content: String, required: Boolean) = data(200) {
        put("type", type); put("version", com.todok.app.data.PolicyTexts.VERSION); put("title", title); put("content", content)
        put("isRequired", required); put("effectiveAt", Instant.parse("2026-12-11T15:00:00Z").toString())
    }

    private fun <T> list(vararg rows: T, fill: JsonObjectBuilder.(T, Int) -> Unit): MockReply = data(200) {
        put("items", buildJsonArray { rows.forEachIndexed { i, r -> add(buildJsonObject { fill(r, i) }) } })
        put("meta", buildJsonObject { put("nextCursor", null as String?) })
    }

    private fun data(code: Int, block: JsonObjectBuilder.() -> Unit) =
        MockReply(code, buildJsonObject { put("data", buildJsonObject(block)) }.toString())

    private fun error(code: Int, errorCode: String, message: String) =
        MockReply(code, buildJsonObject { put("error", buildJsonObject { put("code", errorCode); put("message", message) }) }.toString())

    private companion object {
    }
}
