package com.sumanonline.hisabkhata.core.common

import com.sumanonline.hisabkhata.core.database.entity.TransactionEntity
import com.sumanonline.hisabkhata.core.network.model.FirebaseTransactionDto
import java.math.BigDecimal
import java.math.RoundingMode
import kotlin.math.abs

object LedgerCalculator {

    data class LocalRecalculationResult(
        val updatedTransactions: List<TransactionEntity>,
        val changedTransactions: List<TransactionEntity>,
        val finalBalance: Double
    )

    data class CloudTransactionEntry(
        val id: String,
        val dto: FirebaseTransactionDto
    )

    data class CloudRecalculationResult(
        val updatedEntries: List<CloudTransactionEntry>,
        val changedEntries: List<CloudTransactionEntry>,
        val finalBalance: Double
    )

    fun normalizeAmount(amount: Double): Double {
        if (amount.isNaN() || amount.isInfinite()) return 0.0
        return BigDecimal.valueOf(amount)
            .setScale(2, RoundingMode.HALF_UP)
            .toDouble()
    }

    fun signedAmount(amount: Double, type: String): Double {
        val normalized = normalizeAmount(amount)
        return when {
            type.equals(Constants.TX_TYPE_GAVE, ignoreCase = true) -> -abs(normalized)
            type.equals(Constants.TX_TYPE_GOT, ignoreCase = true) -> abs(normalized)
            else -> normalized
        }
    }

    fun isOpeningTransaction(tx: TransactionEntity): Boolean {
        return tx.isOpeningBalance || tx.description.trim().equals("Opening Balance", ignoreCase = true)
    }

    fun isOpeningTransaction(dto: FirebaseTransactionDto): Boolean {
        return dto.isOpeningBalance == true || dto.description.trim().equals("Opening Balance", ignoreCase = true)
    }

    fun sortChronologically(transactions: List<TransactionEntity>): List<TransactionEntity> {
        return transactions.sortedWith(
            compareBy<TransactionEntity> { if (isOpeningTransaction(it)) 0 else 1 }
                .thenBy { DateUtils.getResolvedTimestamp(it.date, it.timestamp) }
                .thenBy { it.id }
        )
    }

    fun sortCloudChronologically(entries: List<CloudTransactionEntry>): List<CloudTransactionEntry> {
        return entries.sortedWith(
            compareBy<CloudTransactionEntry> { if (isOpeningTransaction(it.dto)) 0 else 1 }
                .thenBy { DateUtils.getResolvedTimestamp(it.dto.date, it.dto.timestamp) }
                .thenBy { it.id }
        )
    }

    fun recalculateLocal(transactions: List<TransactionEntity>): LocalRecalculationResult {
        val sorted = sortChronologically(transactions)
        var running = BigDecimal.ZERO
        val updated = ArrayList<TransactionEntity>(sorted.size)
        val changed = mutableListOf<TransactionEntity>()

        for (tx in sorted) {
            val resolvedSigned = signedAmount(tx.amount, tx.type)
            running = running.add(BigDecimal.valueOf(resolvedSigned)).setScale(2, RoundingMode.HALF_UP)
            val newBalance = running.toDouble()
            val newTx = tx.copy(
                amount = resolvedSigned,
                balance = newBalance
            )
            updated.add(newTx)
            if (abs(tx.balance - newBalance) >= 0.005 || abs(tx.amount - resolvedSigned) >= 0.005) {
                changed.add(newTx)
            }
        }

        val finalBal = running.setScale(2, RoundingMode.HALF_UP).toDouble()
        return LocalRecalculationResult(
            updatedTransactions = updated,
            changedTransactions = changed,
            finalBalance = finalBal
        )
    }

    fun recalculateCloud(entries: List<CloudTransactionEntry>): CloudRecalculationResult {
        val sorted = sortCloudChronologically(entries)
        var running = BigDecimal.ZERO
        val updated = ArrayList<CloudTransactionEntry>(sorted.size)
        val changed = mutableListOf<CloudTransactionEntry>()

        for (entry in sorted) {
            val dto = entry.dto
            val resolvedSigned = signedAmount(dto.amount, dto.type)
            running = running.add(BigDecimal.valueOf(resolvedSigned)).setScale(2, RoundingMode.HALF_UP)
            val newBalance = running.toDouble()
            val newDto = dto.copy(
                amount = resolvedSigned,
                balance = newBalance
            )
            val updatedEntry = CloudTransactionEntry(id = entry.id, dto = newDto)
            updated.add(updatedEntry)
            if (abs(dto.balance - newBalance) >= 0.005 || abs(dto.amount - resolvedSigned) >= 0.005) {
                changed.add(updatedEntry)
            }
        }

        val finalBal = running.setScale(2, RoundingMode.HALF_UP).toDouble()
        return CloudRecalculationResult(
            updatedEntries = updated,
            changedEntries = changed,
            finalBalance = finalBal
        )
    }
}
