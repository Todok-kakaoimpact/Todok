package com.todok.app.core.designsystem

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** 화면 기본 좌우 여백 */
val ScreenPadding = 20.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TodokTopBar(title: String, onBack: (() -> Unit)? = null, actions: @Composable RowScope.() -> Unit = {}) {
    TopAppBar(
        title = { Text(title, style = MaterialTheme.typography.titleMedium) },
        navigationIcon = {
            if (onBack != null) IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "뒤로 가기")
            }
        },
        actions = actions,
        colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
    )
}

@Composable
fun PrimaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, container: Color = TodokColors.Orange, content: Color = Color.White) {
    Button(
        onClick = onClick, enabled = enabled,
        modifier = modifier.fillMaxWidth().heightIn(min = 52.dp),
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(containerColor = container, contentColor = content, disabledContainerColor = TodokColors.Line, disabledContentColor = TodokColors.BrownSoft),
    ) { Text(text, style = MaterialTheme.typography.labelLarge) }
}

@Composable
fun SecondaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    OutlinedButton(
        onClick = onClick, enabled = enabled,
        modifier = modifier.fillMaxWidth().heightIn(min = 52.dp),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, TodokColors.Line),
        colors = ButtonDefaults.outlinedButtonColors(containerColor = Color.White, contentColor = TodokColors.Brown),
    ) { Text(text, style = MaterialTheme.typography.labelLarge) }
}

@Composable
fun TodokCard(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, color: Color = TodokColors.CardWhite, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    val base = modifier.fillMaxWidth().clip(shape).background(color).let {
        if (onClick != null) it.clickable(role = Role.Button, onClick = onClick) else it
    }
    Column(base.padding(16.dp), content = content)
}

@Composable
fun TodokChip(label: String, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(50)
    Text(
        label,
        style = MaterialTheme.typography.labelMedium,
        color = if (selected) Color.White else TodokColors.Brown,
        modifier = Modifier.clip(shape)
            .background(if (selected) TodokColors.Orange else Color.White)
            .clickable(role = Role.Tab, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
    )
}

/** 캐릭터 자리표시자. 디자인팀 캐릭터 에셋이 오면 Image 로 교체 */
@Composable
fun Mascot(modifier: Modifier = Modifier, size: Dp = 120.dp, emoji: String = "🦔") {
    Box(modifier.size(size).clip(CircleShape).background(TodokColors.Peach), contentAlignment = Alignment.Center) {
        Text(emoji, fontSize = (size.value * 0.5f).sp)
    }
}

@Composable
fun EmptyState(message: String, modifier: Modifier = Modifier, emoji: String = "🌙") {
    Column(modifier.fillMaxWidth().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Mascot(size = 88.dp, emoji = emoji)
        Text(message, style = MaterialTheme.typography.bodyMedium, color = TodokColors.BrownSoft, textAlign = TextAlign.Center)
    }
}

@Composable
fun LoadingBox(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().padding(48.dp), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(color = TodokColors.Orange)
    }
}

@Composable
fun ErrorBox(message: String, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(message, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
        SecondaryButton("다시 시도", onRetry, Modifier.width(160.dp))
    }
}

@Composable
fun ConfirmDialog(
    message: String,
    confirmText: String = "확인",
    dismissText: String? = "취소",
    title: String? = null,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = TodokColors.CardWhite,
        title = title?.let { { Text(it) } },
        text = { Text(message) },
        confirmButton = { TextButton(onClick = onConfirm) { Text(confirmText, color = TodokColors.Orange) } },
        dismissButton = dismissText?.let { { TextButton(onClick = onDismiss) { Text(it, color = TodokColors.BrownSoft) } } },
    )
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(text, style = MaterialTheme.typography.titleMedium, modifier = modifier.padding(vertical = 8.dp))
}

/** 상태 뱃지 (확인 중 · 공개 중 · 내림 …) */
@Composable
fun StatusBadge(text: String, color: Color = TodokColors.Orange) {
    Text(
        text, style = MaterialTheme.typography.bodySmall, color = color,
        modifier = Modifier.clip(RoundedCornerShape(50)).background(color.copy(alpha = 0.12f)).padding(horizontal = 10.dp, vertical = 4.dp),
    )
}
