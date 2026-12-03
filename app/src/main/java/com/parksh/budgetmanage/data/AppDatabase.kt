package com.parksh.budgetmanage.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        TransactionEntity::class,
        RawNotificationEntity::class,
        MerchantCategoryEntity::class,
        PaymentMethodEntity::class,
    ],
    version = 3,
    exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun transactionDao(): TransactionDao
    abstract fun rawNotificationDao(): RawNotificationDao
    abstract fun merchantCategoryDao(): MerchantCategoryDao
    abstract fun paymentMethodDao(): PaymentMethodDao

    companion object {
        fun build(context: Context): AppDatabase =
            Room.databaseBuilder(context.applicationContext, AppDatabase::class.java, "budget.db")
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                .build()

        /** 2 → 3: 체크/신용 구분, 가맹점 이름 바꾸기 규칙, 결제수단 등록 */
        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE transactions ADD COLUMN cardType TEXT")
                db.execSQL("ALTER TABLE merchant_categories ADD COLUMN displayName TEXT")
                db.execSQL("CREATE TABLE IF NOT EXISTS payment_methods (cardName TEXT NOT NULL, cardType TEXT, PRIMARY KEY(cardName))")
            }
        }

        /** 1 → 2: 해외 결제용 통화 컬럼 추가 (기존 내역은 모두 원화) */
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE transactions ADD COLUMN currency TEXT NOT NULL DEFAULT 'KRW'")
            }
        }
    }
}
