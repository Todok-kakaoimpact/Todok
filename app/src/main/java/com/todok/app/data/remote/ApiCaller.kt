package com.todok.app.data.remote

import com.todok.app.domain.model.ErrorCode
import com.todok.app.domain.model.TodokException
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import retrofit2.HttpException
import java.io.IOException
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 서버 호출을 감싸서 실패를 모두 [TodokException] 으로 바꿔 준다.
 *  - 서버 에러 응답 { "error": { code, message, details } } → 같은 이름의 [ErrorCode] (모르는 코드는 SERVER_ERROR)
 *  - 인터넷 문제 → NETWORK, 응답 형식이 계약서와 다름 → SERVER_ERROR(메시지에 이유)
 */
@Singleton
class ApiCaller @Inject constructor(private val json: Json) {

    suspend fun <T> call(block: suspend () -> T): T = try {
        block()
    } catch (e: HttpException) {
        throw map(e)
    } catch (e: IOException) {
        throw TodokException(ErrorCode.NETWORK)
    } catch (e: SerializationException) {
        throw TodokException(ErrorCode.SERVER_ERROR, message = "응답 형식이 계약서와 달라요: ${e.message}")
    }

    private fun map(e: HttpException): TodokException {
        val raw = runCatching { e.response()?.errorBody()?.string() }.getOrNull()
        val err = raw?.let { runCatching { json.decodeFromString<ErrorEnv>(it).error }.getOrNull() }
        val code = err?.code?.let { c -> ErrorCode.entries.firstOrNull { it.name == c } }
            ?: if (e.code() == 401) ErrorCode.AUTH_EXPIRED else ErrorCode.SERVER_ERROR
        val details = err?.details?.flatten().orEmpty()
        // 다시 시도할 수 있는 시각(retryAt) 또는 제한이 풀리는 시각(releaseAt)
        val retryAt = (details["retryAt"] ?: details["releaseAt"])?.let { runCatching { Instant.parse(it) }.getOrNull() }
        return TodokException(code, retryAt, err?.message, details)
    }
}

/** details 를 문자열 맵으로 편다. 중첩은 "a.b" 로 이름을 잇는다 (예: oldestBookmark.id). */
internal fun JsonObject.flatten(prefix: String = ""): Map<String, String> {
    val out = linkedMapOf<String, String>()
    for ((k, v) in this) {
        val key = if (prefix.isEmpty()) k else "$prefix.$k"
        when (v) {
            is JsonPrimitive -> out[key] = v.content
            is JsonObject -> out.putAll(v.flatten(key))
            else -> {}
        }
    }
    return out
}
