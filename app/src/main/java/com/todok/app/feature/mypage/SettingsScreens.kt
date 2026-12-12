package com.todok.app.feature.mypage

import com.todok.app.core.designsystem.TodokToastHost
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.todok.app.core.designsystem.*
import com.todok.app.core.session.SessionManager
import com.todok.app.core.ui.*
import com.todok.app.domain.repository.Policy
import com.todok.app.domain.repository.PolicyType
import com.todok.app.domain.repository.UserRepository
import com.todok.app.navigation.Routes
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

// ---------------- MY-21 알림 설정 ----------------

@HiltViewModel
class NotificationSettingsViewModel @Inject constructor(private val users: UserRepository) : BaseViewModel() {
    private val _prefs = MutableStateFlow<com.todok.app.domain.repository.NotificationPrefs?>(null)
    val prefs: StateFlow<com.todok.app.domain.repository.NotificationPrefs?> = _prefs.asStateFlow()

    init { viewModelScope.launch { runCatching { _prefs.value = users.notificationPrefs() } } }

    fun setLetter(on: Boolean) = update { it.copy(letter = on) }
    fun setReaction(on: Boolean) = update { it.copy(reaction = on) }

    private fun update(change: (com.todok.app.domain.repository.NotificationPrefs) -> com.todok.app.domain.repository.NotificationPrefs) = launchCatching {
        val next = change(_prefs.value ?: return@launchCatching)
        users.setNotificationPrefs(next)
        _prefs.value = next
    }
}

@Composable
fun NotificationSettingsScreen(onBack: () -> Unit, vm: NotificationSettingsViewModel = hiltViewModel()) {
    val prefs by vm.prefs.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    CollectMessages(vm.messages, snackbar)
    // 앱 안 알림은 항상 쌓인다. 여기서는 종류별로 기기 푸시(앱 밖 알림)를 받을지 정한다. 기기 알림 권한은 FCM 도입 때 요청한다.
    Scaffold(containerColor = TodokColors.Cream, snackbarHost = { TodokToastHost(snackbar) }, topBar = { TodokTopBar("알림 설정", onBack) }) { pad ->
        Column(Modifier.padding(pad).fillMaxSize().padding(ScreenPadding), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            PrefRow("편지 알림", "앱 밖에서도 편지 소식을 알려드려요", prefs?.letter, vm::setLetter)
            PrefRow("응원 알림", "앱 밖에서도 응원 소식을 알려드려요", prefs?.reaction, vm::setReaction)
        }
    }
}

@Composable
private fun PrefRow(title: String, sub: String, checked: Boolean?, onChange: (Boolean) -> Unit) {
    TodokCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(sub, style = MaterialTheme.typography.bodySmall, color = TodokColors.BrownSoft)
            }
            Switch(
                checked = checked == true, enabled = checked != null, onCheckedChange = onChange,
                colors = SwitchDefaults.colors(checkedTrackColor = TodokColors.Orange),
            )
        }
    }
}

// ---------------- MY-22 이용약관 · 개인정보처리방침 ----------------

@HiltViewModel
class PolicyViewModel @Inject constructor(handle: SavedStateHandle, private val users: UserRepository) : BaseViewModel() {
    val type = PolicyType.valueOf(handle.toRoute<Routes.PolicyDoc>().type)
    private val _policy = MutableStateFlow<Load<Policy>>(Load.Loading)
    val policy: StateFlow<Load<Policy>> = _policy.asStateFlow()

    init { load() }
    fun load() { viewModelScope.launch { _policy.value = loadCatching { users.policy(type) } } }
}
