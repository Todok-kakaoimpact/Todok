package com.todok.app.core.session

import com.todok.app.domain.model.UserProfile
import com.todok.app.domain.repository.UserRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 내 프로필을 앱에서 한 곳에만 들고 있는다. 로그인(가입) 직후 미리 받아 두므로 마이페이지에 들어갈 때 기다리지 않고 바로 그려진다.
 * 화면에 들어올 때마다 [refresh] 로 뒤에서 조용히 새로 받아 오고, 받는 동안에도 이전 값이 그대로 보인다.
 */
@Singleton
class ProfileStore @Inject constructor(private val users: UserRepository) {
    private val _profile = MutableStateFlow<UserProfile?>(null)
    val profile: StateFlow<UserProfile?> = _profile.asStateFlow()

    suspend fun refresh() { runCatching { users.me() }.onSuccess { _profile.value = it } }
    fun clear() { _profile.value = null }
}
