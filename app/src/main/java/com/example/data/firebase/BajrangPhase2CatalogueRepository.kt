package com.example.data.firebase

import android.content.Context
import com.example.data.model.AccountStatus
import com.example.data.model.BulkPriceMode
import com.example.data.model.BulkPricePreviewRow
import com.example.data.model.BusinessRole
import com.example.data.model.CatalogProduct
import com.example.data.model.CategoryVisibility
import com.example.data.model.CsvImportMode
import com.example.data.model.CsvImportPreviewRow
import com.example.data.model.InventoryMovement
import com.example.data.model.MembershipStatus
import com.example.data.model.MovementType
import com.example.data.model.PermissionKey
import com.example.data.model.PermissionPolicy
import com.example.data.model.PriceHistoryEntry
import com.example.data.model.ProductCategory
import com.example.data.model.ProductMediaAsset
import com.example.data.model.ProductType
import com.example.data.model.Profile
import com.example.data.model.PublicationStatus
import com.example.data.model.SaleOption
import com.example.data.model.StockUnit
import com.example.data.model.WebsiteVisibility
import com.example.data.seed.CatalogSeed109
import com.example.util.AppSessionManager
import com.example.util.AuditSanitizer
import com.example.util.CatalogPolicyValidator
import com.example.util.CatalogSearchEngine
import com.example.util.CurrencyMath
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class VersionConflictException(
    message: String = "This product was modified by another administrator. Please reload the latest version before saving."
) : IllegalStateException(message)

data class Seed109Result(
    val categoriesCreated: Int,
    val productsCreated: Int,
    val productsSkippedExisting: Int
)

data class BulkOperationReport(
    val succeededCount: Int,
    val skippedOrFailedCount: Int,
    val notes: List<String>
)

class BajrangPhase2CatalogueRepository(
    private val db: FirebaseFirestore,
    private val activeUserIdProvider: () -> String = { AppSessionManager.activeUidOrFallback() }
) {
    constructor(context: Context) : this(
        BajrangPhase1Repository.createConfiguredFirestore(context)
    )

    private fun requireSignedInUid(): String {
        return activeUserIdProvider().takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Session required before accessing catalogue records.")
    }

    private fun businessRef(businessId: String) = db.collection("businesses").document(businessId)

    fun observeCategories(businessId: String): Flow<List<ProductCategory>> = observeCollection(
        path = "businesses/$businessId/categories",
        query = businessRef(businessId).collection("categories")
    ) { docs ->
        docs.mapNotNull { it.toObject(ProductCategory::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .sortedWith(compareBy<ProductCategory> { it.displayOrder }.thenBy { it.nameEn.lowercase() })
    }

    fun observeProducts(businessId: String): Flow<List<CatalogProduct>> = observeCollection(
        path = "businesses/$businessId/products",
        query = businessRef(businessId).collection("products")
    ) { docs ->
        docs.mapNotNull { it.toObject(CatalogProduct::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .sortedWith(compareBy<CatalogProduct> { it.sortOrder }.thenBy { it.originalCatalogueNumber }.thenBy { it.nameEn.lowercase() })
    }

    fun observeProductMedia(businessId: String): Flow<List<ProductMediaAsset>> = observeCollection(
        path = "businesses/$businessId/productMedia",
        query = businessRef(businessId).collection("productMedia")
    ) { docs ->
        docs.mapNotNull { it.toObject(ProductMediaAsset::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .sortedByDescending { it.createdAt?.seconds ?: 0L }
    }

    fun observeInventoryMovements(businessId: String): Flow<List<InventoryMovement>> = observeCollection(
        path = "businesses/$businessId/inventoryMovements",
        query = businessRef(businessId).collection("inventoryMovements")
    ) { docs ->
        docs.mapNotNull { it.toObject(InventoryMovement::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .sortedByDescending { it.createdAt?.seconds ?: 0L }
    }

    fun observePriceHistory(businessId: String): Flow<List<PriceHistoryEntry>> = observeCollection(
        path = "businesses/$businessId/priceHistory",
        query = businessRef(businessId).collection("priceHistory")
    ) { docs ->
        docs.mapNotNull { it.toObject(PriceHistoryEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .sortedByDescending { it.createdAt?.seconds ?: 0L }
    }

    private fun <T> observeCollection(
        path: String,
        query: Query,
        mapper: (List<DocumentSnapshot>) -> List<T>
    ): Flow<List<T>> = flow {
        requireSignedInUid()
        emitAll(
            query.snapshots()
                .map { snapshot -> mapper(snapshot.documents) }
                .catch { error -> unwrapFirestoreFlowError(error, OperationType.LIST, path) }
        )
    }

    private fun unwrapFirestoreFlowError(
        error: Throwable,
        operationType: OperationType,
        path: String
    ): Nothing {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val toLog = firestoreError ?: (error as? Exception)
        if (toLog != null && activeUserIdProvider().isNotBlank()) {
            handleFirestoreError(toLog, operationType, path)
        }
        throw error
    }

    suspend fun seed109CatalogAndCategories(
        businessId: String,
        actorProfile: Profile,
        actorRole: BusinessRole
    ): Result<Seed109Result> {
        val path = "businesses/$businessId/products"
        return try {
            val uid = requireSignedInUid()
            val bizRef = businessRef(businessId)

            val existingCatDocs = bizRef.collection("categories").get().await().documents.associateBy { it.id }
            val existingProdDocs = bizRef.collection("products").get().await().documents
            val existingBySku = existingProdDocs.mapNotNull { snap ->
                val sku = snap.getString("sku")?.uppercase() ?: return@mapNotNull null
                sku to snap
            }.toMap()

            val catBatch = db.batch()
            var categoriesCreated = 0
            CatalogSeed109.starterCategories.forEach { tmpl ->
                val catMap = hashMapOf<String, Any>(
                    "businessId" to businessId,
                    "parentCategoryId" to "",
                    "nameEn" to tmpl.nameEn,
                    "nameGu" to tmpl.nameGu,
                    "nameHi" to tmpl.nameHi,
                    "slug" to tmpl.slug,
                    "description" to tmpl.description,
                    "imageUrl" to "",
                    "iconName" to tmpl.iconName,
                    "displayOrder" to tmpl.displayOrder,
                    "isActive" to true,
                    "isFeatured" to (tmpl.displayOrder <= 4),
                    "websiteVisibility" to CategoryVisibility.VISIBLE.wireValue,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (!existingCatDocs.containsKey(tmpl.id)) {
                    catMap["createdAt"] = FieldValue.serverTimestamp()
                    catBatch.set(bizRef.collection("categories").document(tmpl.id), catMap)
                    catBatch.set(bizRef.collection("publicCategories").document(tmpl.id), catMap)
                    categoriesCreated++
                }
            }
            if (categoriesCreated > 0) {
                catBatch.commit().await()
            }

            var productsCreated = 0
            var skippedExisting = 0

            CatalogSeed109.produce109.chunked(35).forEach { chunk ->
                val batch = db.batch()
                var ops = 0
                chunk.forEach { tmpl ->
                    val existingSnap = existingBySku[tmpl.sku.uppercase()]
                    val existingMinPrice = existingSnap?.getLong("minSellingPricePaise") ?: 0L
                    val existingImg = existingSnap?.getString("primaryImageDataUri").orEmpty()
                    val shouldHydrateExisting = existingSnap != null && (existingMinPrice <= 0L && existingImg.isBlank())

                    if (existingSnap != null && !shouldHydrateExisting) {
                        skippedExisting++
                    } else {
                        val prodId = existingSnap?.id ?: "prod_${tmpl.sku.lowercase().replace("-", "_")}"
                        val unitEnum = StockUnit.fromWire(tmpl.defaultUnitCode)
                        val saleOpts = tmpl.buildSaleOptions()
                        val minSellPrice = saleOpts.filter { it.active && it.sellingPricePaise > 0L }
                            .minOfOrNull { it.sellingPricePaise } ?: tmpl.baseSellingPricePaise
                        val tokens = CatalogSearchEngine.buildNormalizedTokens(
                            nameEn = tmpl.nameEn,
                            nameGu = tmpl.nameGu,
                            nameHi = tmpl.nameHi,
                            sourceName = tmpl.sourceName,
                            sku = tmpl.sku,
                            aliases = tmpl.aliases
                        )
                        val stockQty = tmpl.startingStock
                        val existingVersion = existingSnap?.getLong("version") ?: 0L
                        val product = CatalogProduct(
                            id = prodId,
                            businessId = businessId,
                            sku = tmpl.sku,
                            slug = CatalogSearchEngine.slugify("${tmpl.nameEn}-${tmpl.sku}"),
                            originalCatalogueNumber = tmpl.catalogueNumber,
                            catalogueSourceName = tmpl.sourceName,
                            canonicalName = tmpl.nameEn,
                            brand = "Bajrang Fresh",
                            productType = tmpl.productType.wireValue,
                            categoryId = tmpl.categoryId,
                            subcategoryId = "",
                            nameEn = tmpl.nameEn,
                            nameGu = tmpl.nameGu,
                            nameHi = tmpl.nameHi,
                            shortDescEn = "Fresh ${tmpl.nameEn} handpicked daily at Vastral, Ahmedabad.",
                            shortDescGu = "વસ્ત્રાલ, અમદાવાદમાં દરરોજ તાજા ${tmpl.nameGu}.",
                            shortDescHi = "वस्त्राल, अहमदाबाद में प्रतिदिन ताज़ा ${tmpl.nameHi}.",
                            fullDescEn = "",
                            fullDescGu = "",
                            fullDescHi = "",
                            searchAliases = tmpl.aliases,
                            normalizedSearchTokens = tokens,
                            baseStockUnit = unitEnum.wireCode,
                            saleOptions = saleOpts,
                            minSellingPricePaise = minSellPrice,
                            trackInventory = true,
                            allowBackorder = false,
                            onHandQuantity = stockQty,
                            reservedQuantity = 0.0,
                            availableQuantity = stockQty,
                            lowStockThreshold = tmpl.lowStockThreshold,
                            featured = tmpl.featured,
                            active = true,
                            needsReview = tmpl.needsReview,
                            reviewNote = tmpl.reviewNote,
                            publicationStatus = PublicationStatus.PUBLISHED.wireValue,
                            websiteVisibility = WebsiteVisibility.VISIBLE.wireValue,
                            sortOrder = tmpl.catalogueNumber,
                            version = existingVersion + 1L,
                            primaryImageId = "cdn_${tmpl.sku.lowercase()}",
                            primaryImageDataUri = tmpl.imageUrl,
                            createdBy = uid,
                            updatedBy = uid
                        )
                        val prodMap = productToFirestoreMap(
                            product = product,
                            isCreate = existingSnap == null,
                            actorUid = uid
                        )
                        if (existingSnap == null) {
                            batch.set(bizRef.collection("products").document(prodId), prodMap)
                        } else {
                            batch.update(bizRef.collection("products").document(prodId), prodMap)
                        }
                        batch.set(
                            bizRef.collection("publicCatalog").document(prodId),
                            publicProductMap(product, actorUid = uid)
                        )
                        if (existingSnap == null && stockQty > 0.0) {
                            val movId = "mov_seed_${tmpl.sku.lowercase().replace("-", "_")}"
                            batch.set(
                                bizRef.collection("inventoryMovements").document(movId),
                                mapOf(
                                    "businessId" to businessId,
                                    "productId" to prodId,
                                    "productName" to product.nameEn.take(120),
                                    "sku" to product.sku,
                                    "movementType" to MovementType.INITIAL_STOCK.wireValue,
                                    "quantityDelta" to stockQty,
                                    "previousQuantity" to 0.0,
                                    "resultingQuantity" to stockQty,
                                    "stockUnit" to product.baseStockUnit,
                                    "adjustmentReason" to "Official 109-item opening inventory",
                                    "referenceId" to "",
                                    "performedBy" to uid,
                                    "performedByName" to actorProfile.fullName.ifBlank { actorProfile.operatorUsername }.take(80),
                                    "createdAt" to FieldValue.serverTimestamp()
                                )
                            )
                        }
                        productsCreated++
                        ops++
                    }
                }
                if (ops > 0) {
                    batch.commit().await()
                }
            }

            if (categoriesCreated > 0 || productsCreated > 0) {
                val logBatch = db.batch()
                addAuditLogToBatch(
                    batch = logBatch,
                    businessId = businessId,
                    actorUid = uid,
                    actorProfile = actorProfile,
                    actorRole = actorRole,
                    action = "CATALOGUE_109_SEEDED",
                    entityType = "CATALOGUE",
                    entityId = "seed_109",
                    previousValues = emptyMap(),
                    newValues = mapOf(
                        "categoriesCreated" to categoriesCreated.toString(),
                        "productsCreated" to productsCreated.toString(),
                        "skippedExisting" to skippedExisting.toString()
                    )
                )
                logBatch.commit().await()
            }

            Result.success(Seed109Result(categoriesCreated, productsCreated, skippedExisting))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun saveCategory(
        businessId: String,
        category: ProductCategory,
        existingProducts: List<CatalogProduct>,
        actorProfile: Profile,
        actorRole: BusinessRole
    ): Result<String> {
        val catId = category.id.ifBlank { "cat_${UUID.randomUUID().toString().replace("-", "").take(12)}" }
        val isCreate = category.id.isBlank()
        val path = "businesses/$businessId/categories/$catId"
        return try {
            val uid = requireSignedInUid()
            val bizRef = businessRef(businessId)
            val slug = category.slug.ifBlank { CatalogSearchEngine.slugify(category.nameEn, catId) }
            val catData = hashMapOf<String, Any>(
                "businessId" to businessId,
                "parentCategoryId" to category.parentCategoryId.take(128),
                "nameEn" to category.nameEn.trim().take(80),
                "nameGu" to category.nameGu.trim().take(80),
                "nameHi" to category.nameHi.trim().take(80),
                "slug" to slug.take(90),
                "description" to category.description.trim().take(300),
                "imageUrl" to category.imageUrl.take(350000),
                "iconName" to category.iconName.ifBlank { "eco" }.take(40),
                "displayOrder" to category.displayOrder.coerceAtLeast(0),
                "isActive" to category.active,
                "isFeatured" to category.featured,
                "websiteVisibility" to category.visibilityEnum.wireValue,
                "updatedAt" to FieldValue.serverTimestamp()
            )

            val batch = db.batch()
            val docRef = bizRef.collection("categories").document(catId)
            if (isCreate) {
                catData["createdAt"] = FieldValue.serverTimestamp()
                batch.set(docRef, catData)
            } else {
                batch.update(docRef, catData)
            }

            val publicCatRef = bizRef.collection("publicCategories").document(catId)
            val shouldExposePublic = category.active && category.visibilityEnum == CategoryVisibility.VISIBLE
            if (shouldExposePublic) {
                val publicData = HashMap(catData).apply {
                    if (!containsKey("createdAt")) put("createdAt", FieldValue.serverTimestamp())
                }
                batch.set(publicCatRef, publicData)
            } else {
                batch.delete(publicCatRef)
                // Critical invariant: hidden/inactive category must never expose products on website
                existingProducts
                    .filter { it.categoryId == catId && it.publicationStatusEnum == PublicationStatus.PUBLISHED }
                    .forEach { prod ->
                        batch.delete(bizRef.collection("publicCatalog").document(prod.id))
                    }
            }

            addAuditLogToBatch(
                batch = batch,
                businessId = businessId,
                actorUid = uid,
                actorProfile = actorProfile,
                actorRole = actorRole,
                action = if (isCreate) "CATEGORY_CREATED" else "CATEGORY_UPDATED",
                entityType = "CATEGORY",
                entityId = catId,
                previousValues = emptyMap(),
                newValues = AuditSanitizer.sanitizeMap(
                    mapOf(
                        "nameEn" to category.nameEn,
                        "nameGu" to category.nameGu,
                        "visibility" to category.visibilityEnum.wireValue,
                        "isActive" to category.active.toString()
                    )
                )
            )
            batch.commit().await()
            Result.success(catId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun reorderCategories(
        businessId: String,
        orderedCategories: List<ProductCategory>,
        actorProfile: Profile,
        actorRole: BusinessRole
    ): Result<Unit> {
        val path = "businesses/$businessId/categories"
        return try {
            val uid = requireSignedInUid()
            val bizRef = businessRef(businessId)
            val batch = db.batch()
            orderedCategories.forEachIndexed { idx, cat ->
                val newOrder = idx + 1
                batch.update(
                    bizRef.collection("categories").document(cat.id),
                    mapOf(
                        "displayOrder" to newOrder,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                if (cat.active && cat.visibilityEnum == CategoryVisibility.VISIBLE) {
                    val pubData = hashMapOf<String, Any>(
                        "businessId" to businessId,
                        "parentCategoryId" to cat.parentCategoryId,
                        "nameEn" to cat.nameEn.trim().take(80),
                        "nameGu" to cat.nameGu.trim().take(80),
                        "nameHi" to cat.nameHi.trim().take(80),
                        "slug" to cat.slug.ifBlank { CatalogSearchEngine.slugify(cat.nameEn, cat.id) }.take(90),
                        "description" to cat.description.take(300),
                        "imageUrl" to cat.imageUrl.take(350000),
                        "iconName" to cat.iconName.ifBlank { "eco" }.take(40),
                        "displayOrder" to newOrder,
                        "isActive" to true,
                        "isFeatured" to cat.featured,
                        "websiteVisibility" to CategoryVisibility.VISIBLE.wireValue,
                        "createdAt" to (cat.createdAt ?: FieldValue.serverTimestamp()),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    batch.set(bizRef.collection("publicCategories").document(cat.id), pubData)
                }
            }
            addAuditLogToBatch(
                batch = batch,
                businessId = businessId,
                actorUid = uid,
                actorProfile = actorProfile,
                actorRole = actorRole,
                action = "CATEGORIES_REORDERED",
                entityType = "CATEGORY",
                entityId = "reorder",
                previousValues = emptyMap(),
                newValues = mapOf("count" to orderedCategories.size.toString())
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun reassignAndDeleteCategory(
        businessId: String,
        categoryToDelete: ProductCategory,
        targetCategory: ProductCategory?,
        allProducts: List<CatalogProduct>,
        actorProfile: Profile,
        actorRole: BusinessRole
    ): Result<Unit> {
        val path = "businesses/$businessId/categories/${categoryToDelete.id}"
        return try {
            val uid = requireSignedInUid()
            val assignedProducts = allProducts.filter {
                it.categoryId == categoryToDelete.id || it.subcategoryId == categoryToDelete.id
            }
            if (assignedProducts.isNotEmpty() && targetCategory == null) {
                return Result.failure(
                    IllegalStateException(
                        "Cannot delete '${categoryToDelete.nameEn}' while ${assignedProducts.size} product(s) are assigned. Select a target category to reassign them first."
                    )
                )
            }
            val bizRef = businessRef(businessId)
            val categoriesSnap = bizRef.collection("categories").get().await()
            val categoriesById = categoriesSnap.documents.mapNotNull {
                it.toObject(ProductCategory::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }.associateBy { it.id }

            assignedProducts.chunked(40).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { prod ->
                    val newCatId = if (prod.categoryId == categoryToDelete.id) targetCategory!!.id else prod.categoryId
                    val newSubId = if (prod.subcategoryId == categoryToDelete.id) "" else prod.subcategoryId
                    val updatedProd = prod.copy(
                        categoryId = newCatId,
                        subcategoryId = newSubId,
                        version = prod.version + 1,
                        updatedBy = uid
                    )
                    val updateMap = productToFirestoreMap(updatedProd, isCreate = false, actorUid = uid)
                    batch.update(bizRef.collection("products").document(prod.id), updateMap)
                    val publicAllowed = CatalogPolicyValidator.isEligibleForPublicWebsite(updatedProd, categoriesById)
                    val pubRef = bizRef.collection("publicCatalog").document(prod.id)
                    if (publicAllowed) {
                        batch.set(pubRef, publicProductMap(updatedProd, actorUid = uid))
                    } else {
                        batch.delete(pubRef)
                    }
                }
                batch.commit().await()
            }

            val finalBatch = db.batch()
            finalBatch.delete(bizRef.collection("categories").document(categoryToDelete.id))
            finalBatch.delete(bizRef.collection("publicCategories").document(categoryToDelete.id))
            addAuditLogToBatch(
                batch = finalBatch,
                businessId = businessId,
                actorUid = uid,
                actorProfile = actorProfile,
                actorRole = actorRole,
                action = "CATEGORY_DELETED",
                entityType = "CATEGORY",
                entityId = categoryToDelete.id,
                previousValues = mapOf("nameEn" to categoryToDelete.nameEn, "assignedProducts" to assignedProducts.size.toString()),
                newValues = mapOf("reassignedTo" to (targetCategory?.nameEn ?: "None"))
            )
            finalBatch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun saveProduct(
        businessId: String,
        draftOrEdited: CatalogProduct,
        expectedVersion: Long?,
        categoriesById: Map<String, ProductCategory>,
        existingProducts: List<CatalogProduct>,
        priceChangeReason: String = "Manual price update",
        actorProfile: Profile,
        actorRole: BusinessRole,
        actorPermissions: Set<PermissionKey> = PermissionPolicy.effectivePermissions(
            actorRole, emptyMap(), MembershipStatus.ACTIVE, AccountStatus.ACTIVE
        )
    ): Result<String> {
        val isCreate = draftOrEdited.id.isBlank()
        val prodId = draftOrEdited.id.ifBlank { "prod_${UUID.randomUUID().toString().replace("-", "").take(14)}" }
        val path = "businesses/$businessId/products/$prodId"
        return try {
            val uid = requireSignedInUid()
            val normalizedSku = draftOrEdited.sku.trim().uppercase().ifBlank {
                "BV-${(existingProducts.size + 110).toString().padStart(4, '0')}"
            }
            val duplicateSku = existingProducts.any {
                it.id != prodId && it.sku.trim().equals(normalizedSku, ignoreCase = true)
            }
            if (duplicateSku) {
                return Result.failure(IllegalArgumentException("SKU '$normalizedSku' is already used by another product."))
            }

            val cleanOptions = draftOrEdited.saleOptions.ifEmpty {
                listOf(
                    SaleOption(
                        id = "opt_${UUID.randomUUID().toString().replace("-", "").take(8)}",
                        optionName = StockUnit.fromWire(draftOrEdited.baseStockUnit).wireCode,
                        unitCode = StockUnit.fromWire(draftOrEdited.baseStockUnit).wireCode,
                        defaultOption = true,
                        active = true
                    )
                )
            }
            val activeMinPrice = cleanOptions.filter { it.active && it.sellingPricePaise > 0L }
                .minOfOrNull { it.sellingPricePaise } ?: 0L

            val tokens = CatalogSearchEngine.buildNormalizedTokens(
                nameEn = draftOrEdited.nameEn,
                nameGu = draftOrEdited.nameGu,
                nameHi = draftOrEdited.nameHi,
                sourceName = draftOrEdited.catalogueSourceName,
                sku = normalizedSku,
                aliases = draftOrEdited.searchAliases
            )

            val prepared = draftOrEdited.copy(
                id = prodId,
                businessId = businessId,
                sku = normalizedSku,
                slug = draftOrEdited.slug.ifBlank {
                    CatalogSearchEngine.slugify("${draftOrEdited.nameEn.ifBlank { draftOrEdited.catalogueSourceName }}-$normalizedSku", prodId)
                },
                canonicalName = draftOrEdited.nameEn.ifBlank { draftOrEdited.catalogueSourceName }.ifBlank { normalizedSku }.take(120),
                normalizedSearchTokens = tokens,
                saleOptions = cleanOptions,
                minSellingPricePaise = activeMinPrice,
                availableQuantity = if (draftOrEdited.trackInventory) {
                    (draftOrEdited.onHandQuantity - draftOrEdited.reservedQuantity).let {
                        if (draftOrEdited.allowBackorder) it else it.coerceAtLeast(0.0)
                    }
                } else 0.0,
                updatedBy = uid,
                createdBy = draftOrEdited.createdBy.ifBlank { uid }
            )

            if (prepared.publicationStatusEnum == PublicationStatus.PUBLISHED) {
                val publishErrors = CatalogPolicyValidator.checkPublishReadiness(prepared, categoriesById)
                if (publishErrors.isNotEmpty()) {
                    return Result.failure(IllegalStateException(publishErrors.joinToString("\n")))
                }
            }

            val bizRef = businessRef(businessId)
            val prodRef = bizRef.collection("products").document(prodId)
            val pubRef = bizRef.collection("publicCatalog").document(prodId)

            db.runTransaction { tx ->
                val serverSnap = tx.get(prodRef)
                val existingServer = if (serverSnap.exists()) {
                    serverSnap.toObject(CatalogProduct::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                } else null

                if (!isCreate) {
                    if (existingServer == null) {
                        throw IllegalStateException("Product record no longer exists.")
                    }
                    if (expectedVersion != null && existingServer.version != expectedVersion) {
                        throw VersionConflictException()
                    }
                }

                val nextVersion = if (existingServer == null) 1L else existingServer.version + 1L
                val finalProd = prepared.copy(version = nextVersion)
                val writeMap = productToFirestoreMap(
                    product = finalProd,
                    isCreate = existingServer == null,
                    actorUid = uid
                )

                if (existingServer == null) {
                    tx.set(prodRef, writeMap)
                } else {
                    tx.update(prodRef, writeMap)
                }

                if (CatalogPolicyValidator.isEligibleForPublicWebsite(finalProd, categoriesById)) {
                    tx.set(pubRef, publicProductMap(finalProd, actorUid = uid))
                } else {
                    tx.delete(pubRef)
                }

                // Append immutable price history if prices changed and actor has price permission
                if (actorPermissions.contains(PermissionKey.CATALOG_PRICES_UPDATE)) {
                    val prevByOptId = existingServer?.saleOptions?.associateBy { it.id }.orEmpty()
                    finalProd.saleOptions.forEach { opt ->
                        val prevOpt = prevByOptId[opt.id]
                        val priceChanged = if (prevOpt == null) {
                            opt.sellingPricePaise > 0L || opt.regularPricePaise > 0L
                        } else {
                            prevOpt.sellingPricePaise != opt.sellingPricePaise ||
                                prevOpt.regularPricePaise != opt.regularPricePaise
                        }
                        if (priceChanged) {
                            val histId = "ph_${UUID.randomUUID().toString().replace("-", "").take(16)}"
                            tx.set(
                                bizRef.collection("priceHistory").document(histId),
                                mapOf(
                                    "businessId" to businessId,
                                    "productId" to prodId,
                                    "productName" to (finalProd.nameEn.ifBlank { finalProd.canonicalName }).take(120),
                                    "sku" to finalProd.sku,
                                    "saleOptionId" to opt.id,
                                    "optionName" to opt.optionName.take(80),
                                    "oldRegularPricePaise" to (prevOpt?.regularPricePaise ?: 0L),
                                    "newRegularPricePaise" to opt.regularPricePaise,
                                    "oldSellingPricePaise" to (prevOpt?.sellingPricePaise ?: 0L),
                                    "newSellingPricePaise" to opt.sellingPricePaise,
                                    "changeReason" to priceChangeReason.take(250),
                                    "changedBy" to uid,
                                    "changedByName" to actorProfile.fullName.ifBlank { actorProfile.operatorUsername }.take(80),
                                    "createdAt" to FieldValue.serverTimestamp()
                                )
                            )
                        }
                    }
                }

                // Append opening stock ledger entry on create if initial stock > 0
                if (existingServer == null && finalProd.trackInventory && finalProd.onHandQuantity > 0.0) {
                    val movId = "mov_${UUID.randomUUID().toString().replace("-", "").take(16)}"
                    tx.set(
                        bizRef.collection("inventoryMovements").document(movId),
                        mapOf(
                            "businessId" to businessId,
                            "productId" to prodId,
                            "productName" to (finalProd.nameEn.ifBlank { finalProd.canonicalName }).take(120),
                            "sku" to finalProd.sku,
                            "movementType" to MovementType.INITIAL_STOCK.wireValue,
                            "quantityDelta" to finalProd.onHandQuantity,
                            "previousQuantity" to 0.0,
                            "resultingQuantity" to finalProd.onHandQuantity,
                            "stockUnit" to finalProd.baseStockUnit,
                            "adjustmentReason" to "Opening stock during product creation",
                            "referenceId" to "",
                            "performedBy" to uid,
                            "performedByName" to actorProfile.fullName.ifBlank { actorProfile.operatorUsername }.take(80),
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                }

                val logId = "log_${UUID.randomUUID().toString().replace("-", "").take(16)}"
                tx.set(
                    bizRef.collection("auditLogs").document(logId),
                    buildAuditLogMap(
                        businessId = businessId,
                        actorUid = uid,
                        actorProfile = actorProfile,
                        actorRole = actorRole,
                        action = if (existingServer == null) "PRODUCT_CREATED" else "PRODUCT_UPDATED",
                        entityType = "PRODUCT",
                        entityId = prodId,
                        previousValues = existingServer?.let {
                            mapOf(
                                "nameEn" to it.nameEn,
                                "publicationStatus" to it.publicationStatus,
                                "minSellingPricePaise" to it.minSellingPricePaise.toString()
                            )
                        } ?: emptyMap(),
                        newValues = mapOf(
                            "nameEn" to finalProd.nameEn,
                            "publicationStatus" to finalProd.publicationStatus,
                            "websiteVisibility" to finalProd.websiteVisibility,
                            "minSellingPricePaise" to finalProd.minSellingPricePaise.toString()
                        )
                    )
                )
            }.await()

            Result.success(prodId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun adjustProductStock(
        businessId: String,
        productId: String,
        movementType: MovementType,
        quantityInput: Double,
        reason: String,
        categoriesById: Map<String, ProductCategory>,
        actorProfile: Profile,
        actorRole: BusinessRole
    ): Result<Unit> {
        val path = "businesses/$businessId/products/$productId"
        return try {
            val uid = requireSignedInUid()
            require(quantityInput >= 0.0) { "Stock quantity input must be zero or positive." }
            val bizRef = businessRef(businessId)
            val prodRef = bizRef.collection("products").document(productId)
            val pubRef = bizRef.collection("publicCatalog").document(productId)

            db.runTransaction { tx ->
                val snap = tx.get(prodRef)
                val existing = snap.toObject(CatalogProduct::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: throw IllegalStateException("Product no longer exists.")

                val prevOnHand = existing.onHandQuantity
                val newOnHand = when (movementType) {
                    MovementType.INITIAL_STOCK,
                    MovementType.STOCK_ADDITION,
                    MovementType.ORDER_RESTOCK -> prevOnHand + quantityInput
                    MovementType.STOCK_REDUCTION,
                    MovementType.DAMAGED_GOODS,
                    MovementType.EXPIRED_GOODS,
                    MovementType.ORDER_COMMITMENT -> prevOnHand - quantityInput
                    MovementType.CORRECTION,
                    MovementType.RECONCILIATION -> quantityInput
                }

                if (newOnHand < 0.0 && !existing.allowBackorder) {
                    throw IllegalStateException(
                        "Resulting stock (${newOnHand}) cannot be negative for '${existing.nameEn.ifBlank { existing.sku }}' because backorders are disabled."
                    )
                }

                val newAvailable = (newOnHand - existing.reservedQuantity).let {
                    if (existing.allowBackorder) it else it.coerceAtLeast(0.0)
                }
                val updated = existing.copy(
                    onHandQuantity = newOnHand,
                    availableQuantity = newAvailable,
                    version = existing.version + 1L,
                    updatedBy = uid
                )
                val updateMap = productToFirestoreMap(updated, isCreate = false, actorUid = uid).apply {
                    put("lastStockAdjustedAt", FieldValue.serverTimestamp())
                }
                tx.update(prodRef, updateMap)

                if (CatalogPolicyValidator.isEligibleForPublicWebsite(updated, categoriesById)) {
                    tx.set(pubRef, publicProductMap(updated, actorUid = uid))
                } else {
                    tx.delete(pubRef)
                }

                val movId = "mov_${UUID.randomUUID().toString().replace("-", "").take(16)}"
                tx.set(
                    bizRef.collection("inventoryMovements").document(movId),
                    mapOf(
                        "businessId" to businessId,
                        "productId" to productId,
                        "productName" to (existing.nameEn.ifBlank { existing.canonicalName }).take(120),
                        "sku" to existing.sku,
                        "movementType" to movementType.wireValue,
                        "quantityDelta" to (newOnHand - prevOnHand),
                        "previousQuantity" to prevOnHand,
                        "resultingQuantity" to newOnHand,
                        "stockUnit" to existing.baseStockUnit,
                        "adjustmentReason" to reason.trim().ifBlank { movementType.label }.take(250),
                        "referenceId" to "",
                        "performedBy" to uid,
                        "performedByName" to actorProfile.fullName.ifBlank { actorProfile.operatorUsername }.take(80),
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )

                val logId = "log_${UUID.randomUUID().toString().replace("-", "").take(16)}"
                tx.set(
                    bizRef.collection("auditLogs").document(logId),
                    buildAuditLogMap(
                        businessId = businessId,
                        actorUid = uid,
                        actorProfile = actorProfile,
                        actorRole = actorRole,
                        action = "STOCK_ADJUSTED",
                        entityType = "PRODUCT",
                        entityId = productId,
                        previousValues = mapOf("onHandQuantity" to prevOnHand.toString()),
                        newValues = mapOf(
                            "movementType" to movementType.wireValue,
                            "onHandQuantity" to newOnHand.toString(),
                            "availableQuantity" to newAvailable.toString()
                        ),
                        reason = reason
                    )
                )
            }.await()

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun applyBulkPriceUpdate(
        businessId: String,
        targetProducts: List<CatalogProduct>,
        mode: BulkPriceMode,
        operandInput: String,
        reason: String,
        categoriesById: Map<String, ProductCategory>,
        actorProfile: Profile,
        actorRole: BusinessRole
    ): Result<BulkOperationReport> {
        val path = "businesses/$businessId/products"
        return try {
            val uid = requireSignedInUid()
            val bizRef = businessRef(businessId)
            var updatedCount = 0
            var skippedCount = 0
            val notes = mutableListOf<String>()

            targetProducts.chunked(35).forEach { chunk ->
                val batch = db.batch()
                var chunkHasOps = false
                chunk.forEach { prod ->
                    val changedHistories = mutableListOf<Pair<SaleOption, SaleOption>>()
                    val newOptions = prod.saleOptions.map { opt ->
                        if (!opt.active) {
                            opt
                        } else {
                            val newSelling = CurrencyMath.applyBulkPriceAdjustment(
                                currentPaise = opt.sellingPricePaise,
                                mode = mode,
                                operandInput = operandInput
                            )
                            if (newSelling == null || newSelling < 0L) {
                                opt
                            } else {
                                val updatedOpt = opt.copy(sellingPricePaise = newSelling)
                                if (updatedOpt.sellingPricePaise != opt.sellingPricePaise) {
                                    changedHistories += opt to updatedOpt
                                }
                                updatedOpt
                            }
                        }
                    }

                    if (changedHistories.isEmpty()) {
                        skippedCount++
                    } else {
                        val minPrice = newOptions.filter { it.active && it.sellingPricePaise > 0L }
                            .minOfOrNull { it.sellingPricePaise } ?: 0L
                        val updatedProd = prod.copy(
                            saleOptions = newOptions,
                            minSellingPricePaise = minPrice,
                            version = prod.version + 1L,
                            updatedBy = uid
                        )
                        batch.update(
                            bizRef.collection("products").document(prod.id),
                            productToFirestoreMap(updatedProd, isCreate = false, actorUid = uid)
                        )
                        if (CatalogPolicyValidator.isEligibleForPublicWebsite(updatedProd, categoriesById)) {
                            batch.set(
                                bizRef.collection("publicCatalog").document(prod.id),
                                publicProductMap(updatedProd, actorUid = uid)
                            )
                        } else {
                            batch.delete(bizRef.collection("publicCatalog").document(prod.id))
                        }

                        changedHistories.forEach { (oldOpt, newOpt) ->
                            val histId = "ph_${UUID.randomUUID().toString().replace("-", "").take(16)}"
                            batch.set(
                                bizRef.collection("priceHistory").document(histId),
                                mapOf(
                                    "businessId" to businessId,
                                    "productId" to prod.id,
                                    "productName" to (prod.nameEn.ifBlank { prod.canonicalName }).take(120),
                                    "sku" to prod.sku,
                                    "saleOptionId" to newOpt.id,
                                    "optionName" to newOpt.optionName.take(80),
                                    "oldRegularPricePaise" to oldOpt.regularPricePaise,
                                    "newRegularPricePaise" to newOpt.regularPricePaise,
                                    "oldSellingPricePaise" to oldOpt.sellingPricePaise,
                                    "newSellingPricePaise" to newOpt.sellingPricePaise,
                                    "changeReason" to reason.ifBlank { mode.label }.take(250),
                                    "changedBy" to uid,
                                    "changedByName" to actorProfile.fullName.ifBlank { actorProfile.operatorUsername }.take(80),
                                    "createdAt" to FieldValue.serverTimestamp()
                                )
                            )
                        }
                        updatedCount++
                        chunkHasOps = true
                    }
                }
                if (chunkHasOps) {
                    addAuditLogToBatch(
                        batch = batch,
                        businessId = businessId,
                        actorUid = uid,
                        actorProfile = actorProfile,
                        actorRole = actorRole,
                        action = "BULK_PRICE_UPDATED",
                        entityType = "PRICING",
                        entityId = "bulk_price",
                        previousValues = emptyMap(),
                        newValues = mapOf(
                            "mode" to mode.label,
                            "operand" to operandInput.take(20),
                            "updatedCount" to updatedCount.toString()
                        ),
                        reason = reason
                    )
                    batch.commit().await()
                }
            }
            if (skippedCount > 0) {
                notes += "$skippedCount product(s) skipped (no change or unset base price)."
            }
            Result.success(BulkOperationReport(updatedCount, skippedCount, notes))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun applyBulkStatusOrCategoryUpdate(
        businessId: String,
        targetProducts: List<CatalogProduct>,
        categoriesById: Map<String, ProductCategory>,
        newPublicationStatus: PublicationStatus? = null,
        newVisibility: WebsiteVisibility? = null,
        newCategoryId: String? = null,
        newFeatured: Boolean? = null,
        actorProfile: Profile,
        actorRole: BusinessRole
    ): Result<BulkOperationReport> {
        val path = "businesses/$businessId/products"
        return try {
            val uid = requireSignedInUid()
            val bizRef = businessRef(businessId)
            var succeeded = 0
            var skipped = 0
            val notes = mutableListOf<String>()

            targetProducts.chunked(40).forEach { chunk ->
                val batch = db.batch()
                var opsInBatch = 0
                chunk.forEach { prod ->
                    val candidate = prod.copy(
                        publicationStatus = newPublicationStatus?.wireValue ?: prod.publicationStatus,
                        websiteVisibility = newVisibility?.wireValue ?: prod.websiteVisibility,
                        categoryId = newCategoryId ?: prod.categoryId,
                        featured = newFeatured ?: prod.featured,
                        version = prod.version + 1L,
                        updatedBy = uid
                    )
                    if (newPublicationStatus == PublicationStatus.PUBLISHED) {
                        val issues = CatalogPolicyValidator.checkPublishReadiness(candidate, categoriesById)
                        if (issues.isNotEmpty()) {
                            skipped++
                            if (notes.size < 10) {
                                notes += "${prod.sku}: ${issues.first()}"
                            }
                            return@forEach
                        }
                    }
                    val writeMap = productToFirestoreMap(candidate, isCreate = false, actorUid = uid)
                    if (newPublicationStatus == PublicationStatus.ARCHIVED) {
                        writeMap["archivedAt"] = FieldValue.serverTimestamp()
                    }
                    batch.update(bizRef.collection("products").document(prod.id), writeMap)
                    if (CatalogPolicyValidator.isEligibleForPublicWebsite(candidate, categoriesById)) {
                        batch.set(bizRef.collection("publicCatalog").document(prod.id), publicProductMap(candidate, uid))
                    } else {
                        batch.delete(bizRef.collection("publicCatalog").document(prod.id))
                    }
                    succeeded++
                    opsInBatch++
                }
                if (opsInBatch > 0) {
                    addAuditLogToBatch(
                        batch = batch,
                        businessId = businessId,
                        actorUid = uid,
                        actorProfile = actorProfile,
                        actorRole = actorRole,
                        action = "BULK_CATALOGUE_UPDATED",
                        entityType = "PRODUCT",
                        entityId = "bulk_status",
                        previousValues = emptyMap(),
                        newValues = mapOf(
                            "succeeded" to succeeded.toString(),
                            "skipped" to skipped.toString(),
                            "status" to (newPublicationStatus?.wireValue ?: "unchanged"),
                            "visibility" to (newVisibility?.wireValue ?: "unchanged")
                        )
                    )
                    batch.commit().await()
                }
            }
            Result.success(BulkOperationReport(succeeded, skipped, notes))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun uploadProductMediaAsset(
        businessId: String,
        productId: String,
        dataUri: String,
        mediaType: String,
        fileSizeBytes: Int,
        altText: String,
        isPrimary: Boolean,
        actorProfile: Profile,
        actorRole: BusinessRole
    ): Result<ProductMediaAsset> {
        val mediaId = "media_${UUID.randomUUID().toString().replace("-", "").take(14)}"
        val path = "businesses/$businessId/productMedia/$mediaId"
        return try {
            val uid = requireSignedInUid()
            require(dataUri.length in 10..350_000) { "Compressed image exceeds 350 KB document limit." }
            require(mediaType in listOf("image/jpeg", "image/png", "image/webp")) { "Unsupported media type '$mediaType'." }
            val storagePath = "businesses/$businessId/media/$mediaId.${mediaType.substringAfter("/")}"
            val bizRef = businessRef(businessId)
            val linked = if (productId.isNotBlank()) listOf(productId) else emptyList()
            val payload = hashMapOf<String, Any>(
                "businessId" to businessId,
                "productId" to productId.take(128),
                "linkedProductIds" to linked,
                "storagePath" to storagePath,
                "dataUri" to dataUri,
                "mediaType" to mediaType,
                "fileSizeBytes" to fileSizeBytes.coerceIn(1, 350_000),
                "displayOrder" to 0,
                "altText" to altText.trim().take(200),
                "isPrimary" to isPrimary,
                "uploadedBy" to uid,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val batch = db.batch()
            batch.set(bizRef.collection("productMedia").document(mediaId), payload)
            addAuditLogToBatch(
                batch = batch,
                businessId = businessId,
                actorUid = uid,
                actorProfile = actorProfile,
                actorRole = actorRole,
                action = "PRODUCT_IMAGE_UPLOADED",
                entityType = "MEDIA",
                entityId = mediaId,
                previousValues = emptyMap(),
                newValues = mapOf(
                    "productId" to productId.ifBlank { "library" },
                    "fileSizeBytes" to fileSizeBytes.toString()
                )
            )
            batch.commit().await()
            Result.success(
                ProductMediaAsset(
                    id = mediaId,
                    businessId = businessId,
                    productId = productId,
                    linkedProductIds = linked,
                    storagePath = storagePath,
                    dataUri = dataUri,
                    mediaType = mediaType,
                    fileSizeBytes = fileSizeBytes,
                    altText = altText,
                    primaryImage = isPrimary,
                    uploadedBy = uid
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteMediaAssetSafely(
        businessId: String,
        asset: ProductMediaAsset,
        allProducts: List<CatalogProduct>,
        actorProfile: Profile,
        actorRole: BusinessRole
    ): Result<Unit> {
        val path = "businesses/$businessId/productMedia/${asset.id}"
        return try {
            val uid = requireSignedInUid()
            val referencingPublished = allProducts.filter { prod ->
                prod.publicationStatusEnum == PublicationStatus.PUBLISHED &&
                    (prod.primaryImageId == asset.id || prod.galleryMediaIds.contains(asset.id))
            }
            if (referencingPublished.isNotEmpty()) {
                return Result.failure(
                    IllegalStateException(
                        "Cannot delete image: it is currently used by ${referencingPublished.size} published product(s) (${referencingPublished.take(3).joinToString { it.sku }})."
                    )
                )
            }
            val bizRef = businessRef(businessId)
            val batch = db.batch()
            batch.delete(bizRef.collection("productMedia").document(asset.id))
            addAuditLogToBatch(
                batch = batch,
                businessId = businessId,
                actorUid = uid,
                actorProfile = actorProfile,
                actorRole = actorRole,
                action = "PRODUCT_IMAGE_DELETED",
                entityType = "MEDIA",
                entityId = asset.id,
                previousValues = mapOf("storagePath" to asset.storagePath),
                newValues = emptyMap()
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun executeCsvImport(
        businessId: String,
        rows: List<CsvImportPreviewRow>,
        mode: CsvImportMode,
        categories: List<ProductCategory>,
        existingProducts: List<CatalogProduct>,
        actorProfile: Profile,
        actorRole: BusinessRole,
        actorPermissions: Set<PermissionKey> = PermissionPolicy.effectivePermissions(
            actorRole, emptyMap(), MembershipStatus.ACTIVE, AccountStatus.ACTIVE
        )
    ): Result<BulkOperationReport> {
        val path = "businesses/$businessId/products"
        return try {
            val uid = requireSignedInUid()
            val validRows = rows.filter { it.error == null }
            val invalidCount = rows.size - validRows.size
            val categoriesByName = categories.associateBy { it.nameEn.trim().lowercase() }
            val categoriesById = categories.associateBy { it.id }
            val fallbackCategory = categories.firstOrNull { it.active } ?: categories.firstOrNull()
            val existingBySku = existingProducts.associateBy { it.sku.trim().uppercase() }

            val canUpdatePrices = actorPermissions.contains(PermissionKey.CATALOG_PRICES_UPDATE)
            val canAdjustStock = actorPermissions.contains(PermissionKey.CATALOG_INVENTORY_ADJUST)

            var created = 0
            var updated = 0
            var skipped = invalidCount
            val notes = mutableListOf<String>()
            val bizRef = businessRef(businessId)

            validRows.chunked(35).forEach { chunk ->
                val batch = db.batch()
                var ops = 0
                chunk.forEach { row ->
                    val existing = existingBySku[row.sku.trim().uppercase()]
                    val matchedCat = categoriesByName[row.categoryName.trim().lowercase()] ?: fallbackCategory
                    val catId = matchedCat?.id.orEmpty()

                    if (existing == null && mode == CsvImportMode.UPDATE_MATCHING) {
                        skipped++
                        return@forEach
                    }
                    if (existing != null && mode == CsvImportMode.CREATE_NEW_ONLY) {
                        skipped++
                        return@forEach
                    }

                    val targetStatus = if (mode == CsvImportMode.IMPORT_AS_DRAFTS) PublicationStatus.DRAFT else existing?.publicationStatusEnum ?: PublicationStatus.DRAFT
                    val targetVisibility = if (mode == CsvImportMode.IMPORT_AS_DRAFTS) WebsiteVisibility.HIDDEN else existing?.websiteVisibilityEnum ?: WebsiteVisibility.HIDDEN
                    val sellingPrice = if (canUpdatePrices) row.sellingPricePaise else (existing?.minSellingPricePaise ?: 0L)
                    val stockQty = if (canAdjustStock) row.openingStock else (existing?.onHandQuantity ?: 0.0)

                    val optId = existing?.defaultSaleOption?.id ?: "opt_${UUID.randomUUID().toString().replace("-", "").take(8)}"
                    val option = SaleOption(
                        id = optId,
                        optionName = row.unitCode,
                        unitCode = row.unitCode,
                        baseUnitConversion = StockUnit.fromWire(row.unitCode).defaultConversionToBase,
                        regularPricePaise = existing?.defaultSaleOption?.regularPricePaise ?: 0L,
                        sellingPricePaise = sellingPrice,
                        defaultOption = true,
                        active = true
                    )
                    val nextOptions = if (existing == null) listOf(option) else {
                        val replaced = existing.saleOptions.map { if (it.id == optId) option else it }
                        if (replaced.any { it.id == optId }) replaced else listOf(option)
                    }
                    val prodId = existing?.id ?: "prod_${UUID.randomUUID().toString().replace("-", "").take(14)}"
                    val prodObj = (existing ?: CatalogProduct(id = prodId, createdBy = uid)).copy(
                        id = prodId,
                        businessId = businessId,
                        sku = row.sku.trim().uppercase(),
                        slug = existing?.slug?.ifBlank { CatalogSearchEngine.slugify(row.nameEn, prodId) } ?: CatalogSearchEngine.slugify(row.nameEn, prodId),
                        canonicalName = row.nameEn.ifBlank { row.nameGu }.ifBlank { row.sku }.take(120),
                        categoryId = catId.ifBlank { existing?.categoryId.orEmpty() },
                        nameEn = row.nameEn.ifBlank { existing?.nameEn.orEmpty() },
                        nameGu = row.nameGu.ifBlank { existing?.nameGu.orEmpty() },
                        nameHi = row.nameHi.ifBlank { existing?.nameHi.orEmpty() },
                        baseStockUnit = row.unitCode,
                        saleOptions = nextOptions,
                        minSellingPricePaise = nextOptions.filter { it.active && it.sellingPricePaise > 0L }.minOfOrNull { it.sellingPricePaise } ?: 0L,
                        onHandQuantity = stockQty,
                        availableQuantity = stockQty,
                        publicationStatus = targetStatus.wireValue,
                        websiteVisibility = targetVisibility.wireValue,
                        version = (existing?.version ?: 0L) + 1L,
                        updatedBy = uid
                    ).let {
                        it.copy(
                            normalizedSearchTokens = CatalogSearchEngine.buildNormalizedTokens(
                                it.nameEn, it.nameGu, it.nameHi, it.catalogueSourceName, it.sku, it.searchAliases
                            )
                        )
                    }

                    val writeMap = productToFirestoreMap(prodObj, isCreate = existing == null, actorUid = uid)
                    if (existing == null) {
                        batch.set(bizRef.collection("products").document(prodId), writeMap)
                        created++
                    } else {
                        batch.update(bizRef.collection("products").document(prodId), writeMap)
                        updated++
                    }
                    if (CatalogPolicyValidator.isEligibleForPublicWebsite(prodObj, categoriesById)) {
                        batch.set(bizRef.collection("publicCatalog").document(prodId), publicProductMap(prodObj, uid))
                    } else if (existing != null) {
                        batch.delete(bizRef.collection("publicCatalog").document(prodId))
                    }
                    ops++
                }
                if (ops > 0) {
                    addAuditLogToBatch(
                        batch = batch,
                        businessId = businessId,
                        actorUid = uid,
                        actorProfile = actorProfile,
                        actorRole = actorRole,
                        action = "CATALOGUE_CSV_IMPORTED",
                        entityType = "CSV_IMPORT",
                        entityId = "csv_${System.currentTimeMillis()}",
                        previousValues = emptyMap(),
                        newValues = mapOf(
                            "mode" to mode.name,
                            "created" to created.toString(),
                            "updated" to updated.toString(),
                            "skipped" to skipped.toString()
                        )
                    )
                    batch.commit().await()
                }
            }
            if (invalidCount > 0) notes += "$invalidCount invalid CSV row(s) skipped due to validation errors."
            Result.success(BulkOperationReport(created + updated, skipped, notes))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    private fun productToFirestoreMap(
        product: CatalogProduct,
        isCreate: Boolean,
        actorUid: String
    ): HashMap<String, Any> {
        val map = hashMapOf<String, Any>(
            "businessId" to product.businessId,
            "sku" to product.sku.trim().take(40),
            "slug" to product.slug.trim().take(120),
            "originalCatalogueNumber" to product.originalCatalogueNumber.coerceAtLeast(0),
            "catalogueSourceName" to product.catalogueSourceName.take(120),
            "canonicalName" to product.canonicalName.ifBlank { product.nameEn.ifBlank { product.sku } }.take(120),
            "brand" to product.brand.take(80),
            "productType" to product.productTypeEnum.wireValue,
            "categoryId" to product.categoryId.take(128),
            "subcategoryId" to product.subcategoryId.take(128),
            "nameEn" to product.nameEn.trim().take(120),
            "nameGu" to product.nameGu.trim().take(120),
            "nameHi" to product.nameHi.trim().take(120),
            "shortDescEn" to product.shortDescEn.trim().take(300),
            "shortDescGu" to product.shortDescGu.trim().take(300),
            "shortDescHi" to product.shortDescHi.trim().take(300),
            "fullDescEn" to product.fullDescEn.trim().take(1200),
            "fullDescGu" to product.fullDescGu.trim().take(1200),
            "fullDescHi" to product.fullDescHi.trim().take(1200),
            "searchAliases" to product.searchAliases.take(40),
            "normalizedSearchTokens" to product.normalizedSearchTokens.take(80),
            "baseStockUnit" to StockUnit.fromWire(product.baseStockUnit).wireCode,
            "saleOptions" to product.saleOptions.take(20).map { it.toFirestoreMap() },
            "minSellingPricePaise" to product.minSellingPricePaise.coerceAtLeast(0L),
            "trackInventory" to product.trackInventory,
            "allowBackorder" to product.allowBackorder,
            "onHandQuantity" to product.onHandQuantity,
            "reservedQuantity" to product.reservedQuantity.coerceAtLeast(0.0),
            "availableQuantity" to product.availableQuantity,
            "lowStockThreshold" to product.lowStockThreshold.coerceAtLeast(0.0),
            "isFeatured" to product.featured,
            "isActive" to product.active,
            "needsReview" to product.needsReview,
            "reviewNote" to product.reviewNote.take(250),
            "publicationStatus" to product.publicationStatusEnum.wireValue,
            "websiteVisibility" to product.websiteVisibilityEnum.wireValue,
            "visibleFromMs" to product.visibleFromMs.coerceAtLeast(0L),
            "visibleUntilMs" to product.visibleUntilMs.coerceAtLeast(0L),
            "sortOrder" to product.sortOrder,
            "version" to product.version.coerceAtLeast(1L),
            "primaryImageId" to product.primaryImageId.take(128),
            "primaryImageDataUri" to product.primaryImageDataUri.take(350_000),
            "galleryMediaIds" to product.galleryMediaIds.take(12),
            "updatedBy" to actorUid,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (isCreate) {
            map["createdBy"] = product.createdBy.ifBlank { actorUid }
            map["createdAt"] = FieldValue.serverTimestamp()
        }
        return map
    }

    private fun publicProductMap(product: CatalogProduct, actorUid: String): HashMap<String, Any> {
        return productToFirestoreMap(product, isCreate = true, actorUid = actorUid)
    }

    private fun addAuditLogToBatch(
        batch: com.google.firebase.firestore.WriteBatch,
        businessId: String,
        actorUid: String,
        actorProfile: Profile,
        actorRole: BusinessRole,
        action: String,
        entityType: String,
        entityId: String,
        previousValues: Map<String, String>,
        newValues: Map<String, String>,
        reason: String = ""
    ) {
        val logId = "log_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        batch.set(
            businessRef(businessId).collection("auditLogs").document(logId),
            buildAuditLogMap(
                businessId, actorUid, actorProfile, actorRole,
                action, entityType, entityId, previousValues, newValues, reason
            )
        )
    }

    private fun buildAuditLogMap(
        businessId: String,
        actorUid: String,
        actorProfile: Profile,
        actorRole: BusinessRole,
        action: String,
        entityType: String,
        entityId: String,
        previousValues: Map<String, String>,
        newValues: Map<String, String>,
        reason: String = ""
    ): Map<String, Any> {
        val map = hashMapOf<String, Any>(
            "businessId" to businessId,
            "actorUserId" to actorUid,
            "actorName" to actorProfile.fullName.ifBlank { actorProfile.operatorUsername }.take(80),
            "actorRole" to actorRole.wireValue,
            "action" to action.take(80),
            "entityType" to entityType.take(60),
            "entityId" to entityId.take(128),
            "previousValues" to AuditSanitizer.sanitizeMap(previousValues),
            "newValues" to AuditSanitizer.sanitizeMap(newValues),
            "createdAt" to FieldValue.serverTimestamp()
        )
        if (reason.isNotBlank()) {
            map["reason"] = reason.take(250)
        }
        return map
    }
}
