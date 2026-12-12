package com.todok.app.data.remote

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

/**
 * 서버 응답 DTO (openapi_app_all_v0.2_11-30.yaml 기준). 필드 이름은 계약서와 똑같이 둔다.
 * 서버에 추가를 요청 중인 필드는 모두 기본값을 줘서, 서버가 아직 안 줘도 파싱이 깨지지 않는다.
 */

/** 성공 응답 봉투: { "data": ... } */
@Serializable data class Env<T>(val data: T)

/** 실패 응답 봉투: { "error": { code, message, details } } */
@Serializable data class ErrorEnv(val error: ErrorBody? = null)
@Serializable data class ErrorBody(val code: String? = null, val message: String? = null, val details: JsonObject? = null)

/** 목록 응답: data 안에 items + meta. nextCursor 는 서버마다 숫자/문자열이 달라 JsonElement 로 받는다. */
@Serializable data class ItemsDto<T>(val items: List<T> = emptyList(), val meta: MetaDto? = null)
@Serializable data class MetaDto(val nextCursor: JsonElement? = null)

// ---- 인증 ----
@Serializable data class KakaoLoginReq(val kakaoAccessToken: String)
@Serializable data class RefreshReq(val refreshToken: String)
@Serializable data class TokensDto(val accessToken: String, val refreshToken: String, val tokenType: String? = null)
@Serializable data class AuthResultDto(
    val accessToken: String, val refreshToken: String, val tokenType: String? = null,
    val next: String? = null, val isNew: Boolean = false,
)

// ---- 약관 · 동의 ----
@Serializable data class PolicyDto(
    val type: String, val version: String, val title: String? = null, val content: String = "",
    val isRequired: Boolean = true, val effectiveAt: String? = null,
)
@Serializable data class ConsentItemDto(val type: String, val version: String, val agreed: Boolean)
@Serializable data class ConsentReq(val over14: Boolean, val consents: List<ConsentItemDto>)

// ---- 회원 ----
@Serializable data class NicknameAvailabilityDto(val available: Boolean, val reason: String? = null)
@Serializable data class ProfileReq(val nickname: String? = null, val avatarCode: String? = null)
@Serializable data class MeDto(
    val id: String? = null, val nickname: String? = null, val avatarCode: String? = null,
    val joinedDays: Int = 1, val profileCompleted: Boolean = false, val sanctionedUntil: String? = null,
    val remainingUploads: Int = 5, val remainingLetters: Int = 10, val nextRequestAvailableAt: String? = null,
    /** (서버에 추가 요청 중) 안 읽은 알림이 있는지 */
    val hasUnreadNotifications: Boolean = false,
)
@Serializable data class NotificationSettingsDto(
    val reactionEnabled: Boolean = true, val letterEnabled: Boolean = true, val noticeEnabled: Boolean = true,
)
/** 알림 설정 저장용: 기본값 생략을 피하려고 기본값 없이 세 값을 항상 보낸다 */
@Serializable data class NotificationPatchDto(val reactionEnabled: Boolean, val letterEnabled: Boolean, val noticeEnabled: Boolean)
@Serializable data class PushTokenReq(val token: String, val platform: String = "ANDROID", val deviceId: String)

// ---- 공용 ----
@Serializable data class ReactionTypeDto(val code: String, val label: String, val emoji: String? = null, val sortOrder: Int = 0)
@Serializable data class ReportReasonDto(val code: String, val label: String, val severity: Int = 0)
@Serializable data class ReportReq(val targetType: String, val targetId: String, val reasonCode: String, val detail: String? = null)
@Serializable data class ReportResultDto(val reportId: JsonElement? = null, val hiddenForReporter: Boolean = true)

// ---- 낭독 ----
/** 낭독할 글. title · difficulty · alreadyUploaded · summary 는 서버에 추가를 요청 중이라 없을 수 있다. */
@Serializable data class PassageDto(
    val id: Long, val text: String, val category: String? = null, val mood: String? = null, val source: String = "",
    val charCount: Int = 0, val estimatedSec: Int = 0, val maxRecordSec: Int = 60,
    val title: String? = null, val difficulty: String? = null, val alreadyUploaded: Boolean? = null, val summary: String? = null,
    val coverImageUrl: String? = null,
)
@Serializable data class ReadingCardDto(
    val id: String, val passageId: Long, val passageText: String = "", val source: String = "", val nickname: String = "",
    val avatarCode: String? = null, val durationSec: Int = 0, val createdAt: String? = null, val isMine: Boolean = false,
    val bookmarked: Boolean = false, val myReaction: String? = null,
    /** (서버에 추가 요청 중) */
    val passageTitle: String? = null, val difficulty: String? = null,
)
/** 서버가 응원을 "WARM" 같은 문자열로 주기도 하고 {reaction, receivedAt} 객체로 주기도 해서 둘 다 받는다. */
object ReceivedReactionSerializer : kotlinx.serialization.json.JsonTransformingSerializer<ReceivedReactionDto>(ReceivedReactionDto.serializer()) {
    override fun transformDeserialize(element: kotlinx.serialization.json.JsonElement): kotlinx.serialization.json.JsonElement =
        if (element is kotlinx.serialization.json.JsonPrimitive) kotlinx.serialization.json.buildJsonObject { put("reaction", kotlinx.serialization.json.JsonPrimitive(element.content)) } else element
}
@Serializable data class ReceivedReactionDto(val reaction: String, val receivedAt: String? = null)
@Serializable data class MyReadingDto(
    val id: String, val passageId: Long, val passageText: String = "", val status: String, val durationSec: Int = 0,
    val rejectReasonCode: String? = null, val createdAt: String? = null, val publishedAt: String? = null,
    /** (서버에 추가 요청 중) */
    val passageTitle: String? = null, val receivedReactions: List<@Serializable(with = ReceivedReactionSerializer::class) ReceivedReactionDto> = emptyList(),
)
@Serializable data class ReadingUploadReq(val passageId: Long, val durationSec: Int, val contentType: String = "audio/mp4", val fileSize: Long? = null)
@Serializable data class UploadUrlDto(val uploadUrl: String, val audioKey: String, val method: String = "PUT", val headers: Map<String, String> = emptyMap(), val expiresAt: String? = null)
@Serializable data class ReadingSubmitReq(val passageId: Long, val audioKey: String, val durationSec: Int)
@Serializable data class ReactionReq(val reactionType: String)
@Serializable data class StreamUrlDto(val streamUrl: String, val expiresAt: String? = null)

// ---- 편지 ----
@Serializable data class ExampleChipDto(val id: String? = null, val text: String)
@Serializable data class LetterRequestTextReq(val title: String, val content: String)
@Serializable data class TextCheckDto(val blocked: Boolean = false, val reasonType: String? = null)

/** 읽어줄 요청 카드. replyCount · publishedAt · requesterNickname 은 서버에 추가를 요청 중이다. */
@Serializable data class OpenRequestDto(
    val id: String, val title: String, val content: String, val expiresAt: String? = null, val closingSoon: Boolean = false,
    val replyCount: Int = 0, val publishedAt: String? = null, val requesterNickname: String? = null,
)
@Serializable data class OpenRequestListDto(val closingSoon: List<OpenRequestDto> = emptyList(), val items: List<OpenRequestDto> = emptyList(), val meta: MetaDto? = null)

@Serializable data class MyRequestDto(
    val id: String, val title: String, val content: String = "", val status: String, val publishedAt: String? = null,
    val expiresAt: String? = null, val rejectReason: String? = null, val createdAt: String? = null,
    /** (서버에 추가 요청 중) */
    val replyCount: Int = 0, val completedAt: String? = null, val completionAcknowledged: Boolean = false,
)
@Serializable data class StampDto(val id: String, val name: String = "", val imageUrl: String? = null, val sortOrder: Int = 0)
@Serializable data class LetterUploadReq(val requestId: String, val durationSec: Int, val contentType: String = "audio/mp4", val fileSize: Long? = null)
@Serializable data class LetterCreateReq(val requestId: String, val audioKey: String, val stampId: String, val durationSec: Int)

@Serializable data class SentLetterDto(
    val id: String, val requestTitle: String = "", val status: String, val stampImageUrl: String? = null, val stampId: String? = null,
    val reaction: String? = null, val submittedAt: String? = null, val deliveredAt: String? = null,
    /** (서버에 추가 요청 중) */
    val bookmarked: Boolean = false, val reactedAt: String? = null, val rejectReasonCode: String? = null,
)
@Serializable data class MailboxItemDto(
    val id: String, val requestTitle: String = "", val stampImageUrl: String? = null, val stampId: String? = null, val isRead: Boolean = false,
    val receivedAt: String? = null, val expiresAt: String? = null, val bookmarked: Boolean = false, val reaction: String? = null,
    /** (서버에 추가 요청 중) */
    val senderNickname: String? = null, val openedAt: String? = null,
)
@Serializable data class MailboxDto(val unreadCount: Int = 0, val items: List<MailboxItemDto> = emptyList(), val meta: MetaDto? = null)
@Serializable data class LetterOpenDto(
    val streamUrl: String, val streamUrlExpiresAt: String? = null, val openedAt: String? = null, val mailboxExpiresAt: String? = null,
    /** (서버에 추가 요청 중) */
    val requestTitle: String? = null, val requestContent: String? = null, val senderNickname: String? = null,
)
@Serializable data class BookmarkItemDto(
    val id: String, val direction: String, val requestTitle: String = "", val stampImageUrl: String? = null, val stampId: String? = null, val bookmarkedAt: String? = null,
    /** (서버에 추가 요청 중) */
    val disappearsOnRemove: Boolean = false, val receivedAt: String? = null,
)
@Serializable data class BookmarkReq(val replaceOldest: Boolean = false)

// ---- 알림 목록 (서버에 추가 요청 중인 API) ----
@Serializable data class NotificationDto(
    val id: String, val type: String, val title: String = "", val message: String = "",
    val createdAt: String? = null, val read: Boolean = false, val targetId: String? = null,
)
