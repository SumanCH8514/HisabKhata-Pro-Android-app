package com.sumanonline.hisabkhata.feature.autoreminder

import android.content.Context
import androidx.core.content.edit
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sumanonline.hisabkhata.core.database.dao.CustomerDao
import com.sumanonline.hisabkhata.core.database.entity.CustomerEntity
import com.sumanonline.hisabkhata.core.network.BackendApiService
import com.sumanonline.hisabkhata.core.network.FirebaseApiService
import com.sumanonline.hisabkhata.core.network.model.EmailRequest
import com.sumanonline.hisabkhata.core.network.model.FirebaseReminderLogDto
import com.sumanonline.hisabkhata.core.network.model.FirebaseReminderSettingsDto
import com.sumanonline.hisabkhata.core.security.SecureSessionManager
import com.sumanonline.hisabkhata.core.sync.SyncEngine
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import retrofit2.Response
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID
import javax.inject.Inject
import kotlin.math.abs
import kotlin.math.roundToInt

enum class AutoReminderTab {
    MAIL_REPORTS,
    AWAITING_REMINDERS
}

@Serializable
data class CronReminderRules(
    val isCronActive: Boolean = true,
    val dailyScheduleTime: String = "09:30 AM IST",
    val minDueAmount: Double = 0.0,
    val isStatementLinkEnabled: Boolean = true,
    val autoEmailVerification: Boolean = true
)

@Serializable
data class ReminderLogItem(
    val id: String = UUID.randomUUID().toString(),
    val customerId: String = "",
    val customerName: String = "",
    val customerEmail: String = "",
    val amount: Double = 0.0,
    val timestamp: Long = System.currentTimeMillis(),
    val status: String = "Delivered",
    val deliveryRate: Int = 100,
    val statementUrl: String = "",
    val errorMessage: String? = null
) {
    val isDelivered: Boolean
        get() = status.equals("Delivered", ignoreCase = true) ||
            status.equals("Sent", ignoreCase = true) ||
            status.equals("Success", ignoreCase = true)
}

data class AutoReminderStats(
    val dispatchedCount: Int = 0,
    val deliveredCount: Int = 0,
    val failedCount: Int = 0,
    val totalRemindedDues: Double = 0.0,
    val remindedCustomerCount: Int = 0,
    val deliveryRate: Int = 0,
    val awaitingCount: Int = 0,
    val eligibleEmailCount: Int = 0
)

data class ReminderDayGroup(
    val dayKey: String,
    val label: String,
    val dateEpochDay: Long,
    val logs: List<ReminderLogItem>,
    val deliveredCount: Int,
    val failedCount: Int,
    val totalAmount: Double
)

data class ReminderMonthGroup(
    val monthKey: String,
    val label: String,
    val yearMonthSort: Int,
    val days: List<ReminderDayGroup>,
    val totalCount: Int,
    val deliveredCount: Int,
    val failedCount: Int,
    val totalAmount: Double
)

@HiltViewModel
class AutoReminderViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val customerDao: CustomerDao,
    private val backendApi: BackendApiService,
    private val firebaseApi: FirebaseApiService,
    private val sessionManager: SecureSessionManager,
    private val syncEngine: SyncEngine
) : ViewModel() {

    val session = sessionManager.sessionState

    private val _selectedTab = MutableStateFlow(AutoReminderTab.AWAITING_REMINDERS)
    val selectedTab: StateFlow<AutoReminderTab> = _selectedTab.asStateFlow()

    private val _rules = MutableStateFlow(CronReminderRules())
    val rules: StateFlow<CronReminderRules> = _rules.asStateFlow()

    private val _dispatchedLogs = MutableStateFlow<List<ReminderLogItem>>(emptyList())
    val dispatchedLogs: StateFlow<List<ReminderLogItem>> = _dispatchedLogs.asStateFlow()

    private val _isRunningBatch = MutableStateFlow(false)
    val isRunningBatch: StateFlow<Boolean> = _isRunningBatch.asStateFlow()

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    private val _sendingCustomerId = MutableStateFlow<String?>(null)
    val sendingCustomerId: StateFlow<String?> = _sendingCustomerId.asStateFlow()

    private val _resendingLogId = MutableStateFlow<String?>(null)
    val resendingLogId: StateFlow<String?> = _resendingLogId.asStateFlow()

    private val _expandedMonthKeys = MutableStateFlow<Set<String>>(emptySet())
    val expandedMonthKeys: StateFlow<Set<String>> = _expandedMonthKeys.asStateFlow()

    private val _expandedDayKeys = MutableStateFlow<Set<String>>(emptySet())
    val expandedDayKeys: StateFlow<Set<String>> = _expandedDayKeys.asStateFlow()

    private var hasInitializedReportExpansion = false

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val refreshMutex = Mutex()

    @OptIn(ExperimentalCoroutinesApi::class)
    private val allCustomers: StateFlow<List<CustomerEntity>> = sessionManager.sessionState
        .map { it.userId }
        .distinctUntilChanged()
        .flatMapLatest { userId ->
            if (userId.isNotBlank()) {
                customerDao.observeCustomersByUser(userId)
            } else {
                flowOf(emptyList())
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val awaitingCustomers: StateFlow<List<CustomerEntity>> = combine(
        allCustomers,
        _rules
    ) { list, currentRules ->
        list.filter { customer ->
            customer.balance < -0.005 && abs(customer.balance) >= currentRules.minDueAmount
        }.sortedWith(
            compareByDescending<CustomerEntity> { abs(it.balance) }
                .thenBy { it.dueDate ?: "9999-12-31" }
                .thenBy { it.name.lowercase() }
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val stats: StateFlow<AutoReminderStats> = combine(
        allCustomers,
        awaitingCustomers,
        _dispatchedLogs
    ) { customers, awaiting, logs ->
        calculateReminderStats(customers, awaiting, logs)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AutoReminderStats())

    val groupedMailReports: StateFlow<List<ReminderMonthGroup>> = _dispatchedLogs
        .map { logs -> groupLogsByMonthAndDay(logs) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        observeActiveSession()
        observeInitialReportExpansion()
    }

    private fun observeInitialReportExpansion() {
        viewModelScope.launch {
            groupedMailReports.collectLatest { groups ->
                if (!hasInitializedReportExpansion && groups.isNotEmpty()) {
                    val latestMonth = groups.first()
                    val latestDay = latestMonth.days.firstOrNull()
                    _expandedMonthKeys.value = setOf(latestMonth.monthKey)
                    _expandedDayKeys.value = if (latestDay != null) setOf(latestDay.dayKey) else emptySet()
                    hasInitializedReportExpansion = true
                }
            }
        }
    }

    private fun observeActiveSession() {
        viewModelScope.launch {
            sessionManager.sessionState
                .map { it.userId }
                .distinctUntilChanged()
                .collectLatest { userId ->
                    hasInitializedReportExpansion = false
                    _expandedMonthKeys.value = emptySet()
                    _expandedDayKeys.value = emptySet()
                    if (userId.isBlank()) {
                        _rules.value = CronReminderRules()
                        _dispatchedLogs.value = emptyList()
                    } else {
                        withContext(Dispatchers.IO) {
                            loadCachedState(userId)
                        }
                        refreshRealtimeData(syncCustomers = true)
                    }
                }
        }
    }

    private fun loadCachedState(userId: String) {
        val cachedRulesRaw = prefs.getString(rulesPrefsKey(userId), null)
        _rules.value = if (!cachedRulesRaw.isNullOrBlank()) {
            try {
                json.decodeFromString<CronReminderRules>(cachedRulesRaw)
            } catch (_: Exception) {
                CronReminderRules()
            }
        } else {
            CronReminderRules()
        }

        val cachedLogsRaw = prefs.getString(logsPrefsKey(userId), null)
        _dispatchedLogs.value = if (!cachedLogsRaw.isNullOrBlank()) {
            try {
                json.decodeFromString<List<ReminderLogItem>>(cachedLogsRaw)
                    .sortedByDescending { it.timestamp }
            } catch (_: Exception) {
                emptyList()
            }
        } else {
            emptyList()
        }
    }

    private fun saveRulesLocally(userId: String, rules: CronReminderRules) {
        if (userId.isBlank()) return
        try {
            prefs.edit { putString(rulesPrefsKey(userId), json.encodeToString(rules)) }
        } catch (_: Exception) {
        }
    }

    private fun saveLogsLocally(userId: String, logs: List<ReminderLogItem>) {
        if (userId.isBlank()) return
        try {
            prefs.edit { putString(logsPrefsKey(userId), json.encodeToString(logs)) }
        } catch (_: Exception) {
        }
    }

    fun refreshRealtimeData(syncCustomers: Boolean = true) {
        val userId = sessionManager.getUserId()
        if (userId.isBlank()) return

        viewModelScope.launch(Dispatchers.IO) {
            if (refreshMutex.isLocked) return@launch
            refreshMutex.withLock {
                _isRefreshing.value = true
                try {
                    if (syncCustomers) {
                        try {
                            syncEngine.refreshDataFromCloud()
                        } catch (_: Exception) {
                        }
                    }

                    if (sessionManager.getUserId() != userId) return@withLock

                    fetchAndApplyRemoteSettings(userId)
                    fetchAndMergeRemoteLogs(userId)
                } finally {
                    _isRefreshing.value = false
                }
            }
        }
    }

    private suspend fun fetchAndApplyRemoteSettings(userId: String) {
        try {
            val settingsResp = executeFirebaseCall { uid, token ->
                firebaseApi.getReminderSettings(uid, token)
            }
            if (settingsResp != null && settingsResp.isSuccessful) {
                val dto = settingsResp.body()
                if (dto != null) {
                    val mapped = mapSettingsDto(dto, _rules.value)
                    _rules.value = mapped
                    saveRulesLocally(userId, mapped)
                    return
                }
            }

            val profileResp = executeFirebaseCall { uid, token ->
                firebaseApi.getUserProfile(uid, token)
            }
            val userDto = profileResp?.body() ?: return
            val nested = userDto.reminderSettings
            val resolved = when {
                nested != null -> mapSettingsDto(nested, _rules.value)
                userDto.cronActive != null ||
                    userDto.dailySchedule != null ||
                    userDto.minDue != null ||
                    userDto.statementLink != null ||
                    userDto.autoVerifyEmail != null -> {
                    _rules.value.copy(
                        isCronActive = userDto.cronActive ?: _rules.value.isCronActive,
                        dailyScheduleTime = userDto.dailySchedule?.takeIf { it.isNotBlank() }
                            ?: _rules.value.dailyScheduleTime,
                        minDueAmount = userDto.minDue ?: _rules.value.minDueAmount,
                        isStatementLinkEnabled = userDto.statementLink ?: _rules.value.isStatementLinkEnabled,
                        autoEmailVerification = userDto.autoVerifyEmail ?: _rules.value.autoEmailVerification
                    )
                }
                else -> null
            }
            if (resolved != null) {
                _rules.value = resolved
                saveRulesLocally(userId, resolved)
            }
        } catch (_: Exception) {
        }
    }

    private suspend fun fetchAndMergeRemoteLogs(userId: String) {
        try {
            val logsResp = executeFirebaseCall { uid, token ->
                firebaseApi.getReminderLogs(uid, token)
            } ?: return
            if (!logsResp.isSuccessful) return

            val remoteMap = logsResp.body().orEmpty()
            val remoteLogs = remoteMap.map { (key, dto) ->
                val resolvedEmail = dto.customerEmail.ifBlank { dto.email }.ifBlank { dto.toEmail }.trim()
                val resolvedAmount = if (dto.amount != 0.0) dto.amount else dto.dueAmount
                val resolvedTimestamp = when {
                    dto.timestamp > 0L -> dto.timestamp
                    dto.sentAt > 0L -> dto.sentAt
                    dto.createdAt > 0L -> dto.createdAt
                    else -> System.currentTimeMillis()
                }
                val resolvedUrl = dto.statementUrl.ifBlank { dto.actionUrl }
                val resolvedStatus = dto.status.ifBlank { "Delivered" }
                ReminderLogItem(
                    id = dto.id?.takeIf { it.isNotBlank() } ?: key,
                    customerId = dto.customerId,
                    customerName = dto.customerName,
                    customerEmail = resolvedEmail,
                    amount = abs(resolvedAmount),
                    timestamp = resolvedTimestamp,
                    status = resolvedStatus,
                    deliveryRate = dto.deliveryRate,
                    statementUrl = resolvedUrl,
                    errorMessage = dto.errorMessage
                )
            }

            val remoteIds = remoteLogs.mapTo(HashSet()) { it.id }
            val localOnlyLogs = _dispatchedLogs.value.filter { it.id !in remoteIds }
            val merged = (remoteLogs + localOnlyLogs)
                .distinctBy { it.id }
                .sortedByDescending { it.timestamp }

            _dispatchedLogs.value = merged
            saveLogsLocally(userId, merged)

            for (pendingLog in localOnlyLogs) {
                try {
                    executeFirebaseCall { uid, token ->
                        firebaseApi.putReminderLog(uid, pendingLog.id, pendingLog.toDto(), token)
                    }
                } catch (_: Exception) {
                }
            }
        } catch (_: Exception) {
        }
    }

    private fun mapSettingsDto(
        dto: FirebaseReminderSettingsDto,
        fallback: CronReminderRules
    ): CronReminderRules {
        return CronReminderRules(
            isCronActive = dto.isCronActive ?: dto.cronActive ?: fallback.isCronActive,
            dailyScheduleTime = (dto.dailyScheduleTime ?: dto.dailySchedule)
                ?.takeIf { it.isNotBlank() }
                ?: fallback.dailyScheduleTime,
            minDueAmount = dto.minDueAmount ?: dto.minDue ?: fallback.minDueAmount,
            isStatementLinkEnabled = dto.isStatementLinkEnabled ?: dto.statementLink
                ?: fallback.isStatementLinkEnabled,
            autoEmailVerification = dto.autoEmailVerification ?: dto.autoVerifyEmail
                ?: fallback.autoEmailVerification
        )
    }

    fun setSelectedTab(tab: AutoReminderTab) {
        _selectedTab.value = tab
    }

    fun toggleCronActive(active: Boolean) {
        val updated = _rules.value.copy(isCronActive = active)
        _rules.value = updated
        val userId = sessionManager.getUserId()
        saveRulesLocally(userId, updated)
        syncRulesToCloud(updated)
    }

    fun updateRules(
        scheduleTime: String,
        minDue: Double,
        statementLink: Boolean,
        autoVerifyEmail: Boolean
    ) {
        val updated = _rules.value.copy(
            dailyScheduleTime = scheduleTime,
            minDueAmount = minDue,
            isStatementLinkEnabled = statementLink,
            autoEmailVerification = autoVerifyEmail
        )
        _rules.value = updated
        val userId = sessionManager.getUserId()
        saveRulesLocally(userId, updated)
        syncRulesToCloud(updated)
    }

    private fun syncRulesToCloud(rules: CronReminderRules) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val dto = FirebaseReminderSettingsDto(
                    isCronActive = rules.isCronActive,
                    cronActive = rules.isCronActive,
                    dailyScheduleTime = rules.dailyScheduleTime,
                    dailySchedule = rules.dailyScheduleTime,
                    minDueAmount = rules.minDueAmount,
                    minDue = rules.minDueAmount,
                    isStatementLinkEnabled = rules.isStatementLinkEnabled,
                    statementLink = rules.isStatementLinkEnabled,
                    autoEmailVerification = rules.autoEmailVerification,
                    autoVerifyEmail = rules.autoEmailVerification,
                    updatedAt = System.currentTimeMillis()
                )
                executeFirebaseCall { uid, token ->
                    firebaseApi.putReminderSettings(uid, dto, token)
                }
            } catch (_: Exception) {
            }
        }
    }

    fun sendSingleReminder(
        customer: CustomerEntity,
        onComplete: (Boolean, String) -> Unit
    ) {
        if (_sendingCustomerId.value != null || _isRunningBatch.value) return
        val email = customer.email.trim()
        if (email.isBlank()) {
            onComplete(false, "No email address registered for ${customer.name}")
            return
        }
        if (_rules.value.autoEmailVerification && !isValidEmail(email)) {
            onComplete(false, "Invalid email address for ${customer.name}")
            return
        }

        viewModelScope.launch {
            _sendingCustomerId.value = customer.id
            try {
                val result = dispatchReminderEmail(
                    customerId = customer.id,
                    customerName = customer.name,
                    customerEmail = email,
                    rawBalance = customer.balance,
                    txType = "Payment Reminder"
                )
                recordDispatchedLog(result.log)
                onComplete(result.success, result.message)
            } finally {
                _sendingCustomerId.value = null
            }
        }
    }

    fun resendReminder(
        log: ReminderLogItem,
        onComplete: (Boolean, String) -> Unit
    ) {
        if (_resendingLogId.value != null || _isRunningBatch.value) return
        val email = log.customerEmail.trim()
        if (!isValidEmail(email)) {
            onComplete(false, "Invalid email address on reminder log")
            return
        }

        val customers = allCustomers.value
        val liveCustomer = customers.firstOrNull { it.id == log.customerId && log.customerId.isNotBlank() }
            ?: customers.firstOrNull { it.email.trim().equals(email, ignoreCase = true) }

        if (liveCustomer != null && liveCustomer.balance >= -0.005) {
            onComplete(false, "${liveCustomer.name} has no pending due balance")
            return
        }

        val targetBalance = liveCustomer?.balance ?: -abs(log.amount)
        if (abs(targetBalance) <= 0.005) {
            onComplete(false, "No pending amount to remind")
            return
        }

        viewModelScope.launch {
            _resendingLogId.value = log.id
            try {
                val result = dispatchReminderEmail(
                    customerId = liveCustomer?.id ?: log.customerId,
                    customerName = liveCustomer?.name ?: log.customerName,
                    customerEmail = liveCustomer?.email?.trim()?.takeIf { isValidEmail(it) } ?: email,
                    rawBalance = targetBalance,
                    txType = "Payment Reminder"
                )
                recordDispatchedLog(result.log)
                onComplete(result.success, result.message)
            } finally {
                _resendingLogId.value = null
            }
        }
    }

    fun runBatchNow(onComplete: (successCount: Int, failedCount: Int) -> Unit) {
        if (_isRunningBatch.value || _sendingCustomerId.value != null || _resendingLogId.value != null) return

        val requireValidEmail = _rules.value.autoEmailVerification
        val eligible = awaitingCustomers.value.filter { customer ->
            val trimmed = customer.email.trim()
            if (requireValidEmail) isValidEmail(trimmed) else trimmed.isNotEmpty()
        }
        if (eligible.isEmpty()) {
            onComplete(0, 0)
            return
        }

        viewModelScope.launch {
            _isRunningBatch.value = true
            var successes = 0
            var failures = 0
            try {
                for (customer in eligible) {
                    val result = dispatchReminderEmail(
                        customerId = customer.id,
                        customerName = customer.name,
                        customerEmail = customer.email.trim(),
                        rawBalance = customer.balance,
                        txType = "Automated Daily Dues Reminder"
                    )
                    if (result.success) {
                        successes++
                    } else {
                        failures++
                    }
                    recordDispatchedLog(result.log)
                }
            } finally {
                _isRunningBatch.value = false
            }
            onComplete(successes, failures)
        }
    }

    private data class DispatchOutcome(
        val success: Boolean,
        val message: String,
        val log: ReminderLogItem
    )

    private suspend fun dispatchReminderEmail(
        customerId: String,
        customerName: String,
        customerEmail: String,
        rawBalance: Double,
        txType: String
    ): DispatchOutcome {
        val currentSession = sessionManager.sessionState.value
        val merchantName = currentSession.businessName.ifBlank { currentSession.displayName }
        val statementUrl = if (customerId.isNotBlank()) {
            "https://hisabkhata.sumanonline.com/customer/share/$customerId"
        } else {
            ""
        }
        val absAmount = BigDecimal.valueOf(abs(rawBalance))
            .setScale(2, RoundingMode.HALF_UP)
            .toDouble()
        val now = System.currentTimeMillis()
        val logId = UUID.randomUUID().toString()

        return try {
            val request = EmailRequest(
                to_email = customerEmail,
                to_name = customerName,
                customer_name = customerName,
                merchant_name = merchantName,
                merchant_phone = currentSession.phone,
                amount = absAmount,
                balance = rawBalance,
                tx_type = txType,
                action_url = if (_rules.value.isStatementLinkEnabled && statementUrl.isNotBlank()) statementUrl else null,
                type = "PAYMENT_REMINDER"
            )

            val response = withContext(Dispatchers.IO) { backendApi.sendEmail(request) }
            val body = response.body()
            if (response.isSuccessful && body?.success != false) {
                val successLog = ReminderLogItem(
                    id = logId,
                    customerId = customerId,
                    customerName = customerName,
                    customerEmail = customerEmail,
                    amount = absAmount,
                    timestamp = now,
                    status = "Delivered",
                    deliveryRate = 100,
                    statementUrl = statementUrl
                )
                DispatchOutcome(
                    success = true,
                    message = "Reminder email dispatched to $customerEmail!",
                    log = successLog
                )
            } else {
                val errMsg = body?.error?.takeIf { it.isNotBlank() }
                    ?: body?.message?.takeIf { it.isNotBlank() }
                    ?: response.message().takeIf { it.isNotBlank() }
                    ?: "Failed to send email"
                val failedLog = ReminderLogItem(
                    id = logId,
                    customerId = customerId,
                    customerName = customerName,
                    customerEmail = customerEmail,
                    amount = absAmount,
                    timestamp = now,
                    status = "Failed",
                    deliveryRate = 0,
                    statementUrl = statementUrl,
                    errorMessage = errMsg
                )
                DispatchOutcome(
                    success = false,
                    message = errMsg,
                    log = failedLog
                )
            }
        } catch (e: Exception) {
            val errMsg = e.message?.takeIf { it.isNotBlank() } ?: "Network error dispatching email"
            val failedLog = ReminderLogItem(
                id = logId,
                customerId = customerId,
                customerName = customerName,
                customerEmail = customerEmail,
                amount = absAmount,
                timestamp = now,
                status = "Failed",
                deliveryRate = 0,
                statementUrl = statementUrl,
                errorMessage = errMsg
            )
            DispatchOutcome(
                success = false,
                message = errMsg,
                log = failedLog
            )
        }
    }

    fun toggleMonthExpanded(monthKey: String) {
        val currentMonths = _expandedMonthKeys.value
        if (monthKey in currentMonths) {
            _expandedMonthKeys.value = currentMonths - monthKey
        } else {
            _expandedMonthKeys.value = currentMonths + monthKey
            val monthGroup = groupedMailReports.value.firstOrNull { it.monthKey == monthKey }
            if (monthGroup != null) {
                val monthDayKeys = monthGroup.days.mapTo(HashSet()) { it.dayKey }
                if (_expandedDayKeys.value.none { it in monthDayKeys }) {
                    monthGroup.days.firstOrNull()?.let { latestDay ->
                        _expandedDayKeys.value = _expandedDayKeys.value + latestDay.dayKey
                    }
                }
            }
        }
    }

    fun toggleDayExpanded(dayKey: String) {
        val currentDays = _expandedDayKeys.value
        _expandedDayKeys.value = if (dayKey in currentDays) {
            currentDays - dayKey
        } else {
            currentDays + dayKey
        }
    }

    fun expandAllReports() {
        val groups = groupedMailReports.value
        _expandedMonthKeys.value = groups.mapTo(HashSet()) { it.monthKey }
        _expandedDayKeys.value = groups.flatMapTo(HashSet()) { month -> month.days.map { it.dayKey } }
        hasInitializedReportExpansion = true
    }

    fun collapseAllReports() {
        _expandedMonthKeys.value = emptySet()
        _expandedDayKeys.value = emptySet()
        hasInitializedReportExpansion = true
    }

    private fun recordDispatchedLog(log: ReminderLogItem) {
        val userId = sessionManager.getUserId()
        val updated = (listOf(log) + _dispatchedLogs.value)
            .distinctBy { it.id }
            .sortedByDescending { it.timestamp }
        _dispatchedLogs.value = updated
        saveLogsLocally(userId, updated)

        val (monthKey, dayKey) = monthAndDayKeysFor(log.timestamp)
        _expandedMonthKeys.value = _expandedMonthKeys.value + monthKey
        _expandedDayKeys.value = _expandedDayKeys.value + dayKey
        hasInitializedReportExpansion = true

        if (userId.isNotBlank()) {
            viewModelScope.launch(Dispatchers.IO) {
                try {
                    executeFirebaseCall { uid, token ->
                        firebaseApi.putReminderLog(uid, log.id, log.toDto(), token)
                    }
                } catch (_: Exception) {
                }
            }
        }
    }

    private suspend fun <T> executeFirebaseCall(
        block: suspend (userId: String, idToken: String) -> Response<T>
    ): Response<T>? {
        val userId = sessionManager.getUserId()
        var token = sessionManager.getIdToken()
        if (userId.isBlank() || token.isBlank()) return null

        var response = block(userId, token)
        if (response.code() == 401) {
            val freshToken = sessionManager.getFreshToken(firebaseApi)
            if (freshToken.isNotBlank() && freshToken != token) {
                token = freshToken
                response = block(userId, token)
            }
        }
        return response
    }

    private fun ReminderLogItem.toDto(): FirebaseReminderLogDto {
        return FirebaseReminderLogDto(
            id = id,
            customerId = customerId,
            customerName = customerName,
            customerEmail = customerEmail,
            email = customerEmail,
            toEmail = customerEmail,
            amount = amount,
            dueAmount = amount,
            timestamp = timestamp,
            sentAt = timestamp,
            createdAt = timestamp,
            status = status,
            deliveryRate = deliveryRate,
            statementUrl = statementUrl,
            actionUrl = statementUrl,
            type = "PAYMENT_REMINDER",
            errorMessage = errorMessage
        )
    }

    companion object {
        private const val PREFS_NAME = "hisabkhata_auto_reminders"
        private val EMAIL_REGEX = Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")
        private val MONTH_KEY_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM", Locale.ENGLISH)
        private val DAY_KEY_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd", Locale.ENGLISH)

        private fun rulesPrefsKey(userId: String): String = "rules_$userId"
        private fun logsPrefsKey(userId: String): String = "logs_$userId"

        fun isValidEmail(email: String): Boolean {
            val trimmed = email.trim()
            return trimmed.isNotEmpty() && EMAIL_REGEX.matches(trimmed)
        }

        fun monthAndDayKeysFor(
            timestamp: Long,
            zoneId: ZoneId = ZoneId.systemDefault()
        ): Pair<String, String> {
            val safeMillis = if (timestamp > 0L) timestamp else System.currentTimeMillis()
            val date = Instant.ofEpochMilli(safeMillis).atZone(zoneId).toLocalDate()
            return date.format(MONTH_KEY_FORMATTER) to date.format(DAY_KEY_FORMATTER)
        }

        fun groupLogsByMonthAndDay(
            logs: List<ReminderLogItem>,
            nowMillis: Long = System.currentTimeMillis(),
            zoneId: ZoneId = ZoneId.systemDefault()
        ): List<ReminderMonthGroup> {
            if (logs.isEmpty()) return emptyList()

            val locale = Locale.getDefault()
            val monthLabelFormatter = DateTimeFormatter.ofPattern("MMMM yyyy", locale)
            val dayShortFormatter = DateTimeFormatter.ofPattern("dd MMM yyyy", locale)
            val dayWeekdayFormatter = DateTimeFormatter.ofPattern("EEE, dd MMM yyyy", locale)

            val today = Instant.ofEpochMilli(nowMillis).atZone(zoneId).toLocalDate()
            val yesterday = today.minusDays(1)

            data class DatedLog(val date: LocalDate, val log: ReminderLogItem)

            val datedLogs = logs.map { log ->
                val safeMillis = if (log.timestamp > 0L) log.timestamp else nowMillis
                val date = Instant.ofEpochMilli(safeMillis).atZone(zoneId).toLocalDate()
                DatedLog(date, log)
            }

            return datedLogs
                .groupBy { it.date.format(MONTH_KEY_FORMATTER) }
                .entries
                .map { (monthKey, monthEntries) ->
                    val sampleMonthDate = monthEntries.first().date
                    val yearMonthSort = sampleMonthDate.year * 100 + sampleMonthDate.monthValue
                    val monthLabel = sampleMonthDate.format(monthLabelFormatter)

                    val dayGroups = monthEntries
                        .groupBy { it.date }
                        .entries
                        .sortedByDescending { it.key.toEpochDay() }
                        .map { (dayDate, dayEntries) ->
                            val sortedLogs = dayEntries
                                .map { it.log }
                                .sortedByDescending { it.timestamp }
                            val deliveredCount = sortedLogs.count { it.isDelivered }
                            val failedCount = sortedLogs.size - deliveredCount
                            var dayAmount = BigDecimal.ZERO
                            for (item in sortedLogs) {
                                if (item.isDelivered && item.amount > 0.0) {
                                    dayAmount = dayAmount.add(BigDecimal.valueOf(abs(item.amount)))
                                }
                            }
                            val dayLabel = when (dayDate) {
                                today -> "Today • ${dayDate.format(dayShortFormatter)}"
                                yesterday -> "Yesterday • ${dayDate.format(dayShortFormatter)}"
                                else -> dayDate.format(dayWeekdayFormatter)
                            }
                            ReminderDayGroup(
                                dayKey = dayDate.format(DAY_KEY_FORMATTER),
                                label = dayLabel,
                                dateEpochDay = dayDate.toEpochDay(),
                                logs = sortedLogs,
                                deliveredCount = deliveredCount,
                                failedCount = failedCount,
                                totalAmount = dayAmount.setScale(2, RoundingMode.HALF_UP).toDouble()
                            )
                        }

                    val totalCount = dayGroups.sumOf { it.logs.size }
                    val deliveredCount = dayGroups.sumOf { it.deliveredCount }
                    val failedCount = totalCount - deliveredCount
                    var monthAmount = BigDecimal.ZERO
                    for (day in dayGroups) {
                        monthAmount = monthAmount.add(BigDecimal.valueOf(day.totalAmount))
                    }

                    ReminderMonthGroup(
                        monthKey = monthKey,
                        label = monthLabel,
                        yearMonthSort = yearMonthSort,
                        days = dayGroups,
                        totalCount = totalCount,
                        deliveredCount = deliveredCount,
                        failedCount = failedCount,
                        totalAmount = monthAmount.setScale(2, RoundingMode.HALF_UP).toDouble()
                    )
                }
                .sortedByDescending { it.yearMonthSort }
        }

        fun calculateReminderStats(
            allCustomers: List<CustomerEntity>,
            awaitingCustomers: List<CustomerEntity>,
            logs: List<ReminderLogItem>
        ): AutoReminderStats {
            val dispatchedCount = logs.size
            val deliveredLogs = logs.filter { it.isDelivered }
            val deliveredCount = deliveredLogs.size
            val failedCount = dispatchedCount - deliveredCount
            val deliveryRate = if (dispatchedCount == 0) {
                0
            } else {
                ((deliveredCount * 100.0) / dispatchedCount).roundToInt()
            }

            val customersById = allCustomers.associateBy { it.id }
            val customersByEmail = allCustomers
                .filter { it.email.isNotBlank() }
                .associateBy { it.email.trim().lowercase() }

            var totalRemindedDues = BigDecimal.ZERO
            val countedKeys = HashSet<String>()

            if (allCustomers.isNotEmpty()) {
                for (log in deliveredLogs.sortedByDescending { it.timestamp }) {
                    val matchedCustomer = log.customerId
                        .takeIf { it.isNotBlank() }
                        ?.let { customersById[it] }
                        ?: log.customerEmail
                            .trim()
                            .lowercase()
                            .takeIf { it.isNotBlank() }
                            ?.let { customersByEmail[it] }

                    if (matchedCustomer != null) {
                        val key = "id:${matchedCustomer.id}"
                        if (countedKeys.add(key) && matchedCustomer.balance < -0.005) {
                            totalRemindedDues = totalRemindedDues.add(
                                BigDecimal.valueOf(abs(matchedCustomer.balance))
                            )
                        }
                    }
                }
            } else {
                for (log in deliveredLogs.sortedByDescending { it.timestamp }) {
                    val key = when {
                        log.customerId.isNotBlank() -> "id:${log.customerId}"
                        log.customerEmail.isNotBlank() -> "email:${log.customerEmail.trim().lowercase()}"
                        else -> "log:${log.id}"
                    }
                    if (countedKeys.add(key) && log.amount > 0.0) {
                        totalRemindedDues = totalRemindedDues.add(
                            BigDecimal.valueOf(abs(log.amount))
                        )
                    }
                }
            }

            val roundedDues = totalRemindedDues
                .setScale(2, RoundingMode.HALF_UP)
                .toDouble()

            val remindedCustomerCount = if (allCustomers.isNotEmpty()) {
                countedKeys.count { key ->
                    val cid = key.removePrefix("id:")
                    val c = customersById[cid]
                    c != null && c.balance < -0.005
                }
            } else {
                countedKeys.size
            }

            val eligibleEmailCount = awaitingCustomers.count { isValidEmail(it.email) }

            return AutoReminderStats(
                dispatchedCount = dispatchedCount,
                deliveredCount = deliveredCount,
                failedCount = failedCount,
                totalRemindedDues = roundedDues,
                remindedCustomerCount = remindedCustomerCount,
                deliveryRate = deliveryRate,
                awaitingCount = awaitingCustomers.size,
                eligibleEmailCount = eligibleEmailCount
            )
        }
    }
}
