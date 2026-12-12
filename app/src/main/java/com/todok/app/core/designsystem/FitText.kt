package com.todok.app.core.designsystem

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.TextUnitType
import androidx.compose.ui.unit.isSpecified

/**
 * 제목이 칸을 넘으면 글자 크기를 줄여 [maxLines] 줄 안에 맞춘다(최소 [minSp]).
 * [shrinkWhenWrapped] 가 true 면 두 줄 이상으로 넘어가는 순간 한 번 더 줄여, 한 줄일 때보다 세로로 너무 길어지지 않게 한다.
 */
@Composable
fun FitText(
    text: String,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
    maxLines: Int = 1,
    textAlign: TextAlign? = null,
    minSp: Float = 11f,
    shrinkWhenWrapped: Boolean = false,
) {
    val base = style.fontSize.value
    var size by remember(text, base) { mutableFloatStateOf(base) }
    var wrapShrunk by remember(text, base) { mutableStateOf(false) }
    val ratio = if (style.lineHeight.isSpecified && base > 0f) style.lineHeight.value / base else 1.3f
    Text(
        text,
        style = style.copy(fontSize = TextUnit(size, TextUnitType.Sp), lineHeight = TextUnit(size * ratio, TextUnitType.Sp)),
        color = color, maxLines = maxLines, overflow = TextOverflow.Clip, textAlign = textAlign,
        modifier = modifier,
        onTextLayout = { r ->
            if (r.hasVisualOverflow && size > minSp) size = (size * 0.92f).coerceAtLeast(minSp)
            else if (shrinkWhenWrapped && !wrapShrunk && r.lineCount >= 2) { wrapShrunk = true; size = (size * 0.86f).coerceAtLeast(minSp) }
        },
    )
}
