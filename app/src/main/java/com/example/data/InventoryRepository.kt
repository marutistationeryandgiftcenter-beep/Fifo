package com.example.data

import android.content.Context
import com.example.R
import com.example.domain.FifoEngine
import com.example.model.Product
import com.example.model.StockAlert
import com.example.model.StockBatch
import com.example.model.StockTransaction
import com.example.model.UserRole
import com.example.model.Workspace
import com.example.model.WorkspaceInvite
import com.example.model.WorkspaceMember
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.Locale

class InventoryRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    private fun <T> Flow<T>.logAndRethrow(operationType: OperationType, path: String, expectedUid: String): Flow<T> =
        this.catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val exceptionToLog = firestoreError ?: (error as? Exception)
            if (exceptionToLog != null && auth.currentUser?.uid == expectedUid) {
                handleFirestoreError(exceptionToLog, operationType, path)
            }
            throw error
        }

    fun observeWorkspaces(): Flow<List<Workspace>> = flow {
        val uid = requireUserId()
        val path = "workspaces"
        emitAll(
            db.collection(path)
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Workspace::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt?.seconds ?: Long.MAX_VALUE }
                }
                .logAndRethrow(OperationType.LIST, path, uid)
        )
    }

    fun observePendingInvites(userEmail: String): Flow<List<WorkspaceInvite>> = flow {
        val uid = requireUserId()
        val cleanEmail = userEmail.trim().lowercase(Locale.ROOT)
        if (cleanEmail.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "invites"
        emitAll(
            db.collection(path)
                .whereEqualTo("invitedEmail", cleanEmail)
                .snapshots()
                .map { snap ->
                    snap.toObjects(WorkspaceInvite::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .filter { it.status == "PENDING" }
                }
                .logAndRethrow(OperationType.LIST, path, uid)
        )
    }

    fun observeProducts(workspaceId: String): Flow<List<Product>> = flow {
        val uid = requireUserId()
        if (workspaceId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "workspaces/$workspaceId/products"
        emitAll(
            db.collection("workspaces").document(workspaceId).collection("products")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Product::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.name.lowercase(Locale.ROOT) }
                }
                .logAndRethrow(OperationType.LIST, path, uid)
        )
    }

    fun observeBatches(workspaceId: String): Flow<List<StockBatch>> = flow {
        val uid = requireUserId()
        if (workspaceId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "workspaces/$workspaceId/batches"
        emitAll(
            db.collection("workspaces").document(workspaceId).collection("batches")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(StockBatch::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.purchaseDateMillis }
                }
                .logAndRethrow(OperationType.LIST, path, uid)
        )
    }

    fun observeTransactions(workspaceId: String): Flow<List<StockTransaction>> = flow {
        val uid = requireUserId()
        if (workspaceId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "workspaces/$workspaceId/transactions"
        emitAll(
            db.collection("workspaces").document(workspaceId).collection("transactions")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(StockTransaction::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: Long.MAX_VALUE }
                }
                .logAndRethrow(OperationType.LIST, path, uid)
        )
    }

    fun observeAlerts(workspaceId: String): Flow<List<StockAlert>> = flow {
        val uid = requireUserId()
        if (workspaceId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "workspaces/$workspaceId/alerts"
        emitAll(
            db.collection("workspaces").document(workspaceId).collection("alerts")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(StockAlert::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt?.seconds ?: it.createdAt?.seconds ?: 0L }
                }
                .logAndRethrow(OperationType.LIST, path, uid)
        )
    }

    fun observeMembers(workspaceId: String): Flow<List<WorkspaceMember>> = flow {
        val uid = requireUserId()
        if (workspaceId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "workspaces/$workspaceId/members"
        emitAll(
            db.collection("workspaces").document(workspaceId).collection("members")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(WorkspaceMember::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.role }
                }
                .logAndRethrow(OperationType.LIST, path, uid)
        )
    }

    suspend fun ensurePersonalWorkspace(displayName: String, email: String): Result<String> {
        val uid = auth.currentUser?.uid
        val path = "workspaces/${uid ?: "unauthenticated"}"
        return try {
            val userId = requireUserId()
            val wsRef = db.collection("workspaces").document(userId)
            val snap = wsRef.get().await()
            if (!snap.exists()) {
                val safeName = displayName.trim().ifBlank { "My Warehouse" }.take(40)
                val wsName = "$safeName Inventory".take(80)
                val safeEmail = email.trim().lowercase(Locale.ROOT).ifBlank { "owner@workspace.local" }.take(120)
                val safeDisplayName = displayName.trim().ifBlank { "Owner" }.take(80)

                val batch = db.batch()
                batch.set(
                    wsRef,
                    mapOf(
                        "ownerId" to userId,
                        "name" to wsName,
                        "memberUids" to listOf(userId),
                        "memberRoles" to mapOf(userId to UserRole.ADMIN.name),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                val memberRef = wsRef.collection("members").document(userId)
                batch.set(
                    memberRef,
                    mapOf(
                        "uid" to userId,
                        "workspaceId" to userId,
                        "displayName" to safeDisplayName,
                        "email" to safeEmail,
                        "role" to UserRole.ADMIN.name,
                        "status" to "ACTIVE",
                        "memberUids" to listOf(userId),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.commit().await()
            }
            Result.success(userId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun createProduct(
        workspaceId: String,
        memberUids: List<String>,
        sku: String,
        name: String,
        category: String,
        unit: String,
        reorderLevel: Long
    ): Result<String> {
        val path = "workspaces/$workspaceId/products"
        return try {
            val uid = requireUserId()
            require(workspaceId.isNotBlank())
            val cleanSku = sku.trim().take(40)
            val cleanName = name.trim().take(100)
            val cleanCategory = category.trim().ifBlank { "General" }.take(60)
            val cleanUnit = unit.trim().ifBlank { "pcs" }.take(20)
            require(cleanSku.isNotEmpty() && cleanName.isNotEmpty()) { "SKU and Name are required." }
            require(reorderLevel >= 0L) { "Reorder level must be >= 0" }

            val safeMembers = if (uid in memberUids) memberUids.take(25) else (memberUids + uid).distinct().take(25)
            val productRef = db.collection("workspaces").document(workspaceId).collection("products").document()
            productRef.set(
                mapOf(
                    "workspaceId" to workspaceId,
                    "sku" to cleanSku,
                    "name" to cleanName,
                    "category" to cleanCategory,
                    "unit" to cleanUnit,
                    "reorderLevel" to reorderLevel,
                    "totalQuantity" to 0L,
                    "totalValue" to 0.0,
                    "latestPurchaseRate" to 0.0,
                    "createdBy" to uid,
                    "memberUids" to safeMembers,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(productRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateProduct(
        workspaceId: String,
        productId: String,
        sku: String,
        name: String,
        category: String,
        unit: String,
        reorderLevel: Long
    ): Result<Unit> {
        val path = "workspaces/$workspaceId/products/$productId"
        return try {
            requireUserId()
            val cleanSku = sku.trim().take(40)
            val cleanName = name.trim().take(100)
            val cleanCategory = category.trim().ifBlank { "General" }.take(60)
            val cleanUnit = unit.trim().ifBlank { "pcs" }.take(20)
            require(cleanSku.isNotEmpty() && cleanName.isNotEmpty()) { "SKU and Name are required." }
            require(reorderLevel >= 0L)

            db.collection("workspaces").document(workspaceId)
                .collection("products").document(productId)
                .update(
                    mapOf(
                        "sku" to cleanSku,
                        "name" to cleanName,
                        "category" to cleanCategory,
                        "unit" to cleanUnit,
                        "reorderLevel" to reorderLevel,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteProduct(workspaceId: String, productId: String): Result<Unit> {
        val path = "workspaces/$workspaceId/products/$productId"
        return try {
            requireUserId()
            db.collection("workspaces").document(workspaceId)
                .collection("products").document(productId)
                .delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun recordStockIn(
        workspaceId: String,
        productId: String,
        quantity: Long,
        purchaseRate: Double,
        supplierName: String,
        batchCode: String,
        referenceNote: String,
        performedByName: String,
        purchaseDateMillis: Long = System.currentTimeMillis()
    ): Result<Unit> {
        val path = "workspaces/$workspaceId/batches"
        return try {
            val uid = requireUserId()
            require(quantity > 0L) { "Quantity must be greater than 0" }
            require(purchaseRate >= 0.0) { "Purchase rate cannot be negative" }

            val wsRef = db.collection("workspaces").document(workspaceId)
            val productRef = wsRef.collection("products").document(productId)
            val batchRef = wsRef.collection("batches").document()
            val txRef = wsRef.collection("transactions").document()
            val stockAlertId = "stock_$productId"
            val stockAlertRef = wsRef.collection("alerts").document(stockAlertId)
            val rateAlertRef = wsRef.collection("alerts").document()

            val cleanSupplier = supplierName.trim().ifBlank { "Direct Supplier" }.take(80)
            val cleanBatch = batchCode.trim().ifBlank { "B-${System.currentTimeMillis() % 100000}" }.take(40)
            val cleanNote = referenceNote.trim().take(200)
            val cleanUser = performedByName.trim().ifBlank { "Team Member" }.take(80)

            db.runTransaction { transaction ->
                val productSnap = transaction.get(productRef)
                val product = productSnap.toObject(Product::class.java)
                    ?: throw IllegalStateException("Product not found")
                val existingAlertSnap = transaction.get(stockAlertRef)

                val memberList = if (uid in product.memberUids) product.memberUids else (product.memberUids + uid).distinct()
                val batchTotalCost = quantity.toDouble() * purchaseRate
                val newTotalQty = product.totalQuantity + quantity
                val newTotalValue = product.totalValue + batchTotalCost

                transaction.set(
                    batchRef,
                    mapOf(
                        "workspaceId" to workspaceId,
                        "productId" to productId,
                        "productName" to product.name,
                        "sku" to product.sku,
                        "batchCode" to cleanBatch,
                        "supplierName" to cleanSupplier,
                        "purchaseRate" to purchaseRate,
                        "initialQty" to quantity,
                        "remainingQty" to quantity,
                        "purchaseDateMillis" to purchaseDateMillis,
                        "status" to "ACTIVE",
                        "createdBy" to uid,
                        "memberUids" to memberList,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )

                transaction.update(
                    productRef,
                    mapOf(
                        "totalQuantity" to newTotalQty,
                        "totalValue" to newTotalValue,
                        "latestPurchaseRate" to purchaseRate,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )

                transaction.set(
                    txRef,
                    mapOf(
                        "workspaceId" to workspaceId,
                        "productId" to productId,
                        "productName" to product.name,
                        "sku" to product.sku,
                        "type" to "STOCK_IN",
                        "quantity" to quantity,
                        "effectiveUnitRate" to purchaseRate,
                        "totalCost" to batchTotalCost,
                        "sellingUnitRate" to 0.0,
                        "referenceNote" to cleanNote.ifBlank { "Purchase from $cleanSupplier ($cleanBatch)" }.take(200),
                        "performedByUid" to uid,
                        "performedByName" to cleanUser,
                        "batchAllocations" to listOf(
                            mapOf(
                                "batchId" to batchRef.id,
                                "batchCode" to cleanBatch,
                                "qty" to quantity,
                                "purchaseRate" to purchaseRate,
                                "lineCost" to batchTotalCost
                            )
                        ),
                        "memberUids" to memberList,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )

                // Resolve or update stock alert
                if (newTotalQty > product.reorderLevel) {
                    if (existingAlertSnap.exists()) {
                        transaction.update(
                            stockAlertRef,
                            mapOf(
                                "alertType" to "LOW_STOCK",
                                "severity" to "INFO",
                                "message" to "${product.name} restocked (+$quantity ${product.unit})",
                                "currentQty" to newTotalQty,
                                "reorderLevel" to product.reorderLevel,
                                "status" to "RESOLVED",
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                } else {
                    val alertType = if (newTotalQty == 0L) "OUT_OF_STOCK" else "LOW_STOCK"
                    val severity = if (newTotalQty == 0L) "CRITICAL" else "WARNING"
                    val msg = "${product.name} (${product.sku}): $newTotalQty ${product.unit} <= reorder ${product.reorderLevel}".take(200)
                    if (existingAlertSnap.exists()) {
                        transaction.update(
                            stockAlertRef,
                            mapOf(
                                "alertType" to alertType,
                                "severity" to severity,
                                "message" to msg,
                                "currentQty" to newTotalQty,
                                "reorderLevel" to product.reorderLevel,
                                "status" to "ACTIVE",
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    } else {
                        transaction.set(
                            stockAlertRef,
                            mapOf(
                                "workspaceId" to workspaceId,
                                "productId" to productId,
                                "productName" to product.name,
                                "sku" to product.sku,
                                "alertType" to alertType,
                                "severity" to severity,
                                "message" to msg,
                                "currentQty" to newTotalQty,
                                "reorderLevel" to product.reorderLevel,
                                "status" to "ACTIVE",
                                "memberUids" to memberList,
                                "createdAt" to FieldValue.serverTimestamp(),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                }

                // Purchase rate spike alert (>= 15%)
                if (FifoEngine.isPurchaseRateSpike(product.latestPurchaseRate, purchaseRate)) {
                    val pct = (((purchaseRate - product.latestPurchaseRate) / product.latestPurchaseRate) * 100.0).toInt()
                    transaction.set(
                        rateAlertRef,
                        mapOf(
                            "workspaceId" to workspaceId,
                            "productId" to productId,
                            "productName" to product.name,
                            "sku" to product.sku,
                            "alertType" to "RATE_SPIKE",
                            "severity" to "INFO",
                            "message" to "Purchase rate +$pct%: ₹${"%.2f".format(product.latestPurchaseRate)} -> ₹${"%.2f".format(purchaseRate)}".take(200),
                            "currentQty" to newTotalQty,
                            "reorderLevel" to product.reorderLevel,
                            "status" to "ACTIVE",
                            "memberUids" to memberList,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }.await()

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun recordFifoStockOut(
        workspaceId: String,
        productId: String,
        quantity: Long,
        sellingUnitRate: Double,
        referenceNote: String,
        performedByName: String
    ): Result<Unit> {
        val path = "workspaces/$workspaceId/transactions"
        return try {
            val uid = requireUserId()
            require(quantity > 0L) { "Issue quantity must be greater than 0" }
            require(sellingUnitRate >= 0.0)

            val wsRef = db.collection("workspaces").document(workspaceId)
            val productRef = wsRef.collection("products").document(productId)
            val txRef = wsRef.collection("transactions").document()
            val stockAlertRef = wsRef.collection("alerts").document("stock_$productId")

            // Query candidate active batches before transaction to get DocumentReferences
            val batchRefs = wsRef.collection("batches")
                .whereEqualTo("productId", productId)
                .whereArrayContains("memberUids", uid)
                .get()
                .await()
                .documents
                .filter { (it.getLong("remainingQty") ?: 0L) > 0L }
                .map { it.reference }

            val cleanNote = referenceNote.trim().take(200)
            val cleanUser = performedByName.trim().ifBlank { "Team Member" }.take(80)

            db.runTransaction { transaction ->
                val productSnap = transaction.get(productRef)
                val product = productSnap.toObject(Product::class.java)
                    ?: throw IllegalStateException("Product not found")
                val existingAlertSnap = transaction.get(stockAlertRef)

                val freshBatches = batchRefs.mapNotNull { ref ->
                    transaction.get(ref).toObject(StockBatch::class.java)
                }
                val plan = FifoEngine.planConsumption(freshBatches, quantity)
                if (!plan.isFulfillable) {
                    throw IllegalStateException("Insufficient stock: requested $quantity, available ${plan.availableQty}")
                }

                val memberList = if (uid in product.memberUids) product.memberUids else (product.memberUids + uid).distinct()

                for (step in plan.steps) {
                    val bRef = wsRef.collection("batches").document(step.batch.id)
                    transaction.update(
                        bRef,
                        mapOf(
                            "remainingQty" to step.newRemainingQty,
                            "status" to step.newStatus,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }

                transaction.update(
                    productRef,
                    mapOf(
                        "totalQuantity" to plan.remainingStockQty,
                        "totalValue" to plan.remainingStockValue,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )

                transaction.set(
                    txRef,
                    mapOf(
                        "workspaceId" to workspaceId,
                        "productId" to productId,
                        "productName" to product.name,
                        "sku" to product.sku,
                        "type" to "STOCK_OUT",
                        "quantity" to quantity,
                        "effectiveUnitRate" to plan.effectiveUnitRate,
                        "totalCost" to plan.totalFifoCost,
                        "sellingUnitRate" to sellingUnitRate,
                        "referenceNote" to cleanNote.ifBlank { "FIFO Issue (${plan.steps.size} batch)" }.take(200),
                        "performedByUid" to uid,
                        "performedByName" to cleanUser,
                        "batchAllocations" to plan.steps.map { it.toAllocation().toFirestoreMap() }.take(25),
                        "memberUids" to memberList,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )

                if (plan.remainingStockQty <= product.reorderLevel) {
                    val alertType = if (plan.remainingStockQty == 0L) "OUT_OF_STOCK" else "LOW_STOCK"
                    val severity = if (plan.remainingStockQty == 0L) "CRITICAL" else "WARNING"
                    val msg = if (plan.remainingStockQty == 0L) {
                        "${product.name} (${product.sku}) is OUT OF STOCK!"
                    } else {
                        "${product.name} (${product.sku}): ${plan.remainingStockQty} ${product.unit} left (Reorder <= ${product.reorderLevel})"
                    }.take(200)

                    if (existingAlertSnap.exists()) {
                        transaction.update(
                            stockAlertRef,
                            mapOf(
                                "alertType" to alertType,
                                "severity" to severity,
                                "message" to msg,
                                "currentQty" to plan.remainingStockQty,
                                "reorderLevel" to product.reorderLevel,
                                "status" to "ACTIVE",
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    } else {
                        transaction.set(
                            stockAlertRef,
                            mapOf(
                                "workspaceId" to workspaceId,
                                "productId" to productId,
                                "productName" to product.name,
                                "sku" to product.sku,
                                "alertType" to alertType,
                                "severity" to severity,
                                "message" to msg,
                                "currentQty" to plan.remainingStockQty,
                                "reorderLevel" to product.reorderLevel,
                                "status" to "ACTIVE",
                                "memberUids" to memberList,
                                "createdAt" to FieldValue.serverTimestamp(),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                }
            }.await()

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun resolveAlert(workspaceId: String, alertId: String): Result<Unit> {
        val path = "workspaces/$workspaceId/alerts/$alertId"
        return try {
            requireUserId()
            db.collection("workspaces").document(workspaceId)
                .collection("alerts").document(alertId)
                .update(
                    mapOf(
                        "status" to "RESOLVED",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun inviteMemberByEmail(
        workspace: Workspace,
        email: String,
        role: UserRole
    ): Result<Unit> {
        val cleanEmail = email.trim().lowercase(Locale.ROOT)
        val sanitizedKey = cleanEmail.replace(Regex("[^a-z0-9]"), "_")
        val inviteId = "${workspace.id}__$sanitizedKey"
        val path = "invites/$inviteId"
        return try {
            val uid = requireUserId()
            require(cleanEmail.contains("@") && cleanEmail.length in 3..120) { "Enter a valid email address" }
            require(inviteId.length <= 128) { "Email address is too long" }

            db.collection("invites").document(inviteId)
                .set(
                    mapOf(
                        "workspaceId" to workspace.id,
                        "workspaceName" to workspace.name.take(80),
                        "invitedEmail" to cleanEmail,
                        "role" to role.name,
                        "status" to "PENDING",
                        "invitedByUid" to uid,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun acceptWorkspaceInvite(
        invite: WorkspaceInvite,
        displayName: String,
        email: String
    ): Result<Unit> {
        val path = "workspaces/${invite.workspaceId}"
        return try {
            val uid = requireUserId()
            val wsRef = db.collection("workspaces").document(invite.workspaceId)
            val wsSnap = wsRef.get().await()
            val ws = wsSnap.toObject(Workspace::class.java)
                ?: throw IllegalStateException("Workspace not found")

            val updatedUids = (ws.memberUids + uid).distinct().take(25)
            val updatedRoles = ws.memberRoles.toMutableMap().apply { put(uid, invite.role) }

            val batch = db.batch()
            batch.update(
                wsRef,
                mapOf(
                    "memberUids" to updatedUids,
                    "memberRoles" to updatedRoles,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                wsRef.collection("members").document(uid),
                mapOf(
                    "uid" to uid,
                    "workspaceId" to invite.workspaceId,
                    "displayName" to displayName.trim().ifBlank { "Team Member" }.take(80),
                    "email" to email.trim().lowercase(Locale.ROOT).take(120),
                    "role" to invite.role,
                    "status" to "ACTIVE",
                    "memberUids" to updatedUids,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                db.collection("invites").document(invite.id),
                mapOf(
                    "status" to "ACCEPTED",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun syncWorkspaceMemberAccess(workspace: Workspace): Result<Unit> {
        val path = "workspaces/${workspace.id}"
        return try {
            val uid = requireUserId()
            val wsRef = db.collection("workspaces").document(workspace.id)
            val batch = db.batch()
            val targetUids = workspace.memberUids.take(25)
            val collections = listOf("members", "products", "batches", "transactions", "alerts")
            for (col in collections) {
                val docs = wsRef.collection(col)
                    .whereArrayContains("memberUids", uid)
                    .get()
                    .await()
                for (doc in docs.documents) {
                    batch.update(doc.reference, mapOf("memberUids" to targetUids))
                }
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateMemberRole(
        workspace: Workspace,
        memberUid: String,
        newRole: UserRole
    ): Result<Unit> {
        val path = "workspaces/${workspace.id}/members/$memberUid"
        return try {
            requireUserId()
            if (memberUid == workspace.ownerId && newRole != UserRole.ADMIN) {
                throw IllegalArgumentException("Workspace owner must remain ADMIN")
            }
            val wsRef = db.collection("workspaces").document(workspace.id)
            val updatedRoles = workspace.memberRoles.toMutableMap().apply { put(memberUid, newRole.name) }
            val batch = db.batch()
            batch.update(
                wsRef,
                mapOf(
                    "memberRoles" to updatedRoles,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                wsRef.collection("members").document(memberUid),
                mapOf(
                    "role" to newRole.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun removeMember(workspace: Workspace, memberUid: String): Result<Unit> {
        val path = "workspaces/${workspace.id}/members/$memberUid"
        return try {
            val uid = requireUserId()
            if (memberUid == workspace.ownerId) {
                throw IllegalArgumentException("Cannot remove workspace owner")
            }
            val wsRef = db.collection("workspaces").document(workspace.id)
            val updatedUids = workspace.memberUids.filterNot { it == memberUid }
            val updatedRoles = workspace.memberRoles.toMutableMap().apply { remove(memberUid) }

            val batch = db.batch()
            batch.update(
                wsRef,
                mapOf(
                    "memberUids" to updatedUids,
                    "memberRoles" to updatedRoles,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.delete(wsRef.collection("members").document(memberUid))

            val collections = listOf("products", "batches", "transactions", "alerts")
            for (col in collections) {
                val docs = wsRef.collection(col)
                    .whereArrayContains("memberUids", uid)
                    .get()
                    .await()
                for (doc in docs.documents) {
                    batch.update(doc.reference, mapOf("memberUids" to updatedUids))
                }
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
