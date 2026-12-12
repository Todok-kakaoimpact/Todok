package com.todok.app.data.remote

import com.todok.app.BuildConfig
import com.todok.app.core.session.TokenStore
import com.todok.app.domain.model.ErrorCode
import com.todok.app.domain.repository.LoginResult
import com.todok.app.domain.repository.NextStep
import com.todok.app.domain.repository.NicknameCheck
import com.todok.app.domain.repository.Policy
import com.todok.app.domain.repository.PolicyType
import com.todok.app.domain.model.ReactionType
import com.todok.app.domain.model.ReportReason
import com.todok.app.domain.model.ReportTarget
import com.todok.app.domain.model.TodokException
import com.todok.app.domain.model.UserProfile
import com.todok.app.domain.repository.AuthRepository
import com.todok.app.domain.repository.CommonRepository
import com.todok.app.domain.repository.UserRepository
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 카카오 액세스 토큰을 얻는 곳. 지금은 개발용 토큰(BuildConfig.DEV_KAKAO_TOKEN, 서버 개발 모드가 받는 "mock:<숫자>")을 돌려준다.
 * TODO(서버가 실제 카카오 검증을 구현하면): 카카오 SDK 로그인으로 받은 실제 액세스 토큰으로 교체한다.
 */
interface KakaoTokenSource { suspend fun accessToken(): String }

@Singleton
class DevKakaoTokenSource @Inject constructor() : KakaoTokenSource {
    override suspend fun accessToken(): String = BuildConfig.DEV_KAKAO_TOKEN
}

@Singleton
class RemoteAuthRepository @Inject constructor(
    private val api: TodokApi,
    private val caller: ApiCaller,
    private val tokens: TokenStore,
    private val kakao: KakaoTokenSource,
) : AuthRepository {
    override suspend fun loginWithKakao(): LoginResult {
        val res = caller.call { api.kakaoLogin(KakaoLoginReq(kakao.accessToken())) }.data
        tokens.save(res.accessToken, res.refreshToken)
        val next = res.next.toNextStep()
        // 약관 동의 · 가입을 끝내기 전에 앱을 나가면, 다시 켰을 때 홈으로 들어가지 않고 로그인부터 시작한다
        tokens.setOnboarded(next == NextStep.HOME)
        return LoginResult(next, res.isNew)
    }
}

@Singleton
class RemoteUserRepository @Inject constructor(
    private val api: TodokApi,
    private val caller: ApiCaller,
) : UserRepository {

    override suspend fun me(): UserProfile = caller.call {
        val me = api.me().data
        // 알림 설정은 앱에서 토글 하나로 보여 준다 (서버는 반응 · 편지 · 공지 3개)
        val notifications = runCatching { api.notificationSettings().data.anyEnabled() }.getOrDefault(true)
        me.toProfile(notifications)
    }

    override suspend fun notificationPrefs(): com.todok.app.domain.repository.NotificationPrefs = caller.call {
        val s = api.notificationSettings().data
        com.todok.app.domain.repository.NotificationPrefs(letter = s.letterEnabled, reaction = s.reactionEnabled)
    }

    override suspend fun setNotificationPrefs(prefs: com.todok.app.domain.repository.NotificationPrefs) {
        caller.call { api.patchNotificationSettings(NotificationPatchDto(reactionEnabled = prefs.reaction, letterEnabled = prefs.letter, noticeEnabled = true)) }
    }

    override suspend fun setNotifications(enabled: Boolean) {
        caller.call { api.updateNotificationSettings(NotificationSettingsDto(enabled, enabled, enabled)) }
    }

    /** 서버 후순위(POST /users/me/invite-code 없음): 요청은 보내지 않고 입력만 확인한다. */
    override suspend fun submitInviteCode(code: String) {
        if (code.isBlank()) throw TodokException(ErrorCode.TEXT_BLOCKED, message = "초대코드를 확인해 주세요")
    }

    /** 서버 후순위(/users/me/voices 없음). 마이페이지 메뉴는 숨겨 둔 상태라 호출되지 않는다. */
    override suspend fun deleteAllVoices() = Unit

    /** 서버 로그아웃이 실패해도(인터넷 문제 등) 앱에서는 로그아웃할 수 있게 한다. */
    override suspend fun logout() {
        runCatching { caller.call { api.logout() } }
    }

    override suspend fun withdraw() { caller.call { api.withdraw() } }

    override suspend fun updateProfile(nickname: String, iconId: Int) {
        caller.call { api.updateProfile(ProfileReq(nickname = nickname, avatarCode = iconIdToAvatar(iconId))) }
    }

    override suspend fun completeSignUp(nickname: String, iconId: Int) = updateProfile(nickname, iconId)

    override suspend fun saveConsents(marketing: Boolean) {
        caller.call {
            val terms = api.policy("TERMS").data.version
            val privacy = api.policy("PRIVACY").data.version
            val marketingVersion = runCatching { api.policy("MARKETING").data.version }.getOrNull()
            val items = buildList {
                add(ConsentItemDto("TERMS", terms, true))
                add(ConsentItemDto("PRIVACY", privacy, true))
                if (marketingVersion != null) add(ConsentItemDto("MARKETING", marketingVersion, marketing))
            }
            api.saveConsents(ConsentReq(over14 = true, consents = items))
        }
    }

    override suspend fun checkNickname(nickname: String): NicknameCheck {
        val r = caller.call { api.nicknameAvailability(nickname).data }
        if (r.available) return NicknameCheck.AVAILABLE
        return when (r.reason) {
            "DUPLICATE" -> NicknameCheck.DUPLICATE
            "INVALID_FORMAT" -> NicknameCheck.INVALID_FORMAT
            else -> NicknameCheck.BANNED // BANNED 와 앱이 모르는 이유는 "사용할 수 없는 닉네임"으로 본다
        }
    }

    override suspend fun policy(type: PolicyType): Policy =
        caller.call { api.policy(type.name).data.toPolicy(type) }
}

@Singleton
class RemoteCommonRepository @Inject constructor(
    private val api: TodokApi,
    private val caller: ApiCaller,
) : CommonRepository {
    override suspend fun reactionTypes(): List<ReactionType> =
        caller.call { api.reactionTypes().data.items.sortedBy { it.sortOrder }.map { it.toDomain() } }

    override suspend fun reportReasons(): List<ReportReason> =
        caller.call { api.reportReasons().data.items.map { it.toDomain() } }

    override suspend fun report(target: ReportTarget, targetId: String, reasonCode: String, detail: String?) {
        caller.call { api.report(ReportReq(targetType = target.name, targetId = targetId, reasonCode = reasonCode, detail = detail?.takeIf { it.isNotBlank() })) }
    }
}
