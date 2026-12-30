package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Inventory
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Scale
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.firebase.SelectedOrderDetailStreams
import com.example.data.model.CatalogProduct
import com.example.data.model.CustomerApprovalStatus
import com.example.data.model.FulfilmentType
import com.example.data.model.NotificationLang
import com.example.data.model.OrderAdjustmentRecord
import com.example.data.model.OrderItemRecord
import com.example.data.model.OrderPaymentStatus
import com.example.data.model.OrderRecord
import com.example.data.model.OrderStatus
import com.example.data.model.OrderSubstitutionRecord
import com.example.data.model.OrderWorkspaceState
import com.example.data.model.PermissionKey
import com.example.data.model.Phase1Workspace
import com.example.data.model.PickingItemStatus
import com.example.data.model.PublicationStatus
import com.example.data.model.SaleOption
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusInfo
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning
import com.example.util.NotificationTemplateEngine
import com.example.util.OrderDocumentExporter
import com.example.util.OrderStateMachine
import com.example.util.OrderValidationEngine

@Composable
fun OrderDetailAndPickingScreen(
    workspace: Phase1Workspace,
    orderState: OrderWorkspaceState,
    selectedOrder: OrderRecord?,
    details: SelectedOrderDetailStreams,
    catalogProducts: List<CatalogProduct>,
    isMutating: Boolean,
    pickingDeskMode: Boolean = false,
    onSelectOrder: (String) -> Unit,
    onBack: () -> Unit,
    onGoToPaymentVerification: (OrderRecord) -> Unit,
    onAdvanceStatus: (OrderRecord, OrderStatus, String, String, String) -> Unit,
    onUpdateItemPicking: (OrderRecord, OrderItemRecord, PickingItemStatus, Double, String) -> Unit,
    onRecordAdjustment: (OrderRecord, OrderItemRecord, Double, String, () -> Unit) -> Unit,
    onProposeSubstitution: (OrderRecord, OrderItemRecord, CatalogProduct, SaleOption, Double, String, () -> Unit) -> Unit,
    onRespondSubstitution: (OrderRecord, OrderSubstitutionRecord, Boolean) -> Unit,
    onRespondAdjustment: (OrderRecord, OrderAdjustmentRecord, Boolean) -> Unit,
    onCancelOrder: (OrderRecord, String, Boolean, () -> Unit) -> Unit,
    onLogNotificationCopy: (OrderRecord, NotificationLang, String, String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current

    var adjustingItem by remember { mutableStateOf<OrderItemRecord?>(null) }
    var substitutingItem by remember { mutableStateOf<OrderItemRecord?>(null) }
    var showCancelDialog by remember { mutableStateOf(false) }
    var showClarificationDialog by remember { mutableStateOf(false) }
    var selectedLang by remember { mutableStateOf(NotificationLang.EN) }
    var pdfFeedback by remember { mutableStateOf<String?>(null) }

    val perms = workspace.effectivePermissions
    val canAccept = perms.contains(PermissionKey.ORDERS_ACCEPT)
    val canPrepare = perms.contains(PermissionKey.ORDERS_PREPARE)
    val canAdjust = perms.contains(PermissionKey.ORDERS_ADJUST)
    val canSubstitute = perms.contains(PermissionKey.ORDERS_SUBSTITUTE)
    val canCancel = perms.contains(PermissionKey.ORDERS_CANCEL)
    val canComplete = perms.contains(PermissionKey.ORDERS_COMPLETE)
    val canUpdate = perms.contains(PermissionKey.ORDERS_UPDATE)

    if (selectedOrder == null) {
        val activePickCandidates = orderState.orders.filter {
            it.paymentStatusEnum == OrderPaymentStatus.VERIFIED && !it.orderStatusEnum.isTerminal
        }
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(16.dp)
                .testTag("picking_desk_selector"),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
                Text(
                    text = if (pickingDeskMode) "Picking & Packing Desk" else "Select an Order",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            }
            Text(
                text = if (pickingDeskMode) {
                    "Only merchant-verified orders appear ready for hand-picking, weight calibration, and packing."
                } else {
                    "Choose any order from the store queue to inspect items, timeline, receipts, or fulfilment state."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            val listToShow = if (pickingDeskMode) activePickCandidates else orderState.orders
            if (listToShow.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = if (pickingDeskMode) "No verified paid orders waiting for picking." else "No orders found.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(listToShow, key = { it.id }) { ord ->
                        OrderQueueCard(
                            order = ord,
                            onOpenOrder = { onSelectOrder(ord.id) }
                        )
                    }
                }
            }
        }
        return
    }

    val order = selectedOrder
    val isPaymentVerified = order.paymentStatusEnum == OrderPaymentStatus.VERIFIED

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("order_detail_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header + Order Switcher
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("order_detail_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to queue")
                    }
                    Column {
                        Text(order.orderNumber, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text(
                            text = OrderValidationEngine.formatIstTimestamp(order.createdAt?.toDate()?.time),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Text(
                    text = OrderValidationEngine.formatOrderAmountInr(order.grandTotalPaise),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }

        // Strict Payment-Order Separation Lock Banner
        if (!isPaymentVerified && !order.orderStatusEnum.isTerminal) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth().testTag("payment_lock_banner")
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.onErrorContainer)
                            Text(
                                text = "Fulfilment Locked • Payment Not Yet Verified",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                        Text(
                            text = "Uploading a UPI screenshot or running AI OCR does NOT mark an order paid. Kitchen acceptance, item picking, and packing unlock strictly after merchant-side verification.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { onGoToPaymentVerification(order) },
                                modifier = Modifier.testTag("go_to_payment_verify_button")
                            ) {
                                Icon(Icons.Default.Payments, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.size(6.dp))
                                Text("Review in Payment Intelligence")
                            }
                            if (canCancel) {
                                OutlinedButton(
                                    onClick = { showCancelDialog = true },
                                    modifier = Modifier.testTag("cancel_unpaid_order_button")
                                ) {
                                    Text("Cancel & Release Stock")
                                }
                            }
                        }
                    }
                }
            }
        }

        // Workflow Action Controls Card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = MaterialTheme.shapes.medium
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        StatusPill("Pay: ${order.paymentStatusEnum.label}", if (isPaymentVerified) StatusSuccess else StatusWarning)
                        StatusPill("Order: ${order.orderStatusEnum.label}", StatusInfo)
                        StatusPill(order.fulfilmentTypeEnum.label, MaterialTheme.colorScheme.secondary)
                    }

                    if (order.hasPendingCustomerApproval) {
                        Text(
                            text = "Pending Customer Consent: Resolve adjustment/substitution responses before Packing or Dispatch.",
                            style = MaterialTheme.typography.bodySmall,
                            color = StatusWarning,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    if (order.balanceDuePaise > 0L && isPaymentVerified) {
                        Text(
                            text = "Additional Balance Due: ${OrderValidationEngine.formatOrderAmountInr(order.balanceDuePaise)} (verify additional UPI payment before Completion).",
                            style = MaterialTheme.typography.bodySmall,
                            color = StatusDanger,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    // Dynamic state transitions allowed by OrderStateMachine
                    val actions = buildList<Pair<OrderStatus, String>> {
                        fun tryAdd(target: OrderStatus, label: String, hasPerm: Boolean) {
                            if (hasPerm && OrderStateMachine.canTransition(
                                    currentOrderStatus = order.orderStatusEnum,
                                    currentPaymentStatus = order.paymentStatusEnum,
                                    targetOrderStatus = target,
                                    fulfilmentType = order.fulfilmentTypeEnum,
                                    hasPendingApproval = order.hasPendingCustomerApproval,
                                    balanceDuePaise = order.balanceDuePaise
                                ).isSuccess
                            ) {
                                add(target to label)
                            }
                        }
                        tryAdd(OrderStatus.ACCEPTED, "Accept Order", canAccept)
                        tryAdd(OrderStatus.PREPARING, "Start Preparing", canPrepare)
                        tryAdd(OrderStatus.PACKING, "Mark Packing", canPrepare)
                        if (order.fulfilmentTypeEnum == FulfilmentType.PICKUP) {
                            tryAdd(OrderStatus.READY_FOR_PICKUP, "Ready for Pickup", canUpdate)
                        } else {
                            tryAdd(OrderStatus.OUT_FOR_DELIVERY, "Ready / Handover", canUpdate)
                        }
                        tryAdd(OrderStatus.COMPLETED, "Complete Order", canComplete)
                    }

                    val canClarify = canUpdate && OrderStateMachine.canTransition(
                        currentOrderStatus = order.orderStatusEnum,
                        currentPaymentStatus = order.paymentStatusEnum,
                        targetOrderStatus = OrderStatus.ON_HOLD,
                        fulfilmentType = order.fulfilmentTypeEnum,
                        hasPendingApproval = false,
                        balanceDuePaise = order.balanceDuePaise
                    ).isSuccess

                    if (actions.isNotEmpty() || canClarify) {
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            actions.forEach { (target, label) ->
                                Button(
                                    enabled = !isMutating,
                                    onClick = {
                                        if (target == OrderStatus.OUT_FOR_DELIVERY) {
                                            onAdvanceStatus(order, OrderStatus.OUT_FOR_DELIVERY, "Ready for handover", "", "")
                                        } else {
                                            onAdvanceStatus(order, target, "", "", "")
                                        }
                                    },
                                    modifier = Modifier.testTag("transition_${target.wireValue.lowercase()}")
                                ) {
                                    Text(label)
                                }
                            }
                            if (canClarify) {
                                OutlinedButton(
                                    enabled = !isMutating,
                                    onClick = { showClarificationDialog = true },
                                    modifier = Modifier.testTag("request_clarification_button")
                                ) {
                                    Text("Request Clarification")
                                }
                            }
                        }
                    }

                    if (canCancel && !order.orderStatusEnum.isTerminal && order.orderStatusEnum != OrderStatus.REFUND_PENDING) {
                        OutlinedButton(
                            enabled = !isMutating,
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = StatusDanger),
                            onClick = { showCancelDialog = true },
                            modifier = Modifier.fillMaxWidth().testTag("reject_or_cancel_order_button")
                        ) {
                            Icon(Icons.Default.Cancel, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.size(6.dp))
                            Text(if (isPaymentVerified) "Reject / Cancel & Refund Review" else "Reject / Cancel & Release Stock")
                        }
                    }
                }
            }
        }

        // Customer & Fulfilment Card
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Customer & Fulfilment", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    HorizontalDivider()
                    Text("Customer: ${order.customerName} (${order.customerMobile})", style = MaterialTheme.typography.bodyMedium)
                    if (order.customerEmail.isNotBlank()) {
                        Text("Email: ${order.customerEmail}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(
                        text = if (order.fulfilmentTypeEnum == FulfilmentType.PICKUP) {
                            "Mode: Store Pickup • 22–23 Swaminarayan Park, Vastral"
                        } else {
                            "Mode: Local Delivery (${order.deliveryZoneName}) • ${order.deliveryAddress} ${order.deliveryLandmark}".trim()
                        },
                        style = MaterialTheme.typography.bodySmall
                    )
                    if (order.slotWindowLabel.isNotBlank()) {
                        Text("Slot: ${order.slotDateIso} • ${order.slotWindowLabel}", style = MaterialTheme.typography.bodySmall)
                    }
                    if (order.verifiedTransactionRef.isNotBlank()) {
                        Text("Verified Merchant UTR: ${order.verifiedTransactionRef}", style = MaterialTheme.typography.bodySmall, color = StatusSuccess, fontWeight = FontWeight.SemiBold)
                    }
                    if (order.clarificationRequestNote.isNotBlank()) {
                        Text("Clarification Requested: ${order.clarificationRequestNote}", style = MaterialTheme.typography.bodySmall, color = StatusWarning, fontWeight = FontWeight.SemiBold)
                    }
                    Text("Tracker Verification PIN (last 4): ${order.trackingLast4Pin}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (order.customerNotes.isNotBlank()) {
                        Text("Customer Note: ${order.customerNotes}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }

        // Pending Customer Approvals (Substitutions & Weight Adjustments)
        val pendingSubs = details.substitutions.filter { it.approvalStatusEnum == CustomerApprovalStatus.PENDING }
        val pendingAdjs = details.adjustments.filter { it.requiresCustomerApproval && it.approvalStatusEnum == CustomerApprovalStatus.PENDING }
        if (pendingSubs.isNotEmpty() || pendingAdjs.isNotEmpty()) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Pending Customer Approvals", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        pendingSubs.forEach { sub ->
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "Substitution: ${sub.originalProductName} -> ${sub.substituteNameEn} (${sub.substituteQty} × ${sub.substituteOptionName})",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "Price diff: ${if (sub.priceDifferencePaise >= 0) "+" else "-"}${OrderValidationEngine.formatOrderAmountInr(kotlin.math.abs(sub.priceDifferencePaise))} • Reason: ${sub.reason}",
                                    style = MaterialTheme.typography.labelSmall
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(enabled = !isMutating, onClick = { onRespondSubstitution(order, sub, true) }) {
                                        Text("Record Consent: Approve")
                                    }
                                    OutlinedButton(enabled = !isMutating, onClick = { onRespondSubstitution(order, sub, false) }) {
                                        Text("Decline")
                                    }
                                }
                            }
                        }
                        pendingAdjs.forEach { adj ->
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "Weight/Qty Adjustment: ${adj.productName} (${adj.requestedQty} -> ${adj.pickedQty}, +${OrderValidationEngine.formatOrderAmountInr(adj.deltaAmountPaise)})",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(enabled = !isMutating, onClick = { onRespondAdjustment(order, adj, true) }) {
                                        Text("Approve Adjustment")
                                    }
                                    OutlinedButton(enabled = !isMutating, onClick = { onRespondAdjustment(order, adj, false) }) {
                                        Text("Reject")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Items & Picking Desk
        item {
            Text(
                text = "Order Items & Picking Desk (${details.items.size})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
        }
        items(details.items, key = { it.id }) { item ->
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${item.nameEn}${if (item.nameGu.isNotBlank()) " (${item.nameGu})" else ""}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "${item.optionName} • Rate: ${OrderValidationEngine.formatOrderAmountInr(item.unitPricePaiseSnapshot)} • Requested: ${item.quantityRequested} • Picked: ${item.quantityPicked}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (item.staffNote.isNotBlank()) {
                                Text(item.staffNote, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                        val lineTotal = if (item.adjustedLineTotalPaise > 0L) item.adjustedLineTotalPaise else item.lineTotalPaise
                        Text(
                            text = OrderValidationEngine.formatOrderAmountInr(lineTotal),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StatusPill(
                            text = item.pickingStatusEnum.label,
                            color = when (item.pickingStatusEnum) {
                                PickingItemStatus.PICKED, PickingItemStatus.PACKED -> StatusSuccess
                                PickingItemStatus.CUSTOMER_APPROVAL_PENDING, PickingItemStatus.SUBSTITUTION_REQUESTED -> StatusWarning
                                PickingItemStatus.UNAVAILABLE -> StatusDanger
                                else -> StatusInfo
                            }
                        )
                        if (isPaymentVerified && !order.orderStatusEnum.isTerminal) {
                            if (canPrepare && item.pickingStatusEnum != PickingItemStatus.PICKED && item.pickingStatusEnum != PickingItemStatus.PACKED) {
                                OutlinedButton(
                                    enabled = !isMutating,
                                    onClick = {
                                        onUpdateItemPicking(order, item, PickingItemStatus.PICKED, item.quantityRequested, "Picked exact qty")
                                    }
                                ) {
                                    Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.size(4.dp))
                                    Text("Pick")
                                }
                            }
                            if (canPrepare && item.pickingStatusEnum == PickingItemStatus.PICKED) {
                                Button(
                                    enabled = !isMutating,
                                    onClick = {
                                        val qty = if (item.quantityPicked > 0.0) item.quantityPicked else item.quantityRequested
                                        onUpdateItemPicking(order, item, PickingItemStatus.PACKED, qty, "Packed")
                                    }
                                ) {
                                    Icon(Icons.Default.Inventory, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.size(4.dp))
                                    Text("Pack")
                                }
                            }
                            if (canAdjust) {
                                OutlinedButton(enabled = !isMutating, onClick = { adjustingItem = item }) {
                                    Icon(Icons.Default.Scale, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.size(4.dp))
                                    Text("Adjust Wt")
                                }
                            }
                            if (canSubstitute) {
                                OutlinedButton(enabled = !isMutating, onClick = { substitutingItem = item }) {
                                    Icon(Icons.Default.SwapHoriz, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.size(4.dp))
                                    Text("Substitute")
                                }
                            }
                        }
                    }
                }
            }
        }

        // Pricing Totals Card
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Order Snapshot Totals", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    HorizontalDivider()
                    PriceLine("Items Subtotal", OrderValidationEngine.formatOrderAmountInr(order.subtotalPaise))
                    PriceLine("Delivery Fee", OrderValidationEngine.formatOrderAmountInr(order.deliveryFeePaise))
                    if (orderState.settings.gstTaxEnabled || order.taxPaise > 0L) {
                        PriceLine("GST Tax", OrderValidationEngine.formatOrderAmountInr(order.taxPaise))
                    }
                    if (order.discountPaise > 0L) {
                        PriceLine("Discount", "-${OrderValidationEngine.formatOrderAmountInr(order.discountPaise)}")
                    }
                    HorizontalDivider()
                    PriceLine("Grand Total", OrderValidationEngine.formatOrderAmountInr(order.grandTotalPaise), bold = true)
                    PriceLine("Verified Paid", OrderValidationEngine.formatOrderAmountInr(order.verifiedPaidPaise))
                    if (order.balanceDuePaise > 0L) {
                        PriceLine("Balance Due", OrderValidationEngine.formatOrderAmountInr(order.balanceDuePaise), bold = true)
                    }
                }
            }
        }

        // Receipt PDF & Multilingual Notification Templates Card
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Receipt & Customer Communication (EN / GU / HI)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)

                    Button(
                        onClick = {
                            val res = OrderDocumentExporter.generateOrderReceiptPdf(
                                context = context,
                                order = order,
                                items = details.items,
                                businessSettings = workspace.settings,
                                orderSettings = orderState.settings
                            )
                            res.onSuccess { uri ->
                                pdfFeedback = "PDF Receipt ready for ${order.orderNumber}."
                                OrderDocumentExporter.shareFileIntent(context, uri, "application/pdf", "Order Receipt ${order.orderNumber}")
                            }.onFailure { err ->
                                pdfFeedback = err.localizedMessage ?: "Failed to generate PDF receipt."
                            }
                        },
                        modifier = Modifier.fillMaxWidth().testTag("generate_receipt_pdf_button")
                    ) {
                        Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.size(8.dp))
                        Text("Generate & Share PDF Receipt")
                    }
                    if (!pdfFeedback.isNullOrBlank()) {
                        Text(pdfFeedback.orEmpty(), style = MaterialTheme.typography.labelSmall, color = StatusInfo)
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        NotificationLang.entries.forEach { lang ->
                            FilterChip(
                                selected = selectedLang == lang,
                                onClick = { selectedLang = lang },
                                label = { Text(lang.label) }
                            )
                        }
                    }

                    val (msgTitle, msgBody) = remember(order, selectedLang) {
                        NotificationTemplateEngine.buildTitleAndMessage(order, order.orderStatusEnum, selectedLang)
                    }
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(msgTitle, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                            Text(msgBody, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    OutlinedButton(
                        onClick = {
                            clipboard.setText(AnnotatedString("$msgTitle\n$msgBody"))
                            onLogNotificationCopy(order, selectedLang, msgTitle, msgBody)
                        },
                        modifier = Modifier.fillMaxWidth().testTag("copy_notification_template_button")
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.size(6.dp))
                        Text("Copy ${selectedLang.label} WhatsApp Message & Log")
                    }
                }
            }
        }

        // Order Event Timeline
        item {
            Text("Order Audit Timeline (${details.events.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        }
        items(details.events, key = { it.id }) { ev ->
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(ev.action.replace("_", " "), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
                        Text(
                            OrderValidationEngine.formatIstTimestamp(ev.createdAt?.toDate()?.time),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(ev.detail, style = MaterialTheme.typography.bodySmall)
                    Text("By ${ev.actorName} • ${ev.previousOrderStatus} -> ${ev.newOrderStatus}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }

    // Weight / Quantity Adjustment Dialog
    adjustingItem?.let { item ->
        var qtyInput by remember(item.id) { mutableStateOf((if (item.quantityPicked > 0) item.quantityPicked else item.quantityRequested).toString()) }
        var reason by remember(item.id) { mutableStateOf("Actual weighing on shop digital scale") }
        val parsedQty = qtyInput.toDoubleOrNull() ?: item.quantityRequested
        val newTotal = OrderValidationEngine.computeLineTotalPaise(item.unitPricePaiseSnapshot, parsedQty)
        val delta = newTotal - item.lineTotalPaise

        AlertDialog(
            onDismissRequest = { adjustingItem = null },
            title = { Text("Adjust Weight / Qty: ${item.nameEn}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Requested: ${item.quantityRequested} × ${item.optionName} (${OrderValidationEngine.formatOrderAmountInr(item.lineTotalPaise)})")
                    OutlinedTextField(
                        value = qtyInput,
                        onValueChange = { qtyInput = it },
                        label = { Text("Picked Qty (${item.optionName})") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true
                    )
                    Text(
                        text = "Delta: ${if (delta >= 0) "+" else "-"}${OrderValidationEngine.formatOrderAmountInr(kotlin.math.abs(delta))}" +
                            if (delta > 0) " (Requires customer consent)" else "",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (delta > 0) StatusWarning else StatusSuccess
                    )
                    OutlinedTextField(
                        value = reason,
                        onValueChange = { reason = it },
                        label = { Text("Reason") }
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = !isMutating && parsedQty >= 0.0,
                    onClick = {
                        onRecordAdjustment(order, item, parsedQty, reason) {
                            adjustingItem = null
                        }
                    }
                ) { Text("Save Adjustment") }
            },
            dismissButton = {
                TextButton(onClick = { adjustingItem = null }) { Text("Cancel") }
            }
        )
    }

    // Substitution Proposal Dialog
    substitutingItem?.let { item ->
        var search by remember { mutableStateOf("") }
        val candidates = remember(catalogProducts, search, item.productId) {
            catalogProducts.filter {
                it.id != item.productId &&
                    it.active &&
                    it.publicationStatusEnum == PublicationStatus.PUBLISHED &&
                    it.saleOptions.any { opt -> opt.active && OrderValidationEngine.effectiveOptionPricePaise(opt) > 0L } &&
                    (search.isBlank() || it.nameEn.contains(search, true) || it.nameGu.contains(search, true))
            }.take(20)
        }
        var chosenProduct by remember { mutableStateOf<CatalogProduct?>(candidates.firstOrNull()) }
        var chosenOption by remember { mutableStateOf<SaleOption?>(chosenProduct?.saleOptions?.firstOrNull { it.active }) }
        var subQty by remember { mutableStateOf("1.0") }
        var reason by remember { mutableStateOf("Out of fresh stock; nearest fresh alternative available") }

        AlertDialog(
            onDismissRequest = { substitutingItem = null },
            title = { Text("Propose Substitute for ${item.nameEn}") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = search,
                        onValueChange = { search = it },
                        label = { Text("Search published produce") },
                        singleLine = true
                    )
                    candidates.take(6).forEach { cand ->
                        val activeOpt = cand.saleOptions.firstOrNull { it.active && OrderValidationEngine.effectiveOptionPricePaise(it) > 0L }
                        if (activeOpt != null) {
                            val selected = chosenProduct?.id == cand.id
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        chosenProduct = cand
                                        chosenOption = activeOpt
                                    },
                                colors = CardDefaults.cardColors(
                                    containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant
                                )
                            ) {
                                Text(
                                    text = "${cand.nameEn} (${cand.nameGu}) • ${activeOpt.optionName} @ ${OrderValidationEngine.formatOrderAmountInr(OrderValidationEngine.effectiveOptionPricePaise(activeOpt))}",
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }
                    }
                    OutlinedTextField(
                        value = subQty,
                        onValueChange = { subQty = it },
                        label = { Text("Substitute Quantity") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = reason,
                        onValueChange = { reason = it },
                        label = { Text("Reason for customer") }
                    )
                }
            },
            confirmButton = {
                val p = chosenProduct
                val o = chosenOption
                val q = subQty.toDoubleOrNull() ?: 1.0
                Button(
                    enabled = !isMutating && p != null && o != null && q > 0.0,
                    onClick = {
                        if (p != null && o != null) {
                            onProposeSubstitution(order, item, p, o, q, reason) {
                                substitutingItem = null
                            }
                        }
                    }
                ) { Text("Propose & Lock Packing") }
            },
            dismissButton = {
                TextButton(onClick = { substitutingItem = null }) { Text("Cancel") }
            }
        )
    }

    // Request Clarification (ON_HOLD) Dialog
    if (showClarificationDialog) {
        var note by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showClarificationDialog = false },
            title = { Text("Request Customer Clarification") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Places order ${order.orderNumber} On Hold and notifies the customer in-app in Gujarati, Hindi, and English.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it },
                        label = { Text("Clarification Needed (Required)") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth().testTag("clarification_note_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = !isMutating && note.trim().length >= 3,
                    onClick = {
                        showClarificationDialog = false
                        onAdvanceStatus(order, OrderStatus.ON_HOLD, note.trim(), "", "")
                    },
                    modifier = Modifier.testTag("confirm_clarification_button")
                ) {
                    Text("Put On Hold & Notify")
                }
            },
            dismissButton = { TextButton(onClick = { showClarificationDialog = false }) { Text("Cancel") } }
        )
    }

    // Cancel Order Dialog
    if (showCancelDialog) {
        var reason by remember { mutableStateOf("") }
        var restock by remember { mutableStateOf(true) }
        AlertDialog(
            onDismissRequest = { showCancelDialog = false },
            title = { Text("Cancel Order ${order.orderNumber}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = reason,
                        onValueChange = { reason = it },
                        label = { Text("Cancellation Reason (Required)") }
                    )
                    if (order.inventoryCommitted) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = restock, onCheckedChange = { restock = it })
                            Text("Restock committed fresh produce back to inventory", style = MaterialTheme.typography.bodySmall)
                        }
                    } else {
                        Text(
                            text = "Unpaid reserved stock & slot capacity will be released atomically.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = !isMutating && reason.trim().length >= 3,
                    colors = ButtonDefaults.buttonColors(containerColor = StatusDanger),
                    onClick = {
                        onCancelOrder(order, reason, restock) {
                            showCancelDialog = false
                        }
                    }
                ) { Text("Confirm Cancel") }
            },
            dismissButton = { TextButton(onClick = { showCancelDialog = false }) { Text("Keep Order") } }
        )
    }
}

@Composable
private fun PriceLine(label: String, value: String, bold: Boolean = false) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = if (bold) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.bodySmall, fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal)
        Text(value, style = if (bold) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.bodySmall, fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium)
    }
}
