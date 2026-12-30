package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.PropertyName
import com.google.firebase.firestore.ServerTimestamp

enum class ProductType(val wireValue: String, val label: String) {
    VEGETABLE("VEGETABLE", "Vegetable"),
    FRUIT("FRUIT", "Fruit"),
    LEAFY("LEAFY", "Leafy Vegetable"),
    ROOT("ROOT", "Root Vegetable"),
    SEASONAL("SEASONAL", "Seasonal Produce"),
    EXOTIC("EXOTIC", "Exotic Produce"),
    PACKAGED("PACKAGED", "Packaged Product"),
    OTHER("OTHER", "Other Produce");

    companion object {
        fun fromWire(raw: String?): ProductType =
            entries.firstOrNull { it.wireValue == raw } ?: VEGETABLE
    }
}

enum class PublicationStatus(val wireValue: String, val label: String) {
    DRAFT("DRAFT", "Draft"),
    PUBLISHED("PUBLISHED", "Published"),
    ARCHIVED("ARCHIVED", "Archived");

    companion object {
        fun fromWire(raw: String?): PublicationStatus =
            entries.firstOrNull { it.wireValue == raw } ?: DRAFT
    }
}

enum class WebsiteVisibility(val wireValue: String, val label: String) {
    VISIBLE("VISIBLE", "Visible"),
    HIDDEN("HIDDEN", "Hidden"),
    SCHEDULED("SCHEDULED", "Scheduled");

    companion object {
        fun fromWire(raw: String?): WebsiteVisibility =
            entries.firstOrNull { it.wireValue == raw } ?: HIDDEN
    }
}

enum class CategoryVisibility(val wireValue: String, val label: String) {
    VISIBLE("VISIBLE", "Visible on Website"),
    HIDDEN("HIDDEN", "Hidden from Website");

    companion object {
        fun fromWire(raw: String?): CategoryVisibility =
            entries.firstOrNull { it.wireValue == raw } ?: VISIBLE
    }
}

enum class StockUnit(val wireCode: String, val label: String, val defaultConversionToBase: Double = 1.0) {
    KG("kg", "Kilogram (kg)", 1.0),
    G("g", "Gram (g)", 0.001),
    G_500("500 g", "Half kg (500 g)", 0.5),
    G_250("250 g", "Quarter kg (250 g)", 0.25),
    ML("ml", "Millilitre (ml)", 0.001),
    PIECE("piece", "Piece", 1.0),
    BUNCH("bunch", "Bunch", 1.0),
    PACKET("packet", "Packet", 1.0),
    DOZEN("dozen", "Dozen (12 pcs)", 12.0),
    BOX("box", "Box", 1.0),
    OTHER("other", "Other", 1.0);

    companion object {
        fun fromWire(raw: String?): StockUnit {
            val cleaned = raw?.trim()?.lowercase() ?: return KG
            return entries.firstOrNull { it.wireCode.lowercase() == cleaned || it.name.lowercase() == cleaned } ?: OTHER
        }
    }
}

enum class MovementType(val wireValue: String, val label: String, val isOutgoing: Boolean = false) {
    INITIAL_STOCK("INITIAL_STOCK", "Initial Stock"),
    STOCK_ADDITION("STOCK_ADDITION", "Incoming Stock (+)"),
    STOCK_REDUCTION("STOCK_REDUCTION", "Stock Reduction (-)", true),
    CORRECTION("CORRECTION", "Physical Correction (=)"),
    DAMAGED_GOODS("DAMAGED_GOODS", "Damaged Produce (-)", true),
    EXPIRED_GOODS("EXPIRED_GOODS", "Expired Produce (-)", true),
    RECONCILIATION("RECONCILIATION", "Stock Reconciliation (=)"),
    ORDER_COMMITMENT("ORDER_COMMITMENT", "Order Stock Commitment (-)", true),
    ORDER_RESTOCK("ORDER_RESTOCK", "Order Cancel / Restock (+)");

    companion object {
        fun fromWire(raw: String?): MovementType =
            entries.firstOrNull { it.wireValue == raw } ?: CORRECTION
    }
}

enum class StockBadgeStatus(val label: String) {
    IN_STOCK("In Stock"),
    LOW_STOCK("Low Stock"),
    OUT_OF_STOCK("Out of Stock"),
    TRACKING_DISABLED("Not Tracked")
}

enum class BulkPriceMode(val label: String) {
    INCREASE_PERCENT("Increase by %"),
    DECREASE_PERCENT("Decrease by %"),
    ADD_FIXED_RUPEES("Add Fixed ₹"),
    SET_FIXED_RUPEES("Set Exact ₹")
}

enum class CatalogSortOption(val label: String) {
    RECENTLY_UPDATED("Recently Updated"),
    RECENTLY_ADDED("Recently Added"),
    NAME_ASC("Name A–Z"),
    NAME_DESC("Name Z–A"),
    PRICE_LOW_HIGH("Lowest Price"),
    PRICE_HIGH_LOW("Highest Price"),
    STOCK_LOW_HIGH("Lowest Stock"),
    STOCK_HIGH_LOW("Highest Stock"),
    DISPLAY_ORDER("Display Order")
}

enum class CsvImportMode(val label: String) {
    CREATE_NEW_ONLY("Create New Only (Skip Existing SKU)"),
    UPDATE_MATCHING("Update Matching SKU Only"),
    CREATE_AND_UPDATE("Create New & Update Matching"),
    IMPORT_AS_DRAFTS("Import All as Drafts")
}

@Keep
@IgnoreExtraProperties
data class SaleOption(
    val id: String = "",
    val optionName: String = "1 kg",
    val unitCode: String = "kg",
    val baseUnitConversion: Double = 1.0,
    val quantityStep: Double = 1.0,
    val minimumSaleQty: Double = 1.0,
    val maximumSaleQty: Double = 25.0,
    val regularPricePaise: Long = 0L,
    val sellingPricePaise: Long = 0L,
    val promoPricePaise: Long = 0L,
    val promoStartMs: Long = 0L,
    val promoEndMs: Long = 0L,
    @get:PropertyName("isDefault")
    @PropertyName("isDefault")
    val defaultOption: Boolean = false,
    @get:PropertyName("isActive")
    @PropertyName("isActive")
    val active: Boolean = true
) {
    fun toFirestoreMap(): Map<String, Any> = mapOf(
        "id" to id,
        "optionName" to optionName.take(60),
        "unitCode" to unitCode.take(30),
        "baseUnitConversion" to baseUnitConversion,
        "quantityStep" to quantityStep,
        "minimumSaleQty" to minimumSaleQty,
        "maximumSaleQty" to maximumSaleQty,
        "regularPricePaise" to regularPricePaise.coerceAtLeast(0L),
        "sellingPricePaise" to sellingPricePaise.coerceAtLeast(0L),
        "promoPricePaise" to promoPricePaise.coerceAtLeast(0L),
        "promoStartMs" to promoStartMs.coerceAtLeast(0L),
        "promoEndMs" to promoEndMs.coerceAtLeast(0L),
        "isDefault" to defaultOption,
        "isActive" to active
    )
}

@Keep
@IgnoreExtraProperties
data class ProductCategory(
    @DocumentId val id: String = "",
    val businessId: String = "",
    val parentCategoryId: String = "",
    val nameEn: String = "",
    val nameGu: String = "",
    val nameHi: String = "",
    val slug: String = "",
    val description: String = "",
    val imageUrl: String = "",
    val iconName: String = "eco",
    val displayOrder: Int = 0,
    @get:PropertyName("isActive")
    @PropertyName("isActive")
    val active: Boolean = true,
    @get:PropertyName("isFeatured")
    @PropertyName("isFeatured")
    val featured: Boolean = false,
    val websiteVisibility: String = CategoryVisibility.VISIBLE.wireValue,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val visibilityEnum: CategoryVisibility get() = CategoryVisibility.fromWire(websiteVisibility)
}

@Keep
@IgnoreExtraProperties
data class CatalogProduct(
    @DocumentId val id: String = "",
    val businessId: String = "",
    val sku: String = "",
    val slug: String = "",
    val originalCatalogueNumber: Int = 0,
    val catalogueSourceName: String = "",
    val canonicalName: String = "",
    val brand: String = "",
    val productType: String = ProductType.VEGETABLE.wireValue,
    val categoryId: String = "",
    val subcategoryId: String = "",
    val nameEn: String = "",
    val nameGu: String = "",
    val nameHi: String = "",
    val shortDescEn: String = "",
    val shortDescGu: String = "",
    val shortDescHi: String = "",
    val fullDescEn: String = "",
    val fullDescGu: String = "",
    val fullDescHi: String = "",
    val searchAliases: List<String> = emptyList(),
    val normalizedSearchTokens: List<String> = emptyList(),
    val baseStockUnit: String = "kg",
    val saleOptions: List<SaleOption> = emptyList(),
    val minSellingPricePaise: Long = 0L,
    val trackInventory: Boolean = true,
    val allowBackorder: Boolean = false,
    val onHandQuantity: Double = 0.0,
    val reservedQuantity: Double = 0.0,
    val availableQuantity: Double = 0.0,
    val lowStockThreshold: Double = 5.0,
    val lastStockAdjustedAt: Timestamp? = null,
    @get:PropertyName("isFeatured")
    @PropertyName("isFeatured")
    val featured: Boolean = false,
    @get:PropertyName("isActive")
    @PropertyName("isActive")
    val active: Boolean = true,
    val needsReview: Boolean = false,
    val reviewNote: String = "",
    val publicationStatus: String = PublicationStatus.DRAFT.wireValue,
    val websiteVisibility: String = WebsiteVisibility.HIDDEN.wireValue,
    val visibleFromMs: Long = 0L,
    val visibleUntilMs: Long = 0L,
    val sortOrder: Int = 0,
    val version: Long = 1L,
    val primaryImageId: String = "",
    val primaryImageDataUri: String = "",
    val galleryMediaIds: List<String> = emptyList(),
    val createdBy: String = "",
    val updatedBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
    val archivedAt: Timestamp? = null
) {
    val productTypeEnum: ProductType get() = ProductType.fromWire(productType)
    val publicationStatusEnum: PublicationStatus get() = PublicationStatus.fromWire(publicationStatus)
    val websiteVisibilityEnum: WebsiteVisibility get() = WebsiteVisibility.fromWire(websiteVisibility)
    val defaultSaleOption: SaleOption?
        get() = saleOptions.firstOrNull { it.defaultOption && it.active }
            ?: saleOptions.firstOrNull { it.active }
            ?: saleOptions.firstOrNull()
}

@Keep
@IgnoreExtraProperties
data class ProductMediaAsset(
    @DocumentId val id: String = "",
    val businessId: String = "",
    val productId: String = "",
    val linkedProductIds: List<String> = emptyList(),
    val storagePath: String = "",
    val dataUri: String = "",
    val mediaType: String = "image/jpeg",
    val fileSizeBytes: Int = 0,
    val displayOrder: Int = 0,
    val altText: String = "",
    @get:PropertyName("isPrimary")
    @PropertyName("isPrimary")
    val primaryImage: Boolean = false,
    val uploadedBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class InventoryMovement(
    @DocumentId val id: String = "",
    val businessId: String = "",
    val productId: String = "",
    val productName: String = "",
    val sku: String = "",
    val movementType: String = MovementType.CORRECTION.wireValue,
    val quantityDelta: Double = 0.0,
    val previousQuantity: Double = 0.0,
    val resultingQuantity: Double = 0.0,
    val stockUnit: String = "kg",
    val adjustmentReason: String = "",
    val referenceId: String = "",
    val performedBy: String = "",
    val performedByName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    val movementTypeEnum: MovementType get() = MovementType.fromWire(movementType)
}

@Keep
@IgnoreExtraProperties
data class PriceHistoryEntry(
    @DocumentId val id: String = "",
    val businessId: String = "",
    val productId: String = "",
    val productName: String = "",
    val sku: String = "",
    val saleOptionId: String = "",
    val optionName: String = "",
    val oldRegularPricePaise: Long = 0L,
    val newRegularPricePaise: Long = 0L,
    val oldSellingPricePaise: Long = 0L,
    val newSellingPricePaise: Long = 0L,
    val changeReason: String = "",
    val changedBy: String = "",
    val changedByName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

data class DashboardCatalogMetrics(
    val totalProducts: Int = 0,
    val activeProducts: Int = 0,
    val draftProducts: Int = 0,
    val publishedProducts: Int = 0,
    val hiddenProducts: Int = 0,
    val archivedProducts: Int = 0,
    val featuredProducts: Int = 0,
    val totalCategories: Int = 0,
    val productsWithoutImages: Int = 0,
    val productsWithoutPrices: Int = 0,
    val productsRequiringReview: Int = 0,
    val inStockProducts: Int = 0,
    val lowStockProducts: Int = 0,
    val outOfStockProducts: Int = 0,
    val updatedLast24hProducts: Int = 0
)

data class CatalogFilterState(
    val query: String = "",
    val categoryId: String? = null,
    val subcategoryId: String? = null,
    val productType: ProductType? = null,
    val publicationStatus: PublicationStatus? = null,
    val websiteVisibility: WebsiteVisibility? = null,
    val stockStatus: StockBadgeStatus? = null,
    val missingImageOnly: Boolean = false,
    val missingTranslationOnly: Boolean = false,
    val missingPriceOnly: Boolean = false,
    val needsReviewOnly: Boolean = false,
    val featuredOnly: Boolean = false,
    val recentlyUpdatedOnly: Boolean = false,
    val sortBy: CatalogSortOption = CatalogSortOption.RECENTLY_UPDATED,
    val pageSize: Int = 25,
    val currentPage: Int = 0
)

data class BulkPricePreviewRow(
    val productId: String,
    val sku: String,
    val productName: String,
    val optionId: String,
    val optionName: String,
    val oldSellingPricePaise: Long,
    val newSellingPricePaise: Long,
    val oldRegularPricePaise: Long,
    val newRegularPricePaise: Long
)

data class CsvImportPreviewRow(
    val rowNumber: Int,
    val sku: String,
    val nameEn: String,
    val nameGu: String,
    val nameHi: String,
    val categoryName: String,
    val unitCode: String,
    val sellingPricePaise: Long,
    val openingStock: Double,
    val matchedExistingProductId: String? = null,
    val error: String? = null
)

data class ValidationIssue(
    val product: CatalogProduct,
    val missingEnName: Boolean,
    val missingGuName: Boolean,
    val missingCategoryOrInactive: Boolean,
    val missingPrice: Boolean,
    val missingImage: Boolean,
    val flaggedForReview: Boolean,
    val hiddenCategoryConflict: Boolean
) {
    val hasAnyIssue: Boolean
        get() = missingEnName || missingGuName || missingCategoryOrInactive ||
            missingPrice || missingImage || flaggedForReview || hiddenCategoryConflict
}

data class Phase2CatalogState(
    val categories: List<ProductCategory> = emptyList(),
    val products: List<CatalogProduct> = emptyList(),
    val mediaAssets: List<ProductMediaAsset> = emptyList(),
    val inventoryMovements: List<InventoryMovement> = emptyList(),
    val priceHistory: List<PriceHistoryEntry> = emptyList(),
    val isLoading: Boolean = true,
    val errorMessage: String? = null
)
