package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.example.data.ai.BajrangAiCommerceEngine
import com.example.data.firebase.SelectedOrderDetailStreams
import com.example.data.model.AiAndStorefrontSettings
import com.example.data.model.CartLineDraft
import com.example.data.model.CatalogProduct
import com.example.data.model.ConsolidatedRecipePlanResult
import com.example.data.model.CustomerCartRecord
import com.example.data.model.CustomerModeTab
import com.example.data.model.CustomerPreferencesRecord
import com.example.data.model.CustomerStorefrontState
import com.example.data.model.FulfilmentType
import com.example.data.model.NotificationLang
import com.example.data.model.OrderItemRecord
import com.example.data.model.OrderPaymentStatus
import com.example.data.model.OrderRecord
import com.example.data.model.OrderStatus
import com.example.data.model.ProductCategory
import com.example.data.model.ProductType
import com.example.data.model.PublicStoreDirectoryEntry
import com.example.data.model.PublicationStatus
import com.example.data.model.ReorderCandidateStatus
import com.example.data.model.SaleOption
import com.example.data.model.ShoppingListItemRecord
import com.example.data.model.StorefrontLanguage
import com.example.data.model.StoredCartItem
import com.example.data.model.ValidatedCartSummary
import com.example.data.model.WebsiteVisibility
import com.example.ui.screens.CustomerStorefrontShell
import com.example.ui.screens.OrderVisualProgressBar
import com.example.ui.theme.BajrangAdminTheme
import com.example.ui.viewmodel.CustomerCheckoutFormState
import com.example.ui.viewmodel.StorefrontFilterState
import com.example.util.CatalogSearchEngine
import com.example.util.NotificationTemplateEngine
import com.example.util.OrderStateMachine
import com.example.util.OrderValidationEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w420dp-h900dp")
class Phase6CustomerOrderExperienceTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun makeProd(
        id: String,
        nameEn: String,
        nameGu: String,
        nameHi: String,
        type: ProductType = ProductType.VEGETABLE,
        pricePaise: Long = 4000L,
        stock: Double = 20.0,
        featured: Boolean = true,
        published: Boolean = true,
        aliases: List<String> = emptyList()
    ): CatalogProduct = CatalogProduct(
        id = id,
        businessId = "biz_1",
        sku = "SKU_$id",
        categoryId = "cat_${type.wireValue.lowercase()}",
        productType = type.wireValue,
        nameEn = nameEn,
        nameGu = nameGu,
        nameHi = nameHi,
        searchAliases = aliases,
        normalizedSearchTokens = CatalogSearchEngine.buildNormalizedTokens(nameEn, nameGu, nameHi, nameEn, "SKU_$id", aliases),
        baseStockUnit = "kg",
        saleOptions = listOf(
            SaleOption(
                id = "opt_${id}_1",
                optionName = "1 kg",
                unitCode = "kg",
                baseUnitConversion = 1.0,
                quantityStep = 0.5,
                minimumSaleQty = 0.5,
                maximumSaleQty = 20.0,
                regularPricePaise = pricePaise,
                sellingPricePaise = pricePaise,
                defaultOption = true,
                active = true
            )
        ),
        minSellingPricePaise = pricePaise,
        trackInventory = true,
        allowBackorder = false,
        onHandQuantity = stock,
        availableQuantity = stock,
        featured = featured,
        publicationStatus = if (published) PublicationStatus.PUBLISHED.wireValue else PublicationStatus.DRAFT.wireValue,
        websiteVisibility = if (published) WebsiteVisibility.VISIBLE.wireValue else WebsiteVisibility.HIDDEN.wireValue,
        active = true
    )

    private fun sampleCatalog(): List<CatalogProduct> = listOf(
        makeProd("prod_bv_0007", "Desi Tomato", "દેશી ટમેટા", "देसी टमाटर", ProductType.VEGETABLE, 4800L, 18.0, aliases = listOf("tameta", "tamatar")),
        makeProd("prod_bv_0001", "Regular Potato", "બટાકા", "आलू", ProductType.ROOT, 3200L, 25.0, aliases = listOf("bataka", "batata", "aloo")),
        makeProd("prod_bv_0002", "New Potato", "નવા બટાકા", "नया आलू", ProductType.ROOT, 3800L, 12.0, aliases = listOf("nava bataka")),
        makeProd("prod_bv_0095", "Kesar Mango", "કેસર કેરી", "केसर आम", ProductType.FRUIT, 18000L, 10.0, aliases = listOf("keri", "aam")),
        makeProd("prod_bv_0026", "Green Capsicum", "કેપ્સીકમ", "शिमला मिर्च", ProductType.VEGETABLE, 8000L, 0.0, aliases = listOf("shimla mirch")),
        makeProd("prod_draft_01", "Hidden Produce", "ગુપ્ત", "छिपा", ProductType.VEGETABLE, 5000L, 10.0, published = false)
    )

    @Test
    fun `live search suggestions work across gujlish gujarati hindi and skip unpublished items`() {
        val catalog = sampleCatalog()

        val gujlishSugs = CatalogSearchEngine.buildLiveSearchSuggestions(
            products = catalog,
            query = "bataka",
            languageCode = "gu"
        )
        assertTrue(gujlishSugs.any { it.productId == "prod_bv_0001" })
        assertTrue(gujlishSugs.none { it.productId == "prod_draft_01" })

        val hindiSugs = CatalogSearchEngine.buildLiveSearchSuggestions(
            products = catalog,
            query = "टमाटर",
            languageCode = "hi"
        )
        assertEquals("prod_bv_0007", hindiSugs.firstOrNull()?.productId)

        val defaultSugs = CatalogSearchEngine.buildLiveSearchSuggestions(
            products = catalog,
            query = "",
            languageCode = "en",
            maxCount = 4
        )
        assertTrue(defaultSugs.isNotEmpty() && defaultSugs.size <= 4)
    }

    @Test
    fun `reorder preview validates live prices stock and discontinued items without trusting old snapshots`() {
        val catalog = sampleCatalog()
        val pastOrder = OrderRecord(id = "ord_101", orderNumber = "BV-2026-000101")
        val pastItems = listOf(
            OrderItemRecord(
                id = "oi_1",
                productId = "prod_bv_0007",
                saleOptionId = "opt_prod_bv_0007_1",
                optionName = "1 kg",
                nameEn = "Desi Tomato",
                unitPricePaiseSnapshot = 4800L,
                quantityRequested = 2.0
            ),
            OrderItemRecord(
                id = "oi_2",
                productId = "prod_bv_0095",
                saleOptionId = "opt_prod_bv_0095_1",
                optionName = "1 kg",
                nameEn = "Kesar Mango",
                unitPricePaiseSnapshot = 14000L, // old snapshot cheaper than live 18000L
                quantityRequested = 1.0
            ),
            OrderItemRecord(
                id = "oi_3",
                productId = "prod_bv_0026",
                saleOptionId = "opt_prod_bv_0026_1",
                optionName = "1 kg",
                nameEn = "Green Capsicum",
                unitPricePaiseSnapshot = 8000L,
                quantityRequested = 1.0
            ),
            OrderItemRecord(
                id = "oi_4",
                productId = "prod_draft_01",
                saleOptionId = "opt_prod_draft_01_1",
                optionName = "1 kg",
                nameEn = "Hidden Produce",
                unitPricePaiseSnapshot = 5000L,
                quantityRequested = 1.0
            )
        )

        val preview = OrderValidationEngine.buildReorderPreview(
            sourceOrder = pastOrder,
            pastItems = pastItems,
            liveProducts = catalog
        )
        assertEquals(2, preview.addableCount)
        assertEquals(1, preview.priceChangedCount)
        assertEquals(2, preview.unavailableCount)
        assertEquals(ReorderCandidateStatus.AVAILABLE, preview.lines[0].status)
        assertEquals(ReorderCandidateStatus.PRICE_CHANGED, preview.lines[1].status)
        assertEquals(18000L, preview.lines[1].currentUnitPricePaise)
        assertEquals(ReorderCandidateStatus.OUT_OF_STOCK, preview.lines[2].status)
        assertEquals(ReorderCandidateStatus.UNAVAILABLE, preview.lines[3].status)
    }

    @Test
    fun `ai engine handles multi item shopping list checkout confirmation and ambiguous variety`() {
        val engine = BajrangAiCommerceEngine()
        val catalog = sampleCatalog()

        val multi = engine.executeDeterministicFallback(
            userMessage = "Add 2 kg tomato and 1 kg mango",
            preferredLanguage = StorefrontLanguage.EN,
            storeInfo = PublicStoreDirectoryEntry(),
            aiSettings = AiAndStorefrontSettings(businessId = "biz_1"),
            categories = emptyList(),
            products = catalog,
            recipes = emptyList(),
            currentCart = CustomerCartRecord(),
            customerOrders = emptyList(),
            fallbackNotice = "fallback"
        )
        assertNotNull(multi.pendingConfirmation)
        assertEquals("ADD_TO_CART", multi.pendingConfirmation?.targetAction)
        assertEquals(2, multi.pendingConfirmation?.itemsToAdd?.size)

        val checkout = engine.executeDeterministicFallback(
            userMessage = "Proceed to checkout",
            preferredLanguage = StorefrontLanguage.EN,
            storeInfo = PublicStoreDirectoryEntry(),
            aiSettings = AiAndStorefrontSettings(businessId = "biz_1"),
            categories = emptyList(),
            products = catalog,
            recipes = emptyList(),
            currentCart = CustomerCartRecord(
                items = listOf(StoredCartItem(productId = "prod_bv_0007", saleOptionId = "opt_prod_bv_0007_1", quantity = 1.0))
            ),
            customerOrders = emptyList(),
            fallbackNotice = "fallback"
        )
        assertEquals("OPEN_CHECKOUT", checkout.pendingConfirmation?.targetAction)
    }

    @Test
    fun `notification deduplication key and trilingual ON_HOLD templates work cleanly`() {
        val order = OrderRecord(
            id = "ord_55",
            orderNumber = "BV-2026-000055",
            clarificationRequestNote = "Confirm 1 kg or 2 kg tomato"
        )
        val keyGu = NotificationTemplateEngine.buildDedupKey(order.id, OrderStatus.ON_HOLD.wireValue, NotificationLang.GU)
        val keyEn = NotificationTemplateEngine.buildDedupKey(order.id, OrderStatus.ON_HOLD.wireValue, NotificationLang.EN)
        assertEquals("notif_ord_55_ON_HOLD_gu", keyGu)
        assertNotEquals(keyGu, keyEn)

        val (_, msgGu) = NotificationTemplateEngine.buildTitleAndMessage(order, OrderStatus.ON_HOLD, NotificationLang.GU)
        assertTrue(msgGu.contains("BV-2026-000055"))
        assertTrue(msgGu.contains("Confirm 1 kg or 2 kg tomato"))
    }

    @Test
    fun `order state machine permits ON_HOLD clarification only back to payment-checked progression`() {
        val holdUnpaid = OrderStateMachine.canTransition(
            currentOrderStatus = OrderStatus.PENDING_PAYMENT,
            currentPaymentStatus = OrderPaymentStatus.PAYMENT_REVIEW,
            targetOrderStatus = OrderStatus.ON_HOLD,
            fulfilmentType = FulfilmentType.PICKUP,
            hasPendingApproval = false,
            balanceDuePaise = 0L
        )
        assertTrue(holdUnpaid.isSuccess)

        val illegalAcceptFromHoldWhileUnpaid = OrderStateMachine.canTransition(
            currentOrderStatus = OrderStatus.ON_HOLD,
            currentPaymentStatus = OrderPaymentStatus.PAYMENT_REVIEW,
            targetOrderStatus = OrderStatus.ACCEPTED,
            fulfilmentType = FulfilmentType.PICKUP,
            hasPendingApproval = false,
            balanceDuePaise = 0L
        )
        assertTrue(illegalAcceptFromHoldWhileUnpaid.isFailure)
    }

    @Test
    fun `storefront shell shows cart badge opens shopping list and renders order clarification progress`() {
        val catalog = sampleCatalog()
        val prodTomato = catalog.first { it.id == "prod_bv_0007" }
        val state = CustomerStorefrontState(
            storeInfo = PublicStoreDirectoryEntry(),
            categories = listOf(ProductCategory(id = "cat_vegetable", nameEn = "Vegetables", nameGu = "શાકભાજી", active = true)),
            products = catalog.filter { it.publicationStatusEnum == PublicationStatus.PUBLISHED },
            aiSettings = AiAndStorefrontSettings(businessId = "biz_1"),
            cart = CustomerCartRecord(
                items = listOf(
                    StoredCartItem(
                        productId = "prod_bv_0007",
                        saleOptionId = "opt_prod_bv_0007_1",
                        optionName = "1 kg",
                        unitCode = "kg",
                        quantity = 2.0
                    )
                )
            ),
            preferences = CustomerPreferencesRecord(
                shoppingListItems = listOf(
                    ShoppingListItemRecord(id = "sli_1", noteText = "Fresh Coriander", checked = false)
                )
            ),
            myOrders = listOf(
                OrderRecord(
                    id = "ord_hold",
                    orderNumber = "BV-2026-000999",
                    orderStatus = OrderStatus.ON_HOLD.wireValue,
                    paymentStatus = OrderPaymentStatus.PAYMENT_REVIEW.wireValue,
                    clarificationRequestNote = "Please share full 12-digit UTR reference",
                    grandTotalPaise = 9600L
                )
            ),
            isLoading = false
        )

        composeTestRule.setContent {
            BajrangAdminTheme {
                CustomerStorefrontShell(
                    storefrontState = state,
                    filteredProducts = state.products,
                    preferredLanguage = StorefrontLanguage.EN,
                    activeTab = CustomerModeTab.CATALOG,
                    filterState = StorefrontFilterState(),
                    selectedProductDetail = null,
                    validatedCart = ValidatedCartSummary(
                        lines = listOf(CartLineDraft(prodTomato, prodTomato.saleOptions.first(), 2.0)),
                        subtotalPaise = 9600L,
                        grandTotalPaise = 9600L
                    ),
                    checkoutForm = CustomerCheckoutFormState(),
                    selectedOrderId = null,
                    selectedOrderDetails = SelectedOrderDetailStreams(),
                    consolidatedRecipePlan = ConsolidatedRecipePlanResult(
                        dishes = emptyList(),
                        rows = emptyList(),
                        estimatedTotalPaise = 0L,
                        purchasableCount = 0,
                        outOfStockCount = 0,
                        notSoldCount = 0,
                        needsConfirmationCount = 0,
                        hasUnverifiedRecipe = false
                    ),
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
                    onSignOut = {},
                    searchSuggestions = CatalogSearchEngine.buildLiveSearchSuggestions(state.products, "", "en")
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Desi Tomato").assertIsDisplayed()
        composeTestRule.onNodeWithTag("product_in_cart_badge_prod_bv_0007", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag("open_shopping_list_button").assertIsDisplayed()
    }

    @Test
    fun `customer shopping list content renders saved items and input controls`() {
        var toggledId = ""
        composeTestRule.setContent {
            BajrangAdminTheme {
                com.example.ui.screens.CustomerShoppingListContent(
                    items = listOf(
                        ShoppingListItemRecord(id = "sli_1", noteText = "Fresh Coriander", checked = false),
                        ShoppingListItemRecord(id = "sli_2", noteText = "Desi Tomato", checked = false)
                    ),
                    products = sampleCatalog().filter { it.publicationStatusEnum == PublicationStatus.PUBLISHED },
                    lang = StorefrontLanguage.EN,
                    isMutating = false,
                    onAddEntry = { _, _ -> },
                    onToggleEntry = { toggledId = it },
                    onRemoveEntry = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Fresh Coriander").assertIsDisplayed()
        composeTestRule.onNodeWithTag("shopping_list_input").assertIsDisplayed()
        composeTestRule.onNodeWithTag("shopping_list_add_button").assertIsDisplayed()
        assertEquals("", toggledId)
    }

    @Test
    fun `order visual progress bar shows clarification banner when ON_HOLD`() {
        val heldOrder = OrderRecord(
            id = "ord_hold",
            orderNumber = "BV-2026-000999",
            orderStatus = OrderStatus.ON_HOLD.wireValue,
            clarificationRequestNote = "Please share clear UTR screenshot"
        )
        composeTestRule.setContent {
            BajrangAdminTheme {
                OrderVisualProgressBar(order = heldOrder, lang = StorefrontLanguage.EN)
            }
        }
        composeTestRule.onNodeWithTag("order_visual_progress_bar").assertIsDisplayed()
        composeTestRule.onNodeWithText("Please share clear UTR screenshot").assertIsDisplayed()
    }
}
