package com.todok.app.data.fake

import com.todok.app.R
import com.todok.app.domain.model.*
import kotlinx.coroutines.delay
import java.time.Duration
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 백엔드가 없는 동안 쓰는 메모리 목 서버. 앱을 껐다 켜면 초기화된다.
 * API 명세의 규칙(하루 5개 업로드, 편지 10통, 북마크 30개, 24시간 만료 등)을 흉내 낸다.
 * 값/문구는 모두 임시이며, 저작권 이슈가 없도록 직접 쓴 짧은 문장과 윤동주 「서시」(저작권 만료)만 썼다.
 */
@Singleton
class FakeBackend @Inject constructor() {

    companion object {
        /** 임시 재생 주소. 실제 서명 URL 로 교체되면 필요 없음 */
        const val SAMPLE_AUDIO_URL = "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-1.mp3"
        const val LATENCY_MS = 350L
    }

    suspend fun latency() = delay(LATENCY_MS)

    // ---- 사용자 ----
    var nickname = "새벽고요도치"
    var iconId = 1 // 프로필 아이콘 색 번호(가입에서 고른 색)
    var notificationsEnabled = true
    var uploadsToday = 0
    var lettersToday = 0
    var lastRequestAt: Instant? = null
    var dailyUploadLimit = ServiceConfig.DEFAULT_DAILY_UPLOAD
    var dailyLetterLimit = ServiceConfig.DEFAULT_DAILY_LETTER
    var joinedAt: Instant = Instant.now().minus(Duration.ofDays(12))

    // ---- 낭독할 글 ----
    val passages = mutableListOf(
        // 피그마 R1 낭독 리스트 순서 (표지 · 한 줄 미리보기 포함)
        Passage("p3", "윤동주 - 「서시」", "죽는 날까지 하늘을 우러러\n한 점 부끄럼이 없기를,\n잎새에 이는 바람에도\n나는 괴로워했다.\n별을 노래하는 마음으로\n모든 죽어가는 것을 사랑해야지.", PassageCategory.POEM, Difficulty.EASY, "윤동주, 「서시」(1941)", 45, 120,
            coverRes = R.drawable.cover_seosi, coverBias = -0.314f, summary = "“죽는 날까지 하늘을 우러러 한 점 부끄럼이 없기를...”"),
        Passage("p9", "나태주 - 「풀꽃」", "자세히 보아야 예쁘다.\n오래 보아야 사랑스럽다.\n너도 그렇다.", PassageCategory.POEM, Difficulty.NORMAL, "나태주, 「풀꽃」", 20, 120,
            coverRes = R.drawable.cover_pulkkot, summary = "“내가 그의 이름을 불러 주기 전에는 그는 다만... ”"),
        Passage("p10", "생텍쥐페리 - 「어린왕자」", "가장 중요한 것은 눈에 보이지 않아.\n마음으로 보아야 잘 보여.", PassageCategory.STORY, Difficulty.NORMAL, "생텍쥐페리, 「어린왕자」", 30, 180,
            coverRes = R.drawable.cover_prince, summary = "\"가장 중요한 것은 눈에 보이지 않아.\""),
        Passage("p11", "헤르만 헤세 - 「데미안」", "\"새는 알에서 나오려고 투쟁한다.\n알은 세계이다.\n태어나려는 자는 하나의 세계를 깨뜨려야 한다.\n\n새는 신에게로 날아간다.\n그 신의 이름은 아브락사스다.\"\n\n내 속에서 솟아 나오려는 것, 바로 그것을 나는 살아보려고 했다. 왜 그것이 그토록 어려웠을까. 참된 소명은 오직 자기 자신에게로 가는 길을 찾는 것뿐이었다.", PassageCategory.STORY, Difficulty.HARD, "공유마당", 120, 120,
            coverRes = R.drawable.cover_demian, summary = "\"새는 알에서 나오려고 투쟁한다. 알은 세계이다...\""),
        Passage("p12", "이순신 장군", "죽고자 하면 살 것이고,\n살고자 하면 죽을 것이다.", PassageCategory.QUOTE, Difficulty.EASY, "이순신 장군", 12, 30,
            summary = "\"죽고자 하면 살 것이고, 살고자 하면 죽을 것이다.\""),
        Passage("p1", "바람이 머무는 자리", "예시 글은 천천히 읽어도 괜찮아요.\n들뜬 마음은 잠시 내려놓고\n숨을 한 번 고른 뒤에 읽어보세요.", PassageCategory.STORY, Difficulty.EASY, "토독 팀 작성", 40, 180),
        Passage("p2", "오늘 하루도 잘 버텼어", "오늘 하루도 잘 버텼어.\n그걸로 충분해.", PassageCategory.QUOTE, Difficulty.EASY, "토독 팀 작성", 10, 30),
        Passage("p4", "괜찮아, 천천히", "괜찮아, 천천히 가도\n너의 속도가 맞는 속도야.", PassageCategory.QUOTE, Difficulty.EASY, "토독 팀 작성", 12, 30),
        Passage("p5", "작은 용기", "작은 용기는 거창하지 않아.\n창문을 열어 바람을 맞는 일,\n오늘 처음 누군가에게 안부를 묻는 일.\n그런 날이 쌓여서 우리는 조금씩 단단해져.", PassageCategory.STORY, Difficulty.NORMAL, "토독 팀 작성", 50, 180),
        Passage("p6", "비 오는 날의 편지", "비가 오면 세상이 조금 느려져요.\n그래서 나도 느리게 걸어도 괜찮은 날이에요.\n젖은 어깨 위로 누군가의 안부가 닿기를.", PassageCategory.POEM, Difficulty.NORMAL, "토독 팀 작성", 40, 120),
        Passage("p7", "편견 없는 목소리", "서툴러도 괜찮아.\n네 목소리로 읽은 문장은\n세상에 하나뿐이니까.", PassageCategory.QUOTE, Difficulty.EASY, "토독 팀 작성", 15, 30),
        Passage("p8", "긴 밤의 끝에서", "긴 밤에도 끝은 있어요. 어둠이 깊을수록 새벽은 가까워지고, 가장 조용한 시간에 가장 먼저 해가 준비를 시작하니까요. 오늘 밤이 길었다면, 그만큼 당신이 오래 버틴 거예요.", PassageCategory.STORY, Difficulty.HARD, "토독 팀 작성", 70, 180),
    )
    val uploadedPassageIds = mutableSetOf<String>()

    // ---- 공개된 낭독 ----
    private fun reading(id: String, passageId: String, nickname: String, iconId: Int, sec: Int): Reading {
        val p = passages.first { it.id == passageId }
        return Reading(id, passageId, p.title, p.body, p.source, nickname, iconId, sec)
    }

    val readings = mutableListOf(
        // 청취 리스트는 최신순(뒤에서부터)이라, 화면의 위→아래 순서와 반대로 적는다.
        // 제목(passageTitle)은 낭독한 글의 제목과 같다(낭독자가 따로 정하지 않는다). 길이 태그는 글의 난이도에서 온다.
        reading("r11", "p5", "별빛 산책", 2, 33),
        reading("r10", "p5", "햇살 한 줌", 3, 51),
        reading("r9", "p12", "별빛 우체부", 0, 11),
        reading("r8", "p10", "햇살 한 줌", 3, 31),
        reading("r7", "p9", "초록 잎사귀", 2, 18),
        reading("r6", "p3", "구름 한 조각", 1, 45),
        reading("r5", "p6", "오늘의 두더지", 0, 27),
        reading("r4", "p4", "느린 우체부", 3, 9),
        reading("r3", "p8", "조용한 새싹", 2, 78),
        reading("r2", "p2", "달빛 편지", 1, 12),
        reading("r1", "p5", "새벽 고슴도치", 0, 42),
    )
    private val bookmarkedReadingIds = mutableSetOf<String>()
    fun isReadingBookmarked(id: String) = id in bookmarkedReadingIds
    fun setReadingBookmark(id: String, on: Boolean) { if (on) bookmarkedReadingIds += id else bookmarkedReadingIds -= id }
    val hiddenByMe = mutableSetOf<String>() // 신고한 콘텐츠: 신고자에게만 숨김

    // ---- 내 낭독 ----
    val myReadings = mutableListOf(
        MyReading("m1", "바람이 머무는 자리", ContentStatus.PUBLISHED, 42, Instant.now().minus(Duration.ofDays(2)),
            body = "바람은 늘 어딘가로\n향하지만, 때로는 한자리에\n오래 머물기도 합니다.\n흔들리는 나뭇잎 사이로,\n조용히 스치는 햇살 아래로.\n보이지 않아도 느낄 수 있는\n작은 위로처럼, 그 자리에서\n오래도록 곁을 지켜 줍니다."),
        MyReading("m2", "괜찮아, 천천히", ContentStatus.PUBLISHED, 27, Instant.now().minus(Duration.ofDays(5)),
            body = "괜찮아, 천천히 가도 돼.\n서두르지 않아도 길은\n언제나 거기에 있으니까.\n오늘은 조금 쉬어 가도 괜찮아."),
        MyReading("m3", "오늘 하루도 잘 버텼어", ContentStatus.REVIEWING, 12, Instant.now().minus(Duration.ofHours(1))),
        MyReading("m4", "작은 용기", ContentStatus.WITHDRAWN, 52, Instant.now().minus(Duration.ofDays(8))),
        MyReading("m5", "말없이 곁에", ContentStatus.REJECTED, 27, Instant.now().minus(Duration.ofDays(11))),
    )

    // 응원 종류는 서버 기준(2026-12-03 결정): 코드 · 문구 · 이모지가 백엔드 상수와 같다.
    val reactionTypes = listOf(
        ReactionType("WARM", "💗", "목소리가 따뜻해요"),
        ReactionType("STRENGTH", "🔥", "덕분에 힘이 났어요"),
        ReactionType("SLOW", "🐢", "위로가 됐어요"),
        ReactionType("REPLAY", "🔁", "또 듣고 싶어요"),
    )
    fun reactionsFor(id: String) = listOf(
        ReceivedReaction(reactionTypes[3], Instant.now().minus(Duration.ofHours(5))),
        ReceivedReaction(reactionTypes[0], Instant.now().minus(Duration.ofDays(1))),
    )

    val reportReasons = listOf(
        ReportReason("ABUSE", "욕설 · 비하"),
        ReportReason("SEXUAL", "성적인 내용"),
        ReportReason("PRIVACY", "개인정보 노출"),
        ReportReason("PHISHING", "사기 · 피싱 의심"),
        ReportReason("OFFTOPIC", "글과 다른 내용"),
        ReportReason("OTHER", "기타 (짧게 적기)"),
    )

    // ---- 편지 ----
    // 디자인팀 우표 5종(Stamp Design). 그림은 core/designsystem/TodokStamp.kt 의 stampDrawable 이 id 로 찾는다.
    val stamps = listOf(
        Stamp("s1", "우표 1", colorHex = 0xFFF26B5B),
        Stamp("s2", "우표 2", colorHex = 0xFF3A4A9A),
        Stamp("s3", "우표 3", colorHex = 0xFFFF9B3D),
        Stamp("s4", "우표 4", colorHex = 0xFFFFD54A),
        Stamp("s5", "우표 5", colorHex = 0xFF2FA05A),
    )
    val mailbox = mutableListOf(
        // 피그마 M1-01: 마감 임박(열어 본 뒤 2시간 남음) 2통 + 새로 온 편지 · 열어 본 편지. 제목은 요청한 사람이 정한 편지 제목.
        MailLetter("l1", "시험 전날 응원 부탁", "s2", opened = true, expiresAt = Instant.now().plus(Duration.ofHours(2)), bookmarked = false, receivedAt = Instant.now().minus(Duration.ofHours(22))),
        MailLetter("l2", "퇴근길 한마디", "s3", opened = true, expiresAt = Instant.now().plus(Duration.ofMinutes(100)), bookmarked = false, receivedAt = Instant.now().minus(Duration.ofHours(22))),
        MailLetter("l3", "수고했어", "s1", opened = false, expiresAt = null, bookmarked = false, receivedAt = Instant.now().minus(Duration.ofMinutes(24))),
        MailLetter("l5", "연말 응원", "s4", opened = false, expiresAt = null, bookmarked = false, receivedAt = Instant.now().minus(Duration.ofMinutes(40))),
        MailLetter("l6", "새벽 안부", "s5", opened = false, expiresAt = null, bookmarked = false, receivedAt = Instant.now().minus(Duration.ofHours(2))),
        MailLetter("l7", "첫 출근 날", "s2", opened = false, expiresAt = null, bookmarked = false, receivedAt = Instant.now().minus(Duration.ofHours(3))),
        MailLetter("l4", "내일 발표 잘할 거야", "s5", opened = true, expiresAt = Instant.now().plus(Duration.ofHours(11)), bookmarked = false, receivedAt = Instant.now().minus(Duration.ofHours(13))),
        MailLetter("l8", "이사한 날", "s3", opened = true, expiresAt = Instant.now().plus(Duration.ofHours(8)), bookmarked = false, receivedAt = Instant.now().minus(Duration.ofHours(16))),
    )
    var letterBodies = mapOf(
        "l1" to "오늘도 정말 수고했어요. 올 한 해도 잘 버텨줘서 고마워요.",
        "l2" to "퇴근길에 잠깐 하늘을 올려다봐요. 오늘도 잘 해냈어요.",
        "l3" to "수고했어. 오늘은 푹 쉬어도 괜찮아.",
        "l4" to "내일 발표, 지금까지 준비한 만큼 충분히 잘할 수 있어요.",
        "l5" to "한 해 동안 고생 많았어요. 새해에도 곁에서 응원할게요.",
        "l6" to "잠이 안 오는 밤에는 이 목소리를 떠올려요. 괜찮아요.",
        "l7" to "첫 출근 날, 긴장돼도 괜찮아요. 천천히 하나씩 해 봐요.",
        "l8" to "낯선 동네에서도 곧 편해질 거예요. 오늘도 수고했어요.",
    )
    // 내가 올린 요청("시험 응원")은 요청함 목록과 내 요청 화면에서 제목 · 시각이 똑같아야 하므로 같은 값을 공유한다.
    private val myPostedAt: Instant = Instant.now().minus(Duration.ofMinutes(3))
    private val myClosesAt: Instant = myPostedAt.plus(Duration.ofHours(24))
    val requests = mutableListOf(
        LetterRequest("mq1", "시험 응원", "시험 잘 볼 수 있어. 지금까지 열심히 했잖아, 힘내!", myPostedAt, myClosesAt, replyCount = 1),
        LetterRequest("q1", "시험 전날", "내일 시험, 지금까지 열심히 했으니까 잘 볼 수 있어!", Instant.now().minus(Duration.ofHours(20)), Instant.now().plus(Duration.ofHours(4)), replyCount = 2),
        LetterRequest("q2", "퇴근길", "오늘도 고생 많았어. 수고했어, 정말 잘했어!", Instant.now().minus(Duration.ofHours(18)), Instant.now().plus(Duration.ofHours(6)), replyCount = 1),
        LetterRequest("q3", "새벽 안부", "잠이 안 와도 괜찮아. 지금 이대로도 충분해.", Instant.now().minus(Duration.ofHours(5)), Instant.now().plus(Duration.ofHours(19))),
        LetterRequest("q4", "첫 출근", "첫 출근 떨리지? 잘할 수 있어, 천천히 하나씩 하면 돼.", Instant.now().minus(Duration.ofHours(3)), Instant.now().plus(Duration.ofHours(21))),
        LetterRequest("q5", "이사한 날", "낯선 동네도 금방 편해질 거야. 오늘도 수고했어!", Instant.now().minus(Duration.ofHours(1)), Instant.now().plus(Duration.ofHours(23))),
        // 시연용: 글이 길어서 W1 · W2 · W3 의 스크롤바와, 별명이 길 때의 "…" 줄임을 볼 수 있다(글자 수 제한 100자보다 일부러 길게)
        LetterRequest("q6", "긴 편지 예시", "내일 면접이 많이 떨리지? 지금까지 준비해 온 시간은 절대 헛되지 않았어. 긴장해도 괜찮아, 넌 충분히 잘하고 있어. 천천히 숨 한 번 쉬고 편하게 해 봐. 면접이 끝나면 맛있는 걸 먹고 푹 쉬자. 오늘도 정말 수고했어, 내일도 넌 분명 잘할 거야!", Instant.now().minus(Duration.ofHours(2)), Instant.now().plus(Duration.ofHours(22)), requesterNickname = "새벽바다별빛여행자"),
    )
    val myRequests = mutableListOf(
        // 요청은 올린 때부터 24시간 동안 요청함에 올라간다 → 3분 전에 올렸으면 마감까지 23시간 57분
        MyLetterRequest("mq1", "시험 응원", ContentStatus.PUBLISHED, myClosesAt, postedAt = myPostedAt, replyCount = 1, body = "시험 잘 볼 수 있어. 지금까지 열심히 했잖아, 힘내!"),
        MyLetterRequest("mq2", "퇴근길 한마디", ContentStatus.REVIEWING, body = "오늘도 수고했어. 푹 쉬어, 잘했어!"),
        MyLetterRequest("mq3", "새벽에 보는 편지", ContentStatus.REJECTED, body = "급해서 그래, 이 계좌로 송금 좀 부탁해"),
    )
    val sentLetters = mutableListOf(
        // 북마크 목록(아래 bookmarks)에 "나의 목소리"로 올라가 있는 편지는 bookmarked = true
        SentLetter("sl1", "시험 전날…", ContentStatus.PUBLISHED, reactionsFor("sl1").take(1), bookmarked = true),
        SentLetter("sl2", "퇴근길 한마디", ContentStatus.REVIEWING, emptyList()),
        SentLetter("sl3", "면접 응원", ContentStatus.PUBLISHED, emptyList(), bookmarked = true, sentAt = Instant.now().minus(Duration.ofDays(2))),
        SentLetter("sl4", "첫 출근 응원", ContentStatus.PUBLISHED, emptyList(), bookmarked = true, sentAt = Instant.now().minus(Duration.ofDays(3))),
        SentLetter("sl5", "이사한 날", ContentStatus.PUBLISHED, emptyList(), bookmarked = true, sentAt = Instant.now().minus(Duration.ofDays(4))),
        SentLetter("sl6", "퇴근길 한마디", ContentStatus.WITHDRAWN, emptyList(), sentAt = Instant.now().minus(Duration.ofDays(5))),
    )
    val bookmarks = mutableListOf(
        BookmarkedLetter("l4", "내일 발표 잘할 거야", "s5", BookmarkOwner.OTHERS, Instant.now().minus(Duration.ofHours(2))),
        BookmarkedLetter("sl1", "시험 전날…", "s1", BookmarkOwner.MINE, Instant.now().minus(Duration.ofDays(1))),
        BookmarkedLetter("sl3", "면접 응원", "s2", BookmarkOwner.MINE, Instant.now().minus(Duration.ofDays(2))),
        BookmarkedLetter("sl4", "첫 출근 응원", "s3", BookmarkOwner.MINE, Instant.now().minus(Duration.ofDays(3))),
        BookmarkedLetter("sl5", "이사한 날", "s4", BookmarkOwner.MINE, Instant.now().minus(Duration.ofDays(4))),
        BookmarkedLetter("l1", "시험 전날 응원 부탁", "s2", BookmarkOwner.OTHERS, Instant.now().minus(Duration.ofDays(1))),
        BookmarkedLetter("l2", "퇴근길 한마디", "s3", BookmarkOwner.OTHERS, Instant.now().minus(Duration.ofDays(2))),
        BookmarkedLetter("l5", "수고했어", "s1", BookmarkOwner.OTHERS, Instant.now().minus(Duration.ofDays(3))),
    )
    // 알림(피그마 N1): 안 읽은 2건 + 읽은 2건. 시간 표시는 "3분 전 · 1시간 전 · 어제 · 11/12"
    val notifications = mutableListOf(
        AppNotification("n1", NotificationType.REPLY_ARRIVED, "새로운 편지가 도착했어요", "‘시험 전날 응원 부탁’에 답장이 왔어요", Instant.now().minus(Duration.ofMinutes(3)), read = false, targetId = "l3"),
        AppNotification("n2", NotificationType.REQUEST_COMPLETED, "답장을 모두 받았어요", "‘면접 전 응원’ 요청이 완료됐어요", Instant.now().minus(Duration.ofHours(1)), read = false, targetId = "q1"),
        AppNotification("n3", NotificationType.READING_PUBLISHED, "낭독 검수가 끝났어요", "‘퇴근길 한마디’가 공개되었어요", Instant.now().minus(Duration.ofHours(30)), read = true, targetId = "m1"),
        AppNotification("n4", NotificationType.REQUEST_EXPIRING, "요청 기한이 곧 끝나요", "‘혼자 밥 먹는 날’ 요청이 2시간 남았어요", Instant.now().minus(Duration.ofDays(20)), read = true),
    )
    val requestExamples = listOf("오늘 하루 수고했어요", "충분히 잘하고 있어요", "푹 자고 일어나요", "괜찮아, 천천히 해도 돼요")
    val bannedWords = listOf("송금", "계좌", "사고", "엄마", "아빠", "아들", "딸", "입금")

    /**
     * 데모용: 내가 다른 사람의 요청에 답장을 보낼 때마다 내 요청 하나가 답장을 한 통 받는다.
     * 받은 답장은 받은 편지함에 편지로 도착하고, 정원(3명)이 차면 요청이 "답장 완료"가 되며
     * 24시간 마감이 멈추고(closesAt = null) 요청함에서도 내려간다. 완료 안내 팝업은 아직 안 본 상태로 둔다.
     */
    fun simulateReplyToMyRequest() {
        val i = myRequests.indexOfFirst { it.status == ContentStatus.PUBLISHED }
        if (i < 0) return
        val r = myRequests[i]
        val count = (r.replyCount + 1).coerceAtMost(ServiceConfig.REQUEST_REPLY_MAX)
        val done = count >= ServiceConfig.REQUEST_REPLY_MAX
        myRequests[i] = if (done) {
            r.copy(replyCount = count, status = ContentStatus.COMPLETED, closesAt = null, completedAt = Instant.now(), completionAcknowledged = false)
        } else {
            r.copy(replyCount = count)
        }
        requests.indexOfFirst { it.id == r.id }.takeIf { it >= 0 }?.let { requests[it] = requests[it].copy(replyCount = count) }
        val id = "reply-" + System.nanoTime()
        mailbox.add(0, MailLetter(id, r.title, stamps[count % stamps.size].id, opened = false, expiresAt = null, bookmarked = false, receivedAt = Instant.now()))
        letterBodies = letterBodies + (id to r.body) // 답장은 내가 요청한 문구를 그대로 읽은 목소리
    }
}
