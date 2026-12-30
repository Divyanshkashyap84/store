package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Inventory
import androidx.compose.material.icons.filled.Publish
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.model.CatalogFilterState
import com.example.data.model.CatalogProduct
import com.example.data.model.CatalogSortOption
import com.example.data.model.PermissionKey
import com.example.data.model.Phase1Workspace
import com.example.data.model.Phase2CatalogState
import com.example.data.model.ProductCategory
import com.example.data.model.ProductType
import com.example.data.model.PublicationStatus
import com.example.data.model.StockBadgeStatus
import com.example.data.model.WebsiteVisibility
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusInfo
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning
import com.example.util.CatalogPolicyValidator
import com.example.util.CurrencyMath
import com.example.util.ImageEncodingUtils

enum class CatalogBrowserPreset(val title: String) {
    ALL("All Products"),
    FEATURED("Featured Products"),
    DRAFT("Draft Products"),
    PUBLISHED("Published Products"),
    HIDDEN("Hidden Products"),
    ARCHIVED("Archived Products"),
    COLLECTIONS("Product Collections")
}

@Composable
fun AllProductsScreen(
    preset: CatalogBrowserPreset,
    workspace: Phase1Workspace,
    catalogState: Phase2CatalogState,
    filterState: CatalogFilterState,
    filteredProducts: List<CatalogProduct>,
    selectedIds: Set<String>,
    isMutating: Boolean,
    onUpdateFilter: ((CatalogFilterState) -> CatalogFilterState) -> Unit,
    onResetFilters: () -> Unit,
    onToggleSelect: (String) -> Unit,
    onSelectList: (List<String>) -> Unit,
    onClearSelection: () -> Unit,
    onOpenEditor: (CatalogProduct?) -> Unit,
    onDuplicateProduct: (CatalogProduct) -> Unit,
    onQuickBulkPublish: (List<CatalogProduct>) -> Unit,
    onQuickBulkVisibility: (List<CatalogProduct>, WebsiteVisibility) -> Unit,
    onQuickBulkArchive: (List<CatalogProduct>) -> Unit,
    onQuickBulkCategory: (List<CatalogProduct>, String) -> Unit,
    onQuickBulkFeatured: (List<CatalogProduct>, Boolean) -> Unit,
    onOpenStockAdjust: () -> Unit,
    onSeed109Catalog: () -> Unit,
    modifier: Modifier = Modifier
) {
    val perms = workspace.effectivePermissions
    val canCreate = perms.contains(PermissionKey.CATALOG_PRODUCTS_CREATE)
    val canPublish = perms.contains(PermissionKey.CATALOG_PRODUCTS_PUBLISH)
    val canArchive = perms.contains(PermissionKey.CATALOG_PRODUCTS_ARCHIVE)
    val canUpdate = perms.contains(PermissionKey.CATALOG_PRODUCTS_UPDATE)

    var showFiltersDialog by remember { mutableStateOf(false) }
    var showBulkCategoryDialog by remember { mutableStateOf(false) }
    var archiveConfirmList by remember { mutableStateOf<List<CatalogProduct>?>(null) }

    val catsById = remember(catalogState.categories) { catalogState.categories.associateBy { it.id } }

    // Apply preset filter cleanly over filteredProducts
    val presetProducts = remember(filteredProducts, preset) {
        when (preset) {
            CatalogBrowserPreset.ALL -> filteredProducts.filter {
                filterState.publicationStatus == PublicationStatus.ARCHIVED ||
                    it.publicationStatusEnum != PublicationStatus.ARCHIVED
            }
            CatalogBrowserPreset.FEATURED -> filteredProducts.filter {
                it.featured && it.publicationStatusEnum != PublicationStatus.ARCHIVED
            }
            CatalogBrowserPreset.DRAFT -> filteredProducts.filter {
                it.publicationStatusEnum == PublicationStatus.DRAFT
            }
            CatalogBrowserPreset.PUBLISHED -> filteredProducts.filter {
                it.publicationStatusEnum == PublicationStatus.PUBLISHED
            }
            CatalogBrowserPreset.HIDDEN -> filteredProducts.filter {
                it.publicationStatusEnum != PublicationStatus.ARCHIVED &&
                    it.websiteVisibilityEnum == WebsiteVisibility.HIDDEN
            }
            CatalogBrowserPreset.ARCHIVED -> filteredProducts.filter {
                it.publicationStatusEnum == PublicationStatus.ARCHIVED
            }
            CatalogBrowserPreset.COLLECTIONS -> filteredProducts.filter {
                it.publicationStatusEnum != PublicationStatus.ARCHIVED &&
                    (it.featured || it.productTypeEnum == ProductType.SEASONAL || it.productTypeEnum == ProductType.EXOTIC || it.productTypeEnum == ProductType.PACKAGED)
            }
        }
    }

    val totalCount = presetProducts.size
    val pageSize = filterState.pageSize.coerceIn(25, 100)
    val totalPages = ((totalCount + pageSize - 1) / pageSize).coerceAtLeast(1)
    val safePage = filterState.currentPage.coerceIn(0, totalPages - 1)
    val pagedProducts = remember(presetProducts, safePage, pageSize) {
        val from = safePage * pageSize
        val to = (from + pageSize).coerceAtMost(presetProducts.size)
        if (from >= to) emptyList() else presetProducts.subList(from, to)
    }

    val selectedObjects = remember(selectedIds, catalogState.products) {
        catalogState.products.filter { selectedIds.contains(it.id) }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize().testTag("all_products_screen")) {
        val isWide = maxWidth >= 600.dp

        Column(modifier = Modifier.fillMaxSize()) {
            // Header & Search Bar
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(preset.title, style = MaterialTheme.typography.titleLarge)
                            Text(
                                text = "$totalCount product(s) matching • Page ${safePage + 1} of $totalPages",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedButton(
                                onClick = { showFiltersDialog = true },
                                modifier = Modifier.heightIn(min = 48.dp).testTag("products_filter_button")
                            ) {
                                Icon(Icons.Default.FilterList, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Filters")
                            }
                        }
                    }

                    OutlinedTextField(
                        value = filterState.query,
                        onValueChange = { q -> onUpdateFilter { it.copy(query = q, currentPage = 0) } },
                        placeholder = { Text("Search English, ગુજરાતી, हिन्दी, SKU, or Hinglish...") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search") },
                        trailingIcon = {
                            if (filterState.query.isNotEmpty()) {
                                IconButton(onClick = { onUpdateFilter { it.copy(query = "", currentPage = 0) } }) {
                                    Icon(Icons.Default.Clear, contentDescription = "Clear search")
                                }
                            }
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("products_search_input")
                    )

                    // Quick Filter Chips
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilterChip(
                            selected = filterState.missingImageOnly,
                            onClick = { onUpdateFilter { it.copy(missingImageOnly = !it.missingImageOnly, currentPage = 0) } },
                            label = { Text("No Image") },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                        FilterChip(
                            selected = filterState.missingPriceOnly,
                            onClick = { onUpdateFilter { it.copy(missingPriceOnly = !it.missingPriceOnly, currentPage = 0) } },
                            label = { Text("No Price") },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                        FilterChip(
                            selected = filterState.needsReviewOnly,
                            onClick = { onUpdateFilter { it.copy(needsReviewOnly = !it.needsReviewOnly, currentPage = 0) } },
                            label = { Text("Needs Review") },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                        FilterChip(
                            selected = filterState.stockStatus == StockBadgeStatus.LOW_STOCK,
                            onClick = {
                                onUpdateFilter {
                                    val next = if (it.stockStatus == StockBadgeStatus.LOW_STOCK) null else StockBadgeStatus.LOW_STOCK
                                    it.copy(stockStatus = next, currentPage = 0)
                                }
                            },
                            label = { Text("Low Stock") },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                        if (filterState != CatalogFilterState()) {
                            TextButton(
                                onClick = onResetFilters,
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) { Text("Reset") }
                        }
                    }

                    // Multi-select Bulk Action Bar
                    if (selectedObjects.isNotEmpty()) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "${selectedObjects.size} selected",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                if (canPublish) {
                                    Button(
                                        onClick = { onQuickBulkPublish(selectedObjects) },
                                        enabled = !isMutating,
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    ) { Text("Publish") }
                                }
                                if (canUpdate) {
                                    OutlinedButton(
                                        onClick = { onQuickBulkVisibility(selectedObjects, WebsiteVisibility.HIDDEN) },
                                        enabled = !isMutating,
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    ) { Text("Hide") }
                                    OutlinedButton(
                                        onClick = { showBulkCategoryDialog = true },
                                        enabled = !isMutating,
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    ) { Text("Category") }
                                    OutlinedButton(
                                        onClick = { onQuickBulkFeatured(selectedObjects, true) },
                                        enabled = !isMutating,
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    ) { Text("Feature") }
                                }
                                if (canArchive) {
                                    OutlinedButton(
                                        onClick = { archiveConfirmList = selectedObjects },
                                        enabled = !isMutating,
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    ) { Text("Archive") }
                                }
                                TextButton(onClick = onClearSelection, modifier = Modifier.heightIn(min = 48.dp)) {
                                    Text("Clear")
                                }
                            }
                        }
                    }
                }
            }

            // Product List or Empty State
            if (catalogState.products.isEmpty()) {
                Box(modifier = Modifier.weight(1f).fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Column(
                            modifier = Modifier.padding(22.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text("Catalogue is Empty", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "Seed all 12 starter categories and 109 official BAJRANG VEGETABLE fruits & vegetables, or add a product manually.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = onSeed109Catalog, enabled = !isMutating, modifier = Modifier.heightIn(min = 48.dp)) {
                                    Text("Seed 109 Produce Catalog")
                                }
                                if (canCreate) {
                                    OutlinedButton(onClick = { onOpenEditor(null) }, modifier = Modifier.heightIn(min = 48.dp)) {
                                        Text("Add Product")
                                    }
                                }
                            }
                        }
                    }
                }
            } else if (pagedProducts.isEmpty()) {
                Box(modifier = Modifier.weight(1f).fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("No products match current filters.", style = MaterialTheme.typography.titleMedium)
                        OutlinedButton(onClick = onResetFilters, modifier = Modifier.heightIn(min = 48.dp)) {
                            Text("Clear Filters")
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 92.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item(key = "select_page_bar") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TextButton(
                                onClick = { onSelectList(pagedProducts.map { it.id }) },
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text("Select Page (${pagedProducts.size})")
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                listOf(25, 50, 100).forEach { sz ->
                                    FilterChip(
                                        selected = pageSize == sz,
                                        onClick = { onUpdateFilter { it.copy(pageSize = sz, currentPage = 0) } },
                                        label = { Text("$sz/pg") },
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    )
                                }
                            }
                        }
                    }

                    items(pagedProducts, key = { it.id }) { product ->
                        ProductRowCard(
                            product = product,
                            categoryName = catsById[product.categoryId]?.nameEn ?: "Unassigned",
                            isWide = isWide,
                            isSelected = selectedIds.contains(product.id),
                            canPublish = canPublish,
                            canArchive = canArchive,
                            canUpdate = canUpdate,
                            canCreate = canCreate,
                            onToggleSelect = { onToggleSelect(product.id) },
                            onEdit = { onOpenEditor(product) },
                            onDuplicate = { onDuplicateProduct(product) },
                            onToggleVisibility = {
                                val nextVis = if (product.websiteVisibilityEnum == WebsiteVisibility.HIDDEN) {
                                    WebsiteVisibility.VISIBLE
                                } else {
                                    WebsiteVisibility.HIDDEN
                                }
                                onQuickBulkVisibility(listOf(product), nextVis)
                            },
                            onPublish = { onQuickBulkPublish(listOf(product)) },
                            onArchive = { archiveConfirmList = listOf(product) },
                            onOpenStock = onOpenStockAdjust
                        )
                    }

                    item(key = "pagination_footer") {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(
                                onClick = { onUpdateFilter { it.copy(currentPage = (safePage - 1).coerceAtLeast(0)) } },
                                enabled = safePage > 0,
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) { Text("Previous") }
                            Text("Page ${safePage + 1} / $totalPages", style = MaterialTheme.typography.bodyMedium)
                            OutlinedButton(
                                onClick = { onUpdateFilter { it.copy(currentPage = (safePage + 1).coerceAtMost(totalPages - 1)) } },
                                enabled = safePage < totalPages - 1,
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) { Text("Next") }
                        }
                    }
                }
            }
        }

        if (canCreate) {
            FloatingActionButton(
                onClick = { onOpenEditor(null) },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(16.dp)
                    .testTag("add_product_fab")
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add product")
            }
        }
    }

    if (showFiltersDialog) {
        CatalogFiltersDialog(
            categories = catalogState.categories,
            current = filterState,
            onDismiss = { showFiltersDialog = false },
            onApply = { updated ->
                onUpdateFilter { updated.copy(currentPage = 0) }
                showFiltersDialog = false
            }
        )
    }

    if (showBulkCategoryDialog) {
        AlertDialog(
            onDismissRequest = { showBulkCategoryDialog = false },
            title = { Text("Assign Category to ${selectedObjects.size} Product(s)") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    catalogState.categories.filter { it.active }.forEach { cat ->
                        OutlinedButton(
                            onClick = {
                                onQuickBulkCategory(selectedObjects, cat.id)
                                showBulkCategoryDialog = false
                            },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        ) {
                            Text("${cat.nameEn} (${cat.nameGu})")
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showBulkCategoryDialog = false }) { Text("Cancel") }
            }
        )
    }

    archiveConfirmList?.let { list ->
        AlertDialog(
            onDismissRequest = { archiveConfirmList = null },
            title = { Text("Archive ${list.size} Product(s)?") },
            text = { Text("Archived products are immediately removed from the public website and kept safely in audit history.") },
            confirmButton = {
                Button(
                    onClick = {
                        onQuickBulkArchive(list)
                        archiveConfirmList = null
                    }
                ) { Text("Archive") }
            },
            dismissButton = {
                TextButton(onClick = { archiveConfirmList = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun ProductRowCard(
    product: CatalogProduct,
    categoryName: String,
    isWide: Boolean,
    isSelected: Boolean,
    canPublish: Boolean,
    canArchive: Boolean,
    canUpdate: Boolean,
    canCreate: Boolean,
    onToggleSelect: () -> Unit,
    onEdit: () -> Unit,
    onDuplicate: () -> Unit,
    onToggleVisibility: () -> Unit,
    onPublish: () -> Unit,
    onArchive: () -> Unit,
    onOpenStock: () -> Unit
) {
    val stockBadge = remember(product.trackInventory, product.availableQuantity, product.lowStockThreshold) {
        CatalogPolicyValidator.computeStockBadge(product)
    }
    val thumbBitmap = remember(product.primaryImageDataUri) {
        ImageEncodingUtils.decodeDataUriToBitmap(product.primaryImageDataUri)?.asImageBitmap()
    }
    var menuExpanded by remember { mutableStateOf(false) }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth().clickable(onClick = onEdit).testTag("product_card_${product.sku}")
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Checkbox(
                    checked = isSelected,
                    onCheckedChange = { onToggleSelect() }
                )
                Box(
                    modifier = Modifier
                        .size(if (isWide) 56.dp else 50.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                    contentAlignment = Alignment.Center
                ) {
                    if (thumbBitmap != null) {
                        Image(
                            bitmap = thumbBitmap,
                            contentDescription = product.nameEn,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else if (product.primaryImageDataUri.startsWith("http")) {
                        AsyncImage(
                            model = product.primaryImageDataUri,
                            contentDescription = product.nameEn,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Icon(
                            Icons.Default.Image,
                            contentDescription = "Missing product image",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = product.nameEn.ifBlank { product.catalogueSourceName },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (product.featured) {
                            Icon(Icons.Default.Star, contentDescription = "Featured", tint = StatusWarning, modifier = Modifier.size(16.dp))
                        }
                        if (product.needsReview) {
                            Icon(Icons.Default.WarningAmber, contentDescription = "Needs review", tint = StatusDanger, modifier = Modifier.size(16.dp))
                        }
                    }
                    Text(
                        text = listOf(product.nameGu, product.nameHi).filter { it.isNotBlank() }.joinToString(" · ").ifBlank { "No translations yet" },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${product.sku} • $categoryName",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = if (product.minSellingPricePaise > 0L) {
                            "${CurrencyMath.formatPaiseToInr(product.minSellingPricePaise)} / ${product.defaultSaleOption?.unitCode ?: product.baseStockUnit}"
                        } else {
                            "Price Unset"
                        },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (product.minSellingPricePaise > 0L) MaterialTheme.colorScheme.primary else StatusWarning
                    )
                    val stockColor = when (stockBadge) {
                        StockBadgeStatus.IN_STOCK -> StatusSuccess
                        StockBadgeStatus.LOW_STOCK -> StatusWarning
                        StockBadgeStatus.OUT_OF_STOCK -> StatusDanger
                        StockBadgeStatus.TRACKING_DISABLED -> StatusInfo
                    }
                    Text(
                        text = if (product.trackInventory) "${product.availableQuantity} ${product.baseStockUnit} • ${stockBadge.label}" else "Not Tracked",
                        style = MaterialTheme.typography.labelSmall,
                        color = stockColor
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    StatusPill(
                        label = product.publicationStatusEnum.label,
                        bg = when (product.publicationStatusEnum) {
                            PublicationStatus.PUBLISHED -> StatusSuccess.copy(alpha = 0.14f)
                            PublicationStatus.DRAFT -> StatusWarning.copy(alpha = 0.14f)
                            PublicationStatus.ARCHIVED -> MaterialTheme.colorScheme.surfaceVariant
                        },
                        fg = when (product.publicationStatusEnum) {
                            PublicationStatus.PUBLISHED -> StatusSuccess
                            PublicationStatus.DRAFT -> StatusWarning
                            PublicationStatus.ARCHIVED -> MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                    StatusPill(
                        label = product.websiteVisibilityEnum.label,
                        bg = if (product.websiteVisibilityEnum == WebsiteVisibility.VISIBLE) StatusInfo.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant,
                        fg = if (product.websiteVisibilityEnum == WebsiteVisibility.VISIBLE) StatusInfo else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onEdit) {
                        Icon(Icons.Default.Edit, contentDescription = "Edit product")
                    }
                    Box {
                        TextButton(onClick = { menuExpanded = true }, modifier = Modifier.heightIn(min = 48.dp)) {
                            Text("Actions")
                        }
                        DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                            DropdownMenuItem(
                                text = { Text("Edit Product Wizard") },
                                leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) },
                                onClick = { menuExpanded = false; onEdit() }
                            )
                            if (canCreate) {
                                DropdownMenuItem(
                                    text = { Text("Duplicate Product") },
                                    leadingIcon = { Icon(Icons.Default.ContentCopy, contentDescription = null) },
                                    onClick = { menuExpanded = false; onDuplicate() }
                                )
                            }
                            if (canPublish && product.publicationStatusEnum != PublicationStatus.PUBLISHED) {
                                DropdownMenuItem(
                                    text = { Text("Publish to Website") },
                                    leadingIcon = { Icon(Icons.Default.Publish, contentDescription = null) },
                                    onClick = { menuExpanded = false; onPublish() }
                                )
                            }
                            if (canUpdate) {
                                DropdownMenuItem(
                                    text = {
                                        Text(if (product.websiteVisibilityEnum == WebsiteVisibility.HIDDEN) "Set Website Visible" else "Hide from Website")
                                    },
                                    leadingIcon = {
                                        Icon(
                                            if (product.websiteVisibilityEnum == WebsiteVisibility.HIDDEN) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                            contentDescription = null
                                        )
                                    },
                                    onClick = { menuExpanded = false; onToggleVisibility() }
                                )
                            }
                            DropdownMenuItem(
                                text = { Text("Adjust Stock") },
                                leadingIcon = { Icon(Icons.Default.Inventory, contentDescription = null) },
                                onClick = { menuExpanded = false; onOpenStock() }
                            )
                            if (canArchive && product.publicationStatusEnum != PublicationStatus.ARCHIVED) {
                                HorizontalDivider()
                                DropdownMenuItem(
                                    text = { Text("Archive Product") },
                                    leadingIcon = { Icon(Icons.Default.Archive, contentDescription = null) },
                                    onClick = { menuExpanded = false; onArchive() }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatusPill(label: String, bg: androidx.compose.ui.graphics.Color, fg: androidx.compose.ui.graphics.Color) {
    Surface(color = bg, shape = RoundedCornerShape(6.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = fg,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

@Composable
private fun CatalogFiltersDialog(
    categories: List<ProductCategory>,
    current: CatalogFilterState,
    onDismiss: () -> Unit,
    onApply: (CatalogFilterState) -> Unit
) {
    var draft by remember { mutableStateOf(current) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Filter & Sort Catalogue") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Sort By", style = MaterialTheme.typography.labelLarge)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    CatalogSortOption.entries.forEach { sort ->
                        FilterChip(
                            selected = draft.sortBy == sort,
                            onClick = { draft = draft.copy(sortBy = sort) },
                            label = { Text(sort.label) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }

                Text("Category", style = MaterialTheme.typography.labelLarge)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        selected = draft.categoryId == null,
                        onClick = { draft = draft.copy(categoryId = null) },
                        label = { Text("All") },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                    categories.forEach { cat ->
                        FilterChip(
                            selected = draft.categoryId == cat.id,
                            onClick = { draft = draft.copy(categoryId = cat.id) },
                            label = { Text(cat.nameEn) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }

                Text("Publication Status", style = MaterialTheme.typography.labelLarge)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        selected = draft.publicationStatus == null,
                        onClick = { draft = draft.copy(publicationStatus = null) },
                        label = { Text("Any") },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                    PublicationStatus.entries.forEach { st ->
                        FilterChip(
                            selected = draft.publicationStatus == st,
                            onClick = { draft = draft.copy(publicationStatus = st) },
                            label = { Text(st.label) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }

                Text("Stock Health", style = MaterialTheme.typography.labelLarge)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        selected = draft.stockStatus == null,
                        onClick = { draft = draft.copy(stockStatus = null) },
                        label = { Text("Any") },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                    StockBadgeStatus.entries.forEach { st ->
                        FilterChip(
                            selected = draft.stockStatus == st,
                            onClick = { draft = draft.copy(stockStatus = st) },
                            label = { Text(st.label) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = draft.missingTranslationOnly,
                        onClick = { draft = draft.copy(missingTranslationOnly = !draft.missingTranslationOnly) },
                        label = { Text("Missing GU/HI") },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                    FilterChip(
                        selected = draft.featuredOnly,
                        onClick = { draft = draft.copy(featuredOnly = !draft.featuredOnly) },
                        label = { Text("Featured") },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }
        },
        confirmButton = {
            Button(onClick = { onApply(draft) }) { Text("Apply") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
