package com.todok.app.data.remote

/**
 * 서버 연동 범위 설정.
 * 앱은 항상 같은 길(Retrofit → JSON → DTO → 도메인 모델)로 서버를 부른다. 이때 요청을 진짜 서버로 보낼지(REAL),
 * 앱 안의 가짜 서버([MockInterceptor])가 계약서(OpenAPI v0.2)와 같은 형식의 JSON 으로 대신 답할지(MOCK)를 묶음별로 고른다.
 * 서버가 해당 API 를 열면 아래 표에서 묶음 하나씩 [ApiMode.REAL] 로 바꾸면 된다. 형식이 다르면 DTO 변환에서 바로 드러난다.
 */
enum class ApiGroup { AUTH, USER, COMMON, PASSAGE, READING, LETTER, NOTIFICATION }

enum class ApiMode { REAL, MOCK }

object ApiSwitch {
    /** 개발 서버 URL 이 정해지고 API 가 올라오면 묶음별로 REAL 로 바꾼다. */
    private val modes: Map<ApiGroup, ApiMode> = mapOf(
        ApiGroup.AUTH to ApiMode.REAL,    // /auth/*
        ApiGroup.USER to ApiMode.REAL,    // /policies, /users/me/*, /nicknames
        ApiGroup.COMMON to ApiMode.REAL,  // /reaction-types, /report-reasons, /reports
        ApiGroup.PASSAGE to ApiMode.REAL, // /meta/filters, /passages
        ApiGroup.READING to ApiMode.REAL, // /readings/*, /passages/{id}/readings, /users/me/readings/*
        ApiGroup.NOTIFICATION to ApiMode.REAL, // /users/me/notifications*
        ApiGroup.LETTER to ApiMode.REAL,  // /letter-requests*, /stamps, /letters*, /mailbox, /users/me/(letter-requests|sent-letters|bookmarks)
    )

    private val USER_PATHS = setOf(
        "users/me", "users/me/profile", "users/me/consents", "users/me/notification-settings", "users/me/push-token",
    )

    fun modeOf(group: ApiGroup): ApiMode = modes[group] ?: ApiMode.MOCK

    /** 요청 경로(/api/v1/ 뒤)가 어느 묶음인지. 아직 연동하지 않는 경로는 null (그대로 서버로 보낸다). */
    fun groupOf(path: String): ApiGroup? = when {
        path.startsWith("auth/") -> ApiGroup.AUTH
        path == "users/me/notifications" || path.startsWith("users/me/notifications/") -> ApiGroup.NOTIFICATION
        path.startsWith("letter-requests") || path.startsWith("letters/") || path == "letters" || path == "stamps" || path == "mailbox" ||
            path.startsWith("users/me/letter-requests") || path.startsWith("users/me/sent-letters") || path == "users/me/bookmarks" -> ApiGroup.LETTER
        path.startsWith("users/me/readings") || path.startsWith("readings/") || path == "readings" || (path.startsWith("passages/") && path.endsWith("/readings")) -> ApiGroup.READING
        path == "passages" || path == "meta/filters" -> ApiGroup.PASSAGE
        path.startsWith("policies/") || path.startsWith("nicknames/") || path in USER_PATHS -> ApiGroup.USER
        path == "reaction-types" || path == "report-reasons" || path == "reports" -> ApiGroup.COMMON
        else -> null
    }
}
