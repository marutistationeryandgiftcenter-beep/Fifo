package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.domain.FifoEngine
import com.example.model.Product
import com.example.model.StockBatch
import com.example.model.UserRole
import com.example.ui.components.StockStatusBadge
import com.example.ui.components.formatDateMillis
import com.example.ui.components.formatRupees
import com.example.ui.i18n.AppStrings
import com.example.ui.theme.MonoFontFamily

@Composable
fun AddEditProductDialog(
    initialProduct: Product?,
    strings: AppStrings,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (sku: String, name: String, category: String, unit: String, reorderLevel: Long) -> Unit
) {
    var sku by remember { mutableStateOf(initialProduct?.sku ?: "SKU-${(100..999).random()}") }
    var name by remember { mutableStateOf(initialProduct?.name ?: "") }
    var category by remember { mutableStateOf(initialProduct?.category ?: "General") }
    var unit by remember { mutableStateOf(initialProduct?.unit ?: "pcs") }
    var reorderText by remember { mutableStateOf((initialProduct?.reorderLevel ?: 10L).toString()) }

    val reorderLong = reorderText.toLongOrNull() ?: -1L
    val isValid = sku.isNotBlank() && name.isNotBlank() && category.isNotBlank() && unit.isNotBlank() && reorderLong >= 0L

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initialProduct == null) strings.addProduct else strings.editProduct) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = sku,
                    onValueChange = { sku = it.take(40) },
                    label = { Text(strings.skuLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("product_sku_input")
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(100) },
                    label = { Text(strings.productNameLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("product_name_input")
                )
                OutlinedTextField(
                    value = category,
                    onValueChange = { category = it.take(60) },
                    label = { Text(strings.categoryLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("product_category_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = unit,
                        onValueChange = { unit = it.take(20) },
                        label = { Text(strings.unitLabel) },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("product_unit_input")
                    )
                    OutlinedTextField(
                        value = reorderText,
                        onValueChange = { reorderText = it.filter { ch -> ch.isDigit() } },
                        label = { Text(strings.reorderLevelLabel) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("product_reorder_input")
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(sku, name, category, unit, reorderLong) },
                enabled = isValid && !isBusy,
                modifier = Modifier.testTag("save_product_button")
            ) {
                Text(strings.save)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.cancel) }
        }
    )
}

@Composable
fun StockInDialog(
    product: Product,
    strings: AppStrings,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (quantity: Long, purchaseRate: Double, supplier: String, batchCode: String, note: String) -> Unit
) {
    var qtyText by remember { mutableStateOf("") }
    var rateText by remember { mutableStateOf("") }
    var supplier by remember { mutableStateOf("") }
    var batchCode by remember { mutableStateOf("B-${(1000..9999).random()}") }
    var note by remember { mutableStateOf("") }

    val qty = qtyText.toLongOrNull() ?: 0L
    val rate = rateText.toDoubleOrNull() ?: -1.0
    val isValid = qty > 0L && rate >= 0.0 && batchCode.isNotBlank()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(strings.stockIn, style = MaterialTheme.typography.titleLarge)
                Text(
                    text = "${product.name} (${product.sku})",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = qtyText,
                        onValueChange = { qtyText = it.filter { ch -> ch.isDigit() } },
                        label = { Text("${strings.quantityLabel} (${product.unit})") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("stock_in_qty_input")
                    )
                    OutlinedTextField(
                        value = rateText,
                        onValueChange = { input ->
                            if (input.count { it == '.' } <= 1) {
                                rateText = input.filter { it.isDigit() || it == '.' }
                            }
                        },
                        label = { Text(strings.purchaseRateLabel) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("stock_in_rate_input")
                    )
                }
                if (isValid) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = strings.valueLabel,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = formatRupees(qty.toDouble() * rate),
                                fontFamily = MonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = batchCode,
                    onValueChange = { batchCode = it.take(40) },
                    label = { Text(strings.batchCodeLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("stock_in_batch_input")
                )
                OutlinedTextField(
                    value = supplier,
                    onValueChange = { supplier = it.take(80) },
                    label = { Text(strings.supplierLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("stock_in_supplier_input")
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it.take(200) },
                    label = { Text(strings.noteLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("stock_in_note_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(qty, rate, supplier, batchCode, note) },
                enabled = isValid && !isBusy,
                modifier = Modifier.testTag("confirm_stock_in_button")
            ) {
                Text(strings.confirmStockIn)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.cancel) }
        }
    )
}

@Composable
fun FifoStockOutDialog(
    product: Product,
    productBatches: List<StockBatch>,
    strings: AppStrings,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (quantity: Long, sellingRate: Double, note: String) -> Unit
) {
    var qtyText by remember { mutableStateOf("") }
    var sellingRateText by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }

    val requestedQty = qtyText.toLongOrNull() ?: 0L
    val sellingRate = sellingRateText.toDoubleOrNull() ?: 0.0
    val fifoPlan = remember(productBatches, requestedQty) {
        FifoEngine.planConsumption(productBatches, requestedQty)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(strings.fifoOut, style = MaterialTheme.typography.titleLarge)
                Text(
                    text = "${product.name} • ${strings.qtyLabel}: ${product.totalQuantity} ${product.unit}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = qtyText,
                        onValueChange = { qtyText = it.filter { ch -> ch.isDigit() } },
                        label = { Text("${strings.quantityLabel} (${product.unit})") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("stock_out_qty_input")
                    )
                    OutlinedTextField(
                        value = sellingRateText,
                        onValueChange = { input ->
                            if (input.count { it == '.' } <= 1) {
                                sellingRateText = input.filter { it.isDigit() || it == '.' }
                            }
                        },
                        label = { Text(strings.sellingRateLabel) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("stock_out_sell_rate_input")
                    )
                }

                if (requestedQty > 0L) {
                    Surface(
                        color = if (fifoPlan.isFulfillable) {
                            MaterialTheme.colorScheme.secondaryContainer
                        } else {
                            MaterialTheme.colorScheme.errorContainer
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = strings.fifoPreviewTitle,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                            if (!fifoPlan.isFulfillable) {
                                Text(
                                    text = "${strings.insufficientStockWarning} (${fifoPlan.availableQty} ${product.unit})",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    fontWeight = FontWeight.SemiBold
                                )
                            } else {
                                fifoPlan.steps.forEach { step ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "${step.batch.batchCode} (${step.consumedQty} × ${formatRupees(step.batch.purchaseRate)})",
                                            fontFamily = MonoFontFamily,
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                        Text(
                                            text = formatRupees(step.lineCost),
                                            fontFamily = MonoFontFamily,
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                                HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(strings.fifoEffectiveRate, style = MaterialTheme.typography.bodySmall)
                                    Text(
                                        text = formatRupees(fifoPlan.effectiveUnitRate),
                                        fontFamily = MonoFontFamily,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(strings.fifoTotalCost, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                    Text(
                                        text = formatRupees(fifoPlan.totalFifoCost),
                                        fontFamily = MonoFontFamily,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Text(
                                    text = "${strings.remainingAfterDispatch}: ${fifoPlan.remainingStockQty} ${product.unit} (${formatRupees(fifoPlan.remainingStockValue)})",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it.take(200) },
                    label = { Text(strings.noteLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("stock_out_note_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(requestedQty, sellingRate, note) },
                enabled = fifoPlan.isFulfillable && !isBusy,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.tertiary),
                modifier = Modifier.testTag("confirm_stock_out_button")
            ) {
                Text(strings.confirmFifoOut)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.cancel) }
        }
    )
}

@Composable
fun ProductFifoQueueDialog(
    product: Product,
    batches: List<StockBatch>,
    role: UserRole,
    strings: AppStrings,
    onDismiss: () -> Unit,
    onStockIn: () -> Unit,
    onStockOut: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val activeOrdered = remember(batches) { FifoEngine.sortBatchesFifo(batches) }
    val depleted = remember(batches) {
        batches.filter { it.remainingQty <= 0L || it.status == "DEPLETED" }
            .sortedByDescending { it.purchaseDateMillis }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(product.name, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                    StockStatusBadge(product = product, strings = strings)
                }
                Text(
                    text = "${product.sku} • ${product.category} • ${product.totalQuantity} ${product.unit}",
                    fontFamily = MonoFontFamily,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(strings.totalFifoValue, style = MaterialTheme.typography.labelSmall)
                            Text(
                                text = formatRupees(product.totalValue),
                                fontFamily = MonoFontFamily,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(strings.avgRateLabel, style = MaterialTheme.typography.labelSmall)
                            Text(
                                text = formatRupees(product.weightedAvgRate),
                                fontFamily = MonoFontFamily,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                Text(strings.batchQueueTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 260.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (activeOrdered.isEmpty() && depleted.isEmpty()) {
                        item {
                            Text(
                                text = strings.noTransactionsYet,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    itemsIndexed(activeOrdered, key = { _, b -> b.id }) { idx, batch ->
                        BatchQueueCard(batch = batch, isNextFifo = idx == 0, strings = strings)
                    }
                    itemsIndexed(depleted.take(5), key = { _, b -> b.id }) { _, batch ->
                        BatchQueueCard(batch = batch, isNextFifo = false, strings = strings)
                    }
                }

                if (role.canTransactStock || role.canManageProducts) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (role.canTransactStock) {
                            Button(onClick = onStockIn, modifier = Modifier.weight(1f)) {
                                Text(strings.stockIn, maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = onStockOut,
                                enabled = product.totalQuantity > 0L,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(strings.fifoOut, maxLines = 1)
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        if (role.canManageProducts) {
                            TextButton(onClick = onEdit) { Text(strings.editProduct) }
                        }
                        if (role.canDeleteProducts) {
                            TextButton(
                                onClick = onDelete,
                                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                            ) {
                                Text(strings.delete)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(strings.cancel) }
        }
    )
}

@Composable
private fun BatchQueueCard(
    batch: StockBatch,
    isNextFifo: Boolean,
    strings: AppStrings
) {
    val isActive = batch.remainingQty > 0L && batch.status == "ACTIVE"
    val progress = if (batch.initialQty > 0L) {
        (batch.remainingQty.toFloat() / batch.initialQty.toFloat()).coerceIn(0f, 1f)
    } else 0f

    Surface(
        color = if (isNextFifo) {
            MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
        },
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = batch.batchCode,
                        fontFamily = MonoFontFamily,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                    if (isNextFifo) {
                        Surface(
                            color = MaterialTheme.colorScheme.tertiary,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = strings.nextFifoBatchTag,
                                color = MaterialTheme.colorScheme.onTertiary,
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Text(
                    text = formatRupees(batch.purchaseRate) + "/u",
                    fontFamily = MonoFontFamily,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Text(
                text = "${batch.supplierName} • ${formatDateMillis(batch.purchaseDateMillis)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier.fillMaxWidth().height(5.dp),
                color = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(
                    text = "${batch.remainingQty}/${batch.initialQty} (${if (isActive) strings.activeLabel else strings.depletedLabel})",
                    fontFamily = MonoFontFamily,
                    style = MaterialTheme.typography.labelSmall
                )
                Text(
                    text = formatRupees(batch.remainingValue),
                    fontFamily = MonoFontFamily,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}
