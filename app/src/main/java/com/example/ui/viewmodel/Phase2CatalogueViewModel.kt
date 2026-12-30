package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firebase.BajrangPhase2CatalogueRepository
import com.example.data.firebase.BulkOperationReport
import com.example.data.firebase.Seed109Result
import com.example.data.firebase.VersionConflictException
import com.example.data.model.BulkPriceMode
import com.example.data.model.BulkPricePreviewRow
import com.example.data.model.CatalogFilterState
import com.example.data.model.CatalogProduct
import com.example.data.model.CatalogSortOption
import com.example.data.model.CsvImportMode
import com.example.data.model.CsvImportPreviewRow
import com.example.data.model.DashboardCatalogMetrics
import com.example.data.model.MovementType
import com.example.data.model.PermissionKey
import com.example.data.model.Phase1Workspace
import com.example.data.model.Phase2CatalogState
import com.example.data.model.ProductCategory
import com.example.data.model.ProductMediaAsset
import com.example.data.model.PublicationStatus
import com.example.data.model.StockBadgeStatus
import com.example.data.model.ValidationIssue
import com.example.data.model.WebsiteVisibility
import com.example.util.CatalogPolicyValidator
import com.example.util.CatalogSearchEngine
import com.example.util.CurrencyMath
import com.example.util.NetworkMonitor
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
class Phase2CatalogueViewModel(
    private val repository: BajrangPhase2CatalogueRepository,
    networkMonitor: NetworkMonitor?
) : ViewModel() {

    private val _businessId = MutableStateFlow<String?>(null)
    private val _filterState = MutableStateFlow(CatalogFilterState())
    val filterState: StateFlow<CatalogFilterState> = _filterState.asStateFlow()

    private val _selectedProductIds = MutableStateFlow<Set<String>>(emptySet())
    val selectedProductIds: StateFlow<Set<String>> = _selectedProductIds.asStateFlow()

    private val _editingProduct = MutableStateFlow<CatalogProduct?>(null)
    val editingProduct: StateFlow<CatalogProduct?> = _editingProduct.asStateFlow()

    private val _isMutating = MutableStateFlow(false)
    val isMutating: StateFlow<Boolean> = _isMutating.asStateFlow()

    private val _actionMessage = MutableStateFlow<String?>(null)
    val actionMessage: StateFlow<String?> = _actionMessage.asStateFlow()

    private val _versionConflictMessage = MutableStateFlow<String?>(null)
    val versionConflictMessage: StateFlow<String?> = _versionConflictMessage.asStateFlow()

    private val _lastBulkReport = MutableStateFlow<BulkOperationReport?>(null)
    val lastBulkReport: StateFlow<BulkOperationReport?> = _lastBulkReport.asStateFlow()

    val isOnline: StateFlow<Boolean> = (networkMonitor?.observeIsOnline() ?: flowOf(true))
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), true)

    val catalogState: StateFlow<Phase2CatalogState> = _businessId
        .flatMapLatest { bizId ->
            if (bizId.isNullOrBlank()) {
                flowOf(Phase2CatalogState(isLoading = false))
            } else {
                combine(
                    repository.observeCategories(bizId),
                    repository.observeProducts(bizId),
                    repository.observeProductMedia(bizId),
                    repository.observeInventoryMovements(bizId),
                    repository.observePriceHistory(bizId)
                ) { cats, prods, media, moves, prices ->
                    Phase2CatalogState(
                        categories = cats,
                        products = prods,
                        mediaAssets = media,
                        inventoryMovements = moves,
                        priceHistory = prices,
                        isLoading = false,
                        errorMessage = null
                    )
                }.catch { err ->
                    if (err is CancellationException) throw err
                    Log.w(TAG, "Error observing Phase 2 catalogue", err)
                    emit(
                        Phase2CatalogState(
                            isLoading = false,
                            errorMessage = err.localizedMessage ?: "Failed to sync catalogue data."
                        )
                    )
                }
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = Phase2CatalogState(isLoading = true)
        )

    val metrics: StateFlow<DashboardCatalogMetrics> = catalogState
        .map { state -> computeMetrics(state.products, state.categories) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), DashboardCatalogMetrics())

    private val debouncedQuery = _filterState
        .map { it.query }
        .debounce(250L)

    val filteredProducts: StateFlow<List<CatalogProduct>> = combine(
        catalogState,
        _filterState,
        debouncedQuery
    ) { state, filter, query ->
        applyFilterAndSort(state.products, filter.copy(query = query))
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyList())

    val validationIssues: StateFlow<List<ValidationIssue>> = catalogState
        .map { state ->
            val catsById = state.categories.associateBy { it.id }
            state.products
                .filter { it.publicationStatusEnum != PublicationStatus.ARCHIVED }
                .map { CatalogPolicyValidator.validateProductForValidationScreen(it, catsById) }
                .filter { it.hasAnyIssue }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyList())

    fun bindBusiness(businessId: String) {
        if (businessId.isNotBlank() && _businessId.value != businessId) {
            _businessId.value = businessId
        }
    }

    fun clearMessage() {
        _actionMessage.value = null
    }

    fun clearConflictMessage() {
        _versionConflictMessage.value = null
    }

    fun clearBulkReport() {
        _lastBulkReport.value = null
    }

    fun updateFilter(transform: (CatalogFilterState) -> CatalogFilterState) {
        _filterState.value = transform(_filterState.value)
    }

    fun resetFilters() {
        _filterState.value = CatalogFilterState()
    }

    fun openProductInEditor(product: CatalogProduct?) {
        _editingProduct.value = product
    }

    fun duplicateProductIntoEditor(source: CatalogProduct) {
        val nextSku = "${source.sku}-COPY"
        _editingProduct.value = source.copy(
            id = "",
            sku = nextSku,
            slug = "",
            nameEn = "${source.nameEn} (Copy)",
            publicationStatus = PublicationStatus.DRAFT.wireValue,
            websiteVisibility = WebsiteVisibility.HIDDEN.wireValue,
            version = 1L
        )
    }

    fun toggleProductSelection(productId: String) {
        val curr = _selectedProductIds.value.toMutableSet()
        if (!curr.add(productId)) curr.remove(productId)
        _selectedProductIds.value = curr
    }

    fun selectProducts(productIds: List<String>) {
        _selectedProductIds.value = _selectedProductIds.value + productIds
    }

    fun clearSelection() {
        _selectedProductIds.value = emptySet()
    }

    fun seed109Catalog(workspace: Phase1Workspace, onDone: (Seed109Result) -> Unit = {}) {
        if (!workspace.effectivePermissions.contains(PermissionKey.CATALOG_IMPORT) &&
            !workspace.effectivePermissions.contains(PermissionKey.CATALOG_PRODUCTS_CREATE)
        ) {
            _actionMessage.value = "Permission denied: you cannot import catalogue entries."
            return
        }
        if (!isOnline.value) {
            _actionMessage.value = "Connect to the internet to seed the 109 produce catalog items to Firestore."
            return
        }
        runMutation("109 produce items synced cleanly.") {
            val res = repository.seed109CatalogAndCategories(
                businessId = workspace.business.id,
                actorProfile = workspace.currentProfile,
                actorRole = workspace.currentRole
            )
            res.map { r ->
                onDone(r)
                "Synced ${r.categoriesCreated} categories & ${r.productsCreated} catalog items (${r.productsSkippedExisting} already configured)."
            }
        }
    }

    fun saveProduct(
        workspace: Phase1Workspace,
        product: CatalogProduct,
        priceChangeReason: String,
        onSaved: (String) -> Unit
    ) {
        val isCreate = product.id.isBlank()
        val perms = workspace.effectivePermissions
        if (isCreate && !perms.contains(PermissionKey.CATALOG_PRODUCTS_CREATE)) {
            _actionMessage.value = "Permission denied: cannot create products."
            return
        }
        if (!isCreate && !perms.contains(PermissionKey.CATALOG_PRODUCTS_UPDATE) &&
            !perms.contains(PermissionKey.CATALOG_PRODUCTS_PUBLISH)
        ) {
            _actionMessage.value = "Permission denied: cannot modify products."
            return
        }
        if (product.publicationStatusEnum == PublicationStatus.PUBLISHED && !perms.contains(PermissionKey.CATALOG_PRODUCTS_PUBLISH)) {
            _actionMessage.value = "Permission denied: cannot publish products to website."
            return
        }
        if ((product.publicationStatusEnum == PublicationStatus.PUBLISHED || product.minSellingPricePaise > 0L) && !isOnline.value) {
            _actionMessage.value = "Online connection required before publishing or saving verified pricing."
            return
        }

        val state = catalogState.value
        val catsById = state.categories.associateBy { it.id }
        val expectedVersion = if (isCreate) null else product.version

        runMutation("Product saved.") {
            val res = repository.saveProduct(
                businessId = workspace.business.id,
                draftOrEdited = product,
                expectedVersion = expectedVersion,
                categoriesById = catsById,
                existingProducts = state.products,
                priceChangeReason = priceChangeReason,
                actorProfile = workspace.currentProfile,
                actorRole = workspace.currentRole,
                actorPermissions = workspace.effectivePermissions
            )
            res.onFailure { err ->
                if (err is VersionConflictException) {
                    _versionConflictMessage.value = err.message
                }
            }.map { savedId ->
                onSaved(savedId)
                if (product.publicationStatusEnum == PublicationStatus.PUBLISHED) {
                    "Product saved & published to shared store catalog."
                } else {
                    "Product saved as ${product.publicationStatusEnum.label}."
                }
            }
        }
    }

    fun saveCategory(
        workspace: Phase1Workspace,
        category: ProductCategory,
        onSaved: (String) -> Unit = {}
    ) {
        if (!workspace.effectivePermissions.contains(PermissionKey.CATALOG_CATEGORIES_MANAGE)) {
            _actionMessage.value = "Permission denied: cannot manage categories."
            return
        }
        runMutation("Category saved.") {
            val res = repository.saveCategory(
                businessId = workspace.business.id,
                category = category,
                existingProducts = catalogState.value.products,
                actorProfile = workspace.currentProfile,
                actorRole = workspace.currentRole
            )
            res.map { catId ->
                onSaved(catId)
                "Category '${category.nameEn}' updated."
            }
        }
    }

    fun reorderCategories(workspace: Phase1Workspace, ordered: List<ProductCategory>) {
        if (!workspace.effectivePermissions.contains(PermissionKey.CATALOG_CATEGORIES_MANAGE)) {
            _actionMessage.value = "Permission denied: cannot reorder categories."
            return
        }
        runMutation("Category order updated.") {
            repository.reorderCategories(
                businessId = workspace.business.id,
                orderedCategories = ordered,
                actorProfile = workspace.currentProfile,
                actorRole = workspace.currentRole
            ).map { "Category display order saved." }
        }
    }

    fun deleteCategorySafely(
        workspace: Phase1Workspace,
        category: ProductCategory,
        targetReassignCategory: ProductCategory?,
        onDeleted: () -> Unit = {}
    ) {
        if (!workspace.effectivePermissions.contains(PermissionKey.CATALOG_CATEGORIES_MANAGE)) {
            _actionMessage.value = "Permission denied: cannot delete categories."
            return
        }
        runMutation("Category removed.") {
            repository.reassignAndDeleteCategory(
                businessId = workspace.business.id,
                categoryToDelete = category,
                targetCategory = targetReassignCategory,
                allProducts = catalogState.value.products,
                actorProfile = workspace.currentProfile,
                actorRole = workspace.currentRole
            ).map {
                onDeleted()
                "Category '${category.nameEn}' safely deleted."
            }
        }
    }

    fun adjustStock(
        workspace: Phase1Workspace,
        productId: String,
        movementType: MovementType,
        quantityInput: Double,
        reason: String,
        onSuccess: () -> Unit = {}
    ) {
        if (!workspace.effectivePermissions.contains(PermissionKey.CATALOG_INVENTORY_ADJUST)) {
            _actionMessage.value = "Permission denied: cannot adjust stock quantities."
            return
        }
        if (!isOnline.value) {
            _actionMessage.value = "Online connection required before posting inventory stock adjustments."
            return
        }
        val catsById = catalogState.value.categories.associateBy { it.id }
        runMutation("Stock adjusted.") {
            repository.adjustProductStock(
                businessId = workspace.business.id,
                productId = productId,
                movementType = movementType,
                quantityInput = quantityInput,
                reason = reason,
                categoriesById = catsById,
                actorProfile = workspace.currentProfile,
                actorRole = workspace.currentRole
            ).map {
                onSuccess()
                "Inventory ledger updated (${movementType.label})."
            }
        }
    }

    fun computeBulkPricePreview(
        targetProducts: List<CatalogProduct>,
        mode: BulkPriceMode,
        operandInput: String
    ): List<BulkPricePreviewRow> {
        val rows = mutableListOf<BulkPricePreviewRow>()
        targetProducts.forEach { prod ->
            prod.saleOptions.filter { it.active }.forEach { opt ->
                val newSelling = CurrencyMath.applyBulkPriceAdjustment(opt.sellingPricePaise, mode, operandInput)
                if (newSelling != null && newSelling != opt.sellingPricePaise) {
                    rows += BulkPricePreviewRow(
                        productId = prod.id,
                        sku = prod.sku,
                        productName = prod.nameEn.ifBlank { prod.canonicalName },
                        optionId = opt.id,
                        optionName = opt.optionName,
                        oldSellingPricePaise = opt.sellingPricePaise,
                        newSellingPricePaise = newSelling,
                        oldRegularPricePaise = opt.regularPricePaise,
                        newRegularPricePaise = opt.regularPricePaise
                    )
                }
            }
        }
        return rows
    }

    fun executeBulkPriceUpdate(
        workspace: Phase1Workspace,
        targetProducts: List<CatalogProduct>,
        mode: BulkPriceMode,
        operandInput: String,
        reason: String,
        onDone: () -> Unit = {}
    ) {
        if (!workspace.effectivePermissions.contains(PermissionKey.CATALOG_PRICES_UPDATE)) {
            _actionMessage.value = "Permission denied: cannot update product prices."
            return
        }
        if (!isOnline.value) {
            _actionMessage.value = "Online connection required before running bulk price updates."
            return
        }
        val catsById = catalogState.value.categories.associateBy { it.id }
        runMutation("Bulk price update complete.") {
            repository.applyBulkPriceUpdate(
                businessId = workspace.business.id,
                targetProducts = targetProducts,
                mode = mode,
                operandInput = operandInput,
                reason = reason,
                categoriesById = catsById,
                actorProfile = workspace.currentProfile,
                actorRole = workspace.currentRole
            ).map { report ->
                _lastBulkReport.value = report
                onDone()
                "Updated prices for ${report.succeededCount} product(s). Skipped: ${report.skippedOrFailedCount}."
            }
        }
    }

    fun executeBulkCatalogAction(
        workspace: Phase1Workspace,
        targetProducts: List<CatalogProduct>,
        newPublicationStatus: PublicationStatus? = null,
        newVisibility: WebsiteVisibility? = null,
        newCategoryId: String? = null,
        newFeatured: Boolean? = null,
        onDone: () -> Unit = {}
    ) {
        val perms = workspace.effectivePermissions
        if (newPublicationStatus == PublicationStatus.PUBLISHED && !perms.contains(PermissionKey.CATALOG_PRODUCTS_PUBLISH)) {
            _actionMessage.value = "Permission denied: cannot publish products."
            return
        }
        if (newPublicationStatus == PublicationStatus.ARCHIVED && !perms.contains(PermissionKey.CATALOG_PRODUCTS_ARCHIVE)) {
            _actionMessage.value = "Permission denied: cannot archive products."
            return
        }
        if (!isOnline.value && (newPublicationStatus == PublicationStatus.PUBLISHED || newVisibility == WebsiteVisibility.VISIBLE)) {
            _actionMessage.value = "Online connection required before publishing or showing products on the website."
            return
        }
        val catsById = catalogState.value.categories.associateBy { it.id }
        runMutation("Bulk catalogue action completed.") {
            repository.applyBulkStatusOrCategoryUpdate(
                businessId = workspace.business.id,
                targetProducts = targetProducts,
                categoriesById = catsById,
                newPublicationStatus = newPublicationStatus,
                newVisibility = newVisibility,
                newCategoryId = newCategoryId,
                newFeatured = newFeatured,
                actorProfile = workspace.currentProfile,
                actorRole = workspace.currentRole
            ).map { report ->
                _lastBulkReport.value = report
                _selectedProductIds.value = emptySet()
                onDone()
                "Applied to ${report.succeededCount} item(s). Skipped: ${report.skippedOrFailedCount}."
            }
        }
    }

    fun uploadMedia(
        workspace: Phase1Workspace,
        productId: String,
        dataUri: String,
        mediaType: String,
        fileSizeBytes: Int,
        altText: String,
        isPrimary: Boolean,
        onUploaded: (ProductMediaAsset) -> Unit
    ) {
        if (!workspace.effectivePermissions.contains(PermissionKey.CATALOG_MEDIA_MANAGE)) {
            _actionMessage.value = "Permission denied: cannot upload product media."
            return
        }
        runMutation("Image uploaded.") {
            repository.uploadProductMediaAsset(
                businessId = workspace.business.id,
                productId = productId,
                dataUri = dataUri,
                mediaType = mediaType,
                fileSizeBytes = fileSizeBytes,
                altText = altText,
                isPrimary = isPrimary,
                actorProfile = workspace.currentProfile,
                actorRole = workspace.currentRole
            ).map { asset ->
                onUploaded(asset)
                "Image saved to shared Media Library."
            }
        }
    }

    fun deleteMediaSafely(
        workspace: Phase1Workspace,
        asset: ProductMediaAsset,
        onDeleted: () -> Unit = {}
    ) {
        if (!workspace.effectivePermissions.contains(PermissionKey.CATALOG_MEDIA_MANAGE)) {
            _actionMessage.value = "Permission denied: cannot delete product media."
            return
        }
        runMutation("Image deleted.") {
            repository.deleteMediaAssetSafely(
                businessId = workspace.business.id,
                asset = asset,
                allProducts = catalogState.value.products,
                actorProfile = workspace.currentProfile,
                actorRole = workspace.currentRole
            ).map {
                onDeleted()
                "Media asset removed."
            }
        }
    }

    fun executeCsvImport(
        workspace: Phase1Workspace,
        rows: List<CsvImportPreviewRow>,
        mode: CsvImportMode,
        onDone: () -> Unit = {}
    ) {
        if (!workspace.effectivePermissions.contains(PermissionKey.CATALOG_IMPORT)) {
            _actionMessage.value = "Permission denied: CSV bulk import permission required."
            return
        }
        if (!isOnline.value) {
            _actionMessage.value = "Online connection required before running CSV bulk import."
            return
        }
        val state = catalogState.value
        runMutation("CSV import complete.") {
            repository.executeCsvImport(
                businessId = workspace.business.id,
                rows = rows,
                mode = mode,
                categories = state.categories,
                existingProducts = state.products,
                actorProfile = workspace.currentProfile,
                actorRole = workspace.currentRole,
                actorPermissions = workspace.effectivePermissions
            ).map { report ->
                _lastBulkReport.value = report
                onDone()
                "CSV imported: ${report.succeededCount} row(s) saved, ${report.skippedOrFailedCount} skipped."
            }
        }
    }

    private fun runMutation(defaultSuccess: String, block: suspend () -> Result<String>) {
        if (_isMutating.value) return
        viewModelScope.launch {
            _isMutating.value = true
            try {
                val res = block()
                res.onSuccess { msg ->
                    _actionMessage.value = msg.ifBlank { defaultSuccess }
                }.onFailure { err ->
                    _actionMessage.value = err.localizedMessage ?: "Catalogue operation failed."
                }
            } finally {
                _isMutating.value = false
            }
        }
    }

    companion object {
        private const val TAG = "Phase2CatalogueVM"

        fun computeMetrics(
            products: List<CatalogProduct>,
            categories: List<ProductCategory>,
            nowMs: Long = System.currentTimeMillis()
        ): DashboardCatalogMetrics {
            val cutoff24hMs = nowMs - 24L * 60L * 60L * 1000L
            val nonArchived = products.filter { it.publicationStatusEnum != PublicationStatus.ARCHIVED }
            return DashboardCatalogMetrics(
                totalProducts = products.size,
                activeProducts = nonArchived.count { it.active },
                draftProducts = products.count { it.publicationStatusEnum == PublicationStatus.DRAFT },
                publishedProducts = products.count { it.publicationStatusEnum == PublicationStatus.PUBLISHED },
                hiddenProducts = products.count {
                    it.publicationStatusEnum != PublicationStatus.ARCHIVED &&
                        it.websiteVisibilityEnum == WebsiteVisibility.HIDDEN
                },
                archivedProducts = products.count { it.publicationStatusEnum == PublicationStatus.ARCHIVED },
                featuredProducts = nonArchived.count { it.featured },
                totalCategories = categories.size,
                productsWithoutImages = nonArchived.count { it.primaryImageDataUri.trim().length < 10 },
                productsWithoutPrices = nonArchived.count { it.minSellingPricePaise <= 0L },
                productsRequiringReview = nonArchived.count { it.needsReview },
                inStockProducts = nonArchived.count {
                    CatalogPolicyValidator.computeStockBadge(it) == StockBadgeStatus.IN_STOCK
                },
                lowStockProducts = nonArchived.count {
                    CatalogPolicyValidator.computeStockBadge(it) == StockBadgeStatus.LOW_STOCK
                },
                outOfStockProducts = nonArchived.count {
                    CatalogPolicyValidator.computeStockBadge(it) == StockBadgeStatus.OUT_OF_STOCK
                },
                updatedLast24hProducts = products.count {
                    val ms = (it.updatedAt?.seconds ?: 0L) * 1000L
                    ms >= cutoff24hMs
                }
            )
        }

        fun applyFilterAndSort(
            products: List<CatalogProduct>,
            filter: CatalogFilterState,
            nowMs: Long = System.currentTimeMillis()
        ): List<CatalogProduct> {
            val cutoff24hMs = nowMs - 24L * 60L * 60L * 1000L
            val filtered = products.filter { p ->
                val matchesQuery = CatalogSearchEngine.matchesQuery(p, filter.query)
                val matchesCat = filter.categoryId == null || p.categoryId == filter.categoryId
                val matchesSubcat = filter.subcategoryId == null || p.subcategoryId == filter.subcategoryId
                val matchesType = filter.productType == null || p.productTypeEnum == filter.productType
                val matchesPub = filter.publicationStatus == null || p.publicationStatusEnum == filter.publicationStatus
                val matchesVis = filter.websiteVisibility == null || p.websiteVisibilityEnum == filter.websiteVisibility
                val matchesStock = filter.stockStatus == null || CatalogPolicyValidator.computeStockBadge(p) == filter.stockStatus
                val matchesImg = !filter.missingImageOnly || p.primaryImageDataUri.trim().length < 10
                val matchesTrans = !filter.missingTranslationOnly || p.nameGu.isBlank() || p.nameHi.isBlank()
                val matchesPrice = !filter.missingPriceOnly || p.minSellingPricePaise <= 0L
                val matchesReview = !filter.needsReviewOnly || p.needsReview
                val matchesFeat = !filter.featuredOnly || p.featured
                val matchesRecent = !filter.recentlyUpdatedOnly || ((p.updatedAt?.seconds ?: 0L) * 1000L) >= cutoff24hMs

                matchesQuery && matchesCat && matchesSubcat && matchesType &&
                    matchesPub && matchesVis && matchesStock && matchesImg &&
                    matchesTrans && matchesPrice && matchesReview && matchesFeat && matchesRecent
            }

            return when (filter.sortBy) {
                CatalogSortOption.RECENTLY_UPDATED -> filtered.sortedByDescending { it.updatedAt?.seconds ?: 0L }
                CatalogSortOption.RECENTLY_ADDED -> filtered.sortedByDescending { it.createdAt?.seconds ?: 0L }
                CatalogSortOption.NAME_ASC -> filtered.sortedBy { it.nameEn.ifBlank { it.canonicalName }.lowercase() }
                CatalogSortOption.NAME_DESC -> filtered.sortedByDescending { it.nameEn.ifBlank { it.canonicalName }.lowercase() }
                CatalogSortOption.PRICE_LOW_HIGH -> filtered.sortedBy {
                    if (it.minSellingPricePaise <= 0L) Long.MAX_VALUE else it.minSellingPricePaise
                }
                CatalogSortOption.PRICE_HIGH_LOW -> filtered.sortedByDescending { it.minSellingPricePaise }
                CatalogSortOption.STOCK_LOW_HIGH -> filtered.sortedBy { it.availableQuantity }
                CatalogSortOption.STOCK_HIGH_LOW -> filtered.sortedByDescending { it.availableQuantity }
                CatalogSortOption.DISPLAY_ORDER -> filtered.sortedWith(
                    compareBy<CatalogProduct> { it.sortOrder }.thenBy { it.originalCatalogueNumber }
                )
            }
        }
    }
}
