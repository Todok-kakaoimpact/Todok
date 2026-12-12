package com.todok.app.di

import com.todok.app.BuildConfig
import com.todok.app.data.fake.*
import com.todok.app.data.remote.RemoteAuthRepository
import com.todok.app.data.remote.RemoteCommonRepository
import com.todok.app.data.remote.RemoteLetterRepository
import com.todok.app.data.remote.RemoteNotificationRepository
import com.todok.app.data.remote.RemotePassageRepository
import com.todok.app.data.remote.RemoteReadingRepository
import com.todok.app.data.remote.RemoteUserRepository
import com.todok.app.domain.repository.*
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Provider
import javax.inject.Singleton

/**
 * Repository 구현 연결 지점.
 *  - BuildConfig.USE_FAKE_DATA = true  : 모두 FakeRepository(앱 안 목 데이터)
 *  - false : 서버 연동이 끝난 묶음은 Remote*Repository(서버 또는 계약서 형식의 가짜 서버), 나머지는 아직 Fake
 *
 * 연동 현황: 인증 · 회원 · 공용 · 글 · 낭독 · 편지 · 알림 목록 ✔
 * 묶음별 서버/가짜 서버 선택은 data/remote/ApiConfig.kt 의 ApiSwitch 에서 한다.
 */
@Module
@InstallIn(SingletonComponent::class)
object RepositoryModule {
    @Provides @Singleton
    fun auth(fake: Provider<FakeAuthRepository>, remote: Provider<RemoteAuthRepository>): AuthRepository =
        if (BuildConfig.USE_FAKE_DATA) fake.get() else remote.get()

    @Provides @Singleton
    fun user(fake: Provider<FakeUserRepository>, remote: Provider<RemoteUserRepository>): UserRepository =
        if (BuildConfig.USE_FAKE_DATA) fake.get() else remote.get()

    @Provides @Singleton
    fun common(fake: Provider<FakeCommonRepository>, remote: Provider<RemoteCommonRepository>): CommonRepository =
        if (BuildConfig.USE_FAKE_DATA) fake.get() else remote.get()

    @Provides @Singleton
    fun passage(fake: Provider<FakePassageRepository>, remote: Provider<RemotePassageRepository>): PassageRepository =
        if (BuildConfig.USE_FAKE_DATA) fake.get() else remote.get()

    @Provides @Singleton
    fun reading(fake: Provider<FakeReadingRepository>, remote: Provider<RemoteReadingRepository>): ReadingRepository =
        if (BuildConfig.USE_FAKE_DATA) fake.get() else remote.get()

    @Provides @Singleton
    fun letter(fake: Provider<FakeLetterRepository>, remote: Provider<RemoteLetterRepository>): LetterRepository =
        if (BuildConfig.USE_FAKE_DATA) fake.get() else remote.get()

    @Provides @Singleton
    fun notification(fake: Provider<FakeNotificationRepository>, remote: Provider<RemoteNotificationRepository>): NotificationRepository =
        if (BuildConfig.USE_FAKE_DATA) fake.get() else remote.get()
}
