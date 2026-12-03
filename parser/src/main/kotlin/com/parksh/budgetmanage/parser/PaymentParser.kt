package com.parksh.budgetmanage.parser

import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * 규칙 기반 결제 알림 파서.
 *
 * 카드사마다 문구가 달라서 한 가지 정규식으로는 다 맞출 수 없다.
 * 그래서 금액, 승인/취소, 가맹점, 카드, 시각을 각각 여러 규칙으로 시도하고
 * 처음 맞는 결과를 쓴다. 새 문구가 나오면 해당 규칙 목록에 추가하면 된다.
 */
object PaymentParser {

    val ZONE: ZoneId = ZoneId.of("Asia/Seoul")

    private const val NUM = """[0-9]{1,3}(?:,[0-9]{3})+|[0-9]+"""

    /** "12,340원", "12340 원", "₩12,340", "KRW 12,340" */
    private val AMOUNT = Regex("""(?:(?:₩|￦|KRW)\s?($NUM))|(?:($NUM)\s?원)""")

    private const val FNUM = """[0-9]{1,3}(?:,[0-9]{3})+(?:\.[0-9]{1,2})?|[0-9]+(?:\.[0-9]{1,2})?"""
    private const val CODES = "USD|EUR|JPY|GBP|CNY|HKD|TWD|THB|VND|SGD|AUD|CAD|PHP|IDR|MYR|CHF|NZD|MXN"

    /** "USD 30.00", "US$30", "€12.50", "30.00 USD" */
    private val FOREIGN_AMOUNT = Regex("""(?:($CODES)\s?|(US\$|\$|€|£))($FNUM)|($FNUM)\s?($CODES)""")
    private val SYMBOLS = mapOf("US$" to "USD", "$" to "USD", "€" to "EUR", "£" to "GBP")

    /** 금액 바로 앞에 이런 단어가 있으면 결제 금액이 아니다. */
    private val NON_PRICE_PREFIX = Regex("""누적|잔액|한도|남은|포인트|적립|캐시백|잔여|가능|총\s?사용""")

    private val CANCEL = Regex("""취소|환불""")
    private val WITHDRAWAL = Regex("""출금""")
    private val DEPOSIT = Regex("""입금""")
    private val DEPOSIT_EXCLUDE = Regex("""입금\s?예정|광고|이벤트|쿠폰|혜택|실패|오류|요청|대기""")
    private val APPROVAL = Regex("""승인|결제|사용|지불|이용""")

    /** 결제가 아니거나 아직 완료되지 않은 알림. */
    private val EXCLUDE = Regex(
        """결제\s?예정|결제일|청구|명세서|\(광고\)|광고|쿠폰|이벤트|혜택|실패|거절|한도\s?초과|미승인|오류|입금|충전|송금|진행\s?중|대기|요청"""
    )

    // ---------- 가맹점 규칙 ----------
    private val LABELED_MERCHANT = Regex("""(?:가맹점(?:명)?|사용처|결제처|상호(?:명)?|이용처)\s*[:：]?\s*([^\n|/,]+)""")
    private val DATETIME_THEN_MERCHANT = Regex("""\d{1,2}[/.\-]\d{1,2}\s+\d{1,2}:\d{2}[ \t]*\n?[ \t]*([^\n]+)""")
    private val AT_MERCHANT = Regex("""([^\s\[\]()]+(?: [^\s\[\]()]+)?)에서""")

    /** 가맹점 후보에서 지울 토큰들. */
    private val JUNK = Regex(
        listOf(
            """\[[^\]]*]""",
            """\([^)]*\)""",
            """\d{1,2}[/.\-]\d{1,2}(?:\s+\d{1,2}:\d{2})?""",
            """\d{1,2}:\d{2}""",
            """(?:₩|￦|KRW)\s?[0-9,]+""",
            """(?:$CODES|US\$|\$|€|£)\s?[0-9,]+(?:\.[0-9]+)?""",
            """[0-9,]+\s?원""",
            """누적.*""",
            """잔액.*""",
            """승인\s?취소""",
            """결제\s?완료""",
            """일시불""",
            """할부\s?\d*\s?(?:개월)?""",
            """[가-힣]\*[가-힣*]*\s?님?""",
            """승인|결제|완료|취소|사용|이용|체크|신용""",
            """되었습니다|됐습니다|했습니다|합니다|입니다|감사합니다|금액""",
            """Web발신""",
            """주식회사|㈜""",
            """되었어요|됐어요|했어요|자동""",
        ).joinToString("|")
    )

    /** 이런 단어가 들어간 줄은 가맹점이 아니라 카드/앱 이름일 가능성이 높다. */
    private val NOT_MERCHANT = Regex("""카드|은행|월렛|wallet|Wallet|알림|안내""")

    // ---------- 카드 ----------
    private val CARD = Regex("""([가-힣A-Za-z]{1,10}\s?(?:체크|신용)?카드)\s?(?:\(([0-9*]{3,4})\))?""")
    private val BRACKET_TAG = Regex("""\[([^\]]+)]""")
    /** "트래블페이(4945)" 처럼 카드 대신 페이 이름에 번호가 붙은 결제수단 */
    private val PAY_CARD = Regex("""([가-힣A-Za-z]{1,10}페이)\((\d{4})\)""")
    private val GENERIC_CARD = setOf("카드", "체크카드", "신용카드")

    // ---------- 시각 ----------
    private val DATETIME = Regex("""(\d{1,2})[/.\-](\d{1,2})\s+(\d{1,2}):(\d{2})""")

    fun hasAmount(text: String): Boolean = findAmount(text) != null

    /** 결제 알림이 아니면 null. */
    fun parse(raw: RawNotification, source: SourceApps.Source? = SourceApps.find(raw.packageName)): ParsedPayment? {
        val text = normalize(raw.fullText)
        parseDeposit(text, raw, source)?.let { return it }
        if (EXCLUDE.containsMatchIn(text)) return null
        val isCancel = CANCEL.containsMatchIn(text)
        val isApproval = APPROVAL.containsMatchIn(text)
        // 승인/결제 문구 없이 '출금'만 있으면 결제가 아닌 계좌 출금으로 본다.
        val isWithdrawal = !isCancel && !isApproval && WITHDRAWAL.containsMatchIn(text)
        if (!isCancel && !isApproval && !isWithdrawal) return null
        // 외화 금액이 있으면 해외 결제로 본다. (원화 환산액이 같이 와도 외화가 실제 결제 금액)
        val (amount, currency) = findForeignAmount(text) ?: findAmount(text)?.let { it to Money.KRW } ?: return null

        val type = when {
            isCancel -> PaymentType.CANCEL
            isWithdrawal -> PaymentType.WITHDRAWAL
            else -> PaymentType.APPROVAL
        }
        return ParsedPayment(
            amount = amount,
            type = type,
            merchant = if (isWithdrawal) findWithdrawalDescription(text) else findMerchant(text, source),
            cardName = if (isWithdrawal) source?.let { "${it.displayName} 계좌" } else findCard(text, source),
            occurredAt = findTime(text, raw.postedAt),
            sourcePackage = raw.packageName,
            sourceName = source?.displayName ?: raw.packageName,
            isFromCardIssuer = source?.isCardIssuer ?: false,
            rawText = text,
            currency = currency,
            cardType = if (isWithdrawal) null else findCardType(text),
        )
    }

    /** 결제·출금 문구 없이 '입금'만 있는 계좌 알림. 기록 여부는 앱 설정에서 정한다. */
    private fun parseDeposit(text: String, raw: RawNotification, source: SourceApps.Source?): ParsedPayment? {
        if (!DEPOSIT.containsMatchIn(text)) return null
        if (APPROVAL.containsMatchIn(text) || CANCEL.containsMatchIn(text) || WITHDRAWAL.containsMatchIn(text)) return null
        if (DEPOSIT_EXCLUDE.containsMatchIn(text)) return null
        val amount = findAmount(text) ?: return null
        return ParsedPayment(
            amount = amount,
            type = PaymentType.DEPOSIT,
            merchant = findCounterparty(text, DEPOSIT_COUNTERPARTY),
            cardName = source?.let { "${it.displayName} 계좌" },
            occurredAt = findTime(text, raw.postedAt),
            sourcePackage = raw.packageName,
            sourceName = source?.displayName ?: raw.packageName,
            isFromCardIssuer = source?.isCardIssuer ?: false,
            rawText = text,
        )
    }

    private val DEPOSIT_COUNTERPARTY = Regex("""(?m)([^\s\d:()\[\]▶][^\s()\[\]▶]*)\s+[A-Za-z]{0,5}입금""")

    private fun findCounterparty(text: String, regex: Regex): String? =
        regex.findAll(text)
            .map { it.groupValues[1].trim() }
            .firstOrNull { name -> name.any { it in '가'..'힣' || it.isLetter() } && !name.endsWith("님") }

    /** "카카오페이 FBS출금" → 카카오페이, "12월분 004회차" → 정기출금 12월분 004회차 */
    private val WITHDRAWAL_COUNTERPARTY = Regex("""(?m)([^\s\d:()\[\]▶][^\s()\[\]▶]*)\s+[A-Za-z]{0,5}출금""")
    private val INSTALLMENT = Regex("""\d{1,2}월분\s*\d+회차|\d+회차""")

    internal fun findWithdrawalDescription(text: String): String? {
        WITHDRAWAL_COUNTERPARTY.findAll(text)
            .map { it.groupValues[1].trim() }
            .firstOrNull { name -> name.any { it in '가'..'힣' || it.isLetter() } && !name.endsWith("님") }
            ?.let { return it }
        INSTALLMENT.find(text)?.let { return "정기출금 ${it.value}" }
        return null
    }

    private fun normalize(s: String) = s.replace(' ', ' ').replace("\r", "")

    internal fun findAmount(text: String): Long? {
        for (m in AMOUNT.findAll(text)) {
            val prefix = text.substring(maxOf(0, m.range.first - 8), m.range.first)
            if (NON_PRICE_PREFIX.containsMatchIn(prefix)) continue
            val digits = (m.groups[1] ?: m.groups[2])?.value?.replace(",", "") ?: continue
            val value = digits.toLongOrNull() ?: continue
            if (value > 0) return value
        }
        return null
    }

    internal fun findForeignAmount(text: String): Pair<Long, String>? {
        for (m in FOREIGN_AMOUNT.findAll(text)) {
            val prefix = text.substring(maxOf(0, m.range.first - 8), m.range.first)
            if (NON_PRICE_PREFIX.containsMatchIn(prefix)) continue
            val g = m.groupValues
            val currency = g[1].ifEmpty { SYMBOLS[g[2]] ?: g[5] }
            val number = g[3].ifEmpty { g[4] }
            if (currency.isEmpty() || number.isEmpty()) continue
            val minor = Money.toMinor(number, currency) ?: continue
            if (minor > 0) return minor to currency
        }
        return null
    }

    internal fun findMerchant(text: String, source: SourceApps.Source?): String? {
        LABELED_MERCHANT.find(text)?.let { m -> clean(m.groupValues[1], source)?.let { return it } }
        DATETIME_THEN_MERCHANT.find(text)?.let { m -> clean(m.groupValues[1], source)?.let { return it } }
        AT_MERCHANT.find(text)?.let { m -> clean(m.groupValues[1], source)?.let { return it } }

        // 줄 단위 대체 규칙: 금액이 있는 줄을 먼저, 그다음 나머지 줄을 본다.
        val lines = text.lines().map { it.trim() }.filter { it.isNotEmpty() }
        val ordered = lines.filter { AMOUNT.containsMatchIn(it) } + lines.filterNot { AMOUNT.containsMatchIn(it) }
        for (line in ordered) {
            clean(line, source)?.let { return it }
        }
        return null
    }

    private fun clean(candidate: String, source: SourceApps.Source?): String? {
        if (NOT_MERCHANT.containsMatchIn(candidate)) {
            // "광주카드 스타벅스" 처럼 카드명과 가맹점이 섞인 경우 카드 부분만 지우고 다시 본다.
            val stripped = CARD.replace(candidate, " ")
            if (NOT_MERCHANT.containsMatchIn(stripped)) return null
            return clean(stripped, source)
        }
        val cleaned = JUNK.replace(candidate, " ")
            .replace(Regex("""\s+"""), " ")
            .trim(' ', ':', '|', '-', ',', '.', '·', '/')
        if (cleaned.length < 2) return null
        if (!cleaned.any { it in '가'..'힣' || it.isLetter() }) return null
        if (source != null && cleaned == source.displayName) return null
        if (cleaned.contains("페이") && cleaned.length <= 6) return null
        return cleaned.take(40)
    }

    /** "체크카드", "신용" 같은 말로 체크/신용을 구분한다. 없으면 null (결제수단 등록으로 정함). */
    internal fun findCardType(text: String): String? = when {
        text.contains("체크") -> CardTypes.CHECK
        text.contains("신용") -> CardTypes.CREDIT
        else -> null
    }

    internal fun findCard(text: String, source: SourceApps.Source?): String? {
        val m = CARD.find(text)
        if (m != null) {
            var name = m.groupValues[1].replace(" ", "")
            if (name in GENERIC_CARD) {
                val tag = BRACKET_TAG.findAll(text).map { it.groupValues[1] }.firstOrNull { it != "Web발신" }
                val prefix = tag ?: source?.displayName
                if (prefix != null) name = "$prefix $name"
            }
            val digits = m.groupValues[2]
            return if (digits.isNotEmpty()) "$name($digits)" else name
        }
        PAY_CARD.find(text)?.let { return "${it.groupValues[1]}(${it.groupValues[2]})" }
        return if (source?.isCardIssuer == true) source.displayName else null
    }

    internal fun findTime(text: String, postedAt: Long): Long {
        val m = DATETIME.find(text) ?: return postedAt
        val (mo, d, h, mi) = m.destructured
        return runCatching {
            val posted = Instant.ofEpochMilli(postedAt).atZone(ZONE)
            var dt = ZonedDateTime.of(posted.year, mo.toInt(), d.toInt(), h.toInt(), mi.toInt(), 0, 0, ZONE)
            // 12월 31일 알림이 1월 1일에 도착하는 경우처럼 연도를 넘어가면 작년으로 본다.
            if (dt.isAfter(posted.plusDays(1))) dt = dt.minusYears(1)
            dt.toInstant().toEpochMilli()
        }.getOrDefault(postedAt)
    }
}
