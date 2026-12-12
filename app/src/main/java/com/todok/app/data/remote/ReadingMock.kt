package com.todok.app.data.remote

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.longOrNull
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
 * 계약서(openapi_app_all_v0.2_11-30.yaml) 형식으로 답하는 가짜 서버 — 글 · 낭독 편.
 * 서버에 추가를 요청 중인 필드(title, difficulty, alreadyUploaded, passageTitle, receivedReactions)도 같이 내려서 앱 쪽을 먼저 확인한다.
 * 앱을 껐다 켜면 상태가 초기화된다.
 */
@Singleton
class ReadingMock @Inject constructor() {
    private val json = Json { ignoreUnknownKeys = true }

    private class P(val id: Long, val title: String, val text: String, val category: String, val difficulty: String, val source: String, val estimatedSec: Int, val maxSec: Int, val summary: String? = null)
    private class FeedItem(val id: String, val passageId: Long, val nickname: String, val avatar: String, val sec: Int, val minutesAgo: Long)
    private class Mine(val id: String, var passageId: Long, var title: String, var text: String, var status: String, val sec: Int, val createdAt: Instant, val rejectCode: String? = null, val autoPublish: Boolean = false)

    private val passages = listOf(
        P(3, "윤동주 - 「서시」", "죽는 날까지 하늘을 우러러\n한 점 부끄럼이 없기를,\n잎새에 이는 바람에도\n나는 괴로워했다.\n별을 노래하는 마음으로\n모든 죽어가는 것을 사랑해야지.", "POEM", "EASY", "윤동주, 「서시」(1941)", 45, 120, "“죽는 날까지 하늘을 우러러 한 점 부끄럼이 없기를...”"),
        P(9, "나태주 - 「풀꽃」", "자세히 보아야 예쁘다.\n오래 보아야 사랑스럽다.\n너도 그렇다.", "POEM", "NORMAL", "나태주, 「풀꽃」", 20, 120, "“내가 그의 이름을 불러 주기 전에는 그는 다만... ”"),
        P(10, "생텍쥐페리 - 「어린왕자」", "가장 중요한 것은 눈에 보이지 않아.\n마음으로 보아야 잘 보여.", "STORY", "NORMAL", "생텍쥐페리, 「어린왕자」", 30, 180, "\"가장 중요한 것은 눈에 보이지 않아.\""),
        P(11, "헤르만 헤세 - 「데미안」", "\"새는 알에서 나오려고 투쟁한다.\n알은 세계이다.\n태어나려는 자는 하나의 세계를 깨뜨려야 한다.\n\n새는 신에게로 날아간다.\n그 신의 이름은 아브락사스다.\"\n\n내 속에서 솟아 나오려는 것, 바로 그것을 나는 살아보려고 했다. 왜 그것이 그토록 어려웠을까. 참된 소명은 오직 자기 자신에게로 가는 길을 찾는 것뿐이었다.", "STORY", "HARD", "공유마당", 120, 120, "\"새는 알에서 나오려고 투쟁한다. 알은 세계이다...\""),
        P(12, "이순신 장군", "죽고자 하면 살 것이고,\n살고자 하면 죽을 것이다.", "QUOTE", "EASY", "이순신 장군", 12, 30, "\"죽고자 하면 살 것이고, 살고자 하면 죽을 것이다.\""),
        P(1, "바람이 머무는 자리", "예시 글은 천천히 읽어도 괜찮아요.\n들뜬 마음은 잠시 내려놓고\n숨을 한 번 고른 뒤에 읽어보세요.", "STORY", "EASY", "토독 팀 작성", 40, 180),
        P(2, "오늘 하루도 잘 버텼어", "오늘 하루도 잘 버텼어.\n그걸로 충분해.", "QUOTE", "EASY", "토독 팀 작성", 10, 30),
        P(4, "괜찮아, 천천히", "괜찮아, 천천히 가도\n너의 속도가 맞는 속도야.", "QUOTE", "EASY", "토독 팀 작성", 12, 30),
        P(5, "작은 용기", "작은 용기는 거창하지 않아.\n창문을 열어 바람을 맞는 일,\n오늘 처음 누군가에게 안부를 묻는 일.\n그런 날이 쌓여서 우리는 조금씩 단단해져.", "STORY", "NORMAL", "토독 팀 작성", 50, 180),
        P(6, "비 오는 날의 편지", "비가 오면 세상이 조금 느려져요.\n그래서 나도 느리게 걸어도 괜찮은 날이에요.\n젖은 어깨 위로 누군가의 안부가 닿기를.", "POEM", "NORMAL", "토독 팀 작성", 40, 120),
        P(7, "편견 없는 목소리", "서툴러도 괜찮아.\n네 목소리로 읽은 문장은\n세상에 하나뿐이니까.", "QUOTE", "EASY", "토독 팀 작성", 15, 30),
        P(8, "긴 밤의 끝에서", "긴 밤에도 끝은 있어요. 어둠이 깊을수록 새벽은 가까워지고, 가장 조용한 시간에 가장 먼저 해가 준비를 시작하니까요. 오늘 밤이 길었다면, 그만큼 당신이 오래 버틴 거예요.", "STORY", "HARD", "토독 팀 작성", 70, 180),
    )
    private fun p(id: Long) = passages.first { it.id == id }

    // 최신순
    private val feed = listOf(
        FeedItem(uid(2, 11), 5, "별빛 산책", "GREEN", 33, 10), FeedItem(uid(2, 10), 5, "햇살 한 줌", "YELLOW", 51, 40),
        FeedItem(uid(2, 9), 12, "별빛 우체부", "CREAM", 11, 90), FeedItem(uid(2, 8), 10, "햇살 한 줌", "YELLOW", 31, 130),
        FeedItem(uid(2, 7), 9, "초록 잎사귀", "GREEN", 18, 200), FeedItem(uid(2, 6), 3, "구름 한 조각", "CORAL", 45, 300),
        FeedItem(uid(2, 5), 6, "오늘의 두더지", "CREAM", 27, 500), FeedItem(uid(2, 4), 4, "느린 우체부", "YELLOW", 9, 800),
        FeedItem(uid(2, 3), 8, "조용한 새싹", "GREEN", 78, 1200), FeedItem(uid(2, 2), 2, "달빛 편지", "CORAL", 12, 2000),
        FeedItem(uid(2, 1), 5, "새벽 고슴도치", "CREAM", 42, 3000),
    )

    private val mine = mutableListOf(
        Mine(uid(3, 1), 1, "바람이 머무는 자리", "바람은 늘 어딘가로\n향하지만, 때로는 한자리에\n오래 머물기도 합니다.\n흔들리는 나뭇잎 사이로,\n조용히 스치는 햇살 아래로.\n보이지 않아도 느낄 수 있는\n작은 위로처럼, 그 자리에서\n오래도록 곁을 지켜 줍니다.", "PUBLISHED", 42, Instant.now().minus(Duration.ofDays(2))),
        Mine(uid(3, 2), 4, "괜찮아, 천천히", "괜찮아, 천천히 가도 돼.\n서두르지 않아도 길은\n언제나 거기에 있으니까.\n오늘은 조금 쉬어 가도 괜찮아.", "PUBLISHED", 27, Instant.now().minus(Duration.ofDays(5))),
        Mine(uid(3, 3), 2, "오늘 하루도 잘 버텼어", "오늘 하루도 잘 버텼어.\n그걸로 충분해.", "REVIEWING", 12, Instant.now().minus(Duration.ofHours(1))),
        Mine(uid(3, 4), 5, "작은 용기", "작은 용기는 거창하지 않아.", "WITHDRAWN", 52, Instant.now().minus(Duration.ofDays(8))),
        Mine(uid(3, 5), 6, "말없이 곁에", "말없이 곁에 있어 주는 일.", "REJECTED", 27, Instant.now().minus(Duration.ofDays(11)), rejectCode = "OFF_TOPIC"),
    )
    private var uploadsToday = 0
    private val bookmarked = mutableSetOf<String>()
    private var nextMine = 100

    @Synchronized
    fun handle(method: String, path: String, url: HttpUrl, auth: String?, body: String): MockReply {
        if (auth.isNullOrBlank()) return error(401, "AUTH_EXPIRED", "다시 로그인해 주세요")
        val req: JsonObject = runCatching { json.parseToJsonElement(body).jsonObject }.getOrDefault(JsonObject(emptyMap()))
        val seg = path.split("/")
        publishReviewed()

        return when {
            method == "GET" && path == "meta/filters" -> data(200) {
                put("categories", codeLabels("QUOTE" to "명언", "POEM" to "시", "STORY" to "소설 한 구절"))
                put("moods", codeLabels("COURAGE" to "용기", "HOPE" to "희망", "CALM" to "평온"))
                put("typeTags", codeLabels())
                put("difficulties", codeLabels("EASY" to "쉬움", "NORMAL" to "보통", "HARD" to "어려움"))
            }
            method == "GET" && path == "passages" -> {
                val cat = url.queryParameter("category")
                val diffs = url.queryParameter("difficulty")?.split(",")?.filter { it.isNotBlank() }.orEmpty()
                val rows = passages.filter { (cat == null || it.category == cat) && (diffs.isEmpty() || it.difficulty in diffs) }
                page(rows, url) { passageJson(this, it) }
            }
            method == "POST" && path == "readings/upload-url" -> {
                val pid = req["passageId"]?.jsonPrimitive?.longOrNull ?: return error(400, "SERVER_ERROR", "passageId 가 필요해요")
                val sec = req["durationSec"]?.jsonPrimitive?.intOrNull ?: 0
                val ps = passages.firstOrNull { it.id == pid } ?: return error(404, "CONTENT_UNAVAILABLE", "낭독 문장을 찾을 수 없어요")
                if (sec > ps.maxSec) return error(400, "RECORDING_TOO_LONG", "조금만 더 짧게 읽어볼까요?", "limitSec" to ps.maxSec)
                if (uploadsToday >= 5) return error(409, "UPLOAD_DAILY_LIMIT", "오늘은 충분히 읽어주셨어요", "retryAt" to tomorrow())
                val key = "todok/readings/1/${UUID.randomUUID()}"
                data(200) {
                    put("uploadUrl", "https://s3-mock.invalid/$key?expires=${Instant.now().plusSeconds(900).epochSecond}")
                    put("audioKey", key); put("method", "PUT")
                    put("headers", buildJsonObject { put("Content-Type", "audio/mp4") })
                    put("expiresAt", Instant.now().plusSeconds(900).toString())
                }
            }
            method == "POST" && path == "readings" -> {
                val pid = req["passageId"]?.jsonPrimitive?.longOrNull ?: return error(400, "SERVER_ERROR", "passageId 가 필요해요")
                val sec = req["durationSec"]?.jsonPrimitive?.intOrNull ?: 0
                val ps = passages.firstOrNull { it.id == pid } ?: return error(404, "CONTENT_UNAVAILABLE", "낭독 문장을 찾을 수 없어요")
                uploadsToday++
                // 같은 글은 1인 1개만 공개: 다시 올리면 검수를 통과한 뒤 이전 것과 교체된다(그때까지 이전 것은 그대로 공개) — [publishReviewed] 참고
                val m = Mine(uid(3, nextMine++), pid, ps.title, ps.text, "REVIEWING", sec, Instant.now(), autoPublish = true)
                mine.add(0, m)
                data(201) { myJson(this, m) }
            }
            method == "GET" && path == "readings/feed" -> {
                val cat = url.queryParameter("category")
                val diffs = url.queryParameter("difficulty")?.split(",")?.filter { it.isNotBlank() }.orEmpty()
                val rows = feed.filter { f -> val ps = p(f.passageId); (cat == null || ps.category == cat) && (diffs.isEmpty() || ps.difficulty in diffs) }
                page(rows, url) { cardJson(this, it) }
            }
            method == "GET" && seg.size == 3 && seg[0] == "passages" && seg[2] == "readings" -> {
                val pid = seg[1].toLongOrNull()
                page(feed.filter { it.passageId == pid }, url) { cardJson(this, it) }
            }
            method == "GET" && seg.size == 3 && seg[0] == "readings" && seg[2] == "stream-url" -> {
                val id = seg[1]
                if (feed.none { it.id == id } && mine.none { it.id == id }) return error(410, "CONTENT_UNAVAILABLE", "더 이상 들을 수 없는 목소리예요")
                val sec = feed.firstOrNull { it.id == id }?.sec ?: mine.first { it.id == id }.sec
                data(200) {
                    put("streamUrl", SAMPLE_AUDIO_URL)
                    put("expiresAt", Instant.now().plusSeconds(sec + 300L).toString())
                }
            }
            seg.size == 3 && seg[0] == "readings" && seg[2] == "reactions" -> {
                if (feed.none { it.id == seg[1] }) error(410, "CONTENT_UNAVAILABLE", "더 이상 들을 수 없는 목소리예요") else MockReply(204)
            }
            seg.size == 3 && seg[0] == "readings" && seg[2] == "bookmark" -> when (method) {
                "PUT" -> { bookmarked += seg[1]; data(200) { put("id", seg[1]); put("bookmarkedAt", Instant.now().toString()) } }
                else -> { bookmarked -= seg[1]; MockReply(204) }
            }
            method == "GET" && path == "users/me/readings" -> {
                val st = url.queryParameter("status")
                page(mine.filter { st == null || it.status == st }, url) { myJson(this, it) }
            }
            seg.size >= 4 && seg[0] == "users" && seg[2] == "readings" -> myReadingRoute(method, seg)
            else -> error(404, "CONTENT_UNAVAILABLE", "가짜 서버에 없는 경로예요: $method $path")
        }
    }

    /** 가짜 서버의 운영자 검수: 방금 올린 낭독은 1분 뒤 통과해서 공개되고, 같은 글의 이전 공개본은 이때 교체(삭제)된다. */
    private fun publishReviewed() {
        val now = Instant.now()
        mine.filter { it.autoPublish && it.status == "REVIEWING" && Duration.between(it.createdAt, now).seconds >= REVIEW_SECONDS }.forEach { m ->
            m.status = "PUBLISHED"
            mine.removeAll { it !== m && it.passageId == m.passageId && it.status == "PUBLISHED" }
        }
    }

    private fun myReadingRoute(method: String, seg: List<String>): MockReply {
        val m = mine.firstOrNull { it.id == seg[3] } ?: return error(404, "CONTENT_UNAVAILABLE", "낭독을 찾을 수 없어요")
        return when {
            method == "GET" && seg.size == 4 -> data(200) { myJson(this, m, withReactions = true) }
            method == "DELETE" && seg.size == 4 -> { mine.remove(m); MockReply(204) }
            method == "POST" && seg.size == 5 && seg[4] == "withdraw" -> { m.status = "WITHDRAWN"; data(200) { myJson(this, m) } }
            method == "POST" && seg.size == 5 && seg[4] == "republish" -> {
                if (m.status != "WITHDRAWN") error(409, "CONTENT_UNAVAILABLE", "비공개 상태가 아니에요")
                else { m.status = "PUBLISHED"; data(200) { myJson(this, m) } }
            }
            else -> error(404, "CONTENT_UNAVAILABLE", "가짜 서버에 없는 경로예요")
        }
    }

    // ---- 응답 조각 ----
    private fun passageJson(b: JsonObjectBuilder, p: P) {
        b.put("id", p.id); b.put("title", p.title); b.put("text", p.text)
        b.put("category", p.category); b.put("mood", null as String?); b.put("source", p.source)
        b.put("charCount", p.text.length); b.put("estimatedSec", p.estimatedSec); b.put("maxRecordSec", p.maxSec)
        b.put("difficulty", p.difficulty); b.put("alreadyUploaded", mine.any { it.passageId == p.id && it.status != "WITHDRAWN" && it.status != "REJECTED" })
        b.put("summary", p.summary)
    }

    private fun cardJson(b: JsonObjectBuilder, f: FeedItem) {
        val ps = p(f.passageId)
        b.put("id", f.id); b.put("passageId", ps.id); b.put("passageTitle", ps.title); b.put("passageText", ps.text)
        b.put("source", ps.source); b.put("difficulty", ps.difficulty)
        b.put("nickname", f.nickname); b.put("avatarCode", f.avatar); b.put("durationSec", f.sec)
        b.put("createdAt", Instant.now().minus(Duration.ofMinutes(f.minutesAgo)).toString())
        b.put("isMine", false); b.put("bookmarked", f.id in bookmarked); b.put("myReaction", null as String?)
    }

    private fun myJson(b: JsonObjectBuilder, m: Mine, withReactions: Boolean = false) {
        b.put("id", m.id); b.put("passageId", m.passageId); b.put("passageTitle", m.title); b.put("passageText", m.text)
        b.put("status", m.status); b.put("durationSec", m.sec); b.put("rejectReasonCode", m.rejectCode)
        b.put("createdAt", m.createdAt.toString()); b.put("publishedAt", if (m.status == "PUBLISHED") m.createdAt.plusSeconds(600).toString() else null)
        if (withReactions) b.put("receivedReactions", buildJsonArray {
            if (m.status == "PUBLISHED") {
                add(buildJsonObject { put("reaction", "CHEER"); put("receivedAt", Instant.now().minus(Duration.ofHours(5)).toString()) })
                add(buildJsonObject { put("reaction", "WARM"); put("receivedAt", Instant.now().minus(Duration.ofDays(1)).toString()) })
            }
        })
    }

    private fun codeLabels(vararg rows: Pair<String, String>) = buildJsonArray {
        rows.forEach { (c, l) -> add(buildJsonObject { put("code", c); put("label", l) }) }
    }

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
        /** 임시 재생 주소(서명 URL 이 오면 서버가 준다) */
        const val REVIEW_SECONDS = 60L
        const val SAMPLE_AUDIO_URL = "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-1.mp3"
        fun uid(kind: Int, n: Int) = "%08d-0000-0000-0000-%012d".format(kind, n)
    }
}
