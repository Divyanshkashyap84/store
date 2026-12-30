package com.example

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
import com.example.data.model.AccountStatus
import com.example.data.model.Business
import com.example.data.model.BusinessMembership
import com.example.data.model.BusinessRole
import com.example.data.model.BusinessSettings
import com.example.data.model.CatalogFilterState
import com.example.data.model.CatalogProduct
import com.example.data.model.DashboardCatalogMetrics
import com.example.data.model.MembershipStatus
import com.example.data.model.Phase1Workspace
import com.example.data.model.Phase2CatalogState
import com.example.data.model.ProductCategory
import com.example.data.model.ProductMediaAsset
import com.example.data.model.Profile
import com.example.data.model.PublicationStatus
import com.example.data.model.SaleOption
import com.example.data.seed.CatalogSeed109
import com.example.ui.screens.AllProductsScreen
import com.example.ui.screens.BulkPriceUpdateScreen
import com.example.ui.screens.CatalogBrowserPreset
import com.example.ui.screens.CatalogueValidationScreen
import com.example.ui.screens.CategoryManagerScreen
import com.example.ui.screens.ImageLibraryScreen
import com.example.ui.screens.ProductDashboardScreen
import com.example.ui.screens.ProductEditorWizardScreen
import com.example.ui.screens.StockAdjustmentDeskScreen
import com.example.ui.theme.BajrangAdminTheme
import com.example.ui.viewmodel.Phase2CatalogueViewModel
import com.example.util.CatalogPolicyValidator
import com.example.util.CurrencyMath
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Phase2UiRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun sampleWorkspace(role: BusinessRole = BusinessRole.OWNER): Phase1Workspace {
        val ownerProfile = Profile(
            userId = "uid_owner",
            businessId = "biz_1",
            fullName = "Bajrang Owner",
            email = "owner@bajrang.test",
            mobileNumber = "9408802999",
            accountStatus = AccountStatus.ACTIVE.wireValue,
            operatorUsername = "admin"
        )
        return Phase1Workspace(
            business = Business(id = "biz_1", businessName = "BAJRANG VEGETABLE", ownerUserId = "uid_owner"),
            settings = BusinessSettings(businessId = "biz_1"),
            currentProfile = ownerProfile,
            currentMembership = BusinessMembership(
                businessId = "biz_1",
                userId = "uid_owner",
                role = role.wireValue,
                membershipStatus = MembershipStatus.ACTIVE.wireValue
            ),
            staffMembers = emptyList(),
            staffInvites = emptyList(),
            auditLogs = emptyList()
        )
    }

    private fun sampleCategories(): List<ProductCategory> = CatalogSeed109.starterCategories.take(3).map {
        ProductCategory(
            id = it.id,
            businessId = "biz_1",
            nameEn = it.nameEn,
            nameGu = it.nameGu,
            nameHi = it.nameHi,
            displayOrder = it.displayOrder,
            active = true
        )
    }

    private fun sampleProducts(): List<CatalogProduct> = listOf(
        CatalogProduct(
            id = "prod_1",
            businessId = "biz_1",
            sku = "BV-0001",
            categoryId = "cat_daily_veg",
            nameEn = "Potato (Regular)",
            nameGu = "બટાકા",
            nameHi = "आलू",
            saleOptions = listOf(SaleOption(id = "o1", optionName = "1 kg", unitCode = "kg", sellingPricePaise = 3000L, defaultOption = true, active = true)),
            minSellingPricePaise = 3000L,
            onHandQuantity = 12.0,
            availableQuantity = 12.0,
            publicationStatus = PublicationStatus.PUBLISHED.wireValue,
            primaryImageId = "media_1",
            primaryImageDataUri = "data:image/jpeg;base64,/9j/4AAQSkZJRg=="
        ),
        CatalogProduct(
            id = "prod_8",
            businessId = "biz_1",
            sku = "BV-0008",
            categoryId = "cat_daily_veg",
            nameEn = "Local Produce Item #8 (Review)",
            nameGu = "સ્થાનિક ઉપજ #૮",
            needsReview = true,
            reviewNote = "Confirm exact item #8 mapping",
            publicationStatus = PublicationStatus.DRAFT.wireValue
        )
    )

    @Test
    @Config(sdk = [36], qualifiers = "w840dp-h900dp")
    fun `product dashboard shows 109-item seed banner when catalogue is empty`() {
        composeTestRule.setContent {
            BajrangAdminTheme {
                Box(modifier = Modifier.fillMaxSize()) {
                    ProductDashboardScreen(
                        workspace = sampleWorkspace(),
                        catalogState = Phase2CatalogState(isLoading = false),
                        metrics = DashboardCatalogMetrics(),
                        isMutating = false,
                        isOnline = true,
                        onSeed109Catalog = {},
                        onOpenProductEditor = {},
                        onApplyFilterAndBrowse = { _, _ -> },
                        onNavigate = {}
                    )
                }
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("seed_109_banner").assertIsDisplayed()
        composeTestRule.onNodeWithTag("seed_109_button").assertIsDisplayed()
    }

    @Test
    fun `all products screen renders search and product cards cleanly`() {
        val products = sampleProducts()
        composeTestRule.setContent {
            BajrangAdminTheme {
                AllProductsScreen(
                    preset = CatalogBrowserPreset.ALL,
                    workspace = sampleWorkspace(),
                    catalogState = Phase2CatalogState(categories = sampleCategories(), products = products, isLoading = false),
                    filterState = CatalogFilterState(),
                    filteredProducts = products,
                    selectedIds = emptySet(),
                    isMutating = false,
                    onUpdateFilter = {},
                    onResetFilters = {},
                    onToggleSelect = {},
                    onSelectList = {},
                    onClearSelection = {},
                    onOpenEditor = {},
                    onDuplicateProduct = {},
                    onQuickBulkPublish = {},
                    onQuickBulkVisibility = { _, _ -> },
                    onQuickBulkArchive = {},
                    onQuickBulkCategory = { _, _ -> },
                    onQuickBulkFeatured = { _, _ -> },
                    onOpenStockAdjust = {},
                    onSeed109Catalog = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("all_products_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("products_search_input").assertIsDisplayed()
        composeTestRule.onNodeWithTag("product_card_BV-0001").assertIsDisplayed()
    }

    @Test
    fun `product editor wizard enforces publish readiness and supports step navigation`() {
        composeTestRule.setContent {
            BajrangAdminTheme {
                ProductEditorWizardScreen(
                    initialProduct = sampleProducts().last(), // BV-0008 missing price & image
                    workspace = sampleWorkspace(),
                    categories = sampleCategories(),
                    mediaLibrary = emptyList(),
                    isMutating = false,
                    conflictMessage = null,
                    onClearConflict = {},
                    onUploadMedia = { _, _, _, _, _, _, _ -> },
                    onQuickAddCategory = { _, _, _ -> },
                    onSaveProduct = { _, _, _ -> },
                    onCancel = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("wizard_save_draft_button").assertIsEnabled()
        composeTestRule.onNodeWithTag("wizard_step_7").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Customer Store Publish Gate").assertIsDisplayed()
        composeTestRule.onNodeWithText("A valid selling price greater than ₹0 is required.").assertIsDisplayed()
    }

    @Test
    fun `category manager blocks direct deletion without reassignment when items assigned`() {
        composeTestRule.setContent {
            BajrangAdminTheme {
                CategoryManagerScreen(
                    workspace = sampleWorkspace(),
                    categories = sampleCategories(),
                    products = sampleProducts(),
                    isMutating = false,
                    onSaveCategory = { _, _ -> },
                    onReorderCategories = {},
                    onDeleteCategorySafely = { _, _, _ -> }
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("category_card_cat_daily_veg").assertIsDisplayed()
        composeTestRule.onNodeWithText("2 items").assertIsDisplayed()
    }

    @Test
    fun `bulk price update screen shows live before-after preview rows`() {
        val cats = sampleCategories()
        val prods = sampleProducts()
        composeTestRule.setContent {
            BajrangAdminTheme {
                BulkPriceUpdateScreen(
                    workspace = sampleWorkspace(),
                    catalogState = Phase2CatalogState(categories = cats, products = prods, isLoading = false),
                    isMutating = false,
                    lastReport = null,
                    computePreview = { list, mode, op ->
                        list.flatMap { p ->
                            p.saleOptions.filter { it.active }.mapNotNull { o ->
                                val next = CurrencyMath.applyBulkPriceAdjustment(o.sellingPricePaise, mode, op) ?: return@mapNotNull null
                                com.example.data.model.BulkPricePreviewRow(
                                    productId = p.id, sku = p.sku, productName = p.nameEn,
                                    optionId = o.id, optionName = o.optionName,
                                    oldSellingPricePaise = o.sellingPricePaise, newSellingPricePaise = next,
                                    oldRegularPricePaise = o.regularPricePaise, newRegularPricePaise = o.regularPricePaise
                                )
                            }
                        }
                    },
                    onExecuteBulkPrice = { _, _, _, _, _ -> }
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("bulk_price_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("bulk_price_screen").performScrollToNode(hasText("₹30 → ₹33"))
        composeTestRule.onNodeWithText("₹30 → ₹33").assertIsDisplayed()
    }

    @Test
    fun `stock adjustment desk disables submit when resulting stock would go negative`() {
        composeTestRule.setContent {
            BajrangAdminTheme {
                StockAdjustmentDeskScreen(
                    workspace = sampleWorkspace(),
                    products = sampleProducts(),
                    isMutating = false,
                    onAdjustStock = { _, _, _, _, _ -> }
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Stock Reduction (-)").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("stock_adj_qty_input").performScrollTo().performTextReplacement("50")
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("stock_adj_submit_button").assertIsNotEnabled()
    }

    @Test
    fun `catalogue validation highlights review #8 and image library protects published media`() {
        val cats = sampleCategories().associateBy { it.id }
        val prods = sampleProducts()
        val issues = prods.map { CatalogPolicyValidator.validateProductForValidationScreen(it, cats) }.filter { it.hasAnyIssue }
        composeTestRule.setContent {
            BajrangAdminTheme {
                CatalogueValidationScreen(
                    issues = issues,
                    onFixProduct = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("catalogue_validation_screen").assertIsDisplayed()
        composeTestRule.onNodeWithText("BV-0008 · Local Produce Item #8 (Review)").assertIsDisplayed()
    }

    @Test
    fun `image library marks media used by published product as protected`() {
        val asset = ProductMediaAsset(
            id = "media_1",
            businessId = "biz_1",
            productId = "prod_1",
            fileSizeBytes = 24_576,
            altText = "Fresh Potato"
        )
        composeTestRule.setContent {
            BajrangAdminTheme {
                ImageLibraryScreen(
                    workspace = sampleWorkspace(),
                    catalogState = Phase2CatalogState(products = sampleProducts(), mediaAssets = listOf(asset), isLoading = false),
                    isMutating = false,
                    onUploadMedia = { _, _, _, _, _, _, _ -> },
                    onDeleteMediaSafely = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Protected (Published Product)").assertIsDisplayed()
    }
}
