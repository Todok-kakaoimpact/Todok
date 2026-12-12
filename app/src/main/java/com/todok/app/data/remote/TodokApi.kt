package com.todok.app.data.remote

import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

/**
 * 서버 API (경로 · 메서드는 openapi_app_all_v0.2_11-30.yaml 기준, 기준 주소는 .../api/v1/).
 * 현재: 인증 · 회원 · 공용 · 글 · 낭독 · 편지 · 알림 목록.
 * 본문이 없는 응답(204 등)은 Unit.
 */
interface TodokApi {
    // 인증
    @POST("auth/kakao") suspend fun kakaoLogin(@Body body: KakaoLoginReq): Env<AuthResultDto>
    @POST("auth/logout") suspend fun logout()

    // 약관 · 회원
    @GET("policies/{type}") suspend fun policy(@Path("type") type: String): Env<PolicyDto>
    @POST("users/me/consents") suspend fun saveConsents(@Body body: ConsentReq)
    @GET("nicknames/availability") suspend fun nicknameAvailability(@Query("nickname") nickname: String): Env<NicknameAvailabilityDto>
    @PATCH("users/me/profile") suspend fun updateProfile(@Body body: ProfileReq): Env<MeDto>
    @GET("users/me") suspend fun me(): Env<MeDto>
    @DELETE("users/me") suspend fun withdraw()

    // 알림 설정 · 푸시 토큰
    @GET("users/me/notification-settings") suspend fun notificationSettings(): Env<NotificationSettingsDto>
    @PATCH("users/me/notification-settings") suspend fun updateNotificationSettings(@Body body: NotificationSettingsDto): Env<NotificationSettingsDto>
    @PATCH("users/me/notification-settings") suspend fun patchNotificationSettings(@Body body: NotificationPatchDto): Env<NotificationSettingsDto>
    @PUT("users/me/push-token") suspend fun registerPushToken(@Body body: PushTokenReq)
    @DELETE("users/me/push-token") suspend fun deletePushToken()

    // 공용
    @GET("reaction-types") suspend fun reactionTypes(): Env<ItemsDto<ReactionTypeDto>>
    @GET("report-reasons") suspend fun reportReasons(): Env<ItemsDto<ReportReasonDto>>
    @POST("reports") suspend fun report(@Body body: ReportReq): Env<ReportResultDto>

    // 글 · 낭독
    @GET("passages") suspend fun passages(
        @Query("category") category: String?, @Query("difficulty") difficulty: String?,
        @Query("cursor") cursor: String?, @Query("limit") limit: Int?,
    ): Env<ItemsDto<PassageDto>>
    @GET("readings/feed") suspend fun feed(
        @Query("category") category: String?, @Query("difficulty") difficulty: String?,
        @Query("cursor") cursor: String?, @Query("limit") limit: Int?,
    ): Env<ItemsDto<ReadingCardDto>>
    @GET("passages/{id}/readings") suspend fun passageReadings(
        @Path("id") passageId: String, @Query("cursor") cursor: String?, @Query("limit") limit: Int?,
    ): Env<ItemsDto<ReadingCardDto>>
    @GET("readings/{id}/stream-url") suspend fun readingStream(@Path("id") id: String): Env<StreamUrlDto>
    @PUT("readings/{id}/reactions") suspend fun reactReading(@Path("id") id: String, @Body body: ReactionReq)
    @DELETE("readings/{id}/reactions") suspend fun cancelReadingReaction(@Path("id") id: String)
    @PUT("readings/{id}/bookmark") suspend fun bookmarkReading(@Path("id") id: String)       // Should: 서버 12/4 범위 밖
    @DELETE("readings/{id}/bookmark") suspend fun unbookmarkReading(@Path("id") id: String)   // Should: 서버 12/4 범위 밖
    @POST("readings/upload-url") suspend fun readingUploadUrl(@Body body: ReadingUploadReq): Env<UploadUrlDto>
    @POST("readings") suspend fun submitReading(@Body body: ReadingSubmitReq): Env<MyReadingDto>

    // 내 낭독
    @GET("users/me/readings") suspend fun myReadings(
        @Query("status") status: String?, @Query("cursor") cursor: String?, @Query("limit") limit: Int?,
    ): Env<ItemsDto<MyReadingDto>>
    @GET("users/me/readings/{id}") suspend fun myReading(@Path("id") id: String): Env<MyReadingDto>
    @POST("users/me/readings/{id}/withdraw") suspend fun withdrawReading(@Path("id") id: String): Env<MyReadingDto>
    @POST("users/me/readings/{id}/republish") suspend fun republishReading(@Path("id") id: String): Env<MyReadingDto> // 서버에 추가 요청 중
    @DELETE("users/me/readings/{id}") suspend fun deleteReading(@Path("id") id: String)

    // 편지 요청
    @GET("letter-requests/examples") suspend fun requestExamples(): Env<ItemsDto<ExampleChipDto>>
    @POST("letter-requests/check") suspend fun checkRequestText(@Body body: LetterRequestTextReq): Env<TextCheckDto>
    @POST("letter-requests") suspend fun createRequest(@Body body: LetterRequestTextReq): Env<MyRequestDto>
    @GET("letter-requests") suspend fun openRequests(@Query("cursor") cursor: String?, @Query("limit") limit: Int?): Env<OpenRequestListDto>
    @GET("letter-requests/{id}") suspend fun openRequest(@Path("id") id: String): Env<OpenRequestDto>
    @GET("users/me/letter-requests") suspend fun myRequests(@Query("cursor") cursor: String?, @Query("limit") limit: Int?): Env<ItemsDto<MyRequestDto>>
    @POST("users/me/letter-requests/{id}/completion-ack") suspend fun ackRequestCompletion(@Path("id") id: String) // 서버에 추가 요청 중

    // 편지 보내기 · 우체통
    @GET("stamps") suspend fun stamps(): Env<ItemsDto<StampDto>>
    @POST("letters/upload-url") suspend fun letterUploadUrl(@Body body: LetterUploadReq): Env<UploadUrlDto>
    @POST("letters") suspend fun sendLetter(@Body body: LetterCreateReq): Env<SentLetterDto>
    @GET("mailbox") suspend fun mailbox(@Query("cursor") cursor: String?, @Query("limit") limit: Int?): Env<MailboxDto>
    @POST("letters/{id}/open") suspend fun openLetter(@Path("id") id: String): Env<LetterOpenDto>
    @GET("letters/{id}/stream-url") suspend fun letterStream(@Path("id") id: String): Env<StreamUrlDto>
    @PUT("letters/{id}/reactions") suspend fun reactLetter(@Path("id") id: String, @Body body: ReactionReq)
    @DELETE("letters/{id}/reactions") suspend fun cancelLetterReaction(@Path("id") id: String)
    @GET("users/me/sent-letters") suspend fun sentLetters(@Query("cursor") cursor: String?, @Query("limit") limit: Int?): Env<ItemsDto<SentLetterDto>>
    @DELETE("users/me/sent-letters/{id}") suspend fun deleteSentLetter(@Path("id") id: String)

    // 북마크
    @GET("users/me/bookmarks") suspend fun bookmarks(@Query("cursor") cursor: String?, @Query("limit") limit: Int?): Env<ItemsDto<BookmarkItemDto>>
    @PUT("letters/{id}/bookmark") suspend fun bookmarkLetter(@Path("id") id: String, @Body body: BookmarkReq): Env<BookmarkItemDto>
    @DELETE("letters/{id}/bookmark") suspend fun unbookmarkLetter(@Path("id") id: String)

    // 알림 목록 (서버에 추가 요청 중)
    @GET("users/me/notifications") suspend fun notifications(@Query("cursor") cursor: String?, @Query("limit") limit: Int?): Env<ItemsDto<NotificationDto>>
    @POST("users/me/notifications/{id}/read") suspend fun markNotificationRead(@Path("id") id: String)
}
