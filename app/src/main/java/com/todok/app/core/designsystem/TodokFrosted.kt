package com.todok.app.core.designsystem

import android.os.Build
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.round

/**
 * 피그마 "backdrop-blur + 흰색 반투명" 상자(홈 위젯, 편지함 위쪽 카드 등).
 *
 * Compose 에는 뒤 배경을 흐리게 하는 기능이 없어서, 배경 그림을 화면과 같은 크기 · 위치로 상자 안에 한 번 더 깔고
 * 그 그림만 흐리게 한 뒤(상자 영역만 잘려 보임) 흰색 반투명을 얹는다. 화면 전체를 채우는 배경([bg], Crop) 위에서만 맞다.
 * 흐림(RenderEffect)은 Android 12(API 31)+ 에서만 되고, 그 아래에서는 반투명 색만 적용된다.
 */
@Composable
fun FrostedBox(
    @DrawableRes bg: Int,
    screenWidth: Dp,
    screenHeight: Dp,
    shape: Shape,
    modifier: Modifier = Modifier,
    blur: Dp = 6.dp,
    tint: Color = Color.White.copy(alpha = 0.5f),
    content: @Composable BoxScope.() -> Unit,
) {
    var origin by remember { mutableStateOf(IntOffset.Zero) } // 상자 왼쪽 위 모서리의 화면 좌표
    Box(modifier.onGloballyPositioned { origin = it.positionInRoot().round() }.clip(shape)) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Box(Modifier.matchParentSize()) {
                Image(
                    painterResource(bg), contentDescription = null, contentScale = ContentScale.Crop,
                    modifier = Modifier.wrapContentSize(Alignment.TopStart, unbounded = true)
                        .size(screenWidth, screenHeight)
                        .offset { IntOffset(-origin.x, -origin.y) }
                        .blur(blur, BlurredEdgeTreatment.Unbounded),
                )
            }
        }
        Box(Modifier.matchParentSize().background(tint))
        content()
    }
}
