package com.todok.app.domain.model

import java.time.Instant

/**
 * 도메인 모델. 백엔드 API 명세(요청/응답 필드)가 확정되면 data/remote 의 DTO 를 만들고
 * 이 모델로 변환(mapper)한다. UI 는 이 모델만 안다.
 * 평가 없는 구조(C-09): 재생 수·반응 수·편지 수 같은 비교용 숫자는 모델에 두지 않는다.
 */

/** 콘텐츠 상태 값 (API 명세 2-4) */
enum class ContentStatus(val label: String) {
    REVIEWING("확인 중"),
    PUBLISHED("공개 중"),
    REJECTED("반려"),
    WITHDRAWN("내림"),
    EXPIRED("끝남"),

    /** 편지 요청이 정원(3명)만큼 답장을 받아 끝난 상태. 24시간 마감은 멈춘다. */
    COMPLETED("답장 완료"),
}

enum class PassageCategory(val label: String) {
    QUOTE("명언"),
    POEM("시"),
    STORY("소설 한 구절"),
}

enum class Difficulty(val label: String) {
    EASY("쉬움 🌱"),
    NORMAL("보통 🌿"),
    HARD("어려움 🌳"),
}

/** 낭독할 글 (안심 문장) */
data class Passage(
    val id: String,
    val title: String,
    val body: String,
    val category: PassageCategory,
    val difficulty: Difficulty,
    val source: String,
    val estimatedSec: Int,
    val limitSec: Int,
    val alreadyUploaded: Boolean = false,
    /** 목록 카드 표지(드로어블 리소스). 없으면 글자만 보여 준다. */
    val coverRes: Int? = null,
    /** 서버가 준 표지 그림 주소(coverImageUrl). 있으면 coverRes 보다 우선한다. */
    val coverUrl: String? = null,
    /** 표지 세로 맞춤: -1(위) ~ 1(아래). 표지 비율이 카드와 다를 때 보여 줄 부분. */
    val coverBias: Float = 0f,
    /** 목록 카드의 한 줄 미리보기. 없으면 본문 첫 줄. */
    val summary: String? = null,
)

/** 청취 리스트에 나오는 공개된 낭독 */
data class Reading(
    val id: String,
    val passageId: String,
    val passageTitle: String,
    val passageBody: String,
    val passageSource: String,
    val readerNickname: String,
    val readerIconId: Int,
    val durationSec: Int,
    val isMine: Boolean = false,
    val bookmarked: Boolean = false,
    /** 글의 난이도(목록에서 짧게/보통/길게 태그로 표시). 서버가 글 정보에서 채워 준다. */
    val difficulty: Difficulty = Difficulty.NORMAL,
)

data class StreamInfo(val url: String, val isMine: Boolean)

/** 마이페이지 > 내 낭독 */
data class MyReading(
    val id: String,
    val passageTitle: String,
    val status: ContentStatus,
    val durationSec: Int,
    val uploadedAt: Instant,
    val rejectNote: String? = null,
    /** 내가 읽은 글 본문(내 낭독 상세에 보여 준다) */
    val body: String = "",
)

data class ReactionType(val code: String, val emoji: String, val label: String)

/** 내 낭독 / 보낸 편지에 도착한 응원 (개수 합계 없이 한 건씩) */
data class ReceivedReaction(val type: ReactionType, val receivedAt: Instant)

/** 편지 요청 (듣고 싶은 말) */
data class LetterRequest(
    val id: String,
    val title: String,
    val body: String,
    val postedAt: Instant,
    val closesAt: Instant,
    val estimatedSec: Int = 30,
    /** 지금까지 받은 음성 편지 답장 수. 정원(ServiceConfig.REQUEST_REPLY_MAX)이 차면 요청함에서 내려간다. */
    val replyCount: Int = 0,
    /** 요청한 사람의 별명 ("춘식 님의 요청") */
    val requesterNickname: String = "춘식",
)

/** 편지 읽어주기 목록: 마감 임박 묶음 + 오래된 순 묶음 (L-03) */
data class LetterRequestList(
    val urgent: List<LetterRequest>,
    val items: List<LetterRequest>,
)

data class MyLetterRequest(
    val id: String,
    val title: String,
    val status: ContentStatus,
    val closesAt: Instant? = null,
    /** 요청을 올린 시각(편지함 위쪽 "답변을 기다리는 중이에요" 카드에 표시) */
    val postedAt: Instant? = null,
    /** 받은 답장 수 (정원 ServiceConfig.REQUEST_REPLY_MAX = 3) */
    val replyCount: Int = 0,
    /** 정원이 차서 끝난 시각. 끝나면 closesAt(24시간 마감)은 null 로 멈춘다. */
    val completedAt: Instant? = null,
    /** 완료 안내 팝업을 이미 보여 줬는지(완료된 요청에만 의미 있음) */
    val completionAcknowledged: Boolean = false,
    /** 요청한 문구(내 요청에서 카드를 누르면 보여 준다) */
    val body: String = "",
)

data class Stamp(val id: String, val name: String, val imageUrl: String? = null, val colorHex: Long = 0xFFFFB48A)

data class MailLetter(
    val id: String,
    val title: String,
    val stampId: String,
    val opened: Boolean,
    /** 처음 연 뒤 24시간. 북마크한 편지는 null */
    val expiresAt: Instant?,
    val bookmarked: Boolean,
    /** 편지가 도착한 시각(목록에 "24분 전"으로 표시) */
    val receivedAt: Instant = Instant.now(),
    /** 답장을 보낸 사람의 별명 ("춘식 님의 답변") */
    val senderNickname: String = "춘식",
    /** 처음 연 시각. 북마크하면 [expiresAt] 이 비므로 24시간이 지났는지 알려면 이 값이 필요하다. */
    val openedAt: Instant? = null,
)

/**
 * 열어 본 지 24시간이 지났는지(= 북마크로만 남아 있는 상태). 이때 북마크를 해제하면 편지가 바로 사라진다.
 * 열람 시각을 알 수 없으면 지난 것으로 본다.
 */
fun MailLetter.pastKeepWindow(now: Instant = Instant.now()): Boolean {
    val keep = java.time.Duration.ofHours(ServiceConfig.LETTER_KEEP_HOURS)
    val opened = openedAt ?: expiresAt?.minus(keep) ?: return true
    return !opened.plus(keep).isAfter(now)
}

data class Mailbox(val unreadCount: Int, val letters: List<MailLetter>)

data class LetterOpenResult(val streamUrl: String, val letter: MailLetter, val body: String)

data class SentLetter(
    val id: String,
    val title: String,
    val status: ContentStatus,
    val reactions: List<ReceivedReaction>,
    val bookmarked: Boolean = false,
    /** 편지를 보낸 시각(목록에 "11/12 보냄") */
    val sentAt: Instant = Instant.now(),
)

/** 북마크 모음 (받은 + 보낸, 최대 30개) */
data class BookmarkedLetter(
    val id: String,
    val title: String,
    val stampId: String,
    val owner: BookmarkOwner,
    val savedAt: Instant,
    /** 편지를 받은(나의 목소리는 보낸) 날짜. 북마크 목록은 이 날짜가 오래된 순으로 위에서부터 보인다. */
    val date: Instant = savedAt,
    /**
     * 북마크를 해제하면 이 편지가 바로 사라지는지(안내 팝업을 띄울지 판단). 서버가 내려준다.
     * 받은 편지는 열어 본 지 24시간이 지난 경우, 보낸 편지는 보낸 편지 목록(최근 30개)에서 이미 밀려난 경우 true.
     */
    val disappearsOnRemove: Boolean = false,
)

enum class BookmarkOwner { MINE, OTHERS }

data class ReportReason(val code: String, val label: String)

enum class ReportTarget { READING, LETTER, REQUEST }

/** 오늘 남은 횟수 등 (GET /users/me) */
data class Quota(
    val uploadLeft: Int,
    val letterLeft: Int,
    val nextRequestAt: Instant?,
)

data class UserProfile(
    val nickname: String,
    val iconId: Int,
    val joinedAt: Instant,
    val sanctionedUntil: Instant?,
    val quota: Quota,
    val notificationsEnabled: Boolean,
)

/** 제한 수치. 최종값은 운영자 웹 설정(AD-40)에서 내려오는 것이 원칙이라 앱에서는 기본값으로만 쓴다. */
object ServiceConfig {
    const val CANDIDATE_MAX = 3
    /** 열어 본 받은 편지가 남는 시간(북마크 제외) */
    const val LETTER_KEEP_HOURS = 24L
    /** 북마크: 받은 편지 + 내가 보낸 편지를 합쳐 최대 30개 (기획문서). 북마크 화면 위쪽 "12 / 30" */
    const val BOOKMARK_MAX = 30
    /**
     * 보낸 편지 보관 상한: 최근 30개만 보관하고 넘치면 오래된 것부터 삭제(2026-12-02 결정). 북마크한 보낸 편지는 북마크로 남는다.
     * 보낸 편지 화면 위쪽 "12 / 30". TODO(기획문서): 보낸 편지 보관 정책이 문서에 없어서 반영 필요(30은 피그마 표기 기준, 팀 확정 필요).
     * 내 요청은 글이라 상한 없이 모두 보관한다.
     */
    const val SENT_MAX = 30
    const val UNREAD_LETTER_MAX = 5
    const val REQUEST_TITLE_MAX = 10
    const val REQUEST_BODY_MAX = 100
    const val LETTER_LIMIT_SEC = 30
    const val DEFAULT_DAILY_UPLOAD = 5
    const val DEFAULT_DAILY_LETTER = 10 // 기획(MoSCoW L-04 · API 명세): 하루 10통. 서버가 7로 바꾼 값은 팀 확정 전
    const val CANDIDATE_KEEP_HOURS = 24L

    /** 편지 요청 하나가 받을 수 있는 음성 편지 답장 수(최대 3명) */
    const val REQUEST_REPLY_MAX = 3
}

/** 알림 종류(서버 12/5 확정 14종 중 목록에 남는 13종). 눌렀을 때 가는 화면이 종류마다 다르다. */
enum class NotificationType {
    /** 내 요청에 답장(음성 편지)이 왔다 → 받은 편지 */
    REPLY_ARRIVED,
    /** 내 요청이 답장 3명을 모두 받아 완료됐다 → 내 요청 */
    REQUEST_COMPLETED,
    /** 내 요청이 올라갔다 → 내 요청 */
    REQUEST_PUBLISHED,
    /** 내 요청 문구가 반려됐다 → 내 요청 */
    REQUEST_REJECTED,
    /** 내 요청의 24시간 기한이 곧 끝난다 → 내 요청 */
    REQUEST_EXPIRING,
    /** 내가 보낸 편지가 전달됐다 → 보낸 편지 */
    LETTER_DELIVERED,
    /** 내가 보낸 편지가 반려됐다 → 보낸 편지 */
    LETTER_REJECTED,
    /** 안 읽은 편지가 5개다(서버는 푸시로만 보낸다) → 편지함 */
    MAILBOX_FULL_WARNING,
    /** 낭독 검수가 끝나 공개됐다 → 내 낭독 */
    READING_PUBLISHED,
    /** 낭독이 공개되지 못했다 → 내 낭독 */
    READING_REJECTED,
    /** 내 낭독에 누군가 응원을 보냈다 → 내 낭독 */
    READING_REACTED,
    /** 내가 보낸 편지에 응원이 도착했다 → 보낸 편지 */
    LETTER_REACTED,
    /** 올리기 제한 시작 · 해제 안내 → 이동 없음 */
    SANCTION,
    /** 운영자 공지 → 이동 없음 */
    NOTICE,
}

/** 알림 한 건. 제목 · 문구는 서버가 내려준다. [targetId] 는 눌렀을 때 열 편지 · 요청 · 낭독의 id. */
data class AppNotification(
    val id: String,
    val type: NotificationType,
    val title: String,
    val message: String,
    val createdAt: Instant,
    val read: Boolean,
    val targetId: String? = null,
)
