package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firebase.BajrangOrderRepository
import com.example.data.firebase.BajrangPaymentRepository
import com.example.data.firebase.PlacedOrderCheckoutResult
import com.example.data.firebase.SelectedOrderDetailStreams
import com.example.data.model.BusinessRole
import com.example.data.model.CartLineDraft
import com.example.data.model.CatalogProduct
import com.example.data.model.DeliveryZone
import com.example.data.model.FulfilmentSlot
import com.example.data.model.FulfilmentType
import com.example.data.model.MerchantPaymentSettings
import com.example.data.model.MerchantQrVersion
import com.example.data.model.NotificationLang
import com.example.data.model.OrderAdjustmentRecord
import com.example.data.model.OrderDashboardMetrics
import com.example.data.model.OrderItemRecord
import com.example.data.model.OrderPaymentStatus
import com.example.data.model.OrderQueueFilter
import com.example.data.model.OrderQueueTab
import com.example.data.model.OrderRecord
import com.example.data.model.OrderSettings
import com.example.data.model.OrderStatus
import com.example.data.model.OrderSubstitutionRecord
import com.example.data.model.OrderWorkspaceState
import com.example.data.model.PaymentIntent
import com.example.data.model.PermissionKey
import com.example.data.model.Phase1Workspace
import com.example.data.model.PickingItemStatus
import com.example.data.model.RefundRequestRecord
import com.example.data.model.RefundStatus
import com.example.data.model.SaleOption
import com.example.data.model.ValidatedCartSummary
import com.example.util.NetworkMonitor
import com.example.util.OrderAnalyticsEngine
import com.example.util.OrderValidationEngine
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID

data class CheckoutConsoleState(
    val cartLines: List<CartLineDraft> = emptyList(),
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
    val lastPlacedCheckout: PlacedOrderCheckoutResult? = null
)

class Phase3OrderViewModel(
    private val orderRepository: BajrangOrderRepository,
    private val paymentRepository: BajrangPaymentRepository,
    private val networkMonitor: NetworkMonitor
) : ViewModel() {

    private val _orderState = MutableStateFlow(OrderWorkspaceState())
    val orderState: StateFlow<OrderWorkspaceState> = _orderState.asStateFlow()

    private val _selectedOrderId = MutableStateFlow<String?>(null)
    val selectedOrderId: StateFlow<String?> = _selectedOrderId.asStateFlow()

    private val _selectedDetails = MutableStateFlow(SelectedOrderDetailStreams())
    val selectedDetails: StateFlow<SelectedOrderDetailStreams> = _selectedDetails.asStateFlow()

    private val _filter = MutableStateFlow(OrderQueueFilter())
    val filter: StateFlow<OrderQueueFilter> = _filter.asStateFlow()

    private val _checkoutState = MutableStateFlow(CheckoutConsoleState())
    val checkoutState: StateFlow<CheckoutConsoleState> = _checkoutState.asStateFlow()

    private val _isMutating = MutableStateFlow(false)
    val isMutating: StateFlow<Boolean> = _isMutating.asStateFlow()

    private val _actionMessage = MutableStateFlow<String?>(null)
    val actionMessage: StateFlow<String?> = _actionMessage.asStateFlow()

    val isOnline: StateFlow<Boolean> = networkMonitor.observeIsOnline()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    private var workspaceJob: Job? = null
    private var detailJob: Job? = null
    private var boundKey: String? = null
    private var defaultsBootedForBiz: String? = null

    val metrics: StateFlow<OrderDashboardMetrics> = _orderState
        .map { state ->
            OrderAnalyticsEngine.computeMetrics(
                orders = state.orders,
                reservations = state.reservations,
                refunds = state.refundRequests
            )
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), OrderDashboardMetrics())

    val filteredOrders: StateFlow<List<OrderRecord>> = combine(_orderState, _filter) { state, flt ->
        applyOrderFilters(state.orders, flt)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val validatedCart: StateFlow<ValidatedCartSummary> = combine(_checkoutState, _orderState) { ck, st ->
        val zone = st.deliveryZones.firstOrNull { it.id == ck.selectedZoneId }
        val slot = st.fulfilmentSlots.firstOrNull { it.id == ck.selectedSlotId }
        OrderValidationEngine.validateCart(
            lines = ck.cartLines,
            settings = st.settings,
            fulfilmentType = ck.fulfilmentType,
            selectedZone = zone,
            selectedSlot = slot,
            customerName = ck.customerName,
            customerMobile = ck.customerMobile,
            deliveryAddress = ck.deliveryAddress
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ValidatedCartSummary())

    fun bindWorkspace(workspace: Phase1Workspace) {
        val perms = workspace.effectivePermissions
        val key = "${workspace.business.id}|${perms.joinToString(",") { it.wireKey }}"
        if (boundKey == key) return
        boundKey = key

        workspaceJob?.cancel()
        workspaceJob = viewModelScope.launch {
            orderRepository.observeOrderWorkspace(workspace.business.id, perms)
                .catch { e ->
                    if (e is CancellationException) throw e
                    Log.e("Phase3OrderVM", "Order stream failed", e)
                    _orderState.value = _orderState.value.copy(isLoading = false, errorMessage = e.localizedMessage)
                }
                .collect { state ->
                    _orderState.value = state
                    if (!state.isLoading &&
                        defaultsBootedForBiz != workspace.business.id &&
                        state.fulfilmentSlots.isEmpty() &&
                        (perms.contains(PermissionKey.ORDERS_FULFILMENT_MANAGE) || workspace.currentRole == BusinessRole.OWNER)
                    ) {
                        orderRepository.ensureOrderDefaults(workspace)
                            .onSuccess { defaultsBootedForBiz = workspace.business.id }
                    }
                    // Pre-select first matching active slot in Checkout Console if none selected
                    val currentCk = _checkoutState.value
                    if (currentCk.selectedSlotId.isBlank() && state.fulfilmentSlots.isNotEmpty()) {
                        val firstSlot = state.fulfilmentSlots.firstOrNull {
                            it.active && it.fulfilmentTypeEnum == currentCk.fulfilmentType && it.remainingCapacity > 0
                        }
                        if (firstSlot != null) {
                            _checkoutState.value = currentCk.copy(selectedSlotId = firstSlot.id)
                        }
                    }
                }
        }
    }

    fun selectOrder(businessId: String, orderId: String?) {
        if (_selectedOrderId.value == orderId && orderId != null) return
        _selectedOrderId.value = orderId
        detailJob?.cancel()
        if (orderId.isNullOrBlank()) {
            _selectedDetails.value = SelectedOrderDetailStreams()
            return
        }
        detailJob = viewModelScope.launch {
            orderRepository.observeOrderDetails(businessId, orderId)
                .catch { e ->
                    if (e is CancellationException) throw e
                    Log.e("Phase3OrderVM", "Order detail stream failed", e)
                }
                .collect { details ->
                    _selectedDetails.value = details
                }
        }
    }

    fun clearMessage() {
        _actionMessage.value = null
    }

    fun updateFilter(transform: (OrderQueueFilter) -> OrderQueueFilter) {
        _filter.value = transform(_filter.value)
    }

    fun resetFilter() {
        _filter.value = OrderQueueFilter()
    }

    fun updateCheckoutState(transform: (CheckoutConsoleState) -> CheckoutConsoleState) {
        _checkoutState.value = transform(_checkoutState.value)
    }

    fun addOrIncrementCartLine(product: CatalogProduct, saleOption: SaleOption, qtyToAdd: Double = saleOption.minimumSaleQty) {
        val step = saleOption.quantityStep.takeIf { it > 0.0 } ?: 1.0
        val current = _checkoutState.value
        val existingIdx = current.cartLines.indexOfFirst {
            it.product.id == product.id && it.saleOption.id == saleOption.id
        }
        val nextLines = if (existingIdx >= 0) {
            current.cartLines.mapIndexed { idx, line ->
                if (idx == existingIdx) {
                    line.copy(quantity = line.quantity + step)
                } else line
            }
        } else {
            current.cartLines + CartLineDraft(
                product = product,
                saleOption = saleOption,
                quantity = maxOf(qtyToAdd, saleOption.minimumSaleQty)
            )
        }
        _checkoutState.value = current.copy(cartLines = nextLines)
    }

    fun setCartLineQuantity(productId: String, saleOptionId: String, newQty: Double) {
        val current = _checkoutState.value
        val next = if (newQty <= 0.0) {
            current.cartLines.filterNot { it.product.id == productId && it.saleOption.id == saleOptionId }
        } else {
            current.cartLines.map { line ->
                if (line.product.id == productId && line.saleOption.id == saleOptionId) {
                    line.copy(quantity = newQty)
                } else line
            }
        }
        _checkoutState.value = current.copy(cartLines = next)
    }

    fun clearCheckoutCart() {
        _checkoutState.value = _checkoutState.value.copy(
            cartLines = emptyList(),
            idempotencyKey = UUID.randomUUID().toString()
        )
    }

    fun placeCheckoutOrder(
        workspace: Phase1Workspace,
        activeQr: MerchantQrVersion?,
        paymentSettings: MerchantPaymentSettings,
        onPlaced: (PlacedOrderCheckoutResult) -> Unit = {}
    ) {
        val ck = _checkoutState.value
        val st = _orderState.value
        val zone = st.deliveryZones.firstOrNull { it.id == ck.selectedZoneId }
        val slot = st.fulfilmentSlots.firstOrNull { it.id == ck.selectedSlotId }
        val summary = OrderValidationEngine.validateCart(
            lines = ck.cartLines,
            settings = st.settings,
            fulfilmentType = ck.fulfilmentType,
            selectedZone = zone,
            selectedSlot = slot,
            customerName = ck.customerName,
            customerMobile = ck.customerMobile,
            deliveryAddress = ck.deliveryAddress
        )
        if (!summary.isValid) {
            _actionMessage.value = summary.validationErrors.firstOrNull() ?: "Checkout cart validation failed."
            return
        }
        if (activeQr == null) {
            _actionMessage.value = "Active official merchant QR is required before checkout."
            return
        }

        viewModelScope.launch {
            _isMutating.value = true
            val res = orderRepository.placeCheckoutOrder(
                workspace = workspace,
                idempotencyKey = ck.idempotencyKey,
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
                activeQr = activeQr,
                paymentSettings = paymentSettings
            )
            _isMutating.value = false
            res.onSuccess { placed ->
                _checkoutState.value = _checkoutState.value.copy(
                    cartLines = emptyList(),
                    idempotencyKey = UUID.randomUUID().toString(),
                    lastPlacedCheckout = placed
                )
                selectOrder(workspace.business.id, placed.order.id)
                _actionMessage.value = "Order ${placed.order.orderNumber} placed & stock reserved. Awaiting UPI screenshot & merchant verification."
                onPlaced(placed)
            }.onFailure { err ->
                _actionMessage.value = err.localizedMessage ?: "Failed to place checkout order."
            }
        }
    }

    fun submitCheckoutEvidence(
        workspace: Phase1Workspace,
        order: OrderRecord,
        intent: PaymentIntent,
        settings: MerchantPaymentSettings,
        claimedPayerName: String,
        claimedUtrReference: String,
        claimedAmountPaise: Long,
        originalFilename: String,
        rawBytes: ByteArray,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isMutating.value = true
            val res = paymentRepository.submitPaymentEvidenceForOrder(
                workspace = workspace,
                order = order,
                intent = intent,
                settings = settings,
                claimedPayerName = claimedPayerName,
                claimedUtrReference = claimedUtrReference,
                claimedAmountPaise = claimedAmountPaise,
                originalFilename = originalFilename,
                rawBytes = rawBytes
            )
            _isMutating.value = false
            res.onSuccess {
                _actionMessage.value = "UPI screenshot uploaded for ${order.orderNumber}. Order moved to PAYMENT_REVIEW — verify in Payment Intelligence."
                onDone()
            }.onFailure { err ->
                _actionMessage.value = err.localizedMessage ?: "Failed to upload payment evidence."
            }
        }
    }

    fun advanceOrderStatus(
        workspace: Phase1Workspace,
        order: OrderRecord,
        targetStatus: OrderStatus,
        note: String = "",
        assignedStaffId: String = order.assignedStaffId,
        assignedStaffName: String = order.assignedStaffName,
        deliveryAgentName: String = order.deliveryAgentName,
        deliveryAgentMobile: String = order.deliveryAgentMobile,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isMutating.value = true
            val res = orderRepository.advanceOrderStatus(
                workspace = workspace,
                order = order,
                targetStatus = targetStatus,
                note = note,
                assignedStaffId = assignedStaffId,
                assignedStaffName = assignedStaffName,
                deliveryAgentName = deliveryAgentName,
                deliveryAgentMobile = deliveryAgentMobile
            )
            _isMutating.value = false
            res.onSuccess {
                _actionMessage.value = "Order ${order.orderNumber} moved to ${targetStatus.label}."
                onDone()
            }.onFailure { err ->
                _actionMessage.value = err.localizedMessage ?: "Transition rejected."
            }
        }
    }

    fun updateOrderItemPicking(
        workspace: Phase1Workspace,
        order: OrderRecord,
        item: OrderItemRecord,
        newStatus: PickingItemStatus,
        pickedQty: Double,
        staffNote: String = ""
    ) {
        viewModelScope.launch {
            _isMutating.value = true
            val res = orderRepository.updateOrderItemPicking(
                workspace = workspace,
                order = order,
                item = item,
                newStatus = newStatus,
                pickedQty = pickedQty,
                staffNote = staffNote
            )
            _isMutating.value = false
            res.onSuccess {
                _actionMessage.value = "${item.nameEn} marked ${newStatus.label}."
            }.onFailure { err ->
                _actionMessage.value = err.localizedMessage ?: "Failed to update item picking status."
            }
        }
    }

    fun recordWeightOrQuantityAdjustment(
        workspace: Phase1Workspace,
        order: OrderRecord,
        targetItem: OrderItemRecord,
        newPickedQty: Double,
        reason: String,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isMutating.value = true
            val res = orderRepository.recordWeightOrQuantityAdjustment(
                workspace = workspace,
                order = order,
                allItems = _selectedDetails.value.items,
                targetItem = targetItem,
                newPickedQty = newPickedQty,
                reason = reason
            )
            _isMutating.value = false
            res.onSuccess {
                _actionMessage.value = "Quantity/weight adjusted for ${targetItem.nameEn}."
                onDone()
            }.onFailure { err ->
                _actionMessage.value = err.localizedMessage ?: "Adjustment failed."
            }
        }
    }

    fun proposeSubstitution(
        workspace: Phase1Workspace,
        order: OrderRecord,
        originalItem: OrderItemRecord,
        substituteProduct: CatalogProduct,
        substituteOption: SaleOption,
        substituteQty: Double,
        reason: String,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isMutating.value = true
            val res = orderRepository.proposeSubstitution(
                workspace = workspace,
                order = order,
                originalItem = originalItem,
                substituteProduct = substituteProduct,
                substituteOption = substituteOption,
                substituteQty = substituteQty,
                reason = reason
            )
            _isMutating.value = false
            res.onSuccess {
                _actionMessage.value = "Substitution proposed for ${originalItem.nameEn}; awaiting customer consent."
                onDone()
            }.onFailure { err ->
                _actionMessage.value = err.localizedMessage ?: "Failed to propose substitution."
            }
        }
    }

    fun respondToSubstitution(
        workspace: Phase1Workspace,
        order: OrderRecord,
        substitution: OrderSubstitutionRecord,
        approved: Boolean
    ) {
        val details = _selectedDetails.value
        val remainingPending = (details.substitutions.count {
            it.id != substitution.id && it.approvalStatusEnum.wireValue == "PENDING"
        }) + details.adjustments.count {
            it.requiresCustomerApproval && it.approvalStatusEnum.wireValue == "PENDING"
        }
        viewModelScope.launch {
            _isMutating.value = true
            val res = orderRepository.respondToSubstitution(
                workspace = workspace,
                order = order,
                allItems = details.items,
                substitution = substitution,
                otherPendingApprovalsCount = remainingPending,
                approved = approved
            )
            _isMutating.value = false
            res.onSuccess {
                _actionMessage.value = if (approved) {
                    "Customer consent recorded: substitution approved."
                } else {
                    "Substitution declined by customer; item marked unavailable."
                }
            }.onFailure { err ->
                _actionMessage.value = err.localizedMessage ?: "Failed to save substitution response."
            }
        }
    }

    fun respondToAdjustment(
        workspace: Phase1Workspace,
        order: OrderRecord,
        adjustment: OrderAdjustmentRecord,
        approved: Boolean
    ) {
        val details = _selectedDetails.value
        val remainingPending = details.substitutions.count {
            it.approvalStatusEnum.wireValue == "PENDING"
        } + details.adjustments.count {
            it.id != adjustment.id && it.requiresCustomerApproval && it.approvalStatusEnum.wireValue == "PENDING"
        }
        viewModelScope.launch {
            _isMutating.value = true
            val res = orderRepository.respondToAdjustment(
                workspace = workspace,
                order = order,
                adjustment = adjustment,
                otherPendingApprovalsCount = remainingPending,
                approved = approved
            )
            _isMutating.value = false
            res.onSuccess {
                _actionMessage.value = if (approved) "Adjustment approved." else "Adjustment rejected."
            }.onFailure { err ->
                _actionMessage.value = err.localizedMessage ?: "Failed to update adjustment response."
            }
        }
    }

    fun cancelOrderAndReleaseStock(
        workspace: Phase1Workspace,
        order: OrderRecord,
        reason: String,
        restockCommittedItems: Boolean = true,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isMutating.value = true
            val res = orderRepository.cancelOrderAndReleaseStock(
                workspace = workspace,
                order = order,
                reason = reason,
                restockCommittedItems = restockCommittedItems
            )
            _isMutating.value = false
            res.onSuccess {
                _actionMessage.value = "Order ${order.orderNumber} cancelled and reserved stock released."
                onDone()
            }.onFailure { err ->
                _actionMessage.value = err.localizedMessage ?: "Failed to cancel order."
            }
        }
    }

    fun expireStaleReservations(workspace: Phase1Workspace) {
        val state = _orderState.value
        viewModelScope.launch {
            _isMutating.value = true
            val res = orderRepository.expireStaleReservations(
                workspace = workspace,
                reservations = state.reservations,
                orders = state.orders
            )
            _isMutating.value = false
            res.onSuccess { count ->
                _actionMessage.value = if (count > 0) {
                    "Released $count expired stock reservation(s)."
                } else {
                    "No stale unpaid reservations found."
                }
            }.onFailure { err ->
                _actionMessage.value = err.localizedMessage ?: "Failed to expire reservations."
            }
        }
    }

    fun saveOrderSettings(workspace: Phase1Workspace, settings: OrderSettings) {
        viewModelScope.launch {
            _isMutating.value = true
            val res = orderRepository.saveOrderSettings(workspace, settings)
            _isMutating.value = false
            res.onSuccess {
                _actionMessage.value = "Store pickup, delivery & order rules saved."
            }.onFailure { err ->
                _actionMessage.value = err.localizedMessage ?: "Failed to save order settings."
            }
        }
    }

    fun saveDeliveryZone(workspace: Phase1Workspace, zone: DeliveryZone, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            _isMutating.value = true
            val res = orderRepository.saveDeliveryZone(workspace, zone)
            _isMutating.value = false
            res.onSuccess {
                _actionMessage.value = "Delivery zone '${zone.zoneName}' saved."
                onDone()
            }.onFailure { err ->
                _actionMessage.value = err.localizedMessage ?: "Failed to save delivery zone."
            }
        }
    }

    fun deleteDeliveryZone(workspace: Phase1Workspace, zoneId: String) {
        viewModelScope.launch {
            _isMutating.value = true
            val res = orderRepository.deleteDeliveryZone(workspace, zoneId)
            _isMutating.value = false
            res.onSuccess {
                _actionMessage.value = "Delivery zone deleted."
            }.onFailure { err ->
                _actionMessage.value = err.localizedMessage ?: "Failed to delete zone."
            }
        }
    }

    fun saveFulfilmentSlot(workspace: Phase1Workspace, slot: FulfilmentSlot, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            _isMutating.value = true
            val res = orderRepository.saveFulfilmentSlot(workspace, slot)
            _isMutating.value = false
            res.onSuccess {
                _actionMessage.value = "Slot '${slot.windowLabel}' saved."
                onDone()
            }.onFailure { err ->
                _actionMessage.value = err.localizedMessage ?: "Failed to save slot."
            }
        }
    }

    fun deleteFulfilmentSlot(workspace: Phase1Workspace, slotId: String) {
        viewModelScope.launch {
            _isMutating.value = true
            val res = orderRepository.deleteFulfilmentSlot(workspace, slotId)
            _isMutating.value = false
            res.onSuccess {
                _actionMessage.value = "Fulfilment slot deleted."
            }.onFailure { err ->
                _actionMessage.value = err.localizedMessage ?: "Failed to delete slot."
            }
        }
    }

    fun updateRefundStatus(
        workspace: Phase1Workspace,
        refund: RefundRequestRecord,
        newStatus: RefundStatus,
        outgoingReference: String,
        merchantNotes: String,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isMutating.value = true
            val res = orderRepository.updateRefundStatus(
                workspace = workspace,
                refund = refund,
                newStatus = newStatus,
                outgoingReference = outgoingReference,
                merchantNotes = merchantNotes
            )
            _isMutating.value = false
            res.onSuccess {
                _actionMessage.value = "Refund for ${refund.orderNumber} updated to ${newStatus.label}."
                onDone()
            }.onFailure { err ->
                _actionMessage.value = err.localizedMessage ?: "Refund update failed."
            }
        }
    }

    fun logCustomOrderNotification(
        workspace: Phase1Workspace,
        order: OrderRecord,
        lang: NotificationLang,
        title: String,
        message: String
    ) {
        viewModelScope.launch {
            orderRepository.logCustomOrderNotification(workspace, order, lang, title, message)
        }
    }

    private fun applyOrderFilters(orders: List<OrderRecord>, flt: OrderQueueFilter): List<OrderRecord> {
        val q = flt.query.trim().lowercase()
        return orders.filter { order ->
            val tabOk = when (flt.tab) {
                OrderQueueTab.ALL -> true
                OrderQueueTab.PENDING_PAYMENT -> order.orderStatusEnum == OrderStatus.PENDING_PAYMENT || order.orderStatusEnum == OrderStatus.ON_HOLD
                OrderQueueTab.PAYMENT_REVIEW -> order.orderStatusEnum == OrderStatus.PAYMENT_REVIEW || order.paymentStatusEnum == OrderPaymentStatus.PAYMENT_REVIEW
                OrderQueueTab.TO_ACCEPT -> order.orderStatusEnum in listOf(OrderStatus.PAYMENT_VERIFIED, OrderStatus.CONFIRMED)
                OrderQueueTab.PREPARING -> order.orderStatusEnum in listOf(OrderStatus.ACCEPTED, OrderStatus.PREPARING, OrderStatus.PACKING)
                OrderQueueTab.READY_OR_DISPATCHED -> order.orderStatusEnum in listOf(OrderStatus.READY_FOR_PICKUP, OrderStatus.OUT_FOR_DELIVERY, OrderStatus.DELIVERY_FAILED)
                OrderQueueTab.APPROVAL_NEEDED -> order.hasPendingCustomerApproval || order.balanceDuePaise > 0L && order.paymentStatusEnum == OrderPaymentStatus.VERIFIED
                OrderQueueTab.COMPLETED -> order.orderStatusEnum == OrderStatus.COMPLETED
                OrderQueueTab.CANCELLED -> order.orderStatusEnum in listOf(OrderStatus.CANCELLED, OrderStatus.CANCELLATION_REQUESTED)
                OrderQueueTab.REFUNDS -> order.orderStatusEnum in listOf(OrderStatus.REFUND_PENDING, OrderStatus.REFUNDED)
            }
            val queryOk = if (q.isBlank()) true else {
                order.orderNumber.lowercase().contains(q) ||
                    order.customerName.lowercase().contains(q) ||
                    order.customerMobile.lowercase().contains(q) ||
                    order.verifiedTransactionRef.lowercase().contains(q) ||
                    order.deliveryZoneName.lowercase().contains(q)
            }
            val fulfilOk = flt.fulfilmentType == null || order.fulfilmentTypeEnum == flt.fulfilmentType
            val payOk = flt.paymentStatus == null || order.paymentStatusEnum == flt.paymentStatus
            val dateOk = flt.slotDateIso.isNullOrBlank() || order.slotDateIso == flt.slotDateIso
            tabOk && queryOk && fulfilOk && payOk && dateOk
        }
    }
}
