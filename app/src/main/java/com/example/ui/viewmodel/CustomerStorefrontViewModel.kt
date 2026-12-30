package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ai.BajrangAiCommerceEngine
import com.example.data.firebase.BajrangCustomerCommerceRepository
import com.example.data.firebase.SelectedOrderDetailStreams
import com.example.data.model.AiChatMessageItem
import com.example.data.model.AiChatRole
import com.example.data.model.AiPendingMutationConfirmation
import com.example.data.model.CartLineDraft
import com.example.data.model.CatalogProduct
import com.example.data.model.CatalogSortOption
import com.example.data.model.ConsolidatedRecipePlanResult
import com.example.data.model.CustomerCartRecord
import com.example.data.model.CustomerModeTab
import com.example.data.model.CustomerStorefrontState
import com.example.data.model.FulfilmentType
import com.example.data.model.OrderAdjustmentRecord
import com.example.data.model.OrderRecord
import com.example.data.model.OrderSubstitutionRecord
import com.example.data.model.OrderSupportCategory
import com.example.data.model.PartialCartAddReport
import com.example.data.model.PaymentIntent
import com.example.data.model.ProductType
import com.example.data.model.PublicationStatus
import com.example.data.model.RecipeDishSelection
import com.example.data.model.RecipeIngredient
import com.example.data.model.RecipeRecord
import com.example.data.model.ReorderCandidateLine
import com.example.data.model.ReorderCandidateStatus
import com.example.data.model.ReorderPreviewResult
import com.example.data.model.SaleOption
import com.example.data.model.ShoppingListItemRecord
import com.example.data.model.StorefrontLanguage
import com.example.data.model.StoredCartItem
import com.example.data.model.SupportHandoffRecord
import com.example.data.model.ValidatedCartSummary
import com.example.data.model.WebsiteVisibility
import com.example.util.CatalogSearchEngine
import com.example.util.CurrencyMath
import com.example.util.NetworkMonitor
import com.example.util.OrderValidationEngine
import com.example.util.RecipeIntelligenceEngine
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID

data class StorefrontFilterState(
    val query: String = "",
    val categoryId: String? = null,
    val productTypeFilter: ProductType? = null,
    val maxPriceRupees: String = "",
    val inStockOnly: Boolean = false,
    val unitFilter: String = "",
    val sortBy: CatalogSortOption = CatalogSortOption.DISPLAY_ORDER
)

data class CustomerCheckoutFormState(
    val fulfilmentType: FulfilmentType = FulfilmentType.PICKUP,
    val selectedZoneId: String = "",
    val selectedSlotId: String = "",
    val customerName: String = "",
    val customerMobile: String = "",
    val customerEmail: String = "",
    val deliveryAddress: String = "",
    val deliveryLandmark: String = "",
    val customerNotes: String = "",
    val idempotencyKey: String = UUID.randomUUID().toString(),
    val activeCheckoutOrderId: String? = null
)

private data class RecipePlannerInputs(
    val dishes: List<RecipeDishSelection>,
    val pantry: Map<String, Double>,
    val varietyOverrides: Map<String, String>,
    val optionOverrides: Map<String, String>,
    val rowSelectionOverrides: Map<String, Boolean>
)

class CustomerStorefrontViewModel(
    private val repository: BajrangCustomerCommerceRepository,
    private val aiEngine: BajrangAiCommerceEngine,
    private val networkMonitor: NetworkMonitor
) : ViewModel() {

    private val _storefrontState = MutableStateFlow(CustomerStorefrontState())
    val storefrontState: StateFlow<CustomerStorefrontState> = _storefrontState.asStateFlow()

    private val _preferredLanguage = MutableStateFlow(StorefrontLanguage.GU)
    val preferredLanguage: StateFlow<StorefrontLanguage> = _preferredLanguage.asStateFlow()

    private val _activeTab = MutableStateFlow(CustomerModeTab.HOME)
    val activeTab: StateFlow<CustomerModeTab> = _activeTab.asStateFlow()

    private val _filterState = MutableStateFlow(StorefrontFilterState())
    val filterState: StateFlow<StorefrontFilterState> = _filterState.asStateFlow()

    private val _selectedProductDetail = MutableStateFlow<CatalogProduct?>(null)
    val selectedProductDetail: StateFlow<CatalogProduct?> = _selectedProductDetail.asStateFlow()

    private val _checkoutForm = MutableStateFlow(CustomerCheckoutFormState())
    val checkoutForm: StateFlow<CustomerCheckoutFormState> = _checkoutForm.asStateFlow()

    private val _selectedOrderId = MutableStateFlow<String?>(null)
    val selectedOrderId: StateFlow<String?> = _selectedOrderId.asStateFlow()

    private val _selectedOrderDetails = MutableStateFlow(SelectedOrderDetailStreams())
    val selectedOrderDetails: StateFlow<SelectedOrderDetailStreams> = _selectedOrderDetails.asStateFlow()

    private val _selectedDishes = MutableStateFlow<List<RecipeDishSelection>>(emptyList())
    val selectedDishes: StateFlow<List<RecipeDishSelection>> = _selectedDishes.asStateFlow()

    private val _pantryQuantities = MutableStateFlow<Map<String, Double>>(emptyMap())
    val pantryQuantities: StateFlow<Map<String, Double>> = _pantryQuantities.asStateFlow()

    private val _varietyOverrides = MutableStateFlow<Map<String, String>>(emptyMap())
    val varietyOverrides: StateFlow<Map<String, String>> = _varietyOverrides.asStateFlow()

    private val _saleOptionOverrides = MutableStateFlow<Map<String, String>>(emptyMap())
    val saleOptionOverrides: StateFlow<Map<String, String>> = _saleOptionOverrides.asStateFlow()

    private val _rowSelectionOverrides = MutableStateFlow<Map<String, Boolean>>(emptyMap())
    val rowSelectionOverrides: StateFlow<Map<String, Boolean>> = _rowSelectionOverrides.asStateFlow()

    private val _customRecipes = MutableStateFlow<List<RecipeRecord>>(emptyList())
    val customRecipes: StateFlow<List<RecipeRecord>> = _customRecipes.asStateFlow()

    private val _chatMessages = MutableStateFlow<List<AiChatMessageItem>>(emptyList())
    val chatMessages: StateFlow<List<AiChatMessageItem>> = _chatMessages.asStateFlow()

    private val _isAiThinking = MutableStateFlow(false)
    val isAiThinking: StateFlow<Boolean> = _isAiThinking.asStateFlow()

    private val _isMutating = MutableStateFlow(false)
    val isMutating: StateFlow<Boolean> = _isMutating.asStateFlow()

    private val _actionMessage = MutableStateFlow<String?>(null)
    val actionMessage: StateFlow<String?> = _actionMessage.asStateFlow()

    private val _lastCartAddReport = MutableStateFlow<PartialCartAddReport?>(null)
    val lastCartAddReport: StateFlow<PartialCartAddReport?> = _lastCartAddReport.asStateFlow()

    private val _reorderPreview = MutableStateFlow<ReorderPreviewResult?>(null)
    val reorderPreview: StateFlow<ReorderPreviewResult?> = _reorderPreview.asStateFlow()

    private val _isLoadingReorder = MutableStateFlow(false)
    val isLoadingReorder: StateFlow<Boolean> = _isLoadingReorder.asStateFlow()

    val isOnline: StateFlow<Boolean> = networkMonitor.observeIsOnline()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    private var storefrontJob: Job? = null
    private var orderDetailJob: Job? = null
    private var boundBusinessId: String = ""
    private var boundCustomerUid: String = ""
    private var languageSyncedFromCart = false
    private val conversationId = "conv_${UUID.randomUUID().toString().replace("-", "").take(14)}"

    val visibleCatalogProducts: StateFlow<List<CatalogProduct>> = _storefrontState
        .combine(_filterState) { state, flt ->
            filterStorefrontProducts(state, flt)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val searchSuggestions: StateFlow<List<CatalogSearchEngine.SearchSuggestionItem>> = combine(
        _storefrontState,
        _filterState,
        _preferredLanguage
    ) { state, flt, lang ->
        CatalogSearchEngine.buildLiveSearchSuggestions(
            products = state.products,
            query = flt.query,
            languageCode = lang.code,
            customAliases = state.aiSettings.customAliases,
            maxCount = 8
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val validatedCart: StateFlow<ValidatedCartSummary> = combine(_storefrontState, _checkoutForm) { st, ck ->
        val productsById = st.products.associateBy { it.id }
        val lines = st.cart.items.mapNotNull { item ->
            val p = productsById[item.productId] ?: return@mapNotNull null
            val o = p.saleOptions.firstOrNull { it.id == item.saleOptionId && it.active }
                ?: p.defaultSaleOption
                ?: return@mapNotNull null
            CartLineDraft(product = p, saleOption = o, quantity = item.quantity)
        }
        val zone = st.deliveryZones.firstOrNull { it.id == ck.selectedZoneId }
        val slot = st.fulfilmentSlots.firstOrNull { it.id == ck.selectedSlotId }
        OrderValidationEngine.validateCart(
            lines = lines,
            settings = st.orderSettings,
            fulfilmentType = ck.fulfilmentType,
            selectedZone = zone,
            selectedSlot = slot,
            customerName = ck.customerName,
            customerMobile = ck.customerMobile,
            deliveryAddress = ck.deliveryAddress,
            minimumCartValuePaise = st.aiSettings.minimumCartValuePaise
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ValidatedCartSummary())

    private val recipePlannerInputs: StateFlow<RecipePlannerInputs> = combine(
        _selectedDishes,
        _pantryQuantities,
        _varietyOverrides,
        _saleOptionOverrides,
        _rowSelectionOverrides
    ) { dishes, pantry, varieties, options, rowSel ->
        RecipePlannerInputs(dishes, pantry, varieties, options, rowSel)
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        RecipePlannerInputs(emptyList(), emptyMap(), emptyMap(), emptyMap(), emptyMap())
    )

    val consolidatedRecipePlan: StateFlow<ConsolidatedRecipePlanResult> = combine(
        _storefrontState,
        recipePlannerInputs
    ) { st, inputs ->
        RecipeIntelligenceEngine.buildConsolidatedPlan(
            selections = inputs.dishes,
            catalogProducts = st.products,
            pantryQuantities = inputs.pantry,
            selectedVarietyOverrides = inputs.varietyOverrides,
            selectedSaleOptionOverrides = inputs.optionOverrides,
            rowSelectionOverrides = inputs.rowSelectionOverrides,
            customAliases = st.aiSettings.customAliases
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        ConsolidatedRecipePlanResult(
            dishes = emptyList(),
            rows = emptyList(),
            estimatedTotalPaise = 0L,
            purchasableCount = 0,
            outOfStockCount = 0,
            notSoldCount = 0,
            needsConfirmationCount = 0,
            hasUnverifiedRecipe = false
        )
    )

    fun bindStorefront(
        businessId: String,
        customerUid: String,
        defaultName: String = "",
        defaultEmail: String = ""
    ) {
        if (businessId.isBlank() || (boundBusinessId == businessId && boundCustomerUid == customerUid)) return
        boundBusinessId = businessId
        boundCustomerUid = customerUid
        languageSyncedFromCart = false

        val currentCk = _checkoutForm.value
        _checkoutForm.value = currentCk.copy(
            customerName = currentCk.customerName.ifBlank { defaultName },
            customerEmail = currentCk.customerEmail.ifBlank { defaultEmail }
        )

        storefrontJob?.cancel()
        storefrontJob = viewModelScope.launch {
            repository.observeCustomerStorefront(businessId, customerUid)
                .catch { e ->
                    if (e is CancellationException) throw e
                    Log.e("CustomerStorefrontVM", "Storefront stream error", e)
                    _storefrontState.value = _storefrontState.value.copy(isLoading = false, errorMessage = e.localizedMessage)
                }
                .collect { next ->
                    _storefrontState.value = next
                    if (!languageSyncedFromCart) {
                        val savedLang = next.preferences.preferredLanguage.ifBlank { next.cart.preferredLanguage }
                        if (savedLang.isNotBlank()) {
                            languageSyncedFromCart = true
                            _preferredLanguage.value = StorefrontLanguage.fromCode(savedLang)
                        }
                    }
                    // Hydrate blank checkout contact fields from saved customer preferences
                    val pref = next.preferences
                    val currentForm = _checkoutForm.value
                    if (currentForm.customerName.isBlank() && pref.savedCustomerName.isNotBlank() ||
                        currentForm.customerMobile.isBlank() && pref.savedCustomerMobile.isNotBlank() ||
                        currentForm.deliveryAddress.isBlank() && pref.savedDefaultAddress.isNotBlank()
                    ) {
                        _checkoutForm.value = currentForm.copy(
                            customerName = currentForm.customerName.ifBlank { pref.savedCustomerName },
                            customerMobile = currentForm.customerMobile.ifBlank { pref.savedCustomerMobile },
                            deliveryAddress = currentForm.deliveryAddress.ifBlank { pref.savedDefaultAddress }
                        )
                    }
                    if (_chatMessages.value.isEmpty() && !next.isLoading) {
                        val lang = _preferredLanguage.value
                        val greeting = when (lang) {
                            StorefrontLanguage.GU -> next.aiSettings.greetingGu
                            StorefrontLanguage.HI -> next.aiSettings.greetingHi
                            StorefrontLanguage.EN -> next.aiSettings.greetingEn
                        }
                        _chatMessages.value = listOf(
                            AiChatMessageItem(
                                id = "greeting_init",
                                role = AiChatRole.ASSISTANT,
                                text = greeting,
                                languageCode = lang.code
                            )
                        )
                    }
                    // Pre-select first active slot if empty
                    val ck = _checkoutForm.value
                    if (ck.selectedSlotId.isBlank() && next.fulfilmentSlots.isNotEmpty()) {
                        val firstSlot = next.fulfilmentSlots.firstOrNull {
                            it.active && it.fulfilmentTypeEnum == ck.fulfilmentType && it.remainingCapacity > 0
                        }
                        if (firstSlot != null) {
                            _checkoutForm.value = ck.copy(selectedSlotId = firstSlot.id)
                        }
                    }
                    // Refresh selected product detail live
                    _selectedProductDetail.value?.let { currentProd ->
                        _selectedProductDetail.value = next.products.firstOrNull { it.id == currentProd.id } ?: currentProd
                    }
                }
        }
    }

    fun setLanguage(lang: StorefrontLanguage) {
        _preferredLanguage.value = lang
        val st = _storefrontState.value
        if (boundBusinessId.isNotBlank() && boundCustomerUid.isNotBlank()) {
            viewModelScope.launch {
                repository.saveSharedCart(boundBusinessId, st.cart.items, lang)
                repository.saveCustomerPreferences(
                    boundBusinessId,
                    st.preferences.copy(preferredLanguage = lang.code)
                )
            }
        }
    }

    fun setActiveTab(tab: CustomerModeTab) {
        _activeTab.value = tab
    }

    fun updateFilter(transform: (StorefrontFilterState) -> StorefrontFilterState) {
        _filterState.value = transform(_filterState.value)
    }

    fun resetFilters() {
        _filterState.value = StorefrontFilterState()
    }

    fun openProductDetail(product: CatalogProduct?) {
        _selectedProductDetail.value = product
        if (product != null && boundBusinessId.isNotBlank()) {
            viewModelScope.launch {
                repository.logStorefrontAnalytics(boundBusinessId, "PRODUCT_VIEW", product.nameEn, _preferredLanguage.value)
            }
        }
    }

    fun clearActionMessage() {
        _actionMessage.value = null
    }

    fun clearCartAddReport() {
        _lastCartAddReport.value = null
    }

    // =========================================================================
    // SINGLE SHARED CART (Storefront + AI + Recipe all update carts/{uid})
    // =========================================================================

    fun addProductToSharedCart(
        product: CatalogProduct,
        saleOption: SaleOption,
        quantity: Double = saleOption.minimumSaleQty.coerceAtLeast(saleOption.quantityStep.coerceAtLeast(0.25)),
        addedVia: String = "STOREFRONT",
        sourceRecipeName: String = ""
    ) {
        if (boundBusinessId.isBlank()) return
        viewModelScope.launch {
            _isMutating.value = true
            val res = repository.addBatchItemsToSharedCart(
                businessId = boundBusinessId,
                currentCart = _storefrontState.value.cart,
                additions = listOf(Triple(product, saleOption, quantity)),
                addedVia = addedVia,
                sourceRecipeName = sourceRecipeName,
                preferredLanguage = _preferredLanguage.value
            )
            _isMutating.value = false
            res.onSuccess { report ->
                if (report.addedItems.isNotEmpty()) {
                    _actionMessage.value = when (_preferredLanguage.value) {
                        StorefrontLanguage.GU -> "${product.nameGu.ifBlank { product.nameEn }} કાર્ટમાં ઉમેરાયું"
                        StorefrontLanguage.HI -> "${product.nameHi.ifBlank { product.nameEn }} कार्ट में जोड़ा गया"
                        StorefrontLanguage.EN -> "Added ${product.nameEn} (${saleOption.optionName}) to cart."
                    }
                    repository.logStorefrontAnalytics(boundBusinessId, "CART_ADD_$addedVia", product.nameEn, _preferredLanguage.value)
                } else if (report.skippedItems.isNotEmpty()) {
                    _actionMessage.value = "${report.skippedItems.first().first}: ${report.skippedItems.first().second}"
                }
            }.onFailure { err ->
                _actionMessage.value = err.localizedMessage ?: "Failed to update cart."
            }
        }
    }

    fun setSharedCartQuantity(productId: String, saleOptionId: String, newQty: Double) {
        if (boundBusinessId.isBlank()) return
        val currentItems = _storefrontState.value.cart.items
        val nextItems = if (newQty <= 0.0) {
            currentItems.filterNot { it.productId == productId && it.saleOptionId == saleOptionId }
        } else {
            currentItems.map { item ->
                if (item.productId == productId && item.saleOptionId == saleOptionId) {
                    item.copy(quantity = newQty)
                } else item
            }
        }
        viewModelScope.launch {
            repository.saveSharedCart(boundBusinessId, nextItems, _preferredLanguage.value)
                .onFailure { _actionMessage.value = it.localizedMessage ?: "Could not update quantity." }
        }
    }

    fun clearSharedCart() {
        if (boundBusinessId.isBlank()) return
        viewModelScope.launch {
            repository.saveSharedCart(boundBusinessId, emptyList(), _preferredLanguage.value)
                .onSuccess { _actionMessage.value = "Shared shopping cart cleared." }
                .onFailure { _actionMessage.value = it.localizedMessage ?: "Failed to clear cart." }
        }
    }

    // =========================================================================
    // CHECKOUT, STATIC UPI QR PAYMENT & ORDER TRACKING
    // =========================================================================

    fun updateCheckoutForm(transform: (CustomerCheckoutFormState) -> CustomerCheckoutFormState) {
        _checkoutForm.value = transform(_checkoutForm.value)
    }

    fun placeCustomerOrder() {
        val st = _storefrontState.value
        val ck = _checkoutForm.value
        val summary = validatedCart.value
        if (!summary.isValid) {
            _actionMessage.value = summary.validationErrors.firstOrNull() ?: "Please complete required checkout fields."
            return
        }
        val zone = st.deliveryZones.firstOrNull { it.id == ck.selectedZoneId }
        val slot = st.fulfilmentSlots.firstOrNull { it.id == ck.selectedSlotId }

        viewModelScope.launch {
            _isMutating.value = true
            val res = repository.placeCustomerCheckoutOrder(
                businessId = boundBusinessId,
                cartSummary = summary,
                fulfilmentType = ck.fulfilmentType,
                selectedZone = zone,
                selectedSlot = slot,
                customerName = ck.customerName,
                customerMobile = ck.customerMobile,
                customerEmail = ck.customerEmail,
                deliveryAddress = ck.deliveryAddress,
                deliveryLandmark = ck.deliveryLandmark,
                customerNotes = ck.customerNotes,
                paymentConfig = st.publicPaymentConfig,
                preferredLanguage = _preferredLanguage.value,
                idempotencyKey = ck.idempotencyKey
            )
            _isMutating.value = false
            res.onSuccess { placed ->
                _checkoutForm.value = ck.copy(
                    idempotencyKey = UUID.randomUUID().toString(),
                    activeCheckoutOrderId = placed.order.id
                )
                repository.saveCustomerPreferences(
                    boundBusinessId,
                    st.preferences.copy(
                        preferredLanguage = _preferredLanguage.value.code,
                        savedCustomerName = ck.customerName.trim(),
                        savedCustomerMobile = ck.customerMobile.filter { it.isDigit() }.takeLast(10),
                        savedDefaultAddress = ck.deliveryAddress.trim().ifBlank { st.preferences.savedDefaultAddress }
                    )
                )
                selectOrderForTracking(placed.order.id)
                _actionMessage.value = when (_preferredLanguage.value) {
                    StorefrontLanguage.GU -> "ઓર્ડર ${placed.order.orderNumber} બુક થયો. હવે UPI QR થી ચુકવણી કરીને સ્ક્રીનશોટ અપલોડ કરો."
                    StorefrontLanguage.HI -> "ऑर्डर ${placed.order.orderNumber} बन गया है। अब UPI QR से भुगतान करके स्क्रीनशॉट अपलोड करें।"
                    StorefrontLanguage.EN -> "Order ${placed.order.orderNumber} placed. Pay via official UPI QR and upload screenshot for merchant verification."
                }
            }.onFailure { err ->
                _actionMessage.value = err.localizedMessage ?: "Checkout failed."
            }
        }
    }

    fun submitUpiPaymentEvidence(
        order: OrderRecord,
        intent: PaymentIntent,
        claimedPayerName: String,
        claimedUtr: String,
        claimedAmountPaise: Long,
        originalFilename: String,
        rawBytes: ByteArray,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isMutating.value = true
            val res = repository.submitCustomerPaymentEvidence(
                businessId = boundBusinessId,
                order = order,
                intent = intent,
                claimedPayerName = claimedPayerName,
                claimedUtrReference = claimedUtr,
                claimedAmountPaise = claimedAmountPaise,
                originalFilename = originalFilename,
                rawBytes = rawBytes
            )
            _isMutating.value = false
            res.onSuccess {
                _actionMessage.value = when (_preferredLanguage.value) {
                    StorefrontLanguage.GU -> "ચુકવણી પુરાવો મોકલાયો છે (PAYMENT_REVIEW). દુકાનદારની ચકાસણી બાદ ઓર્ડર કન્ફર્મ થશે."
                    StorefrontLanguage.HI -> "भुगतान प्रमाण भेजा गया है (PAYMENT_REVIEW)। व्यापारी की पुष्टि के बाद ऑर्डर कन्फर्म होगा।"
                    StorefrontLanguage.EN -> "Screenshot submitted for ${order.orderNumber}. Status is PAYMENT_REVIEW until BAJRANG VEGETABLE verifies merchant records."
                }
                onDone()
            }.onFailure { err ->
                _actionMessage.value = err.localizedMessage ?: "Evidence upload failed."
            }
        }
    }

    fun selectOrderForTracking(orderId: String?) {
        _selectedOrderId.value = orderId
        orderDetailJob?.cancel()
        if (orderId.isNullOrBlank() || boundBusinessId.isBlank()) {
            _selectedOrderDetails.value = SelectedOrderDetailStreams()
            return
        }
        orderDetailJob = viewModelScope.launch {
            repository.observeCustomerOrderDetails(boundBusinessId, orderId)
                .catch { e ->
                    if (e is CancellationException) throw e
                    Log.e("CustomerStorefrontVM", "Order tracking stream failed", e)
                }
                .collect { _selectedOrderDetails.value = it }
        }
    }

    fun respondToOrderConsent(
        order: OrderRecord,
        substitution: OrderSubstitutionRecord?,
        adjustment: OrderAdjustmentRecord?,
        approved: Boolean
    ) {
        viewModelScope.launch {
            _isMutating.value = true
            val res = repository.respondToCustomerConsent(boundBusinessId, order, substitution, adjustment, approved)
            _isMutating.value = false
            res.onSuccess {
                _actionMessage.value = if (approved) "Consent confirmed." else "Change declined."
            }.onFailure { err ->
                _actionMessage.value = err.localizedMessage ?: "Could not submit decision."
            }
        }
    }

    // =========================================================================
    // OPTION 3: RECIPE INTELLIGENCE & MULTI-DISH MEAL PLANNER
    // =========================================================================

    fun addDishToPlanner(recipe: RecipeRecord, servings: Int = recipe.baseServings) {
        val current = _selectedDishes.value.toMutableList()
        val idx = current.indexOfFirst { it.recipe.id == recipe.id }
        val clamped = servings.coerceIn(recipe.minPeople.coerceAtLeast(1), recipe.maxPeople.coerceAtLeast(50))
        if (idx >= 0) {
            current[idx] = current[idx].copy(servings = clamped)
        } else {
            current += RecipeDishSelection(recipe, clamped)
        }
        _selectedDishes.value = current
        if (boundBusinessId.isNotBlank()) {
            viewModelScope.launch {
                repository.logStorefrontAnalytics(boundBusinessId, "RECIPE_PLANNED", "${recipe.recipeNameEn} ($clamped)", _preferredLanguage.value)
            }
        }
    }

    fun updateDishServings(recipeId: String, newServings: Int) {
        _selectedDishes.value = _selectedDishes.value.map { sel ->
            if (sel.recipe.id == recipeId) {
                sel.copy(servings = newServings.coerceIn(1, 50))
            } else sel
        }
    }

    fun removeDishFromPlanner(recipeId: String) {
        _selectedDishes.value = _selectedDishes.value.filterNot { it.recipe.id == recipeId }
    }

    fun clearRecipePlanner() {
        _selectedDishes.value = emptyList()
        _pantryQuantities.value = emptyMap()
        _varietyOverrides.value = emptyMap()
        _saleOptionOverrides.value = emptyMap()
        _rowSelectionOverrides.value = emptyMap()
    }

    fun setPantryQuantity(rowKey: String, homeQty: Double) {
        val next = _pantryQuantities.value.toMutableMap()
        if (homeQty <= 0.0) next.remove(rowKey) else next[rowKey] = homeQty
        _pantryQuantities.value = next
    }

    fun selectIngredientVariety(rowKey: String, productId: String) {
        _varietyOverrides.value = _varietyOverrides.value + (rowKey to productId)
    }

    fun selectIngredientSaleOption(rowKey: String, saleOptionId: String) {
        _saleOptionOverrides.value = _saleOptionOverrides.value + (rowKey to saleOptionId)
    }

    fun toggleIngredientRowSelection(rowKey: String, selected: Boolean) {
        _rowSelectionOverrides.value = _rowSelectionOverrides.value + (rowKey to selected)
    }

    fun createAndSelectCustomAiRecipe(
        title: String,
        servings: Int,
        ingredientsLinesText: String
    ) {
        val parsedIngredients = ingredientsLinesText.lines()
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .mapIndexed { index, line ->
                val parts = line.split(",").map { it.trim() }
                val name = parts.getOrNull(0).orEmpty().ifBlank { line }
                val qty = parts.getOrNull(1)?.toDoubleOrNull() ?: 250.0
                val unit = parts.getOrNull(2).orEmpty().ifBlank { "g" }
                RecipeIngredient(
                    id = "custom_ing_$index",
                    ingredientNameEn = name,
                    ingredientNameGu = name,
                    ingredientNameHi = name,
                    baseQuantity = qty,
                    unit = unit
                )
            }
            .ifEmpty {
                listOf(
                    RecipeIngredient("custom_1", "Potato", "બટાકા", "आलू", 250.0, "g"),
                    RecipeIngredient("custom_2", "Tomato", "ટમેટા", "टमाटर", 200.0, "g")
                )
            }

        val unverified = RecipeIntelligenceEngine.createUnverifiedAiRecipe(
            titleEn = title.ifBlank { "Custom Meal" },
            titleGu = title.ifBlank { "કસ્ટમ વાનગી" },
            titleHi = title.ifBlank { "कस्टम रेसिपी" },
            baseServings = servings,
            ingredients = parsedIngredients,
            instructionsEn = "Generated custom dish plan (Unverified). Review quantities and live store stock before adding to cart."
        )
        _customRecipes.value = listOf(unverified) + _customRecipes.value
        addDishToPlanner(unverified, servings)
    }

    fun addConsolidatedRecipeToSharedCart() {
        val plan = consolidatedRecipePlan.value
        val additions = plan.rows.mapNotNull { row ->
            if (row.selectedForCart && row.matchedProduct != null && row.selectedSaleOption != null && row.packCount > 0.0) {
                Triple(row.matchedProduct, row.selectedSaleOption, row.packCount)
            } else null
        }
        if (additions.isEmpty()) {
            _actionMessage.value = "No available in-stock ingredients selected to add."
            return
        }
        val recipeLabel = plan.dishes.joinToString(" + ") { "${it.recipe.recipeNameEn} (${it.servings})" }
        viewModelScope.launch {
            _isMutating.value = true
            val res = repository.addBatchItemsToSharedCart(
                businessId = boundBusinessId,
                currentCart = _storefrontState.value.cart,
                additions = additions,
                addedVia = "RECIPE_PLANNER",
                sourceRecipeName = recipeLabel,
                preferredLanguage = _preferredLanguage.value
            )
            _isMutating.value = false
            res.onSuccess { report ->
                _lastCartAddReport.value = report
                _actionMessage.value = "Added ${report.addedItems.size} ingredient(s) to shared cart."
                repository.logStorefrontAnalytics(boundBusinessId, "CART_ADD_RECIPE", recipeLabel, _preferredLanguage.value)
            }.onFailure { err ->
                _actionMessage.value = err.localizedMessage ?: "Failed to add recipe items to cart."
            }
        }
    }

    fun saveCurrentRecipePlan(customTitle: String = "") {
        val plan = consolidatedRecipePlan.value
        if (plan.dishes.isEmpty() || boundBusinessId.isBlank()) return
        val dishNames = plan.dishes.map { it.recipe.localizedName(_preferredLanguage.value) }
        val servingsSummary = plan.dishes.joinToString(" • ") { "${it.recipe.recipeNameEn}: ${it.servings} people" }
        val title = customTitle.trim().ifBlank { dishNames.joinToString(" + ") }
        viewModelScope.launch {
            _isMutating.value = true
            val res = repository.saveCustomerRecipePlan(
                businessId = boundBusinessId,
                title = title,
                dishNames = dishNames,
                totalServingsSummary = servingsSummary,
                estimatedTotalPaise = plan.estimatedTotalPaise,
                language = _preferredLanguage.value
            )
            _isMutating.value = false
            res.onSuccess {
                _actionMessage.value = "Saved meal plan '$title'."
            }.onFailure { err ->
                _actionMessage.value = err.localizedMessage ?: "Could not save recipe plan."
            }
        }
    }

    // =========================================================================
    // OPTION 2: MULTILINGUAL AI SHOPPING ASSISTANT
    // =========================================================================

    fun sendAiMessage(userPrompt: String) {
        val clean = userPrompt.trim()
        if (clean.isEmpty() || _isAiThinking.value) return
        val st = _storefrontState.value
        val lang = _preferredLanguage.value

        val userMsg = AiChatMessageItem(
            id = UUID.randomUUID().toString(),
            role = AiChatRole.USER,
            text = clean,
            languageCode = lang.code
        )
        _chatMessages.value = _chatMessages.value + userMsg

        viewModelScope.launch {
            _isAiThinking.value = true
            val reply = aiEngine.processCustomerMessage(
                userMessage = clean,
                preferredLanguage = lang,
                storeInfo = st.storeInfo,
                aiSettings = st.aiSettings,
                categories = st.categories,
                products = st.products,
                recipes = st.recipes + _customRecipes.value,
                currentCart = st.cart,
                customerOrders = st.myOrders
            )
            _chatMessages.value = _chatMessages.value + reply
            _isAiThinking.value = false

            if (boundBusinessId.isNotBlank()) {
                repository.logAiConversationTurn(
                    businessId = boundBusinessId,
                    conversationId = conversationId,
                    language = lang,
                    lastUserPrompt = clean,
                    lastAssistantSummary = reply.text,
                    executedTools = reply.executedTools,
                    messageCount = _chatMessages.value.size,
                    handoffRequested = reply.supportHandoffOffered
                )
                repository.logStorefrontAnalytics(boundBusinessId, "AI_QUERY", clean.take(120), lang)
            }
        }
    }

    fun confirmPendingAiMutation(messageId: String, confirmation: AiPendingMutationConfirmation) {
        if (boundBusinessId.isBlank()) return
        viewModelScope.launch {
            _isMutating.value = true
            when (confirmation.targetAction) {
                "ADD_TO_CART" -> {
                    val res = repository.addBatchItemsToSharedCart(
                        businessId = boundBusinessId,
                        currentCart = _storefrontState.value.cart,
                        additions = confirmation.itemsToAdd,
                        addedVia = "AI_ASSISTANT",
                        preferredLanguage = _preferredLanguage.value
                    )
                    res.onSuccess { report ->
                        _lastCartAddReport.value = report
                        _actionMessage.value = "Confirmed: ${report.addedItems.size} item(s) updated in shared cart."
                        repository.logStorefrontAnalytics(boundBusinessId, "CART_ADD_AI", confirmation.summaryText, _preferredLanguage.value)
                    }.onFailure { err ->
                        _actionMessage.value = err.localizedMessage ?: "Cart action failed."
                    }
                }
                "REMOVE_FROM_CART" -> {
                    val removeIds = confirmation.itemsToAdd.map { it.first.id }.toSet()
                    val kept = _storefrontState.value.cart.items.filterNot { removeIds.contains(it.productId) }
                    repository.saveSharedCart(boundBusinessId, kept, _preferredLanguage.value)
                        .onSuccess { _actionMessage.value = "Removed item from cart." }
                        .onFailure { _actionMessage.value = it.localizedMessage ?: "Failed to remove item." }
                }
                "CLEAR_CART" -> {
                    repository.saveSharedCart(boundBusinessId, emptyList(), _preferredLanguage.value)
                        .onSuccess { _actionMessage.value = "Shared cart cleared." }
                        .onFailure { _actionMessage.value = it.localizedMessage ?: "Failed to clear cart." }
                }
                "OPEN_CHECKOUT" -> {
                    _activeTab.value = CustomerModeTab.CART
                    _actionMessage.value = when (_preferredLanguage.value) {
                        StorefrontLanguage.GU -> "ચેકઆઉટ માટે કાર્ટ ખોલ્યું છે. વિગતો ચકાસી ઓર્ડર આપો."
                        StorefrontLanguage.HI -> "चेकआउट के लिए कार्ट खोला गया है। विवरण जांचें।"
                        StorefrontLanguage.EN -> "Opened Cart & Checkout. Review your items and place order."
                    }
                }
            }
            _chatMessages.value = _chatMessages.value.map { msg ->
                if (msg.id == messageId) msg.copy(pendingConfirmation = null) else msg
            }
            _isMutating.value = false
        }
    }

    // =========================================================================
    // PHASE 6: PERSISTENT SHOPPING LIST & REORDER WITH LIVE REVALIDATION
    // =========================================================================

    fun addShoppingListEntry(
        noteText: String,
        matchedProduct: CatalogProduct? = null,
        preferredQty: Double = 1.0
    ) {
        if (boundBusinessId.isBlank()) return
        val clean = noteText.trim()
        if (clean.isBlank() && matchedProduct == null) return
        val st = _storefrontState.value
        val matchedOpt = matchedProduct?.defaultSaleOption
        val entry = ShoppingListItemRecord(
            id = "sli_${UUID.randomUUID().toString().replace("-", "").take(10)}",
            noteText = clean.ifBlank { matchedProduct?.nameEn.orEmpty() },
            matchedProductId = matchedProduct?.id.orEmpty(),
            preferredSaleOptionId = matchedOpt?.id.orEmpty(),
            preferredQuantity = preferredQty.coerceAtLeast(0.25),
            checked = false,
            addedAtMs = System.currentTimeMillis()
        )
        val updatedPrefs = st.preferences.copy(
            preferredLanguage = _preferredLanguage.value.code,
            shoppingListItems = listOf(entry) + st.preferences.shoppingListItems.take(99)
        )
        viewModelScope.launch {
            repository.saveCustomerPreferences(boundBusinessId, updatedPrefs)
                .onFailure { _actionMessage.value = it.localizedMessage ?: "Failed to save shopping list." }
        }
    }

    fun toggleShoppingListEntry(itemId: String) {
        if (boundBusinessId.isBlank()) return
        val st = _storefrontState.value
        val updated = st.preferences.shoppingListItems.map {
            if (it.id == itemId) it.copy(checked = !it.checked) else it
        }
        viewModelScope.launch {
            repository.saveCustomerPreferences(boundBusinessId, st.preferences.copy(shoppingListItems = updated))
        }
    }

    fun removeShoppingListEntry(itemId: String) {
        if (boundBusinessId.isBlank()) return
        val st = _storefrontState.value
        val updated = st.preferences.shoppingListItems.filterNot { it.id == itemId }
        viewModelScope.launch {
            repository.saveCustomerPreferences(boundBusinessId, st.preferences.copy(shoppingListItems = updated))
        }
    }

    fun addAvailableShoppingListToCart() {
        if (boundBusinessId.isBlank()) return
        val st = _storefrontState.value
        val byId = st.products.associateBy { it.id }
        val additions = mutableListOf<Triple<CatalogProduct, SaleOption, Double>>()
        st.preferences.shoppingListItems.filter { !it.checked }.forEach { entry ->
            val prod = byId[entry.matchedProductId]
                ?: st.products.firstOrNull { CatalogSearchEngine.matchesQuery(it, entry.noteText) }
            val opt = prod?.saleOptions?.firstOrNull { it.id == entry.preferredSaleOptionId && it.active }
                ?: prod?.defaultSaleOption
            if (prod != null && opt != null &&
                prod.active && prod.publicationStatusEnum == PublicationStatus.PUBLISHED &&
                OrderValidationEngine.effectiveOptionPricePaise(opt) > 0L &&
                !(prod.trackInventory && !prod.allowBackorder && prod.availableQuantity <= 0.0)
            ) {
                additions += Triple(prod, opt, entry.preferredQuantity.coerceAtLeast(opt.minimumSaleQty))
            }
        }
        if (additions.isEmpty()) {
            _actionMessage.value = "No active in-stock products matched unchecked shopping list entries."
            return
        }
        viewModelScope.launch {
            _isMutating.value = true
            val res = repository.addBatchItemsToSharedCart(
                businessId = boundBusinessId,
                currentCart = st.cart,
                additions = additions,
                addedVia = "SHOPPING_LIST",
                preferredLanguage = _preferredLanguage.value
            )
            _isMutating.value = false
            res.onSuccess { report ->
                _lastCartAddReport.value = report
                _actionMessage.value = "Added ${report.addedItems.size} item(s) from Shopping List to cart."
            }.onFailure {
                _actionMessage.value = it.localizedMessage ?: "Could not move items to cart."
            }
        }
    }

    fun requestReorderPreview(order: OrderRecord) {
        if (boundBusinessId.isBlank() || _isLoadingReorder.value) return
        viewModelScope.launch {
            _isLoadingReorder.value = true
            val res = repository.fetchOrderItemsOnce(boundBusinessId, order.id)
            _isLoadingReorder.value = false
            res.onSuccess { pastItems ->
                _reorderPreview.value = OrderValidationEngine.buildReorderPreview(
                    sourceOrder = order,
                    pastItems = pastItems,
                    liveProducts = _storefrontState.value.products
                )
            }.onFailure { err ->
                _actionMessage.value = err.localizedMessage ?: "Could not inspect past order items."
            }
        }
    }

    fun dismissReorderPreview() {
        _reorderPreview.value = null
    }

    fun confirmReorderLines(lines: List<ReorderCandidateLine>) {
        if (boundBusinessId.isBlank()) return
        val additions = lines.mapNotNull { line ->
            if ((line.status == ReorderCandidateStatus.AVAILABLE || line.status == ReorderCandidateStatus.PRICE_CHANGED) &&
                line.liveProduct != null && line.liveSaleOption != null
            ) {
                Triple(line.liveProduct, line.liveSaleOption, line.quantity)
            } else null
        }
        if (additions.isEmpty()) {
            _actionMessage.value = "No available items in this past order to add."
            _reorderPreview.value = null
            return
        }
        viewModelScope.launch {
            _isMutating.value = true
            val res = repository.addBatchItemsToSharedCart(
                businessId = boundBusinessId,
                currentCart = _storefrontState.value.cart,
                additions = additions,
                addedVia = "REORDER",
                preferredLanguage = _preferredLanguage.value
            )
            _isMutating.value = false
            _reorderPreview.value = null
            res.onSuccess { report ->
                _lastCartAddReport.value = report
                _activeTab.value = CustomerModeTab.CART
                _actionMessage.value = when (_preferredLanguage.value) {
                    StorefrontLanguage.GU -> "${report.addedItems.size} વસ્તુઓ લાઈવ ભાવ સાથે કાર્ટમાં ઉમેરાઈ."
                    StorefrontLanguage.HI -> "${report.addedItems.size} आइटम लाइव कीमतों के साथ कार्ट में जोड़े गए।"
                    StorefrontLanguage.EN -> "Added ${report.addedItems.size} item(s) at live store prices to cart."
                }
            }.onFailure {
                _actionMessage.value = it.localizedMessage ?: "Reorder failed."
            }
        }
    }

    fun submitOrderSupportTicket(
        order: OrderRecord?,
        category: OrderSupportCategory,
        summary: String,
        customerName: String,
        customerMobile: String,
        onDone: () -> Unit = {}
    ) {
        if (boundBusinessId.isBlank() || summary.isBlank()) return
        viewModelScope.launch {
            _isMutating.value = true
            val res = repository.createSupportHandoff(
                businessId = boundBusinessId,
                customerName = customerName.ifBlank { order?.customerName ?: _checkoutForm.value.customerName },
                customerMobile = customerMobile.ifBlank { order?.customerMobile ?: _checkoutForm.value.customerMobile },
                language = _preferredLanguage.value,
                issueSummary = summary.trim(),
                conversationSnippet = order?.let { "Order ${it.orderNumber} • Status: ${it.orderStatusEnum.label}" }.orEmpty(),
                orderId = order?.id.orEmpty(),
                orderNumber = order?.orderNumber.orEmpty(),
                category = category
            )
            _isMutating.value = false
            res.onSuccess {
                _actionMessage.value = when (_preferredLanguage.value) {
                    StorefrontLanguage.GU -> "તમારી ઓર્ડર સહાય વિનંતી બજરંગ વેજીટેબલ સ્ટાફને મોકલી છે."
                    StorefrontLanguage.HI -> "आपका सहायता अनुरोध बजरंग वेजिटेबल स्टाफ को भेज दिया गया है।"
                    StorefrontLanguage.EN -> "Support request sent to BAJRANG VEGETABLE staff."
                }
                onDone()
            }.onFailure { err ->
                _actionMessage.value = err.localizedMessage ?: "Failed to create support request."
            }
        }
    }

    fun replyToSupportTicket(handoff: SupportHandoffRecord, message: String, onDone: () -> Unit = {}) {
        if (boundBusinessId.isBlank() || message.isBlank()) return
        viewModelScope.launch {
            _isMutating.value = true
            val senderName = _checkoutForm.value.customerName.ifBlank { handoff.customerName.ifBlank { "Customer" } }
            val res = repository.appendCustomerSupportReply(boundBusinessId, handoff, senderName, message)
            _isMutating.value = false
            res.onSuccess {
                _actionMessage.value = "Reply sent."
                onDone()
            }.onFailure {
                _actionMessage.value = it.localizedMessage ?: "Failed to send reply."
            }
        }
    }

    fun dismissPendingAiConfirmation(messageId: String) {
        _chatMessages.value = _chatMessages.value.map { msg ->
            if (msg.id == messageId) msg.copy(pendingConfirmation = null) else msg
        }
    }

    fun submitSupportHandoff(
        customerName: String,
        customerMobile: String,
        issueSummary: String,
        onDone: () -> Unit = {}
    ) {
        if (boundBusinessId.isBlank()) return
        val snippet = _chatMessages.value.takeLast(6).joinToString(" | ") { "${it.role.name}: ${it.text.take(80)}" }
        viewModelScope.launch {
            _isMutating.value = true
            val res = repository.createSupportHandoff(
                businessId = boundBusinessId,
                customerName = customerName.ifBlank { _checkoutForm.value.customerName },
                customerMobile = customerMobile.ifBlank { _checkoutForm.value.customerMobile },
                language = _preferredLanguage.value,
                issueSummary = issueSummary.ifBlank { "Customer requested store support from AI Assistant" },
                conversationSnippet = snippet
            )
            _isMutating.value = false
            res.onSuccess {
                repository.logStorefrontAnalytics(boundBusinessId, "SUPPORT_HANDOFF", issueSummary, _preferredLanguage.value)
                _actionMessage.value = when (_preferredLanguage.value) {
                    StorefrontLanguage.GU -> "તમારી વિનંતી બજરંગ વેજીટેબલ સ્ટાફને મોકલી દેવાઈ છે (9408802999 / WhatsApp 9408805666)."
                    StorefrontLanguage.HI -> "आपका सहायता अनुरोध बजरंग वेजिटेबल टीम को भेज दिया गया है (9408802999 / WhatsApp 9408805666)।"
                    StorefrontLanguage.EN -> "Support request sent to BAJRANG VEGETABLE staff. Direct phone: 9408802999 • WhatsApp: 9408805666."
                }
                onDone()
            }.onFailure { err ->
                _actionMessage.value = err.localizedMessage ?: "Failed to send support handoff."
            }
        }
    }

    private fun filterStorefrontProducts(
        state: CustomerStorefrontState,
        flt: StorefrontFilterState
    ): List<CatalogProduct> {
        val nowMs = System.currentTimeMillis()
        val maxPricePaise = CurrencyMath.parseRupeesToPaise(flt.maxPriceRupees)
        val unitQ = flt.unitFilter.trim().lowercase()

        val eligible = state.products.filter { prod ->
            val publishedVisible = prod.active &&
                prod.publicationStatusEnum == PublicationStatus.PUBLISHED &&
                when (prod.websiteVisibilityEnum) {
                    WebsiteVisibility.VISIBLE -> true
                    WebsiteVisibility.HIDDEN -> false
                    WebsiteVisibility.SCHEDULED -> {
                        val afterStart = prod.visibleFromMs <= 0L || nowMs >= prod.visibleFromMs
                        val beforeEnd = prod.visibleUntilMs <= 0L || nowMs <= prod.visibleUntilMs
                        afterStart && beforeEnd
                    }
                }
            if (!publishedVisible) return@filter false

            val isOutOfStock = prod.trackInventory && !prod.allowBackorder && prod.availableQuantity <= 0.0
            if (isOutOfStock && !state.aiSettings.showOutOfStockProductsOnStorefront) return@filter false
            if (flt.inStockOnly && isOutOfStock) return@filter false
            if (!flt.categoryId.isNullOrBlank() && prod.categoryId != flt.categoryId) return@filter false
            if (flt.productTypeFilter != null) {
                val allowedTypes = when (flt.productTypeFilter) {
                    ProductType.VEGETABLE -> setOf(ProductType.VEGETABLE, ProductType.LEAFY, ProductType.ROOT)
                    else -> setOf(flt.productTypeFilter)
                }
                if (prod.productTypeEnum !in allowedTypes) return@filter false
            }
            if (maxPricePaise != null && maxPricePaise > 0L && (prod.minSellingPricePaise <= 0L || prod.minSellingPricePaise > maxPricePaise)) {
                return@filter false
            }
            if (unitQ.isNotBlank() && prod.saleOptions.none { it.active && (it.unitCode.lowercase().contains(unitQ) || it.optionName.lowercase().contains(unitQ)) }) {
                return@filter false
            }
            CatalogSearchEngine.matchesQuery(prod, flt.query)
        }

        return when (flt.sortBy) {
            CatalogSortOption.NAME_ASC -> eligible.sortedBy { it.nameEn.lowercase() }
            CatalogSortOption.NAME_DESC -> eligible.sortedByDescending { it.nameEn.lowercase() }
            CatalogSortOption.PRICE_LOW_HIGH -> eligible.sortedBy { if (it.minSellingPricePaise > 0L) it.minSellingPricePaise else Long.MAX_VALUE }
            CatalogSortOption.PRICE_HIGH_LOW -> eligible.sortedByDescending { it.minSellingPricePaise }
            else -> eligible.sortedWith(compareBy({ !it.featured }, { it.sortOrder }, { it.originalCatalogueNumber }))
        }
    }
}
