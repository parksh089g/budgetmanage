package com.parksh.budgetmanage.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

object TxType {
    const val EXPENSE = "EXPENSE"
    const val REFUND = "REFUND"
    const val INCOME = "INCOME"
    /** 결제가 아닌 계좌 출금 (보험·적금·페이 충전·이체). 지출 합계에 넣지 않는다. */
    const val WITHDRAWAL = "WITHDRAWAL"
}

const val UNKNOWN_MERCHANT = "알 수 없음"

@Entity(tableName = "transactions", indices = [Index("occurredAt"), Index("merchant")])
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val amount: Long,
    /** [TxType] */
    val type: String,
    val merchant: String,
    val category: String,
    val cardName: String?,
    val sourcePackage: String?,
    val sourceName: String?,
    val occurredAt: Long,
    val memo: String = "",
    /** 알림에서 자동으로 기록된 내역이면 true */
    val isAuto: Boolean,
    val createdAt: Long = System.currentTimeMillis(),
    /** ISO 통화 코드. KRW 가 아니면 해외 결제로 따로 모아 보여 준다. amount 는 최소 단위(원, 센트). */
    @ColumnInfo(defaultValue = "KRW")
    val currency: String = "KRW",
    /** CHECK / CREDIT / null(모름). 결제수단 등록이 있으면 그걸 따른다. */
    val cardType: String? = null,
)

object RawStatus {
    /** 파싱해서 가계부에 새로 기록함 */
    const val PARSED = "PARSED"
    /** 이미 기록된 결제와 같은 건이라 합침 */
    const val DUPLICATE = "DUPLICATE"
    /** 등록된 앱의 알림인데 결제 문구를 읽지 못함 (규칙 보강 필요) */
    const val UNPARSED = "UNPARSED"
    /** 등록되지 않은 앱의 결제 같은 알림 (직접 추가 가능) */
    const val CANDIDATE = "CANDIDATE"
}

@Entity(tableName = "raw_notifications", indices = [Index("postedAt")])
data class RawNotificationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val packageName: String,
    val sourceName: String?,
    val title: String,
    val text: String,
    val postedAt: Long,
    val status: String,
    val transactionId: Long?,
)

/** 사용자가 고친 가맹점 → 카테고리 기억 */
/** 사용자가 정한 가맹점 규칙: 카테고리, 그리고 이름을 바꿨다면 바꾼 이름 */
@Entity(tableName = "merchant_categories")
data class MerchantCategoryEntity(
    @PrimaryKey val merchantKey: String,
    val category: String,
    /** 알림 속 이름 대신 보여 줄 이름 (예: 주식회사 우아한형제들 → 배달의민족) */
    val displayName: String? = null,
)

/** 사용자가 등록한 결제수단: 카드 이름별 체크/신용 */
@Entity(tableName = "payment_methods")
data class PaymentMethodEntity(
    @PrimaryKey val cardName: String,
    val cardType: String?,
)
