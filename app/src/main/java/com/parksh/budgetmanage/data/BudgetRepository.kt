package com.parksh.budgetmanage.data

import com.parksh.budgetmanage.parser.Categories
import com.parksh.budgetmanage.parser.CategoryClassifier
import com.parksh.budgetmanage.parser.Deduplicator
import com.parksh.budgetmanage.parser.ParsedPayment
import com.parksh.budgetmanage.parser.PaymentParser
import com.parksh.budgetmanage.parser.PaymentType
import com.parksh.budgetmanage.parser.RawNotification
import com.parksh.budgetmanage.parser.SourceApps
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.YearMonth

class BudgetRepository(private val db: AppDatabase, private val prefs: AppPrefs) {

    private val txDao = db.transactionDao()
    private val rawDao = db.rawNotificationDao()
    private val merchantDao = db.merchantCategoryDao()
    private val paymentDao = db.paymentMethodDao()

    fun observeCardNames(): Flow<List<String>> = txDao.observeCardNames()
    fun observePaymentMethods(): Flow<List<PaymentMethodEntity>> = paymentDao.observeAll()
    fun observeRecent(): Flow<List<TransactionEntity>> = txDao.observeRecent()

    /** 결제수단을 체크/신용으로 등록하고, 같은 카드의 지난 내역에도 모두 적용한다. */
    suspend fun setCardType(cardName: String, cardType: String?) {
        paymentDao.upsert(PaymentMethodEntity(cardName, cardType))
        txDao.updateCardType(cardName, cardType)
    }

    /** 등록된 결제수단이 있으면 그 구분을 우선한다. */
    private suspend fun resolveCardType(cardName: String?, parsed: String?): String? =
        cardName?.let { paymentDao.get(it) }?.cardType ?: parsed

    /** 사용자가 정한 가맹점 규칙 (이름 바꾸기·카테고리) */
    private suspend fun merchantRule(merchant: String?): MerchantCategoryEntity? =
        merchant?.let { CategoryClassifier.merchantKey(it) }?.takeIf { it.isNotEmpty() }?.let { merchantDao.get(it) }

    /** 알림이 거의 동시에 여러 개 와도 중복 판정이 꼬이지 않도록 한 번에 하나씩 처리한다. */
    private val mutex = Mutex()

    fun observeMonth(month: YearMonth): Flow<List<TransactionEntity>> {
        val zone = PaymentParser.ZONE
        val start = month.atDay(1).atStartOfDay(zone).toInstant().toEpochMilli()
        val end = month.plusMonths(1).atDay(1).atStartOfDay(zone).toInstant().toEpochMilli()
        return txDao.observeBetween(start, end)
    }

    /** [from, to) 날짜 구간의 모든 내역 (대시보드용) */
    fun observeRange(from: java.time.LocalDate, to: java.time.LocalDate): Flow<List<TransactionEntity>> {
        val zone = PaymentParser.ZONE
        return txDao.observeBetween(
            from.atStartOfDay(zone).toInstant().toEpochMilli(),
            to.atStartOfDay(zone).toInstant().toEpochMilli(),
        )
    }

    /** [from, to) 원화 지출 합계 (환불 차감, 출금은 선택) */
    suspend fun spendBetween(from: java.time.LocalDate, to: java.time.LocalDate, includeWithdrawals: Boolean): Long {
        val zone = PaymentParser.ZONE
        return txDao.sumSpend(
            from.atStartOfDay(zone).toInstant().toEpochMilli(),
            to.atStartOfDay(zone).toInstant().toEpochMilli(),
            if (includeWithdrawals) 1 else 0,
        )
    }

    fun observeRawLogs(limit: Int = 300): Flow<List<RawNotificationEntity>> = rawDao.observeRecent(limit)

    fun observeLearnedCategories(): Flow<List<MerchantCategoryEntity>> = merchantDao.observeAll()

    /** 알림 리스너에서 호출된다. */
    suspend fun ingest(raw: RawNotification): Unit = mutex.withLock {
        // 같은 알림이 갱신되며 다시 올라오는 경우는 무시
        if (rawDao.countSame(raw.packageName, raw.title, raw.text, raw.postedAt - REPOST_WINDOW_MS) > 0) return@withLock

        val source = SourceApps.find(raw.packageName)
        purgeOldLogsIfNeeded(raw.postedAt)
        // 기본 목록에 있거나, 사용자가 '항상 기록'으로 지정한 앱
        val trusted = SourceApps.isTrusted(raw) || raw.packageName in prefs.trustedPackages.value
        val parsed = PaymentParser.parse(raw, source)

        // 입금은 설정에서 켰을 때만 수입으로 기록한다.
        if (parsed?.type == PaymentType.DEPOSIT && !prefs.recordDeposits.value) return@withLock

        when {
            parsed == null -> {
                // 등록된 앱인데 금액이 있는 알림은 나중에 규칙을 보강할 수 있게 남긴다.
                if (trusted && PaymentParser.hasAmount(raw.fullText)) {
                    logRaw(raw, source?.displayName, RawStatus.UNPARSED, null)
                }
            }
            !trusted -> logRaw(raw, source?.displayName, RawStatus.CANDIDATE, null)
            else -> {
                val (txId, isNew) = record(parsed)
                logRaw(raw, source?.displayName, if (isNew) RawStatus.PARSED else RawStatus.DUPLICATE, txId)
            }
        }
    }

    /** 알림 로그 화면에서 "가계부에 추가"를 눌렀을 때. */
    suspend fun addFromRaw(rawId: Long): Boolean = mutex.withLock {
        val entity = rawDao.get(rawId) ?: return@withLock false
        val raw = RawNotification(entity.packageName, entity.title, entity.text, entity.postedAt)
        val parsed = PaymentParser.parse(raw) ?: return@withLock false
        val (txId, _) = record(parsed)
        rawDao.updateStatus(rawId, RawStatus.PARSED, txId)
        true
    }

    suspend fun clearRawLogs() = rawDao.clear()

    /** 미등록 앱을 '항상 기록'으로 지정하고, 그 앱의 지난 후보 알림도 가계부에 넣는다. */
    suspend fun trustApp(packageName: String): Int {
        prefs.trust(packageName)
        return rawDao.candidateIds(packageName).count { addFromRaw(it) }
    }

    fun untrustApp(packageName: String) = prefs.untrust(packageName)

    private var lastPurge = 0L

    /** 알림 원문 로그는 90일만 보관한다. 하루에 한 번만 정리한다. */
    private suspend fun purgeOldLogsIfNeeded(now: Long) {
        if (now - lastPurge < DAY_MS) return
        lastPurge = now
        rawDao.deleteBefore(now - LOG_RETENTION_MS)
    }

    // ---------- 백업 ----------

    suspend fun exportBackup(): BackupData =
        BackupData(txDao.getAll(), merchantDao.getAll(), prefs.trustedPackages.value, paymentDao.getAll())

    /** 백업 파일의 내역 중 지금 없는 것만 추가한다. 추가된 건수를 돌려준다. */
    suspend fun importBackup(data: BackupData): Int = mutex.withLock {
        var added = 0
        data.transactions.forEach { t ->
            if (txDao.countSame(t.occurredAt, t.amount, t.type, t.merchant) == 0) {
                txDao.insert(t.copy(id = 0))
                added++
            }
        }
        val existingKeys = merchantDao.getAll().map { it.merchantKey }.toSet()
        data.learnedCategories.filter { it.merchantKey !in existingKeys }.forEach { merchantDao.upsert(it) }
        prefs.replaceTrusted(prefs.trustedPackages.value + data.trustedPackages)
        val knownCards = paymentDao.getAll().map { it.cardName }.toSet()
        data.paymentMethods.filter { it.cardName !in knownCards }.forEach { paymentDao.upsert(it) }
        added
    }

    /** 수동 입력/수정 저장. 카테고리를 바꾸면 그 가맹점은 다음부터 같은 카테고리로 분류한다. */
    /**
     * 수동 입력/수정 저장.
     * remember 가 true 면 고친 내용을 규칙으로 기억해서 같은 가맹점·결제수단에 앞으로(그리고 지난 자동 내역에도) 적용한다.
     */
    suspend fun save(tx: TransactionEntity, remember: Boolean = true) {
        val merchant = tx.merchant.trim()
        val cardName = tx.cardName?.trim()?.ifBlank { null }
        val cleaned = tx.copy(merchant = merchant.ifBlank { UNKNOWN_MERCHANT }, cardName = cardName)
        val old = if (cleaned.id != 0L) txDao.get(cleaned.id) else null
        if (cleaned.id == 0L) txDao.insert(cleaned) else txDao.update(cleaned)
        if (!remember) return

        if (merchant.isNotBlank() && merchant != UNKNOWN_MERCHANT) {
            learn(merchant, cleaned.category)
            // 알림 속 이름을 바꿨으면, 다음부터 그 이름이 오면 바꾼 이름으로 기록한다.
            val renamedFrom = old?.merchant?.takeIf { it != merchant && it != UNKNOWN_MERCHANT }
            if (renamedFrom != null) {
                val key = CategoryClassifier.merchantKey(renamedFrom)
                if (key.isNotEmpty()) merchantDao.upsert(MerchantCategoryEntity(key, cleaned.category, displayName = merchant))
                txDao.renameAutoMerchant(renamedFrom, merchant)
            }
            if (old == null || old.category != cleaned.category || renamedFrom != null) {
                txDao.updateAutoCategoryForMerchant(merchant, cleaned.category)
            }
        }
        if (cardName != null && cleaned.cardType != null && cleaned.cardType != old?.cardType) {
            setCardType(cardName, cleaned.cardType)
        }
    }

    suspend fun delete(tx: TransactionEntity) = txDao.delete(tx)

    /** 삭제 되돌리기: 같은 id 로 다시 넣는다. */
    suspend fun restore(tx: TransactionEntity) {
        txDao.insert(tx)
    }

    private suspend fun learn(merchant: String, category: String) {
        if (merchant == UNKNOWN_MERCHANT) return
        val key = CategoryClassifier.merchantKey(merchant)
        if (key.isEmpty()) return
        val existing = merchantDao.get(key)
        merchantDao.upsert(MerchantCategoryEntity(key, category, displayName = existing?.displayName))
    }

    private suspend fun learnedMap(): Map<String, String> =
        merchantDao.getAll().associate { it.merchantKey to it.category }

    /** 중복이면 기존 내역에 합치고 (id, false), 새 결제면 추가하고 (id, true). */
    private suspend fun record(parsed: ParsedPayment): Pair<Long, Boolean> {
        val type = when (parsed.type) {
            PaymentType.CANCEL -> TxType.REFUND
            PaymentType.WITHDRAWAL -> TxType.WITHDRAWAL
            PaymentType.APPROVAL -> TxType.EXPENSE
            PaymentType.DEPOSIT -> TxType.INCOME
        }
        val from = parsed.occurredAt - Deduplicator.WINDOW_MS
        val to = parsed.occurredAt + Deduplicator.WINDOW_MS

        // 체크카드 결제 뒤에 같은 금액의 계좌 출금 알림이 오면 결제 한 건으로 본다.
        if (type == TxType.WITHDRAWAL) {
            val payment = txDao.findAutoNear(parsed.amount, TxType.EXPENSE, from, to)
                .firstOrNull { it.sourcePackage != parsed.sourcePackage && it.currency == parsed.currency }
            if (payment != null) return payment.id to false
        }
        // 반대로 출금 알림이 먼저 왔으면 그 출금을 지우고 결제로 기록한다.
        if (type == TxType.EXPENSE) {
            txDao.findAutoNear(parsed.amount, TxType.WITHDRAWAL, from, to)
                .filter { it.sourcePackage != parsed.sourcePackage && it.currency == parsed.currency }
                .forEach { txDao.delete(it) }
        }

        val near = txDao.findAutoNear(parsed.amount, type, from, to)
        val dup = near.firstOrNull { Deduplicator.isDuplicate(it.toParsed(), parsed) }
        if (dup != null) {
            val merged = Deduplicator.merge(dup.toParsed(), parsed)
            val mergedRule = merchantRule(merged.merchant)
            val merchant = mergedRule?.displayName ?: merged.merchant ?: UNKNOWN_MERCHANT
            val category = if (type != TxType.WITHDRAWAL && merchant != dup.merchant &&
                dup.category == CategoryClassifier.classifyPayment(dup.merchant, learnedMap())
            ) {
                CategoryClassifier.classifyPayment(merchant, learnedMap())
            } else {
                dup.category
            }
            txDao.update(
                dup.copy(
                    merchant = merchant,
                    cardName = merged.cardName,
                    cardType = resolveCardType(merged.cardName, merged.cardType ?: dup.cardType),
                    occurredAt = merged.occurredAt,
                    category = if (mergedRule != null && mergedRule.category in categoriesForType(type)) mergedRule.category else category,
                )
            )
            return dup.id to false
        }

        // 사용자가 정해 둔 가맹점 규칙이 있으면 그 이름과 카테고리를 우선한다.
        val rule = merchantRule(parsed.merchant)
        val merchant = rule?.displayName ?: parsed.merchant ?: if (type == TxType.INCOME) "입금" else UNKNOWN_MERCHANT
        val category = if (rule != null && rule.category in categoriesForType(type)) {
            rule.category
        } else if (type == TxType.WITHDRAWAL) {
            CategoryClassifier.classifyWithdrawal(parsed.merchant, parsed.rawText, learnedMap())
        } else if (type == TxType.INCOME) {
            CategoryClassifier.classifyIncome(parsed.merchant, parsed.rawText, learnedMap())
        } else {
            CategoryClassifier.classifyPayment(parsed.merchant, learnedMap())
        }
        val id = txDao.insert(
            TransactionEntity(
                amount = parsed.amount,
                type = type,
                merchant = merchant,
                category = category,
                cardName = parsed.cardName,
                cardType = resolveCardType(parsed.cardName, parsed.cardType),
                sourcePackage = parsed.sourcePackage,
                sourceName = parsed.sourceName,
                occurredAt = parsed.occurredAt,
                isAuto = true,
                currency = parsed.currency,
            )
        )
        return id to true
    }

    private suspend fun logRaw(raw: RawNotification, sourceName: String?, status: String, txId: Long?) {
        rawDao.insert(
            RawNotificationEntity(
                packageName = raw.packageName,
                sourceName = sourceName,
                title = raw.title,
                text = raw.text,
                postedAt = raw.postedAt,
                status = status,
                transactionId = txId,
            )
        )
    }

    private fun TransactionEntity.toParsed() = ParsedPayment(
        amount = amount,
        type = when (type) {
            TxType.REFUND -> PaymentType.CANCEL
            TxType.WITHDRAWAL -> PaymentType.WITHDRAWAL
            TxType.INCOME -> PaymentType.DEPOSIT
            else -> PaymentType.APPROVAL
        },
        merchant = merchant.takeIf { it != UNKNOWN_MERCHANT },
        cardName = cardName,
        occurredAt = occurredAt,
        sourcePackage = sourcePackage.orEmpty(),
        sourceName = sourceName.orEmpty(),
        isFromCardIssuer = SourceApps.find(sourcePackage)?.isCardIssuer ?: false,
        currency = currency,
        cardType = cardType,
    )

    private fun categoriesForType(type: String): List<String> = when (type) {
        TxType.WITHDRAWAL -> Categories.withdrawal
        TxType.INCOME -> Categories.income
        else -> Categories.all
    }

    companion object {
        private const val REPOST_WINDOW_MS = 10 * 60 * 1000L
        private const val DAY_MS = 24 * 60 * 60 * 1000L
        private const val LOG_RETENTION_MS = 90 * DAY_MS
    }
}
