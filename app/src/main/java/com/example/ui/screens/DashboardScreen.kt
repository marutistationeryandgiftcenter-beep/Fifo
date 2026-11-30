package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.StockAlert
import com.example.model.StockTransaction
import com.example.model.UserRole
import com.example.model.Workspace
import com.example.ui.components.CategoryValuationCard
import com.example.ui.components.InflowOutflowChartCard
import com.example.ui.components.RoleBadge
import com.example.ui.components.formatCompactRupees
import com.example.ui.components.formatRupees
import com.example.ui.components.formatTimestamp
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.stringsFor
import com.example.ui.theme.MonoFontFamily
import com.example.viewmodel.DashboardMetrics

@Composable
fun DashboardScreen(
    workspace: Workspace?,
    role: UserRole,
    language: AppLanguage,
    metrics: DashboardMetrics,
    transactions: List<StockTransaction>,
    alerts: List<StockAlert>,
    onOpenAlerts: () -> Unit,
    onOpenInventory: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = stringsFor(language)
    val activeAlerts = alerts.filter { it.status == "ACTIVE" }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 840.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = workspace?.name ?: strings.appTitle,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .background(MaterialTheme.colorScheme.primary, CircleShape)
                            )
                            Text(
                                text = strings.liveSyncBadge,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold
                            )
                            RoleBadge(role = role, language = language)
                        }
                    }
                }
            }

            if (activeAlerts.isNotEmpty()) {
                item {
                    Surface(
                        color = if (metrics.criticalAlertCount > 0) {
                            MaterialTheme.colorScheme.errorContainer
                        } else {
                            MaterialTheme.colorScheme.tertiaryContainer
                        },
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onOpenAlerts)
                            .testTag("dashboard_alert_banner")
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.WarningAmber,
                                contentDescription = strings.activeAlerts,
                                tint = if (metrics.criticalAlertCount > 0) {
                                    MaterialTheme.colorScheme.onErrorContainer
                                } else {
                                    MaterialTheme.colorScheme.onTertiaryContainer
                                }
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${activeAlerts.size} ${strings.activeAlerts}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (metrics.criticalAlertCount > 0) {
                                        MaterialTheme.colorScheme.onErrorContainer
                                    } else {
                                        MaterialTheme.colorScheme.onTertiaryContainer
                                    }
                                )
                                Text(
                                    text = activeAlerts.first().message,
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    color = if (metrics.criticalAlertCount > 0) {
                                        MaterialTheme.colorScheme.onErrorContainer
                                    } else {
                                        MaterialTheme.colorScheme.onTertiaryContainer
                                    }
                                )
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = strings.alertsTab,
                                tint = if (metrics.criticalAlertCount > 0) {
                                    MaterialTheme.colorScheme.onErrorContainer
                                } else {
                                    MaterialTheme.colorScheme.onTertiaryContainer
                                }
                            )
                        }
                    }
                }
            }

            // 2x2 KPI Bento Grid
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        KpiBentoCard(
                            title = strings.totalFifoValue,
                            value = formatCompactRupees(metrics.totalFifoValue),
                            subtitle = formatRupees(metrics.totalFifoValue),
                            icon = Icons.Default.Payments,
                            accent = MaterialTheme.colorScheme.primary,
                            onClick = onOpenInventory,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("kpi_fifo_value")
                        )
                        KpiBentoCard(
                            title = strings.totalStockUnits,
                            value = "${metrics.totalUnits}",
                            subtitle = "${metrics.totalSkus} SKUs",
                            icon = Icons.Default.Inventory2,
                            accent = MaterialTheme.colorScheme.secondary,
                            onClick = onOpenInventory,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("kpi_total_units")
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        KpiBentoCard(
                            title = strings.totalCogsValue,
                            value = formatCompactRupees(metrics.totalFifoCogs),
                            subtitle = "${strings.stockIn}: ${formatCompactRupees(metrics.totalStockInCost)}",
                            icon = Icons.Default.ArrowUpward,
                            accent = MaterialTheme.colorScheme.tertiary,
                            onClick = onOpenAlerts,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("kpi_fifo_cogs")
                        )
                        KpiBentoCard(
                            title = strings.activeAlerts,
                            value = "${metrics.activeAlertCount}",
                            subtitle = "${metrics.criticalAlertCount} ${strings.outOfStockBadge}",
                            icon = Icons.Default.NotificationsActive,
                            accent = if (metrics.activeAlertCount > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                            onClick = onOpenAlerts,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("kpi_active_alerts")
                        )
                    }
                }
            }

            item {
                CategoryValuationCard(
                    categories = metrics.categoryBreakdown,
                    strings = strings
                )
            }

            item {
                InflowOutflowChartCard(
                    transactions = transactions,
                    strings = strings
                )
            }

            item {
                Text(
                    text = strings.recentLedgerTitle,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            if (transactions.isEmpty()) {
                item {
                    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = strings.noTransactionsYet,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            } else {
                items(transactions.take(12), key = { it.id }) { tx ->
                    TransactionLedgerRow(tx = tx, strings = strings)
                }
            }
        }
    }
}

@Composable
private fun KpiBentoCard(
    title: String,
    value: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    ElevatedCard(
        modifier = modifier.clickable(onClick = onClick),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = value,
                fontFamily = MonoFontFamily,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun TransactionLedgerRow(
    tx: StockTransaction,
    strings: com.example.ui.i18n.AppStrings
) {
    val isIn = tx.type == "STOCK_IN"
    val accent = if (isIn) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary
    ElevatedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = accent.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.size(38.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isIn) Icons.Default.ArrowDownward else Icons.Default.ArrowUpward,
                            contentDescription = if (isIn) strings.stockIn else strings.fifoOut,
                            tint = accent,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${tx.productName} (${tx.sku})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${tx.performedByName} • ${formatTimestamp(tx.createdAt)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = if (isIn) "+${tx.quantity}" else "-${tx.quantity}",
                        fontFamily = MonoFontFamily,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = accent
                    )
                    Text(
                        text = formatRupees(tx.totalCost),
                        fontFamily = MonoFontFamily,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
            if (tx.batchAllocations.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        tx.batchAllocations.forEach { alloc ->
                            Text(
                                text = "Batch ${alloc.batchCode}: ${alloc.qty} × ${formatRupees(alloc.purchaseRate)} = ${formatRupees(alloc.lineCost)}",
                                fontFamily = MonoFontFamily,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}
