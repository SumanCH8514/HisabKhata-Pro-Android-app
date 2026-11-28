package com.sumanonline.hisabkhata.feature.navigation

import android.net.Uri
import com.sumanonline.hisabkhata.core.common.Constants
import java.net.URI
import java.net.URLDecoder

sealed interface DeepLinkTarget {
    data object CustomersList : DeepLinkTarget
    data class CustomerLedger(val customerId: String) : DeepLinkTarget
    data class CustomerShare(val customerId: String, val shareUrl: String) : DeepLinkTarget
    data object Payments : DeepLinkTarget
    data object AutoReminder : DeepLinkTarget
}

object DeepLinkParser {

    fun resolveTarget(uri: Uri?): DeepLinkTarget? {
        if (uri == null) return null
        return resolveTarget(uri.toString())
    }

    fun resolveTarget(rawUri: String?): DeepLinkTarget? {
        val trimmed = rawUri?.trim()
        if (trimmed.isNullOrBlank()) return null

        val parsed = try {
            URI(trimmed)
        } catch (_: Exception) {
            return null
        }

        val scheme = parsed.scheme?.lowercase() ?: return null
        val host = parsed.host?.lowercase().orEmpty()
        val rawPath = parsed.rawPath.orEmpty()
        val segments = rawPath.split('/')
            .filter { it.isNotBlank() }
            .map { decodePart(it).trim() }
            .filter { it.isNotBlank() }

        val queryParams = parseQueryParams(parsed.rawQuery)
        val queryCustomerId = (
            queryParams["customerId"]
                ?: queryParams["customer_id"]
                ?: queryParams["id"]
            )?.trim()?.takeIf { it.isNotBlank() }

        if (scheme == "hisabkhata") {
            return resolveCustomSchemeTarget(host, segments, queryCustomerId)
        }

        if (scheme == "http" || scheme == "https") {
            if (!host.contains("hisabkhata")) return null
            return resolvePathSegments(segments, queryCustomerId)
        }

        return null
    }

    fun buildShareUrl(customerId: String): String {
        return "${Constants.WEB_PORTAL_BASE_URL}customer/share/${customerId.trim()}"
    }

    fun toAuthenticatedRoute(target: DeepLinkTarget): String {
        return when (target) {
            is DeepLinkTarget.CustomersList -> Screen.Customers.route
            is DeepLinkTarget.CustomerLedger -> Screen.CustomerLedger.createRoute(target.customerId, isShare = false)
            is DeepLinkTarget.CustomerShare -> Screen.CustomerLedger.createRoute(target.customerId, isShare = true)
            is DeepLinkTarget.Payments -> Screen.Payments.route
            is DeepLinkTarget.AutoReminder -> Screen.AutoReminder.route
        }
    }

    private fun resolveCustomSchemeTarget(
        host: String,
        segments: List<String>,
        queryCustomerId: String?
    ): DeepLinkTarget {
        return when {
            host.startsWith("autoreminder") || host.startsWith("auto-reminder") -> {
                DeepLinkTarget.AutoReminder
            }
            host.startsWith("payment") || host.startsWith("verify") -> {
                DeepLinkTarget.Payments
            }
            host == "customers" -> {
                DeepLinkTarget.CustomersList
            }
            host == "customer" -> {
                val first = segments.firstOrNull()
                if (first != null && first.equals("share", ignoreCase = true)) {
                    val customerId = segments.getOrNull(1)?.takeIf { it.isNotBlank() } ?: queryCustomerId
                    if (!customerId.isNullOrBlank()) {
                        DeepLinkTarget.CustomerShare(customerId, buildShareUrl(customerId))
                    } else {
                        DeepLinkTarget.CustomersList
                    }
                } else {
                    val customerId = first?.takeIf { it.isNotBlank() } ?: queryCustomerId
                    if (!customerId.isNullOrBlank()) {
                        DeepLinkTarget.CustomerLedger(customerId)
                    } else {
                        DeepLinkTarget.CustomersList
                    }
                }
            }
            host == "ledger" || host == "transaction" || host == "entry" -> {
                val customerId = segments.firstOrNull()?.takeIf { it.isNotBlank() } ?: queryCustomerId
                if (!customerId.isNullOrBlank()) {
                    DeepLinkTarget.CustomerLedger(customerId)
                } else {
                    DeepLinkTarget.CustomersList
                }
            }
            host.contains("hisabkhata") || host.isBlank() -> {
                resolvePathSegments(segments, queryCustomerId) ?: DeepLinkTarget.CustomersList
            }
            else -> DeepLinkTarget.Payments
        }
    }

    private fun resolvePathSegments(
        segments: List<String>,
        queryCustomerId: String?
    ): DeepLinkTarget? {
        val root = segments.firstOrNull()?.lowercase() ?: return null

        return when {
            root == "autoreminder" || root == "auto-reminder" -> {
                DeepLinkTarget.AutoReminder
            }
            root == "payments" || root == "payment" || root == "verify" || root == "verify-payment" -> {
                DeepLinkTarget.Payments
            }
            root == "customers" -> {
                DeepLinkTarget.CustomersList
            }
            root == "customer" -> {
                val second = segments.getOrNull(1)
                if (second != null && second.equals("share", ignoreCase = true)) {
                    val customerId = segments.getOrNull(2)?.takeIf { it.isNotBlank() } ?: queryCustomerId
                    if (!customerId.isNullOrBlank()) {
                        DeepLinkTarget.CustomerShare(customerId, buildShareUrl(customerId))
                    } else {
                        DeepLinkTarget.CustomersList
                    }
                } else {
                    val customerId = second?.takeIf { it.isNotBlank() } ?: queryCustomerId
                    if (!customerId.isNullOrBlank()) {
                        DeepLinkTarget.CustomerLedger(customerId)
                    } else {
                        DeepLinkTarget.CustomersList
                    }
                }
            }
            root == "ledger" || root == "transaction" || root == "entry" -> {
                val customerId = segments.getOrNull(1)?.takeIf { it.isNotBlank() } ?: queryCustomerId
                if (!customerId.isNullOrBlank()) {
                    DeepLinkTarget.CustomerLedger(customerId)
                } else {
                    DeepLinkTarget.CustomersList
                }
            }
            else -> null
        }
    }

    private fun parseQueryParams(rawQuery: String?): Map<String, String> {
        if (rawQuery.isNullOrBlank()) return emptyMap()
        val result = mutableMapOf<String, String>()
        for (pair in rawQuery.split('&')) {
            if (pair.isBlank()) continue
            val idx = pair.indexOf('=')
            val key = if (idx >= 0) decodePart(pair.substring(0, idx)) else decodePart(pair)
            val value = if (idx >= 0) decodePart(pair.substring(idx + 1)) else ""
            if (key.isNotBlank()) {
                result[key] = value
            }
        }
        return result
    }

    private fun decodePart(value: String): String {
        return try {
            URLDecoder.decode(value, "UTF-8")
        } catch (_: Exception) {
            value
        }
    }
}
