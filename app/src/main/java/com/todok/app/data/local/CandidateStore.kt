package com.todok.app.data.local

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/** 폰 안에만 있는 녹음 후보 (H-07). 서버 API 없음. */
@Serializable
data class RecordingCandidate(
    val id: String,
    val passageId: String,
    val path: String,
    val durationSec: Int,
    val starred: Boolean,
    val createdAt: Long,
)

enum class RecordCheck { OK, NEEDS_REPLACE, ALL_STARRED }

/**
 * 녹음 후보 관리: 글마다 최근 3개 자동 보관, 별표 고정, 4번째 녹음 시 별표 없는 가장 오래된 것이 교체,
 * 24시간 지난 후보 자동 삭제, 업로드 후 나머지 자동 정리. 남은 횟수는 표시하지 않는다.
 * 메타데이터는 앱 전용 저장소의 JSON 파일에 둔다 (파일 자체도 filesDir/recordings).
 */
@Singleton
class CandidateStore @Inject constructor(
    @ApplicationContext private val context: Context,
    private val json: Json,
) {
    private val metaFile get() = File(context.filesDir, "recordings/candidates.json")
    private val _all = MutableStateFlow(load())
    val all: StateFlow<List<RecordingCandidate>> = _all.asStateFlow()

    init { purgeExpired() }

    fun forPassage(passageId: String): List<RecordingCandidate> =
        _all.value.filter { it.passageId == passageId }.sortedByDescending { it.createdAt }

    fun check(passageId: String, max: Int): RecordCheck {
        val list = forPassage(passageId)
        return when {
            list.size < max -> RecordCheck.OK
            list.all { it.starred } -> RecordCheck.ALL_STARRED
            else -> RecordCheck.NEEDS_REPLACE
        }
    }

    /** 별표 없는 가장 오래된 후보를 지운다 (4번째 녹음 팝업에서 확인한 뒤 호출) */
    fun removeOldestUnstarred(passageId: String) {
        forPassage(passageId).filter { !it.starred }.minByOrNull { it.createdAt }?.let { remove(it.id) }
    }

    fun add(passageId: String, file: File, durationSec: Int): RecordingCandidate {
        val c = RecordingCandidate(file.nameWithoutExtension, passageId, file.absolutePath, durationSec, false, System.currentTimeMillis())
        update { it + c }
        return c
    }

    fun toggleStar(id: String) = update { list -> list.map { if (it.id == id) it.copy(starred = !it.starred) else it } }

    fun remove(id: String) {
        _all.value.firstOrNull { it.id == id }?.let { File(it.path).delete() }
        update { list -> list.filterNot { it.id == id } }
    }

    /** 업로드 후 그 글의 후보를 모두 정리 */
    fun clearPassage(passageId: String) {
        forPassage(passageId).forEach { remove(it.id) }
    }

    fun purgeExpired(keepHours: Long = 24) {
        val limit = System.currentTimeMillis() - keepHours * 3_600_000
        // 별표로 고정한 후보도 24시간 뒤에는 삭제(API 명세 2-2: 1일 뒤 자동 삭제)
        _all.value.filter { it.createdAt < limit }.forEach { remove(it.id) }
    }

    private fun update(block: (List<RecordingCandidate>) -> List<RecordingCandidate>) {
        _all.update(block)
        save()
    }

    private fun load(): List<RecordingCandidate> = runCatching {
        if (metaFile.exists()) json.decodeFromString<List<RecordingCandidate>>(metaFile.readText()) else emptyList()
    }.getOrDefault(emptyList()).filter { File(it.path).exists() }

    private fun save() {
        runCatching {
            metaFile.parentFile?.mkdirs()
            metaFile.writeText(json.encodeToString(_all.value))
        }
    }
}
