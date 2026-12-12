package com.todok.app.feature.common

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.todok.app.core.designsystem.PrimaryButton
import com.todok.app.core.designsystem.ScreenPadding
import com.todok.app.core.designsystem.TodokColors
import com.todok.app.domain.model.ReactionType
import com.todok.app.domain.model.ReportReason

/** CM-02 응원 반응 선택: 정해진 긍정 반응 중 1개 (원탭, 자유 댓글 없음) */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReactionSheet(types: List<ReactionType>, onPick: (ReactionType) -> Unit, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = TodokColors.CardWhite) {
        Column(Modifier.padding(horizontal = ScreenPadding).padding(bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("낭독자에게 응원을 보내요", style = MaterialTheme.typography.titleMedium)
            Text("점수나 숫자 없이, 마음만 전해져요", style = MaterialTheme.typography.bodySmall, color = TodokColors.BrownSoft)
            types.forEach { t ->
                Row(
                    Modifier.fillMaxWidth().clickable { onPick(t) }.padding(vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(t.emoji, style = MaterialTheme.typography.titleLarge)
                    Text(t.label, style = MaterialTheme.typography.bodyLarge)
                }
                HorizontalDivider(color = TodokColors.Line)
            }
            TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.End)) { Text("건너뛰기", color = TodokColors.BrownSoft) }
        }
    }
}

/** CM-01 신고 사유 바텀시트: 정해진 사유 선택 (목소리 평가 사유 없음) */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportSheet(reasons: List<ReportReason>, onSubmit: (ReportReason) -> Unit, onDismiss: () -> Unit) {
    var selected by remember { mutableStateOf<ReportReason?>(null) }
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = TodokColors.CardWhite) {
        Column(Modifier.padding(horizontal = ScreenPadding).padding(bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("어떤 문제가 있나요?", style = MaterialTheme.typography.titleMedium)
            Text("신고하면 이 목소리는 나에게 바로 숨겨져요", style = MaterialTheme.typography.bodySmall, color = TodokColors.BrownSoft)
            Spacer(Modifier.height(8.dp))
            reasons.forEach { r ->
                Row(Modifier.fillMaxWidth().clickable { selected = r }, verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(selected = selected == r, onClick = { selected = r }, colors = RadioButtonDefaults.colors(selectedColor = TodokColors.Orange))
                    Text(r.label, style = MaterialTheme.typography.bodyMedium)
                }
            }
            Spacer(Modifier.height(12.dp))
            PrimaryButton("신고하기", onClick = { selected?.let(onSubmit) }, enabled = selected != null, container = TodokColors.Brown)
        }
    }
}
