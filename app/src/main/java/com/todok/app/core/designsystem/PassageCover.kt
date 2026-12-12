package com.todok.app.core.designsystem

import com.todok.app.R
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import com.todok.app.domain.model.Passage

/**
 * 글 표지. 모든 사용자에게 같은 순서로 정해진다.
 * 1) 서버가 준 표지 주소(coverImageUrl)가 있으면 그 그림
 * 2) 주소가 없거나 불러오지 못하면(만료·네트워크 오류) 앱에 들어 있는 그림(서시·풀꽃·어린왕자·데미안)
 * 3) 그것도 없으면 앱이 직접 그리는 기본 표지(연한 배경 + 제목 첫 글자)
 * 기본 표지는 앱 안에서 그리므로 네트워크가 없어도 항상 나오고, 카드 크기가 늘 같게 유지된다.
 */
@Composable
fun PassageCover(p: Passage, width: Dp, height: Dp, modifier: Modifier = Modifier) {
    val box = modifier.size(width, height).clip(RoundedCornerShape(8.dp))
    val alignment = BiasAlignment(0f, p.coverBias)

    @Composable
    fun Fallback() {
        if (p.coverRes != null) {
            Image(painterResource(p.coverRes), contentDescription = null, modifier = box, contentScale = ContentScale.Crop, alignment = alignment)
        } else {
            DefaultCover(p.title, box, height)
        }
    }

    if (!p.coverUrl.isNullOrBlank()) {
        SubcomposeAsyncImage(
            model = p.coverUrl, contentDescription = null, modifier = box,
            contentScale = ContentScale.Crop, alignment = alignment,
            loading = { Fallback() }, error = { Fallback() },
        )
    } else {
        Fallback()
    }
}

/** 기본 표지: 연한 코랄 배경 위에 책 읽는 토독이 캐릭터(피그마 Character 3D). 표지가 없거나 불러오지 못할 때 모두 이 모습이다. */
@Composable
private fun DefaultCover(title: String, modifier: Modifier, height: Dp) {
    Box(modifier.background(TodokColors.CoralLight), contentAlignment = Alignment.BottomCenter) {
        Image(
            painterResource(R.drawable.cover_default_character), contentDescription = null,
            modifier = Modifier.fillMaxWidth(), contentScale = ContentScale.FillWidth,
        )
    }
}

/** 표지를 그릴 수 있는지. 이제 기본 표지가 있어 항상 true 이지만, 호출하는 쪽 코드가 그대로 동작하도록 남겨 둔다. */
val Passage.hasCover: Boolean get() = true
