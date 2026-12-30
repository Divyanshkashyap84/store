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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FactCheck
import androidx.compose.material.icons.filled.AddBox
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.CurrencyRupee
import androidx.compose.material.icons.filled.Drafts
import androidx.compose.material.icons.filled.Inventory
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PriceChange
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.CatalogFilterState
import com.example.data.model.CatalogProduct
import com.example.data.model.DashboardCatalogMetrics
import com.example.data.model.PermissionKey
import com.example.data.model.Phase1Workspace
import com.example.data.model.Phase2CatalogState
import com.example.data.model.PublicationStatus
import com.example.data.model.StockBadgeStatus
import com.example.data.model.WebsiteVisibility
import com.example.ui.navigation.AdminDestination
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusInfo
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning
import com.example.util.CurrencyMath

@Composable
fun ProductDashboardScreen(
    workspace: Phase1Workspace,
    catalogState: Phase2CatalogState,
    metrics: DashboardCatalogMetrics,
    isMutating: Boolean,
    isOnline: Boolean,
    onSeed109Catalog: () -> Unit,
    onOpenProductEditor: (CatalogProduct?) -> Unit,
    onApplyFilterAndBrowse: (CatalogFilterState, AdminDestination) -> Unit,
    onNavigate: (AdminDestination) -> Unit,
    modifier: Modifier = Modifier
) {
    val perms = workspace.effectivePermissions
    val canCreate = perms.contains(PermissionKey.CATALOG_PRODUCTS_CREATE)
    val canImport = perms.contains(PermissionKey.CATALOG_IMPORT)

    val recentModified = remember(catalogState.products) {
        catalogState.products
            .sortedByDescending { it.updatedAt?.seconds ?: 0L }
            .take(5)
    }
    val recentAdded = remember(catalogState.products) {
        catalogState.products
            .sortedByDescending { it.createdAt?.seconds ?: 0L }
            .take(4)
    }
    val pendingCompletion = remember(catalogState.products) {
        catalogState.products
            .filter {
                it.publicationStatusEnum != PublicationStatus.ARCHIVED &&
                    (it.needsReview || it.primaryImageDataUri.length < 10 || it.minSellingPricePaise <= 0L || it.nameGu.isBlank())
            }
            .take(6)
    }
    val recentPrices = remember(catalogState.priceHistory) { catalogState.priceHistory.take(4) }
    val recentStock = remember(catalogState.inventoryMovements) { catalogState.inventoryMovements.take(4) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("product_dashboard_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Product & Inventory Dashboard", style = MaterialTheme.typography.headlineSmall)
                Text(
                    text = "Live Phase 2 catalogue intelligence synced directly with BAJRANG VEGETABLE shared Firestore store.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (metrics.totalProducts == 0 && (canImport || canCreate)) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier.fillMaxWidth().testTag("seed_109_banner")
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Initialize Your 109 Produce Catalogue",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = "Seed all 12 starter grocery categories and 109 trilingual (English / Gujarati / Hindi) vegetable & fruit items as unpriced, hidden Drafts — zero fake prices or photos.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = onSeed109Catalog,
                                enabled = !isMutating && isOnline,
                                modifier = Modifier.heightIn(min = 48.dp).testTag("seed_109_button")
                            ) {
                                Icon(Icons.Default.CloudUpload, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Seed 12 Categories & 109 Drafts")
                            }
                        }
                    }
                }
            }
        }

        // Quick Actions Strip
        item {
            Text("Quick Actions", style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (canCreate) {
                    AssistChip(
                        onClick = {
                            onOpenProductEditor(null)
                            onNavigate(AdminDestination.ADD_PRODUCT)
                        },
                        label = { Text("Add Product") },
                        leadingIcon = { Icon(Icons.Default.AddBox, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("qa_add_product")
                    )
                }
                AssistChip(
                    onClick = { onNavigate(AdminDestination.BULK_PRICE_UPDATE) },
                    label = { Text("Update Prices") },
                    leadingIcon = { Icon(Icons.Default.PriceChange, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("qa_update_prices")
                )
                AssistChip(
                    onClick = { onNavigate(AdminDestination.CATEGORIES) },
                    label = { Text("Manage Categories") },
                    leadingIcon = { Icon(Icons.Default.Category, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
                AssistChip(
                    onClick = { onNavigate(AdminDestination.STOCK_ADJUSTMENTS) },
                    label = { Text("Adjust Stock") },
                    leadingIcon = { Icon(Icons.Default.Inventory, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
                AssistChip(
                    onClick = {
                        onApplyFilterAndBrowse(
                            CatalogFilterState(websiteVisibility = WebsiteVisibility.HIDDEN),
                            AdminDestination.HIDDEN_PRODUCTS
                        )
                    },
                    label = { Text("Hidden (${metrics.hiddenProducts})") },
                    leadingIcon = { Icon(Icons.Default.VisibilityOff, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
                AssistChip(
                    onClick = {
                        onApplyFilterAndBrowse(
                            CatalogFilterState(publicationStatus = PublicationStatus.DRAFT),
                            AdminDestination.DRAFT_PRODUCTS
                        )
                    },
                    label = { Text("Drafts (${metrics.draftProducts})") },
                    leadingIcon = { Icon(Icons.Default.Drafts, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
                AssistChip(
                    onClick = { onNavigate(AdminDestination.PRODUCT_IMPORT) },
                    label = { Text("CSV Import / Seed") },
                    leadingIcon = { Icon(Icons.Default.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
            }
        }

        // 15 Live Metrics Grid
        item {
            Text("Live Catalogue Metrics", style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MetricKpiCard("Total Products", metrics.totalProducts.toString(), StatusInfo, modifier = Modifier.weight(1f)) {
                        onApplyFilterAndBrowse(CatalogFilterState(), AdminDestination.PRODUCTS)
                    }
                    MetricKpiCard("Active Items", metrics.activeProducts.toString(), StatusSuccess, modifier = Modifier.weight(1f)) {
                        onApplyFilterAndBrowse(CatalogFilterState(), AdminDestination.PRODUCTS)
                    }
                    MetricKpiCard("Categories", metrics.totalCategories.toString(), MaterialTheme.colorScheme.primary, modifier = Modifier.weight(1f)) {
                        onNavigate(AdminDestination.CATEGORIES)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MetricKpiCard("Published", metrics.publishedProducts.toString(), StatusSuccess, modifier = Modifier.weight(1f)) {
                        onApplyFilterAndBrowse(CatalogFilterState(publicationStatus = PublicationStatus.PUBLISHED), AdminDestination.PUBLISHED_PRODUCTS)
                    }
                    MetricKpiCard("Drafts", metrics.draftProducts.toString(), StatusWarning, modifier = Modifier.weight(1f)) {
                        onApplyFilterAndBrowse(CatalogFilterState(publicationStatus = PublicationStatus.DRAFT), AdminDestination.DRAFT_PRODUCTS)
                    }
                    MetricKpiCard("Hidden", metrics.hiddenProducts.toString(), MaterialTheme.colorScheme.secondary, modifier = Modifier.weight(1f)) {
                        onApplyFilterAndBrowse(CatalogFilterState(websiteVisibility = WebsiteVisibility.HIDDEN), AdminDestination.HIDDEN_PRODUCTS)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MetricKpiCard("Featured", metrics.featuredProducts.toString(), StatusInfo, modifier = Modifier.weight(1f)) {
                        onApplyFilterAndBrowse(CatalogFilterState(featuredOnly = true), AdminDestination.FEATURED_PRODUCTS)
                    }
                    MetricKpiCard("Archived", metrics.archivedProducts.toString(), MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f)) {
                        onApplyFilterAndBrowse(CatalogFilterState(publicationStatus = PublicationStatus.ARCHIVED), AdminDestination.ARCHIVED_PRODUCTS)
                    }
                    MetricKpiCard("Updated 24h", metrics.updatedLast24hProducts.toString(), StatusSuccess, modifier = Modifier.weight(1f)) {
                        onApplyFilterAndBrowse(CatalogFilterState(recentlyUpdatedOnly = true), AdminDestination.PRODUCTS)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MetricKpiCard("In Stock", metrics.inStockProducts.toString(), StatusSuccess, modifier = Modifier.weight(1f)) {
                        onApplyFilterAndBrowse(CatalogFilterState(stockStatus = StockBadgeStatus.IN_STOCK), AdminDestination.INVENTORY)
                    }
                    MetricKpiCard("Low Stock", metrics.lowStockProducts.toString(), StatusWarning, modifier = Modifier.weight(1f)) {
                        onApplyFilterAndBrowse(CatalogFilterState(stockStatus = StockBadgeStatus.LOW_STOCK), AdminDestination.LOW_STOCK)
                    }
                    MetricKpiCard("Out of Stock", metrics.outOfStockProducts.toString(), StatusDanger, modifier = Modifier.weight(1f)) {
                        onApplyFilterAndBrowse(CatalogFilterState(stockStatus = StockBadgeStatus.OUT_OF_STOCK), AdminDestination.OUT_OF_STOCK)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MetricKpiCard("No Image", metrics.productsWithoutImages.toString(), StatusWarning, modifier = Modifier.weight(1f)) {
                        onApplyFilterAndBrowse(CatalogFilterState(missingImageOnly = true), AdminDestination.PRODUCTS)
                    }
                    MetricKpiCard("No Price", metrics.productsWithoutPrices.toString(), StatusWarning, modifier = Modifier.weight(1f)) {
                        onApplyFilterAndBrowse(CatalogFilterState(missingPriceOnly = true), AdminDestination.PRODUCTS)
                    }
                    MetricKpiCard("Needs Review", metrics.productsRequiringReview.toString(), StatusDanger, modifier = Modifier.weight(1f)) {
                        onNavigate(AdminDestination.CATALOGUE_VALIDATION)
                    }
                }
            }
        }

        // Pending Completion Section
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Pending Completion & Review", style = MaterialTheme.typography.titleMedium)
                TextButton(
                    onClick = { onNavigate(AdminDestination.CATALOGUE_VALIDATION) },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Icon(Icons.AutoMirrored.Filled.FactCheck, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Full Audit")
                }
            }
        }

        if (pendingCompletion.isEmpty() && metrics.totalProducts > 0) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, tint = StatusSuccess)
                        Text("All non-archived items pass completion checks!", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        } else {
            items(pendingCompletion, key = { "pending_${it.id}" }) { product ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            onOpenProductEditor(product)
                            onNavigate(AdminDestination.ADD_PRODUCT)
                        },
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                text = "${product.sku} • ${product.nameEn.ifBlank { product.catalogueSourceName }}",
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val missingTags = buildList {
                                if (product.needsReview) add("Review Flag")
                                if (product.primaryImageDataUri.length < 10) add("Missing Image")
                                if (product.minSellingPricePaise <= 0L) add("Missing Price")
                                if (product.nameGu.isBlank()) add("Missing Gujarati")
                            }
                            Text(
                                text = missingTags.joinToString(" · "),
                                style = MaterialTheme.typography.bodySmall,
                                color = if (product.needsReview) StatusDanger else StatusWarning
                            )
                        }
                        OutlinedButton(
                            onClick = {
                                onOpenProductEditor(product)
                                onNavigate(AdminDestination.ADD_PRODUCT)
                            },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text("Fix")
                        }
                    }
                }
            }
        }

        // Recently Modified / Price / Stock Feeds
        if (recentModified.isNotEmpty()) {
            item {
                Text("Recently Modified Products", style = MaterialTheme.typography.titleMedium)
            }
            items(recentModified, key = { "mod_${it.id}" }) { prod ->
                Card(
                    modifier = Modifier.fillMaxWidth().clickable {
                        onOpenProductEditor(prod)
                        onNavigate(AdminDestination.ADD_PRODUCT)
                    },
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(prod.nameEn.ifBlank { prod.sku }, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                            Text("${prod.nameGu} • ${prod.publicationStatusEnum.label} • ${prod.websiteVisibilityEnum.label}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(
                            text = CurrencyMath.formatPaiseToInr(prod.minSellingPricePaise),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        if (recentPrices.isNotEmpty()) {
            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Recent Price Changes", style = MaterialTheme.typography.titleMedium)
                    TextButton(onClick = { onNavigate(AdminDestination.PRICE_HISTORY) }, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text("View All")
                    }
                }
            }
            items(recentPrices, key = { "price_${it.id}" }) { ph ->
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${ph.productName} (${ph.optionName})", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                            Text("${ph.changedByName} • ${ph.changeReason}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(
                            text = "${CurrencyMath.formatPaiseToInr(ph.oldSellingPricePaise)} → ${CurrencyMath.formatPaiseToInr(ph.newSellingPricePaise)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        if (recentStock.isNotEmpty()) {
            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Recent Stock Adjustments", style = MaterialTheme.typography.titleMedium)
                    TextButton(onClick = { onNavigate(AdminDestination.STOCK_MOVEMENT_HISTORY) }, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text("Ledger")
                    }
                }
            }
            items(recentStock, key = { "mov_${it.id}" }) { mov ->
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${mov.productName} (${mov.movementTypeEnum.label})", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                            Text("${mov.performedByName} • ${mov.adjustmentReason}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(
                            text = "${mov.previousQuantity} → ${mov.resultingQuantity} ${mov.stockUnit}",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (mov.quantityDelta >= 0) StatusSuccess else StatusWarning
                        )
                    }
                }
            }
        }

        if (recentAdded.isNotEmpty()) {
            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Recently Added Products", style = MaterialTheme.typography.titleMedium)
                    Text("${recentAdded.size} shown", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun MetricKpiCard(
    title: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Card(
        modifier = modifier.clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = MaterialTheme.shapes.medium
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = accent
            )
        }
    }
}
