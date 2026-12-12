package com.todok.app.feature.letterbox

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.todok.app.core.designsystem.TodokColors
import com.todok.app.core.designsystem.TodokText
import com.todok.app.core.designsystem.verticalScrollbar

/** 줄 노트 본문: 글자 14 이지만 한 줄 높이를 줄 간격 43 으로 잡고 아래쪽에 맞춰, 글이 줄 위에 얹힌다 */
internal val LineNote = TodokText.Label14Regular.copy(
    lineHeight = 43.sp,
    lineHeightStyle = androidx.compose.ui.text.style.LineHeightStyle(
        alignment = androidx.compose.ui.text.style.LineHeightStyle.Alignment.Bottom,
        trim = androidx.compose.ui.text.style.LineHeightStyle.Trim.None,
    ),
)

private val ChipCoral = Color(0x99FED6CC) // Main_coral/100 60%

/**
 * 줄 노트 본문(높이 239): 첫 줄은 위에서 24, 줄 사이 43. 제목은 첫 줄 위에, 글은 줄 위에 얹힌다.
 * 글이 길어지면 이 칸 안에서만 스크롤되고 줄도 같이 움직인다.
 */
@Composable
internal fun NoteBody(title: String, body: String, modifier: Modifier = Modifier, height: androidx.compose.ui.unit.Dp = 239.dp) {
    val scroll = rememberScrollState()
    // 글이 길면 이 칸 안에서 스크롤되고, 오른쪽에 스크롤바가 나타나 어디까지 읽었는지 알려 준다
    Box(modifier.fillMaxWidth().height(height).verticalScrollbar(scroll, verticalPadding = 4.dp, endPadding = 0.dp)) {
        val lineColor = TodokColors.G3
        Column(
            Modifier.fillMaxSize().verticalScroll(scroll)
                .drawBehind {
                    var y = 24.5f.dp.toPx()
                    val bottom = maxOf(size.height, height.toPx()) + 1.dp.toPx()
                    while (y <= bottom) {
                        drawLine(lineColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.dp.toPx())
                        y += 43.dp.toPx()
                    }
                }
                .heightIn(min = height).padding(start = 10.dp),
        ) {
            Text(title, style = TodokText.Body1SemiBold, color = TodokColors.Ink, modifier = Modifier.width(214.dp).height(24.dp))
            Text(body, style = LineNote, color = TodokColors.G8, modifier = Modifier.width(214.dp).offset(y = (-2).dp))
        }
    }
}

/**
 * 편지 카드의 흰 부분(Card/Letter): 324 폭 · 테두리 #FFDDD0 · 모서리 18 · 안쪽 26/20.
 * 보낸 사람(동그란 사진 42 · 이름 · 시간) · 줄 노트 본문 · 아래에 신고 / 남은 시간 칩.
 * 받은 편지(M3)와 요청 상세(W1)가 같이 쓴다.
 */
@Composable
internal fun NoteSheet(
    avatar: Int,
    name: String,
    nameSuffix: String,
    sub: String,
    title: String,
    body: String,
    chip: String?,
    onReport: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val r18 = RoundedCornerShape(18.dp)
    Column(
        modifier.fillMaxWidth().clip(r18).background(Color.White).border(1.dp, TodokColors.CoralLight, r18)
            .padding(horizontal = 27.dp, vertical = 21.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            Image(painterResource(avatar), contentDescription = null, modifier = Modifier.size(42.dp).clip(CircleShape))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                // 별명이 길면 별명만 …으로 줄이고, " 님의 답변" 같은 뒤 글자는 그대로 보인다
                Row {
                    Text(name, style = TodokText.LetterCardTitle, color = TodokColors.Ink, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                    Text(nameSuffix, style = TodokText.LetterCardTitle, color = TodokColors.Ink, maxLines = 1, softWrap = false)
                }
                Text(sub, style = TodokText.TagSmall, color = TodokColors.G8, maxLines = 1)
            }
        }
        Spacer(Modifier.height(30.dp))
        NoteBody(title, body)
        Spacer(Modifier.height(30.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = androidx.compose.ui.Alignment.Bottom) {
            Text(
                "신고", style = TodokText.Hint12Regular, color = TodokColors.G5, maxLines = 1,
                modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(role = Role.Button, onClick = onReport),
            )
            if (chip != null) {
                Text(
                    chip, style = TodokText.Caption1Medium, color = TodokColors.CoralPrimary, maxLines = 1,
                    modifier = Modifier.clip(RoundedCornerShape(34.dp)).background(ChipCoral).padding(horizontal = 8.dp, vertical = 3.dp),
                )
            }
        }
    }
}
