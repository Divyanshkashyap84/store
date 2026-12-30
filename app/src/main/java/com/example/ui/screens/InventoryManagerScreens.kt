package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import com.example.data.model.CatalogProduct
import com.example.data.model.InventoryMovement
import com.example.data.model.MovementType
import com.example.data.model.PermissionKey
import com.example.data.model.Phase1Workspace
import com.example.data.model.Phase2CatalogState
import com.example.data.model.PublicationStatus
import com.example.data.model.StockBadgeStatus
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusInfo
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning
import com.example.util.CatalogPolicyValidator

enum class InventoryScreenMode(val title: String) {
    OVERVIEW("Stock Overview"),
    LOW_STOCK("Low Stock Alerts"),
    OUT_OF_STOCK("Out-of-Stock Items")
}

@Composable
fun StockOverviewScreen(
    mode: InventoryScreenMode,
    workspace: Phase1Workspace,
    catalogState: Phase2CatalogState,
    isMutating: Boolean,
    onAdjustStock: (productId: String, MovementType, Double, String, () -> Unit) -> Unit,
    modifier: Modifier = Modifier
) {
    val canAdjust = workspace.effectivePermissions.contains(PermissionKey.CATALOG_INVENTORY_ADJUST)
    var adjustTarget by remember { mutableStateOf<CatalogProduct?>(null) }

    val list = remember(catalogState.products, mode) {
        val active = catalogState.products.filter { it.publicationStatusEnum != PublicationStatus.ARCHIVED }
        when (mode) {
            InventoryScreenMode.OVERVIEW -> active
            InventoryScreenMode.LOW_STOCK -> active.filter {
                CatalogPolicyValidator.computeStockBadge(it) == StockBadgeStatus.LOW_STOCK
            }
            InventoryScreenMode.OUT_OF_STOCK -> active.filter {
                CatalogPolicyValidator.computeStockBadge(it) == StockBadgeStatus.OUT_OF_STOCK
            }
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize().testTag("stock_overview_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(key = "inv_header") {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(mode.title, style = MaterialTheme.typography.headlineSmall)
                Text(
                    text = "${list.size} item(s) shown • Negative stock prevented unless Backorders are explicitly allowed.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        items(list, key = { it.id }) { prod ->
            val badge = CatalogPolicyValidator.computeStockBadge(prod)
            val color = when (badge) {
                StockBadgeStatus.IN_STOCK -> StatusSuccess
                StockBadgeStatus.LOW_STOCK -> StatusWarning
                StockBadgeStatus.OUT_OF_STOCK -> StatusDanger
                StockBadgeStatus.TRACKING_DISABLED -> StatusInfo
            }
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(prod.nameEn.ifBlank { prod.catalogueSourceName }, style = MaterialTheme.typography.titleSmall)
                        Text("${prod.sku} • Threshold: ${prod.lowStockThreshold} ${prod.baseStockUnit}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            text = if (prod.trackInventory) "Available: ${prod.availableQuantity} ${prod.baseStockUnit} (${badge.label})" else "Tracking Disabled",
                            style = MaterialTheme.typography.bodySmall,
                            color = color,
                            fontWeight = FontWeight.Medium
                        )
                    }
                    if (canAdjust) {
                        OutlinedButton(
                            onClick = { adjustTarget = prod },
                            enabled = !isMutating,
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Default.Tune, contentDescription = null)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Adjust")
                        }
                    }
                }
            }
        }
    }

    adjustTarget?.let { prod ->
        StockAdjustmentDialog(
            product = prod,
            isMutating = isMutating,
            onDismiss = { adjustTarget = null },
            onSubmit = { movType, qty, reason ->
                onAdjustStock(prod.id, movType, qty, reason) {
                    adjustTarget = null
                }
            }
        )
    }
}

@Composable
fun StockAdjustmentDeskScreen(
    workspace: Phase1Workspace,
    products: List<CatalogProduct>,
    isMutating: Boolean,
    onAdjustStock: (productId: String, MovementType, Double, String, () -> Unit) -> Unit,
    modifier: Modifier = Modifier
) {
    val canAdjust = workspace.effectivePermissions.contains(PermissionKey.CATALOG_INVENTORY_ADJUST)
    var search by remember { mutableStateOf("") }
    var selectedProduct by remember(products) { mutableStateOf(products.firstOrNull()) }
    var movementType by remember { mutableStateOf(MovementType.STOCK_ADDITION) }
    var qtyText by remember { mutableStateOf("10") }
    var reasonText by remember { mutableStateOf("Morning fresh mandi stock") }

    val matching = remember(products, search) {
        val active = products.filter { it.publicationStatusEnum != PublicationStatus.ARCHIVED }
        if (search.isBlank()) active.take(20)
        else active.filter {
            it.nameEn.contains(search, true) || it.sku.contains(search, true) || it.nameGu.contains(search, true)
        }.take(20)
    }

    val currentProd = selectedProduct ?: matching.firstOrNull()
    val parsedQty = qtyText.toDoubleOrNull()
    val projectedOnHand = currentProd?.let { p ->
        val q = parsedQty ?: 0.0
        when (movementType) {
            MovementType.INITIAL_STOCK, MovementType.STOCK_ADDITION, MovementType.ORDER_RESTOCK -> p.onHandQuantity + q
            MovementType.STOCK_REDUCTION, MovementType.DAMAGED_GOODS, MovementType.EXPIRED_GOODS, MovementType.ORDER_COMMITMENT -> p.onHandQuantity - q
            MovementType.CORRECTION, MovementType.RECONCILIATION -> q
        }
    } ?: 0.0
    val negativeBlocked = currentProd != null && projectedOnHand < 0.0 && !currentProd.allowBackorder

    LazyColumn(
        modifier = modifier.fillMaxSize().testTag("stock_adjustments_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "sad_header") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Stock Adjustment Desk", style = MaterialTheme.typography.headlineSmall)
                if (!canAdjust) {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                        Row(modifier = Modifier.padding(14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.Lock, contentDescription = null)
                            Text("Stock adjustments require Manager or Owner permission.")
                        }
                    }
                }
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    label = { Text("Find Product (English / Gujarati / SKU)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    matching.forEach { p ->
                        FilterChip(
                            selected = currentProd?.id == p.id,
                            onClick = { selectedProduct = p },
                            label = { Text("${p.sku} · ${p.nameEn.ifBlank { p.catalogueSourceName }}") },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }
            }
        }

        if (currentProd != null) {
            item(key = "sad_form") {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "${currentProd.nameEn} (${currentProd.sku})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Current On-Hand: ${currentProd.onHandQuantity} ${currentProd.baseStockUnit} • Available: ${currentProd.availableQuantity} ${currentProd.baseStockUnit}",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            MovementType.entries
                                .filter { it != MovementType.ORDER_COMMITMENT && it != MovementType.ORDER_RESTOCK }
                                .forEach { mt ->
                                    FilterChip(
                                        selected = movementType == mt,
                                        onClick = { movementType = mt },
                                        label = { Text(mt.label) },
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    )
                                }
                        }
                        OutlinedTextField(
                            value = qtyText,
                            onValueChange = { qtyText = it },
                            label = { Text("Quantity (${currentProd.baseStockUnit})") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("stock_adj_qty_input")
                        )
                        OutlinedTextField(
                            value = reasonText,
                            onValueChange = { reasonText = it },
                            label = { Text("Movement Audit Reason *") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text(
                            text = "Projected Resulting Stock: $projectedOnHand ${currentProd.baseStockUnit}",
                            style = MaterialTheme.typography.titleSmall,
                            color = if (negativeBlocked) StatusDanger else StatusSuccess
                        )
                        if (negativeBlocked) {
                            Text(
                                text = "Negative resulting stock blocked because Backorder is disabled for this item.",
                                style = MaterialTheme.typography.bodySmall,
                                color = StatusDanger
                            )
                        }
                        Button(
                            onClick = {
                                val qty = parsedQty ?: return@Button
                                onAdjustStock(currentProd.id, movementType, qty, reasonText) {}
                            },
                            enabled = canAdjust && !isMutating && parsedQty != null && parsedQty >= 0.0 && !negativeBlocked && reasonText.isNotBlank(),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("stock_adj_submit_button")
                        ) {
                            Text("Post Stock Movement")
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun StockMovementHistoryScreen(
    movements: List<InventoryMovement>,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxSize().testTag("stock_history_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(key = "smh_header") {
            Column {
                Text("Stock Movement History Ledger", style = MaterialTheme.typography.headlineSmall)
                Text(
                    text = "Immutable record of every incoming stock, reduction, damaged/expired write-off, and reconciliation (${movements.size}).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (movements.isEmpty()) {
            item(key = "smh_empty") {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Text("No stock movements recorded yet.", modifier = Modifier.padding(16.dp))
                }
            }
        } else {
            items(movements, key = { it.id }) { mov ->
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("${mov.productName} (${mov.sku})", style = MaterialTheme.typography.titleSmall)
                            Text("${mov.movementTypeEnum.label} • By ${mov.performedByName}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(mov.adjustmentReason, style = MaterialTheme.typography.bodySmall)
                        }
                        Text(
                            text = "${mov.previousQuantity} → ${mov.resultingQuantity} ${mov.stockUnit}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (mov.quantityDelta >= 0.0) StatusSuccess else StatusWarning
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StockAdjustmentDialog(
    product: CatalogProduct,
    isMutating: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (MovementType, Double, String) -> Unit
) {
    var movType by remember { mutableStateOf(MovementType.STOCK_ADDITION) }
    var qtyText by remember { mutableStateOf("5") }
    var reason by remember { mutableStateOf("Counter stock adjustment") }
    val qty = qtyText.toDoubleOrNull()
    val resulting = when (movType) {
        MovementType.INITIAL_STOCK, MovementType.STOCK_ADDITION, MovementType.ORDER_RESTOCK -> product.onHandQuantity + (qty ?: 0.0)
        MovementType.STOCK_REDUCTION, MovementType.DAMAGED_GOODS, MovementType.EXPIRED_GOODS, MovementType.ORDER_COMMITMENT -> product.onHandQuantity - (qty ?: 0.0)
        MovementType.CORRECTION, MovementType.RECONCILIATION -> qty ?: 0.0
    }
    val negBlocked = resulting < 0.0 && !product.allowBackorder

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Adjust Stock: ${product.nameEn.ifBlank { product.sku }}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Current On-Hand: ${product.onHandQuantity} ${product.baseStockUnit}")
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MovementType.entries
                        .filter { it != MovementType.ORDER_COMMITMENT && it != MovementType.ORDER_RESTOCK }
                        .forEach { t ->
                            FilterChip(
                                selected = movType == t,
                                onClick = { movType = t },
                                label = { Text(t.label) },
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                }
                OutlinedTextField(
                    value = qtyText,
                    onValueChange = { qtyText = it },
                    label = { Text("Quantity (${product.baseStockUnit})") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true
                )
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text("Reason *") },
                    singleLine = true
                )
                Text(
                    text = "Resulting Stock: $resulting ${product.baseStockUnit}",
                    color = if (negBlocked) StatusDanger else StatusSuccess,
                    fontWeight = FontWeight.Medium
                )
            }
        },
        confirmButton = {
            Button(
                enabled = !isMutating && qty != null && qty >= 0.0 && !negBlocked && reason.isNotBlank(),
                onClick = { onSubmit(movType, qty!!, reason) }
            ) { Text("Post Adjustment") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
