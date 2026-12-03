package com.parksh.budgetmanage.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [TransactionEntity::class, RawNotificationEntity::class, MerchantCategoryEntity::class],
    version = 2,
    exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun transactionDao(): TransactionDao
    abstract fun rawNotificationDao(): RawNotificationDao
    abstract fun merchantCategoryDao(): MerchantCategoryDao

    companion object {
        fun build(context: Context): AppDatabase =
            Room.databaseBuilder(context.applicationContext, AppDatabase::class.java, "budget.db")
                .addMigrations(MIGRATION_1_2)
                .build()

        /** 1 → 2: 해외 결제용 통화 컬럼 추가 (기존 내역은 모두 원화) */
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE transactions ADD COLUMN currency TEXT NOT NULL DEFAULT 'KRW'")
            }
        }
    }
}
