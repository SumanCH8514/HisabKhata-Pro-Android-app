package com.sumanonline.hisabkhata.core.common

import android.util.Base64

object ImageUtils {

    fun sanitizeImageSource(raw: String?): Any? {
        if (raw.isNullOrBlank()) return null
        val trimmed = raw.trim()

        if (trimmed.startsWith("data:image", ignoreCase = true) && trimmed.contains("base64,")) {
            val base64Data = trimmed.substringAfter("base64,").trim()
            return try {
                Base64.decode(base64Data, Base64.DEFAULT)
            } catch (_: Exception) {
                null
            }
        }

        if (trimmed.startsWith("http://", ignoreCase = true)) {
            return trimmed.replaceFirst("http://", "https://", ignoreCase = true)
        }

        return trimmed
    }

    fun isImageAvailable(raw: String?): Boolean {
        return !raw.isNullOrBlank()
    }

    fun resolveCustomerPhotoUrlOrDefault(raw: String?): String {
        val trimmed = raw?.trim()
        if (trimmed.isNullOrBlank()) return Constants.DEFAULT_CUSTOMER_PHOTO_URL
        if (trimmed.startsWith("http://", ignoreCase = true)) {
            return trimmed.replaceFirst("http://", "https://", ignoreCase = true)
        }
        if (trimmed.startsWith("https://", ignoreCase = true)) {
            return trimmed
        }
        return Constants.DEFAULT_CUSTOMER_PHOTO_URL
    }

    fun sanitizeCustomerAvatarSource(raw: String?): Any {
        val trimmed = raw?.trim()
        if (trimmed.isNullOrBlank() || trimmed.startsWith("content://", ignoreCase = true)) {
            return Constants.DEFAULT_CUSTOMER_PHOTO_URL
        }
        return sanitizeImageSource(trimmed) ?: Constants.DEFAULT_CUSTOMER_PHOTO_URL
    }
}
