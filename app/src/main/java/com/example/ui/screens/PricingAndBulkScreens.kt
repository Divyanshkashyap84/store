package com.example.ui.screens

import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.PriceChange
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
import com.example.data.firebase.BulkOperationReport
import com.example.data.model.BulkPriceMode
import com.example.data.model.BulkPricePreviewRow
import com.example.data.model.CatalogProduct
import com.example.data.model.PermissionKey
import com.example.data.model.Phase1Workspace
import com.example.data.model.Phase2CatalogState
import com.example.data.model.PriceHistoryEntry
import com.example.data.model.PublicationStatus
import com.example.ui.theme.StatusInfo
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning
import com.example.util.CurrencyMath

enum class BulkPriceTargetScope(val label: String) {
    UNPRICED_DRAFTS("Unpriced Drafts"),
    CATEGORY("By Category"),
    FEATURED("Featured Items"),
    ALL_ACTIVE("All Active Items")
}

@Composable
fun PriceOverviewScreen(
    catalogState: Phase2CatalogState,
    onOpenProductEditor: (CatalogProduct) -> Unit,
    onNavigateBulkPrice: () -> Unit,
    modifier: Modifier = Modifier
) {
    val active = remember(catalogState.products) {
        catalogState.products.filter { it.publicationStatusEnum != PublicationStatus.ARCHIVED }
    }
    val pricedCount = remember(active) { active.count { it.minSellingPricePaise > 0L } }
    val unpricedCount = active.size - pricedCount

    LazyColumn(
        modifier = modifier.fillMaxSize().testTag("price_overview_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "po_header") {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("INR (₹) Price Overview", style = MaterialTheme.typography.headlineSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Card(modifier = Modifier.weight(1f), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text("Priced Products", style = MaterialTheme.typography.labelMedium)
                            Text("$pricedCount", style = MaterialTheme.typography.headlineSmall, color = StatusSuccess, fontWeight = FontWeight.Bold)
                        }
                    }
                    Card(modifier = Modifier.weight(1f), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text("Unset Price", style = MaterialTheme.typography.labelMedium)
                            Text("$unpricedCount", style = MaterialTheme.typography.headlineSmall, color = StatusWarning, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                Button(
                    onClick = onNavigateBulkPrice,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Default.PriceChange, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Open Bulk Price Update Tool")
                }
            }
        }

        items(active, key = { it.id }) { prod ->
            Card(
                modifier = Modifier.fillMaxWidth().clickable { onOpenProductEditor(prod) },
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(prod.nameEn.ifBlank { prod.catalogueSourceName }, style = MaterialTheme.typography.titleSmall)
                        Text("${prod.sku} • ${prod.nameGu} • ${prod.saleOptions.size} unit option(s)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(
                        text = if (prod.minSellingPricePaise > 0L) {
                            "${CurrencyMath.formatPaiseToInr(prod.minSellingPricePaise)} / ${prod.defaultSaleOption?.unitCode ?: prod.baseStockUnit}"
                        } else {
                            "Unset"
                        },
                        style = MaterialTheme.typography.titleSmall,
                        color = if (prod.minSellingPricePaise > 0L) MaterialTheme.colorScheme.primary else StatusWarning
                    )
                }
            }
        }
    }
}

@Composable
fun BulkPriceUpdateScreen(
    workspace: Phase1Workspace,
    catalogState: Phase2CatalogState,
    isMutating: Boolean,
    lastReport: BulkOperationReport?,
    computePreview: (List<CatalogProduct>, BulkPriceMode, String) -> List<BulkPricePreviewRow>,
    onExecuteBulkPrice: (List<CatalogProduct>, BulkPriceMode, String, String, () -> Unit) -> Unit,
    modifier: Modifier = Modifier
) {
    val canUpdatePrice = workspace.effectivePermissions.contains(PermissionKey.CATALOG_PRICES_UPDATE)
    var scope by remember { mutableStateOf(BulkPriceTargetScope.CATEGORY) }
    var selectedCategoryId by remember(catalogState.categories) {
        mutableStateOf(catalogState.categories.firstOrNull()?.id.orEmpty())
    }
    var mode by remember { mutableStateOf(BulkPriceMode.INCREASE_PERCENT) }
    var operandInput by remember { mutableStateOf("10") }
    var reasonInput by remember { mutableStateOf("Daily mandi rate adjustment") }
    var showConfirm by remember { mutableStateOf(false) }

    val targetProducts = remember(catalogState.products, scope, selectedCategoryId) {
        val active = catalogState.products.filter { it.publicationStatusEnum != PublicationStatus.ARCHIVED }
        when (scope) {
            BulkPriceTargetScope.UNPRICED_DRAFTS -> active.filter { it.minSellingPricePaise <= 0L }
            BulkPriceTargetScope.CATEGORY -> active.filter { it.categoryId == selectedCategoryId }
            BulkPriceTargetScope.FEATURED -> active.filter { it.featured }
            BulkPriceTargetScope.ALL_ACTIVE -> active
        }
    }

    val previewRows = remember(targetProducts, mode, operandInput) {
        computePreview(targetProducts, mode, operandInput)
    }

    LazyColumn(
        modifier = modifier.fillMaxSize().testTag("bulk_price_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "bp_controls") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Bulk Price Update Engine", style = MaterialTheme.typography.headlineSmall)
                if (!canUpdatePrice) {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                        Row(modifier = Modifier.padding(14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.Lock, contentDescription = null)
                            Text("Pricing mutation requires Owner or granted Price Update permission.")
                        }
                    }
                }
                Text("1. Target Scope (${targetProducts.size} items)", style = MaterialTheme.typography.labelLarge)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    BulkPriceTargetScope.entries.forEach { s ->
                        FilterChip(
                            selected = scope == s,
                            onClick = { scope = s },
                            label = { Text(s.label) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }

                if (scope == BulkPriceTargetScope.CATEGORY) {
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        catalogState.categories.forEach { cat ->
                            FilterChip(
                                selected = selectedCategoryId == cat.id,
                                onClick = { selectedCategoryId = cat.id },
                                label = { Text(cat.nameEn) },
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                    }
                }

                Text("2. Price Calculation Mode", style = MaterialTheme.typography.labelLarge)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    BulkPriceMode.entries.forEach { m ->
                        FilterChip(
                            selected = mode == m,
                            onClick = { mode = m },
                            label = { Text(m.label) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }

                OutlinedTextField(
                    value = operandInput,
                    onValueChange = { operandInput = it },
                    label = { Text(if (mode.name.contains("PERCENT")) "Percentage (%)" else "Rupees (₹)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("bulk_price_operand_input")
                )

                OutlinedTextField(
                    value = reasonInput,
                    onValueChange = { reasonInput = it },
                    label = { Text("Audit Reason") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Button(
                    onClick = { showConfirm = true },
                    enabled = canUpdatePrice && !isMutating && previewRows.isNotEmpty(),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("bulk_price_apply_button")
                ) {
                    Text("Review & Apply (${previewRows.size} option changes)")
                }

                if (lastReport != null) {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = "Last Result: ${lastReport.succeededCount} updated · ${lastReport.skippedOrFailedCount} skipped",
                                style = MaterialTheme.typography.titleSmall
                            )
                            lastReport.notes.forEach { Text(it, style = MaterialTheme.typography.bodySmall) }
                        }
                    }
                }

                Text("3. Before → After Preview (${previewRows.size})", style = MaterialTheme.typography.titleMedium)
            }
        }

        items(previewRows.take(100), key = { "${it.productId}_${it.optionId}" }) { row ->
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${row.productName} (${row.optionName})", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                        Text(row.sku, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(
                        text = "${CurrencyMath.formatPaiseToInr(row.oldSellingPricePaise)} → ${CurrencyMath.formatPaiseToInr(row.newSellingPricePaise)}",
                        style = MaterialTheme.typography.titleSmall,
                        color = StatusInfo
                    )
                }
            }
        }
    }

    if (showConfirm) {
        AlertDialog(
            onDismissRequest = { showConfirm = false },
            title = { Text("Confirm Bulk Price Change?") },
            text = {
                Text("This will atomically update ${previewRows.size} selling price option(s) across ${targetProducts.size} matching product(s) using exact INR BigDecimal calculation and log immutable price history.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onExecuteBulkPrice(targetProducts, mode, operandInput, reasonInput) {
                            showConfirm = false
                        }
                    }
                ) { Text("Apply Prices") }
            },
            dismissButton = { TextButton(onClick = { showConfirm = false }) { Text("Cancel") } }
        )
    }
}

@Composable
fun PriceHistoryScreen(
    title: String,
    history: List<PriceHistoryEntry>,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxSize().testTag("price_history_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(key = "ph_header") {
            Column {
                Text(title, style = MaterialTheme.typography.headlineSmall)
                Text(
                    text = "Immutable financial audit trail of every selling price and MRP change (${history.size} records).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (history.isEmpty()) {
            item(key = "ph_empty") {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Text("No price changes recorded yet.", modifier = Modifier.padding(16.dp))
                }
            }
        } else {
            items(history, key = { it.id }) { entry ->
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("${entry.productName} (${entry.optionName})", style = MaterialTheme.typography.titleSmall)
                            Text("${entry.sku} • By ${entry.changedByName}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (entry.changeReason.isNotBlank()) {
                                Text(entry.changeReason, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        Text(
                            text = "${CurrencyMath.formatPaiseToInr(entry.oldSellingPricePaise)} → ${CurrencyMath.formatPaiseToInr(entry.newSellingPricePaise)}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }
}
