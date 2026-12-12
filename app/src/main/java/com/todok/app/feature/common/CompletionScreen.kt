package com.todok.app.feature.common

import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.todok.app.core.designsystem.Mascot
import com.todok.app.core.designsystem.PrimaryButton
import com.todok.app.core.designsystem.ScreenPadding
import com.todok.app.core.designsystem.TodokColors

/** 업로드 완료 · 편지 보냄 · 요청 제출 완료 등 "끝났어요" 안내 화면 공통 틀 (HM-13 · LT-23 · LT-31) */
@Composable
fun CompletionScreen(title: String, message: String, buttonText: String, onConfirm: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(ScreenPadding).systemBarsPadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Mascot(size = 160.dp)
            Spacer(Modifier.height(24.dp))
            Text(title, style = MaterialTheme.typography.headlineMedium)
            Spacer(Modifier.height(8.dp))
            Text(message, style = MaterialTheme.typography.bodyMedium, color = TodokColors.BrownSoft, textAlign = TextAlign.Center)
        }
        PrimaryButton(buttonText, onConfirm)
    }
}
