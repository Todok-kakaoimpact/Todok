package com.todok.app.feature.home

import androidx.compose.foundation.layout.imePadding
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.border
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.todok.app.R
import com.todok.app.core.designsystem.TodokColors
import com.todok.app.core.designsystem.TodokText
import com.todok.app.domain.model.ReactionType
import com.todok.app.domain.model.ReportReason

/*
 * 청취 화면 바텀시트 3종 (피그마 L3 응원 · L4 신고 사유 · L5 신고 완료). 628 폭 프레임 값을 1.5252 로 나눠 옮겼다.
 * 공통: 흰 바탕, 위쪽 모서리 28, 맨 위 손잡이(#E6D5C3), 뒤는 딤(#2B2B2B 50%).
 */

private val SheetShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
private val HandleColor = Color(0xFFE6D5C3)

/** 응원 종류 코드 → 피그마 아이콘 */
@DrawableRes
private fun reactionIcon(code: String) = when (code) {
    "WARM" -> R.drawable.ic_react_heart              // 목소리가 따뜻해요
    "STRENGTH", "CHEER" -> R.drawable.ic_react_flame // 덕분에 힘이 났어요
    "SLOW", "COMFORT" -> R.drawable.ic_react_hand    // 위로가 됐어요
    else -> R.drawable.ic_react_smile                // 또 듣고 싶어요(REPLAY) 등
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ListenSheet(onDismiss: () -> Unit, handleTop: Int, handleHeight: Int, content: @Composable () -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = SheetShape,
        containerColor = Color.White,
        scrimColor = TodokColors.DimOverlay,
        tonalElevation = 0.dp,
        dragHandle = {
            Box(
                Modifier.padding(top = handleTop.dp).size(40.dp, handleHeight.dp)
                    .clip(RoundedCornerShape(3.dp)).background(HandleColor),
            )
        },
    ) {
        // 기타 사유를 적을 때 키보드가 올라오면 시트 내용이 키보드 위로 밀려 올라오게 한다
        Column(Modifier.imePadding()) {
            content()
            Spacer(Modifier.windowInsetsPadding(WindowInsets.navigationBars).height(24.dp))
        }
    }
}

/** L3 응원 반응: 제목 · 설명 · 네 가지 응원(아이콘 + 문구). 하나를 누르면 바로 보낸다. */
@Composable
fun ListenReactionSheet(
    types: List<ReactionType>, onPick: (ReactionType) -> Unit, onDismiss: () -> Unit,
    title: String = "낭독자에게 응원을 보내요", sub: String = "편지처럼 조용히 전해져요",
) {
    ListenSheet(onDismiss, handleTop = 9, handleHeight = 5) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 23.4.dp)) {
            Spacer(Modifier.height(32.dp))
            Text(title, style = TodokText.SectionTitle, color = Color.Black)
            Spacer(Modifier.height(5.dp))
            Text(sub, style = TodokText.SheetSub, color = TodokColors.G6, modifier = Modifier.padding(start = 1.dp))
            Spacer(Modifier.height(27.dp))
            types.forEach { t ->
                Row(
                    Modifier.fillMaxWidth().height(52.2.dp).clip(RoundedCornerShape(12.dp))
                        .clickable(role = Role.Button, onClickLabel = t.label) { onPick(t) }
                        .padding(start = 6.6.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Box(Modifier.width(24.dp).height(24.dp), contentAlignment = Alignment.Center) {
                        Image(painterResource(reactionIcon(t.code)), contentDescription = null)
                    }
                    Spacer(Modifier.width(13.4.dp))
                    Text(t.label, style = TodokText.SheetItem, color = Color.Black, modifier = Modifier.height(24.dp))
                }
            }
        }
    }
}

/** L4 신고 사유: 제목 · 설명 · 라디오 6개 · [신고하기]. 사유를 고르기 전에는 버튼이 흐리다. */
@Composable
fun ListenReportSheet(reasons: List<ReportReason>, onSubmit: (ReportReason, String?) -> Unit, onDismiss: () -> Unit) {
    var selected by remember { mutableStateOf<ReportReason?>(null) }
    var note by remember { mutableStateOf("") }
    // 서버의 "기타" 코드는 ETC (목 데이터는 OTHER). 둘 다 짧게 적는 칸을 보여 준다.
    val isOther = selected?.code == "ETC" || selected?.code == "OTHER"
    // 기타를 골랐으면 사유를 한 글자 이상 적어야 보낼 수 있다
    val canSubmit = selected != null && (!isOther || note.isNotBlank())
    ListenSheet(onDismiss, handleTop = 17, handleHeight = 7) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 25.dp)) {
            Spacer(Modifier.height(26.dp))
            Text("어떤 문제가 있나요?", style = TodokText.ReportTitle, color = Color.Black, modifier = Modifier.padding(start = 0.dp))
            Spacer(Modifier.height(4.dp))
            Text("신고하면 나에게만 이 콘텐츠가 숨겨져요", style = TodokText.SheetSub, color = TodokColors.G6)
            Spacer(Modifier.height(26.dp))
            reasons.forEach { r ->
                Row(
                    Modifier.fillMaxWidth().height(46.dp).clip(RoundedCornerShape(12.dp))
                        .clickable(role = Role.RadioButton) { selected = r },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioDot(selected == r)
                    Spacer(Modifier.width(12.dp))
                    Text(r.label, style = TodokText.SheetItem, color = Color.Black)
                }
            }
            if (isOther) {
                Spacer(Modifier.height(6.dp))
                NoteField(note, { note = it.take(NOTE_MAX) })
            }
            Spacer(Modifier.height(24.dp))
            Box(
                Modifier.fillMaxWidth().height(58.dp).alpha(if (canSubmit) 1f else 0.45f)
                    .clip(RoundedCornerShape(16.dp)).background(TodokColors.CoralPrimary)
                    .clickable(role = Role.Button, enabled = canSubmit) { selected?.let { onSubmit(it, if (isOther) note.trim() else null) } },
                contentAlignment = Alignment.Center,
            ) {
                Text("신고하기", style = TodokText.SheetButton, color = Color.White)
            }
        }
    }
}

private const val NOTE_MAX = 60

/** 기타 사유를 짧게 적는 칸: 모서리 12 · 테두리 #E6D5C3 · 최대 60자, 오른쪽 아래에 글자 수 */
@Composable
private fun NoteField(value: String, onChange: (String) -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    Box(Modifier.fillMaxWidth().height(84.dp).clip(shape).background(Color.White).border(1.dp, HandleColor, shape).padding(14.dp)) {
        BasicTextField(
            value = value, onValueChange = onChange,
            textStyle = TodokText.SheetItem.copy(color = Color.Black),
            cursorBrush = SolidColor(TodokColors.CoralPrimary),
            modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
            decorationBox = { inner ->
                if (value.isEmpty()) Text("어떤 점이 문제였는지 짧게 적어 주세요", style = TodokText.SheetSub, color = TodokColors.G4)
                inner()
            },
        )
        Text("${value.length}/$NOTE_MAX", style = TodokText.SheetSub, color = TodokColors.G4, modifier = Modifier.align(Alignment.BottomEnd))
    }
}

/** 라디오 동그라미: 안 고르면 베이지 테두리(#C9B5A3) 20×20, 고르면 코랄 테두리 + 안쪽 코랄 점 */
@Composable
private fun RadioDot(on: Boolean) {
    Canvas(Modifier.size(20.dp)) {
        val stroke = 1.5.dp.toPx()
        drawCircle(
            color = if (on) TodokColors.CoralPrimary else Color(0xFFC9B5A3),
            radius = (size.minDimension - stroke) / 2f, center = Offset(size.width / 2, size.height / 2),
            style = Stroke(width = stroke),
        )
        if (on) drawCircle(TodokColors.CoralPrimary, radius = 5.dp.toPx(), center = Offset(size.width / 2, size.height / 2))
    }
}

/** L5 신고 완료: 접수 안내 + [돌아가기] */
@Composable
fun ListenReportDoneSheet(onBack: () -> Unit) {
    ListenSheet(onBack, handleTop = 9, handleHeight = 5) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 25.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(Modifier.height(28.dp))
            Text("신고가 접수됐어요", style = TodokText.ReportDoneTitle, color = Color.Black, textAlign = TextAlign.Center)
            Spacer(Modifier.height(2.dp))
            Text("이 목소리는 더이상 보이지 않아요.", style = TodokText.ReportDoneBody, color = TodokColors.G6, textAlign = TextAlign.Center)
            Spacer(Modifier.height(32.dp))
            Box(
                Modifier.fillMaxWidth().height(58.dp).clip(RoundedCornerShape(16.dp)).background(TodokColors.CoralPrimary)
                    .clickable(role = Role.Button, onClick = onBack),
                contentAlignment = Alignment.Center,
            ) {
                Text("돌아가기", style = TodokText.SheetButton, color = Color.White)
            }
        }
    }
}
