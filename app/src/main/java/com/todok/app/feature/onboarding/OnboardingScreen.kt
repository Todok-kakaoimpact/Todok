package com.todok.app.feature.onboarding

import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.getValue
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.tween
import androidx.compose.ui.graphics.graphicsLayer
import kotlin.math.abs
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.todok.app.R
import com.todok.app.core.designsystem.NavBarScrim
import com.todok.app.core.designsystem.StatusBarIcons
import com.todok.app.core.designsystem.TodokColors
import com.todok.app.core.designsystem.TodokText
import kotlinx.coroutines.launch

/** 온보딩 한 장: 제목 두 줄 · 설명 · 캐릭터 그림 */
private class OnboardingPage(val title: String, val body: String, val image: Int)

private val Pages = listOf(
    OnboardingPage("얼굴을 몰라도\n목소리는 들을 수 있으니까", "다른 사람이 읽은 글을 골라 듣고, 좋았다면 응원을 남겨요.", R.drawable.onboarding_1),
    OnboardingPage("내가 고른 글을\n내 목소리로 읽어보는 시간", "서툴러도 괜찮아요. 녹음한 글을 익명으로 올려봐요.", R.drawable.onboarding_2),
    OnboardingPage("이 글을 읽어줄\n사람이 있을까요?", "듣고 싶은 글의 낭독이 아직 없다면, 글을 골라 요청해요.", R.drawable.onboarding_3),
)

private val OnboardingBase = Color(0xFFFFF8E9) // 배경 바탕(따뜻한 크림)

/**
 * S2 온보딩(3장). 피그마 412×955 프레임 그대로, 화면 높이 비율(955 기준)로 같이 키우고 줄인다.
 * 위: 뒤로가기(<)와 [건너뛰기] · 제목(y=130) · 설명 · 캐릭터(297×333, y=439) · 점 3개(y=825).
 * 옆으로 넘기거나 화면을 누르면 다음 장으로 가고, 마지막 장에서는 [시작하기]를 눌러야 [onFinish](그 장에서는 건너뛰기를 숨기고 화면을 눌러도 넘어가지 않는다).
 * 앞의 두 장에서 [건너뛰기]를 누르면 [시작하기]가 있는 마지막 장으로 간다.
 * 뒤로가기(<)와 시스템 뒤로 가기는 이전 장으로 가고, 첫 장에서는 앱을 나간다.
 */
@Composable
fun OnboardingScreen(onFinish: () -> Unit) {
    StatusBarIcons(light = false)
    val topInset = maxOf(44.dp, WindowInsets.statusBars.asPaddingValues().calculateTopPadding())
    val pager = rememberPagerState { Pages.size }
    val scope = rememberCoroutineScope()
    val isLast = pager.currentPage == Pages.lastIndex
    val dispatcher = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
    fun next() { if (pager.currentPage < Pages.lastIndex) scope.launch { pager.animateScrollToPage(pager.currentPage + 1, animationSpec = tween(520, easing = FastOutSlowInEasing)) } else onFinish() }
    fun back() { if (pager.currentPage > 0) scope.launch { pager.animateScrollToPage(pager.currentPage - 1, animationSpec = tween(520, easing = FastOutSlowInEasing)) } else dispatcher?.onBackPressed() }
    BackHandler(enabled = pager.currentPage > 0) { back() }

    BoxWithConstraints(
        Modifier.fillMaxSize().background(OnboardingBase)
            .background(Brush.verticalGradient(0.424f to OnboardingBase, 1f to TodokColors.CoralLight)),
    ) {
        val k = maxHeight.value / 955f
        val base = LocalDensity.current
        CompositionLocalProvider(LocalDensity provides Density(base.density * k, base.fontScale)) {
            Box(Modifier.fillMaxSize()) {
                // 화면 전체를 한 장씩 넘긴다. 첫 두 장은 어디를 눌러도 다음 장(눌림 효과는 없다). 마지막 장은 [시작하기] 버튼으로만 끝낸다.
                HorizontalPager(
                    state = pager, modifier = Modifier.fillMaxSize()
                        .clickable(enabled = !isLast, interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = ::next),
                ) { page ->
                    val p = Pages[page]
                    // 이 장이 화면 가운데에서 얼마나 벗어났는지 (-1 ~ 1). 넘기는 손가락을 따라 글자와 캐릭터가 서로 다른 속도로 움직인다.
                    val offset = (pager.currentPage - page) + pager.currentPageOffsetFraction
                    val fade = (1f - abs(offset) * 1.2f).coerceIn(0f, 1f)
                    val bob by rememberInfiniteTransition(label = "bob").animateFloat(
                        0f, 1f, infiniteRepeatable(tween(1800, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "bobY",
                    )
                    Box(Modifier.fillMaxSize()) {
                        Column(
                            Modifier.offset(y = 130.dp).fillMaxWidth()
                                .graphicsLayer { alpha = fade; translationX = offset * size.width * 0.25f; translationY = abs(offset) * 24.dp.toPx() },
                            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(24.dp),
                        ) {
                            Text(p.title, style = TodokText.DoneTitle, color = TodokColors.Ink, textAlign = TextAlign.Center)
                            Text(p.body, style = TodokText.Body1Medium, color = TodokColors.G6, textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 16.dp))
                        }
                        Image(
                            painterResource(p.image), contentDescription = null,
                            modifier = Modifier.align(Alignment.TopCenter).offset(y = 439.dp).size(297.dp, 333.dp)
                                .graphicsLayer {
                                    alpha = fade
                                    translationX = offset * size.width * 0.55f                // 글자보다 더 느리게 따라오며 들어온다
                                    translationY = -6.dp.toPx() * bob + abs(offset) * 36.dp.toPx() // 가만히 있을 때는 위아래로 살짝 둥실
                                    val sc = 1f - abs(offset) * 0.12f; scaleX = sc; scaleY = sc
                                },
                            contentScale = ContentScale.Fit,
                        )
                    }
                }
                // 점 3개: 지금 장은 코랄, 나머지는 회색. 화면 가운데에 맞춘다(피그마는 5 왼쪽이지만 가운데로 정했다).
                // 마지막 장에 [시작하기](y=825)가 생기므로, 점은 캐릭터(끝 y=772)와 버튼 사이(y=788)로 올려 모든 장에서 같은 자리에 둔다.
                Row(Modifier.align(Alignment.TopCenter).offset(y = 788.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    repeat(Pages.size) { i ->
                        val color by animateColorAsState(if (i == pager.currentPage) TodokColors.CoralPrimary else TodokColors.G4, label = "dot")
                        Box(Modifier.size(6.dp).clip(CircleShape).background(color))
                    }
                }
                // 마지막 장에만 나오는 [시작하기](피그마에 없는 추가): 코랄 버튼 362×58 · 모서리 16
                AnimatedVisibility(
                    visible = isLast, modifier = Modifier.align(Alignment.TopCenter).offset(y = 825.dp),
                    enter = fadeIn(), exit = fadeOut(),
                ) {
                    Box(
                        Modifier.width(362.dp).height(58.dp).clip(RoundedCornerShape(16.dp)).background(TodokColors.CoralPrimary)
                            .clickable(role = Role.Button, onClick = onFinish),
                        contentAlignment = Alignment.Center,
                    ) { Text("시작하기", style = TodokText.ButtonLarge, color = Color.White, maxLines = 1) }
                }
            }
        }
        // 위쪽 바는 상태바 바로 아래에 실제 크기 그대로: [<] ………… [건너뛰기]
        Row(
            Modifier.padding(top = topInset).fillMaxWidth().height(48.dp).padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(24.dp), contentAlignment = Alignment.Center) {
                Box(Modifier.requiredSize(40.dp).clip(CircleShape).clickable(role = Role.Button, onClickLabel = "이전", onClick = ::back))
                Image(painterResource(R.drawable.ic_chevron_left), contentDescription = "이전", colorFilter = ColorFilter.tint(TodokColors.G6))
            }
            // 마지막 장에서는 [시작하기]가 있으므로 건너뛰기를 숨긴다
            if (!isLast) Text(
                "건너뛰기", style = TodokText.Body1Medium, color = TodokColors.G6, maxLines = 1,
                // 건너뛰기: 온보딩을 끝내는 게 아니라 [시작하기]가 있는 마지막 장으로 간다
                modifier = Modifier.clip(RoundedCornerShape(12.dp)).clickable(role = Role.Button) { scope.launch { pager.animateScrollToPage(Pages.lastIndex, animationSpec = tween(520, easing = FastOutSlowInEasing)) } }.padding(horizontal = 4.dp, vertical = 6.dp),
            )
        }
        NavBarScrim() // 피그마 Navigation bar 의 회색 그라데이션
    }
}
