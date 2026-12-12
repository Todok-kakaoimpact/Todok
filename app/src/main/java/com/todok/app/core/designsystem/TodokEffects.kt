package com.todok.app.core.designsystem

import android.os.Build
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * 피그마 "Drop shadow"(오프셋 · 블러 · 색)를 그대로 그리는 그림자.
 *
 * Compose 기본 `Modifier.shadow(elevation)` 는 빛 방향이 고정된 머티리얼 그림자라
 * 피그마 값(x, y, blur, color)을 그대로 줄 수 없다. 그래서 Paint 의 shadowLayer 로 직접 그린다.
 * (하드웨어 캔버스에서 도형 그림자는 API 28+ 에서 동작한다. 그 아래 버전에서는 그림자 없이 그려진다.)
 *
 * CSS/피그마의 blur 는 가우시안 표준편차 = blur / 2 이고, 안드로이드 shadowLayer 의 radius 는
 * 표준편차 = radius × 0.57735 + 0.5 라서 아래에서 변환해 준다.
 */
fun Modifier.figmaShadow(
    shape: Shape,
    blur: Dp,
    color: Color,
    offsetX: Dp = 0.dp,
    offsetY: Dp = 0.dp,
): Modifier = drawBehind {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return@drawBehind
    val sigma = blur.toPx() / 2f
    val radius = ((sigma - 0.5f) / 0.57735f).coerceAtLeast(0.01f)
    val outline = shape.createOutline(size, layoutDirection, this)
    val paint = Paint().apply {
        asFrameworkPaint().apply {
            isAntiAlias = true
            // 도형 자체는 투명하게, 그림자만 보이게 한다
            this.color = color.copy(alpha = 0f).toArgb()
            setShadowLayer(radius, offsetX.toPx(), offsetY.toPx(), color.toArgb())
        }
    }
    drawIntoCanvas { it.drawOutline(outline, paint) }
}

/**
 * 항상 보이는 세로 스크롤바. 글이 어디까지 있는지(막대 길이 = 화면에 보이는 비율)와
 * 지금 어디까지 내려왔는지(막대 위치)를 알려 준다. 스크롤할 내용이 없으면 그리지 않는다.
 * 스크롤되는 영역을 감싼 바깥 컨테이너에 붙여야 막대가 내용과 같이 움직이지 않는다.
 */
fun Modifier.verticalScrollbar(
    state: androidx.compose.foundation.ScrollState,
    color: Color = Color(0xFFBAB8B5),
    thickness: Dp = 4.dp,
    endPadding: Dp = 6.dp,
    verticalPadding: Dp = 10.dp,
): Modifier = drawWithContent {
    drawContent()
    val max = state.maxValue
    if (max > 0 && max != Int.MAX_VALUE) {
        val viewH = size.height
        val trackH = viewH - verticalPadding.toPx() * 2
        val thumbH = (trackH * viewH / (viewH + max)).coerceAtLeast(28.dp.toPx())
        val top = verticalPadding.toPx() + (trackH - thumbH) * (state.value.toFloat() / max)
        drawRoundRect(
            color = color,
            topLeft = androidx.compose.ui.geometry.Offset(size.width - thickness.toPx() - endPadding.toPx(), top),
            size = androidx.compose.ui.geometry.Size(thickness.toPx(), thumbH),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(thickness.toPx() / 2),
        )
    }
}

/**
 * 위쪽 가장자리에서 내용이 서서히 투명해지게 한다(스크롤 목록이 위 경계에서 뚝 잘리지 않고 흐려지며 사라지도록).
 * 맨 위 [height] 구간이 (1 - strength) 투명도 → 불투명으로 이어진다.
 * [strength] 는 0..1: 0 이면 흐림 없음(스크롤 전), 1 이면 가장 위가 완전히 투명.
 * 스크롤한 만큼 strength 를 키우면, 스크롤 전에는 첫 카드가 온전하고 스크롤하면 넓은 구간에서 부드럽게 흐려진다.
 */
fun Modifier.fadeTopEdge(height: Dp, strength: () -> Float = { 1f }): Modifier = this
    .graphicsLayer { compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        val h = height.toPx()
        val start = 1f - strength().coerceIn(0f, 1f)
        drawRect(
            brush = androidx.compose.ui.graphics.Brush.verticalGradient(
                // smoothstep(3t²-2t³) 곡선을 12 구간으로 잘라 위·아래 끝에서 모두 완만하게 이어지게 한다(띠가 보이지 않도록)
                *Array(13) { i ->
                    val t = i / 12f
                    val s = t * t * (3f - 2f * t)
                    t to Color.Black.copy(alpha = start + (1f - start) * s)
                },
                startY = 0f, endY = h,
            ),
            size = androidx.compose.ui.geometry.Size(size.width, h),
            blendMode = androidx.compose.ui.graphics.BlendMode.DstIn,
        )
    }

/**
 * 세로 목록이 탭(또는 위쪽 고정 영역) 바로 아래에서 시작할 때, 스크롤한 만큼 위쪽 가장자리를 서서히 투명하게 한다.
 * 스크롤 전에는 첫 줄이 온전하고, [height] 만큼 올라가면 가장 위가 완전히 투명하다(편지함 · 북마크 · 보낸 편지 공통).
 */
@androidx.compose.runtime.Composable
fun Modifier.fadeTopEdgeOnScroll(state: androidx.compose.foundation.lazy.LazyListState, height: Dp = 56.dp): Modifier {
    val fullPx = with(androidx.compose.ui.platform.LocalDensity.current) { height.toPx() }
    val strength = androidx.compose.runtime.remember(state, fullPx) {
        androidx.compose.runtime.derivedStateOf {
            if (state.firstVisibleItemIndex > 0) 1f
            else (state.firstVisibleItemScrollOffset / fullPx).coerceIn(0f, 1f)
        }
    }
    return this.fadeTopEdge(height) { strength.value }
}
