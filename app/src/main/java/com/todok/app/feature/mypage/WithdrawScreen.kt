package com.todok.app.feature.mypage

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.todok.app.R
import com.todok.app.core.designsystem.TodokColors
import com.todok.app.core.designsystem.TodokText
import com.todok.app.core.session.ProfileStore
import com.todok.app.core.session.SessionManager
import com.todok.app.core.ui.BaseViewModel
import com.todok.app.domain.repository.UserRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

@HiltViewModel
class WithdrawViewModel @Inject constructor(
    private val users: UserRepository,
    private val session: SessionManager,
    private val store: ProfileStore,
) : BaseViewModel() {
    /** 서버에서 탈퇴 처리. 끝나면 [done] (탈퇴 완료 화면으로) */
    fun withdraw(done: () -> Unit) = launchCatching { users.withdraw(); done() }

    /** 탈퇴 완료 화면의 [확인]: 로그아웃 상태로 돌려 처음 화면(온보딩 · 로그인)으로 보낸다 */
    fun finish() { store.clear(); session.signOut() }
}

private val P5Notice = TodokText.style(FontWeight.Bold, 13f, 18.85f, 0f)
private val P5Head = TodokText.style(FontWeight.SemiBold, 13.11f, 18.35f, -0.157f)
private val P5Item = TodokText.style(FontWeight.Medium, 13.11f, 18.35f, -0.157f)
private val P5Check = TodokText.style(FontWeight.Medium, 15f, 22f, 0.144f)
private val P5Btn = TodokText.style(FontWeight.Medium, 17f, 24f, 0f)
private val P5DoneTitle = TodokText.style(FontWeight.Bold, 22.4f, 29.9f, -0.516f)
private val P5DoneSub = TodokText.style(FontWeight.Medium, 13.08f, 18.7f, 0.19f)
private val P5BarTitle = TodokText.style(FontWeight.SemiBold, 18f, 26f, 0f)
private val P5Orange = Color(0xFFEF662A)
private val P5G1 = Color(0xFFF5F4F2)

/**
 * P5-01 회원탈퇴 / P5-02 탈퇴 완료. 피그마 628 폭 프레임 값을 1.5252 로 나눠 옮겼다.
 * 지워지는 내용을 두 묶음(즉시 삭제 · 일정기간 이후 삭제)으로 안내하고, "안내를 모두 확인했어요."에 체크해야 [탈퇴하기]가 켜진다.
 * 탈퇴하면 완료 화면이 나오고, 이 화면에서는 하단 탭을 숨긴다(이미 탈퇴한 사용자라 앱 안으로 갈 수 없다). [확인]을 누르면 처음 화면으로 간다.
 */
@Composable
fun WithdrawScreen(onBack: () -> Unit, vm: WithdrawViewModel = hiltViewModel()) {
    var agreed by rememberSaveable { mutableStateOf(false) }
    var finished by rememberSaveable { mutableStateOf(false) }
    BackHandler(enabled = finished) { vm.finish() }

    P2Page(ready = true) {
        if (!finished) {
            P2Back(onBack)
            Text("회원 탈퇴", style = P2Title, color = TodokColors.Ink, maxLines = 1, modifier = Modifier.offset(x = 42.dp, y = 56.05.dp))
            Text("아래 내용이 삭제되고 되돌릴 수 없어요", style = P5Notice, color = Color.Black, modifier = Modifier.offset(x = 42.dp, y = 124.3.dp))
            // 즉시 삭제
            NoticeCard(
                y = 155.1.dp, height = 123.8.dp, head = "즉시 삭제돼요",
                lines = listOf("· 계정, 닉네임 · 아이콘", "· 올린 낭독, 보낸 편지, 북마크한 편지", "· 들은 기록, 알림 설정", "· 녹음을 글자로 바꾼 기록(STT)"),
            )
            // 일정기간 이후 삭제
            NoticeCard(y = 290.5.dp, height = 71.dp, head = "일정기간 이후 삭제돼요", lines = listOf("· 신고 · 제재 기록 (악용 방지)"))
            // 확인 체크 줄
            Row(
                Modifier.offset(x = 42.dp, y = 369.dp).clip(RoundedCornerShape(12.dp))
                    .clickable(role = Role.Checkbox, onClickLabel = "안내를 모두 확인했어요") { agreed = !agreed }.padding(horizontal = 10.3.dp, vertical = 6.8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier.size(20.dp).clip(CircleShape).background(if (agreed) P5Orange else Color.White).border(1.5.dp, Color(0xFFC9B5A3), CircleShape),
                )
                Text("안내를 모두 확인했어요.", style = P5Check, color = Color.Black, maxLines = 1, modifier = Modifier.offset(x = 12.dp))
            }
            // [탈퇴하기] (y=746.5)
            Box(
                Modifier.align(Alignment.TopCenter).offset(y = 746.5.dp).width(362.dp).height(58.dp).clip(RoundedCornerShape(16.dp))
                    .background(if (agreed) TodokColors.CoralPrimary else P5G1)
                    .clickable(enabled = agreed, role = Role.Button) { vm.withdraw { finished = true } },
                contentAlignment = Alignment.Center,
            ) { Text("탈퇴하기", style = P5Btn, color = if (agreed) Color.White else TodokColors.G4, maxLines = 1) }
        } else {
            Text("탈퇴 완료", style = P5BarTitle, color = TodokColors.Ink, modifier = Modifier.align(Alignment.TopCenter).offset(y = 52.dp))
            Image(
                painterResource(R.drawable.mascot_withdraw_done), contentDescription = null, contentScale = ContentScale.Fit,
                modifier = Modifier.align(Alignment.TopCenter).offset(x = 3.8.dp, y = 194.3.dp).size(219.5.dp, 240.2.dp),
            )
            Text("탈퇴가 완료되었어요", style = P5DoneTitle, color = Color.Black, textAlign = TextAlign.Center, modifier = Modifier.align(Alignment.TopCenter).offset(y = 419.5.dp))
            Text("그동안 함께해 주셔서 고마워요", style = P5DoneSub, color = Color(0xFF787878), textAlign = TextAlign.Center, modifier = Modifier.align(Alignment.TopCenter).offset(y = 454.dp))
            Box(
                Modifier.align(Alignment.TopCenter).offset(y = 503.6.dp).width(362.dp).height(58.dp).clip(RoundedCornerShape(16.dp)).background(TodokColors.CoralPrimary)
                    .clickable(role = Role.Button) { vm.finish() },
                contentAlignment = Alignment.Center,
            ) { Text("확인", style = P5Btn, color = Color.White, maxLines = 1) }
        }
    }
}

/** 연한 코랄 안내 상자: 제목(SemiBold) + 줄들(Medium) */
@Composable
private fun BoxScopeCard(y: androidx.compose.ui.unit.Dp, height: androidx.compose.ui.unit.Dp, head: String, lines: List<String>) {
    Column(
        Modifier.offset(x = 37.4.dp, y = y).width(338.2.dp).height(height).clip(RoundedCornerShape(14.9.dp)).background(TodokColors.CoralLight)
            .padding(start = 19.5.dp, top = 13.1.dp, end = 12.dp),
    ) {
        Text(head, style = P5Head, color = TodokColors.G6)
        Column(Modifier.offset(y = 3.dp)) { lines.forEach { Text(it, style = P5Item, color = TodokColors.G6) } }
    }
}

@Composable
private fun NoticeCard(y: androidx.compose.ui.unit.Dp, height: androidx.compose.ui.unit.Dp, head: String, lines: List<String>) = BoxScopeCard(y, height, head, lines)
