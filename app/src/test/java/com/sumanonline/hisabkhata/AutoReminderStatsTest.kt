package com.sumanonline.hisabkhata

import com.sumanonline.hisabkhata.core.database.entity.CustomerEntity
import com.sumanonline.hisabkhata.feature.autoreminder.AutoReminderViewModel
import com.sumanonline.hisabkhata.feature.autoreminder.ReminderLogItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneOffset

class AutoReminderStatsTest {

    private fun customer(
        id: String,
        name: String,
        email: String,
        balance: Double
    ) = CustomerEntity(
        id = id,
        userId = "merchant_1",
        name = name,
        email = email,
        balance = balance
    )

    @Test
    fun zeroLogsReturnsZeroMetrics() {
        val c1 = customer("c1", "Asha", "asha@example.com", -500.0)
        val c2 = customer("c2", "Bikram", "", -250.0)
        val awaiting = listOf(c1, c2)

        val stats = AutoReminderViewModel.calculateReminderStats(
            allCustomers = awaiting,
            awaitingCustomers = awaiting,
            logs = emptyList()
        )

        assertEquals(0, stats.dispatchedCount)
        assertEquals(0, stats.deliveredCount)
        assertEquals(0, stats.failedCount)
        assertEquals(0.0, stats.totalRemindedDues, 0.001)
        assertEquals(0, stats.remindedCustomerCount)
        assertEquals(0, stats.deliveryRate)
        assertEquals(2, stats.awaitingCount)
        assertEquals(1, stats.eligibleEmailCount)
    }

    @Test
    fun duplicateRemindersToSameCustomerDoNotDoubleCountReceivable() {
        val c1 = customer("c1", "Rahul", "rahul@example.com", -1650.50)
        val c2 = customer("c2", "Poulami", "poulami@example.com", -350.25)
        val customers = listOf(c1, c2)

        val logs = listOf(
            ReminderLogItem(
                id = "l1",
                customerId = "c1",
                customerName = "Rahul",
                customerEmail = "rahul@example.com",
                amount = 2000.0,
                timestamp = 1000L,
                status = "Delivered"
            ),
            ReminderLogItem(
                id = "l2",
                customerId = "c1",
                customerName = "Rahul",
                customerEmail = "rahul@example.com",
                amount = 1800.0,
                timestamp = 2000L,
                status = "Delivered"
            ),
            ReminderLogItem(
                id = "l3",
                customerId = "c2",
                customerName = "Poulami",
                customerEmail = "poulami@example.com",
                amount = 350.25,
                timestamp = 3000L,
                status = "Delivered"
            )
        )

        val stats = AutoReminderViewModel.calculateReminderStats(
            allCustomers = customers,
            awaitingCustomers = customers,
            logs = logs
        )

        assertEquals(3, stats.dispatchedCount)
        assertEquals(3, stats.deliveredCount)
        assertEquals(0, stats.failedCount)
        assertEquals(2000.75, stats.totalRemindedDues, 0.001)
        assertEquals(2, stats.remindedCustomerCount)
        assertEquals(100, stats.deliveryRate)
    }

    @Test
    fun settledAndAdvanceCustomersAreExcludedFromRemindedDues() {
        val settled = customer("c1", "Settled", "settled@example.com", 0.0)
        val advance = customer("c2", "Advance", "advance@example.com", 400.0)
        val stillDue = customer("c3", "Due", "due@example.com", -125.75)

        val logs = listOf(
            ReminderLogItem(id = "l1", customerId = "c1", customerEmail = "settled@example.com", amount = 500.0, status = "Delivered"),
            ReminderLogItem(id = "l2", customerId = "c2", customerEmail = "advance@example.com", amount = 800.0, status = "Delivered"),
            ReminderLogItem(id = "l3", customerId = "c3", customerEmail = "due@example.com", amount = 250.0, status = "Delivered")
        )

        val stats = AutoReminderViewModel.calculateReminderStats(
            allCustomers = listOf(settled, advance, stillDue),
            awaitingCustomers = listOf(stillDue),
            logs = logs
        )

        assertEquals(125.75, stats.totalRemindedDues, 0.001)
        assertEquals(1, stats.remindedCustomerCount)
        assertEquals(3, stats.dispatchedCount)
        assertEquals(100, stats.deliveryRate)
    }

    @Test
    fun failedLogsDoNotAddToRemindedDuesAndAffectDeliveryRate() {
        val c1 = customer("c1", "A", "a@example.com", -1000.0)
        val c2 = customer("c2", "B", "b@example.com", -2000.0)

        val logs = listOf(
            ReminderLogItem(id = "l1", customerId = "c1", customerEmail = "a@example.com", amount = 1000.0, status = "Delivered"),
            ReminderLogItem(id = "l2", customerId = "c2", customerEmail = "b@example.com", amount = 2000.0, status = "Failed", errorMessage = "SMTP timeout")
        )

        val stats = AutoReminderViewModel.calculateReminderStats(
            allCustomers = listOf(c1, c2),
            awaitingCustomers = listOf(c1, c2),
            logs = logs
        )

        assertEquals(2, stats.dispatchedCount)
        assertEquals(1, stats.deliveredCount)
        assertEquals(1, stats.failedCount)
        assertEquals(50, stats.deliveryRate)
        assertEquals(1000.0, stats.totalRemindedDues, 0.001)
        assertEquals(1, stats.remindedCustomerCount)
    }

    @Test
    fun matchesCustomerByEmailWhenCustomerIdIsMissing() {
        val c1 = customer("c1", "Arkadyuti", "koley07.arkadyuti@gmail.com", -24375.0)
        val logs = listOf(
            ReminderLogItem(
                id = "l1",
                customerId = "",
                customerName = "Arkadyuti",
                customerEmail = "KOLEY07.ARKADYUTI@GMAIL.COM",
                amount = 10000.0,
                status = "Sent"
            )
        )

        val stats = AutoReminderViewModel.calculateReminderStats(
            allCustomers = listOf(c1),
            awaitingCustomers = listOf(c1),
            logs = logs
        )

        assertEquals(24375.0, stats.totalRemindedDues, 0.001)
        assertEquals(1, stats.remindedCustomerCount)
        assertEquals(100, stats.deliveryRate)
    }

    @Test
    fun emailValidatorRejectsInvalidAddresses() {
        assertTrue(AutoReminderViewModel.isValidEmail("user@example.com"))
        assertFalse(AutoReminderViewModel.isValidEmail(""))
        assertFalse(AutoReminderViewModel.isValidEmail("not-an-email"))
        assertFalse(AutoReminderViewModel.isValidEmail("user@invalid"))
    }

    @Test
    fun groupsLogsByMonthAndDayNewestFirstWithDeliveredTotals() {
        val zone = ZoneOffset.UTC
        fun millis(year: Int, month: Int, day: Int, hour: Int) =
            LocalDateTime.of(year, month, day, hour, 0).toInstant(zone).toEpochMilli()

        val now = millis(2026, 11, 29, 12)
        val logs = listOf(
            ReminderLogItem(id = "oct1", amount = 500.0, timestamp = millis(2026, 10, 15, 10), status = "Delivered"),
            ReminderLogItem(id = "nov28_am", amount = 200.0, timestamp = millis(2026, 11, 28, 9), status = "Delivered"),
            ReminderLogItem(id = "nov28_pm", amount = 999.0, timestamp = millis(2026, 11, 28, 18), status = "Failed"),
            ReminderLogItem(id = "nov29_1", amount = 300.0, timestamp = millis(2026, 11, 29, 8), status = "Delivered"),
            ReminderLogItem(id = "nov29_2", amount = 150.0, timestamp = millis(2026, 11, 29, 11), status = "Delivered")
        )

        val groups = AutoReminderViewModel.groupLogsByMonthAndDay(
            logs = logs,
            nowMillis = now,
            zoneId = zone
        )

        assertEquals(2, groups.size)
        assertEquals("2026-11", groups[0].monthKey)
        assertEquals("2026-10", groups[1].monthKey)

        val nov = groups[0]
        assertEquals(2, nov.days.size)
        assertEquals(4, nov.totalCount)
        assertEquals(3, nov.deliveredCount)
        assertEquals(1, nov.failedCount)
        assertEquals(650.0, nov.totalAmount, 0.001)

        val todayGroup = nov.days[0]
        assertEquals("2026-11-29", todayGroup.dayKey)
        assertTrue(todayGroup.label.startsWith("Today • "))
        assertEquals(listOf("nov29_2", "nov29_1"), todayGroup.logs.map { it.id })
        assertEquals(450.0, todayGroup.totalAmount, 0.001)

        val yesterdayGroup = nov.days[1]
        assertEquals("2026-11-28", yesterdayGroup.dayKey)
        assertTrue(yesterdayGroup.label.startsWith("Yesterday • "))
        assertEquals(1, yesterdayGroup.deliveredCount)
        assertEquals(1, yesterdayGroup.failedCount)
        assertEquals(200.0, yesterdayGroup.totalAmount, 0.001)
    }
}
