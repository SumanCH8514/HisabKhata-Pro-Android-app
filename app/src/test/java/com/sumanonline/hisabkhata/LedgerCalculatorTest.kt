package com.sumanonline.hisabkhata

import com.sumanonline.hisabkhata.core.common.Constants
import com.sumanonline.hisabkhata.core.common.LedgerCalculator
import com.sumanonline.hisabkhata.core.database.entity.TransactionEntity
import com.sumanonline.hisabkhata.core.network.model.FirebaseTransactionDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LedgerCalculatorTest {

    private fun makeTx(
        id: String,
        amount: Double,
        type: String,
        date: String,
        timestamp: Long,
        balance: Double = 0.0,
        description: String = "",
        isOpeningBalance: Boolean = false
    ) = TransactionEntity(
        id = id,
        clientTxId = "client_$id",
        userId = "user_1",
        customerId = "cust_1",
        amount = amount,
        type = type,
        description = description,
        date = date,
        timestamp = timestamp,
        balance = balance,
        isOpeningBalance = isOpeningBalance
    )

    @Test
    fun testBackdatedAddRecalculatesEntireChain() {
        val t1 = makeTx("tx_2", -500.0, Constants.TX_TYPE_GAVE, "2026-04-22", 1776816000000L, -500.0)
        val t2 = makeTx("tx_3", 200.0, Constants.TX_TYPE_GOT, "2026-04-25", 1777075200000L, -300.0)
        val backdated = makeTx("tx_1", -73.0, Constants.TX_TYPE_GAVE, "2026-04-20", 1776643200000L, -373.0, "Previous due")

        val result = LedgerCalculator.recalculateLocal(listOf(t1, t2, backdated))

        assertEquals(3, result.updatedTransactions.size)
        assertEquals("tx_1", result.updatedTransactions[0].id)
        assertEquals(-73.0, result.updatedTransactions[0].balance, 0.001)
        assertEquals("tx_2", result.updatedTransactions[1].id)
        assertEquals(-573.0, result.updatedTransactions[1].balance, 0.001)
        assertEquals("tx_3", result.updatedTransactions[2].id)
        assertEquals(-373.0, result.updatedTransactions[2].balance, 0.001)
        assertEquals(-373.0, result.finalBalance, 0.001)
    }

    @Test
    fun testEditMiddleTransactionUpdatesSubsequentBalances() {
        val t1 = makeTx("tx_1", -100.0, Constants.TX_TYPE_GAVE, "2026-04-20", 1776643200000L, -100.0)
        val t2Edited = makeTx("tx_2", -300.0, Constants.TX_TYPE_GAVE, "2026-04-21", 1776729600000L, -250.0)
        val t3 = makeTx("tx_3", 150.0, Constants.TX_TYPE_GOT, "2026-04-22", 1776816000000L, -100.0)

        val result = LedgerCalculator.recalculateLocal(listOf(t3, t1, t2Edited))

        assertEquals(-100.0, result.updatedTransactions[0].balance, 0.001)
        assertEquals(-400.0, result.updatedTransactions[1].balance, 0.001)
        assertEquals(-250.0, result.updatedTransactions[2].balance, 0.001)
        assertEquals(-250.0, result.finalBalance, 0.001)
    }

    @Test
    fun testDeleteMiddleTransactionUpdatesSubsequentBalances() {
        val t1 = makeTx("tx_1", -100.0, Constants.TX_TYPE_GAVE, "2026-04-20", 1776643200000L, -100.0)
        val t3 = makeTx("tx_3", 150.0, Constants.TX_TYPE_GOT, "2026-04-22", 1776816000000L, -250.0)

        val result = LedgerCalculator.recalculateLocal(listOf(t1, t3))

        assertEquals(-100.0, result.updatedTransactions[0].balance, 0.001)
        assertEquals(50.0, result.updatedTransactions[1].balance, 0.001)
        assertEquals(50.0, result.finalBalance, 0.001)
    }

    @Test
    fun testOpeningBalanceAlwaysSortsFirst() {
        val sameTs = 1776643200000L
        val normalTx = makeTx("tx_a", 100.0, Constants.TX_TYPE_GOT, "2026-04-20", sameTs, 100.0, "Payment")
        val openingTx = makeTx(
            id = "tx_z",
            amount = -500.0,
            type = Constants.TX_TYPE_GAVE,
            date = "2026-04-20",
            timestamp = sameTs,
            balance = 0.0,
            description = "Opening Balance",
            isOpeningBalance = true
        )

        val result = LedgerCalculator.recalculateLocal(listOf(normalTx, openingTx))

        assertEquals("tx_z", result.updatedTransactions[0].id)
        assertEquals(-500.0, result.updatedTransactions[0].balance, 0.001)
        assertEquals("tx_a", result.updatedTransactions[1].id)
        assertEquals(-400.0, result.updatedTransactions[1].balance, 0.001)
        assertEquals(-400.0, result.finalBalance, 0.001)
    }

    @Test
    fun testCloudRecalculationRepairsSandipGhoraiDrift() {
        val baseTs = 1776643200000L
        val dayMs = 86_400_000L
        val entries = listOf(
            LedgerCalculator.CloudTransactionEntry(
                "tx_01",
                FirebaseTransactionDto("u1", "c1", -73.0, "GAVE", "Previous due", "2026-04-20", baseTs, -3455.0)
            ),
            LedgerCalculator.CloudTransactionEntry(
                "tx_02",
                FirebaseTransactionDto("u1", "c1", -848.0, "GAVE", "Item 2", "2026-04-21", baseTs + dayMs, -3382.0)
            ),
            LedgerCalculator.CloudTransactionEntry(
                "tx_03",
                FirebaseTransactionDto("u1", "c1", -1000.0, "GAVE", "Item 3", "2026-04-22", baseTs + 2 * dayMs, -3492.0)
            ),
            LedgerCalculator.CloudTransactionEntry(
                "tx_04",
                FirebaseTransactionDto("u1", "c1", 1811.0, "GOT", "Payment", "2026-04-23", baseTs + 3 * dayMs, -3492.0)
            )
        )

        val result = LedgerCalculator.recalculateCloud(entries)

        assertEquals(-73.0, result.updatedEntries[0].dto.balance, 0.001)
        assertEquals(-921.0, result.updatedEntries[1].dto.balance, 0.001)
        assertEquals(-1921.0, result.updatedEntries[2].dto.balance, 0.001)
        assertEquals(-110.0, result.updatedEntries[3].dto.balance, 0.001)
        assertEquals(-110.0, result.finalBalance, 0.001)
        assertTrue(result.changedEntries.size == 4)
    }
}
