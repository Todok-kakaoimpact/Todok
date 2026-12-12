package com.todok.app.core.designsystem

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** 하단 탭(GNB) 한 칸 */
data class GnbItem(
    val label: String,
    @DrawableRes val icon: Int,
    val selected: Boolean,
    val onClick: () -> Unit,
)

object Gnb {
    /** 피그마 GNB 흰 판이 시스템 내비게이션 바 위로 보이는 높이 (851 − 766) */
    val VisibleHeight: Dp = 85.dp
}

/** GNB 전체 높이 = 보이는 높이 + 시스템 내비게이션 바(제스처 영역) 높이 */
@Composable
fun gnbTotalHeight(): Dp =
    Gnb.VisibleHeight + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

/**
 * 하단 탭. 피그마 "GNB": 흰 판 · 위쪽 모서리 30 · 테두리 1.138(#E9E9E9) · 위로 번지는 그림자.
 * 아이콘 23 · 라벨 Caption1, 선택 #FFB4A2 / 비선택 #BAB8B5.
 */
@Composable
fun TodokBottomBar(items: List<GnbItem>, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp)
    // 피그마 그림자: 0 -3 37.5 rgba(0,0,0,.15) (위쪽으로 번짐)
    Box(modifier.fillMaxWidth().height(gnbTotalHeight()).figmaShadow(shape, blur = 37.5.dp, color = Color(0x26000000), offsetY = (-3).dp)) {
        Surface(
            modifier = Modifier.fillMaxWidth().height(gnbTotalHeight()),
            shape = shape,
            color = Color.White,
            border = BorderStroke(1.138.dp, TodokColors.Gray100),
        ) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 56.dp).padding(top = 17.86.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                items.forEach { GnbTab(it) }
            }
        }
    }
}

@Composable
private fun GnbTab(item: GnbItem) {
    val color = if (item.selected) TodokColors.CoralSecondary else TodokColors.G4
    // 누름 효과는 네모가 아니라 원 모양: 아이콘 + 글자를 감싸는 지름 60 의 원이 눌림을 받는다(레이아웃 크기 54×46 은 그대로).
    Box(Modifier.width(54.dp).height(46.dp), contentAlignment = Alignment.Center) {
        Box(
            Modifier.requiredSize(60.dp).clip(CircleShape)
                .clickable(role = Role.Tab, onClickLabel = item.label, onClick = item.onClick),
        )
        Column(
            Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Image(painterResource(item.icon), contentDescription = null, colorFilter = ColorFilter.tint(color))
            Text(item.label, style = TodokText.Caption1Medium, color = color, maxLines = 1)
        }
    }
}
