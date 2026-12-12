package com.todok.app.feature.home

import com.todok.app.core.designsystem.NavBarScrim
import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.todok.app.R
import com.todok.app.core.designsystem.StatusBarIcons
import com.todok.app.core.designsystem.TodokColors
import com.todok.app.core.designsystem.TodokText
import com.todok.app.core.designsystem.TodokTheme
import com.todok.app.core.designsystem.figmaShadow
import com.todok.app.core.ui.BaseViewModel
import com.todok.app.domain.repository.UserRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class UploadDoneViewModel @Inject constructor(private val users: UserRepository) : BaseViewModel() {
    private val _uploadLeft = MutableStateFlow<Int?>(null)
    val uploadLeft: StateFlow<Int?> = _uploadLeft.asStateFlow()

    init {
        viewModelScope.launch { runCatching { _uploadLeft.value = users.me().quota.uploadLeft } }
    }
}

/** R5 올리기 완료 / 하루 한도 (연결 화면) */
@Composable
fun UploadDoneScreen(onConfirm: () -> Unit, vm: UploadDoneViewModel = hiltViewModel()) {
    val left by vm.uploadLeft.collectAsStateWithLifecycle()
    UploadDoneContent(limitReached = left != null && left!! <= 0, onConfirm = onConfirm)
}

/**
 * R5 올리기 완료. 568 폭 프레임 값을 1.379 로 나눠 412 폭 기준으로 옮겼다.
 * 가운데: 점프하는 새(267) · "올렸어요!" · 안내 두 줄. 아래: 오늘 올릴 수 있는 횟수를 다 썼을 때만 보이는
 * 응원 카드("오늘은 충분히 읽어주셨어요. 내일 또 만나요") · [홈으로].
 */
@Composable
fun UploadDoneContent(limitReached: Boolean, onConfirm: () -> Unit) {
    StatusBarIcons(light = false)
    val topInset = maxOf(44.dp, WindowInsets.statusBars.asPaddingValues().calculateTopPadding())
    val navInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    // 등장 효과(피그마에 정의된 모션 없음 → 임의 제안): 새는 아래에서 올라오며 한 번 튕기고, 문구는 조금 늦게 떠오른다.
    // 시스템 "애니메이션 제거" 설정이면 효과 없이 바로 보인다.
    val context = LocalContext.current
    val animate = remember {
        runCatching { Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f }.getOrDefault(true)
    }
    val birdAlpha = remember { Animatable(if (animate) 0f else 1f) }
    val birdLift = remember { Animatable(if (animate) 1f else 0f) }   // 1 = 아래쪽 시작 위치, 0 = 제자리
    val textAlpha = remember { Animatable(if (animate) 0f else 1f) }
    if (animate) {
        LaunchedEffect(Unit) {
            launch { birdAlpha.animateTo(1f, tween(300)) }
            launch { birdLift.animateTo(0f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow)) }
            launch { delay(200); textAlpha.animateTo(1f, tween(350)) }
        }
    }

    Box(Modifier.fillMaxSize().background(Color.White)) {
        Image(
            painterResource(R.drawable.bg_upload_done), contentDescription = null,
            modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop,
        )
        // 앱 영역(상태바 44 아래) 기준 위쪽 배치: 새 top 142, 제목 top 400
        Box(Modifier.fillMaxSize().padding(top = topInset)) {
            Image(
                painterResource(R.drawable.mascot_jump), contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.align(Alignment.TopCenter).offset(x = 0.5.dp, y = 142.dp).size(267.dp)
                    .graphicsLayer { alpha = birdAlpha.value; translationY = birdLift.value * 28.dp.toPx() },
            )
            Column(
                Modifier.align(Alignment.TopCenter).offset(y = 400.dp).fillMaxWidth().padding(horizontal = 20.dp)
                    .graphicsLayer { alpha = textAlpha.value; translationY = (1f - textAlpha.value) * 8.dp.toPx() },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text("올렸어요!", style = TodokText.DoneTitle, color = TodokColors.Ink, textAlign = TextAlign.Center)
                Text(
                    "운영팀이 확인한 뒤 청취 목록에 공개돼요.\n마이페이지 › 내 낭독에서 상태를 볼 수 있어요.",
                    style = TodokText.DoneBody, color = TodokColors.G5, textAlign = TextAlign.Center,
                )
            }
        }
        Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(bottom = navInset)) {
            if (limitReached) LimitMessageCard()
            Spacer(Modifier.height(1.dp))
            CoralButton("홈으로", onConfirm, Modifier.padding(horizontal = 20.dp, vertical = 10.dp).fillMaxWidth())
        }
        NavBarScrim() // 피그마 Navigation bar 의 회색 그라데이션
    }
}

/** Card/Message: 새 얼굴 + 응원 문구. 연한 흰색(#FCFCFF) · 살구 테두리 · 주황빛 번지는 그림자 */
@Composable
private fun LimitMessageCard() {
    val shape = RoundedCornerShape(18.dp)
    // 등장할 때 네온 그라데이션이 잠깐 켜졌다가 사라지고 카드만 남는다
    val glow = androidx.compose.runtime.remember { androidx.compose.animation.core.Animatable(0f) }
    androidx.compose.runtime.LaunchedEffect(Unit) {
        glow.animateTo(1f, androidx.compose.animation.core.tween(450, easing = androidx.compose.animation.core.FastOutSlowInEasing))
        glow.animateTo(0f, androidx.compose.animation.core.tween(750, easing = androidx.compose.animation.core.FastOutSlowInEasing))
    }
    Row(
        Modifier.padding(horizontal = 25.dp).fillMaxWidth()
            .drawBehind {
                val a = glow.value
                if (a > 0f) {
                    val neon = Brush.linearGradient(listOf(Color(0xFFFF7A59), Color(0xFFFF5FA2), Color(0xFFB77CFF), Color(0xFF6FC3FF)))
                    val cr = CornerRadius(18.dp.toPx())
                    drawRoundRect(neon, topLeft = Offset(-6.dp.toPx(), -6.dp.toPx()), size = Size(size.width + 12.dp.toPx(), size.height + 12.dp.toPx()), cornerRadius = CornerRadius(24.dp.toPx()), alpha = 0.28f * a)
                    drawRoundRect(neon, topLeft = Offset(-2.dp.toPx(), -2.dp.toPx()), size = Size(size.width + 4.dp.toPx(), size.height + 4.dp.toPx()), cornerRadius = CornerRadius(20.dp.toPx()), alpha = 0.7f * a)
                }
            }
            .figmaShadow(shape, blur = 22.8.dp, color = Color(0x1CEF662A))
            .clip(shape).background(Color(0xFFFCFCFF)).border(1.dp, TodokColors.CoralLight, shape)
            .padding(horizontal = 20.dp, vertical = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(34.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // 홈 첫 방문 위젯과 같은 새 그림, 같은 크롭 값(너비 134.38% · 높이 169.46% · 왼쪽 -17.19% · 위 -8.54%)
        Box(Modifier.size(64.dp, 63.dp).clip(androidx.compose.ui.graphics.RectangleShape)) {
            Image(
                painterResource(R.drawable.mascot_small_widget), contentDescription = null,
                contentScale = ContentScale.FillBounds,
                modifier = Modifier.wrapContentSize(Alignment.TopStart, unbounded = true)
                    .size(64.dp * 1.3438f, 63.dp * 1.6946f)
                    .offset(x = 64.dp * (-0.1719f), y = 63.dp * (-0.0854f)),
            )
        }
        Text("오늘은 충분히 읽어주셨어요.\n내일 또 만나요", style = TodokText.LimitMessage, color = TodokColors.Ink)
    }
}

@Preview(name = "R5 올리기 완료 / 하루 한도", widthDp = 412, heightDp = 955)
@Composable
private fun UploadDonePreview() = TodokTheme { UploadDoneContent(limitReached = true, onConfirm = {}) }
