package com.todok.app.core.designsystem

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.SnackbarData
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

private val ToastText = TodokText.style(FontWeight.Medium, 15f, 22f, 0f)

/**
 * C-3 Toast (공통 컴포넌트). 모든 안내 문구(공개/비공개 전환, 응원 보내기 완료, 북마크 저장/해제, 편지 보내기 완료, 일시적 네트워크 오류)는 이 하나를 쓴다.
 * 모양: 알약형(radius 999) · 좌우 패딩 24 · 높이 52 · 배경 #333333 85% · 흰색 Pretendard Medium 15, 한 줄 가운데 정렬.
 * 동작: 아래에서 8 올라오며 0.2초 페이드 인 → 2초 유지 → 0.2초 페이드 아웃. 새 토스트가 뜨면 이전 것은 바로 교체된다(CollectMessages).
 * 위치: 하단 CTA 버튼 위 12 · 가로 중앙. CTA가 없는 화면은 하단 safe area 위 24. 위치는 [modifier] 로 화면마다 정한다.
 */
@Composable
fun TodokToastHost(hostState: SnackbarHostState, modifier: Modifier = Modifier) {
    SnackbarHost(hostState, modifier = modifier) { data -> TodokToast(data) }
}

@Composable
private fun TodokToast(data: SnackbarData) {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(data) {
        progress.animateTo(1f, tween(200, easing = FastOutSlowInEasing)) // 8 위로 올라오며 나타남
        delay(2000)                                                       // 유지
        progress.animateTo(0f, tween(200))                                // 사라짐
        data.dismiss()
    }
    val lift = with(LocalDensity.current) { 8.dp.toPx() }
    Box(
        Modifier
            .graphicsLayer { alpha = progress.value; translationY = (1f - progress.value) * lift }
            .defaultMinSize(minHeight = 52.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(Color(0xD9333333)) // #333333 85%
            .padding(horizontal = 24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(data.visuals.message, style = ToastText, color = Color.White, maxLines = 1)
    }
}
