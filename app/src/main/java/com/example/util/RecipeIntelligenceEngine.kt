package com.example.util

import com.example.data.model.CatalogProduct
import com.example.data.model.ComputedRecipeIngredientRow
import com.example.data.model.ConsolidatedRecipePlanResult
import com.example.data.model.DishContribution
import com.example.data.model.IngredientAvailabilityStatus
import com.example.data.model.PublicationStatus
import com.example.data.model.RecipeDishSelection
import com.example.data.model.RecipeIngredient
import com.example.data.model.RecipeRecord
import com.example.data.model.RecipeVerificationStatus
import com.example.data.model.SaleOption
import com.example.data.model.StorefrontLanguage
import com.example.data.model.WebsiteVisibility
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.round
import kotlin.math.roundToLong

enum class UnitDimension {
    MASS_GRAMS,
    VOLUME_ML,
    COUNT_PIECES,
    BUNCH,
    PACKET,
    SPOON_TSP,
    SPOON_TBSP,
    CUP,
    OTHER
}

data class NormalizedQuantity(
    val canonicalAmount: Double,
    val canonicalUnit: String,
    val dimension: UnitDimension
)

object RecipeIntelligenceEngine {

    /**
     * Converts raw recipe ingredient quantities into canonical units ONLY across safe,
     * physically exact families (e.g., kg <-> g <-> 500 g <-> 250 g; L <-> ml; dozen <-> piece).
     * Never invents conversion between bunches/packets/spoons and weight!
     */
    fun normalizeQuantity(quantity: Double, rawUnit: String): NormalizedQuantity {
        val u = rawUnit.trim().lowercase()
        val safeQty = quantity.coerceAtLeast(0.0)
        return when (u) {
            "kg", "kilogram", "kilograms" -> NormalizedQuantity(safeQty * 1000.0, "g", UnitDimension.MASS_GRAMS)
            "500 g", "500g" -> NormalizedQuantity(safeQty * 500.0, "g", UnitDimension.MASS_GRAMS)
            "250 g", "250g" -> NormalizedQuantity(safeQty * 250.0, "g", UnitDimension.MASS_GRAMS)
            "g", "gm", "gms", "gram", "grams" -> NormalizedQuantity(safeQty, "g", UnitDimension.MASS_GRAMS)
            "l", "ltr", "litre", "liter", "litres", "liters" -> NormalizedQuantity(safeQty * 1000.0, "ml", UnitDimension.VOLUME_ML)
            "ml", "millilitre", "milliliter" -> NormalizedQuantity(safeQty, "ml", UnitDimension.VOLUME_ML)
            "dozen", "dz" -> NormalizedQuantity(safeQty * 12.0, "piece", UnitDimension.COUNT_PIECES)
            "piece", "pieces", "pc", "pcs", "nos" -> NormalizedQuantity(safeQty, "piece", UnitDimension.COUNT_PIECES)
            "bunch", "bunches", "judi" -> NormalizedQuantity(safeQty, "bunch", UnitDimension.BUNCH)
            "packet", "packets", "pack", "packs", "pkt" -> NormalizedQuantity(safeQty, "packet", UnitDimension.PACKET)
            "tsp", "teaspoon", "teaspoons" -> NormalizedQuantity(safeQty, "tsp", UnitDimension.SPOON_TSP)
            "tbsp", "tablespoon", "tablespoons" -> NormalizedQuantity(safeQty, "tbsp", UnitDimension.SPOON_TBSP)
            "cup", "cups" -> NormalizedQuantity(safeQty, "cup", UnitDimension.CUP)
            else -> NormalizedQuantity(safeQty, u.ifBlank { "unit" }, UnitDimension.OTHER)
        }
    }

    fun formatReadableQuantity(amount: Double, canonicalUnit: String): String {
        val safe = amount.coerceAtLeast(0.0)
        return when (canonicalUnit.lowercase()) {
            "g" -> if (safe >= 1000.0) {
                val kg = round(safe / 10.0) / 100.0
                "${formatNumber(kg)} kg"
            } else {
                "${formatNumber(round(safe))} g"
            }
            "ml" -> if (safe >= 1000.0) {
                val liters = round(safe / 10.0) / 100.0
                "${formatNumber(liters)} L"
            } else {
                "${formatNumber(round(safe))} ml"
            }
            else -> {
                val rounded = round(safe * 100.0) / 100.0
                "${formatNumber(rounded)} $canonicalUnit"
            }
        }
    }

    private fun formatNumber(value: Double): String {
        val longVal = value.toLong()
        return if (abs(value - longVal.toDouble()) < 1e-4) {
            longVal.toString()
        } else {
            val formatted = String.format(java.util.Locale.ENGLISH, "%.2f", value)
            formatted.trimEnd('0').trimEnd('.')
        }
    }

    /**
     * Scales a single ingredient deterministically:
     * required_quantity = base_quantity * requested_people / base_servings
     */
    fun scaleIngredientQuantity(
        baseQuantity: Double,
        baseServings: Int,
        requestedPeople: Int
    ): Double {
        val safeBaseServings = baseServings.coerceAtLeast(1)
        val safePeople = requestedPeople.coerceIn(1, 50)
        return (baseQuantity.coerceAtLeast(0.0) * safePeople.toDouble()) / safeBaseServings.toDouble()
    }

    /**
     * Main deterministic recipe planning & multi-dish consolidation engine.
     * Matches live store catalogue records strictly — never fabricates stock or pricing.
     */
    fun buildConsolidatedPlan(
        selections: List<RecipeDishSelection>,
        catalogProducts: List<CatalogProduct>,
        pantryQuantities: Map<String, Double> = emptyMap(),
        selectedVarietyOverrides: Map<String, String> = emptyMap(),
        selectedSaleOptionOverrides: Map<String, String> = emptyMap(),
        rowSelectionOverrides: Map<String, Boolean> = emptyMap(),
        customAliases: Map<String, String> = emptyMap()
    ): ConsolidatedRecipePlanResult {
        if (selections.isEmpty()) {
            return ConsolidatedRecipePlanResult(
                dishes = emptyList(),
                rows = emptyList(),
                estimatedTotalPaise = 0L,
                purchasableCount = 0,
                outOfStockCount = 0,
                notSoldCount = 0,
                needsConfirmationCount = 0,
                hasUnverifiedRecipe = false
            )
        }

        val liveProducts = catalogProducts.filter {
            it.active &&
                it.publicationStatusEnum == PublicationStatus.PUBLISHED &&
                it.websiteVisibilityEnum != WebsiteVisibility.HIDDEN
        }
        val productsById = liveProducts.associateBy { it.id }

        data class Bucket(
            val rowKey: String,
            val ingEn: String,
            val ingGu: String,
            val ingHi: String,
            val unit: String,
            val dimension: UnitDimension,
            var totalCanonical: Double,
            var matchedProductId: String,
            val candidateProductIds: LinkedHashSet<String>,
            var allOptional: Boolean,
            val contributions: MutableList<DishContribution>,
            val notes: LinkedHashSet<String>
        )

        val buckets = linkedMapOf<String, Bucket>()

        selections.forEach { selection ->
            val recipe = selection.recipe
            val people = selection.servings.coerceIn(recipe.minPeople.coerceAtLeast(1), recipe.maxPeople.coerceAtLeast(50))
            recipe.ingredients.forEach { ing ->
                val rawScaled = scaleIngredientQuantity(ing.baseQuantity, recipe.baseServings, people)
                val norm = normalizeQuantity(rawScaled, ing.unit)
                val ingredientKey = buildIngredientMergeKey(ing, norm.dimension, norm.canonicalUnit)

                val existing = buckets[ingredientKey]
                val contribution = DishContribution(
                    recipeId = recipe.id,
                    recipeName = recipe.recipeNameEn.ifBlank { recipe.recipeNameGu },
                    servings = people,
                    quantity = norm.canonicalAmount,
                    unit = norm.canonicalUnit
                )
                if (existing == null) {
                    val candidates = linkedSetOf<String>()
                    candidates.addAll(ing.candidateProductIds.filter { it.isNotBlank() })
                    buckets[ingredientKey] = Bucket(
                        rowKey = ingredientKey,
                        ingEn = ing.ingredientNameEn.ifBlank { ing.ingredientNameGu },
                        ingGu = ing.ingredientNameGu.ifBlank { ing.ingredientNameEn },
                        ingHi = ing.ingredientNameHi.ifBlank { ing.ingredientNameEn },
                        unit = norm.canonicalUnit,
                        dimension = norm.dimension,
                        totalCanonical = norm.canonicalAmount,
                        matchedProductId = ing.matchedProductId.trim(),
                        candidateProductIds = candidates,
                        allOptional = ing.optional,
                        contributions = mutableListOf(contribution),
                        notes = linkedSetOf<String>().apply {
                            if (ing.notes.isNotBlank()) add(ing.notes.trim())
                        }
                    )
                } else {
                    existing.totalCanonical += norm.canonicalAmount
                    if (existing.matchedProductId.isBlank() && ing.matchedProductId.isNotBlank()) {
                        existing.matchedProductId = ing.matchedProductId.trim()
                    }
                    existing.candidateProductIds.addAll(ing.candidateProductIds.filter { it.isNotBlank() })
                    existing.allOptional = existing.allOptional && ing.optional
                    existing.contributions += contribution
                    if (ing.notes.isNotBlank()) existing.notes += ing.notes.trim()
                }
            }
        }

        val computedRows = buckets.values.map { bucket ->
            val pantry = (pantryQuantities[bucket.rowKey] ?: 0.0).coerceAtLeast(0.0)
            val netPurchase = (bucket.totalCanonical - pantry).coerceAtLeast(0.0)

            // Resolve product match strictly against live store records
            val overrideProdId = selectedVarietyOverrides[bucket.rowKey]
            val explicitOverrideProd = overrideProdId?.let { productsById[it] }
            val candidates = resolveCandidates(
                bucketEn = bucket.ingEn,
                bucketGu = bucket.ingGu,
                bucketHi = bucket.ingHi,
                matchedProductId = bucket.matchedProductId,
                candidateIds = bucket.candidateProductIds.toList(),
                liveProducts = liveProducts,
                productsById = productsById,
                customAliases = customAliases
            )

            val matchedProd: CatalogProduct?
            val ambiguityCandidates: List<CatalogProduct>
            val status: IngredientAvailabilityStatus
            var warning = bucket.notes.joinToString(" • ")

            if (explicitOverrideProd != null) {
                matchedProd = explicitOverrideProd
                ambiguityCandidates = candidates.ifEmpty { listOf(explicitOverrideProd) }
                status = computeStockStatusForProduct(explicitOverrideProd, bucket.allOptional)
            } else if (bucket.matchedProductId.isNotBlank() && productsById[bucket.matchedProductId] != null) {
                val direct = productsById[bucket.matchedProductId]!!
                matchedProd = direct
                ambiguityCandidates = candidates
                status = computeStockStatusForProduct(direct, bucket.allOptional)
            } else if (candidates.size > 1) {
                matchedProd = null
                ambiguityCandidates = candidates
                status = IngredientAvailabilityStatus.NEEDS_CUSTOMER_CONFIRMATION
                if (warning.isBlank()) {
                    warning = "Multiple store varieties found (${candidates.take(3).joinToString { it.nameEn }}). Pick your preferred variety."
                }
            } else if (candidates.size == 1) {
                val single = candidates.first()
                matchedProd = single
                ambiguityCandidates = candidates
                status = computeStockStatusForProduct(single, bucket.allOptional)
            } else {
                // Check if the product exists in catalogue at all vs truly not sold by store
                val allMatchesIncludingDraft = catalogProducts.filter {
                    it.active && matchesIngredientName(it, bucket.ingEn, bucket.ingGu, bucket.ingHi, customAliases)
                }
                if (allMatchesIncludingDraft.isNotEmpty()) {
                    matchedProd = null
                    ambiguityCandidates = emptyList()
                    status = IngredientAvailabilityStatus.OUT_OF_STOCK
                    if (warning.isBlank()) {
                        warning = "Temporarily unavailable on public storefront."
                    }
                } else {
                    matchedProd = null
                    ambiguityCandidates = emptyList()
                    status = if (bucket.allOptional) {
                        IngredientAvailabilityStatus.OPTIONAL_INGREDIENT
                    } else {
                        IngredientAvailabilityStatus.NOT_SOLD_BY_BUSINESS
                    }
                }
            }

            // Pick compatible active sale option & compute exact pack count + paise total
            val chosenOption = pickSaleOption(
                product = matchedProd,
                requestedCanonicalUnit = bucket.unit,
                requestedDimension = bucket.dimension,
                preferredOptionId = selectedSaleOptionOverrides[bucket.rowKey]
            )

            val (packCount, lineEstimatePaise, unitCompatibilityNote) = if (
                matchedProd != null &&
                chosenOption != null &&
                netPurchase > 0.0 &&
                status in listOf(
                    IngredientAvailabilityStatus.AVAILABLE_IN_STOCK,
                    IngredientAvailabilityStatus.AVAILABLE_IN_CATALOGUE,
                    IngredientAvailabilityStatus.OPTIONAL_INGREDIENT
                )
            ) {
                computeOrderPackEstimate(
                    netPurchaseCanonical = netPurchase,
                    canonicalUnit = bucket.unit,
                    canonicalDimension = bucket.dimension,
                    product = matchedProd,
                    option = chosenOption
                )
            } else {
                Triple(0.0, 0L, "")
            }

            if (unitCompatibilityNote.isNotBlank()) {
                warning = if (warning.isBlank()) unitCompatibilityNote else "$warning • $unitCompatibilityNote"
            }

            val defaultSelected = status in listOf(
                IngredientAvailabilityStatus.AVAILABLE_IN_STOCK,
                IngredientAvailabilityStatus.AVAILABLE_IN_CATALOGUE
            ) && !bucket.allOptional && netPurchase > 0.0 && packCount > 0.0

            val selectedForCart = rowSelectionOverrides[bucket.rowKey] ?: defaultSelected

            ComputedRecipeIngredientRow(
                rowKey = bucket.rowKey,
                displayNameEn = matchedProd?.nameEn?.ifBlank { bucket.ingEn } ?: bucket.ingEn,
                displayNameGu = matchedProd?.nameGu?.ifBlank { bucket.ingGu } ?: bucket.ingGu,
                displayNameHi = matchedProd?.nameHi?.ifBlank { bucket.ingHi } ?: bucket.ingHi,
                requiredQuantity = bucket.totalCanonical,
                requiredUnit = bucket.unit,
                pantryQuantity = pantry,
                netPurchaseQuantity = netPurchase,
                availabilityStatus = status,
                matchedProduct = matchedProd,
                candidateProducts = ambiguityCandidates,
                selectedSaleOption = chosenOption,
                packCount = packCount,
                packLineEstimatePaise = lineEstimatePaise,
                optional = bucket.allOptional,
                selectedForCart = selectedForCart && matchedProd != null && chosenOption != null && packCount > 0.0,
                dishAttributions = bucket.contributions.toList(),
                warningNote = warning
            )
        }

        val totalPaise = computedRows
            .filter { it.selectedForCart }
            .sumOf { it.packLineEstimatePaise }

        return ConsolidatedRecipePlanResult(
            dishes = selections,
            rows = computedRows,
            estimatedTotalPaise = totalPaise,
            purchasableCount = computedRows.count {
                it.availabilityStatus == IngredientAvailabilityStatus.AVAILABLE_IN_STOCK ||
                    it.availabilityStatus == IngredientAvailabilityStatus.AVAILABLE_IN_CATALOGUE
            },
            outOfStockCount = computedRows.count { it.availabilityStatus == IngredientAvailabilityStatus.OUT_OF_STOCK },
            notSoldCount = computedRows.count { it.availabilityStatus == IngredientAvailabilityStatus.NOT_SOLD_BY_BUSINESS },
            needsConfirmationCount = computedRows.count { it.availabilityStatus == IngredientAvailabilityStatus.NEEDS_CUSTOMER_CONFIRMATION },
            hasUnverifiedRecipe = selections.any {
                it.recipe.verificationEnum != RecipeVerificationStatus.VERIFIED
            }
        )
    }

    private fun buildIngredientMergeKey(
        ing: RecipeIngredient,
        dimension: UnitDimension,
        canonicalUnit: String
    ): String {
        val identity = ing.matchedProductId.trim().takeIf { it.isNotBlank() }
            ?: CatalogSearchEngine.normalizeText(ing.ingredientNameEn.ifBlank { ing.ingredientNameGu })
                .replace(" ", "_")
                .ifBlank { ing.id.ifBlank { "ingredient" } }
        val unitKey = when (dimension) {
            UnitDimension.MASS_GRAMS -> "mass_g"
            UnitDimension.VOLUME_ML -> "vol_ml"
            UnitDimension.COUNT_PIECES -> "count_piece"
            else -> "unit_${dimension.name.lowercase()}_$canonicalUnit"
        }
        return "${identity}__$unitKey"
    }

    private fun resolveCandidates(
        bucketEn: String,
        bucketGu: String,
        bucketHi: String,
        matchedProductId: String,
        candidateIds: List<String>,
        liveProducts: List<CatalogProduct>,
        productsById: Map<String, CatalogProduct>,
        customAliases: Map<String, String>
    ): List<CatalogProduct> {
        val explicitPool = candidateIds.mapNotNull { productsById[it] }
        if (matchedProductId.isNotBlank()) {
            productsById[matchedProductId]?.let { direct ->
                return if (explicitPool.isEmpty()) listOf(direct) else (listOf(direct) + explicitPool).distinctBy { it.id }
            }
        }
        if (explicitPool.isNotEmpty()) return explicitPool.distinctBy { it.id }

        // If the matchedProductId was specified by seed/recipe ID but catalog used custom IDs,
        // search by localized names and aliases cleanly.
        return liveProducts.filter { prod ->
            matchesIngredientName(prod, bucketEn, bucketGu, bucketHi, customAliases)
        }.take(6)
    }

    private fun matchesIngredientName(
        product: CatalogProduct,
        ingEn: String,
        ingGu: String,
        ingHi: String,
        customAliases: Map<String, String>
    ): Boolean {
        val queries = listOfNotNull(
            ingEn.trim().takeIf { it.length >= 2 },
            ingGu.trim().takeIf { it.length >= 2 },
            ingHi.trim().takeIf { it.length >= 2 }
        ) + customAliases.entries
            .filter { (k, v) ->
                CatalogSearchEngine.normalizeText(k) == CatalogSearchEngine.normalizeText(ingEn) ||
                    CatalogSearchEngine.normalizeText(v) == CatalogSearchEngine.normalizeText(ingEn)
            }
            .flatMap { listOf(it.key, it.value) }

        return queries.any { q ->
            val nq = CatalogSearchEngine.normalizeText(q)
            if (nq.length < 2) false
            else {
                val pEn = CatalogSearchEngine.normalizeText(product.nameEn)
                val pGu = CatalogSearchEngine.normalizeText(product.nameGu)
                val pHi = CatalogSearchEngine.normalizeText(product.nameHi)
                pEn == nq || pGu == nq || pHi == nq ||
                    product.searchAliases.any { CatalogSearchEngine.normalizeText(it) == nq } ||
                    CatalogSearchEngine.matchesQuery(product, q)
            }
        }
    }

    private fun computeStockStatusForProduct(
        product: CatalogProduct,
        optional: Boolean
    ): IngredientAvailabilityStatus {
        return when {
            product.trackInventory && !product.allowBackorder && product.availableQuantity <= 0.0 ->
                IngredientAvailabilityStatus.OUT_OF_STOCK
            optional -> IngredientAvailabilityStatus.OPTIONAL_INGREDIENT
            product.trackInventory -> IngredientAvailabilityStatus.AVAILABLE_IN_STOCK
            else -> IngredientAvailabilityStatus.AVAILABLE_IN_CATALOGUE
        }
    }

    private fun pickSaleOption(
        product: CatalogProduct?,
        requestedCanonicalUnit: String,
        requestedDimension: UnitDimension,
        preferredOptionId: String?
    ): SaleOption? {
        if (product == null) return null
        val activeOptions = product.saleOptions.filter { it.active }
        if (activeOptions.isEmpty()) return product.defaultSaleOption

        if (!preferredOptionId.isNullOrBlank()) {
            activeOptions.firstOrNull { it.id == preferredOptionId }?.let { return it }
        }

        // Prefer matching unit family
        val matchingFamily = activeOptions.filter { opt ->
            val normOpt = normalizeQuantity(1.0, opt.unitCode)
            normOpt.dimension == requestedDimension ||
                (requestedDimension == UnitDimension.MASS_GRAMS &&
                    product.baseStockUnit.lowercase() == "kg" &&
                    opt.baseUnitConversion > 0.0 &&
                    normOpt.dimension == UnitDimension.MASS_GRAMS)
        }
        return matchingFamily.firstOrNull { it.defaultOption }
            ?: matchingFamily.firstOrNull()
            ?: activeOptions.firstOrNull { it.defaultOption }
            ?: activeOptions.firstOrNull()
    }

    /**
     * Converts net required ingredient quantity into valid step-aligned package quantity
     * on the store's active SaleOption, without fabricating cross-dimension conversions.
     */
    private fun computeOrderPackEstimate(
        netPurchaseCanonical: Double,
        canonicalUnit: String,
        canonicalDimension: UnitDimension,
        product: CatalogProduct,
        option: SaleOption
    ): Triple<Double, Long, String> {
        val optionNorm = normalizeQuantity(1.0, option.unitCode)
        val unitPricePaise = OrderValidationEngine.effectiveOptionPricePaise(option)

        // Exact dimension match
        if (optionNorm.dimension == canonicalDimension && optionNorm.canonicalAmount > 0.0) {
            val rawPacks = netPurchaseCanonical / optionNorm.canonicalAmount
            val step = option.quantityStep.coerceAtLeast(0.25)
            val minQty = option.minimumSaleQty.coerceAtLeast(step)
            val aligned = (ceil(rawPacks / step - 1e-6) * step).coerceAtLeast(minQty)
            val capped = if (option.maximumSaleQty > 0.0) aligned.coerceAtMost(option.maximumSaleQty) else aligned
            val linePaise = if (unitPricePaise > 0L) OrderValidationEngine.computeLineTotalPaise(unitPricePaise, capped) else 0L
            return Triple(capped, linePaise, "")
        }

        // Mass recipe ingredient -> Store sells by kg base conversion
        if (canonicalDimension == UnitDimension.MASS_GRAMS &&
            product.baseStockUnit.lowercase() in listOf("kg", "500 g", "250 g", "g") &&
            option.baseUnitConversion > 0.0
        ) {
            val baseNorm = normalizeQuantity(option.baseUnitConversion, product.baseStockUnit)
            if (baseNorm.dimension == UnitDimension.MASS_GRAMS && baseNorm.canonicalAmount > 0.0) {
                val rawPacks = netPurchaseCanonical / baseNorm.canonicalAmount
                val step = option.quantityStep.coerceAtLeast(0.25)
                val minQty = option.minimumSaleQty.coerceAtLeast(step)
                val aligned = (ceil(rawPacks / step - 1e-6) * step).coerceAtLeast(minQty)
                val capped = if (option.maximumSaleQty > 0.0) aligned.coerceAtMost(option.maximumSaleQty) else aligned
                val linePaise = if (unitPricePaise > 0L) OrderValidationEngine.computeLineTotalPaise(unitPricePaise, capped) else 0L
                return Triple(capped, linePaise, "")
            }
        }

        // Dimension mismatch (e.g., tsp/cup or bunch vs kg): NEVER fabricate weight; suggest 1 minimum pack with explicit note
        val step = option.quantityStep.coerceAtLeast(1.0)
        val minPack = option.minimumSaleQty.coerceAtLeast(step)
        val linePaise = if (unitPricePaise > 0L) OrderValidationEngine.computeLineTotalPaise(unitPricePaise, minPack) else 0L
        return Triple(
            minPack,
            linePaise,
            "Recipe uses $canonicalUnit while store sells in ${option.optionName}; review quantity before adding."
        )
    }

    /**
     * Parses simple customer-pasted or AI-suggested JSON / text recipe into an unverified RecipeRecord.
     */
    fun createUnverifiedAiRecipe(
        titleEn: String,
        titleGu: String,
        titleHi: String,
        baseServings: Int,
        ingredients: List<RecipeIngredient>,
        instructionsEn: String,
        instructionsGu: String = "",
        instructionsHi: String = ""
    ): RecipeRecord {
        return RecipeRecord(
            id = "ai_recipe_${CatalogSearchEngine.slugify(titleEn, "custom")}_${System.currentTimeMillis() % 10000}",
            slug = CatalogSearchEngine.slugify(titleEn, "custom-dish"),
            recipeNameEn = titleEn.trim().ifBlank { "Custom AI Dish" },
            recipeNameGu = titleGu.trim().ifBlank { titleEn.trim() },
            recipeNameHi = titleHi.trim().ifBlank { titleEn.trim() },
            cuisine = "Custom / AI Suggested",
            category = "Custom Meal",
            baseServings = baseServings.coerceIn(1, 20),
            ingredients = ingredients,
            instructionsEn = instructionsEn,
            instructionsGu = instructionsGu.ifBlank { instructionsEn },
            instructionsHi = instructionsHi.ifBlank { instructionsEn },
            sourceType = com.example.data.model.RecipeSourceType.AI_GENERATED.wireValue,
            verificationStatus = RecipeVerificationStatus.UNVERIFIED.wireValue,
            published = false,
            featured = false
        )
    }

    fun formatDishSummaryLine(row: ComputedRecipeIngredientRow, lang: StorefrontLanguage): String {
        val qtyStr = formatReadableQuantity(row.requiredQuantity, row.requiredUnit)
        if (row.dishAttributions.size <= 1) return qtyStr
        val breakdown = row.dishAttributions.joinToString(" + ") { attr ->
            "${attr.recipeName}: ${formatReadableQuantity(attr.quantity, attr.unit)}"
        }
        return when (lang) {
            StorefrontLanguage.GU -> "$qtyStr ($breakdown)"
            StorefrontLanguage.HI -> "$qtyStr ($breakdown)"
            StorefrontLanguage.EN -> "$qtyStr ($breakdown)"
        }
    }
}
