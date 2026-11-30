package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class UserRole(
    val labelEn: String,
    val labelHi: String,
    val canManageProducts: Boolean,
    val canDeleteProducts: Boolean,
    val canTransactStock: Boolean,
    val canManageAccess: Boolean
) {
    ADMIN(
        labelEn = "Admin",
        labelHi = "एडमिन (Admin)",
        canManageProducts = true,
        canDeleteProducts = true,
        canTransactStock = true,
        canManageAccess = true
    ),
    MANAGER(
        labelEn = "Manager",
        labelHi = "मैनेजर (Manager)",
        canManageProducts = true,
        canDeleteProducts = false,
        canTransactStock = true,
        canManageAccess = false
    ),
    OPERATOR(
        labelEn = "Operator",
        labelHi = "स्टाफ / ऑपरेटर",
        canManageProducts = false,
        canDeleteProducts = false,
        canTransactStock = true,
        canManageAccess = false
    ),
    VIEWER(
        labelEn = "Viewer",
        labelHi = "व्यूअर (केवल देखें)",
        canManageProducts = false,
        canDeleteProducts = false,
        canTransactStock = false,
        canManageAccess = false
    );

    companion object {
        fun safeFrom(raw: String?): UserRole =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: VIEWER
    }
}

@Keep
@IgnoreExtraProperties
data class Workspace(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val name: String = "",
    val memberUids: List<String> = emptyList(),
    val memberRoles: Map<String, String> = emptyMap(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun roleFor(uid: String): UserRole = UserRole.safeFrom(memberRoles[uid])
}

@Keep
@IgnoreExtraProperties
data class WorkspaceInvite(
    @DocumentId val id: String = "",
    val workspaceId: String = "",
    val workspaceName: String = "",
    val invitedEmail: String = "",
    val role: String = UserRole.OPERATOR.name,
    val status: String = "PENDING",
    val invitedByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class WorkspaceMember(
    @DocumentId val id: String = "",
    val uid: String = "",
    val workspaceId: String = "",
    val displayName: String = "",
    val email: String = "",
    val role: String = UserRole.OPERATOR.name,
    val status: String = "ACTIVE",
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Product(
    @DocumentId val id: String = "",
    val workspaceId: String = "",
    val sku: String = "",
    val name: String = "",
    val category: String = "",
    val unit: String = "pcs",
    val reorderLevel: Long = 10L,
    val totalQuantity: Long = 0L,
    val totalValue: Double = 0.0,
    val latestPurchaseRate: Double = 0.0,
    val createdBy: String = "",
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val weightedAvgRate: Double
        get() = if (totalQuantity > 0L) totalValue / totalQuantity.toDouble() else 0.0

    val isOutOfStock: Boolean
        get() = totalQuantity <= 0L

    val isLowStock: Boolean
        get() = totalQuantity > 0L && totalQuantity <= reorderLevel
}

@Keep
@IgnoreExtraProperties
data class StockBatch(
    @DocumentId val id: String = "",
    val workspaceId: String = "",
    val productId: String = "",
    val productName: String = "",
    val sku: String = "",
    val batchCode: String = "",
    val supplierName: String = "",
    val purchaseRate: Double = 0.0,
    val initialQty: Long = 0L,
    val remainingQty: Long = 0L,
    val purchaseDateMillis: Long = 0L,
    val status: String = "ACTIVE",
    val createdBy: String = "",
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val remainingValue: Double
        get() = remainingQty.toDouble() * purchaseRate
}

@Keep
@IgnoreExtraProperties
data class BatchAllocation(
    val batchId: String = "",
    val batchCode: String = "",
    val qty: Long = 0L,
    val purchaseRate: Double = 0.0,
    val lineCost: Double = 0.0
) {
    fun toFirestoreMap(): Map<String, Any> = mapOf(
        "batchId" to batchId,
        "batchCode" to batchCode,
        "qty" to qty,
        "purchaseRate" to purchaseRate,
        "lineCost" to lineCost
    )
}

@Keep
@IgnoreExtraProperties
data class StockTransaction(
    @DocumentId val id: String = "",
    val workspaceId: String = "",
    val productId: String = "",
    val productName: String = "",
    val sku: String = "",
    val type: String = "STOCK_IN",
    val quantity: Long = 0L,
    val effectiveUnitRate: Double = 0.0,
    val totalCost: Double = 0.0,
    val sellingUnitRate: Double = 0.0,
    val referenceNote: String = "",
    val performedByUid: String = "",
    val performedByName: String = "",
    val batchAllocations: List<BatchAllocation> = emptyList(),
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StockAlert(
    @DocumentId val id: String = "",
    val workspaceId: String = "",
    val productId: String = "",
    val productName: String = "",
    val sku: String = "",
    val alertType: String = "LOW_STOCK",
    val severity: String = "WARNING",
    val message: String = "",
    val currentQty: Long = 0L,
    val reorderLevel: Long = 0L,
    val status: String = "ACTIVE",
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)
