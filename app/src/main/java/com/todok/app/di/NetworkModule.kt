package com.todok.app.di

import com.jakewharton.retrofit2.converter.kotlinx.serialization.asConverterFactory
import com.todok.app.BuildConfig
import com.todok.app.core.session.SessionManager
import com.todok.app.core.session.TokenStore
import com.todok.app.data.remote.AuthInterceptor
import com.todok.app.data.remote.DevKakaoTokenSource
import com.todok.app.data.remote.KakaoTokenSource
import com.todok.app.data.remote.SdkKakaoTokenSource
import com.todok.app.data.remote.MockInterceptor
import com.todok.app.data.remote.TodokApi
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import java.util.concurrent.TimeUnit
import javax.inject.Named
import javax.inject.Singleton

/**
 * 네트워크 기반 설정.
 *  - 요청 흐름: AuthInterceptor(토큰 · 401 갱신) → MockInterceptor(MOCK 으로 정한 묶음만 가짜 서버가 답함) → 인터넷
 *  - 기준 주소는 BuildConfig.API_BASE_URL (끝이 "/"). 개발 서버 주소가 정해지면 app/build.gradle.kts 의 값만 바꾼다.
 *  - TODO: 음성 업로드는 서명 URL 로 S3 에 직접 PUT (인증 헤더 없는 별도 OkHttpClient 사용, 다음 단계)
 */
@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {

    @Provides @Singleton
    fun json(): Json = Json { ignoreUnknownKeys = true; explicitNulls = false; coerceInputValues = true; encodeDefaults = true }

    private fun logging() = HttpLoggingInterceptor().apply {
        level = if (BuildConfig.DEBUG) HttpLoggingInterceptor.Level.BODY else HttpLoggingInterceptor.Level.NONE
        redactHeader("Authorization")
    }

    /** 토큰 갱신(/auth/refresh) 전용. 인증 인터셉터가 없다(갱신 중에 또 갱신하지 않도록). */
    @Provides @Singleton @Named("refresh")
    fun refreshClient(mock: MockInterceptor): OkHttpClient = OkHttpClient.Builder()
        .addInterceptor(logging())
        .addInterceptor(mock)
        .build()

    /** 음성 파일을 S3 서명 URL 로 바로 올리는 전용(인증 헤더 · 가짜 서버 없음). 서명 URL 에 이미 권한이 들어 있다. */
    @Provides @Singleton @Named("upload")
    fun uploadClient(): OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()

    @Provides @Singleton
    fun okHttp(
        tokens: TokenStore, session: SessionManager, json: Json, mock: MockInterceptor,
        @Named("refresh") refreshClient: OkHttpClient,
    ): OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .addInterceptor { chain -> // 서버가 앱 버전을 요구한다
            chain.proceed(chain.request().newBuilder().header("X-App-Version", BuildConfig.VERSION_NAME).build())
        }
        .addInterceptor(AuthInterceptor(tokens, session, json, refreshClient, BuildConfig.API_BASE_URL))
        .addInterceptor(logging()) // 가짜 서버 요청 · 응답도 로그에 보이도록 가짜 서버보다 앞에 둔다
        .addInterceptor(mock)
        .build()

    @Provides @Singleton
    fun retrofit(client: OkHttpClient, json: Json): Retrofit = Retrofit.Builder()
        .baseUrl(BuildConfig.API_BASE_URL)
        .client(client)
        .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
        .build()

    @Provides @Singleton
    fun api(retrofit: Retrofit): TodokApi = retrofit.create(TodokApi::class.java)
}

@Module
@InstallIn(SingletonComponent::class)
object AuthModule {
    /** 카카오 토큰 공급자. BuildConfig.USE_REAL_KAKAO 가 true 면 카카오 SDK 로 실제 로그인, 아니면 개발용 토큰. */
    @Provides @Singleton
    fun kakaoTokens(dev: DevKakaoTokenSource, sdk: SdkKakaoTokenSource): KakaoTokenSource =
        if (BuildConfig.USE_REAL_KAKAO) sdk else dev
}
