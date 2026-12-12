package com.todok.app.core.designsystem

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * 토독 디자인 토큰. Figma 와이어프레임 v5(11/14)의 컬러를 눈대중으로 옮긴 "임시 값"이다.
 * 디자인팀이 확정 컬러를 주면 이 파일만 교체한다. (글꼴은 Pretendard로 이미 적용됨: TodokText.kt 의 TodokFont)
 */
object TodokColors {
    val Orange = Color(0xFFF26B2B)        // 주요 버튼
    val OrangeDark = Color(0xFFD95A1E)
    val Salmon = Color(0xFFFF8A65)
    val Peach = Color(0xFFFFD9B8)
    val PeachSoft = Color(0xFFFFE9D2)
    val Cream = Color(0xFFFFF4E1)         // 화면 배경
    val CardWhite = Color(0xFFFFFBF4)
    val Yellow = Color(0xFFFFC857)        // 응원 반응 버튼
    val KakaoYellow = Color(0xFFFEE500)
    val Brown = Color(0xFF4B2E1E)         // 본문 글자
    val BrownSoft = Color(0xFF8A7566)     // 보조 글자
    val Line = Color(0xFFF0DFC8)
    val Danger = Color(0xFFD9472B)
    val Dim = Color(0x99000000)

    // ---- Figma 디자인 토큰 (피그마 스타일 이름 기준) ----
    val CoralPrimary = Color(0xFFFF7D5E)    // Main_coral/Primary
    val CoralSecondary = Color(0xFFFFB4A2)  // Main_coral/Secondary
    val Gray100 = Color(0xFFE9E9E9)         // Legacy_grayscale/gray 100
    val G1 = Color(0xFFF5F4F2)              // Gray/G_1
    val G2 = Color(0xFFEAE9E8)              // Gray/G_2
    val G3 = Color(0xFFDEDCDA)              // Gray/G_3
    val CoralLight = Color(0xFFFFDDD0)      // Main_coral/Light
    val Ink = Color(0xFF141414)             // Black
    val G4 = Color(0xFFBAB8B5)              // Gray/G_4
    val G5 = Color(0xFF898683)              // Gray/G_5
    val G6 = Color(0xFF595653)              // Gray/G_6
    val G7 = Color(0xFF393734)              // Gray/G_7
    val G8 = Color(0xFF2C2A29)              // Gray/G_8
    val DimOverlay = Color(0x802B2B2B)      // Overlay/Dim: 50/B_50 #2B2B2B 50%
}

private val Scheme = lightColorScheme(
    primary = TodokColors.Orange,
    onPrimary = Color.White,
    primaryContainer = TodokColors.Peach,
    onPrimaryContainer = TodokColors.Brown,
    secondary = TodokColors.Yellow,
    onSecondary = TodokColors.Brown,
    background = TodokColors.Cream,
    onBackground = TodokColors.Brown,
    surface = TodokColors.CardWhite,
    onSurface = TodokColors.Brown,
    surfaceVariant = TodokColors.PeachSoft,
    onSurfaceVariant = TodokColors.BrownSoft,
    outline = TodokColors.Line,
    error = TodokColors.Danger,
)

// 글꼴은 TodokFont(TodokText.kt) 한 곳에서만 바꾼다.
private val Font = TodokFont

val TodokTypography = Typography(
    headlineMedium = TextStyle(fontFamily = Font, fontWeight = FontWeight.Bold, fontSize = 24.sp, lineHeight = 32.sp),
    titleLarge = TextStyle(fontFamily = Font, fontWeight = FontWeight.Bold, fontSize = 20.sp, lineHeight = 28.sp),
    titleMedium = TextStyle(fontFamily = Font, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 24.sp),
    bodyLarge = TextStyle(fontFamily = Font, fontSize = 17.sp, lineHeight = 28.sp),   // 낭독 본문: 천천히 읽는 큰 글씨
    bodyMedium = TextStyle(fontFamily = Font, fontSize = 14.sp, lineHeight = 22.sp),
    bodySmall = TextStyle(fontFamily = Font, fontSize = 12.sp, lineHeight = 18.sp),
    labelLarge = TextStyle(fontFamily = Font, fontWeight = FontWeight.SemiBold, fontSize = 16.sp),
    labelMedium = TextStyle(fontFamily = Font, fontWeight = FontWeight.Medium, fontSize = 13.sp),
)

@Composable
fun TodokTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = Scheme, typography = TodokTypography, content = content)
}
