package com.todok.app.data.remote

import android.content.Context
import android.net.Uri
import android.util.Log
import com.todok.app.domain.model.BookmarkOwner
import com.todok.app.domain.model.BookmarkedLetter
import com.todok.app.domain.model.ErrorCode
import com.todok.app.domain.model.LetterOpenResult
import com.todok.app.domain.model.LetterRequest
import com.todok.app.domain.model.LetterRequestList
import com.todok.app.domain.model.MailLetter
import com.todok.app.domain.model.Mailbox
import com.todok.app.domain.model.MyLetterRequest
import com.todok.app.domain.model.ReactionType
import com.todok.app.domain.model.SentLetter
import com.todok.app.core.designsystem.StampCatalog
import com.todok.app.domain.model.Stamp
import com.todok.app.domain.model.TodokException
import com.todok.app.domain.repository.LetterRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody
import java.io.File
import java.time.Instant
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Named
import javax.inject.Singleton

/** 목록에서 받은 편지 · 보낸 편지 정보를 기억해 두었다가, 편지를 열 때 제목 · 우표 같은 값을 채운다. */
@Singleton
class LetterCache @Inject constructor() {
    val mail = ConcurrentHashMap<String, MailLetter>()
    /** 내가 보낸 편지(id → 제목 · 우표). 보낸 사람은 /open 이 아니라 재생 주소로 다시 듣는다. */
    val sent = ConcurrentHashMap<String, Pair<String, String>>()
    /** 가짜 서버 모드에서만: 내가 보낸 편지의 음성 파일(내 폰에 복사해 두고 재생한다) */
    val localAudio = ConcurrentHashMap<String, String>()
}

@Singleton
class RemoteLetterRepository @Inject constructor(
    private val api: TodokApi,
    private val caller: ApiCaller,
    private val cache: LetterCache,
    @Named("upload") private val uploadClient: OkHttpClient,
    @ApplicationContext private val context: Context,
) : LetterRepository {

    @Volatile private var reactionCache: Map<String, ReactionType>? = null

    // ---- 우체통 ----
    /** 편지의 우표 id 를 앱 우표 그림에 이으려면 /stamps 순서가 필요하다. 한 번만 받아 둔다(실패해도 편지는 그대로 보여 준다). */
    private suspend fun ensureStamps() {
        if (!StampCatalog.loaded) runCatching { stamps() }
    }

    override suspend fun mailbox(): Mailbox {
        ensureStamps()
        var unread = 0
        val items = mutableListOf<MailboxItemDto>()
        caller.call {
            var cursor: String? = null
            var first = true
            do {
                val page = api.mailbox(cursor, PAGE_SIZE).data
                if (first) { unread = page.unreadCount; first = false }
                items += page.items
                cursor = page.meta?.nextCursor.asCursor()
            } while (cursor != null)
        }
        val letters = items.map { it.toMail() }
        letters.forEach { cache.mail[it.id] = it }
        Log.d(TAG, "mailbox: ${letters.size}통 " + letters.joinToString { "${it.title}(열어봄=${it.opened}, 만료=${it.expiresAt}, 북마크=${it.bookmarked})" })
        return Mailbox(unreadCount = unread, letters = letters)
    }

    override suspend fun open(letterId: String): LetterOpenResult {
        Log.d(TAG, "open: id=$letterId 보낸편지로 기억=${cache.sent.containsKey(letterId)} 내폰녹음=${cache.localAudio.containsKey(letterId)}")
        // 내가 보낸 편지는 받은 사람의 /open 을 쓰지 않고 재생 주소로 다시 듣는다
        cache.sent[letterId]?.let { return openOwn(letterId, it.first, it.second) }
        val dto = try {
            caller.call { api.openLetter(letterId).data }
        } catch (e: TodokException) {
            // 목록 없이 바로 들어온 보낸 편지(북마크 등)는 받은 편지가 아니라서 이 오류가 온다. 재생 주소로 다시 시도한다.
            if (e.code == ErrorCode.CONTENT_UNAVAILABLE && cache.mail[letterId] == null) return openOwn(letterId, "", "") else throw e
        }
        val cached = cache.mail[letterId]
        val bookmarked = cached?.bookmarked ?: false
        val openedAt = dto.openedAt?.let(::parseInstant) ?: Instant.now()
        val letter = MailLetter(
            id = letterId, title = dto.requestTitle ?: cached?.title.orEmpty(), stampId = cached?.stampId.orEmpty(), opened = true,
            // 북마크한 편지는 24시간이 지나도 남으므로 만료 시각이 없다
            expiresAt = if (bookmarked) null else dto.mailboxExpiresAt?.let(::parseInstant),
            bookmarked = bookmarked, receivedAt = cached?.receivedAt ?: Instant.now(),
            senderNickname = dto.senderNickname?.takeIf { it.isNotBlank() } ?: cached?.senderNickname ?: "누군가",
            openedAt = openedAt,
        )
        cache.mail[letterId] = letter
        // [촬영용 임시 코드 - 주석 처리] 켜려면 아래 주석을 풀고 Common.kt 의 DEMO_LETTER_TEXT 도 푼다.
        // 박서진(하랑)이 보낸 "시험 전날" 답장은 화면 문구를 녹음 문안과 똑같이 보여 준다.
        // val body = if (com.todok.app.core.ui.DEMO_LETTER_TEXT && letter.title == "시험 전날" && letter.senderNickname == "하랑")
        //     "내일 시험이라 마음이 쓰이시겠어요. 지금까지 준비한 게 있으니 아는 문제부터 차분히 풀어보세요. 오늘은 너무 늦게까지 하지 말고 푹 주무셨으면 좋겠어요."
        // else dto.requestContent.orEmpty()
        val body = dto.requestContent.orEmpty()
        return LetterOpenResult(dto.streamUrl, letter, body = body)
    }

    private suspend fun openOwn(letterId: String, title: String, stampKey: String): LetterOpenResult {
        // 가짜 서버 모드: 보낼 때 내 폰에 복사해 둔 녹음 파일을 먼저 찾는다(메모리 기억이 없어도 파일 이름으로 찾는다)
        val local = (cache.localAudio[letterId]?.let { File(it) } ?: File(File(context.filesDir, "mock_audio"), "letter_$letterId.m4a"))
            .takeIf { it.exists() && it.length() > 0 }
        Log.d(TAG, "openOwn: id=$letterId 내폰녹음=${local?.absolutePath ?: "없음(재생 주소를 받는다)"}")
        val url = local?.let { Uri.fromFile(it).toString() } ?: caller.call { api.letterStream(letterId).data.streamUrl }
        val letter = MailLetter(letterId, title, stampKey, opened = true, expiresAt = null, bookmarked = true)
        return LetterOpenResult(url, letter, body = "")
    }

    override suspend fun react(letterId: String, reactionCode: String) {
        caller.call { api.reactLetter(letterId, ReactionReq(reactionCode)) }
    }

    override suspend fun setBookmark(letterId: String, bookmarked: Boolean, replaceOldest: Boolean) {
        caller.call { if (bookmarked) api.bookmarkLetter(letterId, BookmarkReq(replaceOldest)) else api.unbookmarkLetter(letterId) }
        cache.mail[letterId]?.let { cache.mail[letterId] = it.copy(bookmarked = bookmarked) }
    }

    override suspend fun bookmarks(): List<BookmarkedLetter> {
        ensureStamps()
        val list = caller.call { fetchAll { api.bookmarks(it, PAGE_SIZE).data } }.map { it.toBookmark() }
        list.filter { it.owner == BookmarkOwner.MINE }.forEach { cache.sent[it.id] = it.title to it.stampId }
        return list.sortedBy { it.date }
    }

    // ---- 편지 요청 ----
    override suspend fun requests(): LetterRequestList {
        var soon: List<OpenRequestDto> = emptyList()
        val items = mutableListOf<OpenRequestDto>()
        caller.call {
            var cursor: String? = null
            var first = true
            do {
                val page = api.openRequests(cursor, PAGE_SIZE).data
                if (first) { soon = page.closingSoon; first = false }
                items += page.items
                cursor = page.meta?.nextCursor.asCursor()
            } while (cursor != null)
        }
        return LetterRequestList(urgent = soon.map { it.toRequest() }, items = items.map { it.toRequest() })
    }

    override suspend fun request(id: String): LetterRequest = caller.call { api.openRequest(id).data }.toRequest()

    override suspend fun stamps(): List<Stamp> =
        caller.call { api.stamps().data.items.sortedBy { it.sortOrder }.map { it.toStamp() } }.also { list -> StampCatalog.set(list.map { it.id }) }

    /** 업로드 주소 받기 → 음성 파일을 S3 에 직접 올리기 → 편지 제출 */
    override suspend fun send(requestId: String, stampId: String?, file: File, durationSec: Int) {
        val stamp = stampId ?: throw TodokException(ErrorCode.STAMP_REQUIRED)
        caller.call {
            val up = api.letterUploadUrl(LetterUploadReq(requestId, durationSec, CONTENT_TYPE, file.length())).data
            val mock = ApiSwitch.modeOf(ApiGroup.LETTER) == ApiMode.MOCK
            // 개발 서버의 S3 는 가짜 주소(s3-mock.invalid)라 올리지 않고 건너뛴다
            if (!up.uploadUrl.contains("s3-mock.invalid") && !mock) putToS3(up, file)
            val saved = api.sendLetter(LetterCreateReq(requestId, up.audioKey, stamp, durationSec)).data
            cache.sent[saved.id] = saved.requestTitle to StampCatalog.key(saved.stampId ?: stamp, saved.stampImageUrl)
            if (mock) keepLocalCopy(saved.id, file)
        }
    }

    override suspend fun examples(): List<String> = caller.call { api.requestExamples().data.items.map { it.text } }

    override suspend fun checkText(title: String, body: String) {
        val r = caller.call { api.checkRequestText(LetterRequestTextReq(title, body)).data }
        if (r.blocked) throw TodokException(ErrorCode.TEXT_BLOCKED, details = mapOf("reasonType" to r.reasonType.orEmpty()))
    }

    override suspend fun createRequest(title: String, body: String) {
        caller.call { api.createRequest(LetterRequestTextReq(title, body)) }
    }

    override suspend fun myRequests(): List<MyLetterRequest> =
        caller.call { fetchAll { api.myRequests(it, PAGE_SIZE).data } }.map { it.toMyRequest() }

    /** 서버에 완료 확인 API 가 생기기 전에는 실패해도 넘어간다(완료 안내가 다시 보일 수 있다). */
    override suspend fun ackRequestCompletion(requestId: String) {
        runCatching { caller.call { api.ackRequestCompletion(requestId) } }
    }

    // ---- 보낸 편지 ----
    override suspend fun sentLetters(): List<SentLetter> {
        ensureStamps()
        val dtos = caller.call { fetchAll { api.sentLetters(it, PAGE_SIZE).data } }
        val types = reactionTypes()
        dtos.forEach { cache.sent[it.id] = it.requestTitle to StampCatalog.key(it.stampId, it.stampImageUrl) }
        return dtos.map { it.toSent(types) }
    }

    override suspend fun deleteSent(id: String) {
        caller.call { api.deleteSentLetter(id) }
        cache.sent.remove(id)
    }

    private suspend fun reactionTypes(): Map<String, ReactionType> = reactionCache ?: runCatching {
        caller.call { api.reactionTypes().data.items.associate { it.code to it.toDomain() } }
    }.getOrDefault(emptyMap()).also { if (it.isNotEmpty()) reactionCache = it }

    private suspend fun keepLocalCopy(letterId: String, file: File) = withContext(Dispatchers.IO) {
        runCatching {
            val dir = File(context.filesDir, "mock_audio").apply { mkdirs() }
            val dest = File(dir, "letter_$letterId.m4a")
            file.copyTo(dest, overwrite = true)
            cache.localAudio[letterId] = dest.absolutePath
            Log.d(TAG, "keepLocalCopy: 보낸 편지 $letterId 녹음 복사 완료 ${dest.length()}바이트")
        }.onFailure { Log.w(TAG, "keepLocalCopy: 녹음 복사 실패 (원본 ${file.absolutePath}, 있음=${file.exists()})", it) }
    }

    private suspend fun putToS3(up: UploadUrlDto, file: File) = withContext(Dispatchers.IO) {
        val builder = Request.Builder().url(up.uploadUrl).put(file.asRequestBody(CONTENT_TYPE.toMediaType()))
        up.headers.forEach { (k, v) -> builder.header(k, v) }
        uploadClient.newCall(builder.build()).execute().use { res ->
            if (!res.isSuccessful) throw TodokException(ErrorCode.SERVER_ERROR, message = "음성 올리기에 실패했어요(${res.code})")
        }
    }

    private companion object {
        const val TAG = "TodokLetter"
        const val PAGE_SIZE = 50
        const val CONTENT_TYPE = "audio/mp4"
    }
}
