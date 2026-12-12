package com.todok.app.core.designsystem

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.todok.app.R

/** 가입할 때 고르는 프로필 아이콘 색 5가지(피그마 Profile_bg): 기본(크림) · 코랄 · 노랑 · 연두 · 회색. iconId 는 이 목록의 번호. */
object ProfileIcons {
    val Colors = listOf(Color(0xFFFFF8E9), Color(0xFFFFDDD0), Color(0xFFFFF0B6), Color(0xFFEBF4D3), Color(0xFFDEDCDA))
    const val DEFAULT_ID = 1 // 코랄
}

/**
 * 프로필 아이콘: 고른 색 배경 동그라미 + 새 캐릭터. 피그마 160 크기(캐릭터 144, 왼쪽 2.5 · 위 19.5, 테두리 1.5 #898683)를 [size]에 맞춰 줄인다.
 */
@Composable
fun ProfileAvatar(iconId: Int, size: Dp, modifier: Modifier = Modifier) {
    val r = size.value / 160f
    Box(
        modifier.size(size).clip(CircleShape).background(ProfileIcons.Colors[iconId.coerceIn(0, ProfileIcons.Colors.lastIndex)])
            .border((1.5f * r).dp, Color(0xFF898683), CircleShape),
    ) {
        Image(
            painterResource(R.drawable.profile_char), contentDescription = null,
            modifier = Modifier.offset(x = (2.5f * r).dp, y = (19.5f * r).dp).size((144f * r).dp), contentScale = ContentScale.Crop,
        )
    }
}
