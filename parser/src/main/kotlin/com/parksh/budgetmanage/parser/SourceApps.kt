package com.parksh.budgetmanage.parser

/**
 * 결제 알림을 받아들일 앱 목록.
 *
 * 여기 있는 앱의 결제 알림은 가계부에 자동으로 기록된다.
 * 목록에 없는 앱이 결제처럼 보이는 알림을 보내면 "후보"로만 로그에 남고,
 * 알림 로그 화면에서 직접 추가할 수 있다.
 * 새 카드사나 은행을 붙일 때는 이 목록에 한 줄을 추가하면 된다.
 */
object SourceApps {

    data class Source(
        /** 패키지 이름 접두사. 예: "com.kjbank" 는 광주은행의 모든 앱과 맞는다. */
        val packagePrefix: String,
        val displayName: String,
        val isCardIssuer: Boolean,
        /** 메신저처럼 결제와 무관한 알림이 섞이는 앱이면 추가 조건을 건다. */
        val accepts: (RawNotification) -> Boolean = { true },
    )

    private val cardSms: (RawNotification) -> Boolean = { raw ->
        val t = raw.fullText
        t.contains("승인") || t.contains("카드") || t.contains("Web발신")
    }

    val known: List<Source> = listOf(
        // 삼성 월렛(삼성페이)
        Source("com.samsung.android.spay", "삼성월렛", isCardIssuer = false),
        // 카카오페이 앱, 그리고 카카오톡으로 오는 카카오페이 알림
        Source("com.kakaopay", "카카오페이", isCardIssuer = false),
        Source("com.kakao.talk", "카카오페이", isCardIssuer = false,
            accepts = { it.fullText.contains("카카오페이") || it.fullText.contains("페이") }),
        // 광주은행: 광주 와뱅크(com.kjbank.asb.pbanking) 등 com.kjbank 로 시작하는 앱
        Source("com.kjbank", "광주은행", isCardIssuer = true),
        Source("kr.co.kjbank", "광주은행", isCardIssuer = true),
        Source("kjbank", "광주은행", isCardIssuer = true),
        // 카드 승인 문자
        Source("com.samsung.android.messaging", "문자", isCardIssuer = true, accepts = cardSms),
        Source("com.google.android.apps.messaging", "문자", isCardIssuer = true, accepts = cardSms),
        // 주요 카드사·은행
        Source("kr.co.samsungcard", "삼성카드", isCardIssuer = true),
        Source("com.shcard", "신한카드", isCardIssuer = true),
        Source("com.shinhan", "신한", isCardIssuer = true),
        Source("com.hyundaicard", "현대카드", isCardIssuer = true),
        Source("com.kbcard", "KB국민카드", isCardIssuer = true),
        Source("com.kbstar", "KB국민은행", isCardIssuer = true), // KB스타뱅킹
        Source("com.lcacApp", "롯데카드", isCardIssuer = true),
        Source("com.lottecard", "롯데카드", isCardIssuer = true),
        Source("com.wooricard", "우리카드", isCardIssuer = true),
        Source("com.wooribank", "우리은행", isCardIssuer = true),
        Source("com.hanaskcard", "하나카드", isCardIssuer = true),
        Source("com.kebhana", "하나은행", isCardIssuer = true),
        Source("nh.smart", "NH농협", isCardIssuer = true),
        Source("com.nonghyup", "NH농협", isCardIssuer = true),
        Source("com.ibk", "IBK기업은행", isCardIssuer = true),
        Source("com.bccard", "BC카드", isCardIssuer = true),
        // 트래블월렛 (해외 결제, 외화)
        Source("com.mobiletoong.travelwallet", "트래블월렛", isCardIssuer = true),
        Source("travelwallet", "트래블월렛", isCardIssuer = true),
        Source("viva.republica.toss", "토스", isCardIssuer = false),
        Source("com.naverfin.payapp", "네이버페이", isCardIssuer = false),
    )

    fun find(packageName: String?): Source? {
        if (packageName.isNullOrBlank()) return null
        return known.firstOrNull { packageName.startsWith(it.packagePrefix) }
            ?: known.firstOrNull { packageName.contains(it.packagePrefix) }
    }

    /** 이 알림을 가계부에 자동 기록해도 되는지. */
    fun isTrusted(raw: RawNotification): Boolean {
        val source = find(raw.packageName) ?: return false
        return source.accepts(raw)
    }
}
