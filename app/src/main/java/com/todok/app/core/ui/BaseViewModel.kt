package com.todok.app.core.ui

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

/** 모든 ViewModel 의 공통 부모: 사용자에게 한 번만 보여줄 안내 문구(스낵바)와 에러 처리 */
abstract class BaseViewModel : ViewModel() {
    private val _messages = Channel<String>(Channel.BUFFERED)
    val messages: Flow<String> = _messages.receiveAsFlow()

    protected fun toast(message: String) { _messages.trySend(message) }

    protected fun launchCatching(
        onError: (Throwable) -> Unit = { toast(it.userMessage()) },
        block: suspend CoroutineScope.() -> Unit,
    ): Job = viewModelScope.launch {
        try { block() } catch (e: CancellationException) { throw e } catch (e: Exception) { onError(e) }
    }
}

@Composable
fun CollectMessages(messages: Flow<String>, host: SnackbarHostState) {
    LaunchedEffect(messages) {
        // 새 토스트가 뜨면 이전 것은 바로 교체한다(기다리지 않는다)
        coroutineScope { messages.collect { m -> host.currentSnackbarData?.dismiss(); launch { host.showSnackbar(m) } } }
    }
}
