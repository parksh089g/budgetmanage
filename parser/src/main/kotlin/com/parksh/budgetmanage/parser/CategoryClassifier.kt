package com.parksh.budgetmanage.parser

object Categories {
    const val DEFAULT = "기타"
    val all = listOf("식비", "카페", "편의점", "마트", "배달", "교통", "쇼핑", "생활", "의료", "문화", "통신", "기타")

    /** 결제가 아닌 계좌 출금용 카테고리. 지출 합계에 넣지 않는다. */
    const val WITHDRAWAL_DEFAULT = "기타출금"
    val withdrawal = listOf("보험", "저축", "정기출금", "페이충전", "이체", "기타출금")

    fun forWithdrawal(isWithdrawal: Boolean) = if (isWithdrawal) withdrawal else all

    /** 수입(입금)용 카테고리 */
    const val INCOME_DEFAULT = "기타수입"
    val income = listOf("급여", "용돈", "이자", "환급", "기타수입")
}

/**
 * 가맹점 이름으로 카테고리를 정한다.
 * 1) 사용자가 직접 고친 기록(learned)을 먼저 보고
 * 2) 없으면 기본 키워드 사전을 쓴다.
 */
object CategoryClassifier {

    private val rules: List<Pair<String, List<String>>> = listOf(
        "배달" to listOf("배달의민족", "배민", "우아한형제들", "요기요", "쿠팡이츠", "땡겨요"),
        "카페" to listOf("스타벅스", "starbucks", "이디야", "투썸", "메가커피", "메가엠지씨", "컴포즈", "빽다방", "폴바셋", "할리스", "커피", "카페", "coffee", "cafe", "공차", "베이커리", "파리바게뜨", "뚜레쥬르"),
        "편의점" to listOf("gs25", "cu", "씨유", "세븐일레븐", "7-eleven", "이마트24", "미니스톱", "편의점"),
        "마트" to listOf("이마트", "홈플러스", "롯데마트", "코스트코", "하나로마트", "노브랜드", "마트", "식자재"),
        "교통" to listOf("택시", "카카오t", "카카오모빌리티", "티머니", "버스", "지하철", "코레일", "korail", "srt", "주유", "충전소", "주차", "고속도로", "하이패스", "에스케이에너지", "gs칼텍스", "s-oil", "현대오일뱅크"),
        "쇼핑" to listOf("쿠팡", "11번가", "g마켓", "지마켓", "옥션", "무신사", "올리브영", "다이소", "네이버페이", "ssg", "위메프", "티몬", "29cm", "지그재그", "에이블리"),
        "의료" to listOf("병원", "의원", "약국", "치과", "한의원", "안과", "피부과"),
        "문화" to listOf("cgv", "메가박스", "롯데시네마", "넷플릭스", "netflix", "유튜브", "youtube", "멜론", "스포티파이", "yes24", "교보문고", "알라딘", "pc방", "노래"),
        "통신" to listOf("skt", "sk텔레콤", "kt", "lg유플러스", "lgu+", "알뜰폰"),
        "생활" to listOf("세탁", "미용", "헤어", "관리비", "전기", "가스", "수도", "다이소"),
        "식비" to listOf("식당", "김밥", "분식", "치킨", "피자", "버거", "맥도날드", "롯데리아", "버거킹", "맘스터치", "서브웨이", "국밥", "고기", "식육", "한식", "중식", "일식", "푸드", "밥", "면", "회", "족발"),
    )

    /** 띄어쓰기·괄호·(주) 등을 없앤 비교용 키. */
    fun merchantKey(merchant: String): String =
        merchant.lowercase()
            .replace("(주)", "").replace("㈜", "").replace("주식회사", "")
            // "정기출금 12월분 004회차" 처럼 달마다 바뀌는 부분은 빼서 같은 출금으로 본다.
            .replace(Regex("""\d{1,2}월분|\d+회차"""), "")
            .replace(Regex("""[\s()\[\]*·.\-_]"""), "")

    fun classify(merchant: String?, learned: Map<String, String> = emptyMap()): String {
        if (merchant.isNullOrBlank()) return Categories.DEFAULT
        val key = merchantKey(merchant)
        if (key.isEmpty()) return Categories.DEFAULT
        learned[key]?.let { return it }
        // "스타벅스광주점" 을 "스타벅스" 로 배운 경우처럼 앞부분이 같으면 같은 가게로 본다.
        learned.entries
            .filter { it.key.length >= 2 && (key.startsWith(it.key) || it.key.startsWith(key)) }
            .maxByOrNull { it.key.length }
            ?.let { return it.value }
        for ((category, keywords) in rules) {
            if (keywords.any { key.contains(it.lowercase().replace(" ", "")) }) return category
        }
        return Categories.DEFAULT
    }

    /** 입금(수입) 분류 */
    fun classifyIncome(description: String?, fullText: String = "", learned: Map<String, String> = emptyMap()): String {
        if (!description.isNullOrBlank()) {
            val fromLearned = classify(description, learned.filterValues { it in Categories.income })
            if (fromLearned in Categories.income) return fromLearned
        }
        val key = merchantKey((description ?: "") + " " + fullText)
        return when {
            listOf("급여", "월급", "상여", "급료").any { key.contains(it) } -> "급여"
            key.contains("이자") -> "이자"
            listOf("환급", "환불").any { key.contains(it) } -> "환급"
            listOf("용돈").any { key.contains(it) } -> "용돈"
            else -> Categories.INCOME_DEFAULT
        }
    }

    /** 결제 내역 분류. 출금용으로 배운 기록은 쓰지 않는다. */
    fun classifyPayment(merchant: String?, learned: Map<String, String> = emptyMap()): String =
        classify(merchant, learned.filterValues { it in Categories.all })

    private val withdrawalRules: List<Pair<String, List<String>>> = listOf(
        "보험" to listOf("보험", "생명", "화재", "손해", "라이나", "메리츠", "db손보", "현대해상", "kb손보"),
        "저축" to listOf("적금", "예금", "저축", "청약", "펀드", "증권", "투자", "isa", "연금"),
        "페이충전" to listOf("카카오페이", "네이버페이", "토스", "페이코", "페이", "충전"),
        "정기출금" to listOf("정기출금", "회차", "월분", "자동이체", "cms"),
    )

    /** 계좌 출금의 카테고리. 사용자가 고친 기록이 출금 카테고리면 그것을 쓴다. */
    fun classifyWithdrawal(description: String?, fullText: String = "", learned: Map<String, String> = emptyMap()): String {
        if (!description.isNullOrBlank()) {
            val fromLearned = classify(description, learned.filterValues { it in Categories.withdrawal })
            if (fromLearned in Categories.withdrawal) return fromLearned
        }
        val key = merchantKey((description ?: "") + " " + fullText)
        for ((category, keywords) in withdrawalRules) {
            if (keywords.any { key.contains(it) }) return category
        }
        return if (description.isNullOrBlank()) Categories.WITHDRAWAL_DEFAULT else "이체"
    }
}
