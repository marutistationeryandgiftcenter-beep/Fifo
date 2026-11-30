package com.example

import com.example.domain.FifoEngine
import com.example.model.StockBatch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FifoEngineTest {

    @Test
    fun `planConsumption consumes oldest batches first by purchaseDateMillis and applies purchase rates`() {
        val batchNewest = StockBatch(
            id = "b2",
            batchCode = "B-02",
            purchaseRate = 62.0,
            initialQty = 80L,
            remainingQty = 80L,
            purchaseDateMillis = 2000L,
            status = "ACTIVE"
        )
        val batchOldest = StockBatch(
            id = "b1",
            batchCode = "B-01",
            purchaseRate = 50.0,
            initialQty = 100L,
            remainingQty = 100L,
            purchaseDateMillis = 1000L,
            status = "ACTIVE"
        )

        // Intentionally pass out-of-order batches
        val plan = FifoEngine.planConsumption(listOf(batchNewest, batchOldest), 130L)

        assertTrue(plan.isFulfillable)
        assertEquals(130L, plan.fulfilledQty)
        assertEquals(0L, plan.shortfallQty)
        assertEquals(2, plan.steps.size)

        // Step 1: consumes all 100 from B-01 @ 50.0 = 5000.0 -> DEPLETED
        assertEquals("B-01", plan.steps[0].batch.batchCode)
        assertEquals(100L, plan.steps[0].consumedQty)
        assertEquals(0L, plan.steps[0].newRemainingQty)
        assertEquals("DEPLETED", plan.steps[0].newStatus)
        assertEquals(5000.0, plan.steps[0].lineCost, 0.001)

        // Step 2: consumes 30 from B-02 @ 62.0 = 1860.0 -> 50 remaining, ACTIVE
        assertEquals("B-02", plan.steps[1].batch.batchCode)
        assertEquals(30L, plan.steps[1].consumedQty)
        assertEquals(50L, plan.steps[1].newRemainingQty)
        assertEquals("ACTIVE", plan.steps[1].newStatus)
        assertEquals(1860.0, plan.steps[1].lineCost, 0.001)

        // Totals: 6860.0 COGS, effective rate 6860/130 = 52.7692, remaining 50 * 62 = 3100.0
        assertEquals(6860.0, plan.totalFifoCost, 0.001)
        assertEquals(6860.0 / 130.0, plan.effectiveUnitRate, 0.001)
        assertEquals(50L, plan.remainingStockQty)
        assertEquals(3100.0, plan.remainingStockValue, 0.001)
    }

    @Test
    fun `planConsumption rejects shortfall when requested exceeds available`() {
        val batch = StockBatch(
            id = "b1",
            batchCode = "B-01",
            purchaseRate = 40.0,
            initialQty = 20L,
            remainingQty = 20L,
            purchaseDateMillis = 1000L,
            status = "ACTIVE"
        )
        val plan = FifoEngine.planConsumption(listOf(batch), 25L)

        assertFalse(plan.isFulfillable)
        assertEquals(5L, plan.shortfallQty)
        assertEquals(20L, plan.availableQty)
    }

    @Test
    fun `isPurchaseRateSpike detects 15 percent or higher jump`() {
        assertTrue(FifoEngine.isPurchaseRateSpike(100.0, 115.0))
        assertFalse(FifoEngine.isPurchaseRateSpike(100.0, 110.0))
        assertFalse(FifoEngine.isPurchaseRateSpike(0.0, 100.0))
    }
}
