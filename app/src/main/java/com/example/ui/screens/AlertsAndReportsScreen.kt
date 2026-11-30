package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.FifoEngine
import com.example.model.Product
import com.example.model.StockAlert
import com.example.model.StockBatch
import com.example.model.StockTransaction
import com.example.model.UserRole
import com.example.model.Workspace
import com.example.ui.components.formatDateMillis
import com.example.ui.components.formatRupees
import com.example.ui.components.formatTimestamp
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.stringsFor
import com.example.ui.theme.MonoFontFamily
import com.example.viewmodel.DashboardMetrics

@Composable
fun AlertsAndReportsScreen(
    workspace: Workspace?,
    products: List<Product>,
    batches: List<StockBatch>,
    transactions: List<StockTransaction>,
    alerts: List<StockAlert>,
    metrics: DashboardMetrics,
    role: UserRole,
    language: AppLanguage,
    isBusy: Boolean,
    onResolveAlert: (alertId: String) -> Unit,
    onStockIn: (productId: String, qty: Long, rate: Double, supplier: String, batchCode: String, note: String, onDone: () -> Unit) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = stringsFor(language)
    val context = LocalContext.current
    var selectedTab by remember { mutableIntStateOf(0) }
    var restockProduct by remember { mutableStateOf<Product?>(null) }

    val activeAlerts = remember(alerts) { alerts.filter { it.status == "ACTIVE" } }
    val resolvedAlerts = remember(alerts) { alerts.filter { it.status != "ACTIVE" } }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .widthIn(max = 840.dp)
                .fillMaxSize()
        ) {
            SingleChoiceSegmentedButtonRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                SegmentedButton(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                    modifier = Modifier.testTag("tab_alerts")
                ) {
                    Text("${strings.alertsTab} (${activeAlerts.size})")
                }
                SegmentedButton(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                    modifier = Modifier.testTag("tab_reports")
                ) {
                    Text(strings.reportsTab)
                }
            }

            if (selectedTab == 0) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (activeAlerts.isEmpty()) {
                        item {
                            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier.padding(18.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.NotificationsNone,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(32.dp)
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Text(
                                        text = strings.noActiveAlerts,
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                }
                            }
                        }
                    } else {
                        items(activeAlerts, key = { it.id }) { alert ->
                            val targetProduct = products.firstOrNull { it.id == alert.productId }
                            AlertCardItem(
                                alert = alert,
                                canAct = role.canTransactStock,
                                strings = strings,
                                onRestock = { if (targetProduct != null) restockProduct = targetProduct },
                                onResolve = { onResolveAlert(alert.id) }
                            )
                        }
                    }

                    if (resolvedAlerts.isNotEmpty()) {
                        item {
                            Text(
                                text = "${strings.resolveAlert} (${resolvedAlerts.size})",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 8.dp)
                            )
                        }
                        items(resolvedAlerts.take(10), key = { it.id }) { alert ->
                            AlertCardItem(
                                alert = alert,
                                canAct = false,
                                strings = strings,
                                onRestock = {},
                                onResolve = {}
                            )
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = strings.valuationReportTitle,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.weight(1f)
                                    )
                                    FilledTonalButton(
                                        onClick = {
                                            val reportText = buildCsvReport(
                                                workspaceName = workspace?.name ?: "StockFlow FIFO",
                                                products = products,
                                                batches = batches,
                                                metrics = metrics
                                            )
                                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                                type = "text/plain"
                                                putExtra(Intent.EXTRA_SUBJECT, "${workspace?.name ?: "StockFlow"} FIFO Report")
                                                putExtra(Intent.EXTRA_TEXT, reportText)
                                            }
                                            context.startActivity(Intent.createChooser(sendIntent, strings.shareReport))
                                        },
                                        modifier = Modifier.testTag("share_report_button")
                                    ) {
                                        Icon(Icons.Default.Share, contentDescription = strings.shareReport, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(strings.shareReport)
                                    }
                                }
                                HorizontalDivider()
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column {
                                        Text(strings.totalFifoValue, style = MaterialTheme.typography.labelSmall)
                                        Text(
                                            text = formatRupees(metrics.totalFifoValue),
                                            fontFamily = MonoFontFamily,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(strings.totalCogsValue, style = MaterialTheme.typography.labelSmall)
                                        Text(
                                            text = formatRupees(metrics.totalFifoCogs),
                                            fontFamily = MonoFontFamily,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.tertiary
                                        )
                                    }
                                }
                            }
                        }
                    }

                    items(products, key = { "rep_${it.id}" }) { prod ->
                        val activeQueue = remember(batches, prod.id) {
                            FifoEngine.sortBatchesFifo(batches.filter { it.productId == prod.id })
                        }
                        val nextBatch = activeQueue.firstOrNull()
                        ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(prod.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                        Text(
                                            text = "${prod.sku} • ${prod.category}",
                                            fontFamily = MonoFontFamily,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Text(
                                        text = formatRupees(prod.totalValue),
                                        fontFamily = MonoFontFamily,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "${strings.qtyLabel}: ${prod.totalQuantity} ${prod.unit}",
                                        fontFamily = MonoFontFamily,
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                    Text(
                                        text = "${strings.avgRateLabel}: ${formatRupees(prod.weightedAvgRate)}",
                                        fontFamily = MonoFontFamily,
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                                if (nextBatch != null) {
                                    Text(
                                        text = "${strings.nextFifoBatchTag}: ${nextBatch.batchCode} (${formatDateMillis(nextBatch.purchaseDateMillis)}) @ ${formatRupees(nextBatch.purchaseRate)}",
                                        fontFamily = MonoFontFamily,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.tertiary
                                    )
                                }
                            }
                        }
                    }

                    if (transactions.isNotEmpty()) {
                        item {
                            Text(
                                text = strings.recentLedgerTitle,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(top = 6.dp)
                            )
                        }
                        items(transactions.take(15), key = { "rep_tx_${it.id}" }) { tx ->
                            TransactionLedgerRow(tx = tx, strings = strings)
                        }
                    }
                }
            }
        }
    }

    restockProduct?.let { prod ->
        StockInDialog(
            product = prod,
            strings = strings,
            isBusy = isBusy,
            onDismiss = { restockProduct = null },
            onConfirm = { qty, rate, supplier, batchCode, note ->
                onStockIn(prod.id, qty, rate, supplier, batchCode, note) { restockProduct = null }
            }
        )
    }
}

@Composable
private fun AlertCardItem(
    alert: StockAlert,
    canAct: Boolean,
    strings: com.example.ui.i18n.AppStrings,
    onRestock: () -> Unit,
    onResolve: () -> Unit
) {
    val isActive = alert.status == "ACTIVE"
    val (bg, fg, icon) = when {
        !isActive -> Triple(
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
            MaterialTheme.colorScheme.onSurfaceVariant,
            Icons.Default.CheckCircle
        )
        alert.severity == "CRITICAL" -> Triple(
            MaterialTheme.colorScheme.errorContainer,
            MaterialTheme.colorScheme.onErrorContainer,
            Icons.Default.ErrorOutline
        )
        alert.alertType == "RATE_SPIKE" -> Triple(
            MaterialTheme.colorScheme.secondaryContainer,
            MaterialTheme.colorScheme.onSecondaryContainer,
            Icons.Default.TrendingUp
        )
        else -> Triple(
            MaterialTheme.colorScheme.tertiaryContainer,
            MaterialTheme.colorScheme.onTertiaryContainer,
            Icons.Default.WarningAmber
        )
    }

    Surface(
        color = bg,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${alert.productName} (${alert.sku})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = fg,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = alert.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = fg
                    )
                }
                Text(
                    text = formatTimestamp(alert.updatedAt ?: alert.createdAt),
                    style = MaterialTheme.typography.labelSmall,
                    color = fg.copy(alpha = 0.8f)
                )
            }

            if (isActive && canAct) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (alert.alertType != "RATE_SPIKE") {
                        Button(onClick = onRestock, shape = RoundedCornerShape(10.dp)) {
                            Text(strings.restockNow)
                        }
                    }
                    OutlinedButton(onClick = onResolve, shape = RoundedCornerShape(10.dp)) {
                        Text(strings.resolveAlert)
                    }
                }
            }
        }
    }
}

private fun buildCsvReport(
    workspaceName: String,
    products: List<Product>,
    batches: List<StockBatch>,
    metrics: DashboardMetrics
): String {
    val sb = StringBuilder()
    sb.appendLine("StockFlow FIFO Valuation Report - $workspaceName")
    sb.appendLine("Total Inventory Value: ${formatRupees(metrics.totalFifoValue)}")
    sb.appendLine("Total Units: ${metrics.totalUnits} | Active SKUs: ${metrics.totalSkus}")
    sb.appendLine("Total FIFO Issued COGS: ${formatRupees(metrics.totalFifoCogs)}")
    sb.appendLine()
    sb.appendLine("SKU,Name,Category,Qty,Unit,WeightedAvgRate,TotalFIFOValue,NextFIFOBatch,NextFIFORate")
    for (p in products) {
        val nextBatch = FifoEngine.sortBatchesFifo(batches.filter { it.productId == p.id }).firstOrNull()
        sb.appendLine(
            "\"${p.sku}\",\"${p.name}\",\"${p.category}\",${p.totalQuantity},\"${p.unit}\",${"%.2f".format(p.weightedAvgRate)},${"%.2f".format(p.totalValue)},\"${nextBatch?.batchCode ?: "-"}\",${"%.2f".format(nextBatch?.purchaseRate ?: 0.0)}"
        )
    }
    return sb.toString()
}
