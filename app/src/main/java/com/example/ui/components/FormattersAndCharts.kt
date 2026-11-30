package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.Product
import com.example.model.StockTransaction
import com.example.model.UserRole
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.AppStrings
import com.example.ui.theme.MonoFontFamily
import com.google.firebase.Timestamp
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val indianLocale = Locale("en", "IN")

fun formatRupees(amount: Double): String {
    val nf = NumberFormat.getNumberInstance(indianLocale).apply {
        minimumFractionDigits = 2
        maximumFractionDigits = 2
    }
    return "₹${nf.format(amount)}"
}

fun formatCompactRupees(amount: Double): String {
    return when {
        amount >= 10_000_000.0 -> "₹${"%.2f".format(amount / 10_000_000.0)}Cr"
        amount >= 100_000.0 -> "₹${"%.2f".format(amount / 100_000.0)}L"
        amount >= 1_000.0 -> "₹${"%.1f".format(amount / 1_000.0)}K"
        else -> formatRupees(amount)
    }
}

fun formatDateMillis(millis: Long): String {
    if (millis <= 0L) return "-"
    return SimpleDateFormat("dd MMM yy", Locale.getDefault()).format(Date(millis))
}

fun formatTimestamp(ts: Timestamp?): String {
    val date = ts?.toDate() ?: return "Just now"
    return SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()).format(date)
}

@Composable
fun RoleBadge(
    role: UserRole,
    language: AppLanguage,
    modifier: Modifier = Modifier
) {
    val (bg, fg) = when (role) {
        UserRole.ADMIN -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
        UserRole.MANAGER -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
        UserRole.OPERATOR -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
        UserRole.VIEWER -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
    }
    Surface(
        color = bg,
        shape = RoundedCornerShape(8.dp),
        modifier = modifier
    ) {
        Text(
            text = if (language == AppLanguage.HI) role.labelHi else role.labelEn,
            color = fg,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun StockStatusBadge(
    product: Product,
    strings: AppStrings,
    modifier: Modifier = Modifier
) {
    val (label, bg, fg) = when {
        product.isOutOfStock -> Triple(
            strings.outOfStockBadge,
            MaterialTheme.colorScheme.errorContainer,
            MaterialTheme.colorScheme.onErrorContainer
        )
        product.isLowStock -> Triple(
            strings.lowStockBadge,
            MaterialTheme.colorScheme.tertiaryContainer,
            MaterialTheme.colorScheme.onTertiaryContainer
        )
        else -> Triple(
            strings.inStockBadge,
            MaterialTheme.colorScheme.primaryContainer,
            MaterialTheme.colorScheme.onPrimaryContainer
        )
    }
    Surface(
        color = bg,
        shape = RoundedCornerShape(8.dp),
        modifier = modifier
    ) {
        Text(
            text = label,
            color = fg,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun CategoryValuationCard(
    categories: List<com.example.viewmodel.CategoryValuation>,
    strings: AppStrings,
    modifier: Modifier = Modifier
) {
    val chartColors = listOf(
        MaterialTheme.colorScheme.primary,
        MaterialTheme.colorScheme.secondary,
        MaterialTheme.colorScheme.tertiary,
        Color(0xFF0284C7),
        Color(0xFF7C3AED)
    )
    ElevatedCard(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = strings.categoryValuationTitle,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(12.dp))
            val total = categories.sumOf { it.totalValue }.coerceAtLeast(1.0)
            if (categories.isEmpty() || categories.sumOf { it.totalValue } <= 0.0) {
                Text(
                    text = strings.noTransactionsYet,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                // Stacked proportional bar
                val topCategories = categories.take(5)
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(18.dp)
                        .clip(RoundedCornerShape(9.dp))
                ) {
                    var startX = 0f
                    topCategories.forEachIndexed { idx, item ->
                        val fraction = (item.totalValue / total).toFloat().coerceIn(0f, 1f)
                        val segWidth = size.width * fraction
                        if (segWidth > 0f) {
                            drawRect(
                                color = chartColors[idx % chartColors.size],
                                topLeft = Offset(startX, 0f),
                                size = Size(segWidth, size.height)
                            )
                            startX += segWidth
                        }
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))
                topCategories.forEachIndexed { idx, cat ->
                    val pct = ((cat.totalValue / total) * 100).toInt()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .background(chartColors[idx % chartColors.size], CircleShape)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = cat.category,
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "${cat.totalQty} ${strings.qtyLabel}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "${formatCompactRupees(cat.totalValue)} ($pct%)",
                            fontFamily = MonoFontFamily,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun InflowOutflowChartCard(
    transactions: List<StockTransaction>,
    strings: AppStrings,
    modifier: Modifier = Modifier
) {
    val primaryColor = MaterialTheme.colorScheme.primary
    val amberColor = MaterialTheme.colorScheme.tertiary
    val gridColor = MaterialTheme.colorScheme.outlineVariant

    ElevatedCard(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = strings.inflowVsOutflowTitle,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                LegendChip(color = primaryColor, label = strings.stockIn)
                LegendChip(color = amberColor, label = strings.fifoOut)
            }
            Spacer(modifier = Modifier.height(12.dp))

            val recent = transactions.take(8).reversed()
            if (recent.isEmpty()) {
                Text(
                    text = strings.noTransactionsYet,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                val maxCost = recent.maxOf { it.totalCost }.coerceAtLeast(1.0)
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp)
                ) {
                    val baselineY = size.height - 8.dp.toPx()
                    val chartHeight = baselineY - 8.dp.toPx()
                    drawLine(
                        color = gridColor,
                        start = Offset(0f, baselineY),
                        end = Offset(size.width, baselineY),
                        strokeWidth = 2f
                    )
                    val slotWidth = size.width / recent.size.coerceAtLeast(1)
                    val barWidth = (slotWidth * 0.54f).coerceIn(10f, 36.dp.toPx())
                    recent.forEachIndexed { idx, tx ->
                        val ratio = (tx.totalCost / maxCost).toFloat().coerceIn(0.06f, 1f)
                        val barH = chartHeight * ratio
                        val x = idx * slotWidth + (slotWidth - barWidth) / 2f
                        val y = baselineY - barH
                        drawRoundRect(
                            color = if (tx.type == "STOCK_IN") primaryColor else amberColor,
                            topLeft = Offset(x, y),
                            size = Size(barWidth, barH),
                            cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LegendChip(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .background(color, CircleShape)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
