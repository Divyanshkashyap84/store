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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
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
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.BusinessRole
import com.example.data.model.CustomerRecord
import com.example.data.model.DeliveryZone
import com.example.data.model.FulfilmentSlot
import com.example.data.model.FulfilmentType
import com.example.data.model.OrderPaymentStatus
import com.example.data.model.OrderRecord
import com.example.data.model.OrderSettings
import com.example.data.model.OrderWorkspaceState
import com.example.data.model.PermissionKey
import com.example.data.model.Phase1Workspace
import com.example.data.model.RefundRequestRecord
import com.example.data.model.RefundStatus
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusInfo
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning
import com.example.util.CurrencyMath
import com.example.util.OrderDocumentExporter
import com.example.util.OrderValidationEngine
import java.util.UUID

@Composable
fun FulfilmentAndSlotsSettingsScreen(
    workspace: Phase1Workspace,
    orderState: OrderWorkspaceState,
    isMutating: Boolean,
    onSaveSettings: (OrderSettings) -> Unit,
    onSaveZone: (DeliveryZone, () -> Unit) -> Unit,
    onDeleteZone: (String) -> Unit,
    onSaveSlot: (FulfilmentSlot, () -> Unit) -> Unit,
    onDeleteSlot: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val canManage = workspace.effectivePermissions.contains(PermissionKey.ORDERS_FULFILMENT_MANAGE) ||
        workspace.currentRole == BusinessRole.OWNER
    val s = orderState.settings

    var pickupEnabled by remember(s) { mutableStateOf(s.pickupEnabled) }
    var deliveryEnabled by remember(s) { mutableStateOf(s.deliveryEnabled) }
    var autoConfirm by remember(s) { mutableStateOf(s.autoConfirmAfterVerifiedPayment) }
    var gstEnabled by remember(s) { mutableStateOf(s.gstTaxEnabled) }
    var gstPercentText by remember(s) { mutableStateOf((s.gstPercentBps / 100.0).let { if (it <= 0.0) "0" else it.toString() }) }
    var gstin by remember(s) { mutableStateOf(s.gstin) }
    var holdMins by remember(s) { mutableStateOf(s.reservationTimeoutMinutes.toString()) }
    var hoursSummary by remember(s) { mutableStateOf(s.storeHoursSummary) }
    var holidaysCsv by remember(s) { mutableStateOf(s.holidayDatesIso.joinToString(", ")) }

    var editingZone by remember { mutableStateOf<DeliveryZone?>(null) }
    var editingSlot by remember { mutableStateOf<FulfilmentSlot?>(null) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("fulfilment_settings_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text("Store Fulfilment, Slots & Tax Settings", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }

        // Core Order Settings Card
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Core Checkout & Verification Policy", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    SettingSwitchRow(
                        title = "Enable Store Pickup (Vastral)",
                        subtitle = "Customers collect packed orders from 22–23 Swaminarayan Park.",
                        checked = pickupEnabled,
                        enabled = canManage,
                        onCheckedChange = { pickupEnabled = it }
                    )
                    SettingSwitchRow(
                        title = "Enable Local Delivery",
                        subtitle = "Off by default until Owner defines active Ahmedabad/Vastral zones & fees.",
                        checked = deliveryEnabled,
                        enabled = canManage,
                        onCheckedChange = { deliveryEnabled = it }
                    )
                    SettingSwitchRow(
                        title = "Auto-Confirm Order on Verified Payment",
                        subtitle = "If OFF (default), verified orders enter PAYMENT_VERIFIED awaiting staff acceptance.",
                        checked = autoConfirm,
                        enabled = canManage,
                        onCheckedChange = { autoConfirm = it }
                    )
                    SettingSwitchRow(
                        title = "Enable GST Tax Lines",
                        subtitle = "Disabled by default (no invented tax charges).",
                        checked = gstEnabled,
                        enabled = canManage,
                        onCheckedChange = { gstEnabled = it }
                    )
                    if (gstEnabled) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = gstPercentText,
                                onValueChange = { gstPercentText = it },
                                label = { Text("GST %") },
                                enabled = canManage,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(1f),
                                singleLine = true
                            )
                            OutlinedTextField(
                                value = gstin,
                                onValueChange = { gstin = it },
                                label = { Text("GSTIN (Optional)") },
                                enabled = canManage,
                                modifier = Modifier.weight(2f),
                                singleLine = true
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = holdMins,
                            onValueChange = { holdMins = it },
                            label = { Text("Stock Hold (mins)") },
                            enabled = canManage,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = hoursSummary,
                            onValueChange = { hoursSummary = it },
                            label = { Text("Store Hours (IST)") },
                            enabled = canManage,
                            modifier = Modifier.weight(2f),
                            singleLine = true
                        )
                    }
                    OutlinedTextField(
                        value = holidaysCsv,
                        onValueChange = { holidaysCsv = it },
                        label = { Text("Holiday Dates (YYYY-MM-DD, comma-separated)") },
                        enabled = canManage,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (canManage) {
                        Button(
                            enabled = !isMutating,
                            onClick = {
                                val bps = ((gstPercentText.toDoubleOrNull() ?: 0.0) * 100.0).toInt().coerceIn(0, 2800)
                                val holidays = holidaysCsv.split(",").map { it.trim() }.filter { it.length == 10 }
                                onSaveSettings(
                                    s.copy(
                                        pickupEnabled = pickupEnabled,
                                        deliveryEnabled = deliveryEnabled,
                                        autoConfirmAfterVerifiedPayment = autoConfirm,
                                        gstTaxEnabled = gstEnabled,
                                        gstPercentBps = if (gstEnabled) bps else 0,
                                        gstin = gstin.trim(),
                                        reservationTimeoutMinutes = (holdMins.toIntOrNull() ?: 30).coerceIn(5, 180),
                                        storeHoursSummary = hoursSummary.trim(),
                                        holidayDatesIso = holidays
                                    )
                                )
                            },
                            modifier = Modifier.fillMaxWidth().testTag("save_order_settings_button")
                        ) {
                            Text("Save Store Order Rules")
                        }
                    }
                }
            }
        }

        // Delivery Zones Section
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Local Delivery Zones (${orderState.deliveryZones.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                if (canManage) {
                    OutlinedButton(
                        onClick = {
                            editingZone = DeliveryZone(
                                id = "zone_${UUID.randomUUID().toString().take(8)}",
                                zoneName = "Vastral Core",
                                areaSummary = "Swaminarayan Park, Vastral, Mahadev Nagar",
                                minOrderPaise = 200_00L,
                                deliveryFeePaise = 20_00L,
                                freeDeliveryThresholdPaise = 500_00L,
                                estimatedWindowMinutes = 45,
                                active = true
                            )
                        },
                        modifier = Modifier.testTag("add_delivery_zone_button")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.size(4.dp))
                        Text("Add Zone")
                    }
                }
            }
        }
        items(orderState.deliveryZones, key = { it.id }) { zone ->
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(zone.zoneName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(zone.areaSummary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            text = "Min: ${OrderValidationEngine.formatOrderAmountInr(zone.minOrderPaise)} • Fee: ${OrderValidationEngine.formatOrderAmountInr(zone.deliveryFeePaise)} • Free >= ${OrderValidationEngine.formatOrderAmountInr(zone.freeDeliveryThresholdPaise)}",
                            style = MaterialTheme.typography.labelSmall
                        )
                        StatusPill(if (zone.active) "Active" else "Inactive", if (zone.active) StatusSuccess else StatusWarning)
                    }
                    if (canManage) {
                        Row {
                            TextButton(onClick = { editingZone = zone }) { Text("Edit") }
                            IconButton(onClick = { onDeleteZone(zone.id) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete zone", tint = StatusDanger)
                            }
                        }
                    }
                }
            }
        }

        // Fulfilment Time Slots Section
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Pickup & Delivery Slots (${orderState.fulfilmentSlots.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                if (canManage) {
                    OutlinedButton(
                        onClick = {
                            editingSlot = FulfilmentSlot(
                                id = "slot_${UUID.randomUUID().toString().take(8)}",
                                fulfilmentType = FulfilmentType.PICKUP.wireValue,
                                dateIso = OrderValidationEngine.todayIsoIst(),
                                windowLabel = "05:00 PM – 08:00 PM IST",
                                maxOrders = 30,
                                reservedOrders = 0,
                                active = true
                            )
                        },
                        modifier = Modifier.testTag("add_fulfilment_slot_button")
                    ) {
                        Icon(Icons.Default.Schedule, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.size(4.dp))
                        Text("Add Slot")
                    }
                }
            }
        }
        items(orderState.fulfilmentSlots, key = { it.id }) { slot ->
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("${slot.dateIso} • ${slot.windowLabel}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(
                            text = "${slot.fulfilmentTypeEnum.label} • Booked: ${slot.reservedOrders} / ${slot.maxOrders}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        StatusPill(if (slot.active) "Open" else "Closed", if (slot.active) StatusSuccess else StatusWarning)
                    }
                    if (canManage) {
                        Row {
                            TextButton(onClick = { editingSlot = slot }) { Text("Edit") }
                            IconButton(onClick = { onDeleteSlot(slot.id) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete slot", tint = StatusDanger)
                            }
                        }
                    }
                }
            }
        }
    }

    editingZone?.let { z ->
        var name by remember(z.id) { mutableStateOf(z.zoneName) }
        var areas by remember(z.id) { mutableStateOf(z.areaSummary) }
        var minInr by remember(z.id) { mutableStateOf(CurrencyMath.formatPaisePlain(z.minOrderPaise)) }
        var feeInr by remember(z.id) { mutableStateOf(CurrencyMath.formatPaisePlain(z.deliveryFeePaise)) }
        var freeInr by remember(z.id) { mutableStateOf(CurrencyMath.formatPaisePlain(z.freeDeliveryThresholdPaise)) }
        var active by remember(z.id) { mutableStateOf(z.active) }

        AlertDialog(
            onDismissRequest = { editingZone = null },
            title = { Text("Delivery Zone") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Zone Name") }, singleLine = true)
                    OutlinedTextField(value = areas, onValueChange = { areas = it }, label = { Text("Areas / Societies Covered") })
                    OutlinedTextField(value = minInr, onValueChange = { minInr = it }, label = { Text("Min Order (INR)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                    OutlinedTextField(value = feeInr, onValueChange = { feeInr = it }, label = { Text("Delivery Fee (INR)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                    OutlinedTextField(value = freeInr, onValueChange = { freeInr = it }, label = { Text("Free Delivery Over (INR, 0=none)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                    SettingSwitchRow("Zone Active", "", active, true) { active = it }
                }
            },
            confirmButton = {
                Button(
                    enabled = !isMutating && name.isNotBlank(),
                    onClick = {
                        onSaveZone(
                            z.copy(
                                zoneName = name.trim(),
                                areaSummary = areas.trim(),
                                minOrderPaise = CurrencyMath.parseRupeesToPaise(minInr) ?: 0L,
                                deliveryFeePaise = CurrencyMath.parseRupeesToPaise(feeInr) ?: 0L,
                                freeDeliveryThresholdPaise = CurrencyMath.parseRupeesToPaise(freeInr) ?: 0L,
                                active = active
                            )
                        ) { editingZone = null }
                    }
                ) { Text("Save Zone") }
            },
            dismissButton = { TextButton(onClick = { editingZone = null }) { Text("Cancel") } }
        )
    }

    editingSlot?.let { slot ->
        var type by remember(slot.id) { mutableStateOf(slot.fulfilmentTypeEnum) }
        var dateIso by remember(slot.id) { mutableStateOf(slot.dateIso) }
        var window by remember(slot.id) { mutableStateOf(slot.windowLabel) }
        var maxOrders by remember(slot.id) { mutableStateOf(slot.maxOrders.toString()) }
        var active by remember(slot.id) { mutableStateOf(slot.active) }

        AlertDialog(
            onDismissRequest = { editingSlot = null },
            title = { Text("Fulfilment Time Slot") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FulfilmentType.entries.forEach { ft ->
                            FilterChip(selected = type == ft, onClick = { type = ft }, label = { Text(ft.label) })
                        }
                    }
                    OutlinedTextField(value = dateIso, onValueChange = { dateIso = it }, label = { Text("Date (YYYY-MM-DD)") }, singleLine = true)
                    OutlinedTextField(value = window, onValueChange = { window = it }, label = { Text("Window Label") }, singleLine = true)
                    OutlinedTextField(value = maxOrders, onValueChange = { maxOrders = it }, label = { Text("Max Orders Capacity") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
                    SettingSwitchRow("Slot Active", "", active, true) { active = it }
                }
            },
            confirmButton = {
                Button(
                    enabled = !isMutating && window.isNotBlank() && dateIso.length == 10,
                    onClick = {
                        onSaveSlot(
                            slot.copy(
                                fulfilmentType = type.wireValue,
                                dateIso = dateIso.trim(),
                                windowLabel = window.trim(),
                                maxOrders = (maxOrders.toIntOrNull() ?: 25).coerceAtLeast(1),
                                active = active
                            )
                        ) { editingSlot = null }
                    }
                ) { Text("Save Slot") }
            },
            dismissButton = { TextButton(onClick = { editingSlot = null }) { Text("Cancel") } }
        )
    }
}

@Composable
fun RefundManagementScreen(
    workspace: Phase1Workspace,
    orderState: OrderWorkspaceState,
    isMutating: Boolean,
    onUpdateRefund: (RefundRequestRecord, RefundStatus, String, String, () -> Unit) -> Unit,
    onOpenOrderById: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val canManage = workspace.effectivePermissions.contains(PermissionKey.ORDERS_REFUNDS_MANAGE)
    var activeRefund by remember { mutableStateOf<RefundRequestRecord?>(null) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp)
            .testTag("refund_management_screen"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Refund Requests (${orderState.refundRequests.size})", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text(
            text = "Only verified paid orders can generate refunds. An outgoing UPI / bank reference is required to mark any refund REFUNDED.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        if (orderState.refundRequests.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("No refund requests recorded.", style = MaterialTheme.typography.bodyMedium)
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(orderState.refundRequests, key = { it.id }) { ref ->
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(ref.orderNumber, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(
                                    text = OrderValidationEngine.formatOrderAmountInr(ref.refundAmountPaise),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = StatusDanger
                                )
                            }
                            Text("${ref.customerName} (${ref.customerMobile})", style = MaterialTheme.typography.bodySmall)
                            Text("Reason: ${ref.reason}", style = MaterialTheme.typography.bodySmall)
                            if (ref.outgoingRefundReference.isNotBlank()) {
                                Text("Outgoing Ref: ${ref.outgoingRefundReference}", style = MaterialTheme.typography.labelMedium, color = StatusSuccess)
                            }
                            StatusPill(
                                text = ref.refundStatusEnum.label,
                                color = when (ref.refundStatusEnum) {
                                    RefundStatus.REFUNDED -> StatusSuccess
                                    RefundStatus.REJECTED -> StatusDanger
                                    else -> StatusWarning
                                }
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = { onOpenOrderById(ref.orderId) }, modifier = Modifier.weight(1f)) {
                                    Text("View Order")
                                }
                                if (canManage && ref.refundStatusEnum != RefundStatus.REFUNDED) {
                                    Button(onClick = { activeRefund = ref }, modifier = Modifier.weight(1f)) {
                                        Text("Process Refund")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    activeRefund?.let { ref ->
        var nextStatus by remember(ref.id) { mutableStateOf(RefundStatus.REFUNDED) }
        var outgoingRef by remember(ref.id) { mutableStateOf(ref.outgoingRefundReference) }
        var notes by remember(ref.id) { mutableStateOf(ref.merchantNotes) }
        AlertDialog(
            onDismissRequest = { activeRefund = null },
            title = { Text("Update Refund: ${ref.orderNumber}") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Amount: ${OrderValidationEngine.formatOrderAmountInr(ref.refundAmountPaise)} to ${ref.customerName}")
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(RefundStatus.UNDER_REVIEW, RefundStatus.APPROVED, RefundStatus.REFUND_PROCESSING, RefundStatus.REFUNDED, RefundStatus.REJECTED).forEach { st ->
                            FilterChip(selected = nextStatus == st, onClick = { nextStatus = st }, label = { Text(st.label) })
                        }
                    }
                    OutlinedTextField(
                        value = outgoingRef,
                        onValueChange = { outgoingRef = it },
                        label = { Text(if (nextStatus == RefundStatus.REFUNDED) "Outgoing UPI / Bank UTR (Required)" else "Reference (Optional)") },
                        singleLine = true
                    )
                    OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Merchant Notes") })
                }
            },
            confirmButton = {
                Button(
                    enabled = !isMutating && (nextStatus != RefundStatus.REFUNDED || outgoingRef.trim().length >= 3),
                    onClick = {
                        onUpdateRefund(ref, nextStatus, outgoingRef, notes) { activeRefund = null }
                    }
                ) { Text("Update") }
            },
            dismissButton = { TextButton(onClick = { activeRefund = null }) { Text("Cancel") } }
        )
    }
}

@Composable
fun CustomersCrmScreen(
    customers: List<CustomerRecord>,
    orders: List<OrderRecord>,
    onOpenOrder: (OrderRecord) -> Unit,
    modifier: Modifier = Modifier
) {
    var query by remember { mutableStateOf("") }
    var selectedCustomer by remember { mutableStateOf<CustomerRecord?>(null) }

    val filtered = remember(customers, query) {
        val q = query.trim().lowercase()
        if (q.isBlank()) customers else customers.filter {
            it.fullName.lowercase().contains(q) || it.mobile.contains(q) || it.defaultAddress.lowercase().contains(q)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp)
            .testTag("customers_crm_screen"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Customers CRM (${filtered.size})", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("Search customer name, mobile, Vastral address...") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        if (filtered.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.People, contentDescription = null, modifier = Modifier.size(36.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("No customer records yet.", style = MaterialTheme.typography.bodyMedium)
                }
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(filtered, key = { it.id }) { cust ->
                    Card(
                        modifier = Modifier.fillMaxWidth().clickable { selectedCustomer = cust },
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(cust.fullName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(
                                    text = OrderValidationEngine.formatOrderAmountInr(cust.lifetimeVerifiedSpendPaise),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = StatusSuccess
                                )
                            }
                            Text("${cust.mobile}${if (cust.email.isNotBlank()) " • ${cust.email}" else ""}", style = MaterialTheme.typography.bodySmall)
                            if (cust.defaultAddress.isNotBlank()) {
                                Text("Address: ${cust.defaultAddress}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(
                                text = "${cust.verifiedOrdersCount} verified order(s) / ${cust.totalOrders} total",
                                style = MaterialTheme.typography.labelSmall,
                                color = StatusInfo
                            )
                        }
                    }
                }
            }
        }
    }

    selectedCustomer?.let { cust ->
        val custOrders = remember(orders, cust.id) { orders.filter { it.customerId == cust.id } }
        AlertDialog(
            onDismissRequest = { selectedCustomer = null },
            title = { Text("${cust.fullName} • Order History") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Verified Lifetime Spend: ${OrderValidationEngine.formatOrderAmountInr(cust.lifetimeVerifiedSpendPaise)}", fontWeight = FontWeight.Bold)
                    if (custOrders.isEmpty()) {
                        Text("No orders matched.")
                    } else {
                        custOrders.forEach { ord ->
                            Card(
                                modifier = Modifier.fillMaxWidth().clickable {
                                    selectedCustomer = null
                                    onOpenOrder(ord)
                                },
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text("${ord.orderNumber} • ${OrderValidationEngine.formatOrderAmountInr(ord.grandTotalPaise)}", fontWeight = FontWeight.SemiBold)
                                    Text("Order: ${ord.orderStatusEnum.label} | Pay: ${ord.paymentStatusEnum.label}", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { selectedCustomer = null }) { Text("Close") } }
        )
    }
}

@Composable
fun OrderReportsScreen(
    orderState: OrderWorkspaceState,
    onOpenOrder: (OrderRecord) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var rangeLabel by remember { mutableStateOf("All") }
    var exportNotice by remember { mutableStateOf<String?>(null) }

    val nowMs = System.currentTimeMillis()
    val filtered = remember(orderState.orders, rangeLabel) {
        val cutoffMs = when (rangeLabel) {
            "Today" -> nowMs - 24 * 3600_000L
            "7 Days" -> nowMs - 7 * 24 * 3600_000L
            "30 Days" -> nowMs - 30 * 24 * 3600_000L
            else -> 0L
        }
        orderState.orders.filter { o ->
            val created = o.createdAt?.toDate()?.time ?: nowMs
            cutoffMs == 0L || created >= cutoffMs
        }
    }

    val verifiedOnly = remember(filtered) {
        filtered.filter { it.paymentStatusEnum == OrderPaymentStatus.VERIFIED }
    }
    val verifiedSum = verifiedOnly.sumOf { it.verifiedPaidPaise }
    val pickupCount = verifiedOnly.count { it.fulfilmentTypeEnum == FulfilmentType.PICKUP }
    val deliveryCount = verifiedOnly.count { it.fulfilmentTypeEnum == FulfilmentType.DELIVERY }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("order_reports_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("Verified Order Reports & CSV Export", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(
                text = "Revenue metrics below strictly count merchant-verified paid orders only.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Today", "7 Days", "30 Days", "All").forEach { lbl ->
                    FilterChip(selected = rangeLabel == lbl, onClick = { rangeLabel = lbl }, label = { Text(lbl) })
                }
            }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Report Summary ($rangeLabel)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    HorizontalDivider()
                    ReportRow("Total Orders in Period", filtered.size.toString())
                    ReportRow("Merchant-Verified Paid Orders", verifiedOnly.size.toString())
                    ReportRow("Verified Collected Revenue", OrderValidationEngine.formatOrderAmountInr(verifiedSum))
                    ReportRow("Verified Pickup Orders", pickupCount.toString())
                    ReportRow("Verified Delivery Orders", deliveryCount.toString())
                    Spacer(Modifier.size(4.dp))
                    Button(
                        enabled = filtered.isNotEmpty(),
                        onClick = {
                            val res = OrderDocumentExporter.exportOrdersCsvReport(context, rangeLabel, filtered)
                            res.onSuccess { uri ->
                                exportNotice = "CSV exported (${filtered.size} orders)."
                                OrderDocumentExporter.shareFileIntent(context, uri, "text/csv", "BAJRANG Orders CSV ($rangeLabel)")
                            }.onFailure { err ->
                                exportNotice = err.localizedMessage ?: "CSV export failed."
                            }
                        },
                        modifier = Modifier.fillMaxWidth().testTag("export_orders_csv_button")
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.size(6.dp))
                        Text("Export Filtered CSV")
                    }
                    if (!exportNotice.isNullOrBlank()) {
                        Text(exportNotice.orEmpty(), style = MaterialTheme.typography.labelSmall, color = StatusInfo)
                    }
                }
            }
        }
        items(verifiedOnly.take(30), key = { it.id }) { ord ->
            OrderQueueCard(order = ord, onOpenOrder = { onOpenOrder(ord) })
        }
    }
}

@Composable
private fun ReportRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            if (subtitle.isNotBlank()) {
                Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange, enabled = enabled)
    }
}
