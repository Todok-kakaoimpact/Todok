package com.todok.app.core.designsystem

import androidx.compose.foundation.Image
import coil.compose.AsyncImage
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.todok.app.R

/**
 * 우표 이미지(디자인팀 "Stamp Design" 5종). 우표 id(s1~s5) → 그림. 아직 그림이 없는 id 는 null.
 * 새 우표가 생기면 이 목록에 추가한다.
 */
fun stampDrawable(stampId: String?): Int? = when (stampId) {
    "s1" -> R.drawable.stamp_1 // 하트
    "s2" -> R.drawable.stamp_2 // 파랑(쏟아지는 비)
    "s3" -> R.drawable.stamp_3 // 주황(검)
    "s4" -> R.drawable.stamp_4 // 노랑(선글라스)
    "s5" -> R.drawable.stamp_5 // 초록(말풍선)
    else -> null
}

/**
 * 서버 우표(id 는 UUID)를 앱이 가진 우표 그림(s1~s5)에 이어 주는 표.
 * 서버가 편지에 우표 id 만 주므로, /stamps 목록(정렬 순서)에서 몇 번째인지로 그림을 고른다.
 * 목록을 아직 못 받았거나 그림이 없는 우표는 서버가 준 이미지 주소를 그대로 쓴다.
 */
object StampCatalog {
    @Volatile private var order: List<String> = emptyList()
    val loaded: Boolean get() = order.isNotEmpty()

    fun set(idsInOrder: List<String>) { order = idsInOrder }

    fun key(stampId: String?, imageUrl: String?): String {
        val idx = stampId?.let { order.indexOf(it) } ?: -1
        if (idx in 0..4) return "s${idx + 1}"
        return imageUrl?.takeIf { it.isNotBlank() } ?: stampId.orEmpty()
    }
}

/**
 * 우표를 그린다. 그림이 있으면 그 우표를, 없으면(우표 정보가 없는 요청 카드 등) 노란 자리표시를 그린다.
 * 우표 그림은 가로:세로 약 0.77 이라 주어진 칸 안에 비율을 지켜 담는다.
 */
@Composable
fun StampArt(stampId: String?, modifier: Modifier, contentDescription: String? = null) {
    val res = stampDrawable(stampId)
    // 서버 연동: 우표 키가 이미지 주소("https://…" 등)면 그 이미지를 불러와 그린다
    if (stampId != null && "://" in stampId) {
        AsyncImage(model = stampId, contentDescription = contentDescription, modifier = modifier, contentScale = ContentScale.Fit)
    } else if (res != null) {
        Image(painterResource(res), contentDescription = contentDescription, modifier = modifier, contentScale = ContentScale.Fit)
    } else {
        val shape = RoundedCornerShape(4.dp)
        Box(modifier.clip(shape).background(Color(0xFFFFF0B6)).border(1.dp, Color(0xFFFFE28A), shape))
    }
}
