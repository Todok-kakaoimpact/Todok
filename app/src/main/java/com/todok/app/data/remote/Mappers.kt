package com.todok.app.data.remote

import com.todok.app.R
import com.todok.app.core.designsystem.ProfileIcons
import com.todok.app.domain.model.BookmarkOwner
import com.todok.app.domain.model.BookmarkedLetter
import com.todok.app.domain.model.ContentStatus
import com.todok.app.domain.model.LetterRequest
import com.todok.app.domain.model.MailLetter
import com.todok.app.domain.model.AppNotification
import com.todok.app.domain.model.MyLetterRequest
import com.todok.app.domain.model.NotificationType
import com.todok.app.domain.model.SentLetter
import com.todok.app.domain.model.Stamp
import com.todok.app.domain.model.Difficulty
import com.todok.app.domain.model.MyReading
import com.todok.app.domain.model.Passage
import com.todok.app.domain.model.PassageCategory
import com.todok.app.domain.model.Reading
import com.todok.app.domain.model.ReceivedReaction
import com.todok.app.domain.repository.NextStep
import com.todok.app.domain.repository.Policy
import com.todok.app.domain.repository.PolicyType
import com.todok.app.domain.model.Quota
import com.todok.app.domain.model.ReactionType
import com.todok.app.domain.model.ReportReason
import com.todok.app.domain.model.UserProfile
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** 서버 DTO → 앱 도메인 모델 변환. UI 는 도메인 모델만 안다. */

/** 서버의 프로필 아이콘 코드. 앱의 아이콘 번호(0~4, ProfileIcons.Colors 순서)와 짝이다. */
internal val AvatarCodes = listOf("CREAM", "CORAL", "YELLOW", "GREEN", "GRAY")

internal fun avatarToIconId(code: String?): Int = AvatarCodes.indexOf(code).takeIf { it >= 0 } ?: ProfileIcons.DEFAULT_ID
internal fun iconIdToAvatar(iconId: Int): String = AvatarCodes.getOrElse(iconId) { AvatarCodes[ProfileIcons.DEFAULT_ID] }

private val Seoul = ZoneId.of("Asia/Seoul")

internal fun MeDto.toProfile(notificationsEnabled: Boolean): UserProfile = UserProfile(
    nickname = nickname.orEmpty(),
    iconId = avatarToIconId(avatarCode),
    // 서버는 "함께한 n일째"만 준다. 앱은 가입일로 일수를 계산하므로 n일째가 되는 날짜로 되돌려 놓는다.
    joinedAt = LocalDate.now(Seoul).minusDays((joinedDays - 1).coerceAtLeast(0).toLong()).atStartOfDay(Seoul).toInstant(),
    sanctionedUntil = sanctionedUntil?.let(::parseInstant),
    quota = Quota(uploadLeft = remainingUploads, letterLeft = remainingLetters, nextRequestAt = nextRequestAvailableAt?.let(::parseInstant)),
    notificationsEnabled = notificationsEnabled,
)

internal fun NotificationSettingsDto.anyEnabled(): Boolean = reactionEnabled || letterEnabled || noticeEnabled

internal fun String?.toNextStep(): NextStep = NextStep.entries.firstOrNull { it.name == this } ?: NextStep.CONSENT

internal fun PolicyDto.toPolicy(type: PolicyType): Policy = Policy(
    type = type,
    version = version,
    effectiveDate = effectiveAt?.let { runCatching { Instant.parse(it).atZone(Seoul).format(DateTimeFormatter.ofPattern("yyyy.MM.dd")) }.getOrNull() }.orEmpty(),
    sections = parseSections(content),
)

/**
 * 서버의 약관 본문은 문자열 하나다. "1. 제목" 또는 "제1조 제목" 줄을 항목 제목으로 보고 그 아래를 본문으로 나눈다.
 * 제목 줄이 없으면 본문 전체를 한 항목으로 본다.
 */
internal fun parseSections(content: String): List<Pair<String, String>> {
    val heading = Regex("""^\s*(#{1,6}\s*)?(\d+[.)]|제\s*\d+\s*조)\s*\S.*""") // 서버 본문은 "## 제1조 (...)" 처럼 마크다운 제목일 수 있다
    val out = mutableListOf<Pair<String, String>>()
    var title = ""
    val body = StringBuilder()
    fun flush() {
        if (title.isNotEmpty() || body.isNotBlank()) out += title to body.toString().trim()
        body.clear()
    }
    for (line in content.lines()) {
        if (line.length <= 40 && heading.matches(line)) { flush(); title = line.trim().trimStart('#').trim().replace("**", "") } else body.appendLine(line)
    }
    flush()
    return out
}

/**
 * 디자인이 정한 응원 문구 4가지(서버 문구와 달라도 화면에는 이 문구를 쓴다). 코드가 여기에 없으면 서버 문구를 그대로 쓴다.
 * TODO(백엔드): 서버의 SLOW 문구가 '천천히 읽어주셔서 좋아요'라 디자인과 다름. 서버가 '위로가 됐어요'로 고치도록(알림 문구 포함) 추후 안내할 것.
 */
private val ReactionLabels = mapOf(
    "WARM" to "목소리가 따뜻해요",
    "STRENGTH" to "덕분에 힘이 났어요", "CHEER" to "덕분에 힘이 났어요",
    "SLOW" to "위로가 됐어요", "COMFORT" to "위로가 됐어요",
    "REPLAY" to "또 듣고 싶어요",
)

internal fun ReactionTypeDto.toDomain(): ReactionType = ReactionType(code = code, emoji = emoji.orEmpty(), label = ReactionLabels[code] ?: label)
internal fun ReportReasonDto.toDomain(): ReportReason = ReportReason(code = code, label = label)

internal fun parseInstant(s: String): Instant? = runCatching { Instant.parse(s) }.getOrNull()

// ---- 글 · 낭독 ----

/** 글 분류 코드. 서버가 QUOTE / POEM / STORY 로 맞출 때까지 모르는 코드는 명언으로 본다. */
internal fun String?.toPassageCategory(): PassageCategory = PassageCategory.entries.firstOrNull { it.name == this } ?: PassageCategory.QUOTE

/**
 * 난이도. 서버가 difficulty 를 주면 그대로 쓴다.
 * 임시: 아직 없으면 글자 수로 어림한다(40자 이하 쉬움, 100자 이하 보통, 그보다 길면 어려움).
 */
internal fun difficultyOf(code: String?, text: String): Difficulty =
    Difficulty.entries.firstOrNull { it.name == code } ?: when {
        text.length <= 40 -> Difficulty.EASY
        text.length <= 100 -> Difficulty.NORMAL
        else -> Difficulty.HARD
    }

/** 임시: 서버가 글 제목을 주기 전까지 본문 첫 줄을 제목으로 쓴다. */
internal fun titleOf(title: String?, text: String): String =
    title?.takeIf { it.isNotBlank() } ?: text.lineSequence().firstOrNull { it.isNotBlank() }.orEmpty().trim().let { if (it.length > 16) it.take(16) + "…" else it }

/** 목록 카드 표지. 서버가 표지를 주기 전까지 앱에 들어 있는 그림을 글 제목으로 찾아 쓴다. */
private fun coverOf(title: String): Pair<Int?, Float> = when {
    "서시" in title -> R.drawable.cover_seosi to -0.314f
    "풀꽃" in title -> R.drawable.cover_pulkkot to 0f
    "어린왕자" in title -> R.drawable.cover_prince to 0f
    "데미안" in title -> R.drawable.cover_demian to 0f
    else -> null to 0f
}

internal fun PassageDto.toPassage(uploaded: Boolean): Passage {
    val t = titleOf(title, text)
    val (cover, bias) = coverOf(t)
    return Passage(
        id = id.toString(), title = t, body = text, category = category.toPassageCategory(),
        difficulty = difficultyOf(difficulty, text), source = source, estimatedSec = estimatedSec, limitSec = maxRecordSec,
        alreadyUploaded = uploaded, coverRes = cover, coverUrl = coverImageUrl?.takeIf { it.isNotBlank() }, coverBias = bias, summary = summary,
    )
}

internal fun ReadingCardDto.toReading(): Reading = Reading(
    id = id, passageId = passageId.toString(), passageTitle = titleOf(passageTitle, passageText), passageBody = passageText,
    passageSource = source, readerNickname = nickname, readerIconId = avatarToIconId(avatarCode), durationSec = durationSec,
    isMine = isMine, bookmarked = bookmarked, difficulty = difficultyOf(difficulty, passageText),
)

internal fun String.toContentStatus(): ContentStatus = ContentStatus.entries.firstOrNull { it.name == this } ?: ContentStatus.REVIEWING

internal fun MyReadingDto.toMyReading(): MyReading = MyReading(
    id = id, passageTitle = titleOf(passageTitle, passageText), status = status.toContentStatus(), durationSec = durationSec,
    uploadedAt = createdAt?.let(::parseInstant) ?: Instant.now(),
    rejectNote = null, // TODO: 서버가 반려 사유 코드 · 문구 목록을 주면 코드별 문구로 바꾼다
    body = passageText,
)

internal fun ReceivedReactionDto.toDomain(types: Map<String, ReactionType>): ReceivedReaction = ReceivedReaction(
    type = types[reaction] ?: ReactionType(code = reaction, emoji = "🙂", label = reaction),
    receivedAt = receivedAt?.let(::parseInstant) ?: Instant.now(),
)

// ---- 편지 ----

/** 서버가 닉네임을 아직 안 주면 쓰는 임시 이름 */
private const val UNKNOWN_NICKNAME = "누군가"

internal fun OpenRequestDto.toRequest(): LetterRequest = LetterRequest(
    id = id, title = title, body = content,
    postedAt = publishedAt?.let(::parseInstant) ?: Instant.now(),
    closesAt = expiresAt?.let(::parseInstant) ?: Instant.now().plusSeconds(24 * 3600),
    replyCount = replyCount,
    requesterNickname = requesterNickname?.takeIf { it.isNotBlank() } ?: UNKNOWN_NICKNAME,
)

/** 서버의 요청 상태 → 앱 상태. CLOSING(마감 보류)은 아직 공개 중, CLOSED(1통 이상 마감) · EXPIRED(0통 삭제)는 끝남. */
internal fun String.toRequestStatus(): ContentStatus = when (this) {
    "REVIEWING" -> ContentStatus.REVIEWING
    "PUBLISHED", "CLOSING" -> ContentStatus.PUBLISHED
    "REJECTED" -> ContentStatus.REJECTED
    "COMPLETED" -> ContentStatus.COMPLETED
    else -> ContentStatus.EXPIRED
}

internal fun MyRequestDto.toMyRequest(): MyLetterRequest = MyLetterRequest(
    id = id, title = title, status = status.toRequestStatus(),
    closesAt = expiresAt?.let(::parseInstant), postedAt = publishedAt?.let(::parseInstant),
    replyCount = replyCount, completedAt = completedAt?.let(::parseInstant), completionAcknowledged = completionAcknowledged, body = content,
)

/** 우표는 서버가 이미지 주소만 준다. 앱은 그 주소를 우표 키로 쓰고, 그릴 때 주소면 이미지를 불러온다(StampArt). */
internal fun StampDto.toStamp(): Stamp = Stamp(id = id, name = name, imageUrl = imageUrl)

internal fun MailboxItemDto.toMail(): MailLetter {
    val exp = expiresAt?.let(::parseInstant)
    return MailLetter(
        id = id, title = requestTitle, stampId = com.todok.app.core.designsystem.StampCatalog.key(stampId, stampImageUrl), opened = isRead, expiresAt = exp, bookmarked = bookmarked,
        receivedAt = receivedAt?.let(::parseInstant) ?: Instant.now(),
        senderNickname = senderNickname?.takeIf { it.isNotBlank() } ?: UNKNOWN_NICKNAME,
        // 서버가 openedAt 을 아직 안 주면, 읽은 편지의 만료 시각에서 24시간을 뺀 값으로 어림한다
        openedAt = openedAt?.let(::parseInstant) ?: if (isRead) exp?.minusSeconds(24 * 3600) else null,
    )
}

internal fun SentLetterDto.toSent(types: Map<String, ReactionType>): SentLetter {
    val sentAt = submittedAt?.let(::parseInstant) ?: Instant.now()
    return SentLetter(
        id = id, title = requestTitle, status = status.toContentStatus(),
        reactions = reaction?.let { listOf(ReceivedReaction(types[it] ?: ReactionType(it, "🙂", it), reactedAt?.let(::parseInstant) ?: sentAt)) }.orEmpty(),
        bookmarked = bookmarked, sentAt = sentAt,
    )
}

internal fun BookmarkItemDto.toBookmark(): BookmarkedLetter {
    val saved = bookmarkedAt?.let(::parseInstant) ?: Instant.now()
    return BookmarkedLetter(
        id = id, title = requestTitle, stampId = com.todok.app.core.designsystem.StampCatalog.key(stampId, stampImageUrl),
        owner = if (direction == "SENT") BookmarkOwner.MINE else BookmarkOwner.OTHERS,
        savedAt = saved, date = receivedAt?.let(::parseInstant) ?: saved, disappearsOnRemove = disappearsOnRemove,
    )
}

// ---- 알림 ----

/** 알림 종류. 앱이 모르는 종류는 화면에서 갈 곳이 없으므로 목록에서 뺀다(null). */
internal fun NotificationDto.toNotification(): AppNotification? {
    val t = NotificationType.entries.firstOrNull { it.name == type } ?: return null
    return AppNotification(
        id = id, type = t, title = title, message = message,
        createdAt = createdAt?.let(::parseInstant) ?: Instant.now(), read = read, targetId = targetId,
    )
}
