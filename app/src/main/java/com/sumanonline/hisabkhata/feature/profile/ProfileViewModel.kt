package com.sumanonline.hisabkhata.feature.profile

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sumanonline.hisabkhata.core.common.AppPreferencesManager
import com.sumanonline.hisabkhata.core.common.Constants
import com.sumanonline.hisabkhata.core.common.LedgerExportHelper
import com.sumanonline.hisabkhata.core.database.dao.CustomerDao
import com.sumanonline.hisabkhata.core.database.dao.TransactionDao
import com.sumanonline.hisabkhata.core.network.FirebaseApiService
import com.sumanonline.hisabkhata.core.network.model.FirebasePasswordResetRequest
import com.sumanonline.hisabkhata.core.network.model.FirebaseUserDto
import com.sumanonline.hisabkhata.core.security.SecureSessionManager
import com.sumanonline.hisabkhata.core.security.UserSession
import com.sumanonline.hisabkhata.core.sync.SyncEngine
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class ProfileViewModel @Inject constructor(
    private val firebaseApi: FirebaseApiService,
    private val sessionManager: SecureSessionManager,
    val preferencesManager: AppPreferencesManager,
    private val customerDao: CustomerDao,
    private val transactionDao: TransactionDao,
    private val syncEngine: SyncEngine
) : ViewModel() {

    val session: StateFlow<UserSession> = sessionManager.sessionState

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    init {
        refreshProfile()
    }

    fun refreshProfile() {
        viewModelScope.launch {
            try {
                val token = sessionManager.getFreshToken(firebaseApi)
                val userId = sessionManager.getUserId()
                if (token.isNotBlank() && userId.isNotBlank()) {

                    var directOtp: Boolean? = null
                    try {
                        val directOtpRes = firebaseApi.getEmailOtpLoginPreference(userId, token)
                        if (directOtpRes.isSuccessful && directOtpRes.body() != null) {
                            val clean = directOtpRes.body()?.toString()?.trim('"', ' ')
                            if (clean?.equals("true", ignoreCase = true) == true || clean == "1") {
                                directOtp = true
                            } else if (clean?.equals("false", ignoreCase = true) == true || clean == "0") {
                                directOtp = false
                            }
                        }
                    } catch (_: Exception) {}

                    var direct2Fa: Boolean? = null
                    try {
                        val direct2FaRes = firebaseApi.getTwoFactorAuthPreference(userId, token)
                        if (direct2FaRes.isSuccessful && direct2FaRes.body() != null) {
                            val clean = direct2FaRes.body()?.toString()?.trim('"', ' ')
                            if (clean?.equals("true", ignoreCase = true) == true || clean == "1") {
                                direct2Fa = true
                            } else if (clean?.equals("false", ignoreCase = true) == true || clean == "0") {
                                direct2Fa = false
                            }
                        }
                    } catch (_: Exception) {}

                    val res = firebaseApi.getUserProfile(userId, token)
                    if (res.isSuccessful && res.body() != null) {
                        val profile = res.body()!!
                        val current = sessionManager.sessionState.value
                        sessionManager.saveSession(
                            current.copy(
                                displayName = profile.name.ifBlank { current.displayName },
                                businessName = profile.businessName.ifBlank { current.businessName },
                                phone = profile.phone.ifBlank { current.phone },
                                upiId = profile.upiId.ifBlank { current.upiId },
                                photoURL = profile.photoURL.ifBlank { current.photoURL },
                                businessAddress = profile.businessAddress.ifBlank { current.businessAddress },
                                businessCategory = profile.businessCategory.ifBlank { current.businessCategory },
                                businessType = profile.businessType.ifBlank { current.businessType },
                                gstin = profile.gst.ifBlank { current.gstin },
                                bankAccount = profile.accountNumber.ifBlank { current.bankAccount }
                            )
                        )
                        val finalOtp = when {
                            directOtp != null -> directOtp
                            profile.isEmailOtpExplicitlyDisabled -> false
                            else -> profile.isEmailOtpRequired
                        }
                        preferencesManager.setEmailOtpVerification(finalOtp)

                        val final2Fa = direct2Fa ?: profile.isTwoFactorActive
                        preferencesManager.setTwoFactorEnabled(final2Fa)
                    } else if (directOtp != null) {
                        preferencesManager.setEmailOtpVerification(directOtp)
                        if (direct2Fa != null) {
                            preferencesManager.setTwoFactorEnabled(direct2Fa)
                        }
                    }
                }
            } catch (_: Exception) {
            }
        }
    }

    fun updateSingleField(key: String, value: String) {
        viewModelScope.launch {
            _isSaving.value = true
            sessionManager.updateField(key, value)
            try {
                val token = sessionManager.getFreshToken(firebaseApi)
                val userId = sessionManager.getUserId()
                if (token.isNotBlank() && userId.isNotBlank()) {
                    val fbKey = when (key) {
                        "displayName" -> "name"
                        "gstin" -> "gst"
                        "bankAccount" -> "accountNumber"
                        else -> key
                    }
                    val updates = kotlinx.serialization.json.buildJsonObject {
                        put(fbKey, kotlinx.serialization.json.JsonPrimitive(value.trim()))
                        put("updatedAt", kotlinx.serialization.json.JsonPrimitive(System.currentTimeMillis()))
                    }
                    firebaseApi.patchUserProfile(userId, updates, token)
                }
            } catch (_: Exception) {
            } finally {
                _isSaving.value = false
            }
        }
    }

    fun updateProfile(
        name: String,
        businessName: String,
        phone: String,
        upiId: String
    ) {
        viewModelScope.launch {
            _isSaving.value = true
            sessionManager.updateProfile(name, businessName, phone, upiId)

            try {
                val token = sessionManager.getFreshToken(firebaseApi)
                val userId = sessionManager.getUserId()
                if (token.isNotBlank() && userId.isNotBlank()) {
                    val updates = kotlinx.serialization.json.buildJsonObject {
                        put("name", kotlinx.serialization.json.JsonPrimitive(name.trim()))
                        put("businessName", kotlinx.serialization.json.JsonPrimitive(businessName.trim()))
                        put("phone", kotlinx.serialization.json.JsonPrimitive(phone.trim()))
                        put("upiId", kotlinx.serialization.json.JsonPrimitive(upiId.trim()))
                        put("updatedAt", kotlinx.serialization.json.JsonPrimitive(System.currentTimeMillis()))
                    }
                    firebaseApi.patchUserProfile(userId, updates, token)
                }
            } catch (_: Exception) {
            } finally {
                _isSaving.value = false
            }
        }
    }

    fun setBiometricLock(enabled: Boolean) {
        sessionManager.setBiometricEnabled(enabled)
    }

    fun setEmailOtpVerification(enabled: Boolean, onResult: ((Boolean) -> Unit)? = null) {
        preferencesManager.setEmailOtpVerification(enabled)
        viewModelScope.launch {
            try {
                val token = sessionManager.getFreshToken(firebaseApi)
                val userId = sessionManager.getUserId()
                if (token.isNotBlank() && userId.isNotBlank()) {

                    val putRes = try {
                        firebaseApi.putEmailOtpLoginPreference(userId, kotlinx.serialization.json.JsonPrimitive(enabled), token)
                    } catch (_: Exception) { null }

                    val rootUpdates = kotlinx.serialization.json.buildJsonObject {
                        put("emailOtpLogin", kotlinx.serialization.json.JsonPrimitive(enabled))
                        put("emailOtpVerification", kotlinx.serialization.json.JsonPrimitive(enabled))
                        put("updatedAt", kotlinx.serialization.json.JsonPrimitive(System.currentTimeMillis()))
                    }
                    val r1 = firebaseApi.patchUserProfile(userId, rootUpdates, token)

                    val prefUpdates = kotlinx.serialization.json.buildJsonObject {
                        put("emailOtpLogin", kotlinx.serialization.json.JsonPrimitive(enabled))
                    }
                    val r2 = firebaseApi.patchUserPreferences(userId, prefUpdates, token)

                    val isSuccess = putRes?.isSuccessful == true || r1.isSuccessful || r2.isSuccessful
                    onResult?.invoke(isSuccess)
                } else {
                    onResult?.invoke(true)
                }
            } catch (_: Exception) {
                onResult?.invoke(false)
            }
        }
    }

    fun setTwoFactorEnabled(enabled: Boolean, secret: String? = null, onResult: ((Boolean) -> Unit)? = null) {
        preferencesManager.setTwoFactorEnabled(enabled)
        viewModelScope.launch {
            try {
                val token = sessionManager.getFreshToken(firebaseApi)
                val userId = sessionManager.getUserId()
                if (token.isNotBlank() && userId.isNotBlank()) {

                    val putRes = try {
                        firebaseApi.putTwoFactorAuthPreference(userId, kotlinx.serialization.json.JsonPrimitive(enabled), token)
                    } catch (_: Exception) { null }

                    val rootUpdates = kotlinx.serialization.json.buildJsonObject {
                        put("twoFactorAuth", kotlinx.serialization.json.JsonPrimitive(enabled))
                        put("twoFactorEnabled", kotlinx.serialization.json.JsonPrimitive(enabled))
                        if (!secret.isNullOrBlank()) {
                            put("twoFactorSecret", kotlinx.serialization.json.JsonPrimitive(secret))
                        }
                        put("updatedAt", kotlinx.serialization.json.JsonPrimitive(System.currentTimeMillis()))
                    }
                    val r1 = firebaseApi.patchUserProfile(userId, rootUpdates, token)

                    val prefUpdates = kotlinx.serialization.json.buildJsonObject {
                        put("twoFactorAuth", kotlinx.serialization.json.JsonPrimitive(enabled))
                    }
                    val r2 = firebaseApi.patchUserPreferences(userId, prefUpdates, token)

                    val isSuccess = putRes?.isSuccessful == true || r1.isSuccessful || r2.isSuccessful
                    onResult?.invoke(isSuccess)
                } else {
                    onResult?.invoke(true)
                }
            } catch (_: Exception) {
                onResult?.invoke(false)
            }
        }
    }

    fun sendPasswordReset(email: String, onResult: (Boolean, String) -> Unit) {
        val cleanEmail = email.trim()
        if (cleanEmail.isBlank() || !cleanEmail.contains("@")) {
            onResult(false, "Please enter a valid email address")
            return
        }
        viewModelScope.launch {
            try {
                val apiKey = Constants.FIREBASE_API_KEY
                val request = FirebasePasswordResetRequest(email = cleanEmail)
                val response = firebaseApi.sendPasswordReset(apiKey, request)
                if (response.isSuccessful) {
                    onResult(true, "Password reset instructions sent to $cleanEmail")
                } else {
                    val rawError = response.errorBody()?.string() ?: ""
                    val msg = if (rawError.contains("EMAIL_NOT_FOUND")) {
                        "This email is not registered"
                    } else {
                        "Failed to send reset email. Please try again."
                    }
                    onResult(false, msg)
                }
            } catch (e: Exception) {
                onResult(false, e.localizedMessage ?: "Network error. Please try again.")
            }
        }
    }

    fun exportAllLedger(context: Context, onResult: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            val user = sessionManager.sessionState.value
            val res = LedgerExportHelper.exportAllLedgerCsv(
                context = context,
                userId = user.userId,
                merchantName = user.displayName.ifBlank { user.businessName }.ifBlank { "User" },
                merchantPhone = user.phone,
                customerDao = customerDao,
                transactionDao = transactionDao
            )
            res.onSuccess { file ->
                LedgerExportHelper.shareExportedFile(context, file)
                val kb = (file.length() / 1024).coerceAtLeast(1)
                onResult(true, "Ledger CSV exported (${kb} KB)")
            }.onFailure { err ->
                onResult(false, err.localizedMessage ?: "Failed to export ledger data")
            }
        }
    }

    fun recalculateAllLedgers(onResult: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            val res = syncEngine.recalculateAllCustomerLedgers()
            res.onSuccess { (checked, repaired) ->
                val msg = if (repaired > 0) {
                    "Recalculated $checked ledgers ($repaired repaired & synced)"
                } else {
                    "All $checked ledgers are already in sync"
                }
                onResult(true, msg)
            }.onFailure { err ->
                onResult(false, err.localizedMessage ?: "Failed to recalculate ledgers")
            }
        }
    }

    fun logout() {
        sessionManager.clearSession()
    }
}
