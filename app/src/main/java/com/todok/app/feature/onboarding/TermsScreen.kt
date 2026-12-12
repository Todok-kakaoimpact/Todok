package com.todok.app.feature.onboarding

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.todok.app.R
import com.todok.app.core.designsystem.NavBarScrim
import com.todok.app.core.designsystem.StatusBarIcons
import com.todok.app.core.designsystem.TodokColors
import com.todok.app.core.designsystem.TodokText
import com.todok.app.domain.repository.Policy
import com.todok.app.domain.repository.PolicyType

private val TermsBase = Color(0xFFFFF8E9)
private val G1 = Color(0xFFF5F4F2)
private val GreenDark = Color(0xFF709E35)
private val GreenLight = Color(0xFFEBF4D3)
private val HeaderTitle = TodokText.style(FontWeight.SemiBold, 20f, 28f, -0.24f)
private val MoreText = TodokText.style(FontWeight.Medium, 14f, 20.006f, 0.203f)

/** 동의 항목: [필수]/[선택]. [policy] 가 있는 항목은 "더보기"를 누르면 서버에서 받은 약관 본문을 보여 준다 */
private class TermItem(val label: String, val required: Boolean, val policy: PolicyType?)

// 알림은 앱 안 알림이 기본이고 설정 화면에서 푸시만 고르므로, 가입 동의 항목에 두지 않는다.
private val TermItems = listOf(
    TermItem("[필수] 만 14세 이상입니다", true, null),
    TermItem("[필수] 이용약관 동의", true, PolicyType.TERMS),
    TermItem("[필수] 개인정보 수집 · 이용 동의", true, PolicyType.PRIVACY),
)

/**
 * S4 약관동의(+ S4-02 필수 미동의). 피그마 412×955 프레임 그대로, 화면 높이 비율(955 기준)로 같이 키우고 줄인다.
 * 위: 뒤로가기(<) · "약관 동의" · [건너뛰기] / 전체 동의 박스(y=120) · 항목 4개 · "내 목소리는 이렇게 지켜요" 안내(연두) / 아래: [동의하고 계속](y=781).
 * 필수 3개를 모두 체크하기 전에는 버튼이 회색(S4-02)이고 눌러도 아무 일도 없다. 모두 체크하면 코랄(S4).
 * [더보기]를 누르면 해당 약관 본문 화면이 열린다(뒤로가기로 닫는다).
 * 피그마의 [건너뛰기]는 필수 동의 없이 가입할 수 없으므로 뺐다.
 */
@Composable
fun TermsScreen(
    onBack: () -> Unit,
    onAgree: (marketing: Boolean) -> Unit,
    loadPolicy: suspend (PolicyType) -> Policy = { throw IllegalStateException("정책을 불러올 수 없어요") },
) {
    StatusBarIcons(light = false)
    val topInset = maxOf(44.dp, WindowInsets.statusBars.asPaddingValues().calculateTopPadding())
    var checked by rememberSaveable { mutableStateOf(List(TermItems.size) { false }) }
    var viewing by rememberSaveable { mutableStateOf(-1) }
    val all = checked.all { it }
    val requiredOk = TermItems.indices.all { !TermItems[it].required || checked[it] }
    fun setAll(v: Boolean) { checked = List(TermItems.size) { v } }
    fun toggle(i: Int) { checked = checked.toMutableList().also { it[i] = !it[i] } }
    BackHandler(enabled = viewing >= 0) { viewing = -1 }

    BoxWithConstraints(
        Modifier.fillMaxSize().background(TermsBase).background(Brush.verticalGradient(0.424f to TermsBase, 1f to TodokColors.CoralLight)),
    ) {
        val k = maxHeight.value / 955f
        val base = LocalDensity.current
        CompositionLocalProvider(LocalDensity provides Density(base.density * k, base.fontScale)) {
            Box(Modifier.fillMaxSize()) {
                Column(Modifier.align(Alignment.TopCenter).offset(y = 110.dp).width(372.dp)) {
                    // 전체 동의 박스 (y=120)
                    Row(
                        Modifier.padding(top = 10.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color.White)
                            .border(BorderStroke(1.dp, TodokColors.G3), RoundedCornerShape(16.dp))
                            .clickable(role = Role.Checkbox) { setAll(!all) }.padding(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Radio(all)
                        Text("전체 동의", style = TodokText.Body1SemiBold, color = TodokColors.G8, maxLines = 1)
                    }
                    Column(Modifier.padding(top = 10.dp)) {
                        TermItems.forEachIndexed { i, t ->
                            Row(
                                Modifier.padding(vertical = 10.dp).fillMaxWidth().clip(RoundedCornerShape(12.dp))
                                    .clickable(role = Role.Checkbox) { toggle(i) }.padding(horizontal = 16.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Radio(checked[i])
                                    Text(t.label, style = TodokText.Body2Medium, color = TodokColors.G8, maxLines = 1)
                                }
                                if (t.policy != null) Row(
                                    Modifier.clip(RoundedCornerShape(8.dp)).clickable(role = Role.Button, onClickLabel = "${t.label} 더보기") { viewing = i },
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text("더보기", style = MoreText, color = TodokColors.G4, maxLines = 1)
                                    Image(
                                        painterResource(R.drawable.ic_chevron_left), contentDescription = null,
                                        modifier = Modifier.size(24.dp).rotate(180f), colorFilter = ColorFilter.tint(TodokColors.G4),
                                    )
                                }
                            }
                        }
                    }
                    // 안내 카드 (연두)
                    Column(Modifier.padding(vertical = 20.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(GreenLight).padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("내 목소리는 이렇게 지켜요", style = TodokText.Body1SemiBold, color = GreenDark)
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(
                                "· 녹음은 글자로 바꾸는 외부 서비스(STT)로 보내 확인해요",
                                "· AI 학습이나 목소리 복제에 쓰지 않아요",
                                "· 목소리로 나를 알아보는 데 쓰지 않아요",
                            ).forEach { Text(it, style = TodokText.Label13Medium, color = TodokColors.G6) }
                        }
                    }
                }
                // [동의하고 계속] (y=781): 필수 3개를 모두 체크하면 코랄, 아니면 회색
                Box(
                    Modifier.align(Alignment.TopCenter).offset(y = 781.dp).width(362.dp).height(58.dp).clip(RoundedCornerShape(16.dp))
                        .background(if (requiredOk) TodokColors.CoralPrimary else G1)
                        .clickable(enabled = requiredOk, role = Role.Button) { onAgree(false) }, // 마케팅 동의는 받지 않는다
                    contentAlignment = Alignment.Center,
                ) { Text("동의하고 계속", style = TodokText.ButtonLarge, color = if (requiredOk) Color.White else TodokColors.G4, maxLines = 1) }
            }
        }
        // 위쪽 바는 상태바 바로 아래에 실제 크기 그대로: [<] 약관 동의 ………… [건너뛰기]
        Row(
            Modifier.padding(top = topInset).fillMaxWidth().height(48.dp).padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.size(24.dp), contentAlignment = Alignment.Center) {
                    Box(Modifier.requiredSize(40.dp).clip(CircleShape).clickable(role = Role.Button, onClickLabel = "뒤로", onClick = onBack))
                    Image(painterResource(R.drawable.ic_chevron_left), contentDescription = "뒤로", colorFilter = ColorFilter.tint(TodokColors.G6))
                }
                Text("약관 동의", style = HeaderTitle, color = TodokColors.Ink, maxLines = 1)
            }
        }
        NavBarScrim()
        // 더보기: 약관 본문 (간단한 전체 화면)
        if (viewing >= 0) {
            val t = TermItems[viewing]
            val docTitle = if (t.policy == PolicyType.TERMS) "이용약관" else "개인정보 수집 · 이용"
            var doc by remember(viewing) { mutableStateOf<Policy?>(null) }
            var failed by remember(viewing) { mutableStateOf(false) }
            var retry by remember(viewing) { mutableStateOf(0) }
            LaunchedEffect(viewing, retry) {
                failed = false
                val type = t.policy
                if (type != null) runCatching { loadPolicy(type) }.onSuccess { doc = it }.onFailure { failed = true }
            }
            Column(Modifier.fillMaxSize().background(TermsBase).padding(top = topInset)) {
                Row(Modifier.fillMaxWidth().height(48.dp).padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(Modifier.size(24.dp), contentAlignment = Alignment.Center) {
                        Box(Modifier.requiredSize(40.dp).clip(CircleShape).clickable(role = Role.Button, onClickLabel = "닫기") { viewing = -1 })
                        Image(painterResource(R.drawable.ic_chevron_left), contentDescription = "닫기", colorFilter = ColorFilter.tint(TodokColors.G6))
                    }
                    Text(docTitle, style = HeaderTitle, color = TodokColors.Ink, maxLines = 1)
                }
                val d = doc
                when {
                    d != null -> Column(
                        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(20.dp),
                    ) {
                        Text("시행일 ${d.effectiveDate} · 버전 ${d.version.removePrefix("v")}", style = TodokText.Label13Medium, color = TodokColors.G5)
                        d.sections.forEach { (heading, text) ->
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (heading.isNotBlank()) Text(heading, style = TodokText.Body1SemiBold, color = TodokColors.G8)
                                Text(text, style = TodokText.Body2Medium, color = TodokColors.G6)
                            }
                        }
                    }
                    failed -> Column(Modifier.fillMaxSize().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                        Text("내용을 불러오지 못했어요", style = TodokText.Body2Medium, color = TodokColors.G6)
                        Text(
                            "다시 시도", style = TodokText.Body2SemiBold, color = TodokColors.CoralPrimary,
                            modifier = Modifier.clickable(role = Role.Button) { retry++ }.padding(16.dp),
                        )
                    }
                    else -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("불러오는 중이에요", style = TodokText.Body2Medium, color = TodokColors.G4) }
                }
            }
        }
    }
}

/**
 * 동의 원형 버튼 20×20(피그마 button_radio): 흰 바탕 + 회색(#DEDCDA) 테두리는 늘 그대로이고,
 * 눌렸을 때만 가운데에 코랄 원(지름 14)이 들어간다. (예전처럼 전체가 코랄로 채워지지 않는다)
 */
@Composable
private fun Radio(on: Boolean) {
    Box(
        Modifier.size(20.dp).clip(CircleShape).background(Color.White)
            .border(BorderStroke(1.dp, TodokColors.G3), CircleShape),
        contentAlignment = Alignment.Center,
    ) { if (on) Box(Modifier.size(14.dp).clip(CircleShape).background(TodokColors.CoralPrimary)) }
}
