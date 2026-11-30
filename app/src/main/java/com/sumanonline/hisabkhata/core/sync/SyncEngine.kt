package com.sumanonline.hisabkhata.core.sync

import com.sumanonline.hisabkhata.core.common.Constants
import com.sumanonline.hisabkhata.core.common.DateUtils
import com.sumanonline.hisabkhata.core.common.ImageUtils
import com.sumanonline.hisabkhata.core.common.LedgerCalculator
import com.sumanonline.hisabkhata.core.database.dao.CustomerDao
import com.sumanonline.hisabkhata.core.database.dao.OutboxDao
import com.sumanonline.hisabkhata.core.database.dao.PendingPaymentDao
import com.sumanonline.hisabkhata.core.database.dao.TransactionDao
import com.sumanonline.hisabkhata.core.database.entity.CustomerEntity
import com.sumanonline.hisabkhata.core.database.entity.OutboxOperationEntity
import com.sumanonline.hisabkhata.core.database.entity.PendingPaymentEntity
import com.sumanonline.hisabkhata.core.database.entity.TransactionEntity
import com.sumanonline.hisabkhata.core.network.FirebaseApiService
import com.sumanonline.hisabkhata.core.network.model.FirebaseCustomerDto
import com.sumanonline.hisabkhata.core.network.model.FirebaseTransactionDto
import com.sumanonline.hisabkhata.core.security.SecureSessionManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import java.math.BigDecimal
import java.math.RoundingMode
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs

@Singleton
class SyncEngine @Inject constructor(
    private val customerDao: CustomerDao,
    private val transactionDao: TransactionDao,
    private val pendingPaymentDao: PendingPaymentDao,
    private val outboxDao: OutboxDao,
    private val firebaseApi: FirebaseApiService,
    private val sessionManager: SecureSessionManager,
    private val json: Json
) {
    private val syncMutex = Mutex()
    private val localWriteMutex = Mutex()

    val pendingCount: Flow<Int> = outboxDao.observePendingCount()

    suspend fun createCustomerOffline(
        name: String,
        phone: String,
        email: String,
        openingBalance: Double,
        type: String,
        photoURL: String? = null,
        gst: String? = null,
        dueDate: String? = null
    ): String = withContext(Dispatchers.IO) {
        localWriteMutex.withLock {
            val customerId = "cust_" + UUID.randomUUID().toString().replace("-", "").take(16)
            val userId = sessionManager.getUserId()
            val now = System.currentTimeMillis()

            val resolvedPhotoUrl = ImageUtils.resolveCustomerPhotoUrlOrDefault(photoURL)
            val normalizedOpeningBalance = BigDecimal.valueOf(openingBalance)
                .setScale(2, RoundingMode.HALF_UP)
                .toDouble()

            val customer = CustomerEntity(
                id = customerId,
                userId = userId,
                name = name.trim(),
                phone = phone.trim(),
                email = email.trim(),
                balance = 0.0,
                type = type,
                photoURL = resolvedPhotoUrl,
                gst = gst?.trim(),
                dueDate = dueDate,
                createdAt = now,
                updatedAt = now,
                syncStatus = Constants.SYNC_STATUS_PENDING
            )

            customerDao.insertOrUpdate(customer)

            val dto = FirebaseCustomerDto(
                userId = userId,
                name = customer.name,
                phone = customer.phone,
                email = customer.email,
                balance = 0.0,
                type = customer.type,
                photoURL = resolvedPhotoUrl,
                gst = customer.gst,
                dueDate = customer.dueDate,
                createdAt = now,
                updatedAt = now
            )

            val outboxOp = OutboxOperationEntity(
                operationId = UUID.randomUUID().toString(),
                operationType = Constants.OP_CREATE_CUSTOMER,
                entityId = customerId,
                userId = userId,
                payloadJson = json.encodeToString(FirebaseCustomerDto.serializer(), dto),
                createdAt = now,
                status = Constants.SYNC_STATUS_PENDING
            )

            outboxDao.insertOperation(outboxOp)

            if (abs(normalizedOpeningBalance) >= 0.01) {
                val txId = "tx_" + UUID.randomUUID().toString().replace("-", "").take(16)
                val clientTxId = UUID.randomUUID().toString()
                val txType = if (normalizedOpeningBalance < 0.0) {
                    Constants.TX_TYPE_GAVE
                } else {
                    Constants.TX_TYPE_GOT
                }
                val todayDate = DateUtils.todayIso()
                val openingTx = TransactionEntity(
                    id = txId,
                    clientTxId = clientTxId,
                    userId = userId,
                    customerId = customerId,
                    amount = normalizedOpeningBalance,
                    type = txType,
                    description = "Opening Balance",
                    date = todayDate,
                    timestamp = now,
                    balance = normalizedOpeningBalance,
                    attachment = null,
                    isOpeningBalance = true,
                    syncStatus = Constants.SYNC_STATUS_PENDING
                )
                transactionDao.insertOrUpdate(openingTx)
                recalculateLocalCustomerLedgerLocked(customerId, now, Constants.SYNC_STATUS_PENDING)

                val openingTxDto = FirebaseTransactionDto(
                    userId = userId,
                    customerId = customerId,
                    amount = normalizedOpeningBalance,
                    type = txType,
                    description = "Opening Balance",
                    date = todayDate,
                    timestamp = now,
                    balance = normalizedOpeningBalance,
                    attachment = null,
                    attachments = emptyList(),
                    clientTxId = clientTxId,
                    isOpeningBalance = true
                )
                val openingTxOp = OutboxOperationEntity(
                    operationId = UUID.randomUUID().toString(),
                    operationType = Constants.OP_CREATE_TRANSACTION,
                    entityId = txId,
                    userId = userId,
                    payloadJson = json.encodeToString(FirebaseTransactionDto.serializer(), openingTxDto),
                    createdAt = now + 1L,
                    status = Constants.SYNC_STATUS_PENDING
                )
                outboxDao.insertOperation(openingTxOp)
            }

            customerId
        }
    }

    suspend fun updateCustomerOffline(customer: CustomerEntity) = withContext(Dispatchers.IO) {
        localWriteMutex.withLock {
            val resolvedPhotoUrl = ImageUtils.resolveCustomerPhotoUrlOrDefault(customer.photoURL)
            val now = System.currentTimeMillis()
            val updated = customer.copy(
                photoURL = resolvedPhotoUrl,
                updatedAt = now,
                syncStatus = Constants.SYNC_STATUS_PENDING
            )
            customerDao.update(updated)

            val dto = FirebaseCustomerDto(
                userId = updated.userId,
                name = updated.name,
                phone = updated.phone,
                email = updated.email,
                balance = updated.balance,
                type = updated.type,
                photoURL = resolvedPhotoUrl,
                gst = updated.gst,
                dueDate = updated.dueDate,
                createdAt = updated.createdAt,
                updatedAt = updated.updatedAt
            )

            val outboxOp = OutboxOperationEntity(
                operationId = UUID.randomUUID().toString(),
                operationType = Constants.OP_UPDATE_CUSTOMER,
                entityId = updated.id,
                userId = updated.userId,
                payloadJson = json.encodeToString(FirebaseCustomerDto.serializer(), dto),
                createdAt = now,
                status = Constants.SYNC_STATUS_PENDING
            )

            outboxDao.insertOperation(outboxOp)
        }
    }

    suspend fun deleteCustomerOffline(customerId: String) = withContext(Dispatchers.IO) {
        localWriteMutex.withLock {
            val userId = sessionManager.getUserId()
            customerDao.deleteById(customerId)
            transactionDao.deleteByCustomerId(customerId)

            val outboxOp = OutboxOperationEntity(
                operationId = UUID.randomUUID().toString(),
                operationType = Constants.OP_DELETE_CUSTOMER,
                entityId = customerId,
                userId = userId,
                payloadJson = customerId,
                createdAt = System.currentTimeMillis(),
                status = Constants.SYNC_STATUS_PENDING
            )

            outboxDao.insertOperation(outboxOp)
        }
    }

    private suspend fun recalculateLocalCustomerLedgerLocked(
        customerId: String,
        now: Long = System.currentTimeMillis(),
        syncStatus: String = Constants.SYNC_STATUS_PENDING
    ): Double {
        val localTxs = transactionDao.getTransactionsByCustomer(customerId)
        val calc = LedgerCalculator.recalculateLocal(localTxs)
        if (calc.changedTransactions.isNotEmpty()) {
            transactionDao.insertOrUpdateAll(calc.changedTransactions)
        }
        val customer = customerDao.getCustomerById(customerId)
        if (customer != null) {
            val resolvedUpdatedAt = maxOf(now, customer.updatedAt)
            customerDao.updateBalance(customerId, calc.finalBalance, resolvedUpdatedAt, syncStatus)
        }
        return calc.finalBalance
    }

    suspend fun createTransactionOffline(
        customerId: String,
        amount: Double,
        type: String,
        description: String,
        date: String,
        attachment: String? = null,
        attachments: List<String> = emptyList(),
        timestamp: Long? = null
    ): String = withContext(Dispatchers.IO) {
        localWriteMutex.withLock {
            val txId = "tx_" + UUID.randomUUID().toString().replace("-", "").take(16)
            val clientTxId = UUID.randomUUID().toString()
            val userId = sessionManager.getUserId()
            val now = System.currentTimeMillis()
            val txTimestamp = DateUtils.getResolvedTimestamp(date, timestamp ?: now)

            customerDao.getCustomerById(customerId)
                ?: throw IllegalStateException("Customer not found")

            val signedAmount = LedgerCalculator.signedAmount(amount, type)

            val allAttachments = if (attachments.isNotEmpty()) {
                attachments
            } else if (!attachment.isNullOrBlank()) {
                listOf(attachment)
            } else {
                emptyList()
            }
            val primaryAttachment = allAttachments.firstOrNull() ?: attachment
            val attachmentString = if (allAttachments.size > 1) allAttachments.joinToString(",") else primaryAttachment

            val transaction = TransactionEntity(
                id = txId,
                clientTxId = clientTxId,
                userId = userId,
                customerId = customerId,
                amount = signedAmount,
                type = type,
                description = description.trim(),
                date = date,
                timestamp = txTimestamp,
                balance = 0.0,
                attachment = attachmentString,
                isOpeningBalance = false,
                syncStatus = Constants.SYNC_STATUS_PENDING
            )

            transactionDao.insertOrUpdate(transaction)
            val finalBalance = recalculateLocalCustomerLedgerLocked(customerId, now, Constants.SYNC_STATUS_PENDING)
            val recalculatedTxBalance = transactionDao.getTransactionById(txId)?.balance ?: finalBalance

            val dto = FirebaseTransactionDto(
                userId = userId,
                customerId = customerId,
                amount = signedAmount,
                type = type,
                description = description.trim(),
                date = date,
                timestamp = txTimestamp,
                balance = recalculatedTxBalance,
                attachment = primaryAttachment,
                attachments = allAttachments,
                clientTxId = clientTxId,
                isOpeningBalance = false
            )

            val outboxOp = OutboxOperationEntity(
                operationId = UUID.randomUUID().toString(),
                operationType = Constants.OP_CREATE_TRANSACTION,
                entityId = txId,
                userId = userId,
                payloadJson = json.encodeToString(FirebaseTransactionDto.serializer(), dto),
                createdAt = now,
                status = Constants.SYNC_STATUS_PENDING
            )

            outboxDao.insertOperation(outboxOp)
            txId
        }
    }

    suspend fun deleteTransactionOffline(customerId: String, txId: String, amount: Double) = withContext(Dispatchers.IO) {
        localWriteMutex.withLock {
            val userId = sessionManager.getUserId()
            val now = System.currentTimeMillis()
            transactionDao.deleteById(txId)
            recalculateLocalCustomerLedgerLocked(customerId, now, Constants.SYNC_STATUS_PENDING)

            val outboxOp = OutboxOperationEntity(
                operationId = UUID.randomUUID().toString(),
                operationType = Constants.OP_DELETE_TRANSACTION,
                entityId = txId,
                userId = userId,
                payloadJson = json.encodeToString(
                    mapOf("customerId" to customerId, "txId" to txId, "amount" to amount.toString())
                ),
                createdAt = now,
                status = Constants.SYNC_STATUS_PENDING
            )

            outboxDao.insertOperation(outboxOp)
        }
    }

    suspend fun updateTransactionOffline(
        customerId: String,
        txId: String,
        oldAmount: Double,
        newAmount: Double,
        type: String,
        description: String,
        date: String,
        attachment: String? = null,
        attachments: List<String> = emptyList(),
        timestamp: Long? = null
    ) = withContext(Dispatchers.IO) {
        localWriteMutex.withLock {
            val userId = sessionManager.getUserId()
            val now = System.currentTimeMillis()
            val signedNewAmount = LedgerCalculator.signedAmount(newAmount, type)

            val allAttachments = if (attachments.isNotEmpty()) {
                attachments
            } else if (!attachment.isNullOrBlank()) {
                listOf(attachment)
            } else {
                emptyList()
            }
            val primaryAttachment = allAttachments.firstOrNull() ?: attachment
            val attachmentString = if (allAttachments.size > 1) allAttachments.joinToString(",") else primaryAttachment

            val existing = transactionDao.getTransactionById(txId)
            val clientTxId = existing?.clientTxId ?: UUID.randomUUID().toString()
            val isOpening = existing?.isOpeningBalance ?: false
            val baseTs = timestamp ?: existing?.timestamp ?: now
            val txTimestamp = DateUtils.getResolvedTimestamp(date, baseTs)

            val updated = (existing ?: TransactionEntity(
                id = txId,
                clientTxId = clientTxId,
                userId = userId,
                customerId = customerId,
                amount = signedNewAmount,
                type = type,
                description = description.trim(),
                date = date,
                timestamp = txTimestamp,
                balance = 0.0,
                attachment = attachmentString,
                isOpeningBalance = isOpening,
                syncStatus = Constants.SYNC_STATUS_PENDING
            )).copy(
                amount = signedNewAmount,
                type = type,
                description = description.trim(),
                date = date,
                timestamp = txTimestamp,
                attachment = attachmentString,
                isOpeningBalance = isOpening,
                syncStatus = Constants.SYNC_STATUS_PENDING
            )

            transactionDao.insertOrUpdate(updated)
            val finalBalance = recalculateLocalCustomerLedgerLocked(customerId, now, Constants.SYNC_STATUS_PENDING)
            val recalculatedTxBalance = transactionDao.getTransactionById(txId)?.balance ?: finalBalance

            val dto = FirebaseTransactionDto(
                userId = userId,
                customerId = customerId,
                amount = signedNewAmount,
                type = type,
                description = description.trim(),
                date = date,
                timestamp = txTimestamp,
                balance = recalculatedTxBalance,
                attachment = primaryAttachment,
                attachments = allAttachments,
                clientTxId = clientTxId,
                isOpeningBalance = isOpening
            )

            val outboxOp = OutboxOperationEntity(
                operationId = UUID.randomUUID().toString(),
                operationType = Constants.OP_CREATE_TRANSACTION,
                entityId = txId,
                userId = userId,
                payloadJson = json.encodeToString(FirebaseTransactionDto.serializer(), dto),
                createdAt = now,
                status = Constants.SYNC_STATUS_PENDING
            )

            outboxDao.insertOperation(outboxOp)
        }
    }

    private data class ExecutionResult(
        val isSuccess: Boolean,
        val httpCode: Int = 200,
        val errorMessage: String? = null
    )

    private data class DirtySyncState(
        val dirtyCustomerIds: Set<String>,
        val deletedCustomerIds: Set<String>,
        val dirtyTransactionIds: Set<String>,
        val deletedTransactionIds: Set<String>
    )

    private fun extractCustomerIdFromOp(op: OutboxOperationEntity): String? {
        return when (op.operationType) {
            Constants.OP_CREATE_CUSTOMER,
            Constants.OP_UPDATE_CUSTOMER,
            Constants.OP_DELETE_CUSTOMER -> op.entityId.takeIf { it.isNotBlank() }
            Constants.OP_CREATE_TRANSACTION,
            Constants.OP_UPDATE_TRANSACTION -> {
                try {
                    json.decodeFromString(FirebaseTransactionDto.serializer(), op.payloadJson)
                        .customerId
                        .takeIf { it.isNotBlank() }
                } catch (_: Exception) {
                    null
                }
            }
            Constants.OP_DELETE_TRANSACTION -> {
                try {
                    val payload = json.decodeFromString<Map<String, String>>(op.payloadJson)
                    payload["customerId"]?.takeIf { it.isNotBlank() }
                } catch (_: Exception) {
                    null
                }
            }
            else -> null
        }
    }

    private suspend fun getDirtySyncState(userId: String): DirtySyncState {
        val unsyncedOps = outboxDao.getAllUnsyncedOperations()
        val dirtyCustomers = mutableSetOf<String>()
        val deletedCustomers = mutableSetOf<String>()
        val dirtyTxs = mutableSetOf<String>()
        val deletedTxs = mutableSetOf<String>()

        for (op in unsyncedOps) {
            when (op.operationType) {
                Constants.OP_DELETE_CUSTOMER -> {
                    dirtyCustomers.add(op.entityId)
                    deletedCustomers.add(op.entityId)
                }
                Constants.OP_CREATE_CUSTOMER,
                Constants.OP_UPDATE_CUSTOMER -> {
                    dirtyCustomers.add(op.entityId)
                }
                Constants.OP_CREATE_TRANSACTION,
                Constants.OP_UPDATE_TRANSACTION -> {
                    dirtyTxs.add(op.entityId)
                    extractCustomerIdFromOp(op)?.let { dirtyCustomers.add(it) }
                }
                Constants.OP_DELETE_TRANSACTION -> {
                    dirtyTxs.add(op.entityId)
                    deletedTxs.add(op.entityId)
                    extractCustomerIdFromOp(op)?.let { dirtyCustomers.add(it) }
                }
            }
        }

        if (userId.isNotBlank()) {
            customerDao.getCustomersByUser(userId)
                .filter { it.syncStatus != Constants.SYNC_STATUS_SYNCED }
                .forEach { dirtyCustomers.add(it.id) }
            transactionDao.getAllTransactionsByUser(userId)
                .filter { it.syncStatus != Constants.SYNC_STATUS_SYNCED }
                .forEach { dirtyTxs.add(it.id) }
        }

        return DirtySyncState(
            dirtyCustomerIds = dirtyCustomers,
            deletedCustomerIds = deletedCustomers,
            dirtyTransactionIds = dirtyTxs,
            deletedTransactionIds = deletedTxs
        )
    }

    private suspend fun hasOtherPendingOpsForCustomer(customerId: String, excludingOpId: String): Boolean {
        return outboxDao.getAllUnsyncedOperations().any { otherOp ->
            otherOp.operationId != excludingOpId && extractCustomerIdFromOp(otherOp) == customerId
        }
    }

    private suspend fun refreshToken(): String? {
        val refreshToken = sessionManager.getRefreshToken()
        if (refreshToken.isBlank()) return null
        return try {
            val response = firebaseApi.refreshIdToken(
                apiKey = Constants.FIREBASE_API_KEY,
                refreshToken = refreshToken
            )
            if (response.isSuccessful && response.body() != null) {
                val body = response.body()!!
                val newIdToken = body.idToken
                val newRefreshToken = body.refreshToken.ifBlank { refreshToken }
                sessionManager.updateTokens(newIdToken, newRefreshToken)
                newIdToken
            } else {
                null
            }
        } catch (_: Exception) {
            null
        }
    }

    private suspend fun executeOperation(op: OutboxOperationEntity, token: String): ExecutionResult {
        return when (op.operationType) {
            Constants.OP_CREATE_CUSTOMER, Constants.OP_UPDATE_CUSTOMER -> {
                val rawDto = json.decodeFromString(FirebaseCustomerDto.serializer(), op.payloadJson)
                val resolvedPhotoUrl = ImageUtils.resolveCustomerPhotoUrlOrDefault(rawDto.photoURL)
                val dto = if (rawDto.photoURL == resolvedPhotoUrl) rawDto else rawDto.copy(photoURL = resolvedPhotoUrl)
                val res = firebaseApi.putCustomer(op.entityId, dto, token)
                if (res.isSuccessful) {
                    localWriteMutex.withLock {
                        val hasOtherOps = hasOtherPendingOpsForCustomer(op.entityId, op.operationId)
                        customerDao.getCustomerById(op.entityId)?.let { local ->
                            if (!hasOtherOps && abs(local.balance - dto.balance) < 0.001) {
                                customerDao.update(
                                    local.copy(
                                        photoURL = resolvedPhotoUrl,
                                        syncStatus = Constants.SYNC_STATUS_SYNCED
                                    )
                                )
                            } else {
                                customerDao.update(local.copy(photoURL = resolvedPhotoUrl))
                            }
                        }
                    }
                    ExecutionResult(isSuccess = true)
                } else {
                    ExecutionResult(isSuccess = false, httpCode = res.code(), errorMessage = res.message())
                }
            }
            Constants.OP_DELETE_CUSTOMER -> {
                val res = firebaseApi.deleteCustomer(op.entityId, token)
                if (res.isSuccessful || res.code() == 404) {
                    ExecutionResult(isSuccess = true)
                } else {
                    ExecutionResult(isSuccess = false, httpCode = res.code(), errorMessage = res.message())
                }
            }
            Constants.OP_CREATE_TRANSACTION, Constants.OP_UPDATE_TRANSACTION -> {
                val dto = json.decodeFromString(FirebaseTransactionDto.serializer(), op.payloadJson)
                val res = firebaseApi.putTransaction(op.entityId, dto, token)
                if (!res.isSuccessful) {
                    return ExecutionResult(isSuccess = false, httpCode = res.code(), errorMessage = res.message())
                }

                var hasOtherOps = false
                localWriteMutex.withLock {
                    transactionDao.getTransactionById(op.entityId)?.let {
                        transactionDao.update(it.copy(syncStatus = Constants.SYNC_STATUS_SYNCED))
                    }
                    hasOtherOps = hasOtherPendingOpsForCustomer(dto.customerId, op.operationId)
                }

                if (!hasOtherOps) {
                    val outcome = recalculateCustomerLedgerInCloud(
                        customerId = dto.customerId,
                        initialToken = token,
                        convertLegacyOpeningBalance = false
                    )
                    if (!outcome.success) {
                        return ExecutionResult(
                            isSuccess = false,
                            httpCode = outcome.httpCode,
                            errorMessage = outcome.errorMessage
                        )
                    }
                }

                ExecutionResult(isSuccess = true)
            }
            Constants.OP_DELETE_TRANSACTION -> {
                val res = firebaseApi.deleteTransaction(op.entityId, token)
                if (!res.isSuccessful && res.code() != 404) {
                    return ExecutionResult(isSuccess = false, httpCode = res.code(), errorMessage = res.message())
                }

                val customerId = extractCustomerIdFromOp(op)
                if (!customerId.isNullOrBlank()) {
                    val hasOtherOps = localWriteMutex.withLock {
                        hasOtherPendingOpsForCustomer(customerId, op.operationId)
                    }
                    if (!hasOtherOps) {
                        val outcome = recalculateCustomerLedgerInCloud(
                            customerId = customerId,
                            initialToken = token,
                            convertLegacyOpeningBalance = false
                        )
                        if (!outcome.success) {
                            return ExecutionResult(
                                isSuccess = false,
                                httpCode = outcome.httpCode,
                                errorMessage = outcome.errorMessage
                            )
                        }
                    }
                }

                ExecutionResult(isSuccess = true)
            }
            else -> ExecutionResult(isSuccess = true)
        }
    }

    suspend fun synchronize(): Boolean = withContext(Dispatchers.IO) {
        syncMutex.withLock {
            synchronizeInternal()
        }
    }

    private suspend fun synchronizeInternal(): Boolean {
        var token = sessionManager.getIdToken()
        val userId = sessionManager.getUserId()
        if (userId.isBlank()) return false

        if (token.isBlank()) {
            token = refreshToken() ?: return false
        }

        val pendingOps = outboxDao.getAllUnsyncedOperations()
        var allSucceeded = true

        for (op in pendingOps) {
            try {
                outboxDao.updateStatus(op.operationId, Constants.SYNC_STATUS_SYNCING)
                var result = executeOperation(op, token)

                if (!result.isSuccess && result.httpCode == 401) {
                    val freshToken = refreshToken()
                    if (!freshToken.isNullOrBlank()) {
                        token = freshToken
                        result = executeOperation(op, token)
                    }
                }

                if (result.isSuccess) {
                    outboxDao.deleteOperation(op.operationId)
                } else {
                    allSucceeded = false
                    outboxDao.updateStatus(op.operationId, Constants.SYNC_STATUS_FAILED, result.errorMessage)
                }
            } catch (e: Exception) {
                allSucceeded = false
                outboxDao.updateStatus(op.operationId, Constants.SYNC_STATUS_FAILED, e.message)
            }
        }

        refreshDataFromCloudInternal(token)
        return allSucceeded
    }

    suspend fun refreshDataFromCloud(passedToken: String? = null) = withContext(Dispatchers.IO) {
        syncMutex.withLock {
            refreshDataFromCloudInternal(passedToken)
        }
    }

    private suspend fun refreshDataFromCloudInternal(passedToken: String? = null) {
        var token = passedToken ?: sessionManager.getIdToken()
        val userId = sessionManager.getUserId()
        if (userId.isBlank()) return

        if (token.isBlank()) {
            token = refreshToken() ?: return
        }

        try {
            var customersRes = firebaseApi.getCustomersByUser(equalTo = "\"$userId\"", auth = token)
            if (customersRes.code() == 401) {
                val fresh = refreshToken()
                if (fresh != null) {
                    token = fresh
                    customersRes = firebaseApi.getCustomersByUser(equalTo = "\"$userId\"", auth = token)
                }
            }
            if (customersRes.isSuccessful && customersRes.body() != null) {
                val cloudCustomers = customersRes.body()!!.map { (key, dto) ->
                    val resolvedPhotoUrl = ImageUtils.resolveCustomerPhotoUrlOrDefault(dto.photoURL)
                    if (dto.photoURL?.trim() != resolvedPhotoUrl) {
                        try {
                            val patchObj = buildJsonObject {
                                put("photoURL", JsonPrimitive(resolvedPhotoUrl))
                            }
                            firebaseApi.patchCustomer(key, patchObj, token)
                        } catch (_: Exception) {
                        }
                    }
                    CustomerEntity(
                        id = key,
                        userId = dto.userId,
                        name = dto.name,
                        phone = dto.phone,
                        email = dto.email,
                        balance = dto.balance,
                        type = dto.type,
                        photoURL = resolvedPhotoUrl,
                        gst = dto.gst,
                        dueDate = dto.dueDate,
                        createdAt = dto.createdAt,
                        updatedAt = dto.updatedAt,
                        syncStatus = Constants.SYNC_STATUS_SYNCED
                    )
                }
                localWriteMutex.withLock {
                    val dirtyState = getDirtySyncState(userId)
                    val safeCustomers = cloudCustomers.filter {
                        it.id !in dirtyState.dirtyCustomerIds && it.id !in dirtyState.deletedCustomerIds
                    }
                    if (safeCustomers.isNotEmpty()) {
                        customerDao.insertOrUpdateAll(safeCustomers)
                    }
                }
            }

            var txRes = firebaseApi.getTransactionsByUser(equalTo = "\"$userId\"", auth = token)
            if (txRes.code() == 401) {
                val fresh = refreshToken()
                if (fresh != null) {
                    token = fresh
                    txRes = firebaseApi.getTransactionsByUser(equalTo = "\"$userId\"", auth = token)
                }
            }
            if (txRes.isSuccessful && txRes.body() != null) {
                val cloudTxs = txRes.body()!!.map { (key, dto) ->
                    val resolvedTs = DateUtils.getResolvedTimestamp(dto.date, dto.timestamp)
                    val listFromAttachments = dto.attachments.map { it.trim() }.filter { it.isNotBlank() }
                    val listFromAttachment = dto.attachment?.split(",")?.map { it.trim() }?.filter { it.isNotBlank() } ?: emptyList()
                    val combinedList = if (listFromAttachments.size >= listFromAttachment.size) {
                        listFromAttachments
                    } else {
                        listFromAttachment
                    }
                    val resolvedAttachment = if (combinedList.isNotEmpty()) combinedList.joinToString(",") else null
                    TransactionEntity(
                        id = key,
                        clientTxId = dto.clientTxId ?: key,
                        userId = dto.userId,
                        customerId = dto.customerId,
                        amount = dto.amount,
                        type = dto.type,
                        description = dto.description,
                        date = dto.date,
                        timestamp = resolvedTs,
                        balance = dto.balance,
                        attachment = resolvedAttachment,
                        isOpeningBalance = dto.isOpeningBalance ?: false,
                        syncStatus = Constants.SYNC_STATUS_SYNCED
                    )
                }
                localWriteMutex.withLock {
                    val dirtyState = getDirtySyncState(userId)
                    val safeTxs = cloudTxs.filter {
                        it.id !in dirtyState.dirtyTransactionIds &&
                            it.id !in dirtyState.deletedTransactionIds &&
                            it.customerId !in dirtyState.deletedCustomerIds
                    }
                    if (safeTxs.isNotEmpty()) {
                        transactionDao.insertOrUpdateAll(safeTxs)
                    }
                }
            }

            try {
                repairMismatchedTransactionDatesInternal()
            } catch (_: Exception) {}

            try {
                reconcileMismatchedCustomerBalancesInternal(token)
            } catch (_: Exception) {}

            try {
                var paymentsRes = firebaseApi.getPendingPaymentsByMerchant(equalTo = "\"$userId\"", auth = token)
                if (paymentsRes.code() == 401) {
                    val fresh = refreshToken()
                    if (fresh != null) {
                        token = fresh
                        paymentsRes = firebaseApi.getPendingPaymentsByMerchant(equalTo = "\"$userId\"", auth = token)
                    }
                }
                if (!paymentsRes.isSuccessful && paymentsRes.code() == 400) {
                    paymentsRes = firebaseApi.getAllPendingPayments(auth = token)
                }
                if (paymentsRes.isSuccessful && paymentsRes.body() != null) {
                    val cloudPayments = paymentsRes.body()!!.filter {
                        it.value.merchantId == userId || it.value.merchantId.isBlank()
                    }.map { (key, dto) ->
                        PendingPaymentEntity(
                            id = key,
                            merchantId = dto.merchantId.ifBlank { userId },
                            customerId = dto.customerId,
                            customerName = dto.customerName,
                            amount = dto.amount,
                            transactionId = dto.transactionId,
                            screenshot = dto.screenshot,
                            status = dto.status.ifBlank { "pending" },
                            timestamp = if (dto.timestamp > 0) dto.timestamp else System.currentTimeMillis()
                        )
                    }
                    pendingPaymentDao.insertOrUpdateAll(cloudPayments)
                }
            } catch (_: Exception) {
            }
        } catch (_: Exception) {
        }
    }

    suspend fun fetchCustomerByIdIfOwned(customerId: String): Boolean = withContext(Dispatchers.IO) {
        syncMutex.withLock {
            fetchCustomerByIdIfOwnedInternal(customerId)
        }
    }

    private suspend fun fetchCustomerByIdIfOwnedInternal(customerId: String): Boolean {
        val cleanId = customerId.trim()
        if (cleanId.isBlank()) return false

        val userId = sessionManager.getUserId()
        if (userId.isBlank()) return false

        val localCustomer = localWriteMutex.withLock {
            customerDao.getCustomerById(cleanId)
        }
        if (localCustomer != null && localCustomer.userId == userId) {
            val token = sessionManager.getIdToken().takeIf { it.isNotBlank() }
            try {
                reconcileMismatchedCustomerBalancesInternal(token)
            } catch (_: Exception) {}
            return true
        }

        var token = sessionManager.getIdToken()
        if (token.isBlank()) {
            token = refreshToken() ?: return false
        }

        return try {
            var customerRes = firebaseApi.getCustomerById(cleanId, token)
            if (customerRes.code() == 401) {
                val fresh = refreshToken()
                if (fresh != null) {
                    token = fresh
                    customerRes = firebaseApi.getCustomerById(cleanId, token)
                }
            }
            if (!customerRes.isSuccessful || customerRes.body() == null) {
                return false
            }

            val dto = customerRes.body()!!
            if (dto.userId != userId) {
                return false
            }

            val resolvedPhotoUrl = ImageUtils.resolveCustomerPhotoUrlOrDefault(dto.photoURL)
            if (dto.photoURL?.trim() != resolvedPhotoUrl) {
                try {
                    val patchObj = buildJsonObject {
                        put("photoURL", JsonPrimitive(resolvedPhotoUrl))
                    }
                    firebaseApi.patchCustomer(cleanId, patchObj, token)
                } catch (_: Exception) {
                }
            }

            localWriteMutex.withLock {
                val dirtyState = getDirtySyncState(userId)
                if (cleanId !in dirtyState.dirtyCustomerIds && cleanId !in dirtyState.deletedCustomerIds) {
                    customerDao.insertOrUpdate(
                        CustomerEntity(
                            id = cleanId,
                            userId = dto.userId,
                            name = dto.name,
                            phone = dto.phone,
                            email = dto.email,
                            balance = dto.balance,
                            type = dto.type,
                            photoURL = resolvedPhotoUrl,
                            gst = dto.gst,
                            dueDate = dto.dueDate,
                            createdAt = dto.createdAt,
                            updatedAt = dto.updatedAt,
                            syncStatus = Constants.SYNC_STATUS_SYNCED
                        )
                    )
                }
            }

            try {
                var txRes = firebaseApi.getTransactionsByCustomer(equalTo = "\"$cleanId\"", auth = token)
                if (txRes.code() == 401) {
                    val fresh = refreshToken()
                    if (fresh != null) {
                        token = fresh
                        txRes = firebaseApi.getTransactionsByCustomer(equalTo = "\"$cleanId\"", auth = token)
                    }
                }
                if (txRes.isSuccessful && txRes.body() != null) {
                    val cloudTxs = txRes.body()!!
                        .filter { it.value.userId == userId }
                        .map { (key, txDto) ->
                            val resolvedTs = DateUtils.getResolvedTimestamp(txDto.date, txDto.timestamp)
                            val listFromAttachments = txDto.attachments.map { it.trim() }.filter { it.isNotBlank() }
                            val listFromAttachment = txDto.attachment?.split(",")?.map { it.trim() }?.filter { it.isNotBlank() } ?: emptyList()
                            val combinedList = if (listFromAttachments.size >= listFromAttachment.size) {
                                listFromAttachments
                            } else {
                                listFromAttachment
                            }
                            val resolvedAttachment = if (combinedList.isNotEmpty()) combinedList.joinToString(",") else null
                            TransactionEntity(
                                id = key,
                                clientTxId = txDto.clientTxId ?: key,
                                userId = txDto.userId,
                                customerId = txDto.customerId,
                                amount = txDto.amount,
                                type = txDto.type,
                                description = txDto.description,
                                date = txDto.date,
                                timestamp = resolvedTs,
                                balance = txDto.balance,
                                attachment = resolvedAttachment,
                                isOpeningBalance = txDto.isOpeningBalance ?: false,
                                syncStatus = Constants.SYNC_STATUS_SYNCED
                            )
                        }
                    localWriteMutex.withLock {
                        val dirtyState = getDirtySyncState(userId)
                        val safeTxs = cloudTxs.filter {
                            it.id !in dirtyState.dirtyTransactionIds &&
                                it.id !in dirtyState.deletedTransactionIds &&
                                it.customerId !in dirtyState.deletedCustomerIds
                        }
                        if (safeTxs.isNotEmpty()) {
                            transactionDao.insertOrUpdateAll(safeTxs)
                        }
                    }
                }
            } catch (_: Exception) {
            }

            try {
                reconcileMismatchedCustomerBalancesInternal(token)
            } catch (_: Exception) {}

            true
        } catch (_: Exception) {
            false
        }
    }

    private data class CloudRecalcOutcome(
        val success: Boolean,
        val repaired: Boolean = false,
        val finalBalance: Double = 0.0,
        val httpCode: Int = 200,
        val errorMessage: String? = null,
        val activeToken: String? = null
    )

    private suspend fun recalculateCustomerLedgerInCloud(
        customerId: String,
        initialToken: String?,
        convertLegacyOpeningBalance: Boolean
    ): CloudRecalcOutcome {
        val userId = sessionManager.getUserId()
        if (userId.isBlank()) {
            return CloudRecalcOutcome(success = false, httpCode = 401, errorMessage = "Not authenticated")
        }

        var activeToken = initialToken?.takeIf { it.isNotBlank() } ?: sessionManager.getIdToken()
        if (activeToken.isBlank()) {
            activeToken = refreshToken() ?: return CloudRecalcOutcome(
                success = false,
                httpCode = 401,
                errorMessage = "Session expired"
            )
        }

        var customerRes = firebaseApi.getCustomerById(customerId, activeToken)
        if (customerRes.code() == 401) {
            val fresh = refreshToken()
            if (!fresh.isNullOrBlank()) {
                activeToken = fresh
                customerRes = firebaseApi.getCustomerById(customerId, activeToken)
            }
        }
        if (!customerRes.isSuccessful || customerRes.body() == null) {
            return CloudRecalcOutcome(
                success = false,
                httpCode = customerRes.code(),
                errorMessage = customerRes.message(),
                activeToken = activeToken
            )
        }
        val cloudCustomer = customerRes.body()!!
        if (cloudCustomer.userId != userId) {
            return CloudRecalcOutcome(
                success = false,
                httpCode = 403,
                errorMessage = "Customer does not belong to current user",
                activeToken = activeToken
            )
        }

        var txRes = firebaseApi.getTransactionsByCustomer(equalTo = "\"$customerId\"", auth = activeToken)
        if (txRes.code() == 401) {
            val fresh = refreshToken()
            if (!fresh.isNullOrBlank()) {
                activeToken = fresh
                txRes = firebaseApi.getTransactionsByCustomer(equalTo = "\"$customerId\"", auth = activeToken)
            }
        }
        if (!txRes.isSuccessful) {
            return CloudRecalcOutcome(
                success = false,
                httpCode = txRes.code(),
                errorMessage = txRes.message(),
                activeToken = activeToken
            )
        }

        val rawMap = txRes.body().orEmpty()
            .filter { it.value.userId == userId || it.value.userId.isBlank() }

        val entries = rawMap.map { (id, dto) ->
            LedgerCalculator.CloudTransactionEntry(id = id, dto = dto)
        }.toMutableList()

        val now = System.currentTimeMillis()
        var createdLegacyOpening = false
        if (convertLegacyOpeningBalance && entries.isEmpty() && abs(cloudCustomer.balance) >= 0.01) {
            val openingAmt = LedgerCalculator.normalizeAmount(cloudCustomer.balance)
            val openingType = if (openingAmt < 0.0) Constants.TX_TYPE_GAVE else Constants.TX_TYPE_GOT
            val openingTs = if (cloudCustomer.createdAt > 0L) cloudCustomer.createdAt else now
            val openingDate = DateUtils.formatIsoDate(java.util.Date(openingTs))
            val openingTxId = "tx_" + UUID.randomUUID().toString().replace("-", "").take(16)
            val openingDto = FirebaseTransactionDto(
                userId = userId,
                customerId = customerId,
                amount = openingAmt,
                type = openingType,
                description = "Opening Balance",
                date = openingDate,
                timestamp = openingTs,
                balance = openingAmt,
                attachment = null,
                attachments = emptyList(),
                clientTxId = UUID.randomUUID().toString(),
                isOpeningBalance = true
            )
            var putOpeningRes = firebaseApi.putTransaction(openingTxId, openingDto, activeToken)
            if (putOpeningRes.code() == 401) {
                val fresh = refreshToken()
                if (!fresh.isNullOrBlank()) {
                    activeToken = fresh
                    putOpeningRes = firebaseApi.putTransaction(openingTxId, openingDto, activeToken)
                }
            }
            if (!putOpeningRes.isSuccessful) {
                return CloudRecalcOutcome(
                    success = false,
                    httpCode = putOpeningRes.code(),
                    errorMessage = putOpeningRes.message(),
                    activeToken = activeToken
                )
            }
            entries.add(LedgerCalculator.CloudTransactionEntry(id = openingTxId, dto = openingDto))
            createdLegacyOpening = true
        }

        val calc = LedgerCalculator.recalculateCloud(entries)
        val originalById = entries.associate { it.id to it.dto }
        val customerNeedsUpdate = abs(cloudCustomer.balance - calc.finalBalance) >= 0.005
        val needsRemotePatch = createdLegacyOpening || calc.changedEntries.isNotEmpty() || customerNeedsUpdate

        val resolvedUpdatedAt = maxOf(now, cloudCustomer.updatedAt)

        if (needsRemotePatch) {
            val multiPathUpdates = buildJsonObject {
                for (changed in calc.changedEntries) {
                    put("transactions/${changed.id}/balance", JsonPrimitive(changed.dto.balance))
                    val orig = originalById[changed.id]
                    if (orig != null && abs(orig.amount - changed.dto.amount) >= 0.005) {
                        put("transactions/${changed.id}/amount", JsonPrimitive(changed.dto.amount))
                    }
                }
                put("customers/$customerId/balance", JsonPrimitive(calc.finalBalance))
                put("customers/$customerId/updatedAt", JsonPrimitive(resolvedUpdatedAt))
            }

            var patchRes = firebaseApi.patchMultiPath(multiPathUpdates, activeToken)
            if (patchRes.code() == 401) {
                val fresh = refreshToken()
                if (!fresh.isNullOrBlank()) {
                    activeToken = fresh
                    patchRes = firebaseApi.patchMultiPath(multiPathUpdates, activeToken)
                }
            }
            if (!patchRes.isSuccessful) {
                return CloudRecalcOutcome(
                    success = false,
                    httpCode = patchRes.code(),
                    errorMessage = patchRes.message(),
                    activeToken = activeToken
                )
            }
        }

        localWriteMutex.withLock {
            val hasPending = hasOtherPendingOpsForCustomer(customerId, excludingOpId = "")
            if (!hasPending) {
                val localExisting = transactionDao.getTransactionsByCustomer(customerId).associateBy { it.id }
                val syncedEntities = calc.updatedEntries.map { entry ->
                    val dto = entry.dto
                    val resolvedTs = DateUtils.getResolvedTimestamp(dto.date, dto.timestamp)
                    val listFromAttachments = dto.attachments.map { it.trim() }.filter { it.isNotBlank() }
                    val listFromAttachment = dto.attachment?.split(",")?.map { it.trim() }?.filter { it.isNotBlank() } ?: emptyList()
                    val combinedList = if (listFromAttachments.size >= listFromAttachment.size) {
                        listFromAttachments
                    } else {
                        listFromAttachment
                    }
                    val resolvedAttachment = if (combinedList.isNotEmpty()) combinedList.joinToString(",") else null
                    val existingEntity = localExisting[entry.id]
                    TransactionEntity(
                        id = entry.id,
                        clientTxId = dto.clientTxId ?: existingEntity?.clientTxId ?: entry.id,
                        userId = dto.userId.ifBlank { userId },
                        customerId = dto.customerId.ifBlank { customerId },
                        amount = dto.amount,
                        type = dto.type,
                        description = dto.description,
                        date = dto.date,
                        timestamp = resolvedTs,
                        balance = dto.balance,
                        attachment = resolvedAttachment ?: existingEntity?.attachment,
                        isOpeningBalance = dto.isOpeningBalance ?: existingEntity?.isOpeningBalance ?: false,
                        syncStatus = Constants.SYNC_STATUS_SYNCED
                    )
                }
                val cloudIds = syncedEntities.map { it.id }.toSet()
                for ((localId, _) in localExisting) {
                    if (localId !in cloudIds) {
                        transactionDao.deleteById(localId)
                    }
                }
                if (syncedEntities.isNotEmpty()) {
                    transactionDao.insertOrUpdateAll(syncedEntities)
                }

                val localCust = customerDao.getCustomerById(customerId)
                val resolvedPhoto = ImageUtils.resolveCustomerPhotoUrlOrDefault(cloudCustomer.photoURL)
                if (localCust != null) {
                    customerDao.update(
                        localCust.copy(
                            balance = calc.finalBalance,
                            updatedAt = if (needsRemotePatch) resolvedUpdatedAt else maxOf(localCust.updatedAt, cloudCustomer.updatedAt),
                            photoURL = resolvedPhoto,
                            syncStatus = Constants.SYNC_STATUS_SYNCED
                        )
                    )
                } else {
                    customerDao.insertOrUpdate(
                        CustomerEntity(
                            id = customerId,
                            userId = cloudCustomer.userId,
                            name = cloudCustomer.name,
                            phone = cloudCustomer.phone,
                            email = cloudCustomer.email,
                            balance = calc.finalBalance,
                            type = cloudCustomer.type,
                            photoURL = resolvedPhoto,
                            gst = cloudCustomer.gst,
                            dueDate = cloudCustomer.dueDate,
                            createdAt = cloudCustomer.createdAt,
                            updatedAt = if (needsRemotePatch) resolvedUpdatedAt else cloudCustomer.updatedAt,
                            syncStatus = Constants.SYNC_STATUS_SYNCED
                        )
                    )
                }
            }
        }

        return CloudRecalcOutcome(
            success = true,
            repaired = needsRemotePatch,
            finalBalance = calc.finalBalance,
            activeToken = activeToken
        )
    }

    suspend fun recalculateCustomerLedger(customerId: String): Result<Double> = withContext(Dispatchers.IO) {
        try {
            synchronize()
            syncMutex.withLock {
                val token = sessionManager.getIdToken().takeIf { it.isNotBlank() }
                val outcome = recalculateCustomerLedgerInCloud(
                    customerId = customerId,
                    initialToken = token,
                    convertLegacyOpeningBalance = true
                )
                if (outcome.success) {
                    Result.success(outcome.finalBalance)
                } else {
                    Result.failure(IllegalStateException(outcome.errorMessage ?: "Failed to recalculate ledger (HTTP ${outcome.httpCode})"))
                }
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun recalculateAllCustomerLedgers(): Result<Pair<Int, Int>> = withContext(Dispatchers.IO) {
        try {
            synchronize()
            syncMutex.withLock {
                val userId = sessionManager.getUserId()
                if (userId.isBlank()) {
                    return@withContext Result.failure(IllegalStateException("Not authenticated"))
                }
                var activeToken = sessionManager.getIdToken().takeIf { it.isNotBlank() } ?: refreshToken()
                if (activeToken.isNullOrBlank()) {
                    return@withContext Result.failure(IllegalStateException("Session expired. Please sign in again."))
                }

                val customers = customerDao.getCustomersByUser(userId)
                var checked = 0
                var repaired = 0
                for (customer in customers) {
                    val outcome = recalculateCustomerLedgerInCloud(
                        customerId = customer.id,
                        initialToken = activeToken,
                        convertLegacyOpeningBalance = true
                    )
                    if (outcome.activeToken != null) {
                        activeToken = outcome.activeToken
                    }
                    if (outcome.success) {
                        checked++
                        if (outcome.repaired) {
                            repaired++
                        }
                    }
                }
                Result.success(checked to repaired)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun reconcileMismatchedCustomerBalances(): Int = withContext(Dispatchers.IO) {
        syncMutex.withLock {
            val token = sessionManager.getIdToken().takeIf { it.isNotBlank() }
            reconcileMismatchedCustomerBalancesInternal(token)
        }
    }

    private suspend fun reconcileMismatchedCustomerBalancesInternal(token: String?): Int {
        val userId = sessionManager.getUserId()
        if (userId.isBlank()) return 0

        val customerIdsToRepair = mutableListOf<String>()

        localWriteMutex.withLock {
            val dirtyState = getDirtySyncState(userId)
            val customers = customerDao.getCustomersByUser(userId)

            for (customer in customers) {
                if (customer.id in dirtyState.dirtyCustomerIds || customer.id in dirtyState.deletedCustomerIds) {
                    continue
                }
                if (customer.syncStatus != Constants.SYNC_STATUS_SYNCED) {
                    continue
                }

                val rawTxs = transactionDao.getTransactionsByCustomer(customer.id)
                    .filter { it.id !in dirtyState.deletedTransactionIds }
                if (rawTxs.isEmpty()) continue

                val calc = LedgerCalculator.recalculateLocal(rawTxs)
                val customerMismatch = abs(customer.balance - calc.finalBalance) >= 0.01
                if (calc.changedTransactions.isNotEmpty() || customerMismatch) {
                    if (calc.changedTransactions.isNotEmpty()) {
                        transactionDao.insertOrUpdateAll(calc.changedTransactions)
                    }
                    if (customerMismatch) {
                        val now = maxOf(System.currentTimeMillis(), customer.updatedAt)
                        customerDao.update(
                            customer.copy(
                                balance = calc.finalBalance,
                                updatedAt = now
                            )
                        )
                    }
                    customerIdsToRepair.add(customer.id)
                }
            }
        }

        if (customerIdsToRepair.isEmpty()) return 0

        var activeToken = token
        var repairedCount = 0
        if (!activeToken.isNullOrBlank()) {
            for (customerId in customerIdsToRepair) {
                try {
                    val outcome = recalculateCustomerLedgerInCloud(
                        customerId = customerId,
                        initialToken = activeToken,
                        convertLegacyOpeningBalance = false
                    )
                    if (outcome.activeToken != null) {
                        activeToken = outcome.activeToken
                    }
                    if (outcome.success) {
                        repairedCount++
                    }
                } catch (_: Exception) {
                }
            }
        }

        return if (repairedCount > 0) repairedCount else customerIdsToRepair.size
    }

    suspend fun repairMismatchedTransactionDates() = withContext(Dispatchers.IO) {
        repairMismatchedTransactionDatesInternal()
    }

    private suspend fun repairMismatchedTransactionDatesInternal() {
        try {
            val userId = sessionManager.getUserId()
            if (userId.isBlank()) return
            localWriteMutex.withLock {
                val txs = transactionDao.getAllTransactionsByUser(userId)
                val mismatched = txs.filter { tx ->
                    tx.date.isNotBlank() && DateUtils.getResolvedTimestamp(tx.date, tx.timestamp) != tx.timestamp
                }
                if (mismatched.isNotEmpty()) {
                    val repaired = mismatched.map { tx ->
                        tx.copy(timestamp = DateUtils.getResolvedTimestamp(tx.date, tx.timestamp))
                    }
                    transactionDao.insertOrUpdateAll(repaired)
                }
            }
        } catch (_: Exception) {}
    }
}
