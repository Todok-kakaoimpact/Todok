package com.todok.app.domain.model

import java.time.Instant

/** API 명세(OpenAPI v0.2)의 에러 코드. 서버가 모르는 코드를 주면 [SERVER_ERROR] 로 본다. */
enum class ErrorCode {
    AUTH_EXPIRED, CONSENT_REQUIRED, NICKNAME_BANNED, NICKNAME_DUPLICATE,
    UPLOAD_DAILY_LIMIT, RECORDING_TOO_LONG, LETTER_DAILY_LIMIT, REQUEST_COOLDOWN,
    TEXT_BLOCKED, TEXT_TOO_LONG, REQUEST_CLOSED, STAMP_REQUIRED, BOOKMARK_FULL,
    LETTER_EXPIRED, CONTENT_UNAVAILABLE, SANCTIONED, UPDATE_REQUIRED, ALREADY_REPORTED,
    NETWORK, SERVER_ERROR,
    /** 카카오 로그인 창을 사용자가 닫음 / 카카오 로그인 자체가 실패함(앱 안에서만 쓰는 값) */
    LOGIN_CANCELLED, LOGIN_FAILED,
}

/**
 * Repository 가 던지는 오류. UI 문구는 [errorMessage] 한 곳에서 관리한다.
 * [retryAt]: 다시 시도할 수 있는 시각(REQUEST_COOLDOWN · UPLOAD_DAILY_LIMIT · LETTER_DAILY_LIMIT) 또는 제한이 풀리는 시각(SANCTIONED)
 * [details]: 서버가 준 details 를 문자열로 펴 놓은 것(limitSec, oldestBookmark.id 등). 화면에서 필요할 때 꺼내 쓴다.
 */
class TodokException(
    val code: ErrorCode,
    val retryAt: Instant? = null,
    message: String? = null,
    val details: Map<String, String> = emptyMap(),
) : Exception(message ?: code.name)

/** MoSCoW 하단 '화면별 예외 · 에러 · 문구'의 초안 문구. 디자인팀과 다듬을 때 여기만 고치면 된다. */
fun Throwable.errorMessage(): String = when ((this as? TodokException)?.code) {
    ErrorCode.UPLOAD_DAILY_LIMIT -> "오늘은 충분히 읽어주셨어요. 내일 또 만나요"
    ErrorCode.LETTER_DAILY_LIMIT -> "오늘은 충분히 보내주셨어요"
    ErrorCode.REQUEST_COOLDOWN -> "잠시 뒤에 다시 요청할 수 있어요"
    ErrorCode.TEXT_BLOCKED -> "이 내용은 보낼 수 없어요. 이름 · 계좌 · 송금 관련 내용은 적을 수 없어요"
    ErrorCode.TEXT_TOO_LONG -> "글자 수를 줄여주세요"
    ErrorCode.REQUEST_CLOSED -> "마감된 요청이에요"
    ErrorCode.STAMP_REQUIRED -> "우표를 골라 붙여주세요"
    ErrorCode.LETTER_EXPIRED -> "시간이 지나 사라진 편지예요"
    ErrorCode.CONTENT_UNAVAILABLE -> "더 이상 들을 수 없는 목소리예요"
    ErrorCode.SANCTIONED -> "올리기가 잠시 제한돼요"
    ErrorCode.RECORDING_TOO_LONG -> "조금만 더 짧게 읽어볼까요?"
    ErrorCode.AUTH_EXPIRED -> "다시 로그인해 주세요"
    ErrorCode.NETWORK -> "인터넷 연결을 확인해 주세요"
    ErrorCode.LOGIN_CANCELLED -> "카카오 로그인이 취소됐어요"
    ErrorCode.LOGIN_FAILED -> "로그인하지 못했어요. 잠시 후 다시 시도해 주세요"
    ErrorCode.NICKNAME_BANNED -> "사용할 수 없는 닉네임이에요"
    ErrorCode.NICKNAME_DUPLICATE -> "이미 사용 중인 닉네임이에요"
    ErrorCode.CONSENT_REQUIRED -> "필수 약관에 동의해 주세요"
    ErrorCode.ALREADY_REPORTED -> "이미 신고한 내용이에요"
    ErrorCode.UPDATE_REQUIRED -> "앱을 업데이트해 주세요"
    else -> "잠시 문제가 생겼어요. 다시 시도해 주세요"
}
