package com.parksh.budgetmanage.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface TransactionDao {
    @Query("SELECT * FROM transactions WHERE occurredAt >= :start AND occurredAt < :end ORDER BY occurredAt DESC")
    fun observeBetween(start: Long, end: Long): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE id = :id")
    suspend fun get(id: Long): TransactionEntity?

    @Query("SELECT * FROM transactions WHERE isAuto = 1 AND amount = :amount AND type = :type AND occurredAt BETWEEN :from AND :to")
    suspend fun findAutoNear(amount: Long, type: String, from: Long, to: Long): List<TransactionEntity>

    @Insert
    suspend fun insert(tx: TransactionEntity): Long

    @Update
    suspend fun update(tx: TransactionEntity)

    @Delete
    suspend fun delete(tx: TransactionEntity)

    @Query(
        """SELECT COALESCE(SUM(CASE
            WHEN type = 'EXPENSE' THEN amount
            WHEN type = 'REFUND' THEN -amount
            WHEN type = 'WITHDRAWAL' AND :includeWithdrawals = 1 THEN amount
            ELSE 0 END), 0)
        FROM transactions WHERE currency = 'KRW' AND occurredAt >= :start AND occurredAt < :end"""
    )
    suspend fun sumSpend(start: Long, end: Long, includeWithdrawals: Int): Long

    @Query("SELECT DISTINCT cardName FROM transactions WHERE cardName IS NOT NULL AND cardName != '' ORDER BY cardName")
    fun observeCardNames(): Flow<List<String>>

    @Query("UPDATE transactions SET cardType = :cardType WHERE cardName = :cardName")
    suspend fun updateCardType(cardName: String, cardType: String?)

    @Query("UPDATE transactions SET merchant = :newName WHERE merchant = :oldName AND isAuto = 1")
    suspend fun renameAutoMerchant(oldName: String, newName: String)

    /** 직접 입력 자동완성용 최근 내역 */
    @Query("SELECT * FROM transactions WHERE merchant != '알 수 없음' ORDER BY occurredAt DESC LIMIT 400")
    fun observeRecent(): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions ORDER BY occurredAt")
    suspend fun getAll(): List<TransactionEntity>

    @Query("SELECT COUNT(*) FROM transactions WHERE occurredAt = :occurredAt AND amount = :amount AND type = :type AND merchant = :merchant")
    suspend fun countSame(occurredAt: Long, amount: Long, type: String, merchant: String): Int

    @Query("UPDATE transactions SET category = :category WHERE merchant = :merchant AND isAuto = 1")
    suspend fun updateAutoCategoryForMerchant(merchant: String, category: String)
}

@Dao
interface RawNotificationDao {
    @Query("SELECT * FROM raw_notifications ORDER BY postedAt DESC LIMIT :limit")
    fun observeRecent(limit: Int): Flow<List<RawNotificationEntity>>

    @Query("SELECT * FROM raw_notifications WHERE id = :id")
    suspend fun get(id: Long): RawNotificationEntity?

    @Query("SELECT COUNT(*) FROM raw_notifications WHERE packageName = :pkg AND title = :title AND text = :text AND postedAt >= :since")
    suspend fun countSame(pkg: String, title: String, text: String, since: Long): Int

    @Insert
    suspend fun insert(raw: RawNotificationEntity): Long

    @Query("UPDATE raw_notifications SET status = :status, transactionId = :txId WHERE id = :id")
    suspend fun updateStatus(id: Long, status: String, txId: Long?)

    @Query("SELECT id FROM raw_notifications WHERE packageName = :pkg AND status = 'CANDIDATE'")
    suspend fun candidateIds(pkg: String): List<Long>

    @Query("DELETE FROM raw_notifications WHERE postedAt < :before")
    suspend fun deleteBefore(before: Long)

    @Query("DELETE FROM raw_notifications")
    suspend fun clear()
}

@Dao
interface MerchantCategoryDao {
    @Query("SELECT * FROM merchant_categories")
    fun observeAll(): Flow<List<MerchantCategoryEntity>>

    @Query("SELECT * FROM merchant_categories")
    suspend fun getAll(): List<MerchantCategoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: MerchantCategoryEntity)

    @Query("SELECT * FROM merchant_categories WHERE merchantKey = :key")
    suspend fun get(key: String): MerchantCategoryEntity?
}

@Dao
interface PaymentMethodDao {
    @Query("SELECT * FROM payment_methods")
    fun observeAll(): Flow<List<PaymentMethodEntity>>

    @Query("SELECT * FROM payment_methods")
    suspend fun getAll(): List<PaymentMethodEntity>

    @Query("SELECT * FROM payment_methods WHERE cardName = :cardName")
    suspend fun get(cardName: String): PaymentMethodEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: PaymentMethodEntity)
}
