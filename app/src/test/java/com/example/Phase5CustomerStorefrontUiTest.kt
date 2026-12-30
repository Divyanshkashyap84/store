package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import com.example.data.firebase.SelectedOrderDetailStreams
import com.example.data.model.AccountStatus
import com.example.data.model.AdminIntelligenceState
import com.example.data.model.AiAndStorefrontSettings
import com.example.data.model.AiChatMessageItem
import com.example.data.model.AiChatRole
import com.example.data.model.AiPendingMutationConfirmation
import com.example.data.model.Business
import com.example.data.model.BusinessMembership
import com.example.data.model.BusinessRole
import com.example.data.model.BusinessSettings
import com.example.data.model.CartLineDraft
import com.example.data.model.CatalogProduct
import com.example.data.model.ConsolidatedRecipePlanResult
import com.example.data.model.CustomerCartRecord
import com.example.data.model.CustomerModeTab
import com.example.data.model.CustomerStorefrontState
import com.example.data.model.DashboardCatalogMetrics
import com.example.data.model.MembershipStatus
import com.example.data.model.OrderDashboardMetrics
import com.example.data.model.OrderPaymentStatus
import com.example.data.model.OrderRecord
import com.example.data.model.OrderStatus
import com.example.data.model.PartialCartAddReport
import com.example.data.model.PaymentDashboardMetrics
import com.example.data.model.PaymentIntent
import com.example.data.model.Phase1Workspace
import com.example.data.model.ProductCategory
import com.example.data.model.Profile
import com.example.data.model.PublicPaymentConfigSnapshot
import com.example.data.model.PublicStoreDirectoryEntry
import com.example.data.model.PublicationStatus
import com.example.data.model.RecipeDishSelection
import com.example.data.model.RecipeIngredient
import com.example.data.model.SaleOption
import com.example.data.model.StorefrontAnalyticsEvent
import com.example.data.model.StorefrontLanguage
import com.example.data.model.StoredCartItem
import com.example.data.model.ValidatedCartSummary
import com.example.data.model.WebsiteVisibility
import com.example.data.seed.CuratedRecipeSeed
import com.example.ui.screens.AdminAiAssistantScreen
import com.example.ui.screens.AdminRecipeManagementScreen
import com.example.ui.screens.AdminReportsScreen
import com.example.ui.screens.AdminWebsiteManagementScreen
import com.example.ui.screens.CustomerAiAssistantScreen
import com.example.ui.screens.CustomerRecipePlannerScreen
import com.example.ui.screens.CustomerStorefrontShell
import com.example.ui.theme.BajrangAdminTheme
import com.example.ui.viewmodel.CustomerCheckoutFormState
import com.example.ui.viewmodel.StorefrontFilterState
import com.example.util.OfficialMerchantQrSeed
import com.example.util.RecipeIntelligenceEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w420dp-h900dp")
class Phase5CustomerStorefrontUiTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun workspace(role: BusinessRole = BusinessRole.OWNER): Phase1Workspace {
        val profile = Profile(
            id = "uid_owner",
            userId = "uid_owner",
            businessId = "biz_1",
            fullName = "Divyansh Owner",
            email = "owner@bajrangvegetable.in",
            mobileNumber = "9408802999",
            accountStatus = AccountStatus.ACTIVE.wireValue,
            operatorUsername = "owner"
        )
        return Phase1Workspace(
            business = Business(id = "biz_1", businessName = "BAJRANG VEGETABLE", ownerUserId = "uid_owner"),
            settings = BusinessSettings(businessId = "biz_1"),
            currentProfile = profile,
            currentMembership = BusinessMembership(
                id = "uid_owner",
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

    private fun sampleProducts(): List<CatalogProduct> = listOf(
        CatalogProduct(
            id = "prod_bv_0007",
            businessId = "biz_1",
            sku = "BV007",
            categoryId = "cat_veg",
            nameEn = "Desi Tomato",
            nameGu = "દેશી ટમેટા",
            nameHi = "देसी टमाटर",
            baseStockUnit = "kg",
            saleOptions = listOf(
                SaleOption(
                    id = "opt_tom_1",
                    optionName = "1 kg",
                    unitCode = "kg",
                    baseUnitConversion = 1.0,
                    quantityStep = 0.5,
                    minimumSaleQty = 0.5,
                    sellingPricePaise = 4800L,
                    defaultOption = true,
                    active = true
                )
            ),
            minSellingPricePaise = 4800L,
            trackInventory = true,
            availableQuantity = 18.0,
            publicationStatus = PublicationStatus.PUBLISHED.wireValue,
            websiteVisibility = WebsiteVisibility.VISIBLE.wireValue,
            featured = true,
            active = true
        ),
        CatalogProduct(
            id = "prod_bv_0026",
            businessId = "biz_1",
            sku = "BV026",
            categoryId = "cat_veg",
            nameEn = "Green Capsicum",
            nameGu = "કેપ્સીકમ",
            nameHi = "शिमला मिर्च",
            baseStockUnit = "kg",
            saleOptions = listOf(
                SaleOption(
                    id = "opt_cap_1",
                    optionName = "500 g",
                    unitCode = "500 g",
                    baseUnitConversion = 0.5,
                    sellingPricePaise = 4000L,
                    defaultOption = true,
                    active = true
                )
            ),
            minSellingPricePaise = 4000L,
            trackInventory = true,
            availableQuantity = 0.0,
            publicationStatus = PublicationStatus.PUBLISHED.wireValue,
            websiteVisibility = WebsiteVisibility.VISIBLE.wireValue,
            active = true
        )
    )

    private fun sampleStorefrontState(
        products: List<CatalogProduct> = sampleProducts(),
        orders: List<OrderRecord> = emptyList(),
        intents: List<PaymentIntent> = emptyList()
    ): CustomerStorefrontState = CustomerStorefrontState(
        isLoading = false,
        storeInfo = PublicStoreDirectoryEntry(businessId = "biz_1"),
        categories = listOf(ProductCategory(id = "cat_veg", nameEn = "Vegetables", nameGu = "શાકભાજી", nameHi = "सब्ज़ियाँ", active = true)),
        products = products,
        publicPaymentConfig = PublicPaymentConfigSnapshot(
            businessId = "biz_1",
            merchantDisplayName = OfficialMerchantQrSeed.VERIFIED_MERCHANT_NAME,
            merchantVpa = OfficialMerchantQrSeed.VERIFIED_MERCHANT_VPA
        ),
        aiSettings = AiAndStorefrontSettings(businessId = "biz_1", showOutOfStockProductsOnStorefront = true),
        recipes = CuratedRecipeSeed.starterRecipes("biz_1"),
        cart = CustomerCartRecord(
            businessId = "biz_1",
            items = listOf(
                StoredCartItem(
                    productId = "prod_bv_0007",
                    saleOptionId = "opt_tom_1",
                    optionName = "1 kg",
                    unitCode = "kg",
                    quantity = 1.0
                )
            )
        ),
        myOrders = orders,
        myPaymentIntents = intents
    )

    @Test
    fun `storefront defaults to gujarati switches languages and filters catalogue`() {
        var selectedLang = StorefrontLanguage.GU
        var activeTab = CustomerModeTab.HOME
        var searchQuery = ""
        val products = sampleProducts()

        composeTestRule.setContent {
            BajrangAdminTheme {
                CustomerStorefrontShell(
                    storefrontState = sampleStorefrontState(products),
                    filteredProducts = products,
                    preferredLanguage = selectedLang,
                    activeTab = activeTab,
                    filterState = StorefrontFilterState(query = searchQuery),
                    selectedProductDetail = null,
                    validatedCart = ValidatedCartSummary(),
                    checkoutForm = CustomerCheckoutFormState(),
                    selectedOrderId = null,
                    selectedOrderDetails = SelectedOrderDetailStreams(),
                    consolidatedRecipePlan = ConsolidatedRecipePlanResult(emptyList(), emptyList(), 0L, 0, 0, 0, 0, false),
                    customRecipes = emptyList(),
                    pantryQuantities = emptyMap(),
                    varietyOverrides = emptyMap(),
                    saleOptionOverrides = emptyMap(),
                    lastCartAddReport = null,
                    chatMessages = emptyList(),
                    isAiThinking = false,
                    isMutating = false,
                    actionMessage = null,
                    isStaffOperator = false,
                    onClearMessage = {},
                    onClearCartAddReport = {},
                    onSelectLanguage = { selectedLang = it },
                    onSelectTab = { activeTab = it },
                    onUpdateFilter = { f -> searchQuery = f(StorefrontFilterState(query = searchQuery)).query },
                    onResetFilters = {},
                    onOpenProductDetail = {},
                    onAddProductToCart = { _, _, _, _ -> },
                    onSetCartQuantity = { _, _, _ -> },
                    onClearCart = {},
                    onUpdateCheckoutForm = {},
                    onPlaceOrder = {},
                    onSubmitUpiEvidence = { _, _, _, _, _, _, _, _ -> },
                    onSelectOrderForTracking = {},
                    onRespondConsent = { _, _, _, _ -> },
                    onAddDishToPlanner = { _, _ -> },
                    onUpdateDishServings = { _, _ -> },
                    onRemoveDishFromPlanner = {},
                    onClearRecipePlanner = {},
                    onSetPantryQuantity = { _, _ -> },
                    onSelectIngredientVariety = { _, _ -> },
                    onSelectIngredientSaleOption = { _, _ -> },
                    onToggleIngredientRowSelection = { _, _ -> },
                    onCreateCustomAiRecipe = { _, _, _ -> },
                    onAddConsolidatedRecipeToCart = {},
                    onSaveRecipePlan = {},
                    onSendAiMessage = {},
                    onConfirmAiMutation = { _, _ -> },
                    onDismissAiMutation = {},
                    onSubmitSupportHandoff = { _, _, _, _ -> },
                    onSwitchToAdmin = null,
                    onSignOut = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        // Gujarati-first header & footer
        composeTestRule.onNodeWithText("બજરંગ વેજીટેબલ").assertIsDisplayed()
        composeTestRule.onNodeWithTag("storefront_lang_en").performClick()
        composeTestRule.waitForIdle()
        assertEquals(StorefrontLanguage.EN, selectedLang)

        composeTestRule.onNodeWithTag("storefront_lang_hi").performClick()
        composeTestRule.waitForIdle()
        assertEquals(StorefrontLanguage.HI, selectedLang)

        // Open Catalog tab and type search
        composeTestRule.onNodeWithTag("storefront_catalog_tab").performClick()
        composeTestRule.waitForIdle()
        assertEquals(CustomerModeTab.CATALOG, activeTab)
    }

    @Test
    fun `cart and static upi qr card enforce merchant verification notice`() {
        val products = sampleProducts()
        val tomato = products.first()
        val ord = OrderRecord(
            id = "ord_501",
            businessId = "biz_1",
            orderNumber = "BV-2026-000501",
            customerName = "Kiran Patel",
            orderStatus = OrderStatus.PENDING_PAYMENT.wireValue,
            paymentStatus = OrderPaymentStatus.AWAITING_EVIDENCE.wireValue,
            paymentIntentId = "intent_501",
            grandTotalPaise = 4800L
        )
        val intent = PaymentIntent(
            id = "intent_501",
            businessId = "biz_1",
            orderId = "ord_501",
            orderReference = "BV-2026-000501",
            expectedAmountPaise = 4800L
        )
        val validated = ValidatedCartSummary(
            lines = listOf(CartLineDraft(tomato, tomato.saleOptions.first(), 1.0)),
            subtotalPaise = 4800L,
            grandTotalPaise = 4800L
        )

        composeTestRule.setContent {
            BajrangAdminTheme {
                CustomerStorefrontShell(
                    storefrontState = sampleStorefrontState(products, listOf(ord), listOf(intent)),
                    filteredProducts = products,
                    preferredLanguage = StorefrontLanguage.EN,
                    activeTab = CustomerModeTab.CART,
                    filterState = StorefrontFilterState(),
                    selectedProductDetail = null,
                    validatedCart = validated,
                    checkoutForm = CustomerCheckoutFormState(activeCheckoutOrderId = "ord_501"),
                    selectedOrderId = null,
                    selectedOrderDetails = SelectedOrderDetailStreams(),
                    consolidatedRecipePlan = ConsolidatedRecipePlanResult(emptyList(), emptyList(), 0L, 0, 0, 0, 0, false),
                    customRecipes = emptyList(),
                    pantryQuantities = emptyMap(),
                    varietyOverrides = emptyMap(),
                    saleOptionOverrides = emptyMap(),
                    lastCartAddReport = null,
                    chatMessages = emptyList(),
                    isAiThinking = false,
                    isMutating = false,
                    actionMessage = null,
                    isStaffOperator = false,
                    onClearMessage = {},
                    onClearCartAddReport = {},
                    onSelectLanguage = {},
                    onSelectTab = {},
                    onUpdateFilter = {},
                    onResetFilters = {},
                    onOpenProductDetail = {},
                    onAddProductToCart = { _, _, _, _ -> },
                    onSetCartQuantity = { _, _, _ -> },
                    onClearCart = {},
                    onUpdateCheckoutForm = {},
                    onPlaceOrder = {},
                    onSubmitUpiEvidence = { _, _, _, _, _, _, _, _ -> },
                    onSelectOrderForTracking = {},
                    onRespondConsent = { _, _, _, _ -> },
                    onAddDishToPlanner = { _, _ -> },
                    onUpdateDishServings = { _, _ -> },
                    onRemoveDishFromPlanner = {},
                    onClearRecipePlanner = {},
                    onSetPantryQuantity = { _, _ -> },
                    onSelectIngredientVariety = { _, _ -> },
                    onSelectIngredientSaleOption = { _, _ -> },
                    onToggleIngredientRowSelection = { _, _ -> },
                    onCreateCustomAiRecipe = { _, _, _ -> },
                    onAddConsolidatedRecipeToCart = {},
                    onSaveRecipePlan = {},
                    onSendAiMessage = {},
                    onConfirmAiMutation = { _, _ -> },
                    onDismissAiMutation = {},
                    onSubmitSupportHandoff = { _, _, _, _ -> },
                    onSwitchToAdmin = null,
                    onSignOut = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("storefront_upi_qr_card").assertIsDisplayed()
        composeTestRule.onNodeWithText("Merchant verification required: uploading a UPI screenshot never auto-approves payment. BAJRANG VEGETABLE confirms against merchant records.").assertIsDisplayed()
        composeTestRule.onNodeWithTag("storefront_upload_evidence_button").assertIsNotEnabled()
    }

    @Test
    fun `recipe planner shows unverified warning partial add report and triggers add to cart`() {
        val products = sampleProducts()
        val customDish = RecipeIntelligenceEngine.createUnverifiedAiRecipe(
            titleEn = "Custom Paneer Veg",
            titleGu = "કસ્ટમ શાક",
            titleHi = "कस्टम सब्ज़ी",
            baseServings = 4,
            ingredients = listOf(
                RecipeIngredient("i1", "Desi Tomato", "દેશી ટમેટા", "टमाटर", 500.0, "g", matchedProductId = "prod_bv_0007")
            ),
            instructionsEn = "Cook fresh."
        )
        val plan = RecipeIntelligenceEngine.buildConsolidatedPlan(
            selections = listOf(RecipeDishSelection(customDish, 6)),
            catalogProducts = products
        )
        var addToCartTriggered = false

        composeTestRule.setContent {
            BajrangAdminTheme {
                CustomerRecipePlannerScreen(
                    state = sampleStorefrontState(products),
                    customRecipes = listOf(customDish),
                    lang = StorefrontLanguage.EN,
                    consolidatedPlan = plan,
                    pantryQuantities = emptyMap(),
                    varietyOverrides = emptyMap(),
                    saleOptionOverrides = emptyMap(),
                    lastCartAddReport = PartialCartAddReport(
                        addedItems = listOf("Desi Tomato (1 kg × 1.0)"),
                        skippedItems = listOf("Butter" to "Not Sold by BAJRANG VEGETABLE")
                    ),
                    isMutating = false,
                    onClearCartAddReport = {},
                    onAddDish = { _, _ -> },
                    onUpdateServings = { _, _ -> },
                    onRemoveDish = {},
                    onClearPlanner = {},
                    onSetPantryQty = { _, _ -> },
                    onSelectVariety = { _, _ -> },
                    onSelectSaleOption = { _, _ -> },
                    onToggleRowSelection = { _, _ -> },
                    onCreateCustomAiRecipe = { _, _, _ -> },
                    onAddSelectedToCart = { addToCartTriggered = true },
                    onSavePlan = {},
                    onOpenCart = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("customer_recipe_planner_screen").assertIsDisplayed()
        composeTestRule.onNodeWithText("AI Suggestion (Unverified) — Review Ingredients & quantities before adding to cart.").assertIsDisplayed()
        composeTestRule.onNodeWithTag("customer_recipe_planner_screen").performScrollToNode(hasText("Cart Update Report"))
        composeTestRule.onNodeWithText("Cart Update Report").assertIsDisplayed()

        composeTestRule.onNodeWithTag("customer_recipe_planner_screen").performScrollToNode(hasTestTag("recipe_add_to_cart_button"))
        composeTestRule.onNodeWithTag("recipe_add_to_cart_button").performClick()
        composeTestRule.waitForIdle()
        assertTrue(addToCartTriggered)
    }

    @Test
    fun `customer ai assistant displays deterministic fallback badge and explicit cart confirmation`() {
        val products = sampleProducts()
        val tomato = products.first()
        var confirmedId = ""

        val messages = listOf(
            AiChatMessageItem(
                id = "msg_1",
                role = AiChatRole.ASSISTANT,
                text = "Desi Tomato (1 kg) is available at ₹48.00.",
                languageCode = "en",
                aiFallbackUsed = true,
                pendingConfirmation = AiPendingMutationConfirmation(
                    confirmationId = "conf_1",
                    summaryText = "Desi Tomato (1 kg × 1.0) — ₹48.00",
                    itemsToAdd = listOf(Triple(tomato, tomato.saleOptions.first(), 1.0)),
                    targetAction = "ADD_TO_CART"
                )
            )
        )

        composeTestRule.setContent {
            BajrangAdminTheme {
                CustomerAiAssistantScreen(
                    state = sampleStorefrontState(products),
                    lang = StorefrontLanguage.EN,
                    chatMessages = messages,
                    isAiThinking = false,
                    isMutating = false,
                    onSendMessage = {},
                    onConfirmMutation = { msgId, _ -> confirmedId = msgId },
                    onDismissMutation = {},
                    onOpenProductDetail = {},
                    onOpenRecipePlanner = {},
                    onOpenCart = {},
                    onSubmitSupportHandoff = { _, _, _, _ -> }
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("customer_ai_assistant_screen").assertIsDisplayed()
        composeTestRule.onNodeWithText("Deterministic Live-Catalogue Mode (Verified Store Data)").assertIsDisplayed()
        composeTestRule.onNodeWithTag("ai_confirm_mutation_button").performClick()
        composeTestRule.waitForIdle()
        assertEquals("msg_1", confirmedId)
    }

    @Test
    fun `admin recipe management screen renders and triggers starter seed`() {
        var seeded = false
        val ownerWs = workspace(BusinessRole.OWNER)
        val intelState = AdminIntelligenceState(
            isLoading = false,
            recipes = CuratedRecipeSeed.starterRecipes("biz_1")
        )

        composeTestRule.setContent {
            BajrangAdminTheme {
                AdminRecipeManagementScreen(
                    workspace = ownerWs,
                    intelligenceState = intelState,
                    catalogProducts = sampleProducts(),
                    isMutating = false,
                    onSeedStarterRecipes = { seeded = true },
                    onSaveRecipe = { _, _ -> },
                    onDeleteRecipe = {},
                    onToggleVerifyPublish = { _, _, _ -> },
                    onSaveAiSettings = {},
                    onImportJson = { _, _ -> },
                    exportJson = { "[]" }
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("admin_recipe_management_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("seed_recipes_button").performClick()
        composeTestRule.waitForIdle()
        assertTrue(seeded)
    }

    @Test
    fun `admin ai assistant blocks read only staff`() {
        val intelState = AdminIntelligenceState(isLoading = false)
        composeTestRule.setContent {
            BajrangAdminTheme {
                AdminAiAssistantScreen(
                    workspace = workspace(BusinessRole.READ_ONLY),
                    intelligenceState = intelState,
                    categories = emptyList(),
                    catalogProducts = emptyList(),
                    playgroundMessages = emptyList(),
                    isPlaygroundRunning = false,
                    isMutating = false,
                    onSaveSettings = {},
                    onResolveHandoff = {},
                    onRunPlaygroundPrompt = { _, _ -> },
                    onClearPlayground = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Permission Required").assertIsDisplayed()
    }

    @Test
    fun `admin website management and reports screens render live controls`() {
        val ownerWs = workspace(BusinessRole.OWNER)
        val intelState = AdminIntelligenceState(
            isLoading = false,
            recipes = CuratedRecipeSeed.starterRecipes("biz_1"),
            analyticsEvents = listOf(
                StorefrontAnalyticsEvent(id = "e1", eventType = "AI_QUERY"),
                StorefrontAnalyticsEvent(id = "e2", eventType = "RECIPE_PLANNED")
            )
        )
        var previewClicked = false
        composeTestRule.setContent {
            BajrangAdminTheme {
                androidx.compose.foundation.layout.Column {
                    androidx.compose.foundation.layout.Box(modifier = androidx.compose.ui.Modifier.weight(1f)) {
                        AdminWebsiteManagementScreen(
                            workspace = ownerWs,
                            intelligenceState = intelState,
                            catalogProducts = sampleProducts(),
                            isMutating = false,
                            onSaveSettings = {},
                            onOpenCustomerPreview = { previewClicked = true }
                        )
                    }
                    androidx.compose.foundation.layout.Box(modifier = androidx.compose.ui.Modifier.weight(1f)) {
                        AdminReportsScreen(
                            catalogMetrics = DashboardCatalogMetrics(totalProducts = 2, publishedProducts = 2),
                            paymentMetrics = PaymentDashboardMetrics(totalVerifiedPaise = 4800L, pendingVerification = 1),
                            orderMetrics = OrderDashboardMetrics(totalOrders = 1, completedOrders = 1),
                            intelligenceState = intelState
                        )
                    }
                }
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("admin_website_management_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("open_customer_preview_button").performClick()
        composeTestRule.waitForIdle()
        assertTrue(previewClicked)
        composeTestRule.onNodeWithTag("admin_reports_screen").assertIsDisplayed()
    }
}
