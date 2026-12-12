package com.todok.app.navigation

import kotlinx.serialization.Serializable

/**
 * 화면 경로 (Navigation Compose 타입 세이프 라우트).
 * 주석의 ID 는 IA 문서(IA와 Depth v3.0)의 화면 ID.
 */
object Routes {
    // ---- Depth 1: 하단 탭 ----
    @Serializable data object LetterboxRoot   // LT-00
    @Serializable data object HomeRoot        // HM-00
    @Serializable data object MyRoot          // MY-00

    // ---- 홈 ----
    @Serializable data object ReadList        // HM-10
    @Serializable data class PassageDetail(val passageId: String)  // R2 글 상세
    @Serializable data class Record(val passageId: String)      // HM-11
    @Serializable data class Candidates(val passageId: String)  // HM-12
    @Serializable data object UploadDone      // HM-13
    @Serializable data object ListenList      // HM-20
    @Serializable data class Player(val readingId: String)      // HM-21

    @Serializable data object Notifications   // N1 알림

    // ---- 편지함 ----
    @Serializable data class ReceivedLetter(val letterId: String)   // LT-10 (+ LT-11 팝업)
    @Serializable data class RequestDetail(val requestId: String)   // W1 요청 상세
    @Serializable data class RequestRecord(val requestId: String)   // LT-21 (W2 편지 녹음)
    @Serializable data class StampPick(val requestId: String, val filePath: String, val durationSec: Int, val wave: String = "")  // LT-22 (wave: 녹음한 파장을 글자 한 개씩(0~9)으로 줄인 것)
    @Serializable data object LetterSent      // LT-23
    @Serializable data object RequestCompose  // LT-30
    @Serializable data class RequestDone(val title: String)     // LT-31 (Q2 요청 확인 중)
    @Serializable data object SentLetters     // LT-40
    @Serializable data object MyRequests      // LT-50
    @Serializable data object Bookmarks       // LT-60

    // ---- 마이페이지 ----
    @Serializable data object MyReadings      // MY-10
    @Serializable data class MyReadingDetail(val id: String)    // MY-11 (+ MY-12 팝업)
    @Serializable data object NotificationSettings  // MY-21
    @Serializable data class PolicyDoc(val type: String)        // MY-22
    @Serializable data object HiddenReadings  // P2-02 숨겨진 낭독
    @Serializable data object ProfileEdit     // P1 프로필 수정(가입 화면 재활용)
    @Serializable data object AccountManage   // P1-08 계정관리(비밀번호 관리 · 회원탈퇴)
    @Serializable data object Withdraw        // MY-30
}
