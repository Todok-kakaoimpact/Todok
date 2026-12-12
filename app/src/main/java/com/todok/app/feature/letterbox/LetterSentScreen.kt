package com.todok.app.feature.letterbox

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.todok.app.R
import com.todok.app.core.designsystem.NavBarScrim
import com.todok.app.core.designsystem.StatusBarIcons
import com.todok.app.core.designsystem.TodokColors
import com.todok.app.core.designsystem.TodokText

internal val SentTitle = TodokText.style(FontWeight.SemiBold, 28f, 38.024f, -0.661f)
internal val SentBody = TodokText.style(FontWeight.Medium, 14f, 20f, 0.203f)

/**
 * W4 보내기 완료. 568 폭 프레임 값을 1.379 로 나눠 412 폭 기준으로 옮겼고, 화면 높이 비율(955 기준)로 같이 키우고 줄인다.
 * 따뜻한 빛 배경 위에: 편지를 들고 달리는 새 캐릭터(267, y=177) · 제목(y=444) · 안내 두 줄 · [편지함으로](y=825).
 */
@Composable
fun LetterSentScreen(onHome: () -> Unit) {
    StatusBarIcons(light = false)
    BoxWithConstraints(Modifier.fillMaxSize().background(Color.White)) {
        Image(painterResource(R.drawable.bg_letter_sent), contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        val k = maxHeight.value / 955f
        val base = LocalDensity.current
        CompositionLocalProvider(LocalDensity provides Density(base.density * k, base.fontScale)) {
            Box(Modifier.fillMaxSize()) {
                Image(
                    painterResource(R.drawable.mascot_letter_sent), contentDescription = null,
                    modifier = Modifier.align(Alignment.TopCenter).offset(y = 177.dp).size(267.dp), contentScale = ContentScale.Crop,
                )
                Column(
                    Modifier.offset(y = 444.dp).fillMaxWidth().padding(horizontal = 35.dp),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text("편지를 보냈어요", style = SentTitle, color = TodokColors.Ink, textAlign = TextAlign.Center)
                    Text(
                        "운영팀이 확인한 뒤 상대 우체통에 도착해요.\n편지함 › 내 편지 관리에서 상태를 볼 수 있어요.",
                        style = SentBody, color = TodokColors.G5, textAlign = TextAlign.Center,
                    )
                }
                Spacer(Modifier.height(0.dp))
                Box(
                    Modifier.align(Alignment.TopCenter).offset(y = 825.dp).width(362.dp).height(58.dp)
                        .clip(RoundedCornerShape(16.dp)).background(TodokColors.CoralPrimary)
                        .clickable(role = Role.Button, onClick = onHome),
                    contentAlignment = Alignment.Center,
                ) { Text("편지함으로", style = TodokText.ButtonLarge, color = Color.White, maxLines = 1) }
            }
        }
        NavBarScrim() // 피그마 Navigation bar 의 회색 그라데이션
    }
}
