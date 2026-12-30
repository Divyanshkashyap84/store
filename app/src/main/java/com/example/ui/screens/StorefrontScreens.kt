package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddShoppingCart
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.firebase.SelectedOrderDetailStreams
import com.example.data.model.AiChatMessageItem
import com.example.data.model.AiPendingMutationConfirmation
import com.example.data.model.CatalogProduct
import com.example.data.model.CatalogSortOption
import com.example.data.model.ConsolidatedRecipePlanResult
import com.example.data.model.CustomerApprovalStatus
import com.example.data.model.CustomerModeTab
import com.example.data.model.CustomerStorefrontState
import com.example.data.model.FulfilmentType
import com.example.data.model.OrderAdjustmentRecord
import com.example.data.model.OrderPaymentStatus
import com.example.data.model.OrderRecord
import com.example.data.model.OrderStatus
import com.example.data.model.OrderSubstitutionRecord
import com.example.data.model.OrderSupportCategory
import com.example.data.model.PartialCartAddReport
import com.example.data.model.PaymentIntent
import com.example.data.model.ProductCategory
import com.example.data.model.ProductType
import com.example.data.model.RecipeRecord
import com.example.data.model.ReorderCandidateLine
import com.example.data.model.ReorderPreviewResult
import com.example.data.model.SaleOption
import com.example.data.model.StorefrontLanguage
import com.example.data.model.SupportHandoffRecord
import com.example.data.model.ValidatedCartSummary
import com.example.ui.components.BusinessLogoBadge
import com.example.ui.components.DashboardLoadingSkeleton
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusInfo
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning
import com.example.ui.viewmodel.CustomerCheckoutFormState
import com.example.ui.viewmodel.StorefrontFilterState
import com.example.util.CatalogSearchEngine
import com.example.util.CurrencyMath
import com.example.util.ImageEncodingUtils
import com.example.util.OfficialMerchantQrSeed
import com.example.util.OrderValidationEngine

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomerStorefrontShell(
    storefrontState: CustomerStorefrontState,
    filteredProducts: List<CatalogProduct>,
    preferredLanguage: StorefrontLanguage,
    activeTab: CustomerModeTab,
    filterState: StorefrontFilterState,
    selectedProductDetail: CatalogProduct?,
    validatedCart: ValidatedCartSummary,
    checkoutForm: CustomerCheckoutFormState,
    selectedOrderId: String?,
    selectedOrderDetails: SelectedOrderDetailStreams,
    consolidatedRecipePlan: ConsolidatedRecipePlanResult,
    customRecipes: List<RecipeRecord>,
    pantryQuantities: Map<String, Double>,
    varietyOverrides: Map<String, String>,
    saleOptionOverrides: Map<String, String>,
    lastCartAddReport: PartialCartAddReport?,
    chatMessages: List<AiChatMessageItem>,
    isAiThinking: Boolean,
    isMutating: Boolean,
    actionMessage: String?,
    isStaffOperator: Boolean,
    onClearMessage: () -> Unit,
    onClearCartAddReport: () -> Unit,
    onSelectLanguage: (StorefrontLanguage) -> Unit,
    onSelectTab: (CustomerModeTab) -> Unit,
    onUpdateFilter: ((StorefrontFilterState) -> StorefrontFilterState) -> Unit,
    onResetFilters: () -> Unit,
    onOpenProductDetail: (CatalogProduct?) -> Unit,
    onAddProductToCart: (CatalogProduct, SaleOption, Double, String) -> Unit,
    onSetCartQuantity: (String, String, Double) -> Unit,
    onClearCart: () -> Unit,
    onUpdateCheckoutForm: ((CustomerCheckoutFormState) -> CustomerCheckoutFormState) -> Unit,
    onPlaceOrder: () -> Unit,
    onSubmitUpiEvidence: (OrderRecord, PaymentIntent, String, String, Long, String, ByteArray, () -> Unit) -> Unit,
    onSelectOrderForTracking: (String?) -> Unit,
    onRespondConsent: (OrderRecord, OrderSubstitutionRecord?, OrderAdjustmentRecord?, Boolean) -> Unit,
    onAddDishToPlanner: (RecipeRecord, Int) -> Unit,
    onUpdateDishServings: (String, Int) -> Unit,
    onRemoveDishFromPlanner: (String) -> Unit,
    onClearRecipePlanner: () -> Unit,
    onSetPantryQuantity: (String, Double) -> Unit,
    onSelectIngredientVariety: (String, String) -> Unit,
    onSelectIngredientSaleOption: (String, String) -> Unit,
    onToggleIngredientRowSelection: (String, Boolean) -> Unit,
    onCreateCustomAiRecipe: (String, Int, String) -> Unit,
    onAddConsolidatedRecipeToCart: () -> Unit,
    onSaveRecipePlan: (String) -> Unit,
    onSendAiMessage: (String) -> Unit,
    onConfirmAiMutation: (String, AiPendingMutationConfirmation) -> Unit,
    onDismissAiMutation: (String) -> Unit,
    onSubmitSupportHandoff: (String, String, String, () -> Unit) -> Unit,
    onSwitchToAdmin: (() -> Unit)?,
    onSignOut: () -> Unit,
    searchSuggestions: List<CatalogSearchEngine.SearchSuggestionItem> = emptyList(),
    reorderPreview: ReorderPreviewResult? = null,
    onAddShoppingListEntry: (String, CatalogProduct?) -> Unit = { _, _ -> },
    onToggleShoppingListEntry: (String) -> Unit = {},
    onRemoveShoppingListEntry: (String) -> Unit = {},
    onAddShoppingListToCart: () -> Unit = {},
    onRequestReorder: (OrderRecord) -> Unit = {},
    onDismissReorder: () -> Unit = {},
    onConfirmReorder: (List<ReorderCandidateLine>) -> Unit = {},
    onSubmitOrderSupportTicket: (OrderRecord?, OrderSupportCategory, String, String, String, () -> Unit) -> Unit = { _, _, _, _, _, _ -> },
    onReplyToSupportTicket: (SupportHandoffRecord, String, () -> Unit) -> Unit = { _, _, _ -> },
    modifier: Modifier = Modifier
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val cartItemCount = storefrontState.cart.items.size
    val storeInfo = storefrontState.storeInfo
    var showShoppingListDialog by remember { mutableStateOf(false) }

    val cartQtyByProdAndOpt = remember(storefrontState.cart.items) {
        storefrontState.cart.items.associate { "${it.productId}::${it.saleOptionId}" to it.quantity }
    }

    LaunchedEffect(actionMessage) {
        if (!actionMessage.isNullOrBlank()) {
            snackbarHostState.showSnackbar(actionMessage)
            onClearMessage()
        }
    }

    if (selectedProductDetail != null) {
        BackHandler { onOpenProductDetail(null) }
    } else if (activeTab != CustomerModeTab.HOME) {
        BackHandler { onSelectTab(CustomerModeTab.HOME) }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize().testTag("storefront_root")) {
        val isWide = maxWidth >= 680.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                TopAppBar(
                    title = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            BusinessLogoBadge(
                                logoDataUri = storeInfo?.logoUrl.orEmpty(),
                                businessName = storeInfo?.businessName ?: "BAJRANG VEGETABLE",
                                size = 34.dp
                            )
                            Column {
                                Text(
                                    text = if (preferredLanguage == StorefrontLanguage.GU) {
                                        storeInfo?.gujaratiBusinessName ?: "બજરંગ વેજીટેબલ"
                                    } else {
                                        storeInfo?.businessName ?: "BAJRANG VEGETABLE"
                                    },
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (preferredLanguage == StorefrontLanguage.GU) {
                                        "વસ્ત્રાલ, અમદાવાદ • ${storeInfo?.mobile ?: "9408802999"}"
                                    } else {
                                        "Vastral, Ahmedabad • ${storeInfo?.mobile ?: "9408802999"}"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                        }
                    },
                    actions = {
                        LanguagePillBar(
                            current = preferredLanguage,
                            onSelect = onSelectLanguage
                        )
                        IconButton(
                            onClick = { showShoppingListDialog = true },
                            modifier = Modifier.testTag("open_shopping_list_button")
                        ) {
                            val listCount = storefrontState.preferences.shoppingListItems.count { !it.checked }
                            if (listCount > 0) {
                                BadgedBox(badge = { Badge { Text(listCount.toString()) } }) {
                                    Icon(Icons.Default.Checklist, contentDescription = "Shopping List")
                                }
                            } else {
                                Icon(Icons.Default.Checklist, contentDescription = "Shopping List")
                            }
                        }
                        if (isStaffOperator && onSwitchToAdmin != null) {
                            IconButton(
                                onClick = onSwitchToAdmin,
                                modifier = Modifier.testTag("back_to_admin_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AdminPanelSettings,
                                    contentDescription = "Return to Admin Console"
                                )
                            }
                        }
                        IconButton(
                            onClick = onSignOut,
                            modifier = Modifier.testTag("storefront_sign_out_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Logout,
                                contentDescription = "Sign out"
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    )
                )
            },
            bottomBar = {
                if (!isWide) {
                    NavigationBar {
                        CustomerModeTab.entries.forEach { tab ->
                            val label = when (preferredLanguage) {
                                StorefrontLanguage.GU -> tab.labelGu
                                StorefrontLanguage.HI -> tab.labelHi
                                StorefrontLanguage.EN -> tab.labelEn
                            }
                            NavigationBarItem(
                                selected = activeTab == tab,
                                onClick = { onSelectTab(tab) },
                                icon = {
                                    CustomerTabIcon(tab = tab, cartCount = cartItemCount)
                                },
                                label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                modifier = Modifier.testTag(tabTestTag(tab))
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (isWide) {
                    NavigationRail {
                        CustomerModeTab.entries.forEach { tab ->
                            val label = when (preferredLanguage) {
                                StorefrontLanguage.GU -> tab.labelGu
                                StorefrontLanguage.HI -> tab.labelHi
                                StorefrontLanguage.EN -> tab.labelEn
                            }
                            NavigationRailItem(
                                selected = activeTab == tab,
                                onClick = { onSelectTab(tab) },
                                icon = { CustomerTabIcon(tab = tab, cartCount = cartItemCount) },
                                label = { Text(label) },
                                modifier = Modifier.testTag(tabTestTag(tab))
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    if (storefrontState.isLoading && storefrontState.products.isEmpty()) {
                        DashboardLoadingSkeleton()
                    } else {
                        when (activeTab) {
                            CustomerModeTab.HOME -> {
                                StorefrontHomeScreen(
                                    state = storefrontState,
                                    products = filteredProducts,
                                    cartQtyLookup = cartQtyByProdAndOpt,
                                    lang = preferredLanguage,
                                    onOpenCatalog = { catId, prodType ->
                                        onUpdateFilter { it.copy(categoryId = catId, productTypeFilter = prodType) }
                                        onSelectTab(CustomerModeTab.CATALOG)
                                    },
                                    onOpenAi = { onSelectTab(CustomerModeTab.AI_ASSISTANT) },
                                    onOpenRecipes = { onSelectTab(CustomerModeTab.RECIPE_PLANNER) },
                                    onOpenShoppingList = { showShoppingListDialog = true },
                                    onRequestReorder = onRequestReorder,
                                    onOpenProduct = onOpenProductDetail,
                                    onQuickAdd = { prod, opt ->
                                        val minQ = opt.minimumSaleQty.coerceAtLeast(opt.quantityStep.coerceAtLeast(0.25))
                                        onAddProductToCart(prod, opt, minQ, "STOREFRONT")
                                    },
                                    onSetCartQty = onSetCartQuantity
                                )
                            }
                            CustomerModeTab.CATALOG -> {
                                StorefrontCatalogScreen(
                                    state = storefrontState,
                                    filteredProducts = filteredProducts,
                                    searchSuggestions = searchSuggestions,
                                    cartQtyLookup = cartQtyByProdAndOpt,
                                    filter = filterState,
                                    lang = preferredLanguage,
                                    onUpdateFilter = onUpdateFilter,
                                    onResetFilters = onResetFilters,
                                    onOpenProduct = onOpenProductDetail,
                                    onQuickAdd = { prod, opt ->
                                        val minQ = opt.minimumSaleQty.coerceAtLeast(opt.quantityStep.coerceAtLeast(0.25))
                                        onAddProductToCart(prod, opt, minQ, "STOREFRONT")
                                    },
                                    onSetCartQty = onSetCartQuantity
                                )
                            }
                            CustomerModeTab.AI_ASSISTANT -> {
                                CustomerAiAssistantScreen(
                                    state = storefrontState,
                                    lang = preferredLanguage,
                                    chatMessages = chatMessages,
                                    isAiThinking = isAiThinking,
                                    isMutating = isMutating,
                                    onSendMessage = onSendAiMessage,
                                    onConfirmMutation = onConfirmAiMutation,
                                    onDismissMutation = onDismissAiMutation,
                                    onOpenProductDetail = onOpenProductDetail,
                                    onOpenRecipePlanner = { onSelectTab(CustomerModeTab.RECIPE_PLANNER) },
                                    onOpenCart = { onSelectTab(CustomerModeTab.CART) },
                                    onSubmitSupportHandoff = onSubmitSupportHandoff
                                )
                            }
                            CustomerModeTab.RECIPE_PLANNER -> {
                                CustomerRecipePlannerScreen(
                                    state = storefrontState,
                                    customRecipes = customRecipes,
                                    lang = preferredLanguage,
                                    consolidatedPlan = consolidatedRecipePlan,
                                    pantryQuantities = pantryQuantities,
                                    varietyOverrides = varietyOverrides,
                                    saleOptionOverrides = saleOptionOverrides,
                                    lastCartAddReport = lastCartAddReport,
                                    isMutating = isMutating,
                                    onClearCartAddReport = onClearCartAddReport,
                                    onAddDish = onAddDishToPlanner,
                                    onUpdateServings = onUpdateDishServings,
                                    onRemoveDish = onRemoveDishFromPlanner,
                                    onClearPlanner = onClearRecipePlanner,
                                    onSetPantryQty = onSetPantryQuantity,
                                    onSelectVariety = onSelectIngredientVariety,
                                    onSelectSaleOption = onSelectIngredientSaleOption,
                                    onToggleRowSelection = onToggleIngredientRowSelection,
                                    onCreateCustomAiRecipe = onCreateCustomAiRecipe,
                                    onAddSelectedToCart = onAddConsolidatedRecipeToCart,
                                    onSavePlan = onSaveRecipePlan,
                                    onOpenCart = { onSelectTab(CustomerModeTab.CART) }
                                )
                            }
                            CustomerModeTab.CART -> {
                                CustomerCartAndCheckoutScreen(
                                    state = storefrontState,
                                    lang = preferredLanguage,
                                    validatedCart = validatedCart,
                                    checkoutForm = checkoutForm,
                                    isMutating = isMutating,
                                    onSetCartQuantity = onSetCartQuantity,
                                    onClearCart = onClearCart,
                                    onUpdateCheckoutForm = onUpdateCheckoutForm,
                                    onPlaceOrder = onPlaceOrder,
                                    onSubmitUpiEvidence = onSubmitUpiEvidence,
                                    onBrowseCatalog = { onSelectTab(CustomerModeTab.CATALOG) },
                                    onViewOrders = { orderId ->
                                        onSelectOrderForTracking(orderId)
                                        onSelectTab(CustomerModeTab.ORDERS)
                                    }
                                )
                            }
                            CustomerModeTab.ORDERS -> {
                                CustomerOrdersAndTrackingScreen(
                                    state = storefrontState,
                                    lang = preferredLanguage,
                                    selectedOrderId = selectedOrderId,
                                    selectedOrderDetails = selectedOrderDetails,
                                    isMutating = isMutating,
                                    onSelectOrder = onSelectOrderForTracking,
                                    onRespondConsent = onRespondConsent,
                                    onSubmitUpiEvidence = onSubmitUpiEvidence,
                                    onRequestReorder = onRequestReorder,
                                    onSubmitOrderSupportTicket = onSubmitOrderSupportTicket,
                                    onReplyToSupportTicket = onReplyToSupportTicket
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    selectedProductDetail?.let { prod ->
        ProductDetailDialog(
            product = prod,
            categories = storefrontState.categories,
            lang = preferredLanguage,
            onDismiss = { onOpenProductDetail(null) },
            onAddToCart = { option, qty ->
                onAddProductToCart(prod, option, qty, "STOREFRONT")
                onOpenProductDetail(null)
            }
        )
    }

    if (showShoppingListDialog) {
        CustomerShoppingListDialog(
            items = storefrontState.preferences.shoppingListItems,
            products = storefrontState.products,
            lang = preferredLanguage,
            isMutating = isMutating,
            onAddEntry = onAddShoppingListEntry,
            onToggleEntry = onToggleShoppingListEntry,
            onRemoveEntry = onRemoveShoppingListEntry,
            onAddAvailableToCart = onAddShoppingListToCart,
            onDismiss = { showShoppingListDialog = false }
        )
    }

    reorderPreview?.let { preview ->
        ReorderPreviewDialog(
            preview = preview,
            lang = preferredLanguage,
            isMutating = isMutating,
            onConfirmReorder = onConfirmReorder,
            onDismiss = onDismissReorder
        )
    }
}

private fun tabTestTag(tab: CustomerModeTab): String = when (tab) {
    CustomerModeTab.HOME -> "storefront_home_tab"
    CustomerModeTab.CATALOG -> "storefront_catalog_tab"
    CustomerModeTab.AI_ASSISTANT -> "storefront_ai_tab"
    CustomerModeTab.RECIPE_PLANNER -> "storefront_recipes_tab"
    CustomerModeTab.CART -> "storefront_cart_tab"
    CustomerModeTab.ORDERS -> "storefront_orders_tab"
}

@Composable
private fun CustomerTabIcon(tab: CustomerModeTab, cartCount: Int) {
    val icon = when (tab) {
        CustomerModeTab.HOME -> Icons.Default.Storefront
        CustomerModeTab.CATALOG -> Icons.Default.ShoppingBag
        CustomerModeTab.AI_ASSISTANT -> Icons.Default.AutoAwesome
        CustomerModeTab.RECIPE_PLANNER -> Icons.Default.MenuBook
        CustomerModeTab.CART -> Icons.Default.ShoppingCart
        CustomerModeTab.ORDERS -> Icons.Default.ReceiptLong
    }
    if (tab == CustomerModeTab.CART && cartCount > 0) {
        BadgedBox(badge = { Badge { Text(cartCount.toString()) } }) {
            Icon(icon, contentDescription = tab.labelEn)
        }
    } else {
        Icon(icon, contentDescription = tab.labelEn)
    }
}

@Composable
private fun LanguagePillBar(
    current: StorefrontLanguage,
    onSelect: (StorefrontLanguage) -> Unit
) {
    Row(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
        listOf(
            StorefrontLanguage.GU to "ગુજ",
            StorefrontLanguage.HI to "हि",
            StorefrontLanguage.EN to "EN"
        ).forEach { (lang, shortLabel) ->
            val selected = current == lang
            Surface(
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .clickable { onSelect(lang) }
                    .padding(horizontal = 2.dp)
                    .testTag("storefront_lang_${lang.code}")
            ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
                    Text(
                        text = shortLabel,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun StorefrontHomeScreen(
    state: CustomerStorefrontState,
    products: List<CatalogProduct>,
    cartQtyLookup: Map<String, Double>,
    lang: StorefrontLanguage,
    onOpenCatalog: (String?, ProductType?) -> Unit,
    onOpenAi: () -> Unit,
    onOpenRecipes: () -> Unit,
    onOpenShoppingList: () -> Unit,
    onRequestReorder: (OrderRecord) -> Unit,
    onOpenProduct: (CatalogProduct) -> Unit,
    onQuickAdd: (CatalogProduct, SaleOption) -> Unit,
    onSetCartQty: (String, String, Double) -> Unit
) {
    val activeCats = remember(state.categories) { state.categories.filter { it.active } }
    val featured = remember(products) { products.filter { it.featured }.ifEmpty { products.take(8) } }
    val seasonalProducts = remember(products) { products.filter { it.productTypeEnum == ProductType.SEASONAL } }
    val recentOrders = remember(state.myOrders) { state.myOrders.take(4) }
    val aiSettings = state.aiSettings

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Heritage Sacred Invocation & Symmetrical Business Card Hero
        item {
            val store = state.storeInfo
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    Surface(
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "${store?.invocationEn ?: "|| Shree Ganeshay Namah ||"}  •  ${store?.sacredSymbol ?: "|| 卐 ||"}  •  ${store?.invocationGu ?: "।। શ્રી ગણેશાય નમઃ ।।"}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                    Image(
                        painter = painterResource(id = R.drawable.img_hero_basket_1798551850520),
                        contentDescription = "BAJRANG VEGETABLE fresh produce",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(136.dp)
                    )
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.img_woven_basket_emblem_1798627578640),
                                contentDescription = "Woven basket of fresh vegetables and fruits",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(RoundedCornerShape(10.dp))
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text(
                                    text = "${store?.businessName ?: "BAJRANG VEGETABLE"} • ${store?.gujaratiBusinessName ?: "બજરંગ વેજીટેબલ"}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = when (lang) {
                                        StorefrontLanguage.GU -> aiSettings.heroBannerHeadlineGu
                                        else -> aiSettings.heroBannerHeadlineEn
                                    },
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = when (lang) {
                                        StorefrontLanguage.GU -> aiSettings.heroBannerSubtextGu
                                        else -> aiSettings.heroBannerSubtextEn
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.88f),
                                    textAlign = TextAlign.Center
                                )
                            }
                            Image(
                                painter = painterResource(id = R.drawable.img_woven_basket_emblem_1798627578640),
                                contentDescription = "Woven basket of fresh vegetables and fruits",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(RoundedCornerShape(10.dp))
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            Button(
                                onClick = { onOpenCatalog(null, null) },
                                modifier = Modifier.weight(1f).testTag("home_shop_all_button")
                            ) {
                                Text(
                                    when (lang) {
                                        StorefrontLanguage.GU -> "ખરીદી કરો"
                                        StorefrontLanguage.HI -> "खरीदारी करें"
                                        StorefrontLanguage.EN -> "Shop Produce"
                                    }
                                )
                            }
                            if (aiSettings.recipePlannerEnabled) {
                                OutlinedButton(
                                    onClick = onOpenRecipes,
                                    modifier = Modifier.weight(1f).testTag("home_recipe_planner_button")
                                ) {
                                    Text(
                                        when (lang) {
                                            StorefrontLanguage.GU -> "વાનગી પ્લાનર"
                                            StorefrontLanguage.HI -> "रेसिपी प्लानर"
                                            StorefrontLanguage.EN -> "Recipe Planner"
                                        }
                                    )
                                }
                            }
                        }
                        OutlinedButton(
                            onClick = onOpenShoppingList,
                            modifier = Modifier.fillMaxWidth().testTag("home_shopping_list_button")
                        ) {
                            Icon(Icons.Default.Checklist, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                when (lang) {
                                    StorefrontLanguage.GU -> "સેવ્ડ શોપિંગ લિસ્ટ (${state.preferences.shoppingListItems.count { !it.checked }})"
                                    StorefrontLanguage.HI -> "मेरी शॉपिंग लिस्ट (${state.preferences.shoppingListItems.count { !it.checked }})"
                                    StorefrontLanguage.EN -> "My Shopping List (${state.preferences.shoppingListItems.count { !it.checked }})"
                                }
                            )
                        }
                    }
                }
            }
        }

        // Quick Veg vs Fruits Discovery Filters
        item {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = false,
                    onClick = { onOpenCatalog(null, ProductType.VEGETABLE) },
                    label = {
                        Text(
                            when (lang) {
                                StorefrontLanguage.GU -> "તાજા શાકભાજી"
                                StorefrontLanguage.HI -> "ताज़ा सब्ज़ियाँ"
                                StorefrontLanguage.EN -> "Vegetables"
                            }
                        )
                    },
                    modifier = Modifier.testTag("home_filter_vegetables")
                )
                FilterChip(
                    selected = false,
                    onClick = { onOpenCatalog(null, ProductType.FRUIT) },
                    label = {
                        Text(
                            when (lang) {
                                StorefrontLanguage.GU -> "તાજા ફળો"
                                StorefrontLanguage.HI -> "ताज़ा फल"
                                StorefrontLanguage.EN -> "Fruits"
                            }
                        )
                    },
                    modifier = Modifier.testTag("home_filter_fruits")
                )
                if (seasonalProducts.isNotEmpty()) {
                    FilterChip(
                        selected = false,
                        onClick = { onOpenCatalog(null, ProductType.SEASONAL) },
                        label = {
                            Text(
                                when (lang) {
                                    StorefrontLanguage.GU -> "મોસમી વસ્તુઓ"
                                    StorefrontLanguage.HI -> "मौसमी उत्पाद"
                                    StorefrontLanguage.EN -> "Seasonal (${seasonalProducts.size})"
                                }
                            )
                        },
                        modifier = Modifier.testTag("home_filter_seasonal")
                    )
                }
            }
        }

        // AI & Recipe Quick Entry Banner
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpenAi)
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(
                            Icons.Default.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = when (lang) {
                                StorefrontLanguage.GU -> "AI શોપિંગ સહાયક • ગુજરાતી / હિન્દી / English"
                                StorefrontLanguage.HI -> "AI शॉपिंग असिस्टेंट • हिन्दी / ગુજરાતી / English"
                                StorefrontLanguage.EN -> "Multilingual AI Shopping Assistant"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = when (lang) {
                                StorefrontLanguage.GU -> "ટાઈપ કરો: \"૫ લોકો માટે પાવ ભાજી\" કે \"ટમેટા ૨ કિલો અને બટાકા ૧ કિલો\""
                                StorefrontLanguage.HI -> "पूछें: \"5 लोगों के लिए पाव भाजी\" या \"टमाटर का भाव\""
                                StorefrontLanguage.EN -> "Try: \"Pav Bhaji for 5 people\" or \"Add 2 kg potato and 1 kg tomato\""
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Buy Again / Quick Reorder from customer's real past orders
        if (recentOrders.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = when (lang) {
                            StorefrontLanguage.GU -> "ફરીથી ઓર્ડર કરો (તમારા પાછલા ઓર્ડર)"
                            StorefrontLanguage.HI -> "फिर से ऑर्डर करें (पिछले ऑर्डर)"
                            StorefrontLanguage.EN -> "Buy Again (Quick Reorder)"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(recentOrders, key = { it.id }) { pastOrder ->
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                modifier = Modifier.width(230.dp)
                            ) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text(pastOrder.orderNumber, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                        Text(CurrencyMath.formatPaiseToInr(pastOrder.grandTotalPaise), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                                    }
                                    Text("${pastOrder.fulfilmentTypeEnum.label} • ${pastOrder.orderStatusEnum.label}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    OutlinedButton(
                                        onClick = { onRequestReorder(pastOrder) },
                                        modifier = Modifier.fillMaxWidth().testTag("home_reorder_${pastOrder.orderNumber}")
                                    ) {
                                        Icon(Icons.Default.Replay, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(if (lang == StorefrontLanguage.GU) "ફરી ઓર્ડર કરો" else "Reorder")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Categories strip
        if (activeCats.isNotEmpty()) {
            item {
                Text(
                    text = when (lang) {
                        StorefrontLanguage.GU -> "શ્રેણીઓ (${activeCats.size})"
                        StorefrontLanguage.HI -> "श्रेणियाँ (${activeCats.size})"
                        StorefrontLanguage.EN -> "Categories (${activeCats.size})"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(activeCats, key = { it.id }) { cat ->
                        val catLabel = when (lang) {
                            StorefrontLanguage.GU -> cat.nameGu.ifBlank { cat.nameEn }
                            StorefrontLanguage.HI -> cat.nameHi.ifBlank { cat.nameEn }
                            StorefrontLanguage.EN -> cat.nameEn
                        }
                        FilterChip(
                            selected = false,
                            onClick = { onOpenCatalog(cat.id, null) },
                            label = { Text(catLabel) }
                        )
                    }
                }
            }
        }

        // Conditional Seasonal Produce section when published seasonal products exist
        if (seasonalProducts.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = when (lang) {
                            StorefrontLanguage.GU -> "મોસમી ખાસ (${seasonalProducts.size})"
                            StorefrontLanguage.HI -> "मौसमी विशेष (${seasonalProducts.size})"
                            StorefrontLanguage.EN -> "Seasonal Produce (${seasonalProducts.size})"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    TextButton(onClick = { onOpenCatalog(null, ProductType.SEASONAL) }) {
                        Text(if (lang == StorefrontLanguage.GU) "બધી જુઓ" else "See All")
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(seasonalProducts.take(6), key = { it.id }) { prod ->
                        val defaultOpt = prod.defaultSaleOption
                        val qtyInCart = defaultOpt?.let { cartQtyLookup["${prod.id}::${it.id}"] ?: 0.0 } ?: 0.0
                        Box(modifier = Modifier.width(300.dp)) {
                            StorefrontProductCard(
                                product = prod,
                                lang = lang,
                                oosLabel = if (lang == StorefrontLanguage.GU) aiSettings.outOfStockLabelGu else aiSettings.outOfStockLabelEn,
                                onClick = { onOpenProduct(prod) },
                                onQuickAdd = { opt -> onQuickAdd(prod, opt) },
                                inCartQty = qtyInCart,
                                onSetCartQty = { opt, q -> onSetCartQty(prod.id, opt.id, q) }
                            )
                        }
                    }
                }
            }
        }

        // Live Published Produce Highlights
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = when (lang) {
                        StorefrontLanguage.GU -> "તાજી વસ્તુઓ (${products.size})"
                        StorefrontLanguage.HI -> "ताज़ा उत्पाद (${products.size})"
                        StorefrontLanguage.EN -> "Store Catalogue (${products.size})"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                TextButton(onClick = { onOpenCatalog(null, null) }) {
                    Text(
                        when (lang) {
                            StorefrontLanguage.GU -> "બધી જુઓ"
                            StorefrontLanguage.HI -> "सभी देखें"
                            StorefrontLanguage.EN -> "View All"
                        }
                    )
                }
            }
        }

        if (featured.isEmpty()) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = when (lang) {
                                StorefrontLanguage.GU -> "હાલમાં કોઈ વસ્તુ પ્રકાશિત નથી"
                                StorefrontLanguage.HI -> "अभी कोई उत्पाद प्रकाशित नहीं है"
                                StorefrontLanguage.EN -> "No Published Products Live Yet"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "The store owner has not published products to the public storefront yet.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(featured, key = { it.id }) { prod ->
                val defaultOpt = prod.defaultSaleOption
                val qtyInCart = defaultOpt?.let { cartQtyLookup["${prod.id}::${it.id}"] ?: 0.0 } ?: 0.0
                StorefrontProductCard(
                    product = prod,
                    lang = lang,
                    oosLabel = if (lang == StorefrontLanguage.GU) aiSettings.outOfStockLabelGu else aiSettings.outOfStockLabelEn,
                    onClick = { onOpenProduct(prod) },
                    onQuickAdd = { opt -> onQuickAdd(prod, opt) },
                    inCartQty = qtyInCart,
                    onSetCartQty = { opt, q -> onSetCartQty(prod.id, opt.id, q) }
                )
            }
        }

        // Authentic Store Identity Footer
        item {
            BajrangStoreIdentityFooter(state = state, lang = lang)
        }
    }
}

@Composable
private fun StorefrontCatalogScreen(
    state: CustomerStorefrontState,
    filteredProducts: List<CatalogProduct>,
    searchSuggestions: List<CatalogSearchEngine.SearchSuggestionItem>,
    cartQtyLookup: Map<String, Double>,
    filter: StorefrontFilterState,
    lang: StorefrontLanguage,
    onUpdateFilter: ((StorefrontFilterState) -> StorefrontFilterState) -> Unit,
    onResetFilters: () -> Unit,
    onOpenProduct: (CatalogProduct) -> Unit,
    onQuickAdd: (CatalogProduct, SaleOption) -> Unit,
    onSetCartQty: (String, String, Double) -> Unit
) {
    val activeCats = remember(state.categories) { state.categories.filter { it.active } }
    val aiSettings = state.aiSettings

    Column(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = filter.query,
                onValueChange = { q -> onUpdateFilter { it.copy(query = q) } },
                placeholder = {
                    Text(
                        when (lang) {
                            StorefrontLanguage.GU -> "શોધો: ટમેટા, બટાકા, કેરી, tomato..."
                            StorefrontLanguage.HI -> "खोजें: टमाटर, आलू, आम, tomato..."
                            StorefrontLanguage.EN -> "Search EN / GU / HI / Bataka / Tameta..."
                        }
                    )
                },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                trailingIcon = {
                    if (filter.query.isNotBlank()) {
                        IconButton(onClick = { onUpdateFilter { it.copy(query = "") } }) {
                            Icon(Icons.Default.Clear, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("storefront_search_input")
            )

            // Live Multilingual Search Suggestions strip
            if (searchSuggestions.isNotEmpty()) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    searchSuggestions.forEachIndexed { idx, sug ->
                        FilterChip(
                            selected = false,
                            onClick = {
                                onUpdateFilter { it.copy(query = sug.query) }
                            },
                            label = {
                                val priceStr = if (sug.pricePaise > 0L) " (${CurrencyMath.formatPaiseToInr(sug.pricePaise)})" else ""
                                Text(
                                    text = "${sug.label}$priceStr",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            modifier = Modifier.testTag("suggestion_chip_$idx")
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilterChip(
                    selected = filter.categoryId == null && filter.productTypeFilter == null,
                    onClick = { onUpdateFilter { it.copy(categoryId = null, productTypeFilter = null) } },
                    label = { Text("All") }
                )
                FilterChip(
                    selected = filter.productTypeFilter == ProductType.VEGETABLE,
                    onClick = {
                        onUpdateFilter {
                            it.copy(
                                productTypeFilter = if (it.productTypeFilter == ProductType.VEGETABLE) null else ProductType.VEGETABLE
                            )
                        }
                    },
                    label = { Text(if (lang == StorefrontLanguage.GU) "શાકભાજી" else "Vegetables") },
                    modifier = Modifier.testTag("catalog_filter_vegetables")
                )
                FilterChip(
                    selected = filter.productTypeFilter == ProductType.FRUIT,
                    onClick = {
                        onUpdateFilter {
                            it.copy(
                                productTypeFilter = if (it.productTypeFilter == ProductType.FRUIT) null else ProductType.FRUIT
                            )
                        }
                    },
                    label = { Text(if (lang == StorefrontLanguage.GU) "ફળો" else "Fruits") },
                    modifier = Modifier.testTag("catalog_filter_fruits")
                )
                FilterChip(
                    selected = filter.productTypeFilter == ProductType.SEASONAL,
                    onClick = {
                        onUpdateFilter {
                            it.copy(
                                productTypeFilter = if (it.productTypeFilter == ProductType.SEASONAL) null else ProductType.SEASONAL
                            )
                        }
                    },
                    label = { Text(if (lang == StorefrontLanguage.GU) "મોસમી" else "Seasonal") },
                    modifier = Modifier.testTag("catalog_filter_seasonal")
                )
                FilterChip(
                    selected = filter.inStockOnly,
                    onClick = { onUpdateFilter { it.copy(inStockOnly = !it.inStockOnly) } },
                    label = { Text(if (lang == StorefrontLanguage.GU) "સ્ટોકમાં" else "In Stock") }
                )
                FilterChip(
                    selected = filter.sortBy == CatalogSortOption.PRICE_LOW_HIGH,
                    onClick = {
                        onUpdateFilter {
                            it.copy(
                                sortBy = if (it.sortBy == CatalogSortOption.PRICE_LOW_HIGH) CatalogSortOption.DISPLAY_ORDER else CatalogSortOption.PRICE_LOW_HIGH
                            )
                        }
                    },
                    label = { Text(if (lang == StorefrontLanguage.GU) "ઓછો ભાવ" else "Low Price") }
                )
                activeCats.forEach { cat ->
                    val label = when (lang) {
                        StorefrontLanguage.GU -> cat.nameGu.ifBlank { cat.nameEn }
                        StorefrontLanguage.HI -> cat.nameHi.ifBlank { cat.nameEn }
                        StorefrontLanguage.EN -> cat.nameEn
                    }
                    FilterChip(
                        selected = filter.categoryId == cat.id,
                        onClick = {
                            onUpdateFilter {
                                it.copy(categoryId = if (it.categoryId == cat.id) null else cat.id)
                            }
                        },
                        label = { Text(label) }
                    )
                }
            }
        }

        if (filteredProducts.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = when (lang) {
                            StorefrontLanguage.GU -> "કોઈ વસ્તુ મળી નથી."
                            StorefrontLanguage.HI -> "कोई उत्पाद नहीं मिला।"
                            StorefrontLanguage.EN -> "No matching produce found."
                        },
                        style = MaterialTheme.typography.titleSmall
                    )
                    OutlinedButton(onClick = onResetFilters) {
                        Text("Reset Filters")
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(filteredProducts, key = { it.id }) { prod ->
                    val defaultOpt = prod.defaultSaleOption
                    val qtyInCart = defaultOpt?.let { cartQtyLookup["${prod.id}::${it.id}"] ?: 0.0 } ?: 0.0
                    StorefrontProductCard(
                        product = prod,
                        lang = lang,
                        oosLabel = if (lang == StorefrontLanguage.GU) aiSettings.outOfStockLabelGu else aiSettings.outOfStockLabelEn,
                        onClick = { onOpenProduct(prod) },
                        onQuickAdd = { opt -> onQuickAdd(prod, opt) },
                        inCartQty = qtyInCart,
                        onSetCartQty = { opt, q -> onSetCartQty(prod.id, opt.id, q) }
                    )
                }
            }
        }
    }
}

@Composable
fun StorefrontProductCard(
    product: CatalogProduct,
    lang: StorefrontLanguage,
    oosLabel: String,
    onClick: () -> Unit,
    onQuickAdd: (SaleOption) -> Unit,
    modifier: Modifier = Modifier,
    inCartQty: Double = 0.0,
    onSetCartQty: ((SaleOption, Double) -> Unit)? = null
) {
    val activeOptions = remember(product.saleOptions) {
        product.saleOptions.filter { it.active && OrderValidationEngine.effectiveOptionPricePaise(it) > 0L }
    }
    var selectedOption by remember(product.id, activeOptions) {
        mutableStateOf(activeOptions.firstOrNull { it.defaultOption } ?: activeOptions.firstOrNull())
    }
    val outOfStock = product.trackInventory && !product.allowBackorder && product.availableQuantity <= 0.0
    val primaryTitle = when (lang) {
        StorefrontLanguage.GU -> product.nameGu.ifBlank { product.nameEn }
        StorefrontLanguage.HI -> product.nameHi.ifBlank { product.nameEn }
        StorefrontLanguage.EN -> product.nameEn.ifBlank { product.nameGu }
    }
    val secondaryTitle = when (lang) {
        StorefrontLanguage.GU -> product.nameEn
        StorefrontLanguage.HI -> "${product.nameGu} • ${product.nameEn}".trim(' ', '•')
        StorefrontLanguage.EN -> product.nameGu
    }
    val opt = selectedOption
    val effectivePrice = opt?.let { OrderValidationEngine.effectiveOptionPricePaise(it) } ?: product.minSellingPricePaise

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = MaterialTheme.shapes.medium,
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("storefront_product_${product.id}")
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ProduceThumbnail(
                dataUri = product.primaryImageDataUri,
                contentDesc = primaryTitle,
                sizeDp = 76
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = primaryTitle,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    if (inCartQty > 0.0) {
                        Surface(
                            color = StatusSuccess.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier.testTag("product_in_cart_badge_${product.id}")
                        ) {
                            Text(
                                text = "In Cart: $inCartQty",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = StatusSuccess,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                if (secondaryTitle.isNotBlank() && secondaryTitle != primaryTitle) {
                    Text(
                        text = secondaryTitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // Active sale units selector
                if (activeOptions.isNotEmpty()) {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        activeOptions.forEach { option ->
                            val isSel = option.id == opt?.id
                            FilterChip(
                                selected = isSel,
                                onClick = { selectedOption = option },
                                label = { Text("${option.optionName} (${CurrencyMath.formatPaiseToInr(OrderValidationEngine.effectiveOptionPricePaise(option))})") }
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = if (effectivePrice > 0L) CurrencyMath.formatPaiseToInr(effectivePrice) else "Price Unset",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = if (outOfStock) {
                                oosLabel.ifBlank { "Out of Stock" }
                            } else if (product.trackInventory) {
                                "In Stock: ${product.availableQuantity} ${product.baseStockUnit}"
                            } else {
                                "Available"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (outOfStock) StatusDanger else StatusSuccess
                        )
                    }

                    if (inCartQty > 0.0 && opt != null && onSetCartQty != null) {
                        val step = opt.quantityStep.coerceAtLeast(0.25)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            IconButton(
                                onClick = { onSetCartQty(opt, (inCartQty - step).coerceAtLeast(0.0)) },
                                modifier = Modifier.testTag("dec_cart_${product.id}")
                            ) {
                                Icon(Icons.Default.Remove, contentDescription = "Decrease $primaryTitle quantity")
                            }
                            Text(
                                text = "$inCartQty",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                            IconButton(
                                enabled = !outOfStock,
                                onClick = { onSetCartQty(opt, inCartQty + step) },
                                modifier = Modifier.testTag("add_to_cart_${product.id}")
                            ) {
                                Icon(Icons.Default.Add, contentDescription = "Increase $primaryTitle quantity")
                            }
                        }
                    } else {
                        Button(
                            enabled = !outOfStock && opt != null && effectivePrice > 0L,
                            onClick = { if (opt != null) onQuickAdd(opt) },
                            modifier = Modifier.testTag("add_to_cart_${product.id}")
                        ) {
                            Icon(Icons.Default.AddShoppingCart, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                when (lang) {
                                    StorefrontLanguage.GU -> "ઉમેરો"
                                    StorefrontLanguage.HI -> "जोड़ें"
                                    StorefrontLanguage.EN -> "Add"
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProduceThumbnail(
    dataUri: String,
    contentDesc: String,
    sizeDp: Int
) {
    val bmp: Bitmap? = remember(dataUri) {
        if (dataUri.startsWith("data:image")) ImageEncodingUtils.decodeDataUriToBitmap(dataUri) else null
    }
    Surface(
        modifier = Modifier.size(sizeDp.dp),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant
    ) {
        if (bmp != null) {
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = contentDesc,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else if (dataUri.startsWith("http")) {
            AsyncImage(
                model = dataUri,
                contentDescription = contentDesc,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Default.ShoppingBag,
                    contentDescription = contentDesc,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun ProductDetailDialog(
    product: CatalogProduct,
    categories: List<ProductCategory>,
    lang: StorefrontLanguage,
    onDismiss: () -> Unit,
    onAddToCart: (SaleOption, Double) -> Unit
) {
    val activeOptions = remember(product.saleOptions) {
        product.saleOptions.filter { it.active && OrderValidationEngine.effectiveOptionPricePaise(it) > 0L }
    }
    var selectedOpt by remember(product.id) {
        mutableStateOf(activeOptions.firstOrNull { it.defaultOption } ?: activeOptions.firstOrNull())
    }
    var qty by remember(selectedOpt?.id) {
        mutableStateOf(selectedOpt?.minimumSaleQty?.coerceAtLeast(selectedOpt?.quantityStep ?: 1.0) ?: 1.0)
    }
    val outOfStock = product.trackInventory && !product.allowBackorder && product.availableQuantity <= 0.0
    val cat = categories.firstOrNull { it.id == product.categoryId }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(
                    when (lang) {
                        StorefrontLanguage.GU -> product.nameGu.ifBlank { product.nameEn }
                        StorefrontLanguage.HI -> product.nameHi.ifBlank { product.nameEn }
                        StorefrontLanguage.EN -> product.nameEn
                    },
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${product.nameEn} • ${product.nameGu}".trim(' ', '•'),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ProduceThumbnail(
                    dataUri = product.primaryImageDataUri,
                    contentDesc = product.nameEn,
                    sizeDp = 120
                )
                if (cat != null) {
                    Text(
                        text = "Category: ${if (lang == StorefrontLanguage.GU) cat.nameGu.ifBlank { cat.nameEn } else cat.nameEn}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                val desc = when (lang) {
                    StorefrontLanguage.GU -> product.shortDescGu.ifBlank { product.shortDescEn }
                    StorefrontLanguage.HI -> product.shortDescHi.ifBlank { product.shortDescEn }
                    StorefrontLanguage.EN -> product.shortDescEn
                }
                if (desc.isNotBlank()) {
                    Text(desc, style = MaterialTheme.typography.bodySmall)
                }

                if (activeOptions.isNotEmpty()) {
                    Text("Select Pack / Weight", style = MaterialTheme.typography.labelLarge)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        activeOptions.forEach { option ->
                            val ep = OrderValidationEngine.effectiveOptionPricePaise(option)
                            FilterChip(
                                selected = selectedOpt?.id == option.id,
                                onClick = {
                                    selectedOpt = option
                                    qty = option.minimumSaleQty.coerceAtLeast(option.quantityStep.coerceAtLeast(0.25))
                                },
                                label = { Text("${option.optionName} • ${CurrencyMath.formatPaiseToInr(ep)}") }
                            )
                        }
                    }
                }

                selectedOpt?.let { opt ->
                    val step = opt.quantityStep.coerceAtLeast(0.25)
                    val minQ = opt.minimumSaleQty.coerceAtLeast(step)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        IconButton(
                            onClick = { if (qty - step >= minQ - 1e-6) qty -= step },
                            enabled = qty - step >= minQ - 1e-6
                        ) {
                            Icon(Icons.Default.Remove, contentDescription = "Decrease quantity")
                        }
                        Text("$qty × ${opt.optionName}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        IconButton(
                            onClick = { qty += step }
                        ) {
                            Icon(Icons.Default.Add, contentDescription = "Increase quantity")
                        }
                    }
                    val total = OrderValidationEngine.computeLineTotalPaise(
                        OrderValidationEngine.effectiveOptionPricePaise(opt),
                        qty
                    )
                    Text(
                        text = "Line Total: ${CurrencyMath.formatPaiseToInr(total)}",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !outOfStock && selectedOpt != null,
                onClick = { selectedOpt?.let { onAddToCart(it, qty) } }
            ) {
                Text(if (outOfStock) "Out of Stock" else "Add to Cart")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
private fun CustomerCartAndCheckoutScreen(
    state: CustomerStorefrontState,
    lang: StorefrontLanguage,
    validatedCart: ValidatedCartSummary,
    checkoutForm: CustomerCheckoutFormState,
    isMutating: Boolean,
    onSetCartQuantity: (String, String, Double) -> Unit,
    onClearCart: () -> Unit,
    onUpdateCheckoutForm: ((CustomerCheckoutFormState) -> CustomerCheckoutFormState) -> Unit,
    onPlaceOrder: () -> Unit,
    onSubmitUpiEvidence: (OrderRecord, PaymentIntent, String, String, Long, String, ByteArray, () -> Unit) -> Unit,
    onBrowseCatalog: () -> Unit,
    onViewOrders: (String) -> Unit
) {
    val context = LocalContext.current
    val activeOrder = checkoutForm.activeCheckoutOrderId?.let { ordId ->
        state.myOrders.firstOrNull { it.id == ordId }
    }
    val activeIntent = activeOrder?.let { ord ->
        state.myPaymentIntents.firstOrNull { it.id == ord.paymentIntentId || it.orderId == ord.id }
    }

    var payerNameInput by remember(activeOrder?.id) { mutableStateOf(activeOrder?.customerName.orEmpty()) }
    var utrInput by remember(activeOrder?.id) { mutableStateOf("") }
    var amountInput by remember(activeOrder?.id) {
        mutableStateOf(activeOrder?.let { CurrencyMath.formatPaisePlain(it.grandTotalPaise) }.orEmpty())
    }
    var pickedFilename by remember(activeOrder?.id) { mutableStateOf("") }
    var pickedBytes by remember(activeOrder?.id) { mutableStateOf<ByteArray?>(null) }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            }.getOrNull()?.let { bytes ->
                pickedBytes = bytes
                pickedFilename = "upi_proof_${System.currentTimeMillis()}.jpg"
            }
        }
    }

    val checkoutStep = when {
        activeOrder != null && activeIntent != null && activeOrder.paymentStatusEnum != OrderPaymentStatus.VERIFIED -> 3
        validatedCart.lines.isNotEmpty() -> 2
        else -> 1
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            CheckoutStepIndicator(currentStep = checkoutStep, lang = lang)
        }
        // Pending UPI Payment Card right after Checkout
        if (activeOrder != null && activeIntent != null && activeOrder.paymentStatusEnum != OrderPaymentStatus.VERIFIED) {
            item {
                StaticUpiQrPaymentCard(
                    order = activeOrder,
                    intent = activeIntent,
                    paymentConfig = state.publicPaymentConfig,
                    lang = lang,
                    payerNameInput = payerNameInput,
                    onPayerChange = { payerNameInput = it },
                    utrInput = utrInput,
                    onUtrChange = { utrInput = it },
                    amountInput = amountInput,
                    onAmountChange = { amountInput = it },
                    pickedFilename = pickedFilename,
                    pickedBytes = pickedBytes,
                    isMutating = isMutating,
                    onPickScreenshot = {
                        photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    onSubmitEvidence = {
                        val bytes = pickedBytes ?: return@StaticUpiQrPaymentCard
                        val amtPaise = CurrencyMath.parseRupeesToPaise(amountInput) ?: activeOrder.grandTotalPaise
                        onSubmitUpiEvidence(
                            activeOrder,
                            activeIntent,
                            payerNameInput,
                            utrInput,
                            amtPaise,
                            pickedFilename.ifBlank { "upi_screenshot.jpg" },
                            bytes
                        ) {
                            onViewOrders(activeOrder.id)
                        }
                    },
                    onViewOrders = { onViewOrders(activeOrder.id) }
                )
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = when (lang) {
                        StorefrontLanguage.GU -> "શેર્ડ શોપિંગ કાર્ટ (${validatedCart.lines.size})"
                        StorefrontLanguage.HI -> "शेयर्ड शॉपिंग कार्ट (${validatedCart.lines.size})"
                        StorefrontLanguage.EN -> "Shared Shopping Cart (${validatedCart.lines.size})"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                if (validatedCart.lines.isNotEmpty()) {
                    TextButton(onClick = onClearCart) {
                        Text("Clear Cart")
                    }
                }
            }
        }

        if (validatedCart.lines.isEmpty()) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Default.ShoppingCart, contentDescription = null, modifier = Modifier.size(36.dp), tint = MaterialTheme.colorScheme.primary)
                        Text(
                            text = when (lang) {
                                StorefrontLanguage.GU -> "તમારું કાર્ટ ખાલી છે. દુકાન, AI મદદ અથવા વાનગી પ્લાનરથી વસ્તુઓ ઉમેરો."
                                StorefrontLanguage.HI -> "आपका कार्ट खाली है। स्टोर, AI सहायक या रेसिपी प्लानर से आइटम जोड़ें।"
                                StorefrontLanguage.EN -> "Your cart is empty. Add items from Storefront, AI Assistant, or Recipe Planner."
                            },
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Button(onClick = onBrowseCatalog) {
                            Text("Browse Catalogue")
                        }
                    }
                }
            }
        } else {
            items(validatedCart.lines, key = { "${it.product.id}_${it.saleOption.id}" }) { line ->
                val step = line.saleOption.quantityStep.coerceAtLeast(0.25)
                val unitPrice = OrderValidationEngine.effectiveOptionPricePaise(line.saleOption)
                val lineTotal = OrderValidationEngine.computeLineTotalPaise(unitPrice, line.quantity)
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = when (lang) {
                                    StorefrontLanguage.GU -> line.product.nameGu.ifBlank { line.product.nameEn }
                                    StorefrontLanguage.HI -> line.product.nameHi.ifBlank { line.product.nameEn }
                                    StorefrontLanguage.EN -> line.product.nameEn
                                },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "${line.saleOption.optionName} • ${CurrencyMath.formatPaiseToInr(unitPrice)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "Total: ${CurrencyMath.formatPaiseToInr(lineTotal)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(onClick = { onSetCartQuantity(line.product.id, line.saleOption.id, line.quantity - step) }) {
                            Icon(Icons.Default.Remove, contentDescription = "Decrease")
                        }
                        Text("${line.quantity}", fontWeight = FontWeight.Bold)
                        IconButton(onClick = { onSetCartQuantity(line.product.id, line.saleOption.id, line.quantity + step) }) {
                            Icon(Icons.Default.Add, contentDescription = "Increase")
                        }
                        IconButton(onClick = { onSetCartQuantity(line.product.id, line.saleOption.id, 0.0) }) {
                            Icon(Icons.Default.Delete, contentDescription = "Remove", tint = StatusDanger)
                        }
                    }
                }
            }

            // Checkout Form
            item {
                val orderSettings = state.orderSettings
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = when (lang) {
                                StorefrontLanguage.GU -> "ચેકઆઉટ વિગતો"
                                StorefrontLanguage.HI -> "चेकआउट विवरण"
                                StorefrontLanguage.EN -> "Checkout & Fulfilment"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = checkoutForm.fulfilmentType == FulfilmentType.PICKUP,
                                onClick = {
                                    onUpdateCheckoutForm { it.copy(fulfilmentType = FulfilmentType.PICKUP, selectedSlotId = "") }
                                },
                                enabled = orderSettings.pickupEnabled,
                                label = { Text("Store Pickup") }
                            )
                            FilterChip(
                                selected = checkoutForm.fulfilmentType == FulfilmentType.DELIVERY,
                                onClick = {
                                    onUpdateCheckoutForm { it.copy(fulfilmentType = FulfilmentType.DELIVERY, selectedSlotId = "") }
                                },
                                enabled = orderSettings.deliveryEnabled,
                                label = { Text(if (orderSettings.deliveryEnabled) "Local Delivery" else "Delivery Off") }
                            )
                        }

                        if (checkoutForm.fulfilmentType == FulfilmentType.DELIVERY && state.deliveryZones.isNotEmpty()) {
                            Text("Delivery Zone", style = MaterialTheme.typography.labelLarge)
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                state.deliveryZones.forEach { zone ->
                                    FilterChip(
                                        selected = checkoutForm.selectedZoneId == zone.id,
                                        onClick = { onUpdateCheckoutForm { it.copy(selectedZoneId = zone.id) } },
                                        label = { Text("${zone.zoneName} (${CurrencyMath.formatPaiseToInr(zone.deliveryFeePaise)})") }
                                    )
                                }
                            }
                        }

                        val matchingSlots = state.fulfilmentSlots.filter {
                            it.active && it.fulfilmentTypeEnum == checkoutForm.fulfilmentType && it.remainingCapacity > 0
                        }
                        if (matchingSlots.isNotEmpty()) {
                            Text("Time Slot", style = MaterialTheme.typography.labelLarge)
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                matchingSlots.forEach { slot ->
                                    FilterChip(
                                        selected = checkoutForm.selectedSlotId == slot.id,
                                        onClick = { onUpdateCheckoutForm { it.copy(selectedSlotId = slot.id) } },
                                        label = { Text("${slot.dateIso} • ${slot.windowLabel}") }
                                    )
                                }
                            }
                        }

                        OutlinedTextField(
                            value = checkoutForm.customerName,
                            onValueChange = { v -> onUpdateCheckoutForm { it.copy(customerName = v) } },
                            label = { Text("Full Name *") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("checkout_name_input")
                        )
                        OutlinedTextField(
                            value = checkoutForm.customerMobile,
                            onValueChange = { v -> onUpdateCheckoutForm { it.copy(customerMobile = v) } },
                            label = { Text("10-Digit Mobile *") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("checkout_mobile_input")
                        )
                        if (checkoutForm.fulfilmentType == FulfilmentType.DELIVERY) {
                            OutlinedTextField(
                                value = checkoutForm.deliveryAddress,
                                onValueChange = { v -> onUpdateCheckoutForm { it.copy(deliveryAddress = v) } },
                                label = { Text("Delivery Address (Vastral / Ahmedabad) *") },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        OutlinedTextField(
                            value = checkoutForm.customerNotes,
                            onValueChange = { v -> onUpdateCheckoutForm { it.copy(customerNotes = v) } },
                            label = { Text("Order Notes (optional)") },
                            modifier = Modifier.fillMaxWidth()
                        )

                        HorizontalDivider()
                        SummaryLine("Subtotal", CurrencyMath.formatPaiseToInr(validatedCart.subtotalPaise))
                        if (validatedCart.deliveryFeePaise > 0L) {
                            SummaryLine("Delivery Fee", CurrencyMath.formatPaiseToInr(validatedCart.deliveryFeePaise))
                        }
                        if (validatedCart.taxPaise > 0L) {
                            SummaryLine("GST", CurrencyMath.formatPaiseToInr(validatedCart.taxPaise))
                        }
                        SummaryLine("Grand Total", CurrencyMath.formatPaiseToInr(validatedCart.grandTotalPaise), bold = true)

                        if (validatedCart.validationErrors.isNotEmpty()) {
                            Surface(color = StatusDanger.copy(alpha = 0.1f), shape = RoundedCornerShape(8.dp)) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    validatedCart.validationErrors.forEach { err ->
                                        Text("• $err", style = MaterialTheme.typography.bodySmall, color = StatusDanger)
                                    }
                                }
                            }
                        }

                        Button(
                            enabled = !isMutating && validatedCart.isValid,
                            onClick = onPlaceOrder,
                            modifier = Modifier.fillMaxWidth().testTag("storefront_checkout_button")
                        ) {
                            Icon(Icons.Default.QrCode2, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                when (lang) {
                                    StorefrontLanguage.GU -> "ઓર્ડર મૂકો અને UPI QR થી ચૂકવો"
                                    StorefrontLanguage.HI -> "ऑर्डर बुक करें और UPI QR से भुगतान करें"
                                    StorefrontLanguage.EN -> "Place Order & Pay via Static UPI QR"
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StaticUpiQrPaymentCard(
    order: OrderRecord,
    intent: PaymentIntent,
    paymentConfig: com.example.data.model.PublicPaymentConfigSnapshot?,
    lang: StorefrontLanguage,
    payerNameInput: String,
    onPayerChange: (String) -> Unit,
    utrInput: String,
    onUtrChange: (String) -> Unit,
    amountInput: String,
    onAmountChange: (String) -> Unit,
    pickedFilename: String,
    pickedBytes: ByteArray?,
    isMutating: Boolean,
    onPickScreenshot: () -> Unit,
    onSubmitEvidence: () -> Unit,
    onViewOrders: () -> Unit
) {
    val context = LocalContext.current
    val qrBitmap: Bitmap? = remember(paymentConfig?.qrImageDataUri) {
        val uri = paymentConfig?.qrImageDataUri.orEmpty()
        if (uri.startsWith("data:image")) {
            ImageEncodingUtils.decodeDataUriToBitmap(uri)
        } else {
            OfficialMerchantQrSeed.loadBundledOfficialQrBytes(context)?.let { bytes ->
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            }
        }
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth().testTag("storefront_upi_qr_card")
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.Payments, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text(
                    text = "Pay Order ${order.orderNumber}: ${CurrencyMath.formatPaiseToInr(order.grandTotalPaise)}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }

            Surface(color = StatusWarning.copy(alpha = 0.14f), shape = RoundedCornerShape(8.dp)) {
                Row(modifier = Modifier.padding(10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.Lock, contentDescription = null, tint = StatusWarning, modifier = Modifier.size(18.dp))
                    Text(
                        text = when (lang) {
                            StorefrontLanguage.GU -> "મહત્વપૂર્ણ: સ્ક્રીનશોટ અપલોડ કરવાથી ઓર્ડર આપમેળે Paid થતો નથી. બજરંગ વેજીટેબલ દ્વારા બેંક ચકાસણી પછી જ ઓર્ડર કન્ફર્મ થશે."
                            StorefrontLanguage.HI -> "महत्वपूर्ण: स्क्रीनशॉट अपलोड करने से भुगतान अपने-आप स्वीकृत नहीं होता। व्यापारी द्वारा पुष्टि के बाद ही ऑर्डर कन्फर्म होगा।"
                            StorefrontLanguage.EN -> "Merchant verification required: uploading a UPI screenshot never auto-approves payment. BAJRANG VEGETABLE confirms against merchant records."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = StatusWarning
                    )
                }
            }

            if (qrBitmap != null) {
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Image(
                        bitmap = qrBitmap.asImageBitmap(),
                        contentDescription = "Official BAJRANG VEGETABLE Static UPI QR",
                        modifier = Modifier
                            .size(210.dp)
                            .clip(RoundedCornerShape(12.dp))
                    )
                }
            }

            Text(
                text = "Payee: ${paymentConfig?.merchantDisplayName?.ifBlank { OfficialMerchantQrSeed.VERIFIED_MERCHANT_NAME }} • UPI ID: ${paymentConfig?.merchantVpa?.ifBlank { OfficialMerchantQrSeed.VERIFIED_MERCHANT_VPA }}",
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold
            )

            OutlinedTextField(
                value = payerNameInput,
                onValueChange = onPayerChange,
                label = { Text("Your UPI / Bank Account Name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = utrInput,
                onValueChange = onUtrChange,
                label = { Text("12-Digit UTR / UPI Ref No.") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = amountInput,
                onValueChange = onAmountChange,
                label = { Text("Amount Paid (₹)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedButton(
                onClick = onPickScreenshot,
                modifier = Modifier.fillMaxWidth().testTag("storefront_pick_upi_screenshot_button")
            ) {
                Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(if (pickedFilename.isNotBlank()) "Selected: $pickedFilename" else "Select UPI Payment Screenshot (Photo Picker)")
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    enabled = !isMutating && pickedBytes != null,
                    onClick = onSubmitEvidence,
                    modifier = Modifier.weight(1f).testTag("storefront_upload_evidence_button")
                ) {
                    Text("Submit Proof")
                }
                OutlinedButton(
                    onClick = onViewOrders,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Track Order")
                }
            }
        }
    }
}

@Composable
private fun CustomerOrdersAndTrackingScreen(
    state: CustomerStorefrontState,
    lang: StorefrontLanguage,
    selectedOrderId: String?,
    selectedOrderDetails: SelectedOrderDetailStreams,
    isMutating: Boolean,
    onSelectOrder: (String?) -> Unit,
    onRespondConsent: (OrderRecord, OrderSubstitutionRecord?, OrderAdjustmentRecord?, Boolean) -> Unit,
    onSubmitUpiEvidence: (OrderRecord, PaymentIntent, String, String, Long, String, ByteArray, () -> Unit) -> Unit,
    onRequestReorder: (OrderRecord) -> Unit,
    onSubmitOrderSupportTicket: (OrderRecord?, OrderSupportCategory, String, String, String, () -> Unit) -> Unit,
    onReplyToSupportTicket: (SupportHandoffRecord, String, () -> Unit) -> Unit
) {
    var supportOrderTarget by remember { mutableStateOf<OrderRecord?>(null) }
    var showSupportDialog by remember { mutableStateOf(false) }

    val selectedOrder = selectedOrderId?.let { id -> state.myOrders.firstOrNull { it.id == id } }
    if (selectedOrder != null) {
        val intent = state.myPaymentIntents.firstOrNull {
            it.id == selectedOrder.paymentIntentId || it.orderId == selectedOrder.id
        }
        val context = LocalContext.current
        var payer by remember(selectedOrder.id) { mutableStateOf(selectedOrder.customerName) }
        var utr by remember(selectedOrder.id) { mutableStateOf("") }
        var amt by remember(selectedOrder.id) { mutableStateOf(CurrencyMath.formatPaisePlain(selectedOrder.grandTotalPaise)) }
        var fname by remember(selectedOrder.id) { mutableStateOf("") }
        var bytes by remember(selectedOrder.id) { mutableStateOf<ByteArray?>(null) }

        val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            if (uri != null) {
                runCatching { context.contentResolver.openInputStream(uri)?.use { it.readBytes() } }.getOrNull()?.let { b ->
                    bytes = b
                    fname = "upi_retry_${System.currentTimeMillis()}.jpg"
                }
            }
        }

        val localizedNotifications = remember(selectedOrderDetails.notifications, lang) {
            val matching = selectedOrderDetails.notifications.filter { it.language == lang.code }
            if (matching.isNotEmpty()) matching else selectedOrderDetails.notifications.distinctBy { "${it.eventType}_${it.title}" }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                OutlinedButton(onClick = { onSelectOrder(null) }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("All My Orders")
                }
            }
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column {
                                Text(selectedOrder.orderNumber, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text("Order: ${selectedOrder.orderStatusEnum.label} • Payment: ${selectedOrder.paymentStatusEnum.label}", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodySmall)
                            }
                            Text(CurrencyMath.formatPaiseToInr(selectedOrder.grandTotalPaise), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }

                        OrderVisualProgressBar(order = selectedOrder, lang = lang)

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                enabled = !isMutating,
                                onClick = { onRequestReorder(selectedOrder) },
                                modifier = Modifier.weight(1f).testTag("reorder_order_${selectedOrder.orderNumber}")
                            ) {
                                Icon(Icons.Default.Replay, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (lang == StorefrontLanguage.GU) "ફરી ઓર્ડર" else "Reorder")
                            }
                            OutlinedButton(
                                enabled = !isMutating,
                                onClick = {
                                    supportOrderTarget = selectedOrder
                                    showSupportDialog = true
                                },
                                modifier = Modifier.weight(1f).testTag("open_order_support_button")
                            ) {
                                Icon(Icons.Default.SupportAgent, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (lang == StorefrontLanguage.GU) "સહાય" else "Order Support")
                            }
                        }
                    }
                }
            }

            if (intent != null && selectedOrder.paymentStatusEnum != OrderPaymentStatus.VERIFIED) {
                item {
                    StaticUpiQrPaymentCard(
                        order = selectedOrder,
                        intent = intent,
                        paymentConfig = state.publicPaymentConfig,
                        lang = lang,
                        payerNameInput = payer,
                        onPayerChange = { payer = it },
                        utrInput = utr,
                        onUtrChange = { utr = it },
                        amountInput = amt,
                        onAmountChange = { amt = it },
                        pickedFilename = fname,
                        pickedBytes = bytes,
                        isMutating = isMutating,
                        onPickScreenshot = {
                            picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        onSubmitEvidence = {
                            val b = bytes ?: return@StaticUpiQrPaymentCard
                            onSubmitUpiEvidence(
                                selectedOrder,
                                intent,
                                payer,
                                utr,
                                CurrencyMath.parseRupeesToPaise(amt) ?: selectedOrder.grandTotalPaise,
                                fname.ifBlank { "upi.jpg" },
                                b
                            ) {
                                bytes = null
                                fname = ""
                            }
                        },
                        onViewOrders = {}
                    )
                }
            }

            // Pending Customer Consent Requests (Substitutions / Adjustments)
            val pendingSubs = selectedOrderDetails.substitutions.filter { it.approvalStatusEnum == CustomerApprovalStatus.PENDING }
            items(pendingSubs, key = { it.id }) { sub ->
                Card(colors = CardDefaults.cardColors(containerColor = StatusWarning.copy(alpha = 0.12f))) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Substitution Consent Needed", fontWeight = FontWeight.Bold, color = StatusWarning)
                        Text("Replace ${sub.originalProductName} with ${sub.substituteNameEn} (${sub.substituteQty} ${sub.substituteOptionName})")
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                enabled = !isMutating,
                                onClick = { onRespondConsent(selectedOrder, sub, null, true) },
                                modifier = Modifier.weight(1f)
                            ) { Text("Approve") }
                            OutlinedButton(
                                enabled = !isMutating,
                                onClick = { onRespondConsent(selectedOrder, sub, null, false) },
                                modifier = Modifier.weight(1f)
                            ) { Text("Decline") }
                        }
                    }
                }
            }

            val pendingAdjs = selectedOrderDetails.adjustments.filter { it.requiresCustomerApproval && it.approvalStatusEnum == CustomerApprovalStatus.PENDING }
            items(pendingAdjs, key = { it.id }) { adj ->
                Card(colors = CardDefaults.cardColors(containerColor = StatusWarning.copy(alpha = 0.12f))) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Weight / Quantity Adjustment Consent", fontWeight = FontWeight.Bold, color = StatusWarning)
                        Text("${adj.productName}: ${adj.requestedQty} -> ${adj.pickedQty} (${adj.reason})")
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                enabled = !isMutating,
                                onClick = { onRespondConsent(selectedOrder, null, adj, true) },
                                modifier = Modifier.weight(1f)
                            ) { Text("Approve") }
                            OutlinedButton(
                                enabled = !isMutating,
                                onClick = { onRespondConsent(selectedOrder, null, adj, false) },
                                modifier = Modifier.weight(1f)
                            ) { Text("Decline") }
                        }
                    }
                }
            }

            // In-App Customer Notifications Inbox (Localized GU/HI/EN)
            if (localizedNotifications.isNotEmpty()) {
                item {
                    Text(
                        text = when (lang) {
                            StorefrontLanguage.GU -> "ઓર્ડર અપડેટ્સ (In-App Inbox)"
                            StorefrontLanguage.HI -> "ऑर्डर अपडेट्स (In-App Inbox)"
                            StorefrontLanguage.EN -> "Order Notifications (In-App Log)"
                        },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
                items(localizedNotifications, key = { it.id }) { notif ->
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(notif.title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                            Text(notif.messageText, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }

            if (selectedOrderDetails.items.isNotEmpty()) {
                item { Text("Order Items (${selectedOrderDetails.items.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold) }
                items(selectedOrderDetails.items, key = { it.id }) { item ->
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(if (lang == StorefrontLanguage.GU) item.nameGu.ifBlank { item.nameEn } else item.nameEn, fontWeight = FontWeight.Medium)
                                Text("${item.optionName} × ${item.quantityRequested}", style = MaterialTheme.typography.bodySmall)
                            }
                            Text(CurrencyMath.formatPaiseToInr(item.adjustedLineTotalPaise), fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            if (selectedOrderDetails.events.isNotEmpty()) {
                item { Text("Live Status Timeline", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold) }
                items(selectedOrderDetails.events, key = { it.id }) { ev ->
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text(ev.action.replace("_", " "), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                            Text(ev.detail, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }

        if (showSupportDialog) {
            OrderSupportDialog(
                order = supportOrderTarget,
                existingTickets = state.mySupportHandoffs.filter {
                    supportOrderTarget == null || it.orderId == supportOrderTarget?.id || it.orderId.isBlank()
                },
                lang = lang,
                isMutating = isMutating,
                onCreateTicket = { cat, msg ->
                    onSubmitOrderSupportTicket(
                        supportOrderTarget,
                        cat,
                        msg,
                        supportOrderTarget?.customerName.orEmpty(),
                        supportOrderTarget?.customerMobile.orEmpty()
                    ) {
                        showSupportDialog = false
                    }
                },
                onReplyTicket = { ticket, msg ->
                    onReplyToSupportTicket(ticket, msg) {}
                },
                onDismiss = { showSupportDialog = false }
            )
        }
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = when (lang) {
                        StorefrontLanguage.GU -> "મારા ઓર્ડર્સ (${state.myOrders.size})"
                        StorefrontLanguage.HI -> "मेरे ऑर्डर (${state.myOrders.size})"
                        StorefrontLanguage.EN -> "My Orders (${state.myOrders.size})"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                OutlinedButton(
                    onClick = {
                        supportOrderTarget = null
                        showSupportDialog = true
                    },
                    modifier = Modifier.testTag("general_support_button")
                ) {
                    Icon(Icons.Default.SupportAgent, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Support")
                }
            }
        }
        if (state.myOrders.isEmpty()) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Text(
                        text = "No orders placed under your account yet.",
                        modifier = Modifier.padding(18.dp),
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        } else {
            items(state.myOrders, key = { it.id }) { ord ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectOrder(ord.id) }
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(ord.orderNumber, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(CurrencyMath.formatPaiseToInr(ord.grandTotalPaise), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        }
                        Text("Order: ${ord.orderStatusEnum.label} • Payment: ${ord.paymentStatusEnum.label}", style = MaterialTheme.typography.bodySmall)
                        Text("${ord.fulfilmentTypeEnum.label} • ${ord.slotDateIso} ${ord.slotWindowLabel}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { onSelectOrder(ord.id) }, modifier = Modifier.weight(1f)) {
                                Text("Track")
                            }
                            OutlinedButton(
                                enabled = !isMutating,
                                onClick = { onRequestReorder(ord) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.Replay, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Reorder")
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSupportDialog) {
        OrderSupportDialog(
            order = supportOrderTarget,
            existingTickets = state.mySupportHandoffs,
            lang = lang,
            isMutating = isMutating,
            onCreateTicket = { cat, msg ->
                onSubmitOrderSupportTicket(supportOrderTarget, cat, msg, "", "") {
                    showSupportDialog = false
                }
            },
            onReplyTicket = { ticket, msg ->
                onReplyToSupportTicket(ticket, msg) {}
            },
            onDismiss = { showSupportDialog = false }
        )
    }
}

@Composable
private fun SummaryLine(label: String, value: String, bold: Boolean = false) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal)
        Text(value, fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium)
    }
}

@Composable
private fun BajrangStoreIdentityFooter(state: CustomerStorefrontState, lang: StorefrontLanguage) {
    val store = state.storeInfo
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)),
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "${store?.invocationEn ?: "|| Shree Ganeshay Namah ||"}  •  ${store?.sacredSymbol ?: "|| 卐 ||"}  •  ${store?.invocationGu ?: "।। શ્રી ગણેશાય નમઃ ।।"}",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_woven_basket_emblem_1798627578640),
                    contentDescription = "BAJRANG VEGETABLE woven basket emblem",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(44.dp).clip(RoundedCornerShape(8.dp))
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "${store?.businessName ?: "BAJRANG VEGETABLE"} • ${store?.gujaratiBusinessName ?: "બજરંગ વેજીટેબલ"}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Default.LocationOn, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                        Text(
                            text = if (lang == StorefrontLanguage.GU) {
                                store?.gujaratiAddress ?: "૨૨-૨૩, સ્વામિનારાયણ પાર્ક, નારાયણ ચોક, કર્ણાવતી મેગામોલની સામે, વસ્ત્રાલ, અમદાવાદ."
                            } else {
                                store?.englishAddress ?: "22-23, Swaminarayan Park, Narayan Chowk, Opp. Karnawati Meghamall, Vastral, Ahmedabad."
                            },
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Default.Phone, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                        Text(
                            text = "Mobile: ${store?.mobile ?: "9408802999"} • WhatsApp: ${store?.whatsapp ?: "9408805666"} • IG: ${store?.instagram ?: "@bajrangvegetable"}",
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
                Image(
                    painter = painterResource(id = R.drawable.img_woven_basket_emblem_1798627578640),
                    contentDescription = "BAJRANG VEGETABLE woven basket emblem",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(44.dp).clip(RoundedCornerShape(8.dp))
                )
            }
        }
    }
}
