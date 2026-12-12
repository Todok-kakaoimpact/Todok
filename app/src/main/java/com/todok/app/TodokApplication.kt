package com.todok.app

import android.app.Application
import com.todok.app.data.remote.CurrentActivity
import dagger.hilt.android.HiltAndroidApp
import java.io.File

@HiltAndroidApp
class TodokApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        purgeStaleRecordings()
        com.kakao.sdk.common.KakaoSdk.init(this, BuildConfig.KAKAO_NATIVE_APP_KEY)
        registerActivityLifecycleCallbacks(CurrentActivity)
    }

    /**
     * 내 목소리는 개인정보이므로, 업로드/편지 전송에 쓰이지 않고 24시간 넘게 남은 임시 녹음 파일은 지운다.
     * (녹음 후보 메타데이터 정리는 CandidateStore 가 별도로 처리)
     */
    private fun purgeStaleRecordings() {
        val limit = System.currentTimeMillis() - 24 * 3_600_000L
        File(filesDir, "recordings").listFiles { f -> f.extension == "m4a" && f.lastModified() < limit }?.forEach { it.delete() }
    }
}
