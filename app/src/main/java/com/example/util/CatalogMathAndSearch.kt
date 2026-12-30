package com.example.util

import com.example.data.model.BulkPriceMode
import com.example.data.model.CatalogProduct
import com.example.data.model.CategoryVisibility
import com.example.data.model.ProductCategory
import com.example.data.model.PublicationStatus
import com.example.data.model.StockBadgeStatus
import com.example.data.model.ValidationIssue
import com.example.data.model.WebsiteVisibility
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.Normalizer

object CurrencyMath {
    private val HUNDRED = BigDecimal(100)

    fun parseRupeesToPaise(input: String): Long? {
        val cleaned = input.trim().replace("₹", "").replace(",", "")
        if (cleaned.isEmpty()) return null
        return try {
            val bd = BigDecimal(cleaned)
            if (bd < BigDecimal.ZERO) return null
            val scaled = bd.multiply(HUNDRED).setScale(0, RoundingMode.HALF_UP)
            scaled.longValueExact()
        } catch (_: Exception) {
            null
        }
    }

    fun formatPaiseToInr(paise: Long): String {
        if (paise <= 0L) return "Unset"
        return "₹${formatPaisePlain(paise)}"
    }

    fun formatPaisePlain(paise: Long): String {
        val bd = BigDecimal.valueOf(paise).divide(HUNDRED, 2, RoundingMode.HALF_UP)
        val stripped = bd.stripTrailingZeros()
        return if (stripped.scale() <= 0) {
            bd.setScale(0, RoundingMode.HALF_UP).toPlainString()
        } else {
            bd.toPlainString()
        }
    }

    fun applyBulkPriceAdjustment(
        currentPaise: Long,
        mode: BulkPriceMode,
        operandInput: String
    ): Long? {
        val cleaned = operandInput.trim().replace("₹", "").replace("%", "").replace(",", "")
        val operand = try {
            BigDecimal(cleaned)
        } catch (_: Exception) {
            return null
        }
        if (operand < BigDecimal.ZERO) return null

        val current = BigDecimal.valueOf(currentPaise)
        val computed: BigDecimal = when (mode) {
            BulkPriceMode.INCREASE_PERCENT -> {
                val factor = BigDecimal.ONE.add(operand.divide(HUNDRED, 6, RoundingMode.HALF_UP))
                current.multiply(factor)
            }
            BulkPriceMode.DECREASE_PERCENT -> {
                if (operand > HUNDRED) return null
                val factor = BigDecimal.ONE.subtract(operand.divide(HUNDRED, 6, RoundingMode.HALF_UP))
                current.multiply(factor)
            }
            BulkPriceMode.ADD_FIXED_RUPEES -> {
                current.add(operand.multiply(HUNDRED))
            }
            BulkPriceMode.SET_FIXED_RUPEES -> {
                operand.multiply(HUNDRED)
            }
        }
        val rounded = computed.setScale(0, RoundingMode.HALF_UP)
        if (rounded <= BigDecimal.ZERO && mode != BulkPriceMode.SET_FIXED_RUPEES) return 0L
        if (rounded < BigDecimal.ZERO) return null
        return try {
            rounded.longValueExact()
        } catch (_: ArithmeticException) {
            null
        }
    }
}

object CatalogSearchEngine {
    fun normalizeText(raw: String): String {
        val nfkc = Normalizer.normalize(raw.trim(), Normalizer.Form.NFKC).lowercase()
        val strippedMarks = Normalizer.normalize(nfkc, Normalizer.Form.NFKD)
            .replace(Regex("\\p{M}+"), "")
        return strippedMarks
            .replace(Regex("[^\\p{L}\\p{N}\\s]+"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    fun slugify(raw: String, fallback: String = "item"): String {
        val ascii = Normalizer.normalize(raw, Normalizer.Form.NFD)
            .replace(Regex("\\p{M}+"), "")
            .lowercase()
            .replace(Regex("[^a-z0-9]+"), "-")
            .trim('-')
        return ascii.ifBlank { fallback }.take(80)
    }

    fun buildNormalizedTokens(
        nameEn: String,
        nameGu: String,
        nameHi: String,
        sourceName: String,
        sku: String,
        aliases: List<String>
    ): List<String> {
        val rawPool = listOf(nameEn, nameGu, nameHi, sourceName, sku) + aliases
        val tokens = linkedSetOf<String>()
        rawPool.forEach { entry ->
            val norm = normalizeText(entry)
            if (norm.isNotEmpty()) {
                tokens.add(norm)
                norm.split(" ").filter { it.length >= 2 }.forEach { tokens.add(it) }
            }
        }
        return tokens.take(80).toList()
    }

    fun matchesQuery(product: CatalogProduct, query: String): Boolean {
        val q = normalizeText(query)
        if (q.isEmpty()) return true

        val fields = listOf(
            product.nameEn,
            product.nameGu,
            product.nameHi,
            product.catalogueSourceName,
            product.canonicalName,
            product.sku
        ) + product.searchAliases

        if (fields.any { normalizeText(it).contains(q) }) return true
        if (product.normalizedSearchTokens.any { it.contains(q) }) return true

        // Lightweight typo tolerance (edit distance <= 1 for words >= 4 chars)
        if (q.length >= 4) {
            return product.normalizedSearchTokens.any { token ->
                token.length >= 4 && levenshteinBounded(q, token, 1) <= 1
            }
        }
        return false
    }

    fun suggestTransliterationHelper(sourceOrEnglish: String): List<String> {
        val norm = normalizeText(sourceOrEnglish)
        if (norm.isEmpty()) return emptyList()
        val dictionary = mapOf(
            "potato" to listOf("Aloo", "Bataka", "Batata", "બટાકા", "आलू"),
            "onion" to listOf("Kanda", "Dungri", "Pyaz", "ડુંગળી", "प्याज"),
            "tomato" to listOf("Tameta", "Tamatar", "ટમેટા", "टमाटर"),
            "coriander" to listOf("Kothmir", "Dhaniya", "કોથમીર", "धनिया"),
            "chilli" to listOf("Marcha", "Mirch", "મરચા", "मिर्च"),
            "okra" to listOf("Bhinda", "Bhindi", "ભીંડા", "भिंडी"),
            "eggplant" to listOf("Ringan", "Brinjal", "Baingan", "રીંગણ", "बैंगन"),
            "banana" to listOf("Kela", "કેળા", "केला"),
            "mango" to listOf("Keri", "Aam", "કેરી", "आम"),
            "apple" to listOf("Safarjan", "Seb", "સફરજન", "सेब"),
            "guava" to listOf("Jamfal", "Amrood", "જામફળ", "अमरूद"),
            "ginger" to listOf("Adu", "Adrak", "આદુ", "अदरक"),
            "garlic" to listOf("Lasan", "Lahsun", "લસણ", "लहसुन"),
            "lemon" to listOf("Limbu", "Nimbu", "લીંબુ", "नींबू")
        )
        dictionary.entries.forEach { (key, suggestions) ->
            if (norm.contains(key)) return suggestions
        }
        return emptyList()
    }

    data class SearchSuggestionItem(
        val label: String,
        val query: String,
        val productId: String = "",
        val pricePaise: Long = 0L
    )

    fun buildLiveSearchSuggestions(
        products: List<CatalogProduct>,
        query: String,
        languageCode: String = "gu",
        customAliases: Map<String, String> = emptyMap(),
        maxCount: Int = 8
    ): List<SearchSuggestionItem> {
        val activeCatalog = products.filter {
            it.active && it.publicationStatusEnum == PublicationStatus.PUBLISHED && it.websiteVisibilityEnum != WebsiteVisibility.HIDDEN
        }
        val clean = query.trim()
        if (clean.isEmpty()) {
            // Surface top featured or popular live items as quick chips
            return activeCatalog
                .sortedWith(compareBy({ !it.featured }, { it.sortOrder }))
                .take(maxCount.coerceAtMost(6))
                .map { prod ->
                    val localized = when (languageCode) {
                        "gu" -> prod.nameGu.ifBlank { prod.nameEn }
                        "hi" -> prod.nameHi.ifBlank { prod.nameEn }
                        else -> prod.nameEn
                    }
                    SearchSuggestionItem(
                        label = localized,
                        query = localized,
                        productId = prod.id,
                        pricePaise = prod.minSellingPricePaise
                    )
                }
        }

        val normQuery = normalizeText(clean)
        val mappedAlias = customAliases.entries.firstOrNull { (k, _) ->
            normalizeText(k).contains(normQuery) || normQuery.contains(normalizeText(k))
        }?.value
        val effectiveQueries = listOfNotNull(clean, mappedAlias).distinct()

        val matches = activeCatalog
            .filter { prod -> effectiveQueries.any { q -> matchesQuery(prod, q) } }
            .sortedWith(compareBy({ !it.featured }, { it.sortOrder }))
            .take(maxCount)

        return matches.map { prod ->
            val localized = when (languageCode) {
                "gu" -> "${prod.nameGu.ifBlank { prod.nameEn }} (${prod.nameEn})"
                "hi" -> "${prod.nameHi.ifBlank { prod.nameEn }} (${prod.nameEn})"
                else -> if (prod.nameGu.isNotBlank()) "${prod.nameEn} • ${prod.nameGu}" else prod.nameEn
            }
            SearchSuggestionItem(
                label = localized,
                query = prod.nameEn.ifBlank { prod.nameGu },
                productId = prod.id,
                pricePaise = prod.minSellingPricePaise
            )
        }
    }

    private fun levenshteinBounded(a: String, b: String, maxDist: Int): Int {
        if (kotlin.math.abs(a.length - b.length) > maxDist) return maxDist + 1
        var prev = IntArray(b.length + 1) { it }
        var curr = IntArray(b.length + 1)
        for (i in 1..a.length) {
            curr[0] = i
            var rowMin = curr[0]
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                curr[j] = minOf(prev[j] + 1, curr[j - 1] + 1, prev[j - 1] + cost)
                if (curr[j] < rowMin) rowMin = curr[j]
            }
            if (rowMin > maxDist) return maxDist + 1
            val tmp = prev
            prev = curr
            curr = tmp
        }
        return prev[b.length]
    }
}

object CatalogPolicyValidator {
    fun computeStockBadge(product: CatalogProduct): StockBadgeStatus {
        if (!product.trackInventory) return StockBadgeStatus.TRACKING_DISABLED
        return when {
            product.availableQuantity <= 0.0 -> StockBadgeStatus.OUT_OF_STOCK
            product.availableQuantity <= product.lowStockThreshold -> StockBadgeStatus.LOW_STOCK
            else -> StockBadgeStatus.IN_STOCK
        }
    }

    fun checkPublishReadiness(
        product: CatalogProduct,
        categoriesById: Map<String, ProductCategory>
    ): List<String> {
        val issues = mutableListOf<String>()
        if (product.nameEn.trim().isEmpty()) issues += "English product name is required."
        if (product.nameGu.trim().isEmpty()) issues += "Gujarati product name is required."
        val cat = categoriesById[product.categoryId]
        if (cat == null) {
            issues += "An assigned category is required."
        } else if (!cat.active) {
            issues += "Assigned category '${cat.nameEn}' is inactive/archived."
        }
        val activeOptions = product.saleOptions.filter { it.active }
        if (activeOptions.isEmpty()) {
            issues += "At least one active selling measurement option is required."
        }
        val validPricedOption = activeOptions.any { it.sellingPricePaise > 0L }
        if (!validPricedOption || product.minSellingPricePaise <= 0L) {
            issues += "A valid selling price greater than ₹0 is required."
        }
        if (product.primaryImageDataUri.trim().length < 10) {
            issues += "A primary product image is required before publishing."
        }
        if (!product.active) {
            issues += "Inactive products cannot be published."
        }
        if (product.websiteVisibilityEnum == WebsiteVisibility.SCHEDULED &&
            product.visibleUntilMs > 0L &&
            product.visibleFromMs >= product.visibleUntilMs
        ) {
            issues += "Scheduled end date must be after start date."
        }
        return issues
    }

    fun isEligibleForPublicWebsite(
        product: CatalogProduct,
        categoriesById: Map<String, ProductCategory>,
        nowMs: Long = System.currentTimeMillis()
    ): Boolean {
        if (product.publicationStatusEnum != PublicationStatus.PUBLISHED) return false
        if (!product.active) return false
        val cat = categoriesById[product.categoryId] ?: return false
        if (!cat.active || cat.visibilityEnum != CategoryVisibility.VISIBLE) return false
        return when (product.websiteVisibilityEnum) {
            WebsiteVisibility.VISIBLE -> true
            WebsiteVisibility.HIDDEN -> false
            WebsiteVisibility.SCHEDULED -> {
                val afterStart = product.visibleFromMs <= 0L || nowMs >= product.visibleFromMs
                val beforeEnd = product.visibleUntilMs <= 0L || nowMs <= product.visibleUntilMs
                afterStart && beforeEnd
            }
        }
    }

    fun validateProductForValidationScreen(
        product: CatalogProduct,
        categoriesById: Map<String, ProductCategory>
    ): ValidationIssue {
        val cat = categoriesById[product.categoryId]
        val missingCat = cat == null || !cat.active
        val hiddenConflict = product.publicationStatusEnum == PublicationStatus.PUBLISHED &&
            product.websiteVisibilityEnum != WebsiteVisibility.HIDDEN &&
            cat != null &&
            cat.visibilityEnum == CategoryVisibility.HIDDEN
        return ValidationIssue(
            product = product,
            missingEnName = product.nameEn.trim().isEmpty(),
            missingGuName = product.nameGu.trim().isEmpty(),
            missingCategoryOrInactive = missingCat,
            missingPrice = product.minSellingPricePaise <= 0L || product.saleOptions.none { it.active && it.sellingPricePaise > 0L },
            missingImage = product.primaryImageDataUri.trim().length < 10,
            flaggedForReview = product.needsReview,
            hiddenCategoryConflict = hiddenConflict
        )
    }
}
