package com.todok.app.feature.onboarding

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.todok.app.R
import com.todok.app.core.designsystem.NavBarScrim
import com.todok.app.core.designsystem.StatusBarIcons
import com.todok.app.core.designsystem.TodokText

private val SplashTagline = TodokText.style(FontWeight.Medium, 18f, 26.01f, -0.0036f)

/**
 * S1 스플래시. 피그마 412×955 프레임 그대로, 화면 높이 비율(955 기준)로 같이 키우고 줄인다.
 * 위 #FF7C62 → 아래 #FFD48F 주황 그라데이션 위에: 흰 "토독" 로고(101.67×72.07, y=358) · 한 줄 소개(y=472) · 책 읽는 새(171×192, y=658).
 * 세 요소 모두 화면 가운데에 놓는다(높이 비율로만 키우므로, 왼쪽 기준 좌표로 두면 폭이 넓은 기종에서 왼쪽으로 쏠린다).
 */
@Composable
fun SplashScreen() {
    StatusBarIcons(light = false)
    BoxWithConstraints(
        Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFFFF7C62), Color(0xFFFFD48F)))),
    ) {
        val k = maxHeight.value / 955f
        val base = LocalDensity.current
        CompositionLocalProvider(LocalDensity provides Density(base.density * k, base.fontScale)) {
            Box(Modifier.fillMaxSize()) {
                Image(
                    painterResource(R.drawable.ic_todok_logo), contentDescription = "토독",
                    modifier = Modifier.align(Alignment.TopCenter).offset(y = 357.93.dp).size(101.67.dp, 72.073.dp),
                    contentScale = ContentScale.FillBounds,
                )
                Text(
                    "마음을 두드리는 서툰 목소리", style = SplashTagline, color = Color.White, textAlign = TextAlign.Center, maxLines = 1,
                    modifier = Modifier.align(Alignment.TopCenter).offset(y = 472.dp),
                )
                Image(
                    painterResource(R.drawable.mascot_splash), contentDescription = null,
                    modifier = Modifier.align(Alignment.TopCenter).offset(y = 658.dp).size(171.dp, 192.dp), contentScale = ContentScale.Crop,
                )
            }
        }
        NavBarScrim() // 피그마 Navigation bar 의 회색 그라데이션
    }
}
