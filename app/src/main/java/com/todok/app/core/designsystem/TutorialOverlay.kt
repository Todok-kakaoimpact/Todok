package com.todok.app.core.designsystem

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp

/** 튜토리얼에서 밝게 보여 줄 버튼들의 화면 위치를 모아 둔다. 화면마다 하나씩 만든다. */
@Stable
class TutorialTargets {
    val rects = mutableStateMapOf<String, Rect>()
}

/** 이 버튼을 튜토리얼 대상으로 등록한다(화면에 그려진 위치를 계속 갱신). */
fun Modifier.tutorialTarget(targets: TutorialTargets, key: String): Modifier =
    onGloballyPositioned { targets.rects[key] = it.boundsInRoot() }

/** 튜토리얼 한 단계: 강조할 대상([key]) · 제목 · 설명 */
data class TutorialStep(val key: String, val title: String, val body: String)

/**
 * 단계별 튜토리얼: 화면을 어둡게 가리고 지금 단계의 버튼만 밝게 뚫어 보여 주며, 그 곁에 설명 말풍선을 띄운다.
 * 오른쪽 위 "건너뛰기"(또는 뒤로가기)로 언제든 끝낼 수 있다. 어두운 부분을 눌러도 아래 화면은 눌리지 않는다.
 */
@Composable
fun TutorialOverlay(
    targets: TutorialTargets,
    steps: List<TutorialStep>,
    lastLabel: String,
    onFinish: () -> Unit,
) {
    var index by remember { mutableIntStateOf(0) }
    var origin by remember { mutableStateOf(Offset.Zero) }
    val step = steps[index]
    val last = index == steps.lastIndex
    BackHandler(onBack = onFinish)

    Box(
        Modifier.fillMaxSize()
            .onGloballyPositioned { origin = it.positionInRoot() }
            .pointerInput(Unit) { detectTapGestures { } },
    ) {
        val rect = targets.rects[step.key]?.translate(-origin)
        Canvas(Modifier.fillMaxSize().graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }) {
            drawRect(Color(0xB8000000))
            if (rect != null) {
                val pad = 6.dp.toPx()
                val tl = Offset(rect.left - pad, rect.top - pad)
                val sz = Size(rect.width + pad * 2, rect.height + pad * 2)
                val r = CornerRadius(minOf(sz.height / 2f, 30.dp.toPx()))
                drawRoundRect(Color.Black, tl, sz, r, blendMode = BlendMode.Clear)
                drawRoundRect(Color.White, tl, sz, r, style = Stroke(2.dp.toPx()))
            }
        }

        Text(
            "건너뛰기", style = TodokText.Body2Medium, color = Color.White,
            modifier = Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(end = 8.dp, top = 4.dp)
                .clickable(role = Role.Button, onClick = onFinish).padding(horizontal = 14.dp, vertical = 12.dp),
        )

        if (rect != null) {
            Column(
                Modifier
                    .layout { measurable, c ->
                        val p = measurable.measure(c)
                        layout(c.maxWidth, c.maxHeight) {
                            val gap = 16.dp.roundToPx()
                            val pad = 6.dp.roundToPx()
                            val showBelow = rect.center.y < c.maxHeight / 2f
                            val y = if (showBelow) rect.bottom.toInt() + pad + gap else rect.top.toInt() - pad - gap - p.height
                            p.place(0, y.coerceIn(60.dp.roundToPx(), (c.maxHeight - p.height - 24.dp.roundToPx()).coerceAtLeast(60.dp.roundToPx())))
                        }
                    }
                    .padding(horizontal = 18.dp).fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp)).background(Color.White)
                    .padding(horizontal = 20.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text("${index + 1}/${steps.size}", style = TodokText.Caption1Medium, color = TodokColors.CoralPrimary)
                Text(step.title, style = TodokText.Headline1SemiBold, color = TodokColors.G8)
                Text(step.body, style = TodokText.Body2Medium, color = TodokColors.G6)
                Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.End) {
                    Text(
                        if (last) lastLabel else "다음", style = TodokText.Body2SemiBold, color = Color.White,
                        modifier = Modifier.clip(RoundedCornerShape(20.dp)).background(TodokColors.CoralPrimary)
                            .clickable(role = Role.Button) { if (last) onFinish() else index++ }
                            .padding(horizontal = 20.dp, vertical = 10.dp),
                    )
                }
            }
        }
    }
}
