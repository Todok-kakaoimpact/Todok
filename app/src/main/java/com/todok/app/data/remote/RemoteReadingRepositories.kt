package com.todok.app.data.remote

import com.todok.app.domain.model.ErrorCode
import com.todok.app.domain.model.MyReading
import com.todok.app.domain.model.Passage
import com.todok.app.domain.model.PassageCategory
import com.todok.app.domain.model.Difficulty
import com.todok.app.domain.model.ReactionType
import com.todok.app.domain.model.Reading
import com.todok.app.domain.model.ReceivedReaction
import com.todok.app.domain.model.StreamInfo
import com.todok.app.domain.model.TodokException
import com.todok.app.domain.repository.PassageRepository
import com.todok.app.domain.repository.ReadingRepository
import android.content.Context
import android.net.Uri
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody
import java.io.File
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Named
import javax.inject.Singleton

/** 서버에 단건 조회 API(/passages/{id}, /readings/{id})가 없어서, 목록에서 받은 항목을 기억해 두고 id 로 찾는다. */
@Singleton
class ReadingCache @Inject constructor() {
    val passages = ConcurrentHashMap<String, Passage>()
    val readings = ConcurrentHashMap<String, Reading>()
    /** 내 낭독의 id (재생할 때 내 목소리인지 알려 준다) */
    val mineIds: MutableSet<String> = ConcurrentHashMap.newKeySet()
    /** 가짜 서버 모드에서만: 내가 올린 낭독의 음성 파일(서버가 없으니 내 폰에 복사해 두고 재생한다) */
    val localAudio = ConcurrentHashMap<String, String>()
}

/** 커서 목록을 끝까지(최대 [maxPages] 쪽) 이어서 받는다. nextCursor 는 서버마다 숫자/문자열이 달라 JsonElement 로 받아 문자열로 본다. */
internal suspend fun <T> fetchAll(maxPages: Int = 10, page: suspend (cursor: String?) -> ItemsDto<T>): List<T> {
    val out = mutableListOf<T>()
    var cursor: String? = null
    repeat(maxPages) {
        val p = page(cursor)
        out += p.items
        cursor = p.meta?.nextCursor.asCursor() ?: return out
    }
    return out
}

internal fun JsonElement?.asCursor(): String? = (this as? JsonPrimitive)?.takeIf { it !is JsonNull }?.content?.takeIf { it.isNotEmpty() }

private const val PAGE_SIZE = 50

@Singleton
class RemotePassageRepository @Inject constructor(
    private val api: TodokApi,
    private val caller: ApiCaller,
    private val cache: ReadingCache,
) : PassageRepository {

    override suspend fun passages(category: PassageCategory?, difficulties: Set<Difficulty>): List<Passage> {
        val dtos = caller.call {
            fetchAll { api.passages(category?.name, difficulties.takeIf { it.isNotEmpty() }?.joinToString(",") { it.name }, it, PAGE_SIZE).data }
        }
        // 서버가 alreadyUploaded 를 아직 안 주면, 내 낭독 목록에서 이미 올린 글을 알아낸다(회수 · 반려된 것은 다시 올릴 수 있다)
        val uploadedIds: Set<Long> = if (dtos.any { it.alreadyUploaded == null }) {
            runCatching {
                caller.call { fetchAll { api.myReadings(null, it, PAGE_SIZE).data } }
                    .filter { it.status == "PUBLISHED" || it.status == "REVIEWING" }.map { it.passageId }.toSet()
            }.getOrDefault(emptySet())
        } else emptySet()
        val list = dtos.map { it.toPassage(it.alreadyUploaded ?: (it.id in uploadedIds)) }
            .filter { category == null || it.category == category }
            .filter { difficulties.isEmpty() || it.difficulty in difficulties }
        list.forEach { cache.passages[it.id] = it }
        return list
    }

    override suspend fun passage(id: String): Passage {
        cache.passages[id]?.let { return it }
        // 목록을 아직 받은 적이 없으면(앱을 다시 켠 직후 등) 한 번 받아서 찾는다
        passages(null, emptySet())
        return cache.passages[id] ?: throw TodokException(ErrorCode.CONTENT_UNAVAILABLE)
    }
}

@Singleton
class RemoteReadingRepository @Inject constructor(
    private val api: TodokApi,
    private val caller: ApiCaller,
    private val cache: ReadingCache,
    @Named("upload") private val uploadClient: OkHttpClient,
    @ApplicationContext private val context: Context,
) : ReadingRepository {

    @Volatile private var reactionCache: Map<String, ReactionType>? = null

    override suspend fun feed(category: PassageCategory?, difficulties: Set<Difficulty>): List<Reading> {
        val cards = caller.call {
            fetchAll { api.feed(category?.name, difficulties.takeIf { it.isNotEmpty() }?.joinToString(",") { it.name }, it, PAGE_SIZE).data }
        }
        val list = cards.map { it.toReading() }
        list.forEach(::remember)
        // 서버가 난이도 필터를 아직 안 지켜도 앱에서 한 번 더 거른다
        return list.filter { difficulties.isEmpty() || it.difficulty in difficulties }
    }

    override suspend fun reading(id: String): Reading {
        cache.readings[id]?.let { return it }
        feed(null, emptySet())
        return cache.readings[id] ?: throw TodokException(ErrorCode.CONTENT_UNAVAILABLE)
    }

    override suspend fun otherVoices(passageId: String, exceptReadingId: String): List<Reading> {
        val list = caller.call { fetchAll { api.passageReadings(passageId, it, PAGE_SIZE).data } }.map { it.toReading() }
        list.forEach(::remember)
        return list.filter { it.id != exceptReadingId }
    }

    override suspend fun streamUrl(id: String): StreamInfo {
        // 가짜 서버 모드: 내가 올린 낭독은 내 폰에 복사해 둔 음성 파일을 그대로 들려 준다(길이도 실제와 같다)
        cache.localAudio[id]?.let { path -> File(path).takeIf { it.exists() }?.let { return StreamInfo(Uri.fromFile(it).toString(), isMine = true) } }
        val dto = caller.call { api.readingStream(id) }.data
        return StreamInfo(dto.streamUrl, isMine = id in cache.mineIds || cache.readings[id]?.isMine == true)
    }

    override suspend fun react(id: String, reactionCode: String) {
        caller.call { api.reactReading(id, ReactionReq(reactionCode)) }
    }

    /** 낭독 북마크(Should)는 서버가 12/4 범위에서 뺐다. 서버가 열면 그대로 동작한다. */
    override suspend fun setBookmark(id: String, bookmarked: Boolean) {
        caller.call { if (bookmarked) api.bookmarkReading(id) else api.unbookmarkReading(id) }
        cache.readings[id]?.let { cache.readings[id] = it.copy(bookmarked = bookmarked) }
    }

    /** 업로드 주소 받기 → 음성 파일을 S3 에 직접 올리기 → 낭독 제출 */
    override suspend fun upload(passageId: String, file: File, durationSec: Int) {
        val pid = passageId.toLongOrNull() ?: throw TodokException(ErrorCode.CONTENT_UNAVAILABLE)
        caller.call {
            val up = api.readingUploadUrl(ReadingUploadReq(pid, durationSec, CONTENT_TYPE, file.length())).data
            // 개발 서버의 S3 는 가짜 주소(s3-mock.invalid)라 올리지 않고 건너뛴다
            if (!up.uploadUrl.contains("s3-mock.invalid") && ApiSwitch.modeOf(ApiGroup.READING) == ApiMode.REAL) putToS3(up, file)
            val saved = api.submitReading(ReadingSubmitReq(pid, up.audioKey, durationSec)).data
            cache.mineIds += saved.id
            if (ApiSwitch.modeOf(ApiGroup.READING) == ApiMode.MOCK) keepLocalCopy(saved.id, file)
        }
    }

    private suspend fun keepLocalCopy(readingId: String, file: File) = withContext(Dispatchers.IO) {
        runCatching {
            val dir = File(context.filesDir, "mock_audio").apply { mkdirs() }
            val dest = File(dir, "$readingId.m4a")
            file.copyTo(dest, overwrite = true)
            cache.localAudio[readingId] = dest.absolutePath
        }
    }

    private suspend fun putToS3(up: UploadUrlDto, file: File) = withContext(Dispatchers.IO) {
        val builder = Request.Builder().url(up.uploadUrl).put(file.asRequestBody(CONTENT_TYPE.toMediaType()))
        up.headers.forEach { (k, v) -> builder.header(k, v) }
        uploadClient.newCall(builder.build()).execute().use { res ->
            if (!res.isSuccessful) throw TodokException(ErrorCode.SERVER_ERROR, message = "음성 올리기에 실패했어요(${res.code})")
        }
    }

    override suspend fun myReadings(): List<MyReading> {
        val dtos = caller.call { fetchAll { api.myReadings(null, it, PAGE_SIZE).data } }
        cache.mineIds += dtos.map { it.id }
        return dtos.map { it.toMyReading() }
    }

    override suspend fun myReading(id: String): MyReading = caller.call { api.myReading(id).data }.also { cache.mineIds += id }.toMyReading()

    override suspend fun myReadingReactions(id: String): List<ReceivedReaction> {
        val dto = caller.call { api.myReading(id).data }
        val types = reactionTypes()
        return dto.receivedReactions.map { it.toDomain(types) }.sortedByDescending { it.receivedAt }
    }

    override suspend fun withdraw(id: String) { caller.call { api.withdrawReading(id) } }
    override suspend fun republish(id: String) { caller.call { api.republishReading(id) } }
    override suspend fun delete(id: String) { caller.call { api.deleteReading(id) } }

    private fun remember(r: Reading) {
        cache.readings[r.id] = r
        if (r.isMine) cache.mineIds += r.id
    }

    private suspend fun reactionTypes(): Map<String, ReactionType> = reactionCache ?: caller.call {
        api.reactionTypes().data.items.associate { it.code to it.toDomain() }
    }.also { reactionCache = it }

    private companion object { const val CONTENT_TYPE = "audio/mp4" }
}
