package com.sumanonline.hisabkhata.core.di

import android.content.Context
import androidx.room.Room
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.sumanonline.hisabkhata.core.database.HisabKhataDatabase
import com.sumanonline.hisabkhata.core.database.dao.CustomerDao
import com.sumanonline.hisabkhata.core.database.dao.OutboxDao
import com.sumanonline.hisabkhata.core.database.dao.PendingPaymentDao
import com.sumanonline.hisabkhata.core.database.dao.TransactionDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    private val MIGRATION_1_2 = object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE transactions ADD COLUMN isOpeningBalance INTEGER NOT NULL DEFAULT 0")
        }
    }

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): HisabKhataDatabase {
        return Room.databaseBuilder(
            context,
            HisabKhataDatabase::class.java,
            "hisabkhata_local_db"
        ).addMigrations(MIGRATION_1_2)
            .fallbackToDestructiveMigration()
            .build()
    }

    @Provides
    fun provideCustomerDao(db: HisabKhataDatabase): CustomerDao = db.customerDao()

    @Provides
    fun provideTransactionDao(db: HisabKhataDatabase): TransactionDao = db.transactionDao()

    @Provides
    fun provideOutboxDao(db: HisabKhataDatabase): OutboxDao = db.outboxDao()

    @Provides
    fun providePendingPaymentDao(db: HisabKhataDatabase): PendingPaymentDao = db.pendingPaymentDao()
}
