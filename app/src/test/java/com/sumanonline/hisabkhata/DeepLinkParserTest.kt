package com.sumanonline.hisabkhata

import com.sumanonline.hisabkhata.feature.navigation.DeepLinkParser
import com.sumanonline.hisabkhata.feature.navigation.DeepLinkTarget
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DeepLinkParserTest {

    @Test
    fun parsesHttpsCustomerShareUrl() {
        val target = DeepLinkParser.resolveTarget("https://hisabkhata.sumanonline.com/customer/share/cust_987654")
        assertTrue(target is DeepLinkTarget.CustomerShare)
        val share = target as DeepLinkTarget.CustomerShare
        assertEquals("cust_987654", share.customerId)
        assertEquals("https://hisabkhata.sumanonline.com/customer/share/cust_987654", share.shareUrl)
        assertEquals(
            "customer_ledger/cust_987654?isShare=true",
            DeepLinkParser.toAuthenticatedRoute(share)
        )
    }

    @Test
    fun parsesHttpsCustomerShareUrlWithTrailingSlashAndQuery() {
        val target = DeepLinkParser.resolveTarget(
            "https://hisabkhata.sumanonline.com/customer/share/abc_123/?utm_source=whatsapp&ref=msg"
        )
        assertTrue(target is DeepLinkTarget.CustomerShare)
        assertEquals("abc_123", (target as DeepLinkTarget.CustomerShare).customerId)
    }

    @Test
    fun parsesHttpCustomerShareUrl() {
        val target = DeepLinkParser.resolveTarget("http://hisabkhata.sumanonline.com/customer/share/xyz789")
        assertTrue(target is DeepLinkTarget.CustomerShare)
        assertEquals("xyz789", (target as DeepLinkTarget.CustomerShare).customerId)
    }

    @Test
    fun parsesCustomerShareUrlWithoutIdToCustomersList() {
        val target = DeepLinkParser.resolveTarget("https://hisabkhata.sumanonline.com/customer/share/")
        assertEquals(DeepLinkTarget.CustomersList, target)
    }

    @Test
    fun parsesDirectCustomerAndLedgerUrls() {
        val customerTarget = DeepLinkParser.resolveTarget("https://hisabkhata.sumanonline.com/customer/cust_42")
        assertEquals(DeepLinkTarget.CustomerLedger("cust_42"), customerTarget)

        val ledgerTarget = DeepLinkParser.resolveTarget("https://hisabkhata.sumanonline.com/ledger/cust_43")
        assertEquals(DeepLinkTarget.CustomerLedger("cust_43"), ledgerTarget)

        val txTarget = DeepLinkParser.resolveTarget("https://hisabkhata.sumanonline.com/transaction/cust_44")
        assertEquals(DeepLinkTarget.CustomerLedger("cust_44"), txTarget)

        val entryTarget = DeepLinkParser.resolveTarget("https://hisabkhata.sumanonline.com/entry/cust_45")
        assertEquals(DeepLinkTarget.CustomerLedger("cust_45"), entryTarget)
    }

    @Test
    fun parsesCustomSchemeCustomerShareUrls() {
        val shortScheme = DeepLinkParser.resolveTarget("hisabkhata://customer/share/cust_555")
        assertTrue(shortScheme is DeepLinkTarget.CustomerShare)
        assertEquals("cust_555", (shortScheme as DeepLinkTarget.CustomerShare).customerId)

        val hostScheme = DeepLinkParser.resolveTarget("hisabkhata://hisabkhata.sumanonline.com/customer/share/cust_666")
        assertTrue(hostScheme is DeepLinkTarget.CustomerShare)
        assertEquals("cust_666", (hostScheme as DeepLinkTarget.CustomerShare).customerId)
    }

    @Test
    fun ignoresNonDeepLinkWebPages() {
        assertNull(DeepLinkParser.resolveTarget("https://hisabkhata.sumanonline.com/privacy-policy"))
        assertNull(DeepLinkParser.resolveTarget("https://hisabkhata.sumanonline.com/terms-of-condition"))
        assertNull(DeepLinkParser.resolveTarget("https://example.com/customer/share/123"))
    }

    @Test
    fun parsesPaymentsAndAutoReminderUrls() {
        assertEquals(
            DeepLinkTarget.Payments,
            DeepLinkParser.resolveTarget("https://hisabkhata.sumanonline.com/payments?tab=pending")
        )
        assertEquals(
            DeepLinkTarget.AutoReminder,
            DeepLinkParser.resolveTarget("https://hisabkhata.sumanonline.com/auto-reminder")
        )
    }
}
