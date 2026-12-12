package com.todok.app.data.remote

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.HttpUrl
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 계약서(openapi_app_all_v0.2_11-30.yaml) 형식으로 답하는 가짜 서버 — 편지 편(요청 · 우표 · 우체통 · 보낸 편지 · 북마크).
 * 서버에 추가를 요청 중인 필드(requesterNickname, replyCount, senderNickname, openedAt, requestContent, bookmarked,
 * disappearsOnRemove, receivedAt, 완료 상태 COMPLETED 와 completion-ack)도 같이 내려서 앱 쪽을 먼저 확인한다.
 * 앱을 껐다 켜면 상태가 초기화된다.
 */
@Singleton
class LetterMock @Inject constructor() {
    private val json = Json { ignoreUnknownKeys = true }
    private val now get() = Instant.now()

    private class Req(val id: String, val title: String, val content: String, val nickname: String, val publishedAgo: Duration, val expiresIn: Duration, var replyCount: Int = 0) {
        val publishedAt: Instant = Instant.now().minus(publishedAgo)
        val expiresAt: Instant = Instant.now().plus(expiresIn)
    }
    private class MyReq(
        val id: String, val title: String, val content: String, var status: String, var publishedAt: Instant? = null, var expiresAt: Instant? = null,
        var replyCount: Int = 0, var completedAt: Instant? = null, var ack: Boolean = false, val rejectReason: String? = null,
        val createdAt: Instant = Instant.now(),
    )
    private class Mail(val id: String, val title: String, val stampIdx: Int, var isRead: Boolean, val receivedAt: Instant, var expiresAt: Instant?, val sender: String, var openedAt: Instant?, val content: String)
    private class Sent(val id: String, val title: String, val stampIdx: Int, var status: String, val submittedAt: Instant, val reaction: String? = null, val reactedAt: Instant? = null)
    private class Bm(val id: String, val direction: String, val title: String, val stampIdx: Int, val bookmarkedAt: Instant, val receivedAt: Instant)

    private val stampNames = listOf("하트", "비", "검", "선글라스", "말풍선")
    private val stampRes = listOf("stamp_1", "stamp_2", "stamp_3", "stamp_4", "stamp_5")

    private val requests = mutableListOf(
        Req(uid(6, 1), "시험 전날", "내일 시험, 지금까지 열심히 했으니까 잘 볼 수 있어!", "별빛 우체부", Duration.ofHours(20), Duration.ofHours(4), replyCount = 2),
        Req(uid(6, 2), "퇴근길", "오늘도 고생 많았어. 수고했어, 정말 잘했어!", "초록 잎사귀", Duration.ofHours(18), Duration.ofHours(6), replyCount = 1),
        Req(uid(6, 3), "새벽 안부", "잠이 안 와도 괜찮아. 지금 이대로도 충분해.", "달빛 편지", Duration.ofHours(5), Duration.ofHours(19)),
        Req(uid(6, 4), "첫 출근", "첫 출근 떨리지? 잘할 수 있어, 천천히 하나씩 하면 돼.", "햇살 한 줌", Duration.ofHours(3), Duration.ofHours(21)),
        Req(uid(6, 5), "이사한 날", "낯선 동네도 금방 편해질 거야. 오늘도 수고했어!", "구름 한 조각", Duration.ofHours(1), Duration.ofHours(23)),
        Req(uid(6, 6), "긴 편지 예시", "내일 면접이 많이 떨리지? 지금까지 준비해 온 시간은 절대 헛되지 않았어. 긴장해도 괜찮아, 넌 충분히 잘하고 있어. 천천히 숨 한 번 쉬고 편하게 해 봐. 면접이 끝나면 맛있는 걸 먹고 푹 쉬자. 오늘도 정말 수고했어, 내일도 넌 분명 잘할 거야!", "새벽바다별빛여행자", Duration.ofHours(2), Duration.ofHours(22)),
    )
    private val myPostedAt: Instant = Instant.now().minus(Duration.ofMinutes(3))
    private val myRequests = mutableListOf(
        MyReq(uid(7, 1), "시험 응원", "시험 잘 볼 수 있어. 지금까지 열심히 했잖아, 힘내!", "PUBLISHED", myPostedAt, myPostedAt.plus(Duration.ofHours(24)), replyCount = 1),
        MyReq(uid(7, 2), "퇴근길 한마디", "오늘도 수고했어. 푹 쉬어, 잘했어!", "REVIEWING"),
        MyReq(uid(7, 3), "새벽에 보는 편지", "급해서 그래, 이 계좌로 송금 좀 부탁해", "REJECTED", rejectReason = "WORD"),
    )

    private val mailbox = mutableListOf(
        Mail(uid(4, 1), "시험 전날 응원 부탁", 1, true, now.minus(Duration.ofHours(22)), now.plus(Duration.ofHours(2)), "다정한 고양이", now.minus(Duration.ofHours(22)), "오늘도 정말 수고했어요. 올 한 해도 잘 버텨줘서 고마워요."),
        Mail(uid(4, 2), "퇴근길 한마디", 2, true, now.minus(Duration.ofHours(22)), now.plus(Duration.ofMinutes(100)), "초록 잎사귀", now.minus(Duration.ofHours(22)), "퇴근길에 잠깐 하늘을 올려다봐요. 오늘도 잘 해냈어요."),
        Mail(uid(4, 3), "수고했어", 0, false, now.minus(Duration.ofMinutes(24)), null, "별빛 우체부", null, "수고했어. 오늘은 푹 쉬어도 괜찮아."),
        Mail(uid(4, 5), "연말 응원", 3, false, now.minus(Duration.ofMinutes(40)), null, "햇살 한 줌", null, "한 해 동안 고생 많았어요. 새해에도 곁에서 응원할게요."),
        Mail(uid(4, 6), "새벽 안부", 4, false, now.minus(Duration.ofHours(2)), null, "달빛 편지", null, "잠이 안 오는 밤에는 이 목소리를 떠올려요. 괜찮아요."),
        Mail(uid(4, 7), "첫 출근 날", 1, false, now.minus(Duration.ofHours(3)), null, "구름 한 조각", null, "첫 출근 날, 긴장돼도 괜찮아요. 천천히 하나씩 해 봐요."),
        Mail(uid(4, 4), "내일 발표 잘할 거야", 4, true, now.minus(Duration.ofHours(13)), now.plus(Duration.ofHours(11)), "조용한 새싹", now.minus(Duration.ofHours(13)), "내일 발표, 지금까지 준비한 만큼 충분히 잘할 수 있어요."),
        Mail(uid(4, 8), "이사한 날", 2, true, now.minus(Duration.ofHours(16)), now.plus(Duration.ofHours(8)), "오늘의 두더지", now.minus(Duration.ofHours(16)), "낯선 동네에서도 곧 편해질 거예요. 오늘도 수고했어요."),
    )
    private val sent = mutableListOf(
        Sent(uid(5, 1), "시험 전날…", 0, "PUBLISHED", now.minus(Duration.ofHours(6)), reaction = "CHEER", reactedAt = now.minus(Duration.ofHours(5))),
        Sent(uid(5, 2), "퇴근길 한마디", 1, "REVIEWING", now.minus(Duration.ofMinutes(30))),
        Sent(uid(5, 3), "면접 응원", 1, "PUBLISHED", now.minus(Duration.ofDays(2))),
        Sent(uid(5, 4), "첫 출근 응원", 2, "PUBLISHED", now.minus(Duration.ofDays(3))),
        Sent(uid(5, 5), "이사한 날", 3, "PUBLISHED", now.minus(Duration.ofDays(4))),
        Sent(uid(5, 6), "퇴근길 한마디", 4, "WITHDRAWN", now.minus(Duration.ofDays(5))),
    )
    private val bookmarks = mutableListOf(
        Bm(uid(4, 4), "RECEIVED", "내일 발표 잘할 거야", 4, now.minus(Duration.ofHours(2)), now.minus(Duration.ofHours(13))),
        Bm(uid(5, 1), "SENT", "시험 전날…", 0, now.minus(Duration.ofDays(1)), now.minus(Duration.ofHours(6))),
        Bm(uid(5, 3), "SENT", "면접 응원", 1, now.minus(Duration.ofDays(2)), now.minus(Duration.ofDays(2))),
        Bm(uid(5, 4), "SENT", "첫 출근 응원", 2, now.minus(Duration.ofDays(3)), now.minus(Duration.ofDays(3))),
        Bm(uid(5, 5), "SENT", "이사한 날", 3, now.minus(Duration.ofDays(4)), now.minus(Duration.ofDays(4))),
        Bm(uid(4, 1), "RECEIVED", "시험 전날 응원 부탁", 1, now.minus(Duration.ofDays(1)), now.minus(Duration.ofHours(22))),
        Bm(uid(4, 2), "RECEIVED", "퇴근길 한마디", 2, now.minus(Duration.ofDays(2)), now.minus(Duration.ofHours(22))),
        Bm(uid(4, 5), "RECEIVED", "연말 응원", 3, now.minus(Duration.ofDays(3)), now.minus(Duration.ofMinutes(40))),
    )
    private val examples = listOf("오늘 하루 수고했어요", "충분히 잘하고 있어요", "푹 자고 일어나요", "괜찮아, 천천히 해도 돼요")
    private val bannedWords = listOf("송금", "계좌", "사고", "엄마", "아빠", "아들", "딸", "입금")
    private var lettersToday = 0
    private var lastRequestAt: Instant? = null

    private fun isBookmarked(id: String) = bookmarks.any { it.id == id }
    /** 열어 본 지 24시간이 지났는지(= 북마크로만 남아 있는 상태). 열람 시각을 모르면 지난 것으로 본다. */
    private fun Mail.pastKeep(): Boolean = openedAt?.plus(Duration.ofHours(KEEP_HOURS))?.isAfter(now)?.not() ?: true

    @Synchronized
    fun handle(method: String, path: String, url: HttpUrl, auth: String?, body: String): MockReply {
        if (auth.isNullOrBlank()) return error(401, "AUTH_EXPIRED", "다시 로그인해 주세요")
        val req: JsonObject = runCatching { json.parseToJsonElement(body).jsonObject }.getOrDefault(JsonObject(emptyMap()))
        val seg = path.split("/")

        return when {
            // ---- 편지 요청 ----
            method == "GET" && path == "letter-requests/examples" -> data(200) {
                put("items", buildJsonArray { examples.forEachIndexed { i, t -> add(buildJsonObject { put("id", uid(9, i + 1)); put("text", t) }) } })
            }
            method == "POST" && path == "letter-requests/check" -> {
                val (title, content) = titleContent(req)
                lengthError(title, content) ?: data(200) { put("blocked", blockedReason(title, content) != null); put("reasonType", blockedReason(title, content)) }
            }
            method == "POST" && path == "letter-requests" -> {
                val (title, content) = titleContent(req)
                lengthError(title, content)?.let { return it }
                lastRequestAt?.plus(Duration.ofHours(24))?.takeIf { it.isAfter(now) }?.let { return error(409, "REQUEST_COOLDOWN", "잠시 뒤에 다시 요청할 수 있어요", "retryAt" to it.toString()) }
                blockedReason(title, content)?.let { return error(422, "TEXT_BLOCKED", "이 내용은 보낼 수 없어요", "reasonType" to it) }
                lastRequestAt = now
                val r = MyReq(uid(7, 10 + myRequests.size), title, content, "REVIEWING")
                myRequests.add(0, r)
                data(201) { myJson(this, r) }
            }
            method == "GET" && path == "letter-requests" -> {
                val open = requests.filter { it.expiresAt.isAfter(now) && it.replyCount < REPLY_MAX }
                val soon = now.plus(Duration.ofHours(6))
                data(200) {
                    put("closingSoon", buildJsonArray { open.filter { it.expiresAt.isBefore(soon) }.sortedBy { it.expiresAt }.forEach { r -> add(buildJsonObject { openJson(this, r, true) }) } })
                    put("items", buildJsonArray { open.sortedBy { it.publishedAt }.forEach { r -> add(buildJsonObject { openJson(this, r, r.expiresAt.isBefore(soon)) }) } })
                    put("meta", buildJsonObject { put("nextCursor", null as String?) })
                }
            }
            method == "GET" && seg.size == 2 && seg[0] == "letter-requests" -> {
                val r = requests.firstOrNull { it.id == seg[1] }
                if (r == null || r.expiresAt.isBefore(now) || r.replyCount >= REPLY_MAX) error(410, "REQUEST_CLOSED", "마감된 요청이에요")
                else data(200) { openJson(this, r, r.expiresAt.isBefore(now.plus(Duration.ofHours(6)))) }
            }
            method == "GET" && path == "users/me/letter-requests" -> page(myRequests, url) { myJson(this, it) }
            method == "POST" && seg.size == 5 && seg[2] == "letter-requests" && seg[4] == "completion-ack" -> {
                myRequests.firstOrNull { it.id == seg[3] }?.ack = true
                MockReply(204)
            }

            // ---- 우표 · 보내기 ----
            method == "GET" && path == "stamps" -> data(200) {
                put("items", buildJsonArray { stampNames.indices.forEach { i -> add(buildJsonObject { put("id", uid(8, i + 1)); put("name", "우표 ${i + 1}"); put("imageUrl", stampUrl(i)); put("sortOrder", i + 1) }) } })
            }
            method == "POST" && path == "letters/upload-url" -> {
                val sec = req["durationSec"]?.jsonPrimitive?.intOrNull ?: 0
                if (sec > LETTER_MAX_SEC) return error(400, "RECORDING_TOO_LONG", "조금만 더 짧게 읽어볼까요?", "limitSec" to LETTER_MAX_SEC)
                val r = requests.firstOrNull { it.id == req["requestId"]?.jsonPrimitive?.contentOrNull }
                if (r == null || r.expiresAt.isBefore(now) || r.replyCount >= REPLY_MAX) return error(409, "REQUEST_CLOSED", "마감된 요청이에요")
                if (lettersToday >= DAILY_LIMIT) return error(409, "LETTER_DAILY_LIMIT", "오늘은 충분히 보내주셨어요", "retryAt" to tomorrow())
                val key = "todok/letters/1/${UUID.randomUUID()}"
                data(200) {
                    put("uploadUrl", "https://s3-mock.invalid/$key?expires=${now.plusSeconds(900).epochSecond}")
                    put("audioKey", key); put("method", "PUT")
                    put("headers", buildJsonObject { put("Content-Type", "audio/mp4") })
                    put("expiresAt", now.plusSeconds(900).toString())
                }
            }
            method == "POST" && path == "letters" -> {
                val stampIdx = (1..stampNames.size).firstOrNull { uid(8, it) == req["stampId"]?.jsonPrimitive?.contentOrNull }?.minus(1)
                    ?: return error(400, "STAMP_REQUIRED", "우표를 골라 붙여주세요")
                val r = requests.firstOrNull { it.id == req["requestId"]?.jsonPrimitive?.contentOrNull }
                if (r == null || r.expiresAt.isBefore(now) || r.replyCount >= REPLY_MAX) return error(409, "REQUEST_CLOSED", "마감된 요청이에요")
                lettersToday++
                r.replyCount++
                val s = Sent(uid(5, 10 + sent.size + lettersToday), r.title, stampIdx, "REVIEWING", now)
                sent.add(0, s)
                // 보낸 편지는 최근 30개만 보관한다(서버에 요청 중). 넘치면 가장 오래된 것부터 삭제.
                while (sent.size > SENT_MAX) sent.removeAt(sent.lastIndex)
                simulateReplyToMyRequest()
                data(201) { sentJson(this, s) }
            }

            // ---- 우체통 ----
            method == "GET" && path == "mailbox" -> {
                val keep = Duration.ofHours(KEEP_HOURS)
                val unreadShown = mailbox.filter { !it.isRead }.sortedByDescending { it.receivedAt }
                    .filterIndexed { idx, l -> Duration.between(l.receivedAt, now) < keep || idx < UNREAD_MAX }.map { it.id }.toSet()
                val visible = mailbox.filter { l ->
                    when {
                        isBookmarked(l.id) -> true
                        !l.isRead -> l.id in unreadShown
                        else -> l.expiresAt == null || l.expiresAt!!.isAfter(now)
                    }
                }.sortedByDescending { it.receivedAt }
                val unread = visible.count { !it.isRead }
                data(200) {
                    put("unreadCount", unread)
                    put("items", buildJsonArray { visible.forEach { m -> add(buildJsonObject { mailJson(this, m) }) } })
                    put("meta", buildJsonObject { put("nextCursor", null as String?) })
                }
            }
            method == "POST" && seg.size == 3 && seg[0] == "letters" && seg[2] == "open" -> {
                val m = mailbox.firstOrNull { it.id == seg[1] } ?: return error(410, "CONTENT_UNAVAILABLE", "더 이상 들을 수 없는 편지예요")
                if (m.isRead && !isBookmarked(m.id) && m.expiresAt?.isBefore(now) == true) return error(410, "LETTER_EXPIRED", "시간이 지나 사라진 편지예요")
                if (!m.isRead) {
                    m.isRead = true; m.openedAt = now
                    m.expiresAt = if (isBookmarked(m.id)) null else now.plus(Duration.ofHours(KEEP_HOURS))
                }
                data(200) {
                    put("streamUrl", SAMPLE_AUDIO_URL); put("streamUrlExpiresAt", now.plusSeconds(330).toString())
                    put("openedAt", m.openedAt.toString()); put("mailboxExpiresAt", (m.expiresAt ?: m.openedAt!!.plus(Duration.ofHours(KEEP_HOURS))).toString())
                    put("requestTitle", m.title); put("requestContent", m.content); put("senderNickname", m.sender)
                }
            }
            method == "GET" && seg.size == 3 && seg[0] == "letters" && seg[2] == "stream-url" -> {
                // 받은 편지는 받은 사람만, 내가 보낸 편지는 보낸 사람(나)도 다시 들을 수 있어야 한다(서버에 요청 중)
                if (mailbox.none { it.id == seg[1] } && sent.none { it.id == seg[1] }) error(410, "LETTER_EXPIRED", "시간이 지나 사라진 편지예요")
                else data(200) { put("streamUrl", SAMPLE_AUDIO_URL); put("expiresAt", now.plusSeconds(330).toString()) }
            }
            seg.size == 3 && seg[0] == "letters" && seg[2] == "reactions" -> {
                if (mailbox.none { it.id == seg[1] }) error(410, "CONTENT_UNAVAILABLE", "더 이상 들을 수 없는 편지예요") else MockReply(204)
            }

            // ---- 보낸 편지 · 북마크 ----
            method == "GET" && path == "users/me/sent-letters" -> page(sent.sortedByDescending { it.submittedAt }, url) { sentJson(this, it) }
            method == "DELETE" && seg.size == 4 && seg[2] == "sent-letters" -> {
                if (!sent.removeAll { it.id == seg[3] }) error(404, "CONTENT_UNAVAILABLE", "편지를 찾을 수 없어요")
                else { bookmarks.removeAll { it.id == seg[3] }; MockReply(204) }
            }
            method == "GET" && path == "users/me/bookmarks" -> page(bookmarks.sortedByDescending { it.bookmarkedAt }, url) { bmJson(this, it) }
            method == "PUT" && seg.size == 3 && seg[0] == "letters" && seg[2] == "bookmark" -> {
                val id = seg[1]
                val m = mailbox.firstOrNull { it.id == id }
                val s = sent.firstOrNull { it.id == id }
                if (m == null && s == null) return error(410, "CONTENT_UNAVAILABLE", "더 이상 들을 수 없는 편지예요")
                if (!isBookmarked(id)) {
                    if (bookmarks.size >= BOOKMARK_MAX) {
                        val oldest = bookmarks.minByOrNull { it.bookmarkedAt }!!
                        if (req["replaceOldest"]?.jsonPrimitive?.booleanOrNull != true)
                            return MockReply(409, buildJsonObject { put("error", buildJsonObject {
                                put("code", "BOOKMARK_FULL"); put("message", "가장 오래된 북마크 1개가 삭제돼요")
                                put("details", buildJsonObject { put("oldestBookmark", buildJsonObject { put("id", oldest.id); put("requestTitle", oldest.title); put("direction", oldest.direction) }) })
                            }) }.toString())
                        removeBookmark(oldest.id)
                    }
                    val bm = if (m != null) Bm(id, "RECEIVED", m.title, m.stampIdx, now, m.receivedAt) else Bm(id, "SENT", s!!.title, s.stampIdx, now, s.submittedAt)
                    bookmarks.add(bm)
                    m?.expiresAt = null // 북마크한 편지는 24시간이 지나도 남는다
                }
                data(200) { bmJson(this, bookmarks.first { it.id == id }) }
            }
            method == "DELETE" && seg.size == 3 && seg[0] == "letters" && seg[2] == "bookmark" -> { removeBookmark(seg[1]); MockReply(204) }
            else -> error(404, "CONTENT_UNAVAILABLE", "가짜 서버에 없는 경로예요: $method $path")
        }
    }

    /** 북마크를 풀면, 받은 편지는 열어 본 지 24시간이 안 됐으면 남은 시간만큼 더 남고 지났으면 바로 사라진다. */
    private fun removeBookmark(id: String) {
        bookmarks.removeAll { it.id == id }
        val m = mailbox.firstOrNull { it.id == id } ?: return
        if (m.pastKeep()) mailbox.remove(m) else m.expiresAt = m.openedAt!!.plus(Duration.ofHours(KEEP_HOURS))
    }

    /** 데모: 내가 다른 사람의 요청에 답장을 보낼 때마다 내 요청 하나가 답장을 한 통 받는다. 3명이 차면 완료. */
    private fun simulateReplyToMyRequest() {
        val r = myRequests.firstOrNull { it.status == "PUBLISHED" } ?: return
        r.replyCount = (r.replyCount + 1).coerceAtMost(REPLY_MAX)
        if (r.replyCount >= REPLY_MAX) { r.status = "COMPLETED"; r.completedAt = now; r.expiresAt = null; r.ack = false }
        // 답장은 내가 요청한 문구를 그대로 읽은 목소리
        mailbox.add(0, Mail(uid(4, 100 + mailbox.size), r.title, r.replyCount % stampNames.size, false, now, null, "다정한 고양이", null, r.content))
    }

    // ---- 응답 조각 ----
    private fun openJson(b: JsonObjectBuilder, r: Req, closingSoon: Boolean) {
        b.put("id", r.id); b.put("title", r.title); b.put("content", r.content); b.put("expiresAt", r.expiresAt.toString()); b.put("closingSoon", closingSoon)
        b.put("replyCount", r.replyCount); b.put("publishedAt", r.publishedAt.toString()); b.put("requesterNickname", r.nickname)
    }

    private fun myJson(b: JsonObjectBuilder, r: MyReq) {
        b.put("id", r.id); b.put("title", r.title); b.put("content", r.content); b.put("status", r.status)
        b.put("publishedAt", r.publishedAt?.toString()); b.put("expiresAt", r.expiresAt?.toString()); b.put("rejectReason", r.rejectReason); b.put("createdAt", r.createdAt.toString())
        b.put("replyCount", r.replyCount); b.put("completedAt", r.completedAt?.toString()); b.put("completionAcknowledged", r.ack)
    }

    private fun mailJson(b: JsonObjectBuilder, m: Mail) {
        b.put("id", m.id); b.put("requestTitle", m.title); b.put("stampImageUrl", stampUrl(m.stampIdx)); b.put("isRead", m.isRead)
        b.put("receivedAt", m.receivedAt.toString()); b.put("expiresAt", m.expiresAt?.toString()); b.put("bookmarked", isBookmarked(m.id)); b.put("reaction", null as String?)
        b.put("senderNickname", m.sender); b.put("openedAt", m.openedAt?.toString())
    }

    private fun sentJson(b: JsonObjectBuilder, s: Sent) {
        b.put("id", s.id); b.put("requestTitle", s.title); b.put("status", s.status); b.put("stampImageUrl", stampUrl(s.stampIdx))
        b.put("reaction", s.reaction); b.put("submittedAt", s.submittedAt.toString()); b.put("deliveredAt", if (s.status == "PUBLISHED") s.submittedAt.plusSeconds(600).toString() else null)
        b.put("bookmarked", isBookmarked(s.id)); b.put("reactedAt", s.reactedAt?.toString()); b.put("rejectReasonCode", null as String?)
    }

    private fun bmJson(b: JsonObjectBuilder, bm: Bm) {
        val disappears = if (bm.direction == "RECEIVED") mailbox.firstOrNull { it.id == bm.id }?.pastKeep() ?: true else sent.none { it.id == bm.id }
        b.put("id", bm.id); b.put("direction", bm.direction); b.put("requestTitle", bm.title); b.put("stampImageUrl", stampUrl(bm.stampIdx))
        b.put("bookmarkedAt", bm.bookmarkedAt.toString()); b.put("disappearsOnRemove", disappears); b.put("receivedAt", bm.receivedAt.toString())
    }

    /** 앱에 들어 있는 우표 그림을 가리키는 주소(진짜 서버는 S3 서명 주소를 준다). Coil 이 읽을 수 있다. */
    private fun stampUrl(i: Int) = "android.resource://com.todok.app/drawable/${stampRes[i.coerceIn(0, stampRes.lastIndex)]}"

    private fun titleContent(req: JsonObject) = (req["title"]?.jsonPrimitive?.contentOrNull.orEmpty()) to (req["content"]?.jsonPrimitive?.contentOrNull.orEmpty())
    private fun lengthError(title: String, content: String): MockReply? =
        if (title.length > 10 || content.length > 100) error(400, "TEXT_TOO_LONG", "글자 수를 줄여주세요", "maxTitle" to 10, "maxContent" to 100) else null
    private fun blockedReason(title: String, content: String): String? = if (bannedWords.any { title.contains(it) || content.contains(it) }) "WORD" else null

    private fun <T> page(all: List<T>, url: HttpUrl, row: JsonObjectBuilder.(T) -> Unit): MockReply {
        val limit = (url.queryParameter("limit")?.toIntOrNull() ?: 20).coerceIn(1, 50)
        val start = url.queryParameter("cursor")?.toIntOrNull() ?: 0
        val next = if (start + limit < all.size) (start + limit).toString() else null
        return data(200) {
            put("items", buildJsonArray { all.drop(start).take(limit).forEach { r -> add(buildJsonObject { row(r) }) } })
            put("meta", buildJsonObject { put("nextCursor", next) })
        }
    }

    private fun tomorrow() = LocalDate.now(ZoneId.of("Asia/Seoul")).plusDays(1).atStartOfDay(ZoneId.of("Asia/Seoul")).toInstant().toString()

    private fun data(code: Int, block: JsonObjectBuilder.() -> Unit) =
        MockReply(code, buildJsonObject { put("data", buildJsonObject(block)) }.toString())

    private fun error(code: Int, errorCode: String, message: String, vararg details: Pair<String, Any>) =
        MockReply(code, buildJsonObject {
            put("error", buildJsonObject {
                put("code", errorCode); put("message", message)
                if (details.isNotEmpty()) put("details", buildJsonObject {
                    details.forEach { (k, v) -> if (v is Number) put(k, v) else put(k, v.toString()) }
                })
            })
        }.toString())

    private companion object {
        const val SAMPLE_AUDIO_URL = "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-1.mp3"
        const val KEEP_HOURS = 24L
        const val REPLY_MAX = 3
        const val BOOKMARK_MAX = 30
        const val SENT_MAX = 30
        const val UNREAD_MAX = 5
        const val DAILY_LIMIT = 10
        const val LETTER_MAX_SEC = 30
        fun uid(kind: Int, n: Int) = "%08d-0000-0000-0000-%012d".format(kind, n)
    }
}
