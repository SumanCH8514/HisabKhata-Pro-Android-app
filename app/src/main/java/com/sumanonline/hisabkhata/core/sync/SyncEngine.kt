package com.sumanonline.hisabkhata.core.sync

import com.sumanonline.hisabkhata.core.common.Constants
import com.sumanonline.hisabkhata.core.common.DateUtils
import com.sumanonline.hisabkhata.core.common.ImageUtils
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

            val customer = CustomerEntity(
                id = customerId,
                userId = userId,
                name = name.trim(),
                phone = phone.trim(),
                email = email.trim(),
                balance = openingBalance,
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
                balance = customer.balance,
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

            val customer = customerDao.getCustomerById(customerId)
                ?: throw IllegalStateException("Customer not found")

            val currentBalance = customer.balance
            val newCustomerBalance = currentBalance + amount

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
                amount = amount,
                type = type,
                description = description.trim(),
                date = date,
                timestamp = txTimestamp,
                balance = newCustomerBalance,
                attachment = attachmentString,
                syncStatus = Constants.SYNC_STATUS_PENDING
            )

            transactionDao.insertOrUpdate(transaction)
            customerDao.updateBalance(customerId, newCustomerBalance, now, Constants.SYNC_STATUS_PENDING)

            val dto = FirebaseTransactionDto(
                userId = userId,
                customerId = customerId,
                amount = amount,
                type = type,
                description = description.trim(),
                date = date,
                timestamp = txTimestamp,
                balance = newCustomerBalance,
                attachment = primaryAttachment,
                attachments = allAttachments,
                clientTxId = clientTxId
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
            val customer = customerDao.getCustomerById(customerId)
            if (customer != null) {
                val newBalance = customer.balance - amount
                customerDao.updateBalance(customerId, newBalance, System.currentTimeMillis(), Constants.SYNC_STATUS_PENDING)
            }
            transactionDao.deleteById(txId)

            val outboxOp = OutboxOperationEntity(
                operationId = UUID.randomUUID().toString(),
                operationType = Constants.OP_DELETE_TRANSACTION,
                entityId = txId,
                userId = userId,
                payloadJson = json.encodeToString(
                    mapOf("customerId" to customerId, "txId" to txId, "amount" to amount.toString())
                ),
                createdAt = System.currentTimeMillis(),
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
            val customer = customerDao.getCustomerById(customerId)

            val delta = newAmount - oldAmount
            val newCustomerBalance = (customer?.balance ?: 0.0) + delta
            if (delta != 0.0) {
                customerDao.updateBalance(customerId, newCustomerBalance, now, Constants.SYNC_STATUS_PENDING)
            }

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
            val baseTs = timestamp ?: existing?.timestamp ?: now
            val txTimestamp = DateUtils.getResolvedTimestamp(date, baseTs)

            val updated = (existing ?: TransactionEntity(
                id = txId,
                clientTxId = clientTxId,
                userId = userId,
                customerId = customerId,
                amount = newAmount,
                type = type,
                description = description.trim(),
                date = date,
                timestamp = txTimestamp,
                balance = newCustomerBalance,
                attachment = attachmentString,
                syncStatus = Constants.SYNC_STATUS_PENDING
            )).copy(
                amount = newAmount,
                type = type,
                description = description.trim(),
                date = date,
                timestamp = txTimestamp,
                balance = newCustomerBalance,
                attachment = attachmentString,
                syncStatus = Constants.SYNC_STATUS_PENDING
            )

            transactionDao.insertOrUpdate(updated)

            val dto = FirebaseTransactionDto(
                userId = userId,
                customerId = customerId,
                amount = newAmount,
                type = type,
                description = description.trim(),
                date = date,
                timestamp = txTimestamp,
                balance = newCustomerBalance,
                attachment = primaryAttachment,
                attachments = allAttachments,
                clientTxId = clientTxId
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
            Constants.OP_CREATE_TRANSACTION -> {
                val dto = json.decodeFromString(FirebaseTransactionDto.serializer(), op.payloadJson)
                val res = firebaseApi.putTransaction(op.entityId, dto, token)
                if (!res.isSuccessful) {
                    return ExecutionResult(isSuccess = false, httpCode = res.code(), errorMessage = res.message())
                }

                var targetBalance: Double? = null
                var targetUpdatedAt = System.currentTimeMillis()

                localWriteMutex.withLock {
                    transactionDao.getTransactionById(op.entityId)?.let {
                        transactionDao.update(it.copy(syncStatus = Constants.SYNC_STATUS_SYNCED))
                    }
                    val localCustomer = customerDao.getCustomerById(dto.customerId)
                    if (localCustomer != null) {
                        val hasOtherOps = hasOtherPendingOpsForCustomer(dto.customerId, op.operationId)
                        targetBalance = if (hasOtherOps) dto.balance else localCustomer.balance
                        targetUpdatedAt = maxOf(System.currentTimeMillis(), localCustomer.updatedAt)
                    }
                }

                val patchBalance = targetBalance
                if (patchBalance != null) {
                    val patchObj = buildJsonObject {
                        put("balance", JsonPrimitive(patchBalance))
                        put("updatedAt", JsonPrimitive(targetUpdatedAt))
                    }
                    val patchRes = firebaseApi.patchCustomer(dto.customerId, patchObj, token)
                    if (!patchRes.isSuccessful) {
                        return ExecutionResult(
                            isSuccess = false,
                            httpCode = patchRes.code(),
                            errorMessage = patchRes.message()
                        )
                    }
                    localWriteMutex.withLock {
                        val hasOtherOps = hasOtherPendingOpsForCustomer(dto.customerId, op.operationId)
                        if (!hasOtherOps) {
                            customerDao.getCustomerById(dto.customerId)?.let { latest ->
                                if (abs(latest.balance - patchBalance) < 0.001) {
                                    customerDao.update(latest.copy(syncStatus = Constants.SYNC_STATUS_SYNCED))
                                }
                            }
                        }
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
                    var targetBalance: Double? = null
                    var targetUpdatedAt = System.currentTimeMillis()

                    localWriteMutex.withLock {
                        val localCustomer = customerDao.getCustomerById(customerId)
                        val hasOtherOps = hasOtherPendingOpsForCustomer(customerId, op.operationId)
                        if (localCustomer != null && !hasOtherOps) {
                            targetBalance = localCustomer.balance
                            targetUpdatedAt = maxOf(System.currentTimeMillis(), localCustomer.updatedAt)
                        }
                    }

                    val patchBalance = targetBalance
                    if (patchBalance != null) {
                        val patchObj = buildJsonObject {
                            put("balance", JsonPrimitive(patchBalance))
                            put("updatedAt", JsonPrimitive(targetUpdatedAt))
                        }
                        val patchRes = firebaseApi.patchCustomer(customerId, patchObj, token)
                        if (!patchRes.isSuccessful) {
                            return ExecutionResult(
                                isSuccess = false,
                                httpCode = patchRes.code(),
                                errorMessage = patchRes.message()
                            )
                        }
                        localWriteMutex.withLock {
                            val hasOtherOps = hasOtherPendingOpsForCustomer(customerId, op.operationId)
                            if (!hasOtherOps) {
                                customerDao.getCustomerById(customerId)?.let { latest ->
                                    if (abs(latest.balance - patchBalance) < 0.001) {
                                        customerDao.update(latest.copy(syncStatus = Constants.SYNC_STATUS_SYNCED))
                                    }
                                }
                            }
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

    suspend fun reconcileMismatchedCustomerBalances(): Int = withContext(Dispatchers.IO) {
        syncMutex.withLock {
            val token = sessionManager.getIdToken().takeIf { it.isNotBlank() }
            reconcileMismatchedCustomerBalancesInternal(token)
        }
    }

    private suspend fun reconcileMismatchedCustomerBalancesInternal(token: String?): Int {
        val userId = sessionManager.getUserId()
        if (userId.isBlank()) return 0

        data class PendingCustomerPatch(val customerId: String, val targetBalance: Double, val updatedAt: Long)

        val patchesNeeded = mutableListOf<PendingCustomerPatch>()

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

                val sortedTxs = rawTxs.sortedWith(
                    compareBy<TransactionEntity> {
                        DateUtils.getResolvedTimestamp(it.date, it.timestamp)
                    }.thenBy { it.id }
                )

                val latestTx = sortedTxs.last()
                if (abs(latestTx.balance - customer.balance) < 0.01) {
                    continue
                }

                val missedLatestOnly = abs((customer.balance + latestTx.amount) - latestTx.balance) < 0.01

                var runningFromZero = 0.0
                var fullChainConsistentFromZero = true
                for (tx in sortedTxs) {
                    runningFromZero += tx.amount
                    if (abs(runningFromZero - tx.balance) >= 0.01) {
                        fullChainConsistentFromZero = false
                        break
                    }
                }

                if (missedLatestOnly || fullChainConsistentFromZero) {
                    val now = maxOf(System.currentTimeMillis(), customer.updatedAt)
                    customerDao.update(
                        customer.copy(
                            balance = latestTx.balance,
                            updatedAt = now,
                            syncStatus = Constants.SYNC_STATUS_PENDING
                        )
                    )
                    patchesNeeded.add(
                        PendingCustomerPatch(
                            customerId = customer.id,
                            targetBalance = latestTx.balance,
                            updatedAt = now
                        )
                    )
                }
            }
        }

        if (patchesNeeded.isEmpty()) return 0

        var activeToken = token
        for (patch in patchesNeeded) {
            var patchedOnCloud = false
            if (!activeToken.isNullOrBlank()) {
                try {
                    val patchObj = buildJsonObject {
                        put("balance", JsonPrimitive(patch.targetBalance))
                        put("updatedAt", JsonPrimitive(patch.updatedAt))
                    }
                    var res = firebaseApi.patchCustomer(patch.customerId, patchObj, activeToken)
                    if (res.code() == 401) {
                        val fresh = refreshToken()
                        if (!fresh.isNullOrBlank()) {
                            activeToken = fresh
                            res = firebaseApi.patchCustomer(patch.customerId, patchObj, activeToken)
                        }
                    }
                    patchedOnCloud = res.isSuccessful
                } catch (_: Exception) {
                    patchedOnCloud = false
                }
            }

            localWriteMutex.withLock {
                val latestLocal = customerDao.getCustomerById(patch.customerId) ?: return@withLock
                if (abs(latestLocal.balance - patch.targetBalance) < 0.001) {
                    if (patchedOnCloud) {
                        customerDao.update(latestLocal.copy(syncStatus = Constants.SYNC_STATUS_SYNCED))
                    } else {
                        val alreadyQueued = outboxDao.getAllUnsyncedOperations().any {
                            it.operationType == Constants.OP_UPDATE_CUSTOMER && it.entityId == patch.customerId
                        }
                        if (!alreadyQueued) {
                            val dto = FirebaseCustomerDto(
                                userId = latestLocal.userId,
                                name = latestLocal.name,
                                phone = latestLocal.phone,
                                email = latestLocal.email,
                                balance = latestLocal.balance,
                                type = latestLocal.type,
                                photoURL = ImageUtils.resolveCustomerPhotoUrlOrDefault(latestLocal.photoURL),
                                gst = latestLocal.gst,
                                dueDate = latestLocal.dueDate,
                                createdAt = latestLocal.createdAt,
                                updatedAt = latestLocal.updatedAt
                            )
                            outboxDao.insertOperation(
                                OutboxOperationEntity(
                                    operationId = UUID.randomUUID().toString(),
                                    operationType = Constants.OP_UPDATE_CUSTOMER,
                                    entityId = latestLocal.id,
                                    userId = latestLocal.userId,
                                    payloadJson = json.encodeToString(FirebaseCustomerDto.serializer(), dto),
                                    createdAt = System.currentTimeMillis(),
                                    status = Constants.SYNC_STATUS_PENDING
                                )
                            )
                        }
                    }
                }
            }
        }

        return patchesNeeded.size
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
