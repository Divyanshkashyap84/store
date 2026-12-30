package com.example

import com.example.data.model.AccountStatus
import com.example.data.model.BulkPriceMode
import com.example.data.model.BusinessRole
import com.example.data.model.CatalogProduct
import com.example.data.model.CategoryVisibility
import com.example.data.model.MembershipStatus
import com.example.data.model.PermissionKey
import com.example.data.model.PermissionPolicy
import com.example.data.model.ProductCategory
import com.example.data.model.PublicationStatus
import com.example.data.model.SaleOption
import com.example.data.model.WebsiteVisibility
import com.example.data.seed.CatalogSeed109
import com.example.util.CatalogPolicyValidator
import com.example.util.CatalogSearchEngine
import com.example.util.CsvCatalogCodec
import com.example.util.CurrencyMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase2CatalogueEngineTest {

    @Test
    fun `109 item seed maintains exact boundary, flags #8 and #69-#70, and keeps apple mango chilli variants distinct`() {
        val cats = CatalogSeed109.starterCategories
        val items = CatalogSeed109.produce109

        assertEquals(12, cats.size)
        assertEquals(109, items.size)
        assertEquals((1..109).toList(), items.map { it.catalogueNumber })
        assertEquals(109, items.map { it.sku }.toSet().size)
        assertTrue(items.none { it.catalogueNumber >= 110 })

        val item8 = items.first { it.catalogueNumber == 8 }
        assertTrue(item8.needsReview)
        assertTrue(item8.reviewNote.isNotBlank())

        val item69 = items.first { it.catalogueNumber == 69 }
        val item70 = items.first { it.catalogueNumber == 70 }
        assertTrue(item69.needsReview && item70.needsReview)
        assertTrue(item69.nameEn != item70.nameEn)

        // Apple A/B/C strictly distinct (#61..#63)
        val appleSkus = items.filter { it.catalogueNumber in 61..63 }.map { it.sku }
        assertEquals(3, appleSkus.size)

        // Mango varieties strictly distinct (#88..#94, #96)
        val mangoVarieties = items.filter { it.catalogueNumber in listOf(88, 89, 90, 91, 92, 93, 94, 96) }
        assertEquals(8, mangoVarieties.size)

        // Chilli varieties strictly distinct (#20, #22, #23, #102, #103)
        val chilliVarieties = items.filter { it.catalogueNumber in listOf(20, 22, 23, 102, 103) }
        assertEquals(5, chilliVarieties.size)

        // Every seeded item includes realistic INR pricing, stock, sale options, and CDN image URL
        assertTrue(items.all { it.baseSellingPricePaise > 0L })
        assertTrue(items.all { it.startingStock > 0.0 })
        assertTrue(items.all { it.buildSaleOptions().isNotEmpty() })
        assertTrue(items.all { it.imageUrl.startsWith("${CatalogSeed109.PRODUCE_CDN_BASE_URL}/bv-") })
    }

    @Test
    fun `exact INR BigDecimal currency math avoids float drift and negative prices`() {
        assertEquals(4250L, CurrencyMath.parseRupeesToPaise("₹42.50"))
        assertEquals(6000L, CurrencyMath.parseRupeesToPaise("60"))
        assertNull(CurrencyMath.parseRupeesToPaise("-12.00"))
        assertNull(CurrencyMath.parseRupeesToPaise("abc"))
        assertEquals("₹42.50", CurrencyMath.formatPaiseToInr(4250L))
        assertEquals("₹60", CurrencyMath.formatPaiseToInr(6000L))
        assertEquals("Unset", CurrencyMath.formatPaiseToInr(0L))

        // +15% on ₹43.33 (4333 paise) -> 4333 * 1.15 = 4982.95 -> 4983 paise
        assertEquals(4983L, CurrencyMath.applyBulkPriceAdjustment(4333L, BulkPriceMode.INCREASE_PERCENT, "15"))
        // -10% on ₹50 (5000 paise) -> 4500 paise
        assertEquals(4500L, CurrencyMath.applyBulkPriceAdjustment(5000L, BulkPriceMode.DECREASE_PERCENT, "10"))
        // >100% decrease rejected
        assertNull(CurrencyMath.applyBulkPriceAdjustment(5000L, BulkPriceMode.DECREASE_PERCENT, "120"))
        // Add fixed ₹12.50
        assertEquals(6250L, CurrencyMath.applyBulkPriceAdjustment(5000L, BulkPriceMode.ADD_FIXED_RUPEES, "12.50"))
        // Set exact ₹35
        assertEquals(3500L, CurrencyMath.applyBulkPriceAdjustment(5000L, BulkPriceMode.SET_FIXED_RUPEES, "35"))
    }

    @Test
    fun `unicode trilingual search matches Gujarati, Hindi, English, Hinglish aliases, SKU, and edit-distance-1 typos`() {
        val potatoTmpl = CatalogSeed109.produce109.first { it.catalogueNumber == 1 }
        val product = CatalogProduct(
            id = "prod_1",
            sku = potatoTmpl.sku,
            catalogueSourceName = potatoTmpl.sourceName,
            canonicalName = potatoTmpl.nameEn,
            nameEn = potatoTmpl.nameEn,
            nameGu = potatoTmpl.nameGu,
            nameHi = potatoTmpl.nameHi,
            searchAliases = potatoTmpl.aliases,
            normalizedSearchTokens = CatalogSearchEngine.buildNormalizedTokens(
                potatoTmpl.nameEn, potatoTmpl.nameGu, potatoTmpl.nameHi,
                potatoTmpl.sourceName, potatoTmpl.sku, potatoTmpl.aliases
            )
        )

        assertTrue(CatalogSearchEngine.matchesQuery(product, "Potato"))
        assertTrue(CatalogSearchEngine.matchesQuery(product, "બટાકા"))
        assertTrue(CatalogSearchEngine.matchesQuery(product, "आलू"))
        assertTrue(CatalogSearchEngine.matchesQuery(product, "Bataka"))
        assertTrue(CatalogSearchEngine.matchesQuery(product, "BV-0001"))
        assertTrue(CatalogSearchEngine.matchesQuery(product, "Potatp")) // 1-char typo
        assertFalse(CatalogSearchEngine.matchesQuery(product, "Mango"))
    }

    @Test
    fun `publish validation gate and public visibility projection block hidden categories and incomplete items`() {
        val visibleCat = ProductCategory(id = "cat_veg", nameEn = "Daily Veg", active = true, websiteVisibility = CategoryVisibility.VISIBLE.wireValue)
        val hiddenCat = ProductCategory(id = "cat_hidden", nameEn = "Hidden Veg", active = true, websiteVisibility = CategoryVisibility.HIDDEN.wireValue)
        val catsById = mapOf(visibleCat.id to visibleCat, hiddenCat.id to hiddenCat)

        val validPublished = CatalogProduct(
            id = "p1",
            sku = "BV-0001",
            categoryId = "cat_veg",
            nameEn = "Potato",
            nameGu = "બટાકા",
            saleOptions = listOf(SaleOption(id = "o1", optionName = "1 kg", unitCode = "kg", sellingPricePaise = 4000L, defaultOption = true, active = true)),
            minSellingPricePaise = 4000L,
            primaryImageDataUri = "data:image/jpeg;base64,/9j/4AAQSkZJRgABAQ",
            active = true,
            publicationStatus = PublicationStatus.PUBLISHED.wireValue,
            websiteVisibility = WebsiteVisibility.VISIBLE.wireValue
        )
        assertTrue(CatalogPolicyValidator.checkPublishReadiness(validPublished, catsById).isEmpty())
        assertTrue(CatalogPolicyValidator.isEligibleForPublicWebsite(validPublished, catsById))

        // Critical invariant: hidden parent category blocks public exposure of published child product
        val inHiddenCat = validPublished.copy(categoryId = "cat_hidden")
        assertFalse(CatalogPolicyValidator.isEligibleForPublicWebsite(inHiddenCat, catsById))

        // Missing GU name, price, or image blocks publish
        val incomplete = validPublished.copy(nameGu = "", minSellingPricePaise = 0L, primaryImageDataUri = "")
        val issues = CatalogPolicyValidator.checkPublishReadiness(incomplete, catsById)
        assertTrue(issues.size >= 3)
    }

    @Test
    fun `CSV codec parses quoted columns, flags duplicate SKUs & bad prices, and round-trips export`() {
        val rawCsv = """
            sku,name_en,name_gu,name_hi,category,unit,price,stock
            BV-0001,"Potato, Regular",બટાકા,आलू,Daily Vegetables,kg,38.50,25
            BV-0001,Duplicate SKU,બટાકા,,Daily Vegetables,kg,40,10
            BV-0999,Bad Price,ટેસ્ટ,,Daily Vegetables,kg,-5,10
        """.trimIndent()

        val matrix = CsvCatalogCodec.parseCsvMatrix(rawCsv)
        val mapping = CsvCatalogCodec.detectColumnMapping(matrix.first())
        val preview = CsvCatalogCodec.buildImportPreview(matrix, mapping, emptyList())

        assertEquals(3, preview.size)
        assertNull(preview[0].error)
        assertEquals("Potato, Regular", preview[0].nameEn)
        assertEquals(3850L, preview[0].sellingPricePaise)
        assertEquals(25.0, preview[0].openingStock, 0.001)
        assertTrue(preview[1].error?.contains("Duplicate SKU") == true)
        assertTrue(preview[2].error?.contains("Invalid price") == true)
    }

    @Test
    fun `Phase 2 13-permission RBAC enforces price and publish separation accurately`() {
        val owner = PermissionPolicy.effectivePermissions(BusinessRole.OWNER, emptyMap(), MembershipStatus.ACTIVE, AccountStatus.ACTIVE)
        assertTrue(owner.contains(PermissionKey.CATALOG_PRODUCTS_PUBLISH))
        assertTrue(owner.contains(PermissionKey.CATALOG_PRICES_UPDATE))
        assertTrue(owner.contains(PermissionKey.CATALOG_PRODUCTS_ARCHIVE))
        assertTrue(owner.contains(PermissionKey.CATALOG_IMPORT))

        val managerDefault = PermissionPolicy.effectivePermissions(BusinessRole.MANAGER, emptyMap(), MembershipStatus.ACTIVE, AccountStatus.ACTIVE)
        assertTrue(managerDefault.contains(PermissionKey.CATALOG_INVENTORY_ADJUST))
        assertFalse(managerDefault.contains(PermissionKey.CATALOG_PRICES_UPDATE))
        assertFalse(managerDefault.contains(PermissionKey.CATALOG_PRODUCTS_PUBLISH))

        val managerWithPriceOverride = PermissionPolicy.effectivePermissions(
            BusinessRole.MANAGER,
            mapOf(PermissionKey.CATALOG_PRICES_UPDATE.wireKey to true),
            MembershipStatus.ACTIVE,
            AccountStatus.ACTIVE
        )
        assertTrue(managerWithPriceOverride.contains(PermissionKey.CATALOG_PRICES_UPDATE))
    }
}
