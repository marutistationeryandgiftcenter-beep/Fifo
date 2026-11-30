package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.FifoEngine
import com.example.model.Product
import com.example.model.StockBatch
import com.example.model.UserRole
import com.example.ui.components.StockStatusBadge
import com.example.ui.components.formatRupees
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.AppStrings
import com.example.ui.i18n.stringsFor
import com.example.ui.theme.MonoFontFamily

private enum class StockFilter { ALL, LOW_OR_OUT, HEALTHY }

@Composable
fun InventoryScreen(
    products: List<Product>,
    batches: List<StockBatch>,
    role: UserRole,
    language: AppLanguage,
    isBusy: Boolean,
    onCreateProduct: (sku: String, name: String, category: String, unit: String, reorderLevel: Long, onDone: () -> Unit) -> Unit,
    onUpdateProduct: (productId: String, sku: String, name: String, category: String, unit: String, reorderLevel: Long, onDone: () -> Unit) -> Unit,
    onDeleteProduct: (productId: String, onDone: () -> Unit) -> Unit,
    onStockIn: (productId: String, qty: Long, rate: Double, supplier: String, batchCode: String, note: String, onDone: () -> Unit) -> Unit,
    onFifoStockOut: (productId: String, qty: Long, sellingRate: Double, note: String, onDone: () -> Unit) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = stringsFor(language)
    var searchQuery by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf(StockFilter.ALL) }
    var selectedCategory by remember { mutableStateOf<String?>(null) }

    var showAddProduct by remember { mutableStateOf(false) }
    var editingProduct by remember { mutableStateOf<Product?>(null) }
    var detailProduct by remember { mutableStateOf<Product?>(null) }
    var stockInProduct by remember { mutableStateOf<Product?>(null) }
    var stockOutProduct by remember { mutableStateOf<Product?>(null) }

    val categories = remember(products) {
        products.map { it.category.ifBlank { "General" } }.distinct().sorted()
    }

    val filteredProducts = remember(products, searchQuery, selectedFilter, selectedCategory) {
        products.filter { prod ->
            val matchesSearch = searchQuery.isBlank() ||
                prod.name.contains(searchQuery, ignoreCase = true) ||
                prod.sku.contains(searchQuery, ignoreCase = true) ||
                prod.category.contains(searchQuery, ignoreCase = true)
            val matchesCategory = selectedCategory == null || prod.category == selectedCategory
            val matchesStatus = when (selectedFilter) {
                StockFilter.ALL -> true
                StockFilter.LOW_OR_OUT -> prod.isOutOfStock || prod.isLowStock
                StockFilter.HEALTHY -> !prod.isOutOfStock && !prod.isLowStock
            }
            matchesSearch && matchesCategory && matchesStatus
        }
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .widthIn(max = 840.dp)
                .fillMaxSize()
        ) {
            if (!role.canTransactStock) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = strings.readOnlyNotice,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text(strings.searchProductsHint) },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth().testTag("inventory_search_input")
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = selectedFilter == StockFilter.ALL,
                        onClick = { selectedFilter = StockFilter.ALL },
                        label = { Text(strings.filterAll) }
                    )
                    FilterChip(
                        selected = selectedFilter == StockFilter.LOW_OR_OUT,
                        onClick = { selectedFilter = StockFilter.LOW_OR_OUT },
                        label = { Text(strings.filterLowOut) }
                    )
                    FilterChip(
                        selected = selectedFilter == StockFilter.HEALTHY,
                        onClick = { selectedFilter = StockFilter.HEALTHY },
                        label = { Text(strings.filterHealthy) }
                    )
                    categories.forEach { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = if (selectedCategory == cat) null else cat },
                            label = { Text(cat) }
                        )
                    }
                }
            }

            if (filteredProducts.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Default.Inventory2,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(56.dp)
                        )
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = strings.emptyInventoryTitle,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = strings.emptyInventoryDesc,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 92.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(filteredProducts, key = { it.id }) { prod ->
                        val prodBatches = remember(batches, prod.id) {
                            FifoEngine.sortBatchesFifo(batches.filter { it.productId == prod.id })
                        }
                        ProductInventoryCard(
                            product = prod,
                            oldestActiveBatch = prodBatches.firstOrNull(),
                            activeBatchCount = prodBatches.size,
                            role = role,
                            strings = strings,
                            onCardClick = { detailProduct = prod },
                            onStockInClick = { stockInProduct = prod },
                            onStockOutClick = { stockOutProduct = prod }
                        )
                    }
                }
            }
        }

        if (role.canManageProducts) {
            FloatingActionButton(
                onClick = { showAddProduct = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(20.dp)
                    .testTag("add_product_fab")
            ) {
                Icon(Icons.Default.Add, contentDescription = strings.addProduct)
            }
        }
    }

    if (showAddProduct) {
        AddEditProductDialog(
            initialProduct = null,
            strings = strings,
            isBusy = isBusy,
            onDismiss = { showAddProduct = false },
            onSave = { sku, name, category, unit, reorder ->
                onCreateProduct(sku, name, category, unit, reorder) { showAddProduct = false }
            }
        )
    }

    editingProduct?.let { target ->
        AddEditProductDialog(
            initialProduct = target,
            strings = strings,
            isBusy = isBusy,
            onDismiss = { editingProduct = null },
            onSave = { sku, name, category, unit, reorder ->
                onUpdateProduct(target.id, sku, name, category, unit, reorder) { editingProduct = null }
            }
        )
    }

    detailProduct?.let { target ->
        val latestProd = products.firstOrNull { it.id == target.id } ?: target
        val prodBatches = batches.filter { it.productId == target.id }
        ProductFifoQueueDialog(
            product = latestProd,
            batches = prodBatches,
            role = role,
            strings = strings,
            onDismiss = { detailProduct = null },
            onStockIn = {
                detailProduct = null
                stockInProduct = latestProd
            },
            onStockOut = {
                detailProduct = null
                stockOutProduct = latestProd
            },
            onEdit = {
                detailProduct = null
                editingProduct = latestProd
            },
            onDelete = {
                onDeleteProduct(latestProd.id) { detailProduct = null }
            }
        )
    }

    stockInProduct?.let { target ->
        StockInDialog(
            product = target,
            strings = strings,
            isBusy = isBusy,
            onDismiss = { stockInProduct = null },
            onConfirm = { qty, rate, supplier, batchCode, note ->
                onStockIn(target.id, qty, rate, supplier, batchCode, note) { stockInProduct = null }
            }
        )
    }

    stockOutProduct?.let { target ->
        val prodBatches = batches.filter { it.productId == target.id }
        FifoStockOutDialog(
            product = target,
            productBatches = prodBatches,
            strings = strings,
            isBusy = isBusy,
            onDismiss = { stockOutProduct = null },
            onConfirm = { qty, sellRate, note ->
                onFifoStockOut(target.id, qty, sellRate, note) { stockOutProduct = null }
            }
        )
    }
}

@Composable
private fun ProductInventoryCard(
    product: Product,
    oldestActiveBatch: StockBatch?,
    activeBatchCount: Int,
    role: UserRole,
    strings: AppStrings,
    onCardClick: () -> Unit,
    onStockInClick: () -> Unit,
    onStockOutClick: () -> Unit
) {
    ElevatedCard(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onCardClick)
            .testTag("product_card_${product.sku}"),
        shape = MaterialTheme.shapes.medium
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = product.sku,
                                fontFamily = MonoFontFamily,
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                        Text(
                            text = product.category,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = product.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                StockStatusBadge(product = product, strings = strings)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                MetricCol(
                    label = strings.qtyLabel,
                    value = "${product.totalQuantity} ${product.unit}"
                )
                MetricCol(
                    label = strings.avgRateLabel,
                    value = formatRupees(product.weightedAvgRate)
                )
                MetricCol(
                    label = strings.valueLabel,
                    value = formatRupees(product.totalValue),
                    alignEnd = true
                )
            }

            if (oldestActiveBatch != null) {
                Surface(
                    color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.45f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "${strings.nextFifoBatchTag}: ${oldestActiveBatch.batchCode} • ${oldestActiveBatch.remainingQty} ${product.unit} @ ${formatRupees(oldestActiveBatch.purchaseRate)} ($activeBatchCount ${strings.activeBatches})",
                        fontFamily = MonoFontFamily,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            if (role.canTransactStock) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onStockInClick,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.weight(1f).testTag("stock_in_btn_${product.sku}")
                    ) {
                        Icon(Icons.Default.ArrowDownward, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(strings.stockIn, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    OutlinedButton(
                        onClick = onStockOutClick,
                        enabled = product.totalQuantity > 0L,
                        shape = MaterialTheme.shapes.small,
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.tertiary
                        ),
                        modifier = Modifier.weight(1f).testTag("stock_out_btn_${product.sku}")
                    ) {
                        Icon(Icons.Default.ArrowUpward, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(strings.fifoOut, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricCol(label: String, value: String, alignEnd: Boolean = false) {
    Column(horizontalAlignment = if (alignEnd) Alignment.End else Alignment.Start) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            fontFamily = MonoFontFamily,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold
        )
    }
}
