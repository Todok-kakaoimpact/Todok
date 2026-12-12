package com.todok.app.feature.mypage

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.todok.app.core.designsystem.TodokColors
import com.todok.app.core.designsystem.TodokText
import com.todok.app.core.designsystem.TodokToastHost
import kotlinx.coroutines.launch

private val AccountRow = TodokText.style(FontWeight.Medium, 14f, 20.3f, 0f)
private val AccountArrow = TodokText.style(FontWeight.Normal, 16.8f, 24.4f, 0f)

/**
 * P1-08 계정관리: [비밀번호 관리] · [회원탈퇴] 두 줄. 회원탈퇴를 누르면 P5-01 회원탈퇴 화면으로 간다.
 * 토독은 카카오 로그인이라 앱 안에 따로 비밀번호가 없다. 비밀번호 관리는 서버가 열릴 때까지 안내 문구만 보여 준다.
 */
@Composable
fun AccountManageScreen(onBack: () -> Unit, onWithdraw: () -> Unit) {
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    P2Page(ready = true) {
        P2Back(onBack)
        Text("계정관리", style = P2Title, color = TodokColors.Ink, maxLines = 1, modifier = Modifier.offset(x = 42.dp, y = 56.05.dp))
        Column(Modifier.offset(y = 112.dp).fillMaxWidth()) {
            AccountItem("비밀번호 관리") { scope.launch { snackbar.currentSnackbarData?.dismiss(); snackbar.showSnackbar("준비 중이에요") } }
            AccountItem("회원탈퇴", onWithdraw)
        }
        TodokToastHost(snackbar, Modifier.align(androidx.compose.ui.Alignment.BottomCenter).padding(bottom = 120.dp))
    }
}

@Composable
private fun AccountItem(label: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().height(41.1.dp).clip(RoundedCornerShape(12.dp)).clickable(role = Role.Button, onClick = onClick).padding(start = 45.78.dp, end = 50.dp),
        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
    ) {
        Text(label, style = AccountRow, color = Color.Black, maxLines = 1, modifier = Modifier.weight(1f))
        Text("›", style = AccountArrow, color = Color(0xFF8B8B8B))
    }
}
