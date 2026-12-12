package com.todok.app.feature.notification

import com.todok.app.core.ui.DEBUG_PANELS
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.todok.app.BuildConfig
import com.todok.app.R
import com.todok.app.core.designsystem.ErrorBox
import com.todok.app.core.designsystem.LoadingBox
import com.todok.app.core.designsystem.NavBarScrim
import com.todok.app.core.designsystem.StatusBarIcons
import com.todok.app.core.designsystem.TodokColors
import com.todok.app.core.designsystem.TodokText
import com.todok.app.core.ui.BaseViewModel
import com.todok.app.core.ui.Load
import com.todok.app.core.ui.loadCatching
import com.todok.app.core.ui.notificationTimeText
import com.todok.app.domain.model.AppNotification
import com.todok.app.domain.repository.NotificationRepository
import com.todok.app.feature.letterbox.IconTap
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.Instant
import javax.inject.Inject

@HiltViewModel
class NotificationsViewModel @Inject constructor(private val repo: NotificationRepository) : BaseViewModel() {
    private val _items = MutableStateFlow<Load<List<AppNotification>>>(Load.Loading)
    val items: StateFlow<Load<List<AppNotification>>> = _items.asStateFlow()

    fun reload() { viewModelScope.launch { _items.value = loadCatching { repo.notifications() } } }

    /** 알림을 눌렀다: 읽음으로 바꾸고(점 · 살구색 배경이 사라진다) 목록을 새로 불러온다 */
    fun markRead(id: String) = launchCatching { repo.markRead(id); reload() }
}

/** N1 알림 (연결 화면): 알림을 누르면 읽음 처리하고 [onOpen] 으로 그 알림이 가리키는 화면에 간다. */
@Composable
fun NotificationsScreen(onBack: () -> Unit, onOpen: (AppNotification) -> Unit, vm: NotificationsViewModel = hiltViewModel()) {
    val items by vm.items.collectAsStateWithLifecycle()
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { vm.reload() }
    // 디버그 빌드 전용 시연: 알림이 하나도 없는 화면(N1-02)을 바로 볼 수 있게 한다
    var demoEmpty by rememberSaveable { mutableStateOf(false) }
    val shown: Load<List<AppNotification>> = if (DEBUG_PANELS && demoEmpty) Load.Success(emptyList()) else items

    Box(Modifier.fillMaxSize()) {
        NotificationsContent(
            items = shown, onBack = onBack, onRetry = vm::reload,
            onItem = { n -> if (!n.read) vm.markRead(n.id); onOpen(n) },
        )
        if (DEBUG_PANELS) {
            Row(Modifier.align(Alignment.TopCenter).padding(top = 94.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("실제" to false, "비어 있음" to true).forEach { (label, v) ->
                    Text(
                        label, style = TodokText.Hint12Regular, maxLines = 1,
                        color = if (demoEmpty == v) Color.White else Color(0xFF333333),
                        modifier = Modifier.clip(RoundedCornerShape(12.dp))
                            .background(if (demoEmpty == v) Color(0xFF444444) else Color(0xCCFFFFFF))
                            .clickable { demoEmpty = v }
                            .padding(horizontal = 9.dp, vertical = 3.dp),
                    )
                }
            }
        }
    }
}

/**
 * N1 알림. 피그마 412×955 프레임 그대로: 헤더(< 알림, y=44) · 알림 목록(y=128부터 한 줄 376 · 간격 12) · 비어 있으면 캐릭터 + 안내.
 * 안 읽은 알림은 살구색 바탕 + 오른쪽에 코랄 점, 읽은 알림은 흰 바탕. 헤더 아래는 화면 높이 비율(955 기준)로 같이 키우고 줄인다.
 */
@Composable
fun NotificationsContent(
    items: Load<List<AppNotification>>,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onItem: (AppNotification) -> Unit,
) {
    StatusBarIcons(light = false)
    val topInset = maxOf(44.dp, WindowInsets.statusBars.asPaddingValues().calculateTopPadding())
    val now = Instant.now()
    BoxWithConstraints(
        Modifier.fillMaxSize().background(Color.White)
            .background(Brush.verticalGradient(0.424f to Color.White, 1f to TodokColors.CoralLight)),
    ) {
        val k = maxHeight.value / 955f
        val base = LocalDensity.current
        CompositionLocalProvider(LocalDensity provides Density(base.density * k, base.fontScale)) {
            Box(Modifier.fillMaxSize()) {
                when (items) {
                    Load.Loading -> Box(Modifier.fillMaxSize().padding(top = 112.dp)) { LoadingBox() }
                    is Load.Error -> Box(Modifier.fillMaxSize().padding(top = 112.dp)) { ErrorBox(items.message, onRetry) }
                    is Load.Success -> if (items.data.isEmpty()) {
                        // 빈 상태: 목록 시작(112)에서 위로 80 비우고 · 캐릭터 160 · 제목 · 설명
                        Column(Modifier.fillMaxWidth().padding(top = 192.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Image(painterResource(R.drawable.mascot_empty_notification), contentDescription = null, modifier = Modifier.size(160.dp))
                            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                Text("아직 받은 편지가 없어요", style = TodokText.EmptyHeading, color = TodokColors.G8, textAlign = TextAlign.Center)
                                Text("편지가 도착하거나 요청에 답장이 오면 알려드릴게요", style = TodokText.EmptyBody14, color = Color(0xFF787878), textAlign = TextAlign.Center)
                            }
                        }
                    } else {
                        LazyColumn(
                            Modifier.offset(y = 112.dp).fillMaxWidth().height(800.dp),
                            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 80.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            items(items.data, key = { it.id }) { n -> NotificationRow(n, now) { onItem(n) } }
                        }
                    }
                }
            }
        }
        // 헤더는 상태바 바로 아래에 실제 크기 그대로: < 알림 (높이 48 · 좌우 20 · 제목 20 SemiBold)
        Row(
            Modifier.padding(top = topInset).fillMaxWidth().height(48.dp).padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconTap(R.drawable.ic_chevron_left, "뒤로", onBack)
            Spacer(Modifier.width(10.dp))
            Text("알림", style = TodokText.SheetHeading, color = TodokColors.Ink, maxLines = 1)
        }
        NavBarScrim() // 피그마 Navigation bar 의 회색 그라데이션
    }
}

/** 알림 한 줄(NotificationItem): 폭 376 · 모서리 16 · 안쪽 16/14. 메일 아이콘 28 · 제목 / 내용 / 시간 · 안 읽음 점 8 */
@Composable
private fun NotificationRow(n: AppNotification, now: Instant, onClick: () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    Row(
        Modifier.fillMaxWidth().clip(shape).background(if (n.read) Color.White else TodokColors.CoralLight)
            .clickable(role = Role.Button, onClick = onClick).padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        Image(painterResource(R.drawable.ic_mail_notification), contentDescription = null, modifier = Modifier.size(28.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(n.title, style = TodokText.Body2SemiBold, color = TodokColors.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(n.message, style = TodokText.Label13Medium, color = TodokColors.G6, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(n.createdAt.notificationTimeText(now), style = TodokText.Hint12Regular, color = TodokColors.G5, maxLines = 1)
        }
        if (!n.read) Box(Modifier.size(8.dp).clip(CircleShape).background(TodokColors.CoralPrimary))
    }
}
