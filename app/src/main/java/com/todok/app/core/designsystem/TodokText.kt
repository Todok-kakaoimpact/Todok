package com.todok.app.core.designsystem

import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.sp
import com.todok.app.R

/** 토독 글꼴: Pretendard (Regular · Medium · SemiBold · Bold). SIL OFL 라이선스, 원문은 design-assets/fonts/Pretendard-OFL.txt */
val TodokFont: FontFamily = FontFamily(
    Font(R.font.pretendard_regular, FontWeight.Normal),
    Font(R.font.pretendard_medium, FontWeight.Medium),
    Font(R.font.pretendard_semibold, FontWeight.SemiBold),
    Font(R.font.pretendard_bold, FontWeight.Bold),
)

/** 피그마 텍스트 스타일. 줄 높이는 (피그마 배율 × 글자 크기), 자간은 피그마 CSS 값(sp). */
object TodokText {
    fun style(weight: FontWeight, size: Float, lineHeight: Float, letterSpacing: Float) = TextStyle(
        fontFamily = TodokFont,
        fontWeight = weight,
        fontSize = size.sp,
        lineHeight = lineHeight.sp,
        letterSpacing = letterSpacing.sp,
        platformStyle = PlatformTextStyle(includeFontPadding = false),
        lineHeightStyle = LineHeightStyle(alignment = LineHeightStyle.Alignment.Center, trim = LineHeightStyle.Trim.None),
    )

    /** Caption 1/Medium: 12 · 1.334 · 자간 0.3024 (하단 탭 라벨) */
    val Caption1Medium = style(FontWeight.Medium, 12f, 16.008f, 0.3024f)

    /** Body 1/N - Medium: 16 · 1.5 · 0.0912 (말풍선, 편지 위젯) */
    val Body1Medium = style(FontWeight.Medium, 16f, 24f, 0.0912f)

    /** Headline 1/SemiBold: 18 · 1.445 · -0.0036 (모달 제목) */
    val Headline1SemiBold = style(FontWeight.SemiBold, 18f, 26.01f, -0.0036f)

    /** Body 2/N - Medium: 15 · 1.467 · 0.144 (모달 본문) */
    val Body2Medium = style(FontWeight.Medium, 15f, 22.005f, 0.144f)

    /** Body 2/N - SemiBold: 15 · 1.467 · 0.144 (모달 버튼) */
    val Body2SemiBold = style(FontWeight.SemiBold, 15f, 22.005f, 0.144f)

    /** 홈 큰 카드 제목: Bold 23.564 · 1.334 · -0.542 */
    val HomeCardTitle = style(FontWeight.Bold, 23.564f, 31.434f, -0.542f)

    /** 홈 큰 카드 부제: Medium 16.691 · 1.412 · 자간 없음 */
    val HomeCardSubtitle = style(FontWeight.Medium, 16.691f, 23.568f, 0f)

    // ---- 낭독 리스트(R1) 계열: 피그마 568 폭 프레임은 412 폭 디자인의 1.379 배라서 값을 나눠 쓴다 ----

    /** 화면 제목 Headline 1/SemiBold 18 */
    val Title18 = Headline1SemiBold

    /** 탭 글자 Body 2: 15 · 1.467 · 0.144 (선택은 Bold, 나머지는 Medium) */
    val TabSelected = style(FontWeight.Bold, 15f, 22.005f, 0.144f)
    val TabNormal = style(FontWeight.Medium, 15f, 22.005f, 0.144f)

    /** 필터 이름 "낭독 길이": Regular 13 · 1.385 · 0.252 */
    val FilterLabel = style(FontWeight.Normal, 13f, 18.005f, 0.252f)

    /** 필터 칩: 14 · 1.429 · 0.203 (선택 SemiBold / 비선택 Medium) */
    val FilterChipSelected = style(FontWeight.SemiBold, 14f, 20f, 0.203f)
    val FilterChipNormal = style(FontWeight.Medium, 14f, 20f, 0.203f)

    /** 카드 안 작은 태그: Regular 11 · 1.273 · 0.342 */
    val TagSmall = style(FontWeight.Normal, 11f, 14f, 0.342f)

    /** 카드 제목: SemiBold 18 · 1.445 · -0.0036 */
    val CardTitle = style(FontWeight.SemiBold, 18f, 26.01f, -0.0036f)

    /** 카드 미리보기: 12 · 1.334 · 0.3024 */
    val CardQuote = style(FontWeight.Medium, 12f, 16.008f, 0.3024f)

    // ---- 낭독 글 상세(R2) ----
    val BookTitle = style(FontWeight.SemiBold, 20f, 28f, -0.24f)
    val BookAuthor = style(FontWeight.Normal, 13f, 18.005f, 0.252f)
    val Script = style(FontWeight.Medium, 17f, 27.2f, 0f)
    val ButtonLarge = style(FontWeight.SemiBold, 17f, 24f, 0f)
    val Hint12Regular = style(FontWeight.Normal, 12f, 16.008f, 0.3024f)
    val Hint12SemiBold = style(FontWeight.SemiBold, 12f, 16.008f, 0.3024f)

    // ---- 낭독 녹음(R3) ----
    /** 프롬프터 본문: Medium 24 · 1.334 · -0.552 */
    val Prompter = style(FontWeight.Medium, 24f, 32.016f, -0.552f)
    /** 녹음 안내: SemiBold 14 · 1.429 · 0.203 */
    val RecordHint = style(FontWeight.SemiBold, 14f, 20f, 0.203f)

    // ---- 녹음 고르기(R4) ----
    val PageTitle = style(FontWeight.Medium, 22f, 30.008f, -0.427f)
    val CandidateTitle = style(FontWeight.Bold, 17f, 24f, 0f)

    // ---- 올리기 완료(R5) ----
    val DoneTitle = style(FontWeight.SemiBold, 28f, 38.024f, -0.661f)
    val DoneBody = style(FontWeight.Medium, 14f, 20f, 0.203f)
    val LimitMessage = style(FontWeight.Medium, 17f, 24f, 0f)

    // ---- 청취 리스트(L1) 계열: 628 폭 프레임은 412 폭의 1.5252 배 ----
    val ListenChipSelected = style(FontWeight.Bold, 13f, 18.85f, 0f)
    val ListenChip = style(FontWeight.Medium, 13f, 18.85f, 0f)
    val ListTitle = style(FontWeight.Medium, 16f, 22.6f, 0f)
    val ListSub = style(FontWeight.Medium, 12f, 16f, 0.3f)
    val TinyTag = style(FontWeight.Medium, 7.4f, 10.7f, 0f)
    val EmptyTitle = style(FontWeight.Bold, 22.4f, 29.9f, -0.516f)
    val EmptySub = style(FontWeight.Medium, 13f, 18.6f, 0.19f)
    val CtaChip = style(FontWeight.SemiBold, 16f, 22.9f, 0.232f)

    // ---- 청취 재생(L2) · 바텀시트(L3~L5) ----
    val PlayerTitle = style(FontWeight.Medium, 18.7f, 26.2f, -0.224f)
    val ListenScript = style(FontWeight.Normal, 26.2f, 35.5f, -0.617f)
    val TimeLabel = style(FontWeight.Normal, 11.2f, 16.2f, 0f)
    val SectionTitle = style(FontWeight.SemiBold, 16.8f, 24.3f, -0.003f)
    val Chip13 = style(FontWeight.Medium, 13f, 18.6f, 0.19f)
    val Chip13Semi = style(FontWeight.SemiBold, 13f, 18.6f, 0.19f)
    val SheetSub = style(FontWeight.Medium, 12f, 16f, 0.3f)
    val SheetItem = style(FontWeight.Medium, 15f, 22.5f, 0.085f)
    val ReportTitle = style(FontWeight.SemiBold, 18f, 26f, -0.0036f)
    val ReportDoneTitle = style(FontWeight.SemiBold, 20.5f, 28f, -0.4f)
    val ReportDoneBody = style(FontWeight.Medium, 12.1f, 16.8f, 0.236f)
    val SheetButton = style(FontWeight.Medium, 17f, 24f, 0f)

    // ---- 편지함(M1): 412 폭 프레임 ----
    val SheetHeading = style(FontWeight.SemiBold, 20f, 28f, -0.24f)
    val SegTab = style(FontWeight.SemiBold, 17f, 24f, 0f)
    val LetterCardTitle = style(FontWeight.SemiBold, 17f, 24f, 0f)
    val LetterCardTime = style(FontWeight.Medium, 15f, 22f, 0.144f)
    val WidgetSub = style(FontWeight.Medium, 14f, 20f, 0.203f)
    val WidgetTitle = style(FontWeight.SemiBold, 18f, 26f, -0.0036f)
    val BarButton = style(FontWeight.SemiBold, 16f, 24f, 0.09f)
    val EmptyHeading = style(FontWeight.SemiBold, 22f, 30f, -0.427f)
    val EmptyBody14 = style(FontWeight.Medium, 14f, 20f, 0.203f)

    // M3 받은 편지 재생
    val Body1SemiBold = style(FontWeight.SemiBold, 16f, 24f, 0.0912f)
    val Label14Regular = style(FontWeight.Normal, 14f, 20.006f, 0.203f)
    val ChipButton = style(FontWeight.SemiBold, 17.111f, 24.45f, 0.2481f)
    val Label13Medium = style(FontWeight.Medium, 13f, 18.005f, 0.2522f)
}
