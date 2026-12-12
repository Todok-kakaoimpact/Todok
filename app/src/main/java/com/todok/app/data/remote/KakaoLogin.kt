package com.todok.app.data.remote

import android.app.Activity
import android.app.Application
import android.os.Bundle
import com.kakao.sdk.auth.model.OAuthToken
import com.kakao.sdk.common.model.ClientError
import com.kakao.sdk.common.model.ClientErrorCause
import com.kakao.sdk.user.UserApiClient
import android.util.Log
import com.todok.app.domain.model.ErrorCode
import com.todok.app.domain.model.TodokException
import java.io.IOException
import java.lang.ref.WeakReference
import javax.inject.Inject
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers

/** 지금 화면에 떠 있는 Activity. 카카오 로그인 창을 띄우려면 Activity 가 필요하다. */
object CurrentActivity : Application.ActivityLifecycleCallbacks {
    private var ref: WeakReference<Activity>? = null
    val current: Activity? get() = ref?.get()
    override fun onActivityResumed(activity: Activity) { ref = WeakReference(activity) }
    override fun onActivityPaused(activity: Activity) { if (ref?.get() === activity) ref = null }
    override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {}
    override fun onActivityStarted(activity: Activity) {}
    override fun onActivityStopped(activity: Activity) {}
    override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) {}
    override fun onActivityDestroyed(activity: Activity) {}
}

/** 카카오 SDK 로 실제 로그인해 액세스 토큰을 얻는다. 카카오톡이 있으면 톡으로, 없거나 실패하면 카카오계정(웹)으로 로그인한다. */
class SdkKakaoTokenSource @Inject constructor() : KakaoTokenSource {
    private companion object { const val TAG = "KakaoLogin" }

    override suspend fun accessToken(): String = try {
        loginOnMain()
    } catch (e: TodokException) {
        throw e
    } catch (e: Throwable) {
        // 원인은 로그에만 남기고(토큰 · 개인정보 없음), 사용자에게는 세 가지 문구 중 하나만 보여 준다.
        Log.e(TAG, "카카오 로그인 실패: ${e.javaClass.simpleName} ${e.message}")
        throw if (e.isNetwork()) TodokException(ErrorCode.NETWORK) else TodokException(ErrorCode.LOGIN_FAILED)
    }

    private fun Throwable.isNetwork(): Boolean = generateSequence(this) { it.cause }.any { it is IOException }

    private suspend fun loginOnMain(): String = withContext(Dispatchers.Main) {
        val activity = CurrentActivity.current ?: error("로그인 화면을 열 수 없어요. 앱을 다시 켜 주세요.")
        val client = UserApiClient.instance
        if (client.isKakaoTalkLoginAvailable(activity)) {
            try {
                return@withContext login { cb -> client.loginWithKakaoTalk(activity, callback = cb) }.accessToken
            } catch (e: Throwable) {
                // 톡 로그인 창을 사용자가 닫은 경우는 취소로 끝낸다. 그 밖의 실패는 카카오계정으로 다시 시도한다.
                if (e is TodokException && e.code == ErrorCode.LOGIN_CANCELLED) throw e
            }
        }
        login { cb -> client.loginWithKakaoAccount(activity, callback = cb) }.accessToken
    }

    private suspend fun login(start: (callback: (OAuthToken?, Throwable?) -> Unit) -> Unit): OAuthToken =
        suspendCancellableCoroutine { cont ->
            start { token, error ->
                when {
                    error is ClientError && error.reason == ClientErrorCause.Cancelled -> cont.resumeWithException(TodokException(ErrorCode.LOGIN_CANCELLED))
                    error != null -> cont.resumeWithException(error)
                    token != null -> cont.resume(token)
                    else -> cont.resumeWithException(IllegalStateException("카카오 로그인 결과가 비었어요"))
                }
            }
        }
}
