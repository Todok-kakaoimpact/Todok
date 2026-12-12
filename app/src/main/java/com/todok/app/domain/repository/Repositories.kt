package com.todok.app.domain.repository

import com.todok.app.domain.model.*
import java.io.File

/**
 * Repository 인터페이스 = 백엔드 API 와의 계약.
 * 지금은 data/fake 의 목 구현이 연결되어 있고, API 명세가 오면 data/remote 구현으로 교체한다.
 * 실패는 [TodokException] 으로 던진다.
 */

/** 카카오 로그인 → 서버 로그인. 서버가 알려 주는 다음 화면(약관 · 프로필 · 홈)으로 앱이 이어진다. */
interface AuthRepository {
    suspend fun loginWithKakao(): LoginResult                       // POST /auth/kakao
}
enum class NextStep { CONSENT, PROFILE, HOME }
data class LoginResult(val next: NextStep, val isNew: Boolean)

/** 알림 종류별 켜기/끄기. 편지(letterEnabled) · 응원(reactionEnabled) */
data class NotificationPrefs(val letter: Boolean = true, val reaction: Boolean = true)

interface UserRepository {
    suspend fun me(): UserProfile                                   // GET /users/me (+ GET /users/me/notification-settings)
    suspend fun notificationPrefs(): NotificationPrefs             // GET /users/me/notification-settings (편지 · 응원 따로)
    suspend fun setNotificationPrefs(prefs: NotificationPrefs)     // PATCH /users/me/notification-settings
    suspend fun setNotifications(enabled: Boolean)                  // PATCH /users/me/notification-settings (3개 항목을 같이 바꾼다)
    suspend fun submitInviteCode(code: String)                      // POST /users/me/invite-code (서버 후순위: 아직 가짜)
    suspend fun deleteAllVoices()                                   // DELETE /users/me/voices (서버 후순위: 메뉴 숨김)
    suspend fun logout()                                            // POST /auth/logout
    suspend fun withdraw()                                          // DELETE /users/me
    suspend fun updateProfile(nickname: String, iconId: Int)        // PATCH /users/me/profile (프로필 수정: 닉네임 · 아이콘 색)
    suspend fun completeSignUp(nickname: String, iconId: Int)       // PATCH /users/me/profile (가입 완료: 닉네임 · 프로필 아이콘 색 번호)
    suspend fun saveConsents(marketing: Boolean)                    // POST /users/me/consents (만 14세 · 이용약관 · 개인정보 + 선택 마케팅)
    suspend fun checkNickname(nickname: String): NicknameCheck      // GET /nicknames/availability
    suspend fun policy(type: PolicyType): Policy                    // GET /policies/{type}
}

/** 닉네임 확인 결과: 사용 가능 / 금지어 / 이미 사용 중 / 형식 오류(2~10자, 글자·숫자만) */
enum class NicknameCheck { AVAILABLE, BANNED, DUPLICATE, INVALID_FORMAT }

enum class PolicyType { TERMS, PRIVACY }
data class Policy(val type: PolicyType, val version: String, val effectiveDate: String, val sections: List<Pair<String, String>>)

interface PassageRepository {
    suspend fun passages(category: PassageCategory?, difficulties: Set<Difficulty>): List<Passage>   // GET /passages
    suspend fun passage(id: String): Passage                                                          // GET /passages/{id}
}

interface ReadingRepository {
    suspend fun feed(category: PassageCategory?, difficulties: Set<Difficulty>): List<Reading>       // GET /readings/feed
    suspend fun reading(id: String): Reading
    suspend fun otherVoices(passageId: String, exceptReadingId: String): List<Reading>              // GET /passages/{id}/readings
    suspend fun streamUrl(id: String): StreamInfo                                                    // GET /readings/{id}/stream-url
    suspend fun react(id: String, reactionCode: String)                                              // POST /readings/{id}/reactions
    suspend fun setBookmark(id: String, bookmarked: Boolean)                                         // PUT·DELETE /readings/{id}/bookmark (Should)

    /** POST /readings/upload-url → S3 PUT → POST /readings 를 한 번에 처리 */
    suspend fun upload(passageId: String, file: File, durationSec: Int)

    suspend fun myReadings(): List<MyReading>                                                        // GET /users/me/readings
    suspend fun myReading(id: String): MyReading
    suspend fun myReadingReactions(id: String): List<ReceivedReaction>                               // GET /users/me/readings/{id}
    suspend fun withdraw(id: String)                                                                 // POST .../withdraw
    suspend fun republish(id: String)                                                                // POST .../republish (비공개 → 공개)
    suspend fun delete(id: String)                                                                   // DELETE /users/me/readings/{id}
}

interface LetterRepository {
    suspend fun mailbox(): Mailbox                                                                   // GET /mailbox
    suspend fun open(letterId: String): LetterOpenResult                                             // POST /letters/{id}/open
    suspend fun react(letterId: String, reactionCode: String)                                        // POST /letters/{id}/reactions
    suspend fun setBookmark(letterId: String, bookmarked: Boolean, replaceOldest: Boolean = false)   // PUT·DELETE /letters/{id}/bookmark → BOOKMARK_FULL
    suspend fun bookmarks(): List<BookmarkedLetter>                                                  // GET /users/me/bookmarks

    suspend fun requests(): LetterRequestList                                                        // GET /letter-requests
    suspend fun request(id: String): LetterRequest                                                   // GET /letter-requests/{id}
    suspend fun stamps(): List<Stamp>                                                                // GET /stamps
    suspend fun send(requestId: String, stampId: String?, file: File, durationSec: Int)              // upload-url → PUT → POST /letters

    suspend fun examples(): List<String>                                                             // GET /letter-requests/examples
    suspend fun checkText(title: String, body: String)                                               // POST /letter-requests/check (금지어면 TEXT_BLOCKED)
    suspend fun createRequest(title: String, body: String)                                           // POST /letter-requests
    suspend fun myRequests(): List<MyLetterRequest>                                                  // GET /users/me/letter-requests
    suspend fun ackRequestCompletion(requestId: String)                                              // POST /users/me/letter-requests/{id}/completion-ack (완료 팝업을 봤다고 알림)
    suspend fun sentLetters(): List<SentLetter>                                                      // GET /users/me/sent-letters
    suspend fun deleteSent(id: String)                                                               // DELETE /users/me/sent-letters/{id}
}

interface CommonRepository {
    suspend fun reactionTypes(): List<ReactionType>                                                  // GET /reaction-types
    suspend fun reportReasons(): List<ReportReason>                                                  // GET /report-reasons
    suspend fun report(target: ReportTarget, targetId: String, reasonCode: String, detail: String? = null)                   // POST /reports
}

interface NotificationRepository {
    suspend fun notifications(): List<AppNotification>   // GET /users/me/notifications (최신순)
    suspend fun markRead(id: String)                      // POST /users/me/notifications/{id}/read
}
