package com.todok.app.core.designsystem

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat

/**
 * 피그마 "Modal": 딤(#2B2B2B 50%) 위 가운데 흰 카드. 가로 320 · 모서리 16 ·
 * 제목 Headline1/SemiBold · 본문 Body2/Medium · 버튼 둘(높이 44, 알약형).
 * 왼쪽은 흰 바탕 보조 버튼, 오른쪽은 코랄(#FF7D5E) 주 버튼.
 */
@Composable
fun TodokModal(
    title: String,
    body: String,
    /** null 이면 확인 버튼 하나만 보인다(안내만 하는 팝업) */
    dismissText: String?,
    confirmText: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
    /** true 면 화면 가운데에 놓는다(피그마에서 가운데 정렬인 모달). 기본은 위에서 390 지점 */
    centered: Boolean = false,
    /** 바깥을 누르거나 뒤로 가기를 눌렀을 때(기본은 왼쪽 버튼과 같다) */
    onOutside: () -> Unit = onDismiss,
) {
    Dialog(
        onDismissRequest = onOutside,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        // 기본 딤을 끄고 피그마 딤 색(Overlay/Dim)을 직접 깐다
        (LocalView.current.parent as? DialogWindowProvider)?.window?.setDimAmount(0f)
        val noRipple = remember { MutableInteractionSource() }
        BoxWithConstraints(
            Modifier.fillMaxSize().background(TodokColors.DimOverlay)
                .clickable(interactionSource = noRipple, indication = null, onClick = onOutside),
            contentAlignment = if (centered) Alignment.Center else Alignment.TopCenter,
        ) {
            // 피그마 모달은 화면 정중앙이 아니라 위에서 390 (프레임 높이 955 기준) 지점에 놓여 있다
            val top = if (centered) 0.dp else 390.dp * (maxHeight.value / 955f)
            Column(
                Modifier.padding(top = top).width(320.dp)
                    .figmaShadow(RoundedCornerShape(16.dp), blur = 9.dp, color = Color(0x0F000000), offsetY = 2.dp)
                    .clip(RoundedCornerShape(16.dp)).background(Color.White)
                    .clickable(interactionSource = noRipple, indication = null, onClick = {})
                    .padding(start = 13.dp, end = 13.dp, top = 24.dp, bottom = 20.dp), // 안쪽 내용 폭 294
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(title, style = TodokText.Headline1SemiBold, color = TodokColors.G8, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                Column(Modifier.padding(top = 12.dp)) {
                    Text(body, style = TodokText.Body2Medium, color = TodokColors.G6, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                }
                Row(Modifier.padding(top = 28.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (dismissText != null) ModalButton(dismissText, Color.White, TodokColors.G2, TodokColors.G5, onDismiss, Modifier.weight(1f))
                    ModalButton(confirmText, TodokColors.CoralPrimary, TodokColors.CoralPrimary, Color.White, onConfirm, Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun ModalButton(text: String, container: Color, border: Color, content: Color, onClick: () -> Unit, modifier: Modifier) {
    val shape = RoundedCornerShape(60.dp)
    Box(
        modifier.height(44.dp).clip(shape).background(container)
            .border(1.dp, border, shape)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = TodokText.Body2SemiBold, color = content, maxLines = 1)
    }
}

/** 상태바 아이콘 색: light=true 면 흰 아이콘(어두운 배경 위), false 면 어두운 아이콘. 화면을 떠나면 원래대로 되돌린다. */
@Composable
fun StatusBarIcons(light: Boolean) {
    val view = LocalView.current
    if (view.isInEditMode) return
    DisposableEffect(light) {
        val window = view.context.findActivity()?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        val previous = controller?.isAppearanceLightStatusBars
        controller?.isAppearanceLightStatusBars = !light
        onDispose { if (controller != null && previous != null) controller.isAppearanceLightStatusBars = previous }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
