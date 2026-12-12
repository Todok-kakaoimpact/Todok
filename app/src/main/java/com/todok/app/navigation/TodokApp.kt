package com.todok.app.navigation

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Box
import com.todok.app.core.designsystem.NavBarScrim
import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.todok.app.R
import com.todok.app.core.designsystem.GnbItem
import com.todok.app.core.designsystem.TodokBottomBar
import com.todok.app.core.designsystem.TodokColors
import com.todok.app.feature.common.CompletionScreen
import com.todok.app.feature.home.*
import com.todok.app.feature.letterbox.*
import com.todok.app.feature.notification.NotificationsScreen
import com.todok.app.domain.model.NotificationType
import com.todok.app.feature.mypage.*
import com.todok.app.domain.repository.PolicyType

private data class TabItem(val route: Any, val label: String, @DrawableRes val icon: Int)

/**
 * 하단 탭 순서: 피그마 GNB의 [편지함 · 홈 · 마이페이지]. 시작 화면은 가운데 홈.
 * 아이콘은 피그마 원본 벡터(res/drawable/ic_nav_*).
 */
private val Tabs = listOf(
    TabItem(Routes.LetterboxRoot, "편지함", R.drawable.ic_nav_letter),
    TabItem(Routes.HomeRoot, "홈", R.drawable.ic_nav_home),
    TabItem(Routes.MyRoot, "마이페이지", R.drawable.ic_nav_mypage),
)

@Composable
fun TodokApp() {
    val nav = rememberNavController()
    val entry by nav.currentBackStackEntryAsState()
    val destination = entry?.destination
    // 하단 탭은 탭 첫 화면(Depth 1)에서만 보인다. 녹음 · 재생처럼 집중이 필요한 화면에서는 숨긴다.
    // 피그마 R1(낭독 리스트)에도 하단 탭이 보인다. 이 화면은 탭이 선택된 곳이 없다.
    val onReadList = destination?.hasRoute(Routes.ReadList::class) == true
    // 피그마 L1(청취 리스트)도 하단 탭이 보이고, 홈 탭이 선택된 모습이다.
    val onListenList = destination?.hasRoute(Routes.ListenList::class) == true ||
        destination?.hasRoute(Routes.Player::class) == true // L2 재생도 하단 탭(홈 선택)이 보인다
    // 홈은 배경 그림이 하단 탭 뒤까지 이어지므로 탭 높이만큼 비우지 않고 화면이 직접 여백을 둔다.
    // 편지함 탭도 사진 배경이 하단 탭 뒤까지 이어진다(피그마 M1) → 화면이 직접 여백을 둔다
    val onLetterbox = destination?.hasRoute(Routes.LetterboxRoot::class) == true
    // 마이페이지(P1)도 하단 탭 뒤까지 흰 바탕 + 코랄 번짐이 이어지므로 화면이 직접 여백을 둔다
    val onMyPage = destination?.hasRoute(Routes.MyRoot::class) == true || destination?.hasRoute(Routes.MyReadings::class) == true ||
        destination?.hasRoute(Routes.HiddenReadings::class) == true || destination?.hasRoute(Routes.MyReadingDetail::class) == true ||
        destination?.hasRoute(Routes.PolicyDoc::class) == true // 약관 · 방침(P4)도 내 낭독 관리(P2) · 상세(P3)도 하단 탭(마이페이지 선택)이 보인다
    val showBar = onReadList || onListenList || Tabs.any { destination?.hasRoute(it.route::class) == true } || onMyPage
    val isHome = destination?.hasRoute(Routes.HomeRoot::class) == true || onReadList || onListenList || onLetterbox || onMyPage

    // 하단 탭(홈 · 편지함 · 마이페이지)을 누르면 지금 어느 화면(청취 리스트 · 낭독 리스트 · 재생 등)에 있든 그 탭의 첫 화면으로 간다.
    // 이전에 쓰던 saveState/restoreState 는 탭 안쪽 화면을 기억했다가 다시 불러와서(홈을 눌러도 청취 리스트가 다시 나옴) 쓰지 않는다.
    fun goToTab(route: Any) = nav.navigate(route) {
        popUpTo(nav.graph.findStartDestination().id) { saveState = false }
        launchSingleTop = true
        restoreState = false
    }

    Box(Modifier.fillMaxSize()) {
    Scaffold(
        containerColor = TodokColors.Cream,
        contentWindowInsets = WindowInsets(0),
        bottomBar = {
            if (showBar) TodokBottomBar(
                Tabs.map { tab ->
                    GnbItem(
                        label = tab.label,
                        icon = tab.icon,
                        selected = destination?.hierarchy?.any { it.hasRoute(tab.route::class) } == true ||
                            (onMyPage && tab.route == Routes.MyRoot) ||
                            (onListenList && tab.route == Routes.HomeRoot),
                        onClick = { goToTab(tab.route) },
                    )
                },
            )
        },
    ) { inner ->
        NavHost(
            nav, startDestination = Routes.HomeRoot,
            modifier = Modifier.padding(if (isHome) PaddingValues(0.dp) else inner),
        ) {
            homeGraph(nav, onOpenLetterbox = { goToTab(Routes.LetterboxRoot) })
            letterboxGraph(nav, onHome = { goToTab(Routes.HomeRoot) }, onLetterbox = { goToTab(Routes.LetterboxRoot) })
            myGraph(nav, onReplayTutorial = { goToTab(Routes.HomeRoot) })
        }
    }
    // R1(낭독 리스트)은 하단 탭 위로 피그마 Navigation bar 의 회색 그라데이션이 얹힌다. 다른 낭독 화면은 각자 그린다.
    if (onReadList || onLetterbox || onMyPage || destination?.hasRoute(Routes.Withdraw::class) == true ||
        destination?.hasRoute(Routes.AccountManage::class) == true) NavBarScrim()
    if (destination?.hasRoute(Routes.ReceivedLetter::class) == true || destination?.hasRoute(Routes.Bookmarks::class) == true ||
        destination?.hasRoute(Routes.SentLetters::class) == true || destination?.hasRoute(Routes.MyRequests::class) == true) NavBarScrim() // M3 받은 편지 재생
    if (onListenList) NavBarScrim(base = androidx.compose.ui.graphics.Color(0xFFF8F8FA), height = 67.dp)
    }
}

private fun androidx.navigation.NavGraphBuilder.homeGraph(nav: NavHostController, onOpenLetterbox: () -> Unit) {
    composable<Routes.HomeRoot> {
        HomeScreen(
            onRead = { nav.navigate(Routes.ReadList) },
            onListen = { nav.navigate(Routes.ListenList) },
            onOpenLetterbox = onOpenLetterbox,
            onNotifications = { nav.navigate(Routes.Notifications) },
            onMyReadings = { nav.navigate(Routes.MyReadings) },
        )
    }
    composable<Routes.ReadList> {
        ReadListScreen(onBack = { nav.popBackStack() }, onPick = { nav.navigate(Routes.PassageDetail(it)) })
    }
    composable<Routes.PassageDetail> { e ->
        val passageId = e.toRoute<Routes.PassageDetail>().passageId
        ReadDetailScreen(onBack = { nav.popBackStack() }, onStart = { nav.navigate(Routes.Record(passageId)) })
    }
    composable<Routes.Record> { e ->
        val passageId = e.toRoute<Routes.Record>().passageId
        RecordScreen(
            onBack = { nav.popBackStack() },
            onRecorded = { nav.navigate(Routes.Candidates(passageId)) },
            onOpenCandidates = { nav.navigate(Routes.Candidates(passageId)) },
        )
    }
    composable<Routes.Candidates> {
        CandidatesScreen(
            onBack = { nav.popBackStack() },
            onRerecord = { nav.popBackStack() }, // 다시 녹음: 직전 녹음 화면으로
            onUploaded = { nav.navigate(Routes.UploadDone) { popUpTo<Routes.HomeRoot>() } },
        )
    }
    composable<Routes.UploadDone> { UploadDoneScreen(onConfirm = { nav.popBackStack() }) }
    composable<Routes.ListenList> {
        ListenListScreen(onBack = { nav.popBackStack() }, onPlay = { nav.navigate(Routes.Player(it)) }, onGoRead = { nav.navigate(Routes.ReadList) })
    }
    composable<Routes.Player> {
        PlayerScreen(onBack = { nav.popBackStack() }, onOpenOther = { nav.navigate(Routes.Player(it)) { popUpTo<Routes.Player> { inclusive = true } } })
    }
}

private fun androidx.navigation.NavGraphBuilder.letterboxGraph(nav: NavHostController, onHome: () -> Unit, onLetterbox: () -> Unit) {
    composable<Routes.LetterboxRoot> {
        LetterboxScreen(
            onOpenLetter = { nav.navigate(Routes.ReceivedLetter(it)) },
            onCompose = { nav.navigate(Routes.RequestCompose) },
            onOpenRequest = { nav.navigate(Routes.RequestDetail(it)) },
            onSent = { nav.navigate(Routes.SentLetters) },
            onMyRequests = { nav.navigate(Routes.MyRequests) },
            onBookmarks = { nav.navigate(Routes.Bookmarks) },
            onNotifications = { nav.navigate(Routes.Notifications) },
        )
    }
    composable<Routes.Notifications> {
        NotificationsScreen(
            onBack = { nav.popBackStack() },
            // 알림을 누르면 그 알림이 가리키는 화면으로 간다
            onOpen = { n ->
                val id = n.targetId
                when (n.type) {
                    NotificationType.REPLY_ARRIVED -> if (id != null) nav.navigate(Routes.ReceivedLetter(id))
                    NotificationType.REQUEST_COMPLETED, NotificationType.REQUEST_PUBLISHED,
                    NotificationType.REQUEST_REJECTED, NotificationType.REQUEST_EXPIRING -> nav.navigate(Routes.MyRequests)
                    NotificationType.LETTER_DELIVERED, NotificationType.LETTER_REJECTED,
                    NotificationType.LETTER_REACTED -> nav.navigate(Routes.SentLetters)
                    NotificationType.MAILBOX_FULL_WARNING -> nav.navigate(Routes.LetterboxRoot)
                    NotificationType.READING_PUBLISHED, NotificationType.READING_REJECTED,
                    NotificationType.READING_REACTED -> nav.navigate(if (id != null) Routes.MyReadingDetail(id) else Routes.MyReadings)
                    NotificationType.SANCTION, NotificationType.NOTICE -> Unit // 갈 화면 없음(읽음 처리만)
                }
            },
        )
    }
    composable<Routes.ReceivedLetter> { ReceivedLetterScreen(onBack = { nav.popBackStack() }) }
    composable<Routes.RequestDetail> {
        RequestDetailScreen(onBack = { nav.popBackStack() }, onStart = { nav.navigate(Routes.RequestRecord(it)) })
    }
    composable<Routes.RequestRecord> {
        RequestRecordScreen(onBack = { nav.popBackStack() }, onNext = { id, path, sec, wave -> nav.navigate(Routes.StampPick(id, path, sec, wave)) })
    }
    composable<Routes.StampPick> {
        StampPickScreen(onBack = { nav.popBackStack() }, onSent = { nav.navigate(Routes.LetterSent) { popUpTo<Routes.LetterboxRoot>() } })
    }
    composable<Routes.LetterSent> { LetterSentScreen(onHome = onLetterbox) }
    composable<Routes.RequestCompose> {
        RequestComposeScreen(onBack = { nav.popBackStack() }, onDone = { title -> nav.navigate(Routes.RequestDone(title)) { popUpTo<Routes.LetterboxRoot>() } })
    }
    composable<Routes.RequestDone> { e -> RequestSentScreen(title = e.toRoute<Routes.RequestDone>().title, onHome = onLetterbox) }
    composable<Routes.SentLetters> {
        SentLettersScreen(
            onBack = { nav.popBackStack() }, initialTab = 0,
            onGoRequestBox = { nav.previousBackStackEntry?.savedStateHandle?.set("tabRequest", 1); nav.popBackStack() },
            onCompose = { nav.navigate(Routes.RequestCompose) },
        )
    }
    composable<Routes.MyRequests> {
        SentLettersScreen(
            onBack = { nav.popBackStack() }, initialTab = 1,
            onGoRequestBox = { nav.previousBackStackEntry?.savedStateHandle?.set("tabRequest", 1); nav.popBackStack() },
            onCompose = { nav.navigate(Routes.RequestCompose) },
        )
    }
    composable<Routes.Bookmarks> { BookmarksScreen(onBack = { nav.popBackStack() }) }
}

private fun androidx.navigation.NavGraphBuilder.myGraph(nav: NavHostController, onReplayTutorial: () -> Unit) {
    composable<Routes.MyRoot> {
        MyPageScreen(
            onMyReadings = { nav.navigate(Routes.MyReadings) },
            onNotifications = { nav.navigate(Routes.NotificationSettings) },
            onEditProfile = { nav.navigate(Routes.ProfileEdit) },
            onTerms = { nav.navigate(Routes.PolicyDoc(PolicyType.TERMS.name)) },
            onPrivacy = { nav.navigate(Routes.PolicyDoc(PolicyType.PRIVACY.name)) },
            onAccount = { nav.navigate(Routes.AccountManage) },
            onReplayTutorial = onReplayTutorial,
        )
    }
    composable<Routes.AccountManage> { AccountManageScreen(onBack = { nav.popBackStack() }, onWithdraw = { nav.navigate(Routes.Withdraw) }) }
    composable<Routes.MyReadings> { MyReadingsScreen(onBack = { nav.popBackStack() }, onOpen = { nav.navigate(Routes.MyReadingDetail(it)) }, onHidden = { nav.navigate(Routes.HiddenReadings) }) }
    composable<Routes.HiddenReadings> { HiddenReadingsScreen(onBack = { nav.popBackStack() }, onOpen = { nav.navigate(Routes.MyReadingDetail(it)) }) }
    composable<Routes.MyReadingDetail> { MyReadingDetailScreen(onBack = { nav.popBackStack() }) }
    composable<Routes.NotificationSettings> { NotificationSettingsScreen(onBack = { nav.popBackStack() }) }
    composable<Routes.PolicyDoc> { PolicyScreen(onBack = { nav.popBackStack() }) }
    composable<Routes.ProfileEdit> { ProfileEditScreen(onBack = { nav.popBackStack() }) }
    composable<Routes.Withdraw> { WithdrawScreen(onBack = { nav.popBackStack() }) }
}
