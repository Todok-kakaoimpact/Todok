package com.todok.app.core.ui

import com.todok.app.BuildConfig
import android.app.Activity
import android.view.WindowManager
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.todok.app.core.designsystem.ErrorBox
import com.todok.app.core.designsystem.LoadingBox
import com.todok.app.core.designsystem.TodokColors
import com.todok.app.domain.model.TodokException
import com.todok.app.domain.model.errorMessage
import java.time.Duration
import java.time.Instant
import java.time.ZoneId

/** 예외 화면 확인용 디버그 칩·패널 표시 여부. 시연 촬영 때는 false (필요하면 true로). */
const val DEBUG_PANELS = false

/** 촬영 전용: true면 홈에 들어온 4초 뒤 새 편지 도착 상태(책 읽는 캐릭터 · 상단 새 편지 메시지 · 벨 빨간 점)로 바뀐다. 평소에는 false. */
// const val DEMO_REPLY_ARRIVAL = false // [촬영용 임시 코드 - 주석 처리] 쓰려면 true 로 풀고 HomeScreen.kt 주석도 푼다

/** 촬영 전용: true면 받은 편지 중 "시험 전날"(보낸 사람 하랑=박서진)의 본문을 노션 답장 문안으로 보여 준다. 평소에는 false. */
// const val DEMO_LETTER_TEXT = false // [촬영용 임시 코드 - 주석 처리] 쓰려면 true 로 풀고 RemoteLetterRepository.kt 주석도 푼다

/** 화면 데이터 로딩 상태 */
sealed interface Load<out T> {
    data object Loading : Load<Nothing>
    data class Error(val message: String) : Load<Nothing>
    data class Success<T>(val data: T) : Load<T>
}

suspend fun <T> loadCatching(block: suspend () -> T): Load<T> =
    try { Load.Success(block()) } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) { Load.Error(e.errorMessage()) }

@Composable
fun <T> LoadContent(state: Load<T>, onRetry: () -> Unit, content: @Composable (T) -> Unit) {
    when (state) {
        Load.Loading -> LoadingBox()
        is Load.Error -> ErrorBox(state.message, onRetry)
        is Load.Success -> content(state.data)
    }
}

/** 한 번만 소비하는 이벤트(토스트/스낵바용) */
fun Throwable.userMessage(): String = (this as? TodokException)?.errorMessage() ?: errorMessage()

/** 녹음 · 재생 화면의 화면 녹화/캡처 방지 (FLAG_SECURE, PRD 보안) */
@Composable
fun SecureScreen() {
    // 디버그 빌드에서는 화면 캡처를 허용한다(피그마와 색 · 위치를 눈과 수치로 비교하기 위해). 릴리스 빌드는 그대로 막는다.
    if (BuildConfig.DEBUG) return
    val activity = LocalContext.current as? Activity
    DisposableEffect(activity) {
        activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        onDispose { activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE) }
    }
}

/** 실시간 파장 막대. 값은 0f..1f, 기준선/점수 없음 */
@Composable
fun Waveform(amplitudes: List<Float>, modifier: Modifier = Modifier, color: Color = TodokColors.Orange, barCount: Int = 40) {
    Canvas(modifier.fillMaxWidth().height(72.dp)) {
        val gap = 4.dp.toPx()
        val barW = (size.width - gap * (barCount - 1)) / barCount
        val shown = amplitudes.takeLast(barCount)
        val pad = barCount - shown.size
        for (i in 0 until barCount) {
            val v = if (i < pad) 0f else shown[i - pad]
            val h = (size.height * (0.08f + 0.92f * v)).coerceAtLeast(4.dp.toPx())
            drawRoundRect(
                color = if (i < pad) color.copy(alpha = 0.25f) else color,
                topLeft = Offset(i * (barW + gap), (size.height - h) / 2),
                size = Size(barW, h),
                cornerRadius = CornerRadius(barW / 2),
            )
        }
    }
}

/** 남은 시간을 숫자 카운트다운이 아닌 부드러운 게이지로 (PRD 사용성) */
@Composable
fun TimeGauge(progress: Float, modifier: Modifier = Modifier) {
    val p by animateFloatAsState(progress.coerceIn(0f, 1f), label = "gauge")
    Canvas(modifier.fillMaxWidth().height(8.dp)) {
        drawRoundRect(TodokColors.Line, size = size, cornerRadius = CornerRadius(size.height / 2))
        drawRoundRect(TodokColors.Yellow, size = Size(size.width * p, size.height), cornerRadius = CornerRadius(size.height / 2))
    }
}

// ---- 시간 표시 (서버는 UTC Instant, 앱에서 "○분 전 / ○시간 남음"으로 변환) ----

fun formatDuration(sec: Int): String = "%d:%02d".format(sec / 60, sec % 60)
fun formatMs(ms: Long): String = formatDuration((ms / 1000).toInt())

fun Instant.agoText(now: Instant = Instant.now()): String {
    val d = Duration.between(this, now)
    return when {
        d.toMinutes() < 1 -> "방금 전"
        d.toMinutes() < 60 -> "${d.toMinutes()}분 전"
        d.toHours() < 24 -> "${d.toHours()}시간 전"
        else -> "${d.toDays()}일 전"
    }
}

fun Instant.remainingText(now: Instant = Instant.now()): String {
    val d = Duration.between(now, this)
    return when {
        d.isNegative || d.isZero -> "곧 끝나요"
        d.toMinutes() < 60 -> "${d.toMinutes().coerceAtLeast(1)}분 남음"
        else -> "${d.toHours()}시간 남음"
    }
}

/** "23시간 56분 남음"처럼 시간과 분을 함께 보여 준다(내 요청의 24시간 마감처럼 정확한 남은 시간이 필요한 곳). */
fun Instant.remainingDetailText(now: Instant = Instant.now()): String {
    val d = Duration.between(now, this)
    if (d.isNegative || d.isZero) return "곧 끝나요"
    // 분은 올림한다. "3분 전"(분을 내림해서 표시)에 올렸다면 24시간 마감까지는 "23시간 57분"이 되어
    // 두 화면의 시간을 더하면 정확히 24시간이 맞는다. (내림으로 하면 1분이 모자라 보인다.)
    val totalMinutes = (d.seconds + 59) / 60
    val h = totalMinutes / 60
    val m = totalMinutes % 60
    return when {
        h == 0L -> "${m.coerceAtLeast(1)}분 남음"
        m == 0L -> "${h}시간 남음"
        else -> "${h}시간 ${m}분 남음"
    }
}

fun Instant.isUrgent(hours: Long = 6, now: Instant = Instant.now()): Boolean = Duration.between(now, this).toHours() < hours

/** 알림 목록의 시간: 1시간 안은 "3분 전", 오늘은 "1시간 전", 어제는 "어제", 그 전은 "11/12" */
fun Instant.notificationTimeText(now: Instant = Instant.now(), zone: ZoneId = ZoneId.systemDefault()): String {
    val d = Duration.between(this, now)
    if (d.toMinutes() < 1) return "방금 전"
    if (d.toMinutes() < 60) return "${d.toMinutes()}분 전"
    val today = now.atZone(zone).toLocalDate()
    val day = this.atZone(zone).toLocalDate()
    return when {
        day == today -> "${d.toHours()}시간 전"
        day == today.minusDays(1) -> "어제"
        else -> "${day.monthValue}/${day.dayOfMonth}"
    }
}
