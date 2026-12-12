package com.todok.app.data.remote

import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 앱 안의 가짜 서버. [ApiSwitch] 에서 MOCK 으로 정한 묶음의 요청을 인터넷으로 보내지 않고,
 * 계약서(OpenAPI v0.2)와 같은 JSON 형식으로 [ContractMock] 이 대신 답한다.
 * 그래서 진짜 서버로 바꿔도 앱의 Retrofit · DTO · 변환 코드는 그대로이고, 형식이 다르면 파싱 단계에서 바로 드러난다.
 */
@Singleton
class MockInterceptor @Inject constructor(private val mock: ContractMock, private val readingMock: ReadingMock, private val letterMock: LetterMock, private val notificationMock: NotificationMock) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val req = chain.request()
        val path = req.url.encodedPath.substringAfter("/api/v1/", "")
        val group = ApiSwitch.groupOf(path)
        if (group == null || ApiSwitch.modeOf(group) != ApiMode.MOCK) return chain.proceed(req)

        val body = req.body?.let { Buffer().also { b -> it.writeTo(b) }.readUtf8() }.orEmpty()
        Thread.sleep(120) // 서버 응답 시간처럼 보이게
        val auth = req.header("Authorization")
        val reply = when (group) {
            ApiGroup.PASSAGE, ApiGroup.READING -> readingMock.handle(req.method, path, req.url, auth, body)
            ApiGroup.LETTER -> letterMock.handle(req.method, path, req.url, auth, body)
            ApiGroup.NOTIFICATION -> notificationMock.handle(req.method, path, req.url, auth, body)
            else -> mock.handle(req.method, path, req.url, auth, body)
        }
        return Response.Builder()
            .request(req).protocol(Protocol.HTTP_1_1).code(reply.code).message("mock")
            .body(reply.json.toResponseBody("application/json".toMediaType()))
            .build()
    }
}
