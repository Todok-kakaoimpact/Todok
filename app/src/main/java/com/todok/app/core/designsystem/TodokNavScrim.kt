package com.todok.app.core.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * 피그마 "Navigation bar": 화면 맨 아래 56 높이에 투명 → #F1F1F3 으로 짙어지는 연한 회색 그라데이션.
 * 낭독 화면(R1~R5) 공통. 눌림을 가로채지 않는다.
 */
@Composable
fun BoxScope.NavBarScrim(base: Color = Color(0xFFF1F1F3), height: androidx.compose.ui.unit.Dp = 56.dp) {
    Box(
        Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(height)
            .background(Brush.verticalGradient(listOf(base.copy(alpha = 0f), base))),
    )
}
