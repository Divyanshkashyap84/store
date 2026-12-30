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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.AddShoppingCart
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.FulfilmentType
import com.example.data.model.OrderDashboardMetrics
import com.example.data.model.OrderPaymentStatus
import com.example.data.model.OrderQueueFilter
import com.example.data.model.OrderQueueTab
import com.example.data.model.OrderRecord
import com.example.data.model.OrderStatus
import com.example.data.model.OrderWorkspaceState
import com.example.data.model.PermissionKey
import com.example.data.model.Phase1Workspace
import com.example.ui.navigation.AdminDestination
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusInfo
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning
import com.example.util.OrderValidationEngine

@Composable
fun OrderDashboardScreen(
    workspace: Phase1Workspace,
    orderState: OrderWorkspaceState,
    metrics: OrderDashboardMetrics,
    isMutating: Boolean,
    onExpireStaleReservations: () -> Unit,
    onOpenOrderDetail: (OrderRecord) -> Unit,
    onApplyQueueTab: (OrderQueueTab) -> Unit,
    onNavigate: (AdminDestination) -> Unit,
    modifier: Modifier = Modifier
) {
    val canCreate = workspace.effectivePermissions.contains(PermissionKey.ORDERS_CREATE)
    val canManageFulfilment = workspace.effectivePermissions.contains(PermissionKey.ORDERS_FULFILMENT_MANAGE)
    val staleCount = orderState.reservations.count {
        val now = System.currentTimeMillis()
        it.expiresAtMs in 1 until now && it.statusEnum.wireValue in listOf("ACTIVE", "PAYMENT_PENDING")
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("order_dashboard_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Operational Hero Banner
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                shape = MaterialTheme.shapes.large,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Order & Fulfilment Operations",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = "Payment verification & kitchen fulfilment remain strictly separated.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                            )
                        }
                        Icon(
                            Icons.AutoMirrored.Filled.ReceiptLong,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(32.dp)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Surface(
                            color = if (orderState.settings.pickupEnabled) StatusSuccess.copy(alpha = 0.16f) else StatusWarning.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = if (orderState.settings.pickupEnabled) "Pickup Active" else "Pickup Off",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (orderState.settings.pickupEnabled) StatusSuccess else StatusWarning,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                        Surface(
                            color = if (orderState.settings.deliveryEnabled) StatusSuccess.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = if (orderState.settings.deliveryEnabled) "Delivery Active" else "Delivery Owner-Config",
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                        Surface(
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.7f),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = if (orderState.settings.autoConfirmAfterVerifiedPayment) "Auto-Confirm On" else "Staff Accept Mode",
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = { onApplyQueueTab(OrderQueueTab.ALL) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("open_order_queues_button")
                        ) {
                            Text("Order Queues (${metrics.totalOrders})")
                        }
                        if (canCreate) {
                            OutlinedButton(
                                onClick = { onNavigate(AdminDestination.CHECKOUT_TEST_CONSOLE) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("open_checkout_console_button")
                            ) {
                                Icon(Icons.Default.AddShoppingCart, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.size(6.dp))
                                Text("Checkout Console")
                            }
                        }
                    }
                    if (canManageFulfilment) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                onClick = { onNavigate(AdminDestination.FULFILMENT_SETTINGS) },
                                modifier = Modifier.weight(1f).testTag("open_fulfilment_settings_button")
                            ) {
                                Icon(Icons.Default.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.size(6.dp))
                                Text("Slots & Zones")
                            }
                            OutlinedButton(
                                onClick = { onNavigate(AdminDestination.ORDER_REPORTS) },
                                modifier = Modifier.weight(1f).testTag("open_order_reports_button")
                            ) {
                                Text("Reports & CSV")
                            }
                        }
                    }
                }
            }
        }

        // Needs Attention Bar
        if (metrics.paymentReviewOrders > 0 || metrics.awaitingAcceptanceOrders > 0 || metrics.approvalNeededOrders > 0 || staleCount > 0) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = MaterialTheme.shapes.medium
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.NotificationsActive, contentDescription = null, tint = StatusWarning)
                            Text("Needs Immediate Attention", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        }
                        if (metrics.paymentReviewOrders > 0) {
                            AttentionActionRow(
                                label = "${metrics.paymentReviewOrders} order(s) have screenshots awaiting merchant verification",
                                actionLabel = "Payment Queue",
                                onClick = { onNavigate(AdminDestination.INCOMING_SUBMISSIONS) }
                            )
                        }
                        if (metrics.awaitingAcceptanceOrders > 0) {
                            AttentionActionRow(
                                label = "${metrics.awaitingAcceptanceOrders} verified order(s) awaiting kitchen acceptance",
                                actionLabel = "Accept Queue",
                                onClick = { onApplyQueueTab(OrderQueueTab.TO_ACCEPT) }
                            )
                        }
                        if (metrics.approvalNeededOrders > 0) {
                            AttentionActionRow(
                                label = "${metrics.approvalNeededOrders} order(s) pending customer substitution/weight consent",
                                actionLabel = "Review",
                                onClick = { onApplyQueueTab(OrderQueueTab.APPROVAL_NEEDED) }
                            )
                        }
                        if (staleCount > 0) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "$staleCount unpaid reservation(s) timed out",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = StatusDanger,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(
                                    enabled = !isMutating,
                                    onClick = onExpireStaleReservations,
                                    modifier = Modifier.testTag("release_stale_reservations_button")
                                ) {
                                    Icon(Icons.Default.DeleteSweep, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.size(4.dp))
                                    Text("Release Holds")
                                }
                            }
                        }
                    }
                }
            }
        }

        // 12 KPI Cards
        item {
            Text("Live Operational KPIs (12)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                KpiPairRow("Total Orders", metrics.totalOrders.toString(), StatusInfo, { onApplyQueueTab(OrderQueueTab.ALL) },
                    "Today (IST)", metrics.todayOrders.toString(), StatusInfo, { onApplyQueueTab(OrderQueueTab.ALL) })
                KpiPairRow("Pending Payment", metrics.pendingPaymentOrders.toString(), StatusWarning, { onApplyQueueTab(OrderQueueTab.PENDING_PAYMENT) },
                    "Payment Review", metrics.paymentReviewOrders.toString(), StatusWarning, { onApplyQueueTab(OrderQueueTab.PAYMENT_REVIEW) })
                KpiPairRow("To Accept", metrics.awaitingAcceptanceOrders.toString(), StatusInfo, { onApplyQueueTab(OrderQueueTab.TO_ACCEPT) },
                    "Preparing / Pack", metrics.preparingOrders.toString(), StatusInfo, { onApplyQueueTab(OrderQueueTab.PREPARING) })
                KpiPairRow("Ready / Out", metrics.readyOrOutOrders.toString(), StatusSuccess, { onApplyQueueTab(OrderQueueTab.READY_OR_DISPATCHED) },
                    "Completed", metrics.completedOrders.toString(), StatusSuccess, { onApplyQueueTab(OrderQueueTab.COMPLETED) })
                KpiPairRow("Cancelled", metrics.cancelledOrders.toString(), StatusDanger, { onApplyQueueTab(OrderQueueTab.CANCELLED) },
                    "Approvals Needed", metrics.approvalNeededOrders.toString(), StatusWarning, { onApplyQueueTab(OrderQueueTab.APPROVAL_NEEDED) })
                KpiPairRow("Active Stock Holds", metrics.activeReservationsCount.toString(), StatusInfo, { onApplyQueueTab(OrderQueueTab.PENDING_PAYMENT) },
                    "Open Refunds", metrics.openRefundsCount.toString(), StatusDanger, { onNavigate(AdminDestination.REFUND_MANAGEMENT) })
            }
        }

        // 5 Verified Financial Metrics Card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = MaterialTheme.shapes.medium
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Financial Summary (5 Verified Metrics)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(
                        text = "Collected & Net Revenue strictly exclude unverified screenshots or pending payments.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    HorizontalDivider()
                    FinancialRow("1. Gross Active Order Volume", OrderValidationEngine.formatOrderAmountInr(metrics.grossOrderVolumePaise), MaterialTheme.colorScheme.onSurface)
                    FinancialRow("2. Verified Collected Payments", OrderValidationEngine.formatOrderAmountInr(metrics.verifiedCollectedPaise), StatusSuccess)
                    FinancialRow("3. Pending Payment Verification", OrderValidationEngine.formatOrderAmountInr(metrics.pendingVerificationPaise), StatusWarning)
                    FinancialRow("4. Completed Refunds", OrderValidationEngine.formatOrderAmountInr(metrics.refundedPaise), StatusDanger)
                    FinancialRow("5. Net Verified Revenue", OrderValidationEngine.formatOrderAmountInr(metrics.netVerifiedRevenuePaise), MaterialTheme.colorScheme.primary)
                }
            }
        }

        // Recent Orders
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Recent Orders", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                TextButton(onClick = { onApplyQueueTab(OrderQueueTab.ALL) }) {
                    Text("View All")
                }
            }
        }
        if (orderState.orders.isEmpty()) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ReceiptLong, contentDescription = null, modifier = Modifier.size(36.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("No customer orders recorded yet.", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            text = "Use the Checkout & Tracking Test Console to place a real order and verify payment handoff.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(orderState.orders.take(8), key = { it.id }) { order ->
                OrderQueueCard(
                    order = order,
                    onOpenOrder = { onOpenOrderDetail(order) },
                    onReviewPayment = { onNavigate(AdminDestination.INCOMING_SUBMISSIONS) }
                )
            }
        }
    }
}

@Composable
fun OrderQueuesScreen(
    workspace: Phase1Workspace,
    orderState: OrderWorkspaceState,
    filter: OrderQueueFilter,
    filteredOrders: List<OrderRecord>,
    isMutating: Boolean,
    onUpdateFilter: ((OrderQueueFilter) -> OrderQueueFilter) -> Unit,
    onResetFilter: () -> Unit,
    onOpenOrderDetail: (OrderRecord) -> Unit,
    onAcceptOrder: (OrderRecord) -> Unit,
    onReviewPayment: (OrderRecord) -> Unit,
    onExpireStaleReservations: () -> Unit,
    openSupportCount: Int = 0,
    onOpenSupportInbox: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag("order_queues_screen"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Live Order Queues (${filteredOrders.size})", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (onOpenSupportInbox != null) {
                    TextButton(
                        onClick = onOpenSupportInbox,
                        modifier = Modifier.testTag("queue_support_inbox_button")
                    ) {
                        Text("Support ($openSupportCount)")
                    }
                }
                TextButton(
                    enabled = !isMutating,
                    onClick = onExpireStaleReservations
                ) {
                    Text("Cleanup Holds")
                }
            }
        }

        OutlinedTextField(
            value = filter.query,
            onValueChange = { q -> onUpdateFilter { it.copy(query = q) } },
            placeholder = { Text("Search order #, customer, phone, UTR, zone...") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            trailingIcon = {
                if (filter.query.isNotBlank()) {
                    IconButton(onClick = { onUpdateFilter { it.copy(query = "") } }) {
                        Icon(Icons.Default.Clear, contentDescription = "Clear search")
                    }
                }
            },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("order_queue_search_input")
        )

        // Queue Tabs
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OrderQueueTab.entries.forEach { tab ->
                FilterChip(
                    selected = filter.tab == tab,
                    onClick = { onUpdateFilter { it.copy(tab = tab) } },
                    label = { Text(tab.label) },
                    modifier = Modifier.testTag("order_tab_${tab.name.lowercase()}")
                )
            }
        }

        // Fulfilment Mode Filter
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilterChip(
                selected = filter.fulfilmentType == null,
                onClick = { onUpdateFilter { it.copy(fulfilmentType = null) } },
                label = { Text("All Modes") }
            )
            FilterChip(
                selected = filter.fulfilmentType == FulfilmentType.PICKUP,
                onClick = { onUpdateFilter { it.copy(fulfilmentType = FulfilmentType.PICKUP) } },
                label = { Text("Pickup") },
                leadingIcon = { Icon(Icons.Default.Storefront, contentDescription = null, modifier = Modifier.size(16.dp)) }
            )
            FilterChip(
                selected = filter.fulfilmentType == FulfilmentType.DELIVERY,
                onClick = { onUpdateFilter { it.copy(fulfilmentType = FulfilmentType.DELIVERY) } },
                label = { Text("Delivery") },
                leadingIcon = { Icon(Icons.Default.LocalShipping, contentDescription = null, modifier = Modifier.size(16.dp)) }
            )
            if (filter.query.isNotBlank() || filter.tab != OrderQueueTab.ALL || filter.fulfilmentType != null) {
                TextButton(onClick = onResetFilter) { Text("Reset") }
            }
        }

        if (filteredOrders.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.AutoMirrored.Filled.ReceiptLong, contentDescription = null, modifier = Modifier.size(40.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("No orders match this queue filter.", style = MaterialTheme.typography.bodyMedium)
                }
            }
        } else {
            val canAccept = workspace.effectivePermissions.contains(PermissionKey.ORDERS_ACCEPT)
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                items(filteredOrders, key = { it.id }) { order ->
                    OrderQueueCard(
                        order = order,
                        onOpenOrder = { onOpenOrderDetail(order) },
                        onAcceptOrder = if (canAccept && order.paymentStatusEnum == OrderPaymentStatus.VERIFIED &&
                            order.orderStatusEnum in listOf(OrderStatus.PAYMENT_VERIFIED, OrderStatus.CONFIRMED)
                        ) { { onAcceptOrder(order) } } else null,
                        onReviewPayment = if (order.paymentStatusEnum == OrderPaymentStatus.PAYMENT_REVIEW) {
                            { onReviewPayment(order) }
                        } else null
                    )
                }
            }
        }
    }
}

@Composable
fun OrderQueueCard(
    order: OrderRecord,
    onOpenOrder: () -> Unit,
    onAcceptOrder: (() -> Unit)? = null,
    onReviewPayment: (() -> Unit)? = null
) {
    val payColor = when (order.paymentStatusEnum) {
        OrderPaymentStatus.VERIFIED -> StatusSuccess
        OrderPaymentStatus.PAYMENT_REVIEW -> StatusWarning
        OrderPaymentStatus.REJECTED, OrderPaymentStatus.EXPIRED, OrderPaymentStatus.REFUND_PENDING -> StatusDanger
        else -> StatusInfo
    }
    val orderColor = when (order.orderStatusEnum) {
        OrderStatus.COMPLETED, OrderStatus.READY_FOR_PICKUP, OrderStatus.OUT_FOR_DELIVERY -> StatusSuccess
        OrderStatus.PAYMENT_REVIEW, OrderStatus.ON_HOLD, OrderStatus.PAYMENT_VERIFIED -> StatusWarning
        OrderStatus.CANCELLED, OrderStatus.REFUND_PENDING, OrderStatus.DELIVERY_FAILED -> StatusDanger
        else -> StatusInfo
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenOrder)
            .testTag("order_card_${order.orderNumber}"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = MaterialTheme.shapes.medium
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(order.orderNumber, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        text = "${order.customerName} • ${order.customerMobile}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = OrderValidationEngine.formatOrderAmountInr(order.grandTotalPaise),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            // Dual independent status badges
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                StatusPill("Pay: ${order.paymentStatusEnum.label}", payColor)
                StatusPill("Order: ${order.orderStatusEnum.label}", orderColor)
                StatusPill(
                    text = if (order.fulfilmentTypeEnum == FulfilmentType.PICKUP) "Pickup" else "Delivery",
                    color = MaterialTheme.colorScheme.secondary
                )
                if (order.hasPendingCustomerApproval) {
                    StatusPill("Consent Needed", StatusWarning)
                }
                if (order.balanceDuePaise > 0L && order.paymentStatusEnum == OrderPaymentStatus.VERIFIED) {
                    StatusPill("Balance Due: ${OrderValidationEngine.formatOrderAmountInr(order.balanceDuePaise)}", StatusDanger)
                }
            }

            Text(
                text = buildString {
                    append(OrderValidationEngine.formatIstTimestamp(order.createdAt?.toDate()?.time))
                    if (order.slotWindowLabel.isNotBlank()) {
                        append(" • Slot: ${order.slotDateIso} ${order.slotWindowLabel}")
                    }
                    if (order.verifiedTransactionRef.isNotBlank()) {
                        append(" • UTR: ${order.verifiedTransactionRef}")
                    }
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onOpenOrder, modifier = Modifier.weight(1f)) {
                    Text("Open Order")
                }
                if (onReviewPayment != null) {
                    Button(onClick = onReviewPayment, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.Payments, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.size(4.dp))
                        Text("Verify Pay")
                    }
                }
                if (onAcceptOrder != null) {
                    Button(onClick = onAcceptOrder, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.size(4.dp))
                        Text("Accept")
                    }
                }
            }
        }
    }
}

@Composable
fun StatusPill(text: String, color: Color) {
    Surface(
        color = color.copy(alpha = 0.14f),
        shape = RoundedCornerShape(6.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

@Composable
private fun KpiPairRow(
    t1: String, v1: String, c1: Color, onClick1: () -> Unit,
    t2: String, v2: String, c2: Color, onClick2: () -> Unit
) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        KpiCard(t1, v1, c1, onClick1, Modifier.weight(1f))
        KpiCard(t2, v2, c2, onClick2, Modifier.weight(1f))
    }
}

@Composable
private fun KpiCard(title: String, value: String, accent: Color, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier.clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = accent)
        }
    }
}

@Composable
private fun FinancialRow(label: String, value: String, color: Color) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = color)
    }
}

@Composable
private fun AttentionActionRow(label: String, actionLabel: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(Icons.Default.WarningAmber, contentDescription = null, tint = StatusWarning, modifier = Modifier.size(16.dp))
            Text(label, style = MaterialTheme.typography.bodySmall)
        }
        TextButton(onClick = onClick) { Text(actionLabel) }
    }
}
