package com.todok.app.feature.onboarding

import com.todok.app.core.ui.DEBUG_PANELS
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.todok.app.BuildConfig
import com.todok.app.R
import com.todok.app.core.designsystem.NavBarScrim
import com.todok.app.core.designsystem.StatusBarIcons
import com.todok.app.core.designsystem.TodokColors
import com.todok.app.core.designsystem.TodokModal
import com.todok.app.core.designsystem.TodokText

private val LoginBase = Color(0xFFFFF8E9) // 배경 바탕(따뜻한 크림, 온보딩과 같다)
private val KakaoText = Color(0xD9000000) // 카카오 버튼 글자: 검정 85%

/**
 * S3 카카오 로그인(+ D1 로그인 실패 팝업). 피그마 412×955 프레임 그대로, 화면 높이 비율(955 기준)로 같이 키우고 줄인다.
 * 위: 뒤로가기(<) · 기뻐하는 새(297×333, y=144) · 제목(y=512) · 설명 · 아래: [카카오로 시작하기](y=781) + "만 14세 이상만 가입할 수 있어요".
 * 가운데 정렬은 화면 가운데 기준으로 둔다(높이 비율로만 키우므로 왼쪽 기준 좌표는 폭이 넓은 기종에서 쏠린다).
 * [loginFailed] 가 true 면 "로그인하지 못했어요" 팝업을 띄우고, [확인]을 누르면 [onFailedDismiss].
 */
@Composable
fun LoginScreen(
    onBack: () -> Unit,
    onKakaoLogin: () -> Unit,
    loginFailed: Boolean = false,
    onFailedDismiss: () -> Unit = {},
) {
    StatusBarIcons(light = false)
    val topInset = maxOf(44.dp, WindowInsets.statusBars.asPaddingValues().calculateTopPadding())
    // 디버그 빌드 전용 시연: 로그인 실패 팝업(D1)을 바로 볼 수 있게 한다
    var demoFailed by rememberSaveable { mutableStateOf(false) }
    BoxWithConstraints(
        Modifier.fillMaxSize().background(LoginBase)
            .background(Brush.verticalGradient(0.424f to LoginBase, 1f to TodokColors.CoralLight)),
    ) {
        val k = maxHeight.value / 955f
        val base = LocalDensity.current
        CompositionLocalProvider(LocalDensity provides Density(base.density * k, base.fontScale)) {
            Box(Modifier.fillMaxSize()) {
                Image(
                    painterResource(R.drawable.mascot_login), contentDescription = null,
                    modifier = Modifier.align(Alignment.TopCenter).offset(x = (-1.5).dp, y = 144.dp).size(297.dp, 333.dp), contentScale = ContentScale.Crop,
                )
                Column(
                    Modifier.offset(y = 512.dp).fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(25.dp),
                ) {
                    Text("마음을 두드리는 서툰 목소리,\n토독에서 시작해 보세요.", style = TodokText.DoneTitle, color = TodokColors.Ink, textAlign = TextAlign.Center)
                    Text(
                        "가입하면 세상에 하나뿐인 목소리들을 만날 수 있어요.", style = TodokText.Body1Medium, color = TodokColors.G6,
                        textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 16.dp),
                    )
                }
                Column(
                    Modifier.align(Alignment.TopCenter).offset(y = 781.dp), horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    // 카카오 로그인 버튼: 카카오 노랑 · 362×58 · 모서리 16 · 로고 18 + 글자(좌우 20)
                    Row(
                        Modifier.width(362.dp).height(58.dp).clip(RoundedCornerShape(16.dp)).background(TodokColors.KakaoYellow)
                            .clickable(role = Role.Button, onClick = onKakaoLogin).padding(horizontal = 14.dp),
                        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Image(painterResource(R.drawable.ic_kakao_logo), contentDescription = null, modifier = Modifier.size(18.dp))
                        Text(
                            "카카오로 시작하기", style = TodokText.ButtonLarge, color = KakaoText, maxLines = 1,
                            modifier = Modifier.padding(horizontal = 20.dp),
                        )
                    }
                    Text("만 14세 이상만 가입할 수 있어요", style = TodokText.Caption1Medium, color = Color(0xFF8C7468), maxLines = 1)
                }
            }
        }
        // 뒤로가기(<)는 상태바 바로 아래에 실제 크기 그대로
        Row(Modifier.padding(top = topInset).fillMaxWidth().height(48.dp).padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(24.dp), contentAlignment = Alignment.Center) {
                Box(Modifier.requiredSize(40.dp).clip(CircleShape).clickable(role = Role.Button, onClickLabel = "뒤로", onClick = onBack))
                Image(painterResource(R.drawable.ic_chevron_left), contentDescription = "뒤로", colorFilter = ColorFilter.tint(TodokColors.G6))
            }
        }
        if (DEBUG_PANELS) {
            Text(
                "로그인 실패 보기", style = TodokText.Hint12Regular, color = Color(0xFF333333), maxLines = 1,
                modifier = Modifier.align(Alignment.TopCenter).padding(top = 94.dp).clip(RoundedCornerShape(12.dp))
                    .background(Color(0xCCFFFFFF)).clickable { demoFailed = true }.padding(horizontal = 9.dp, vertical = 3.dp),
            )
        }
        NavBarScrim() // 피그마 Navigation bar 의 회색 그라데이션
    }
    if (loginFailed || demoFailed) TodokModal(
        title = "로그인하지 못했어요",
        body = "로그인이 취소되었거나 연결이 불안정해요.\n잠시 후 다시 시도해 주세요.",
        dismissText = null, confirmText = "확인",
        onDismiss = { demoFailed = false; onFailedDismiss() }, onConfirm = { demoFailed = false; onFailedDismiss() },
    )
}
