package com.todok.app.data.fake

import com.todok.app.data.PolicyTexts
import com.todok.app.domain.model.*
import com.todok.app.domain.repository.*
import java.io.File
import java.time.Duration
import java.time.Instant
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/** 목 데이터 모드: 로그인은 늘 새 사용자(약관부터)로 시작한다. */
@Singleton
class FakeAuthRepository @Inject constructor(private val b: FakeBackend) : AuthRepository {
    override suspend fun loginWithKakao(): LoginResult { b.latency(); return LoginResult(NextStep.CONSENT, isNew = true) }
}

@Singleton
class FakeUserRepository @Inject constructor(private val b: FakeBackend) : UserRepository {
    override suspend fun me(): UserProfile {
        b.latency()
        val cooldownEnd = b.lastRequestAt?.plus(Duration.ofHours(24))?.takeIf { it.isAfter(Instant.now()) }
        return UserProfile(
            nickname = b.nickname, iconId = b.iconId, joinedAt = b.joinedAt, sanctionedUntil = null,
            quota = Quota(
                uploadLeft = (b.dailyUploadLimit - b.uploadsToday).coerceAtLeast(0),
                letterLeft = (b.dailyLetterLimit - b.lettersToday).coerceAtLeast(0),
                nextRequestAt = cooldownEnd,
            ),
            notificationsEnabled = b.notificationsEnabled,
        )
    }

    private var prefs = com.todok.app.domain.repository.NotificationPrefs()
    override suspend fun notificationPrefs() = prefs
    override suspend fun setNotificationPrefs(prefs: com.todok.app.domain.repository.NotificationPrefs) { b.latency(); this.prefs = prefs }
    override suspend fun setNotifications(enabled: Boolean) { b.latency(); b.notificationsEnabled = enabled }
    override suspend fun submitInviteCode(code: String) {
        b.latency()
        if (code.isBlank()) throw TodokException(ErrorCode.TEXT_BLOCKED, message = "초대코드를 확인해 주세요")
    }
    override suspend fun deleteAllVoices() {
        b.latency(); b.myReadings.clear(); b.sentLetters.clear()
    }
    override suspend fun logout() { b.latency() }
    override suspend fun withdraw() { b.latency() }
    override suspend fun updateProfile(nickname: String, iconId: Int) { b.latency(); b.nickname = nickname; b.iconId = iconId }
    // 가입 완료: 가입한 날이 오늘(1일째)로 시작한다. 탈퇴 후 다시 가입하면 이 값이 새로 정해져 숫자가 처음부터 다시 시작한다.
    override suspend fun completeSignUp(nickname: String, iconId: Int) { b.latency(); b.nickname = nickname; b.iconId = iconId; b.joinedAt = Instant.now() }
    override suspend fun saveConsents(marketing: Boolean) { b.latency() }
    override suspend fun checkNickname(nickname: String): NicknameCheck {
        b.latency()
        return when {
            nickname in setOf("운영자", "관리자") -> NicknameCheck.BANNED
            nickname in setOf("토독", "새벽고요도치") && nickname != b.nickname -> NicknameCheck.DUPLICATE
            else -> NicknameCheck.AVAILABLE
        }
    }
    override suspend fun policy(type: PolicyType): Policy {
        b.latency()
        return when (type) {
            PolicyType.TERMS -> Policy(type, PolicyTexts.VERSION, PolicyTexts.EFFECTIVE, com.todok.app.data.remote.parseSections(PolicyTexts.TERMS))
            PolicyType.PRIVACY -> Policy(type, PolicyTexts.VERSION, PolicyTexts.EFFECTIVE, com.todok.app.data.remote.parseSections(PolicyTexts.PRIVACY))
        }
    }
}

@Singleton
class FakePassageRepository @Inject constructor(private val b: FakeBackend) : PassageRepository {
    override suspend fun passages(category: PassageCategory?, difficulties: Set<Difficulty>): List<Passage> {
        b.latency()
        return b.passages
            .filter { category == null || it.category == category }
            .filter { difficulties.isEmpty() || it.difficulty in difficulties }
            .map { it.copy(alreadyUploaded = it.id in b.uploadedPassageIds) }
    }

    override suspend fun passage(id: String): Passage {
        b.latency()
        return (b.passages.firstOrNull { it.id == id } ?: throw TodokException(ErrorCode.CONTENT_UNAVAILABLE))
            .copy(alreadyUploaded = id in b.uploadedPassageIds)
    }
}

@Singleton
class FakeReadingRepository @Inject constructor(private val b: FakeBackend) : ReadingRepository {
    override suspend fun feed(category: PassageCategory?, difficulties: Set<Difficulty>): List<Reading> {
        b.latency()
        val byPassage = b.passages.associateBy { it.id }
        // 최신순 + 같은 낭독자 연속 노출 금지는 서버 규칙. 여기서는 순서만 그대로 둔다.
        return b.readings.asReversed()
            .filter { it.id !in b.hiddenByMe }
            .filter { r -> byPassage[r.passageId]?.let { category == null || it.category == category } ?: true }
            .filter { r -> byPassage[r.passageId]?.let { difficulties.isEmpty() || it.difficulty in difficulties } ?: true }
            .map { it.copy(bookmarked = b.isReadingBookmarked(it.id), difficulty = byPassage[it.passageId]?.difficulty ?: it.difficulty) }
    }

    override suspend fun reading(id: String): Reading {
        b.latency()
        val r = b.readings.firstOrNull { it.id == id } ?: throw TodokException(ErrorCode.CONTENT_UNAVAILABLE)
        return r.copy(bookmarked = b.isReadingBookmarked(id))
    }

    override suspend fun otherVoices(passageId: String, exceptReadingId: String): List<Reading> {
        b.latency()
        return b.readings.filter { it.passageId == passageId && it.id != exceptReadingId && it.id !in b.hiddenByMe }
    }

    override suspend fun streamUrl(id: String): StreamInfo {
        b.latency()
        val r = b.readings.firstOrNull { it.id == id }
        if (r == null && b.myReadings.none { it.id == id }) throw TodokException(ErrorCode.CONTENT_UNAVAILABLE)
        return StreamInfo(FakeBackend.SAMPLE_AUDIO_URL, r?.isMine ?: true)
    }

    override suspend fun react(id: String, reactionCode: String) { b.latency() }
    override suspend fun setBookmark(id: String, bookmarked: Boolean) { b.latency(); b.setReadingBookmark(id, bookmarked) }

    override suspend fun upload(passageId: String, file: File, durationSec: Int) {
        b.latency()
        if (b.uploadsToday >= b.dailyUploadLimit) throw TodokException(ErrorCode.UPLOAD_DAILY_LIMIT)
        val passage = b.passages.first { it.id == passageId }
        if (durationSec > passage.limitSec) throw TodokException(ErrorCode.RECORDING_TOO_LONG)
        b.uploadsToday++
        b.uploadedPassageIds += passageId
        // 같은 글은 1인 1개만 공개: 다시 올리면 이전 것을 교체
        b.myReadings.removeAll { it.passageTitle == passage.title && it.status != ContentStatus.WITHDRAWN }
        b.myReadings.add(0, MyReading(UUID.randomUUID().toString(), passage.title, ContentStatus.REVIEWING, durationSec, Instant.now()))
    }

    override suspend fun myReadings(): List<MyReading> { b.latency(); return b.myReadings.toList() }
    override suspend fun myReading(id: String): MyReading {
        b.latency()
        return b.myReadings.firstOrNull { it.id == id } ?: throw TodokException(ErrorCode.CONTENT_UNAVAILABLE)
    }
    override suspend fun myReadingReactions(id: String): List<ReceivedReaction> { b.latency(); return b.reactionsFor(id) }
    override suspend fun withdraw(id: String) {
        b.latency()
        val i = b.myReadings.indexOfFirst { it.id == id }
        if (i >= 0) b.myReadings[i] = b.myReadings[i].copy(status = ContentStatus.WITHDRAWN)
    }
    override suspend fun republish(id: String) {
        b.latency()
        val i = b.myReadings.indexOfFirst { it.id == id }
        if (i >= 0 && b.myReadings[i].status == ContentStatus.WITHDRAWN) b.myReadings[i] = b.myReadings[i].copy(status = ContentStatus.PUBLISHED)
    }
    override suspend fun delete(id: String) { b.latency(); b.myReadings.removeAll { it.id == id } }
}

@Singleton
class FakeLetterRepository @Inject constructor(private val b: FakeBackend) : LetterRepository {
    override suspend fun mailbox(): Mailbox {
        b.latency()
        val now = Instant.now()
        val keep = Duration.ofHours(ServiceConfig.LETTER_KEEP_HOURS)
        // 안 연 편지: 도착한 지 24시간이 안 됐으면 계속 보이고, 24시간이 지났어도 안 읽은 편지가 5개 이내면 계속 보인다.
        val unreadByNewest = b.mailbox.filter { !it.opened }.sortedByDescending { it.receivedAt }
        val unreadShown = unreadByNewest.filterIndexed { idx, l -> Duration.between(l.receivedAt, now) < keep || idx < ServiceConfig.UNREAD_LETTER_MAX }
            .map { it.id }.toSet()
        val letters = b.mailbox.filter { l ->
            when {
                l.bookmarked -> true                                  // 북마크한 편지는 24시간이 지나도 남는다
                !l.opened -> l.id in unreadShown
                else -> l.expiresAt == null || l.expiresAt.isAfter(now) // 연 편지: 연 뒤 24시간 안에서만
            }
        }
        return Mailbox(unreadCount = letters.count { !it.opened }, letters = letters)
    }

    override suspend fun open(letterId: String): LetterOpenResult {
        b.latency()
        val i = b.mailbox.indexOfFirst { it.id == letterId }
        if (i < 0) {
            // 북마크한 "나의 목소리"(내가 보낸 편지)는 받은 편지함에는 없지만 다시 들을 수 있다
            // 보낸 편지 목록에서는 밀려났어도 북마크해 둔 것이면 북마크에서 계속 들을 수 있다
            val title = b.sentLetters.firstOrNull { it.id == letterId }?.title
                ?: b.bookmarks.firstOrNull { it.id == letterId && it.owner == BookmarkOwner.MINE }?.title
                ?: throw TodokException(ErrorCode.CONTENT_UNAVAILABLE)
            val mine = MailLetter(letterId, title, "s1", opened = true, expiresAt = null, bookmarked = true)
            return LetterOpenResult(FakeBackend.SAMPLE_AUDIO_URL, mine, b.letterBodies[letterId].orEmpty())
        }
        var letter = b.mailbox[i]
        if (!letter.opened) {
            // 처음 연 순간부터 24시간 (북마크하면 유지)
            letter = letter.copy(opened = true, openedAt = Instant.now(), expiresAt = Instant.now().plus(Duration.ofHours(ServiceConfig.LETTER_KEEP_HOURS)))
            b.mailbox[i] = letter
        } else if (letter.expiresAt != null && letter.expiresAt!!.isBefore(Instant.now()) && !letter.bookmarked) {
            throw TodokException(ErrorCode.LETTER_EXPIRED)
        }
        return LetterOpenResult(FakeBackend.SAMPLE_AUDIO_URL, letter, b.letterBodies[letterId].orEmpty())
    }

    override suspend fun react(letterId: String, reactionCode: String) { b.latency() }

    override suspend fun setBookmark(letterId: String, bookmarked: Boolean, replaceOldest: Boolean) {
        b.latency()
        val i = b.mailbox.indexOfFirst { it.id == letterId }
        val si = b.sentLetters.indexOfFirst { it.id == letterId } // 내가 보낸 편지도 북마크할 수 있다(북마크의 "나의 목소리")
        if (bookmarked) {
            // 북마크는 받은 편지 + 내가 보낸 편지를 합쳐 최대 30개
            if (b.bookmarks.size >= ServiceConfig.BOOKMARK_MAX) {
                if (!replaceOldest) throw TodokException(ErrorCode.BOOKMARK_FULL)
                val oldest = b.bookmarks.minByOrNull { it.savedAt }
                if (oldest != null) {
                    b.bookmarks.remove(oldest)
                    b.sentLetters.indexOfFirst { it.id == oldest.id }.takeIf { it >= 0 }?.let { b.sentLetters[it] = b.sentLetters[it].copy(bookmarked = false) }
                }
            }
            val l = b.mailbox.getOrNull(i)
            val s = b.sentLetters.getOrNull(si)
            if (l != null) {
                // 북마크하면 만료 시각이 비므로, 24시간이 지났는지 나중에 알 수 있게 연 시각을 먼저 남겨 둔다
                val openedAt = l.openedAt ?: l.expiresAt?.minus(Duration.ofHours(ServiceConfig.LETTER_KEEP_HOURS))
                b.mailbox[i] = l.copy(bookmarked = true, expiresAt = null, openedAt = openedAt)
                b.bookmarks.add(0, BookmarkedLetter(l.id, l.title, l.stampId, BookmarkOwner.OTHERS, Instant.now(), date = l.receivedAt))
            } else if (s != null) {
                b.sentLetters[si] = s.copy(bookmarked = true)
                b.bookmarks.add(0, BookmarkedLetter(s.id, s.title, "s1", BookmarkOwner.MINE, Instant.now(), date = s.sentAt))
            }
        } else {
            b.bookmarks.removeAll { it.id == letterId }
            val l = b.mailbox.getOrNull(i)
            if (l != null) {
                // 열어 본 지 24시간이 안 됐으면 남은 시간만큼 더 남고, 이미 지났으면 해제하는 순간 편지가 사라진다
                if (l.pastKeepWindow()) b.mailbox.removeAt(i)
                else b.mailbox[i] = l.copy(bookmarked = false, expiresAt = (l.openedAt ?: l.expiresAt?.minus(Duration.ofHours(ServiceConfig.LETTER_KEEP_HOURS)))?.plus(Duration.ofHours(ServiceConfig.LETTER_KEEP_HOURS)))
            }
            b.sentLetters.getOrNull(si)?.let { b.sentLetters[si] = it.copy(bookmarked = false) }
        }
    }

    override suspend fun bookmarks(): List<BookmarkedLetter> {
        b.latency()
        return b.bookmarks.sortedBy { it.date }.map { bk ->
            val vanishes = when (bk.owner) {
                BookmarkOwner.OTHERS -> b.mailbox.firstOrNull { it.id == bk.id }?.pastKeepWindow() ?: true
                BookmarkOwner.MINE -> b.sentLetters.none { it.id == bk.id }
            }
            bk.copy(disappearsOnRemove = vanishes)
        }
    }

    override suspend fun requests(): LetterRequestList {
        b.latency()
        // 답장이 정원(3명)만큼 찬 요청은 요청함에서 내린다
        val open = b.requests.filter { it.closesAt.isAfter(Instant.now()) && it.replyCount < ServiceConfig.REQUEST_REPLY_MAX }
        val urgentThreshold = Instant.now().plus(Duration.ofHours(URGENT_HOURS))
        return LetterRequestList(
            urgent = open.filter { it.closesAt.isBefore(urgentThreshold) }.sortedBy { it.closesAt },
            items = open.sortedBy { it.postedAt },
        )
    }

    override suspend fun request(id: String): LetterRequest {
        b.latency()
        val r = b.requests.firstOrNull { it.id == id } ?: throw TodokException(ErrorCode.REQUEST_CLOSED)
        if (r.closesAt.isBefore(Instant.now()) || r.replyCount >= ServiceConfig.REQUEST_REPLY_MAX) throw TodokException(ErrorCode.REQUEST_CLOSED)
        return r
    }

    override suspend fun stamps(): List<Stamp> { b.latency(); return b.stamps }

    override suspend fun send(requestId: String, stampId: String?, file: File, durationSec: Int) {
        b.latency()
        if (stampId == null) throw TodokException(ErrorCode.STAMP_REQUIRED)
        if (b.lettersToday >= b.dailyLetterLimit) throw TodokException(ErrorCode.LETTER_DAILY_LIMIT)
        if (durationSec > ServiceConfig.LETTER_LIMIT_SEC + 1) throw TodokException(ErrorCode.RECORDING_TOO_LONG)
        val idx = b.requests.indexOfFirst { it.id == requestId }
        val req = b.requests.getOrNull(idx) ?: throw TodokException(ErrorCode.REQUEST_CLOSED)
        // 이미 3명이 답장한 요청에는 더 보낼 수 없다
        if (req.replyCount >= ServiceConfig.REQUEST_REPLY_MAX) throw TodokException(ErrorCode.REQUEST_CLOSED)
        b.lettersToday++
        b.requests[idx] = req.copy(replyCount = req.replyCount + 1)
        b.sentLetters.add(0, SentLetter(UUID.randomUUID().toString(), req.title, ContentStatus.REVIEWING, emptyList()))
        // 보낸 편지는 북마크와 상관없이 최근 SENT_MAX 개만 보관한다. 넘치면 가장 오래된 것이 보낸 편지 목록에서 빠진다.
        // 북마크한 편지라면 북마크(나의 목소리)에는 그대로 남아 계속 들을 수 있다.
        while (b.sentLetters.size > ServiceConfig.SENT_MAX) b.sentLetters.removeAt(b.sentLetters.lastIndex)
        b.simulateReplyToMyRequest() // 데모: 내 요청에도 답장이 한 통 온다
    }

    override suspend fun examples(): List<String> { b.latency(); return b.requestExamples }

    override suspend fun checkText(title: String, body: String) {
        b.latency()
        if (b.bannedWords.any { title.contains(it) || body.contains(it) }) throw TodokException(ErrorCode.TEXT_BLOCKED)
        if (title.length > ServiceConfig.REQUEST_TITLE_MAX || body.length > ServiceConfig.REQUEST_BODY_MAX) throw TodokException(ErrorCode.TEXT_TOO_LONG)
    }

    override suspend fun createRequest(title: String, body: String) {
        checkText(title, body)
        val next = b.lastRequestAt?.plus(Duration.ofHours(24))
        if (next != null && next.isAfter(Instant.now())) throw TodokException(ErrorCode.REQUEST_COOLDOWN, retryAt = next)
        b.lastRequestAt = Instant.now()
        b.myRequests.add(0, MyLetterRequest(UUID.randomUUID().toString(), title, ContentStatus.REVIEWING, body = body))
    }

    override suspend fun myRequests(): List<MyLetterRequest> { b.latency(); return b.myRequests.toList() }

    override suspend fun ackRequestCompletion(requestId: String) {
        val i = b.myRequests.indexOfFirst { it.id == requestId }
        if (i >= 0) b.myRequests[i] = b.myRequests[i].copy(completionAcknowledged = true)
    }
    override suspend fun sentLetters(): List<SentLetter> { b.latency(); return b.sentLetters.toList() }
    override suspend fun deleteSent(id: String) { b.latency(); b.sentLetters.removeAll { it.id == id }; b.bookmarks.removeAll { it.id == id } }

    private companion object {
        /** 마감 임박 기준(시간). 디자인/백엔드 논의 중 → 운영 설정에서 내려오도록 교체 예정 */
        const val URGENT_HOURS = 6L
    }
}

@Singleton
class FakeCommonRepository @Inject constructor(private val b: FakeBackend) : CommonRepository {
    override suspend fun reactionTypes(): List<ReactionType> { b.latency(); return b.reactionTypes }
    override suspend fun reportReasons(): List<ReportReason> { b.latency(); return b.reportReasons }
    override suspend fun report(target: ReportTarget, targetId: String, reasonCode: String, detail: String?) {
        b.latency()
        if (target == ReportTarget.READING) b.hiddenByMe += targetId
    }
}

@Singleton
class FakeNotificationRepository @Inject constructor(private val b: FakeBackend) : NotificationRepository {
    override suspend fun notifications(): List<AppNotification> { b.latency(); return b.notifications.sortedByDescending { it.createdAt } }
    override suspend fun markRead(id: String) {
        b.latency()
        val i = b.notifications.indexOfFirst { it.id == id }
        if (i >= 0) b.notifications[i] = b.notifications[i].copy(read = true)
    }
}
