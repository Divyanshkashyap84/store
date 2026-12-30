package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.ai.BajrangAiCommerceEngine
import com.example.data.firebase.BajrangCustomerCommerceRepository
import com.example.data.firebase.BajrangOrderRepository
import com.example.data.firebase.BajrangPaymentRepository
import com.example.data.firebase.BajrangPhase1Repository
import com.example.data.firebase.BajrangPhase2CatalogueRepository
import com.example.data.firebase.BulkOperationReport
import com.example.data.firebase.SelectedOrderDetailStreams
import com.example.data.firebase.configureAppCheck
import com.example.data.model.AdminIntelligenceState
import com.example.data.model.AiAndStorefrontSettings
import com.example.data.model.AiChatMessageItem
import com.example.data.model.AppExperienceMode
import com.example.data.model.BootstrapResolution
import com.example.data.model.BulkPriceMode
import com.example.data.model.BulkPricePreviewRow
import com.example.data.model.CatalogFilterState
import com.example.data.model.CatalogProduct
import com.example.data.model.CategoryVisibility
import com.example.data.model.CsvImportMode
import com.example.data.model.CsvImportPreviewRow
import com.example.data.model.DashboardCatalogMetrics
import com.example.data.model.DeliveryZone
import com.example.data.model.FulfilmentSlot
import com.example.data.model.MerchantPaymentSettings
import com.example.data.model.MerchantQrVersion
import com.example.data.model.MerchantVerificationSource
import com.example.data.model.MovementType
import com.example.data.model.NotificationLang
import com.example.data.model.OrderAdjustmentRecord
import com.example.data.model.OrderDashboardMetrics
import com.example.data.model.OrderItemRecord
import com.example.data.model.OrderQueueFilter
import com.example.data.model.OrderQueueTab
import com.example.data.model.OrderRecord
import com.example.data.model.OrderSettings
import com.example.data.model.OrderStatus
import com.example.data.model.OrderSubstitutionRecord
import com.example.data.model.OrderWorkspaceState
import com.example.data.model.PaymentDashboardMetrics
import com.example.data.model.PaymentExtraction
import com.example.data.model.PaymentIntent
import com.example.data.model.PaymentLifecycleState
import com.example.data.model.PaymentQueueFilter
import com.example.data.model.PaymentQueueItem
import com.example.data.model.PaymentSubmission
import com.example.data.model.PaymentWorkspaceState
import com.example.data.model.Phase1Workspace
import com.example.data.model.Phase2CatalogState
import com.example.data.model.PickingItemStatus
import com.example.data.model.ProductCategory
import com.example.data.model.ProductMediaAsset
import com.example.data.model.PublicationStatus
import com.example.data.model.RecipeRecord
import com.example.data.model.RefundRequestRecord
import com.example.data.model.RefundStatus
import com.example.data.model.SaleOption
import com.example.data.model.StatementReconciliationRow
import com.example.data.model.StorefrontLanguage
import com.example.data.model.SupportHandoffRecord
import com.example.data.model.UiState
import com.example.data.model.ValidatedCartSummary
import com.example.data.model.ValidationIssue
import com.example.data.model.WebsiteVisibility
import com.example.ui.components.BusinessLogoBadge
import com.example.ui.components.DashboardLoadingSkeleton
import com.example.ui.components.ErrorRecoveryScreen
import com.example.ui.components.OfflineStatusBanner
import com.example.ui.navigation.AdminDestination
import com.example.ui.navigation.NavSection
import com.example.ui.screens.AccessBlockedScreen
import com.example.ui.screens.ActivityLogsScreen
import com.example.ui.screens.AdminAiAssistantScreen
import com.example.ui.screens.AdminRecipeManagementScreen
import com.example.ui.screens.AdminReportsScreen
import com.example.ui.screens.AdminWebsiteManagementScreen
import com.example.ui.screens.AllProductsScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.BulkPriceUpdateScreen
import com.example.ui.screens.BusinessSettingsScreen
import com.example.ui.screens.CatalogBrowserPreset
import com.example.ui.screens.CatalogueValidationScreen
import com.example.ui.screens.CategoryManagerScreen
import com.example.ui.screens.CheckoutAndTrackingTestConsoleScreen
import com.example.ui.screens.ComingSoonModuleScreen
import com.example.ui.screens.CustomerStorefrontShell
import com.example.ui.screens.CustomersCrmScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.FulfilmentAndSlotsSettingsScreen
import com.example.ui.screens.ImageLibraryScreen
import com.example.ui.screens.InventoryScreenMode
import com.example.ui.screens.MerchantQrControlScreen
import com.example.ui.screens.OperatorLockScreen
import com.example.ui.screens.OrderDashboardScreen
import com.example.ui.screens.OrderDetailAndPickingScreen
import com.example.ui.screens.OrderQueuesScreen
import com.example.ui.screens.OrderReportsScreen
import com.example.ui.screens.OwnerSelfSetupScreen
import com.example.ui.screens.PaymentAuditHistoryScreen
import com.example.ui.screens.PaymentOverviewScreen
import com.example.ui.screens.PaymentQueuePreset
import com.example.ui.screens.PaymentSubmissionsQueueScreen
import com.example.ui.screens.PaymentVerificationSettingsScreen
import com.example.ui.screens.PendingInviteClaimScreen
import com.example.ui.screens.PriceHistoryScreen
import com.example.ui.screens.PriceOverviewScreen
import com.example.ui.screens.ProductDashboardScreen
import com.example.ui.screens.ProductEditorWizardScreen
import com.example.ui.screens.ProductExportScreen
import com.example.ui.screens.ProductImportScreen
import com.example.ui.screens.RefundManagementScreen
import com.example.ui.screens.SecurityCenterScreen
import com.example.ui.screens.StaffManagementScreen
import com.example.ui.screens.StockAdjustmentDeskScreen
import com.example.ui.screens.StockMovementHistoryScreen
import com.example.ui.screens.StockOverviewScreen
import com.example.ui.screens.TransactionReconciliationScreen
import com.example.ui.theme.BajrangAdminTheme
import com.example.ui.viewmodel.AdminIntelligenceViewModel
import com.example.ui.viewmodel.CheckoutConsoleState
import com.example.ui.viewmodel.CustomerStorefrontViewModel
import com.example.ui.viewmodel.Phase1AdminViewModel
import com.example.ui.viewmodel.Phase2CatalogueViewModel
import com.example.ui.viewmodel.Phase3OrderViewModel
import com.example.ui.viewmodel.Phase4PaymentViewModel
import com.example.util.AppSessionManager
import com.example.util.DecodedQrResult
import com.example.util.NetworkMonitor
import com.example.util.SessionRoleMode
import kotlinx.coroutines.launch

data class Phase2ScaffoldBindings(
    val catalogState: Phase2CatalogState = Phase2CatalogState(isLoading = false),
    val metrics: DashboardCatalogMetrics = DashboardCatalogMetrics(),
    val filterState: CatalogFilterState = CatalogFilterState(),
    val filteredProducts: List<CatalogProduct> = emptyList(),
    val selectedIds: Set<String> = emptySet(),
    val editingProduct: CatalogProduct? = null,
    val validationIssues: List<ValidationIssue> = emptyList(),
    val isPhase2Mutating: Boolean = false,
    val conflictMessage: String? = null,
    val lastBulkReport: BulkOperationReport? = null,
    val onClearConflict: () -> Unit = {},
    val onUpdateFilter: ((CatalogFilterState) -> CatalogFilterState) -> Unit = {},
    val onResetFilters: () -> Unit = {},
    val onToggleSelect: (String) -> Unit = {},
    val onSelectList: (List<String>) -> Unit = {},
    val onClearSelection: () -> Unit = {},
    val onOpenEditor: (CatalogProduct?) -> Unit = {},
    val onDuplicateProduct: (CatalogProduct) -> Unit = {},
    val onSeed109: () -> Unit = {},
    val onSaveProduct: (CatalogProduct, String, () -> Unit) -> Unit = { _, _, _ -> },
    val onSaveCategory: (ProductCategory, (String) -> Unit) -> Unit = { _, _ -> },
    val onReorderCategories: (List<ProductCategory>) -> Unit = {},
    val onDeleteCategorySafely: (ProductCategory, ProductCategory?, () -> Unit) -> Unit = { _, _, _ -> },
    val onAdjustStock: (String, MovementType, Double, String, () -> Unit) -> Unit = { _, _, _, _, _ -> },
    val computeBulkPricePreview: (List<CatalogProduct>, BulkPriceMode, String) -> List<BulkPricePreviewRow> = { _, _, _ -> emptyList() },
    val onExecuteBulkPrice: (List<CatalogProduct>, BulkPriceMode, String, String, () -> Unit) -> Unit = { _, _, _, _, _ -> },
    val onExecuteBulkCatalogAction: (List<CatalogProduct>, PublicationStatus?, WebsiteVisibility?, String?, Boolean?) -> Unit = { _, _, _, _, _ -> },
    val onUploadMedia: (String, String, String, Int, String, Boolean, (ProductMediaAsset) -> Unit) -> Unit = { _, _, _, _, _, _, _ -> },
    val onDeleteMediaSafely: (ProductMediaAsset) -> Unit = {},
    val onExecuteCsvImport: (List<CsvImportPreviewRow>, CsvImportMode, () -> Unit) -> Unit = { _, _, _ -> }
)

data class Phase4ScaffoldBindings(
    val paymentState: PaymentWorkspaceState = PaymentWorkspaceState(isLoading = false),
    val metrics: PaymentDashboardMetrics = PaymentDashboardMetrics(),
    val filter: PaymentQueueFilter = PaymentQueueFilter(),
    val filteredQueue: List<PaymentQueueItem> = emptyList(),
    val selectedSubmissionId: String? = null,
    val statementRows: List<StatementReconciliationRow> = emptyList(),
    val onUpdateFilter: ((PaymentQueueFilter) -> PaymentQueueFilter) -> Unit = {},
    val onSelectSubmission: (PaymentSubmission?) -> Unit = {},
    val onLogFullscreenEvidence: (PaymentSubmission) -> Unit = {},
    val onMarkNotificationRead: (String) -> Unit = {},
    val onEnsureOfficialQr: () -> Unit = {},
    val onUploadReplacementQr: (String, ByteArray, DecodedQrResult, Boolean, () -> Unit) -> Unit = { _, _, _, _, _ -> },
    val onToggleQrActivation: (MerchantQrVersion, Boolean) -> Unit = { _, _ -> },
    val onSavePaymentSettings: (MerchantPaymentSettings) -> Unit = {},
    val onRunScreening: (PaymentSubmission) -> Unit = {},
    val onSaveHumanCorrection: (PaymentExtraction, Long, String, String) -> Unit = { _, _, _, _ -> },
    val onConfirmMerchantPayment: (
        PaymentSubmission,
        PaymentIntent,
        Boolean,
        Boolean,
        Long,
        String,
        String,
        String,
        MerchantVerificationSource,
        String,
        () -> Unit
    ) -> Unit = { _, _, _, _, _, _, _, _, _, _, _ -> },
    val onTransitionDecision: (PaymentSubmission, PaymentIntent?, PaymentLifecycleState, String, () -> Unit) -> Unit = { _, _, _, _, _ -> },
    val onImportStatementCsv: (String, ByteArray) -> Unit = { _, _ -> }
)

data class Phase3ScaffoldBindings(
    val orderState: OrderWorkspaceState = OrderWorkspaceState(isLoading = false),
    val metrics: OrderDashboardMetrics = OrderDashboardMetrics(),
    val filter: OrderQueueFilter = OrderQueueFilter(),
    val filteredOrders: List<OrderRecord> = emptyList(),
    val selectedOrderId: String? = null,
    val selectedDetails: SelectedOrderDetailStreams = SelectedOrderDetailStreams(),
    val checkoutState: CheckoutConsoleState = CheckoutConsoleState(),
    val validatedCart: ValidatedCartSummary = ValidatedCartSummary(),
    val onSelectOrder: (String?) -> Unit = {},
    val onUpdateFilter: ((OrderQueueFilter) -> OrderQueueFilter) -> Unit = {},
    val onResetFilter: () -> Unit = {},
    val onExpireStaleReservations: () -> Unit = {},
    val onAdvanceStatus: (OrderRecord, OrderStatus, String, String, String) -> Unit = { _, _, _, _, _ -> },
    val onUpdateItemPicking: (OrderRecord, OrderItemRecord, PickingItemStatus, Double, String) -> Unit = { _, _, _, _, _ -> },
    val onRecordAdjustment: (OrderRecord, OrderItemRecord, Double, String, () -> Unit) -> Unit = { _, _, _, _, _ -> },
    val onProposeSubstitution: (OrderRecord, OrderItemRecord, CatalogProduct, SaleOption, Double, String, () -> Unit) -> Unit = { _, _, _, _, _, _, _ -> },
    val onRespondSubstitution: (OrderRecord, OrderSubstitutionRecord, Boolean) -> Unit = { _, _, _ -> },
    val onRespondAdjustment: (OrderRecord, OrderAdjustmentRecord, Boolean) -> Unit = { _, _, _ -> },
    val onCancelOrder: (OrderRecord, String, Boolean, () -> Unit) -> Unit = { _, _, _, _ -> },
    val onSaveOrderSettings: (OrderSettings) -> Unit = {},
    val onSaveZone: (DeliveryZone, () -> Unit) -> Unit = { _, _ -> },
    val onDeleteZone: (String) -> Unit = {},
    val onSaveSlot: (FulfilmentSlot, () -> Unit) -> Unit = { _, _ -> },
    val onDeleteSlot: (String) -> Unit = {},
    val onUpdateRefund: (RefundRequestRecord, RefundStatus, String, String, () -> Unit) -> Unit = { _, _, _, _, _ -> },
    val onLogNotificationCopy: (OrderRecord, NotificationLang, String, String) -> Unit = { _, _, _, _ -> },
    val onUpdateCheckout: ((CheckoutConsoleState) -> CheckoutConsoleState) -> Unit = {},
    val onAddCartLine: (CatalogProduct, SaleOption) -> Unit = { _, _ -> },
    val onSetCartLineQty: (String, String, Double) -> Unit = { _, _, _ -> },
    val onClearCart: () -> Unit = {},
    val onPlaceOrder: (MerchantQrVersion?, MerchantPaymentSettings) -> Unit = { _, _ -> },
    val onSubmitEvidence: (OrderRecord, PaymentIntent, String, String, Long, String, ByteArray, () -> Unit) -> Unit = { _, _, _, _, _, _, _, _ -> }
)

data class Phase5ScaffoldBindings(
    val intelligenceState: AdminIntelligenceState = AdminIntelligenceState(isLoading = false),
    val playgroundMessages: List<AiChatMessageItem> = emptyList(),
    val isPlaygroundRunning: Boolean = false,
    val onSeedStarterRecipes: () -> Unit = {},
    val onSaveRecipe: (RecipeRecord, () -> Unit) -> Unit = { _, _ -> },
    val onDeleteRecipe: (RecipeRecord) -> Unit = {},
    val onToggleVerifyPublish: (RecipeRecord, Boolean, Boolean) -> Unit = { _, _, _ -> },
    val onSaveAiSettings: (AiAndStorefrontSettings) -> Unit = {},
    val onResolveHandoff: (SupportHandoffRecord) -> Unit = {},
    val onRespondHandoff: (SupportHandoffRecord, String, String) -> Unit = { _, _, _ -> },
    val onImportRecipesJson: (String, () -> Unit) -> Unit = { _, _ -> },
    val exportRecipesJson: (List<RecipeRecord>) -> String = { "[]" },
    val onRunPlaygroundPrompt: (String, StorefrontLanguage) -> Unit = { _, _ -> },
    val onClearPlayground: () -> Unit = {}
)

class MainActivity : ComponentActivity() {
    private var fatalCrashMessage by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Log unhandled exceptions cleanly before handing off to system handler
        val previousHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            android.util.Log.e("MainActivity", "Uncaught exception on ${thread.name}", throwable)
            previousHandler?.uncaughtException(thread, throwable)
        }

        // Initialize App Check with launch intent before any UI, ViewModels, or Firebase calls
        configureAppCheck(this, intent)
        AppSessionManager.ensureInitialized(applicationContext)

        enableEdgeToEdge()
        setContent {
            BajrangAdminTheme {
                val crashMsg = fatalCrashMessage
                if (crashMsg != null) {
                    ErrorRecoveryScreen(
                        title = "Recovered From Unexpected Error",
                        message = crashMsg,
                        onRetry = { fatalCrashMessage = null }
                    )
                } else {
                    AppNavigation()
                }
            }
        }
    }
}

@Composable
fun AppNavigation() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val session by AppSessionManager.sessionState.collectAsStateWithLifecycle()
    var isAuthLoading by remember { mutableStateOf(false) }
    var authError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        AppSessionManager.ensureInitialized(context)
    }

    when (session.mode) {
        SessionRoleMode.UNAUTHENTICATED -> {
            AuthScreen(
                isLoading = isAuthLoading,
                errorMessage = authError,
                onAdminLogin = { username, password ->
                    if (!isAuthLoading) {
                        isAuthLoading = true
                        authError = null
                        scope.launch {
                            val result = BajrangPhase1Repository(context).authenticateOperator(username, password)
                            isAuthLoading = false
                            result.onSuccess { op ->
                                AppSessionManager.setAdminSession(
                                    context = context,
                                    userId = op.userId,
                                    username = op.username,
                                    displayName = op.fullName,
                                    email = op.email,
                                    businessId = op.businessId
                                )
                            }.onFailure { err ->
                                authError = err.localizedMessage ?: "Invalid username or password."
                            }
                        }
                    }
                },
                onEnterCustomerStorefront = {
                    authError = null
                    AppSessionManager.enterCustomerStorefront(context)
                },
                onClearError = { authError = null }
            )
        }

        SessionRoleMode.CUSTOMER -> {
            key(session.userId) {
                CustomerDirectStorefrontShell(
                    customerUid = session.userId,
                    onExitStorefront = { AppSessionManager.signOut(context) }
                )
            }
        }

        SessionRoleMode.ADMIN -> {
            key(session.userId) {
                AuthenticatedPhase1Shell(
                    currentUserId = session.userId,
                    userEmail = session.email,
                    userDisplayName = session.displayName,
                    businessIdHint = session.businessId,
                    onSignOut = { AppSessionManager.signOut(context) }
                )
            }
        }
    }
}

@Composable
private fun CustomerDirectStorefrontShell(
    customerUid: String,
    onExitStorefront: () -> Unit
) {
    val context = LocalContext.current
    val customerVm: CustomerStorefrontViewModel = viewModel(
        key = "p5_direct_cust_$customerUid",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) { "APPLICATION_KEY missing" }
                CustomerStorefrontViewModel(
                    repository = BajrangCustomerCommerceRepository(app),
                    aiEngine = BajrangAiCommerceEngine(),
                    networkMonitor = NetworkMonitor(app)
                )
            }
        }
    )
    val isOnline by customerVm.isOnline.collectAsStateWithLifecycle()
    val storefrontState by customerVm.storefrontState.collectAsStateWithLifecycle()
    val storefrontProducts by customerVm.visibleCatalogProducts.collectAsStateWithLifecycle()
    val storefrontSuggestions by customerVm.searchSuggestions.collectAsStateWithLifecycle()
    val storefrontReorderPreview by customerVm.reorderPreview.collectAsStateWithLifecycle()
    val storefrontLang by customerVm.preferredLanguage.collectAsStateWithLifecycle()
    val storefrontTab by customerVm.activeTab.collectAsStateWithLifecycle()
    val storefrontFilter by customerVm.filterState.collectAsStateWithLifecycle()
    val selectedProdDetail by customerVm.selectedProductDetail.collectAsStateWithLifecycle()
    val storefrontValidatedCart by customerVm.validatedCart.collectAsStateWithLifecycle()
    val storefrontCheckoutForm by customerVm.checkoutForm.collectAsStateWithLifecycle()
    val storefrontSelectedOrderId by customerVm.selectedOrderId.collectAsStateWithLifecycle()
    val storefrontOrderDetails by customerVm.selectedOrderDetails.collectAsStateWithLifecycle()
    val consolidatedPlan by customerVm.consolidatedRecipePlan.collectAsStateWithLifecycle()
    val customRecipes by customerVm.customRecipes.collectAsStateWithLifecycle()
    val pantryQuantities by customerVm.pantryQuantities.collectAsStateWithLifecycle()
    val varietyOverrides by customerVm.varietyOverrides.collectAsStateWithLifecycle()
    val saleOptionOverrides by customerVm.saleOptionOverrides.collectAsStateWithLifecycle()
    val lastCartAddReport by customerVm.lastCartAddReport.collectAsStateWithLifecycle()
    val chatMessages by customerVm.chatMessages.collectAsStateWithLifecycle()
    val isAiThinking by customerVm.isAiThinking.collectAsStateWithLifecycle()
    val isCustomerMutating by customerVm.isMutating.collectAsStateWithLifecycle()
    val customerMessage by customerVm.actionMessage.collectAsStateWithLifecycle()

    LaunchedEffect(customerUid) {
        val boot = BajrangPhase1Repository(context).resolveCustomerBootstrap()
        val bizId = (boot as? BootstrapResolution.CustomerStorefront)?.storeInfo?.businessId
            ?: com.example.util.SecurityUtils.DEFAULT_BUSINESS_ID
        customerVm.bindStorefront(
            businessId = bizId,
            customerUid = customerUid,
            defaultName = "",
            defaultEmail = ""
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        OfflineStatusBanner(isOnline = isOnline)
        CustomerStorefrontShell(
            storefrontState = storefrontState,
            filteredProducts = storefrontProducts,
            preferredLanguage = storefrontLang,
            activeTab = storefrontTab,
            filterState = storefrontFilter,
            selectedProductDetail = selectedProdDetail,
            validatedCart = storefrontValidatedCart,
            checkoutForm = storefrontCheckoutForm,
            selectedOrderId = storefrontSelectedOrderId,
            selectedOrderDetails = storefrontOrderDetails,
            consolidatedRecipePlan = consolidatedPlan,
            customRecipes = customRecipes,
            pantryQuantities = pantryQuantities,
            varietyOverrides = varietyOverrides,
            saleOptionOverrides = saleOptionOverrides,
            lastCartAddReport = lastCartAddReport,
            chatMessages = chatMessages,
            isAiThinking = isAiThinking,
            isMutating = isCustomerMutating,
            actionMessage = customerMessage,
            isStaffOperator = false,
            onClearMessage = { customerVm.clearActionMessage() },
            onClearCartAddReport = { customerVm.clearCartAddReport() },
            onSelectLanguage = { customerVm.setLanguage(it) },
            onSelectTab = { customerVm.setActiveTab(it) },
            onUpdateFilter = { customerVm.updateFilter(it) },
            onResetFilters = { customerVm.resetFilters() },
            onOpenProductDetail = { customerVm.openProductDetail(it) },
            onAddProductToCart = { p, o, q, via -> customerVm.addProductToSharedCart(p, o, q, via) },
            onSetCartQuantity = { pId, oId, q -> customerVm.setSharedCartQuantity(pId, oId, q) },
            onClearCart = { customerVm.clearSharedCart() },
            onUpdateCheckoutForm = { customerVm.updateCheckoutForm(it) },
            onPlaceOrder = { customerVm.placeCustomerOrder() },
            onSubmitUpiEvidence = { ord, intent, payer, utr, amt, file, bytes, done ->
                customerVm.submitUpiPaymentEvidence(ord, intent, payer, utr, amt, file, bytes, done)
            },
            onSelectOrderForTracking = { customerVm.selectOrderForTracking(it) },
            onRespondConsent = { ord, sub, adj, ok -> customerVm.respondToOrderConsent(ord, sub, adj, ok) },
            onAddDishToPlanner = { r, s -> customerVm.addDishToPlanner(r, s) },
            onUpdateDishServings = { id, s -> customerVm.updateDishServings(id, s) },
            onRemoveDishFromPlanner = { customerVm.removeDishFromPlanner(it) },
            onClearRecipePlanner = { customerVm.clearRecipePlanner() },
            onSetPantryQuantity = { k, q -> customerVm.setPantryQuantity(k, q) },
            onSelectIngredientVariety = { k, pid -> customerVm.selectIngredientVariety(k, pid) },
            onSelectIngredientSaleOption = { k, oid -> customerVm.selectIngredientSaleOption(k, oid) },
            onToggleIngredientRowSelection = { k, sel -> customerVm.toggleIngredientRowSelection(k, sel) },
            onCreateCustomAiRecipe = { t, s, lines -> customerVm.createAndSelectCustomAiRecipe(t, s, lines) },
            onAddConsolidatedRecipeToCart = { customerVm.addConsolidatedRecipeToSharedCart() },
            onSaveRecipePlan = { customerVm.saveCurrentRecipePlan(it) },
            onSendAiMessage = { customerVm.sendAiMessage(it) },
            onConfirmAiMutation = { id, conf -> customerVm.confirmPendingAiMutation(id, conf) },
            onDismissAiMutation = { customerVm.dismissPendingAiConfirmation(it) },
            onSubmitSupportHandoff = { n, m, s, done -> customerVm.submitSupportHandoff(n, m, s, done) },
            onSwitchToAdmin = null,
            onSignOut = onExitStorefront,
            searchSuggestions = storefrontSuggestions,
            reorderPreview = storefrontReorderPreview,
            onAddShoppingListEntry = { note, prod -> customerVm.addShoppingListEntry(note, prod) },
            onToggleShoppingListEntry = { id -> customerVm.toggleShoppingListEntry(id) },
            onRemoveShoppingListEntry = { id -> customerVm.removeShoppingListEntry(id) },
            onAddShoppingListToCart = { customerVm.addAvailableShoppingListToCart() },
            onRequestReorder = { ord -> customerVm.requestReorderPreview(ord) },
            onDismissReorder = { customerVm.dismissReorderPreview() },
            onConfirmReorder = { lines -> customerVm.confirmReorderLines(lines) },
            onSubmitOrderSupportTicket = { ord, cat, sum, name, mob, done ->
                customerVm.submitOrderSupportTicket(ord, cat, sum, name, mob, done)
            },
            onReplyToSupportTicket = { ticket, msg, done ->
                customerVm.replyToSupportTicket(ticket, msg, done)
            },
            modifier = Modifier.weight(1f).fillMaxWidth()
        )
    }
}

@Composable
private fun AuthenticatedPhase1Shell(
    currentUserId: String,
    userEmail: String?,
    userDisplayName: String? = null,
    businessIdHint: String? = null,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current

    val viewModel: Phase1AdminViewModel = viewModel(
        key = "p1_$currentUserId",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) { "APPLICATION_KEY missing" }
                Phase1AdminViewModel(
                    repository = BajrangPhase1Repository(app),
                    networkMonitor = NetworkMonitor(app),
                    currentUserId = currentUserId,
                    currentUserEmail = userEmail,
                    businessIdHint = businessIdHint
                )
            }
        }
    )

    val phase2Vm: Phase2CatalogueViewModel = viewModel(
        key = "p2_$currentUserId",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) { "APPLICATION_KEY missing" }
                Phase2CatalogueViewModel(
                    repository = BajrangPhase2CatalogueRepository(app),
                    networkMonitor = NetworkMonitor(app)
                )
            }
        }
    )

    val phase4Vm: Phase4PaymentViewModel = viewModel(
        key = "p4_$currentUserId",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) { "APPLICATION_KEY missing" }
                Phase4PaymentViewModel(
                    repository = BajrangPaymentRepository(app),
                    networkMonitor = NetworkMonitor(app)
                )
            }
        }
    )

    val phase3Vm: Phase3OrderViewModel = viewModel(
        key = "p3_$currentUserId",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) { "APPLICATION_KEY missing" }
                Phase3OrderViewModel(
                    orderRepository = BajrangOrderRepository(app),
                    paymentRepository = BajrangPaymentRepository(app),
                    networkMonitor = NetworkMonitor(app)
                )
            }
        }
    )

    val customerVm: CustomerStorefrontViewModel = viewModel(
        key = "p5_cust_$currentUserId",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) { "APPLICATION_KEY missing" }
                CustomerStorefrontViewModel(
                    repository = BajrangCustomerCommerceRepository(app),
                    aiEngine = BajrangAiCommerceEngine(),
                    networkMonitor = NetworkMonitor(app)
                )
            }
        }
    )

    val adminIntelVm: AdminIntelligenceViewModel = viewModel(
        key = "p5_admin_$currentUserId",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) { "APPLICATION_KEY missing" }
                AdminIntelligenceViewModel(
                    repository = BajrangCustomerCommerceRepository(app),
                    aiEngine = BajrangAiCommerceEngine(),
                    networkMonitor = NetworkMonitor(app)
                )
            }
        }
    )

    val bootstrapState by viewModel.bootstrapState.collectAsStateWithLifecycle()
    val workspaceState by viewModel.workspaceState.collectAsStateWithLifecycle()
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val isMutating by viewModel.isMutating.collectAsStateWithLifecycle()
    val isSessionLocked by viewModel.isSessionLocked.collectAsStateWithLifecycle()
    val lockError by viewModel.lockError.collectAsStateWithLifecycle()
    val actionMessage by viewModel.actionMessage.collectAsStateWithLifecycle()

    val catalogState by phase2Vm.catalogState.collectAsStateWithLifecycle()
    val catalogMetrics by phase2Vm.metrics.collectAsStateWithLifecycle()
    val filterState by phase2Vm.filterState.collectAsStateWithLifecycle()
    val filteredProducts by phase2Vm.filteredProducts.collectAsStateWithLifecycle()
    val selectedIds by phase2Vm.selectedProductIds.collectAsStateWithLifecycle()
    val editingProduct by phase2Vm.editingProduct.collectAsStateWithLifecycle()
    val validationIssues by phase2Vm.validationIssues.collectAsStateWithLifecycle()
    val isPhase2Mutating by phase2Vm.isMutating.collectAsStateWithLifecycle()
    val phase2Message by phase2Vm.actionMessage.collectAsStateWithLifecycle()
    val conflictMessage by phase2Vm.versionConflictMessage.collectAsStateWithLifecycle()
    val lastBulkReport by phase2Vm.lastBulkReport.collectAsStateWithLifecycle()

    val paymentState by phase4Vm.paymentState.collectAsStateWithLifecycle()
    val paymentMetrics by phase4Vm.dashboardMetrics.collectAsStateWithLifecycle()
    val paymentFilter by phase4Vm.filter.collectAsStateWithLifecycle()
    val filteredPaymentQueue by phase4Vm.filteredQueue.collectAsStateWithLifecycle()
    val selectedSubmissionId by phase4Vm.selectedSubmissionId.collectAsStateWithLifecycle()
    val isPaymentMutating by phase4Vm.isMutating.collectAsStateWithLifecycle()
    val paymentMessage by phase4Vm.actionMessage.collectAsStateWithLifecycle()
    val statementRows by phase4Vm.statementRows.collectAsStateWithLifecycle()

    val orderState by phase3Vm.orderState.collectAsStateWithLifecycle()
    val orderMetrics by phase3Vm.metrics.collectAsStateWithLifecycle()
    val orderFilter by phase3Vm.filter.collectAsStateWithLifecycle()
    val filteredOrders by phase3Vm.filteredOrders.collectAsStateWithLifecycle()
    val selectedOrderId by phase3Vm.selectedOrderId.collectAsStateWithLifecycle()
    val selectedOrderDetails by phase3Vm.selectedDetails.collectAsStateWithLifecycle()
    val checkoutState by phase3Vm.checkoutState.collectAsStateWithLifecycle()
    val validatedCart by phase3Vm.validatedCart.collectAsStateWithLifecycle()
    val isOrderMutating by phase3Vm.isMutating.collectAsStateWithLifecycle()
    val orderMessage by phase3Vm.actionMessage.collectAsStateWithLifecycle()

    val storefrontState by customerVm.storefrontState.collectAsStateWithLifecycle()
    val storefrontProducts by customerVm.visibleCatalogProducts.collectAsStateWithLifecycle()
    val storefrontSuggestions by customerVm.searchSuggestions.collectAsStateWithLifecycle()
    val storefrontReorderPreview by customerVm.reorderPreview.collectAsStateWithLifecycle()
    val storefrontLang by customerVm.preferredLanguage.collectAsStateWithLifecycle()
    val storefrontTab by customerVm.activeTab.collectAsStateWithLifecycle()
    val storefrontFilter by customerVm.filterState.collectAsStateWithLifecycle()
    val selectedProdDetail by customerVm.selectedProductDetail.collectAsStateWithLifecycle()
    val storefrontValidatedCart by customerVm.validatedCart.collectAsStateWithLifecycle()
    val storefrontCheckoutForm by customerVm.checkoutForm.collectAsStateWithLifecycle()
    val storefrontSelectedOrderId by customerVm.selectedOrderId.collectAsStateWithLifecycle()
    val storefrontOrderDetails by customerVm.selectedOrderDetails.collectAsStateWithLifecycle()
    val consolidatedPlan by customerVm.consolidatedRecipePlan.collectAsStateWithLifecycle()
    val customRecipes by customerVm.customRecipes.collectAsStateWithLifecycle()
    val pantryQuantities by customerVm.pantryQuantities.collectAsStateWithLifecycle()
    val varietyOverrides by customerVm.varietyOverrides.collectAsStateWithLifecycle()
    val saleOptionOverrides by customerVm.saleOptionOverrides.collectAsStateWithLifecycle()
    val lastCartAddReport by customerVm.lastCartAddReport.collectAsStateWithLifecycle()
    val chatMessages by customerVm.chatMessages.collectAsStateWithLifecycle()
    val isAiThinking by customerVm.isAiThinking.collectAsStateWithLifecycle()
    val isCustomerMutating by customerVm.isMutating.collectAsStateWithLifecycle()
    val customerMessage by customerVm.actionMessage.collectAsStateWithLifecycle()

    val intelState by adminIntelVm.intelligenceState.collectAsStateWithLifecycle()
    val playgroundMessages by adminIntelVm.playgroundMessages.collectAsStateWithLifecycle()
    val isPlaygroundRunning by adminIntelVm.isPlaygroundRunning.collectAsStateWithLifecycle()
    val isIntelMutating by adminIntelVm.isMutating.collectAsStateWithLifecycle()
    val intelMessage by adminIntelVm.actionMessage.collectAsStateWithLifecycle()

    var experienceMode by remember { mutableStateOf(AppExperienceMode.ADMIN_CONSOLE) }

    Column(modifier = Modifier.fillMaxSize()) {
        OfflineStatusBanner(isOnline = isOnline)

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when (val boot = bootstrapState) {
                UiState.Loading -> DashboardLoadingSkeleton()

                is UiState.Error -> {
                    ErrorRecoveryScreen(
                        title = "Store Connection Error",
                        message = boot.message,
                        onRetry = { viewModel.refreshBootstrap() }
                    )
                }

                is UiState.Success -> {
                    when (val resolution = boot.data) {
                        BootstrapResolution.NeedsOnboardingOrInviteCheck -> {
                            OwnerSelfSetupScreen(
                                connectedEmail = userEmail,
                                isSubmitting = isMutating,
                                onInitializeStore = { ownerName, ownerMobile, username, password, settings ->
                                    viewModel.initializeOwnerStore(
                                        ownerFullName = ownerName,
                                        ownerMobile = ownerMobile,
                                        operatorUsername = username,
                                        operatorPassword = password,
                                        settings = settings
                                    )
                                },
                                onSignOut = onSignOut
                            )
                        }

                        is BootstrapResolution.PendingInvitesAvailable -> {
                            PendingInviteClaimScreen(
                                connectedEmail = userEmail,
                                invites = resolution.invites,
                                isSubmitting = isMutating,
                                onClaimInvite = { invite -> viewModel.claimInvite(invite) },
                                onSignOut = onSignOut
                            )
                        }

                        is BootstrapResolution.AccessBlocked -> {
                            AccessBlockedScreen(
                                reason = resolution.reason,
                                detail = resolution.detail,
                                connectedEmail = userEmail,
                                onRetry = { viewModel.refreshBootstrap() },
                                onSignOut = onSignOut
                            )
                        }

                        is BootstrapResolution.CustomerStorefront -> {
                            LaunchedEffect(resolution.storeInfo.businessId, currentUserId) {
                                customerVm.bindStorefront(
                                    businessId = resolution.storeInfo.businessId,
                                    customerUid = currentUserId,
                                    defaultName = userDisplayName.orEmpty(),
                                    defaultEmail = userEmail.orEmpty()
                                )
                            }
                            CustomerStorefrontShell(
                                storefrontState = storefrontState,
                                filteredProducts = storefrontProducts,
                                preferredLanguage = storefrontLang,
                                activeTab = storefrontTab,
                                filterState = storefrontFilter,
                                selectedProductDetail = selectedProdDetail,
                                validatedCart = storefrontValidatedCart,
                                checkoutForm = storefrontCheckoutForm,
                                selectedOrderId = storefrontSelectedOrderId,
                                selectedOrderDetails = storefrontOrderDetails,
                                consolidatedRecipePlan = consolidatedPlan,
                                customRecipes = customRecipes,
                                pantryQuantities = pantryQuantities,
                                varietyOverrides = varietyOverrides,
                                saleOptionOverrides = saleOptionOverrides,
                                lastCartAddReport = lastCartAddReport,
                                chatMessages = chatMessages,
                                isAiThinking = isAiThinking,
                                isMutating = isCustomerMutating,
                                actionMessage = customerMessage,
                                isStaffOperator = false,
                                onClearMessage = { customerVm.clearActionMessage() },
                                onClearCartAddReport = { customerVm.clearCartAddReport() },
                                onSelectLanguage = { customerVm.setLanguage(it) },
                                onSelectTab = { customerVm.setActiveTab(it) },
                                onUpdateFilter = { customerVm.updateFilter(it) },
                                onResetFilters = { customerVm.resetFilters() },
                                onOpenProductDetail = { customerVm.openProductDetail(it) },
                                onAddProductToCart = { p, o, q, via -> customerVm.addProductToSharedCart(p, o, q, via) },
                                onSetCartQuantity = { pId, oId, q -> customerVm.setSharedCartQuantity(pId, oId, q) },
                                onClearCart = { customerVm.clearSharedCart() },
                                onUpdateCheckoutForm = { customerVm.updateCheckoutForm(it) },
                                onPlaceOrder = { customerVm.placeCustomerOrder() },
                                onSubmitUpiEvidence = { ord, intent, payer, utr, amt, file, bytes, done ->
                                    customerVm.submitUpiPaymentEvidence(ord, intent, payer, utr, amt, file, bytes, done)
                                },
                                onSelectOrderForTracking = { customerVm.selectOrderForTracking(it) },
                                onRespondConsent = { ord, sub, adj, ok -> customerVm.respondToOrderConsent(ord, sub, adj, ok) },
                                onAddDishToPlanner = { r, s -> customerVm.addDishToPlanner(r, s) },
                                onUpdateDishServings = { id, s -> customerVm.updateDishServings(id, s) },
                                onRemoveDishFromPlanner = { customerVm.removeDishFromPlanner(it) },
                                onClearRecipePlanner = { customerVm.clearRecipePlanner() },
                                onSetPantryQuantity = { k, q -> customerVm.setPantryQuantity(k, q) },
                                onSelectIngredientVariety = { k, pid -> customerVm.selectIngredientVariety(k, pid) },
                                onSelectIngredientSaleOption = { k, oid -> customerVm.selectIngredientSaleOption(k, oid) },
                                onToggleIngredientRowSelection = { k, sel -> customerVm.toggleIngredientRowSelection(k, sel) },
                                onCreateCustomAiRecipe = { t, s, lines -> customerVm.createAndSelectCustomAiRecipe(t, s, lines) },
                                onAddConsolidatedRecipeToCart = { customerVm.addConsolidatedRecipeToSharedCart() },
                                onSaveRecipePlan = { customerVm.saveCurrentRecipePlan(it) },
                                onSendAiMessage = { customerVm.sendAiMessage(it) },
                                onConfirmAiMutation = { id, conf -> customerVm.confirmPendingAiMutation(id, conf) },
                                onDismissAiMutation = { customerVm.dismissPendingAiConfirmation(it) },
                                onSubmitSupportHandoff = { n, m, s, done -> customerVm.submitSupportHandoff(n, m, s, done) },
                                onSwitchToAdmin = null,
                                onSignOut = onSignOut,
                                searchSuggestions = storefrontSuggestions,
                                reorderPreview = storefrontReorderPreview,
                                onAddShoppingListEntry = { note, prod -> customerVm.addShoppingListEntry(note, prod) },
                                onToggleShoppingListEntry = { id -> customerVm.toggleShoppingListEntry(id) },
                                onRemoveShoppingListEntry = { id -> customerVm.removeShoppingListEntry(id) },
                                onAddShoppingListToCart = { customerVm.addAvailableShoppingListToCart() },
                                onRequestReorder = { ord -> customerVm.requestReorderPreview(ord) },
                                onDismissReorder = { customerVm.dismissReorderPreview() },
                                onConfirmReorder = { lines -> customerVm.confirmReorderLines(lines) },
                                onSubmitOrderSupportTicket = { ord, cat, sum, name, mob, done ->
                                    customerVm.submitOrderSupportTicket(ord, cat, sum, name, mob, done)
                                },
                                onReplyToSupportTicket = { ticket, msg, done ->
                                    customerVm.replyToSupportTicket(ticket, msg, done)
                                }
                            )
                        }

                        is BootstrapResolution.Ready -> {
                            LaunchedEffect(resolution.businessId) {
                                phase2Vm.bindBusiness(resolution.businessId)
                            }
                            if (isSessionLocked) {
                                OperatorLockScreen(
                                    connectedEmail = userEmail,
                                    lockError = lockError,
                                    onUnlock = { id, pass -> viewModel.unlockOperatorSession(id, pass) },
                                    onClearError = { viewModel.clearLockError() },
                                    onSignOut = onSignOut
                                )
                            } else {
                                when (val wsState = workspaceState) {
                                    UiState.Loading -> DashboardLoadingSkeleton()
                                    is UiState.Error -> {
                                        ErrorRecoveryScreen(
                                            title = "Workspace Sync Error",
                                            message = wsState.message,
                                            onRetry = { viewModel.refreshBootstrap() }
                                        )
                                    }
                                    is UiState.Success -> {
                                        val workspace = wsState.data
                                        LaunchedEffect(
                                            workspace.business.id,
                                            workspace.currentProfile.userId,
                                            workspace.currentMembership.role
                                        ) {
                                            AppSessionManager.updateActiveOperator(
                                                context = context,
                                                userId = workspace.currentProfile.userId,
                                                username = workspace.currentProfile.operatorUsername,
                                                displayName = workspace.currentProfile.fullName,
                                                email = workspace.currentProfile.email
                                            )
                                            phase4Vm.bindWorkspace(workspace)
                                            phase3Vm.bindWorkspace(workspace)
                                            adminIntelVm.bindWorkspace(workspace)
                                            customerVm.bindStorefront(
                                                businessId = workspace.business.id,
                                                customerUid = currentUserId,
                                                defaultName = workspace.currentProfile.fullName,
                                                defaultEmail = workspace.currentProfile.email
                                            )
                                        }
                                        if (experienceMode == AppExperienceMode.CUSTOMER_STOREFRONT) {
                                            CustomerStorefrontShell(
                                                storefrontState = storefrontState,
                                                filteredProducts = storefrontProducts,
                                                preferredLanguage = storefrontLang,
                                                activeTab = storefrontTab,
                                                filterState = storefrontFilter,
                                                selectedProductDetail = selectedProdDetail,
                                                validatedCart = storefrontValidatedCart,
                                                checkoutForm = storefrontCheckoutForm,
                                                selectedOrderId = storefrontSelectedOrderId,
                                                selectedOrderDetails = storefrontOrderDetails,
                                                consolidatedRecipePlan = consolidatedPlan,
                                                customRecipes = customRecipes,
                                                pantryQuantities = pantryQuantities,
                                                varietyOverrides = varietyOverrides,
                                                saleOptionOverrides = saleOptionOverrides,
                                                lastCartAddReport = lastCartAddReport,
                                                chatMessages = chatMessages,
                                                isAiThinking = isAiThinking,
                                                isMutating = isCustomerMutating,
                                                actionMessage = customerMessage,
                                                isStaffOperator = true,
                                                onClearMessage = { customerVm.clearActionMessage() },
                                                onClearCartAddReport = { customerVm.clearCartAddReport() },
                                                onSelectLanguage = { customerVm.setLanguage(it) },
                                                onSelectTab = { customerVm.setActiveTab(it) },
                                                onUpdateFilter = { customerVm.updateFilter(it) },
                                                onResetFilters = { customerVm.resetFilters() },
                                                onOpenProductDetail = { customerVm.openProductDetail(it) },
                                                onAddProductToCart = { p, o, q, via -> customerVm.addProductToSharedCart(p, o, q, via) },
                                                onSetCartQuantity = { pId, oId, q -> customerVm.setSharedCartQuantity(pId, oId, q) },
                                                onClearCart = { customerVm.clearSharedCart() },
                                                onUpdateCheckoutForm = { customerVm.updateCheckoutForm(it) },
                                                onPlaceOrder = { customerVm.placeCustomerOrder() },
                                                onSubmitUpiEvidence = { ord, intent, payer, utr, amt, file, bytes, done ->
                                                    customerVm.submitUpiPaymentEvidence(ord, intent, payer, utr, amt, file, bytes, done)
                                                },
                                                onSelectOrderForTracking = { customerVm.selectOrderForTracking(it) },
                                                onRespondConsent = { ord, sub, adj, ok -> customerVm.respondToOrderConsent(ord, sub, adj, ok) },
                                                onAddDishToPlanner = { r, s -> customerVm.addDishToPlanner(r, s) },
                                                onUpdateDishServings = { id, s -> customerVm.updateDishServings(id, s) },
                                                onRemoveDishFromPlanner = { customerVm.removeDishFromPlanner(it) },
                                                onClearRecipePlanner = { customerVm.clearRecipePlanner() },
                                                onSetPantryQuantity = { k, q -> customerVm.setPantryQuantity(k, q) },
                                                onSelectIngredientVariety = { k, pid -> customerVm.selectIngredientVariety(k, pid) },
                                                onSelectIngredientSaleOption = { k, oid -> customerVm.selectIngredientSaleOption(k, oid) },
                                                onToggleIngredientRowSelection = { k, sel -> customerVm.toggleIngredientRowSelection(k, sel) },
                                                onCreateCustomAiRecipe = { t, s, lines -> customerVm.createAndSelectCustomAiRecipe(t, s, lines) },
                                                onAddConsolidatedRecipeToCart = { customerVm.addConsolidatedRecipeToSharedCart() },
                                                onSaveRecipePlan = { customerVm.saveCurrentRecipePlan(it) },
                                                onSendAiMessage = { customerVm.sendAiMessage(it) },
                                                onConfirmAiMutation = { id, conf -> customerVm.confirmPendingAiMutation(id, conf) },
                                                onDismissAiMutation = { customerVm.dismissPendingAiConfirmation(it) },
                                                onSubmitSupportHandoff = { n, m, s, done -> customerVm.submitSupportHandoff(n, m, s, done) },
                                                onSwitchToAdmin = { experienceMode = AppExperienceMode.ADMIN_CONSOLE },
                                                onSignOut = onSignOut,
                                                searchSuggestions = storefrontSuggestions,
                                                reorderPreview = storefrontReorderPreview,
                                                onAddShoppingListEntry = { note, prod -> customerVm.addShoppingListEntry(note, prod) },
                                                onToggleShoppingListEntry = { id -> customerVm.toggleShoppingListEntry(id) },
                                                onRemoveShoppingListEntry = { id -> customerVm.removeShoppingListEntry(id) },
                                                onAddShoppingListToCart = { customerVm.addAvailableShoppingListToCart() },
                                                onRequestReorder = { ord -> customerVm.requestReorderPreview(ord) },
                                                onDismissReorder = { customerVm.dismissReorderPreview() },
                                                onConfirmReorder = { lines -> customerVm.confirmReorderLines(lines) },
                                                onSubmitOrderSupportTicket = { ord, cat, sum, name, mob, done ->
                                                    customerVm.submitOrderSupportTicket(ord, cat, sum, name, mob, done)
                                                },
                                                onReplyToSupportTicket = { ticket, msg, done ->
                                                    customerVm.replyToSupportTicket(ticket, msg, done)
                                                }
                                            )
                                        } else {
                                            val mergedMessage = intelMessage ?: orderMessage ?: paymentMessage ?: phase2Message ?: actionMessage
                                            Phase1AdminScaffold(
                                                workspace = workspace,
                                                isOnline = isOnline,
                                                isMutating = isMutating || isPhase2Mutating || isPaymentMutating || isOrderMutating || isIntelMutating,
                                                actionMessage = mergedMessage,
                                                onClearMessage = {
                                                    viewModel.clearMessage()
                                                    phase2Vm.clearMessage()
                                                    phase4Vm.clearMessage()
                                                    phase3Vm.clearMessage()
                                                    adminIntelVm.clearMessage()
                                                },
                                            onSaveSettings = { updated -> viewModel.saveBusinessSettings(updated) },
                                            onInviteStaff = { name, email, mobile, role, overrides, opUser, opPass, localToo, done ->
                                                viewModel.inviteStaff(name, email, mobile, role, overrides, opUser, opPass, localToo, done)
                                            },
                                            onUpdateRole = { target, role, overrides ->
                                                viewModel.updateStaffRole(target, role, overrides)
                                            },
                                            onToggleDisabled = { target, disable ->
                                                viewModel.toggleStaffDisabled(target, disable)
                                            },
                                            onRevokeAccess = { target -> viewModel.revokeStaffAccess(target) },
                                            onRevokeInvite = { inv -> viewModel.revokeInvite(inv) },
                                            onResetPassword = { profile, newPass, done ->
                                                viewModel.resetPasswordForProfile(profile, newPass, done)
                                            },
                                            onLockOperator = { viewModel.lockOperatorSession() },
                                            onSignOut = onSignOut,
                                            phase2 = Phase2ScaffoldBindings(
                                                catalogState = catalogState,
                                                metrics = catalogMetrics,
                                                filterState = filterState,
                                                filteredProducts = filteredProducts,
                                                selectedIds = selectedIds,
                                                editingProduct = editingProduct,
                                                validationIssues = validationIssues,
                                                isPhase2Mutating = isPhase2Mutating,
                                                conflictMessage = conflictMessage,
                                                lastBulkReport = lastBulkReport,
                                                onClearConflict = { phase2Vm.clearConflictMessage() },
                                                onUpdateFilter = { phase2Vm.updateFilter(it) },
                                                onResetFilters = { phase2Vm.resetFilters() },
                                                onToggleSelect = { phase2Vm.toggleProductSelection(it) },
                                                onSelectList = { phase2Vm.selectProducts(it) },
                                                onClearSelection = { phase2Vm.clearSelection() },
                                                onOpenEditor = { phase2Vm.openProductInEditor(it) },
                                                onDuplicateProduct = { phase2Vm.duplicateProductIntoEditor(it) },
                                                onSeed109 = { phase2Vm.seed109Catalog(workspace) },
                                                onSaveProduct = { prod, reason, done ->
                                                    phase2Vm.saveProduct(workspace, prod, reason) { done() }
                                                },
                                                onSaveCategory = { cat, done ->
                                                    phase2Vm.saveCategory(workspace, cat, done)
                                                },
                                                onReorderCategories = { ordered ->
                                                    phase2Vm.reorderCategories(workspace, ordered)
                                                },
                                                onDeleteCategorySafely = { cat, target, done ->
                                                    phase2Vm.deleteCategorySafely(workspace, cat, target, done)
                                                },
                                                onAdjustStock = { prodId, type, qty, reason, done ->
                                                    phase2Vm.adjustStock(workspace, prodId, type, qty, reason, done)
                                                },
                                                computeBulkPricePreview = { prods, mode, op ->
                                                    phase2Vm.computeBulkPricePreview(prods, mode, op)
                                                },
                                                onExecuteBulkPrice = { prods, mode, op, reason, done ->
                                                    phase2Vm.executeBulkPriceUpdate(workspace, prods, mode, op, reason, done)
                                                },
                                                onExecuteBulkCatalogAction = { prods, pub, vis, catId, feat ->
                                                    phase2Vm.executeBulkCatalogAction(workspace, prods, pub, vis, catId, feat)
                                                },
                                                onUploadMedia = { prodId, uri, mime, size, alt, prim, done ->
                                                    phase2Vm.uploadMedia(workspace, prodId, uri, mime, size, alt, prim, done)
                                                },
                                                onDeleteMediaSafely = { asset ->
                                                    phase2Vm.deleteMediaSafely(workspace, asset)
                                                },
                                                onExecuteCsvImport = { rows, mode, done ->
                                                    phase2Vm.executeCsvImport(workspace, rows, mode, done)
                                                }
                                            ),
                                            phase4 = Phase4ScaffoldBindings(
                                                paymentState = paymentState,
                                                metrics = paymentMetrics,
                                                filter = paymentFilter,
                                                filteredQueue = filteredPaymentQueue,
                                                selectedSubmissionId = selectedSubmissionId,
                                                statementRows = statementRows,
                                                onUpdateFilter = { phase4Vm.updateFilter(it) },
                                                onSelectSubmission = { phase4Vm.selectSubmissionForReview(workspace, it) },
                                                onLogFullscreenEvidence = { phase4Vm.logFullscreenEvidenceView(workspace, it) },
                                                onMarkNotificationRead = { phase4Vm.markNotificationRead(workspace.business.id, it) },
                                                onEnsureOfficialQr = { phase4Vm.ensureOfficialQrNow(workspace) },
                                                onUploadReplacementQr = { name, bytes, decoded, activate, done ->
                                                    phase4Vm.uploadReplacementQr(workspace, name, bytes, decoded, activate, done)
                                                },
                                                onToggleQrActivation = { ver, act ->
                                                    phase4Vm.toggleQrActivation(workspace, ver, act)
                                                },
                                                onSavePaymentSettings = { updated ->
                                                    phase4Vm.savePaymentSettings(workspace, updated)
                                                },
                                                onRunScreening = { sub ->
                                                    phase4Vm.runScreening(workspace, sub)
                                                },
                                                onSaveHumanCorrection = { ext, amt, ref, payer ->
                                                    phase4Vm.saveHumanCorrection(workspace, ext, amt, ref, payer)
                                                },
                                                onConfirmMerchantPayment = { sub, intent, found, credit, amt, ref, d, t, src, notes, done ->
                                                    phase4Vm.confirmMerchantPayment(workspace, sub, intent, found, credit, amt, ref, d, t, src, notes, done)
                                                },
                                                onTransitionDecision = { sub, intent, target, reason, done ->
                                                    phase4Vm.transitionSubmission(workspace, sub, intent, target, reason, done)
                                                },
                                                onImportStatementCsv = { name, bytes ->
                                                    phase4Vm.importStatementCsv(workspace, name, bytes)
                                                }
                                            ),
                                            phase3 = Phase3ScaffoldBindings(
                                                orderState = orderState,
                                                metrics = orderMetrics,
                                                filter = orderFilter,
                                                filteredOrders = filteredOrders,
                                                selectedOrderId = selectedOrderId,
                                                selectedDetails = selectedOrderDetails,
                                                checkoutState = checkoutState,
                                                validatedCart = validatedCart,
                                                onSelectOrder = { ordId ->
                                                    phase3Vm.selectOrder(workspace.business.id, ordId)
                                                },
                                                onUpdateFilter = { phase3Vm.updateFilter(it) },
                                                onResetFilter = { phase3Vm.resetFilter() },
                                                onExpireStaleReservations = { phase3Vm.expireStaleReservations(workspace) },
                                                onAdvanceStatus = { ord, target, note, agent, mobile ->
                                                    phase3Vm.advanceOrderStatus(
                                                        workspace = workspace,
                                                        order = ord,
                                                        targetStatus = target,
                                                        note = note,
                                                        deliveryAgentName = agent,
                                                        deliveryAgentMobile = mobile
                                                    )
                                                },
                                                onUpdateItemPicking = { ord, item, st, qty, note ->
                                                    phase3Vm.updateOrderItemPicking(workspace, ord, item, st, qty, note)
                                                },
                                                onRecordAdjustment = { ord, item, qty, reason, done ->
                                                    phase3Vm.recordWeightOrQuantityAdjustment(workspace, ord, item, qty, reason, done)
                                                },
                                                onProposeSubstitution = { ord, item, prod, opt, qty, reason, done ->
                                                    phase3Vm.proposeSubstitution(workspace, ord, item, prod, opt, qty, reason, done)
                                                },
                                                onRespondSubstitution = { ord, sub, approved ->
                                                    phase3Vm.respondToSubstitution(workspace, ord, sub, approved)
                                                },
                                                onRespondAdjustment = { ord, adj, approved ->
                                                    phase3Vm.respondToAdjustment(workspace, ord, adj, approved)
                                                },
                                                onCancelOrder = { ord, reason, restock, done ->
                                                    phase3Vm.cancelOrderAndReleaseStock(workspace, ord, reason, restock, done)
                                                },
                                                onSaveOrderSettings = { updated ->
                                                    phase3Vm.saveOrderSettings(workspace, updated)
                                                },
                                                onSaveZone = { zone, done ->
                                                    phase3Vm.saveDeliveryZone(workspace, zone, done)
                                                },
                                                onDeleteZone = { zoneId ->
                                                    phase3Vm.deleteDeliveryZone(workspace, zoneId)
                                                },
                                                onSaveSlot = { slot, done ->
                                                    phase3Vm.saveFulfilmentSlot(workspace, slot, done)
                                                },
                                                onDeleteSlot = { slotId ->
                                                    phase3Vm.deleteFulfilmentSlot(workspace, slotId)
                                                },
                                                onUpdateRefund = { ref, st, outRef, notes, done ->
                                                    phase3Vm.updateRefundStatus(workspace, ref, st, outRef, notes, done)
                                                },
                                                onLogNotificationCopy = { ord, lang, title, body ->
                                                    phase3Vm.logCustomOrderNotification(workspace, ord, lang, title, body)
                                                },
                                                onUpdateCheckout = { phase3Vm.updateCheckoutState(it) },
                                                onAddCartLine = { prod, opt -> phase3Vm.addOrIncrementCartLine(prod, opt) },
                                                onSetCartLineQty = { pId, oId, qty -> phase3Vm.setCartLineQuantity(pId, oId, qty) },
                                                onClearCart = { phase3Vm.clearCheckoutCart() },
                                                onPlaceOrder = { qr, paySettings ->
                                                    phase3Vm.placeCheckoutOrder(workspace, qr, paySettings)
                                                },
                                                onSubmitEvidence = { ord, intent, payer, utr, amt, file, bytes, done ->
                                                    phase3Vm.submitCheckoutEvidence(
                                                        workspace = workspace,
                                                        order = ord,
                                                        intent = intent,
                                                        settings = paymentState.settings,
                                                        claimedPayerName = payer,
                                                        claimedUtrReference = utr,
                                                        claimedAmountPaise = amt,
                                                        originalFilename = file,
                                                        rawBytes = bytes,
                                                        onDone = done
                                                    )
                                                }
                                            ),
                                            phase5 = Phase5ScaffoldBindings(
                                                intelligenceState = intelState,
                                                playgroundMessages = playgroundMessages,
                                                isPlaygroundRunning = isPlaygroundRunning,
                                                onSeedStarterRecipes = { adminIntelVm.seedStarterRecipes(workspace) },
                                                onSaveRecipe = { r, done -> adminIntelVm.saveRecipe(workspace, r, done) },
                                                onDeleteRecipe = { adminIntelVm.deleteRecipe(workspace, it) },
                                                onToggleVerifyPublish = { r, v, p -> adminIntelVm.toggleRecipeVerificationAndPublish(workspace, r, v, p) },
                                                onSaveAiSettings = { adminIntelVm.saveAiAndStorefrontSettings(workspace, it) },
                                                onResolveHandoff = { adminIntelVm.resolveSupportHandoff(workspace, it) },
                                                onRespondHandoff = { h, st, rep ->
                                                    adminIntelVm.staffRespondSupportHandoff(workspace, h, st, rep)
                                                },
                                                onImportRecipesJson = { j, done -> adminIntelVm.importRecipesFromJson(workspace, j, done) },
                                                exportRecipesJson = { adminIntelVm.exportRecipesToJson(it) },
                                                onRunPlaygroundPrompt = { p, l ->
                                                    adminIntelVm.runPlaygroundPrompt(p, l, workspace, catalogState.categories, catalogState.products)
                                                },
                                                onClearPlayground = { adminIntelVm.clearPlayground() }
                                            ),
                                            onOpenCustomerStorefront = { experienceMode = AppExperienceMode.CUSTOMER_STOREFRONT }
                                        )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Phase1AdminScaffold(
    workspace: Phase1Workspace,
    isOnline: Boolean,
    isMutating: Boolean,
    actionMessage: String?,
    onClearMessage: () -> Unit,
    onSaveSettings: (com.example.data.model.BusinessSettings) -> Unit,
    onInviteStaff: (
        String,
        String,
        String,
        com.example.data.model.BusinessRole,
        Map<String, Boolean>,
        String,
        String,
        Boolean,
        () -> Unit
    ) -> Unit,
    onUpdateRole: (com.example.data.model.StaffMemberSummary, com.example.data.model.BusinessRole, Map<String, Boolean>) -> Unit,
    onToggleDisabled: (com.example.data.model.StaffMemberSummary, Boolean) -> Unit,
    onRevokeAccess: (com.example.data.model.StaffMemberSummary) -> Unit,
    onRevokeInvite: (com.example.data.model.StaffInvite) -> Unit,
    onResetPassword: (com.example.data.model.Profile, String, () -> Unit) -> Unit,
    onLockOperator: () -> Unit,
    onSignOut: () -> Unit,
    phase2: Phase2ScaffoldBindings = Phase2ScaffoldBindings(),
    phase4: Phase4ScaffoldBindings = Phase4ScaffoldBindings(),
    phase3: Phase3ScaffoldBindings = Phase3ScaffoldBindings(),
    phase5: Phase5ScaffoldBindings = Phase5ScaffoldBindings(),
    onOpenCustomerStorefront: () -> Unit = {}
) {
    var activeDestination by remember { mutableStateOf(AdminDestination.OVERVIEW) }
    var isSettingsDirty by remember { mutableStateOf(false) }
    var pendingNavTarget by remember { mutableStateOf<AdminDestination?>(null) }
    var showNotificationsDialog by remember { mutableStateOf(false) }
    var showLogoutDialog by remember { mutableStateOf(false) }

    val snackbarHostState = remember { SnackbarHostState() }
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    LaunchedEffect(actionMessage) {
        if (!actionMessage.isNullOrBlank()) {
            snackbarHostState.showSnackbar(actionMessage)
            onClearMessage()
        }
    }

    fun requestNavigate(target: AdminDestination) {
        if (target == AdminDestination.WEBSITE_PREVIEW) {
            onOpenCustomerStorefront()
            return
        }
        if (activeDestination == AdminDestination.BUSINESS_SETTINGS &&
            isSettingsDirty &&
            target != AdminDestination.BUSINESS_SETTINGS
        ) {
            pendingNavTarget = target
        } else {
            isSettingsDirty = false
            activeDestination = target
        }
    }

    fun jumpToPaymentForOrder(order: OrderRecord) {
        val matchingSub = phase4.paymentState.submissions.lastOrNull {
            it.orderReference == order.orderNumber ||
                (order.paymentIntentId.isNotBlank() && it.paymentIntentId == order.paymentIntentId)
        }
        phase4.onSelectSubmission(matchingSub)
        requestNavigate(AdminDestination.INCOMING_SUBMISSIONS)
    }

    if (activeDestination != AdminDestination.OVERVIEW) {
        BackHandler {
            when {
                activeDestination == AdminDestination.ADD_PRODUCT -> requestNavigate(AdminDestination.PRODUCTS)
                (activeDestination == AdminDestination.ORDERS || activeDestination == AdminDestination.PICKING_DESK) &&
                    phase3.selectedOrderId != null -> {
                    phase3.onSelectOrder(null)
                }
                activeDestination.section == NavSection.PAYMENTS && activeDestination != AdminDestination.PAYMENT_OVERVIEW -> {
                    phase4.onSelectSubmission(null)
                    requestNavigate(AdminDestination.PAYMENT_OVERVIEW)
                }
                activeDestination.section == NavSection.OPERATIONS && activeDestination != AdminDestination.ORDER_DASHBOARD -> {
                    phase3.onSelectOrder(null)
                    requestNavigate(AdminDestination.ORDER_DASHBOARD)
                }
                else -> requestNavigate(AdminDestination.OVERVIEW)
            }
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWideScreen = maxWidth >= 600.dp

        val mainContent: @Composable () -> Unit = {
            Scaffold(
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                topBar = {
                    TopAppBar(
                        title = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                BusinessLogoBadge(
                                    logoDataUri = workspace.settings.logoUrl,
                                    businessName = workspace.settings.businessName,
                                    size = 34.dp
                                )
                                Column {
                                    Text(
                                        text = workspace.settings.businessName.ifBlank { "BAJRANG VEGETABLE" },
                                        style = MaterialTheme.typography.titleMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${workspace.currentProfile.fullName} • ${workspace.currentRole.displayName}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        },
                        navigationIcon = {
                            if (!isWideScreen) {
                                IconButton(
                                    onClick = { scope.launch { drawerState.open() } },
                                    modifier = Modifier.testTag("open_drawer_button")
                                ) {
                                    Icon(Icons.Default.Menu, contentDescription = "Open navigation menu")
                                }
                            }
                        },
                        actions = {
                            IconButton(
                                onClick = onOpenCustomerStorefront,
                                modifier = Modifier.testTag("admin_open_storefront_button")
                            ) {
                                Icon(Icons.Default.Storefront, contentDescription = "Open Customer Storefront")
                            }
                            IconButton(
                                onClick = { showNotificationsDialog = true },
                                modifier = Modifier.testTag("notifications_button")
                            ) {
                                Icon(Icons.Default.Notifications, contentDescription = "Notifications")
                            }
                            IconButton(
                                onClick = { showLogoutDialog = true },
                                modifier = Modifier.testTag("logout_button")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = "Sign out or lock")
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.surface
                        )
                    )
                },
                bottomBar = {
                    if (!isWideScreen) {
                        NavigationBar {
                            AdminDestination.mobileBottomTabs.forEach { dest ->
                                NavigationBarItem(
                                    selected = activeDestination == dest,
                                    onClick = { requestNavigate(dest) },
                                    icon = { Icon(dest.icon, contentDescription = dest.label) },
                                    label = {
                                        Text(
                                            text = when (dest) {
                                                AdminDestination.PRODUCTS -> "Products"
                                                AdminDestination.BUSINESS_SETTINGS -> "Settings"
                                                AdminDestination.STAFF_MANAGEMENT -> "Staff"
                                                AdminDestination.ACTIVITY_LOGS -> "Logs"
                                                else -> dest.label
                                            },
                                            maxLines = 1
                                        )
                                    },
                                    modifier = Modifier.testTag("bottom_nav_${dest.route}")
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
                    if (isWideScreen) {
                        GroupedSidebar(
                            activeDestination = activeDestination,
                            onSelect = { dest -> requestNavigate(dest) },
                            modifier = Modifier.testTag("desktop_sidebar")
                        )
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                        when (activeDestination) {
                            AdminDestination.OVERVIEW -> {
                                DashboardScreen(
                                    workspace = workspace,
                                    isOnline = isOnline,
                                    onNavigate = { dest -> requestNavigate(dest) },
                                    catalogMetrics = phase2.metrics,
                                    paymentMetrics = phase4.metrics,
                                    orderMetrics = phase3.metrics
                                )
                            }
                            AdminDestination.PAYMENT_OVERVIEW -> {
                                PaymentOverviewScreen(
                                    workspace = workspace,
                                    paymentState = phase4.paymentState,
                                    metrics = phase4.metrics,
                                    onNavigate = { dest -> requestNavigate(dest) },
                                    onSelectSubmissionAndOpen = { subId ->
                                        val match = phase4.paymentState.submissions.firstOrNull { it.id == subId }
                                        phase4.onSelectSubmission(match)
                                        requestNavigate(AdminDestination.INCOMING_SUBMISSIONS)
                                    },
                                    onMarkNotificationRead = phase4.onMarkNotificationRead
                                )
                            }
                            AdminDestination.MERCHANT_QR -> {
                                MerchantQrControlScreen(
                                    workspace = workspace,
                                    paymentState = phase4.paymentState,
                                    isMutating = isMutating,
                                    isOnline = isOnline,
                                    onEnsureOfficialQr = phase4.onEnsureOfficialQr,
                                    onUploadReplacementQr = phase4.onUploadReplacementQr,
                                    onToggleQrActivation = phase4.onToggleQrActivation
                                )
                            }
                            AdminDestination.INCOMING_SUBMISSIONS,
                            AdminDestination.AI_VERIFICATION,
                            AdminDestination.DUPLICATE_DETECTION,
                            AdminDestination.SUSPICIOUS_PAYMENTS,
                            AdminDestination.VERIFIED_PAYMENTS,
                            AdminDestination.REJECTED_PAYMENTS,
                            AdminDestination.PAYMENT_HISTORY -> {
                                val preset = when (activeDestination) {
                                    AdminDestination.AI_VERIFICATION -> PaymentQueuePreset.AI_VERIFICATION
                                    AdminDestination.DUPLICATE_DETECTION -> PaymentQueuePreset.DUPLICATE_DETECTION
                                    AdminDestination.SUSPICIOUS_PAYMENTS -> PaymentQueuePreset.SUSPICIOUS
                                    AdminDestination.VERIFIED_PAYMENTS -> PaymentQueuePreset.VERIFIED
                                    AdminDestination.REJECTED_PAYMENTS -> PaymentQueuePreset.REJECTED
                                    AdminDestination.PAYMENT_HISTORY -> PaymentQueuePreset.HISTORY
                                    else -> PaymentQueuePreset.INCOMING
                                }
                                PaymentSubmissionsQueueScreen(
                                    preset = preset,
                                    workspace = workspace,
                                    paymentState = phase4.paymentState,
                                    filter = phase4.filter,
                                    filteredItems = phase4.filteredQueue,
                                    selectedSubmissionId = phase4.selectedSubmissionId,
                                    isMutating = isMutating,
                                    isOnline = isOnline,
                                    onUpdateFilter = phase4.onUpdateFilter,
                                    onSelectSubmission = phase4.onSelectSubmission,
                                    onLogFullscreenEvidence = phase4.onLogFullscreenEvidence,
                                    onRunScreening = phase4.onRunScreening,
                                    onSaveHumanCorrection = phase4.onSaveHumanCorrection,
                                    onConfirmMerchantPayment = phase4.onConfirmMerchantPayment,
                                    onTransitionDecision = phase4.onTransitionDecision
                                )
                            }
                            AdminDestination.TRANSACTION_RECONCILIATION -> {
                                TransactionReconciliationScreen(
                                    workspace = workspace,
                                    paymentState = phase4.paymentState,
                                    statementRows = phase4.statementRows,
                                    isMutating = isMutating,
                                    isOnline = isOnline,
                                    onImportStatementCsv = phase4.onImportStatementCsv
                                )
                            }
                            AdminDestination.VERIFICATION_SETTINGS -> {
                                PaymentVerificationSettingsScreen(
                                    workspace = workspace,
                                    settings = phase4.paymentState.settings,
                                    isMutating = isMutating,
                                    isOnline = isOnline,
                                    onSaveSettings = phase4.onSavePaymentSettings
                                )
                            }
                            AdminDestination.PAYMENT_AUDIT_HISTORY -> {
                                PaymentAuditHistoryScreen(
                                    workspace = workspace,
                                    paymentState = phase4.paymentState
                                )
                            }
                            AdminDestination.PRODUCT_DASHBOARD -> {
                                ProductDashboardScreen(
                                    workspace = workspace,
                                    catalogState = phase2.catalogState,
                                    metrics = phase2.metrics,
                                    isMutating = isMutating,
                                    isOnline = isOnline,
                                    onSeed109Catalog = phase2.onSeed109,
                                    onOpenProductEditor = { prod ->
                                        phase2.onOpenEditor(prod)
                                    },
                                    onApplyFilterAndBrowse = { nextFilter, dest ->
                                        phase2.onUpdateFilter { nextFilter }
                                        requestNavigate(dest)
                                    },
                                    onNavigate = { dest -> requestNavigate(dest) }
                                )
                            }
                            AdminDestination.PRODUCTS,
                            AdminDestination.FEATURED_PRODUCTS,
                            AdminDestination.DRAFT_PRODUCTS,
                            AdminDestination.PUBLISHED_PRODUCTS,
                            AdminDestination.HIDDEN_PRODUCTS,
                            AdminDestination.ARCHIVED_PRODUCTS,
                            AdminDestination.PRODUCT_COLLECTIONS -> {
                                val preset = when (activeDestination) {
                                    AdminDestination.FEATURED_PRODUCTS -> CatalogBrowserPreset.FEATURED
                                    AdminDestination.DRAFT_PRODUCTS -> CatalogBrowserPreset.DRAFT
                                    AdminDestination.PUBLISHED_PRODUCTS -> CatalogBrowserPreset.PUBLISHED
                                    AdminDestination.HIDDEN_PRODUCTS -> CatalogBrowserPreset.HIDDEN
                                    AdminDestination.ARCHIVED_PRODUCTS -> CatalogBrowserPreset.ARCHIVED
                                    AdminDestination.PRODUCT_COLLECTIONS -> CatalogBrowserPreset.COLLECTIONS
                                    else -> CatalogBrowserPreset.ALL
                                }
                                AllProductsScreen(
                                    preset = preset,
                                    workspace = workspace,
                                    catalogState = phase2.catalogState,
                                    filterState = phase2.filterState,
                                    filteredProducts = phase2.filteredProducts,
                                    selectedIds = phase2.selectedIds,
                                    isMutating = isMutating,
                                    onUpdateFilter = phase2.onUpdateFilter,
                                    onResetFilters = phase2.onResetFilters,
                                    onToggleSelect = phase2.onToggleSelect,
                                    onSelectList = phase2.onSelectList,
                                    onClearSelection = phase2.onClearSelection,
                                    onOpenEditor = { prod ->
                                        phase2.onOpenEditor(prod)
                                        requestNavigate(AdminDestination.ADD_PRODUCT)
                                    },
                                    onDuplicateProduct = { prod ->
                                        phase2.onDuplicateProduct(prod)
                                        requestNavigate(AdminDestination.ADD_PRODUCT)
                                    },
                                    onQuickBulkPublish = { list ->
                                        phase2.onExecuteBulkCatalogAction(list, PublicationStatus.PUBLISHED, WebsiteVisibility.VISIBLE, null, null)
                                    },
                                    onQuickBulkVisibility = { list, vis ->
                                        phase2.onExecuteBulkCatalogAction(list, null, vis, null, null)
                                    },
                                    onQuickBulkArchive = { list ->
                                        phase2.onExecuteBulkCatalogAction(list, PublicationStatus.ARCHIVED, WebsiteVisibility.HIDDEN, null, null)
                                    },
                                    onQuickBulkCategory = { list, catId ->
                                        phase2.onExecuteBulkCatalogAction(list, null, null, catId, null)
                                    },
                                    onQuickBulkFeatured = { list, feat ->
                                        phase2.onExecuteBulkCatalogAction(list, null, null, null, feat)
                                    },
                                    onOpenStockAdjust = { requestNavigate(AdminDestination.STOCK_ADJUSTMENTS) },
                                    onSeed109Catalog = phase2.onSeed109
                                )
                            }
                            AdminDestination.ADD_PRODUCT -> {
                                ProductEditorWizardScreen(
                                    initialProduct = phase2.editingProduct,
                                    workspace = workspace,
                                    categories = phase2.catalogState.categories,
                                    mediaLibrary = phase2.catalogState.mediaAssets,
                                    isMutating = isMutating,
                                    conflictMessage = phase2.conflictMessage,
                                    onClearConflict = phase2.onClearConflict,
                                    onUploadMedia = phase2.onUploadMedia,
                                    onQuickAddCategory = { en, gu, onDone ->
                                        phase2.onSaveCategory(
                                            ProductCategory(
                                                nameEn = en,
                                                nameGu = gu,
                                                displayOrder = phase2.catalogState.categories.size + 1,
                                                active = true,
                                                websiteVisibility = CategoryVisibility.VISIBLE.wireValue
                                            ),
                                            onDone
                                        )
                                    },
                                    onSaveProduct = { prod, reason, onSaved ->
                                        phase2.onSaveProduct(prod, reason, onSaved)
                                    },
                                    onCancel = { requestNavigate(AdminDestination.PRODUCTS) }
                                )
                            }
                            AdminDestination.CATEGORIES -> {
                                CategoryManagerScreen(
                                    workspace = workspace,
                                    categories = phase2.catalogState.categories,
                                    products = phase2.catalogState.products,
                                    isMutating = isMutating,
                                    onSaveCategory = { cat, done ->
                                        phase2.onSaveCategory(cat) { done() }
                                    },
                                    onReorderCategories = phase2.onReorderCategories,
                                    onDeleteCategorySafely = phase2.onDeleteCategorySafely
                                )
                            }
                            AdminDestination.PRICE_OVERVIEW -> {
                                PriceOverviewScreen(
                                    catalogState = phase2.catalogState,
                                    onOpenProductEditor = { prod ->
                                        phase2.onOpenEditor(prod)
                                        requestNavigate(AdminDestination.ADD_PRODUCT)
                                    },
                                    onNavigateBulkPrice = { requestNavigate(AdminDestination.BULK_PRICE_UPDATE) }
                                )
                            }
                            AdminDestination.BULK_PRICE_UPDATE -> {
                                BulkPriceUpdateScreen(
                                    workspace = workspace,
                                    catalogState = phase2.catalogState,
                                    isMutating = isMutating,
                                    lastReport = phase2.lastBulkReport,
                                    computePreview = phase2.computeBulkPricePreview,
                                    onExecuteBulkPrice = phase2.onExecuteBulkPrice
                                )
                            }
                            AdminDestination.PRICE_HISTORY -> {
                                PriceHistoryScreen(
                                    title = "Price History",
                                    history = phase2.catalogState.priceHistory
                                )
                            }
                            AdminDestination.PRICE_CHANGE_RECORDS -> {
                                PriceHistoryScreen(
                                    title = "Price Change Records",
                                    history = phase2.catalogState.priceHistory
                                )
                            }
                            AdminDestination.INVENTORY -> {
                                StockOverviewScreen(
                                    mode = InventoryScreenMode.OVERVIEW,
                                    workspace = workspace,
                                    catalogState = phase2.catalogState,
                                    isMutating = isMutating,
                                    onAdjustStock = phase2.onAdjustStock
                                )
                            }
                            AdminDestination.LOW_STOCK -> {
                                StockOverviewScreen(
                                    mode = InventoryScreenMode.LOW_STOCK,
                                    workspace = workspace,
                                    catalogState = phase2.catalogState,
                                    isMutating = isMutating,
                                    onAdjustStock = phase2.onAdjustStock
                                )
                            }
                            AdminDestination.OUT_OF_STOCK -> {
                                StockOverviewScreen(
                                    mode = InventoryScreenMode.OUT_OF_STOCK,
                                    workspace = workspace,
                                    catalogState = phase2.catalogState,
                                    isMutating = isMutating,
                                    onAdjustStock = phase2.onAdjustStock
                                )
                            }
                            AdminDestination.STOCK_ADJUSTMENTS -> {
                                StockAdjustmentDeskScreen(
                                    workspace = workspace,
                                    products = phase2.catalogState.products,
                                    isMutating = isMutating,
                                    onAdjustStock = phase2.onAdjustStock
                                )
                            }
                            AdminDestination.STOCK_MOVEMENT_HISTORY -> {
                                StockMovementHistoryScreen(
                                    movements = phase2.catalogState.inventoryMovements
                                )
                            }
                            AdminDestination.PRODUCT_IMPORT -> {
                                ProductImportScreen(
                                    workspace = workspace,
                                    catalogState = phase2.catalogState,
                                    isMutating = isMutating,
                                    lastReport = phase2.lastBulkReport,
                                    onSeed109Catalog = phase2.onSeed109,
                                    onExecuteCsvImport = phase2.onExecuteCsvImport
                                )
                            }
                            AdminDestination.PRODUCT_EXPORT -> {
                                ProductExportScreen(
                                    workspace = workspace,
                                    catalogState = phase2.catalogState,
                                    filteredProducts = phase2.filteredProducts
                                )
                            }
                            AdminDestination.IMAGE_LIBRARY -> {
                                ImageLibraryScreen(
                                    workspace = workspace,
                                    catalogState = phase2.catalogState,
                                    isMutating = isMutating,
                                    onUploadMedia = phase2.onUploadMedia,
                                    onDeleteMediaSafely = phase2.onDeleteMediaSafely
                                )
                            }
                            AdminDestination.CATALOGUE_VALIDATION -> {
                                CatalogueValidationScreen(
                                    issues = phase2.validationIssues,
                                    onFixProduct = { prod ->
                                        phase2.onOpenEditor(prod)
                                        requestNavigate(AdminDestination.ADD_PRODUCT)
                                    }
                                )
                            }
                            AdminDestination.ORDER_DASHBOARD -> {
                                OrderDashboardScreen(
                                    workspace = workspace,
                                    orderState = phase3.orderState,
                                    metrics = phase3.metrics,
                                    isMutating = isMutating,
                                    onExpireStaleReservations = phase3.onExpireStaleReservations,
                                    onOpenOrderDetail = { ord ->
                                        phase3.onSelectOrder(ord.id)
                                        requestNavigate(AdminDestination.ORDERS)
                                    },
                                    onApplyQueueTab = { tab ->
                                        phase3.onUpdateFilter { it.copy(tab = tab) }
                                        phase3.onSelectOrder(null)
                                        requestNavigate(AdminDestination.ORDERS)
                                    },
                                    onNavigate = { dest -> requestNavigate(dest) }
                                )
                            }
                            AdminDestination.ORDERS -> {
                                val selectedOrder = phase3.selectedOrderId?.let { id ->
                                    phase3.orderState.orders.firstOrNull { it.id == id }
                                }
                                if (selectedOrder != null) {
                                    OrderDetailAndPickingScreen(
                                        workspace = workspace,
                                        orderState = phase3.orderState,
                                        selectedOrder = selectedOrder,
                                        details = phase3.selectedDetails,
                                        catalogProducts = phase2.catalogState.products,
                                        isMutating = isMutating,
                                        pickingDeskMode = false,
                                        onSelectOrder = { ordId -> phase3.onSelectOrder(ordId) },
                                        onBack = { phase3.onSelectOrder(null) },
                                        onGoToPaymentVerification = { ord -> jumpToPaymentForOrder(ord) },
                                        onAdvanceStatus = phase3.onAdvanceStatus,
                                        onUpdateItemPicking = phase3.onUpdateItemPicking,
                                        onRecordAdjustment = phase3.onRecordAdjustment,
                                        onProposeSubstitution = phase3.onProposeSubstitution,
                                        onRespondSubstitution = phase3.onRespondSubstitution,
                                        onRespondAdjustment = phase3.onRespondAdjustment,
                                        onCancelOrder = phase3.onCancelOrder,
                                        onLogNotificationCopy = phase3.onLogNotificationCopy
                                    )
                                } else {
                                    OrderQueuesScreen(
                                        workspace = workspace,
                                        orderState = phase3.orderState,
                                        filter = phase3.filter,
                                        filteredOrders = phase3.filteredOrders,
                                        isMutating = isMutating,
                                        onUpdateFilter = phase3.onUpdateFilter,
                                        onResetFilter = phase3.onResetFilter,
                                        onOpenOrderDetail = { ord -> phase3.onSelectOrder(ord.id) },
                                        onAcceptOrder = { ord ->
                                            phase3.onAdvanceStatus(ord, OrderStatus.ACCEPTED, "Accepted from queue", "", "")
                                        },
                                        onReviewPayment = { ord -> jumpToPaymentForOrder(ord) },
                                        onExpireStaleReservations = phase3.onExpireStaleReservations,
                                        openSupportCount = phase5.intelligenceState.supportHandoffs.count { it.status != "RESOLVED" },
                                        onOpenSupportInbox = { requestNavigate(AdminDestination.AI_ASSISTANT) }
                                    )
                                }
                            }
                            AdminDestination.PICKING_DESK -> {
                                val selectedOrder = phase3.selectedOrderId?.let { id ->
                                    phase3.orderState.orders.firstOrNull { it.id == id }
                                }
                                OrderDetailAndPickingScreen(
                                    workspace = workspace,
                                    orderState = phase3.orderState,
                                    selectedOrder = selectedOrder,
                                    details = phase3.selectedDetails,
                                    catalogProducts = phase2.catalogState.products,
                                    isMutating = isMutating,
                                    pickingDeskMode = true,
                                    onSelectOrder = { ordId -> phase3.onSelectOrder(ordId) },
                                    onBack = {
                                        if (phase3.selectedOrderId != null) {
                                            phase3.onSelectOrder(null)
                                        } else {
                                            requestNavigate(AdminDestination.ORDER_DASHBOARD)
                                        }
                                    },
                                    onGoToPaymentVerification = { ord -> jumpToPaymentForOrder(ord) },
                                    onAdvanceStatus = phase3.onAdvanceStatus,
                                    onUpdateItemPicking = phase3.onUpdateItemPicking,
                                    onRecordAdjustment = phase3.onRecordAdjustment,
                                    onProposeSubstitution = phase3.onProposeSubstitution,
                                    onRespondSubstitution = phase3.onRespondSubstitution,
                                    onRespondAdjustment = phase3.onRespondAdjustment,
                                    onCancelOrder = phase3.onCancelOrder,
                                    onLogNotificationCopy = phase3.onLogNotificationCopy
                                )
                            }
                            AdminDestination.FULFILMENT_SETTINGS -> {
                                FulfilmentAndSlotsSettingsScreen(
                                    workspace = workspace,
                                    orderState = phase3.orderState,
                                    isMutating = isMutating,
                                    onSaveSettings = phase3.onSaveOrderSettings,
                                    onSaveZone = phase3.onSaveZone,
                                    onDeleteZone = phase3.onDeleteZone,
                                    onSaveSlot = phase3.onSaveSlot,
                                    onDeleteSlot = phase3.onDeleteSlot
                                )
                            }
                            AdminDestination.REFUND_MANAGEMENT -> {
                                RefundManagementScreen(
                                    workspace = workspace,
                                    orderState = phase3.orderState,
                                    isMutating = isMutating,
                                    onUpdateRefund = phase3.onUpdateRefund,
                                    onOpenOrderById = { ordId ->
                                        phase3.onSelectOrder(ordId)
                                        requestNavigate(AdminDestination.ORDERS)
                                    }
                                )
                            }
                            AdminDestination.CUSTOMERS -> {
                                CustomersCrmScreen(
                                    customers = phase3.orderState.customers,
                                    orders = phase3.orderState.orders,
                                    onOpenOrder = { ord ->
                                        phase3.onSelectOrder(ord.id)
                                        requestNavigate(AdminDestination.ORDERS)
                                    }
                                )
                            }
                            AdminDestination.ORDER_REPORTS -> {
                                OrderReportsScreen(
                                    orderState = phase3.orderState,
                                    onOpenOrder = { ord ->
                                        phase3.onSelectOrder(ord.id)
                                        requestNavigate(AdminDestination.ORDERS)
                                    }
                                )
                            }
                            AdminDestination.CHECKOUT_TEST_CONSOLE -> {
                                CheckoutAndTrackingTestConsoleScreen(
                                    catalogProducts = phase2.catalogState.products,
                                    orderState = phase3.orderState,
                                    paymentState = phase4.paymentState,
                                    checkoutState = phase3.checkoutState,
                                    validatedCart = phase3.validatedCart,
                                    selectedTrackingDetails = phase3.selectedDetails,
                                    isMutating = isMutating,
                                    onUpdateCheckout = phase3.onUpdateCheckout,
                                    onAddCartLine = phase3.onAddCartLine,
                                    onSetCartLineQty = phase3.onSetCartLineQty,
                                    onClearCart = phase3.onClearCart,
                                    onPlaceOrder = phase3.onPlaceOrder,
                                    onSubmitEvidence = phase3.onSubmitEvidence,
                                    onSelectOrderForTracking = { ordId -> phase3.onSelectOrder(ordId) },
                                    onRespondSubstitution = phase3.onRespondSubstitution,
                                    onRespondAdjustment = phase3.onRespondAdjustment,
                                    onOpenOrderInPaymentQueue = { ord -> jumpToPaymentForOrder(ord) },
                                    onOpenOrderDetailInAdmin = { ord ->
                                        phase3.onSelectOrder(ord.id)
                                        requestNavigate(AdminDestination.ORDERS)
                                    }
                                )
                            }
                            AdminDestination.BUSINESS_SETTINGS -> {
                                BusinessSettingsScreen(
                                    workspace = workspace,
                                    isMutating = isMutating,
                                    onDirtyChanged = { dirty -> isSettingsDirty = dirty },
                                    onSaveSettings = onSaveSettings
                                )
                            }
                            AdminDestination.STAFF_MANAGEMENT -> {
                                StaffManagementScreen(
                                    workspace = workspace,
                                    isMutating = isMutating,
                                    onInviteStaff = onInviteStaff,
                                    onUpdateRole = onUpdateRole,
                                    onToggleDisabled = onToggleDisabled,
                                    onRevokeAccess = onRevokeAccess,
                                    onRevokeInvite = onRevokeInvite,
                                    onResetPassword = onResetPassword
                                )
                            }
                            AdminDestination.ACTIVITY_LOGS -> {
                                ActivityLogsScreen(workspace = workspace)
                            }
                            AdminDestination.SECURITY -> {
                                SecurityCenterScreen(
                                    workspace = workspace,
                                    isMutating = isMutating,
                                    onLockOperator = onLockOperator,
                                    onChangeOwnPassword = { newPass, done ->
                                        onResetPassword(workspace.currentProfile, newPass, done)
                                    },
                                    onSignOut = onSignOut
                                )
                            }
                            AdminDestination.AI_ASSISTANT -> {
                                AdminAiAssistantScreen(
                                    workspace = workspace,
                                    intelligenceState = phase5.intelligenceState,
                                    categories = phase2.catalogState.categories,
                                    catalogProducts = phase2.catalogState.products,
                                    playgroundMessages = phase5.playgroundMessages,
                                    isPlaygroundRunning = phase5.isPlaygroundRunning,
                                    isMutating = isMutating,
                                    onSaveSettings = phase5.onSaveAiSettings,
                                    onResolveHandoff = phase5.onResolveHandoff,
                                    onRunPlaygroundPrompt = phase5.onRunPlaygroundPrompt,
                                    onClearPlayground = phase5.onClearPlayground,
                                    onRespondHandoff = phase5.onRespondHandoff
                                )
                            }
                            AdminDestination.RECIPE_MANAGEMENT -> {
                                AdminRecipeManagementScreen(
                                    workspace = workspace,
                                    intelligenceState = phase5.intelligenceState,
                                    catalogProducts = phase2.catalogState.products,
                                    isMutating = isMutating,
                                    onSeedStarterRecipes = phase5.onSeedStarterRecipes,
                                    onSaveRecipe = phase5.onSaveRecipe,
                                    onDeleteRecipe = phase5.onDeleteRecipe,
                                    onToggleVerifyPublish = phase5.onToggleVerifyPublish,
                                    onSaveAiSettings = phase5.onSaveAiSettings,
                                    onImportJson = phase5.onImportRecipesJson,
                                    exportJson = phase5.exportRecipesJson
                                )
                            }
                            AdminDestination.WEBSITE_MANAGEMENT,
                            AdminDestination.WEBSITE_PREVIEW -> {
                                AdminWebsiteManagementScreen(
                                    workspace = workspace,
                                    intelligenceState = phase5.intelligenceState,
                                    catalogProducts = phase2.catalogState.products,
                                    isMutating = isMutating,
                                    onSaveSettings = phase5.onSaveAiSettings,
                                    onOpenCustomerPreview = onOpenCustomerStorefront,
                                    categories = phase2.catalogState.categories,
                                    onToggleCategoryVisibility = { cat ->
                                        val nextVis = if (cat.websiteVisibility == com.example.data.model.WebsiteVisibility.VISIBLE.wireValue) {
                                            com.example.data.model.WebsiteVisibility.HIDDEN.wireValue
                                        } else {
                                            com.example.data.model.WebsiteVisibility.VISIBLE.wireValue
                                        }
                                        phase2.onSaveCategory(cat.copy(websiteVisibility = nextVis)) {}
                                    }
                                )
                            }
                            AdminDestination.REPORTS -> {
                                AdminReportsScreen(
                                    catalogMetrics = phase2.metrics,
                                    paymentMetrics = phase4.metrics,
                                    orderMetrics = phase3.metrics,
                                    intelligenceState = phase5.intelligenceState
                                )
                            }
                            else -> {
                                ComingSoonModuleScreen(
                                    destination = activeDestination,
                                    onBackToDashboard = { requestNavigate(AdminDestination.OVERVIEW) }
                                )
                            }
                        }
                    }
                }
            }
        }

        if (isWideScreen) {
            mainContent()
        } else {
            ModalNavigationDrawer(
                drawerState = drawerState,
                drawerContent = {
                    ModalDrawerSheet {
                        Column(
                            modifier = Modifier
                                .fillMaxHeight()
                                .verticalScroll(rememberScrollState())
                                .padding(vertical = 12.dp)
                        ) {
                            Text(
                                text = workspace.settings.businessName,
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                            )
                            Text(
                                text = workspace.settings.gujaratiBusinessName,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp)
                            )
                            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

                            NavSection.entries.forEach { section ->
                                Text(
                                    text = section.title,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                                )
                                AdminDestination.entries.filter { it.section == section }.forEach { dest ->
                                    NavigationDrawerItem(
                                        selected = activeDestination == dest,
                                        onClick = {
                                            scope.launch { drawerState.close() }
                                            requestNavigate(dest)
                                        },
                                        icon = { Icon(dest.icon, contentDescription = null) },
                                        label = { Text(dest.label) },
                                        badge = if (!dest.isOperational) {
                                            { Text("Soon", style = MaterialTheme.typography.labelSmall) }
                                        } else null,
                                        modifier = Modifier.padding(horizontal = 10.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                            }
                        }
                    }
                },
                content = mainContent
            )
        }
    }

    pendingNavTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingNavTarget = null },
            title = { Text("Discard Unsaved Changes?") },
            text = { Text("You have unsaved edits in Business Settings. Leave without saving?") },
            confirmButton = {
                Button(onClick = {
                    isSettingsDirty = false
                    activeDestination = target
                    pendingNavTarget = null
                }) { Text("Discard") }
            },
            dismissButton = {
                TextButton(onClick = { pendingNavTarget = null }) { Text("Stay") }
            }
        )
    }

    if (showNotificationsDialog) {
        val pendingInvites = workspace.staffInvites.count { it.inviteStatus == "PENDING" }
        AlertDialog(
            onDismissRequest = { showNotificationsDialog = false },
            title = { Text("Store & Catalogue Alerts") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("• Database Sync: ${if (isOnline) "Connected" else "Offline Cache"}")
                    Text("• Live Products: ${phase2.metrics.publishedProducts} / ${phase2.metrics.totalProducts} (${phase2.metrics.draftProducts} Drafts)")
                    Text("• Low / Out of Stock: ${phase2.metrics.lowStockProducts} Low • ${phase2.metrics.outOfStockProducts} Out")
                    Text("• Payments Pending / High-Risk: ${phase4.metrics.pendingVerification} Pending • ${phase4.metrics.highRiskSubmissions} High-Risk")
                    Text("• Orders Today / Total: ${phase3.metrics.todayOrders} / ${phase3.metrics.totalOrders} (${phase3.metrics.awaitingAcceptanceOrders} To Accept, ${phase3.metrics.preparingOrders} Prep)")
                    Text("• Consent / Open Refunds: ${phase3.metrics.approvalNeededOrders} Consent • ${phase3.metrics.openRefundsCount} Refunds")
                    Text("• Unread Payment Alerts: ${phase4.paymentState.notifications.count { !it.read }}")
                    Text("• Review Flags: ${phase2.metrics.productsRequiringReview} item(s)")
                    Text("• Pending Staff Invites: $pendingInvites")
                }
            },
            confirmButton = {
                TextButton(onClick = { showNotificationsDialog = false }) { Text("Close") }
            }
        )
    }

    if (showLogoutDialog) {
        AlertDialog(
            onDismissRequest = { showLogoutDialog = false },
            title = { Text("Session Controls") },
            text = { Text("Lock the counter terminal for another staff login or sign out of the current session?") },
            confirmButton = {
                Button(onClick = {
                    showLogoutDialog = false
                    onSignOut()
                }) { Text("Sign Out") }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = {
                        showLogoutDialog = false
                        onLockOperator()
                    }) { Text("Lock Terminal") }
                    TextButton(onClick = { showLogoutDialog = false }) { Text("Cancel") }
                }
            }
        )
    }
}

@Composable
private fun GroupedSidebar(
    activeDestination: AdminDestination,
    onSelect: (AdminDestination) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .width(248.dp)
            .fillMaxHeight(),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            NavSection.entries.forEach { section ->
                Text(
                    text = section.title,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
                AdminDestination.entries.filter { it.section == section }.forEach { dest ->
                    val selected = activeDestination == dest
                    val bg = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface
                    val fg = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(bg)
                            .clickable { onSelect(dest) }
                            .padding(horizontal = 10.dp, vertical = 12.dp)
                            .testTag("sidebar_${dest.route}"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(dest.icon, contentDescription = null, tint = fg, modifier = Modifier.size(18.dp))
                        Text(
                            text = dest.label,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            color = fg,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (!dest.isOperational) {
                            Text(
                                text = "Soon",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
            }
        }
    }
}
