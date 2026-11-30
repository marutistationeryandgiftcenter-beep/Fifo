package com.example.domain

import com.example.model.BatchAllocation
import com.example.model.StockBatch
import kotlin.math.min

data class FifoBatchStep(
    val batch: StockBatch,
    val consumedQty: Long,
    val newRemainingQty: Long,
    val newStatus: String,
    val lineCost: Double
) {
    fun toAllocation(): BatchAllocation = BatchAllocation(
        batchId = batch.id,
        batchCode = batch.batchCode,
        qty = consumedQty,
        purchaseRate = batch.purchaseRate,
        lineCost = lineCost
    )
}

data class FifoConsumptionPlan(
    val requestedQty: Long,
    val availableQty: Long,
    val fulfilledQty: Long,
    val shortfallQty: Long,
    val steps: List<FifoBatchStep>,
    val totalFifoCost: Double,
    val effectiveUnitRate: Double,
    val remainingStockQty: Long,
    val remainingStockValue: Double
) {
    val isFulfillable: Boolean get() = requestedQty > 0L && shortfallQty == 0L
}

object FifoEngine {

    /**
     * Sorts batches strictly chronologically (First-In, First-Out):
     * 1. purchaseDateMillis ascending
     * 2. server createdAt seconds/nanos ascending
     * 3. batchCode ascending
     */
    fun sortBatchesFifo(batches: List<StockBatch>): List<StockBatch> =
        batches
            .filter { it.remainingQty > 0L && it.status == "ACTIVE" }
            .sortedWith(
                compareBy<StockBatch>(
                    { it.purchaseDateMillis },
                    { it.createdAt?.seconds ?: Long.MAX_VALUE },
                    { it.createdAt?.nanoseconds ?: Int.MAX_VALUE },
                    { it.batchCode }
                )
            )

    /**
     * Computes exact FIFO consumption across oldest active purchase batches,
     * applying each batch's purchaseRate to the consumed quantity.
     */
    fun planConsumption(
        batches: List<StockBatch>,
        requestedQty: Long
    ): FifoConsumptionPlan {
        val activeOrdered = sortBatchesFifo(batches)
        val availableQty = activeOrdered.sumOf { it.remainingQty }
        val totalExistingValue = activeOrdered.sumOf { it.remainingQty.toDouble() * it.purchaseRate }

        if (requestedQty <= 0L) {
            return FifoConsumptionPlan(
                requestedQty = requestedQty,
                availableQty = availableQty,
                fulfilledQty = 0L,
                shortfallQty = 0L,
                steps = emptyList(),
                totalFifoCost = 0.0,
                effectiveUnitRate = 0.0,
                remainingStockQty = availableQty,
                remainingStockValue = totalExistingValue
            )
        }

        var remainingToIssue = requestedQty
        val steps = mutableListOf<FifoBatchStep>()
        var totalCost = 0.0

        for (batch in activeOrdered) {
            if (remainingToIssue <= 0L) break
            val takeQty = min(batch.remainingQty, remainingToIssue)
            if (takeQty > 0L) {
                val lineCost = takeQty.toDouble() * batch.purchaseRate
                val newRem = batch.remainingQty - takeQty
                steps.add(
                    FifoBatchStep(
                        batch = batch,
                        consumedQty = takeQty,
                        newRemainingQty = newRem,
                        newStatus = if (newRem == 0L) "DEPLETED" else "ACTIVE",
                        lineCost = lineCost
                    )
                )
                totalCost += lineCost
                remainingToIssue -= takeQty
            }
        }

        val fulfilledQty = requestedQty - remainingToIssue
        val effectiveRate = if (fulfilledQty > 0L) totalCost / fulfilledQty.toDouble() else 0.0
        val newStockQty = (availableQty - fulfilledQty).coerceAtLeast(0L)
        val newStockValue = (totalExistingValue - totalCost).coerceAtLeast(0.0)

        return FifoConsumptionPlan(
            requestedQty = requestedQty,
            availableQty = availableQty,
            fulfilledQty = fulfilledQty,
            shortfallQty = remainingToIssue,
            steps = steps,
            totalFifoCost = totalCost,
            effectiveUnitRate = effectiveRate,
            remainingStockQty = newStockQty,
            remainingStockValue = newStockValue
        )
    }

    /**
     * Detects significant purchase rate increase (>= 15%) compared to latest prior rate.
     */
    fun isPurchaseRateSpike(previousRate: Double, newRate: Double): Boolean {
        if (previousRate <= 0.0 || newRate <= 0.0) return false
        return ((newRate - previousRate) / previousRate) >= 0.15
    }
}
