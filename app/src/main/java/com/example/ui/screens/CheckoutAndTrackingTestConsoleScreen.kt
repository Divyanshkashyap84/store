package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddShoppingCart
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.TrackChanges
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
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.firebase.SelectedOrderDetailStreams
import com.example.data.model.CatalogProduct
import com.example.data.model.CustomerApprovalStatus
import com.example.data.model.FulfilmentType
import com.example.data.model.MerchantPaymentSettings
import com.example.data.model.MerchantQrVersion
import com.example.data.model.OrderAdjustmentRecord
import com.example.data.model.OrderPaymentStatus
import com.example.data.model.OrderRecord
import com.example.data.model.OrderStatus
import com.example.data.model.OrderSubstitutionRecord
import com.example.data.model.OrderWorkspaceState
import com.example.data.model.PaymentWorkspaceState
import com.example.data.model.PublicationStatus
import com.example.data.model.QrVersionStatus
import com.example.data.model.SaleOption
import com.example.data.model.ValidatedCartSummary
import com.example.data.model.WebsiteVisibility
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusInfo
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning
import com.example.ui.viewmodel.CheckoutConsoleState
import com.example.util.CurrencyMath
import com.example.util.ImageEncodingUtils
import com.example.util.OrderValidationEngine
import java.io.ByteArrayOutputStream

@Composable
fun CheckoutAndTrackingTestConsoleScreen(
    catalogProducts: List<CatalogProduct>,
    orderState: OrderWorkspaceState,
    paymentState: PaymentWorkspaceState,
    checkoutState: CheckoutConsoleState,
    validatedCart: ValidatedCartSummary,
    selectedTrackingDetails: SelectedOrderDetailStreams,
    isMutating: Boolean,
    onUpdateCheckout: ((CheckoutConsoleState) -> CheckoutConsoleState) -> Unit,
    onAddCartLine: (CatalogProduct, SaleOption) -> Unit,
    onSetCartLineQty: (String, String, Double) -> Unit,
    onClearCart: () -> Unit,
    onPlaceOrder: (MerchantQrVersion?, MerchantPaymentSettings) -> Unit,
    onSubmitEvidence: (OrderRecord, com.example.data.model.PaymentIntent, String, String, Long, String, ByteArray, () -> Unit) -> Unit,
    onSelectOrderForTracking: (String) -> Unit,
    onRespondSubstitution: (OrderRecord, OrderSubstitutionRecord, Boolean) -> Unit,
    onRespondAdjustment: (OrderRecord, OrderAdjustmentRecord, Boolean) -> Unit,
    onOpenOrderInPaymentQueue: (OrderRecord) -> Unit,
    onOpenOrderDetailInAdmin: (OrderRecord) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    val activeQr = remember(paymentState.qrVersions, paymentState.settings.activeQrVersionId) {
        paymentState.qrVersions.firstOrNull {
            it.id == paymentState.settings.activeQrVersionId || it.qrStatusEnum == QrVersionStatus.ACTIVE
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("checkout_test_console_screen")
    ) {
        TabRow(selectedTabIndex = selectedTab) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text("Cart & UPI Checkout") },
                icon = { Icon(Icons.Default.AddShoppingCart, contentDescription = null, modifier = Modifier.size(18.dp)) },
                modifier = Modifier.testTag("console_tab_checkout")
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text("Order Tracker & Consent") },
                icon = { Icon(Icons.Default.TrackChanges, contentDescription = null, modifier = Modifier.size(18.dp)) },
                modifier = Modifier.testTag("console_tab_tracker")
            )
        }

        if (selectedTab == 0) {
            CheckoutSimulatorTab(
                catalogProducts = catalogProducts,
                orderState = orderState,
                paymentState = paymentState,
                activeQr = activeQr,
                checkoutState = checkoutState,
                validatedCart = validatedCart,
                isMutating = isMutating,
                onUpdateCheckout = onUpdateCheckout,
                onAddCartLine = onAddCartLine,
                onSetCartLineQty = onSetCartLineQty,
                onClearCart = onClearCart,
                onPlaceOrder = onPlaceOrder,
                onSubmitEvidence = onSubmitEvidence,
                onOpenOrderInPaymentQueue = onOpenOrderInPaymentQueue,
                onSwitchToTracker = { order ->
                    onSelectOrderForTracking(order.id)
                    selectedTab = 1
                }
            )
        } else {
            OrderTrackerAndConsentTab(
                orders = orderState.orders,
                selectedDetails = selectedTrackingDetails,
                isMutating = isMutating,
                onSelectOrderForTracking = onSelectOrderForTracking,
                onRespondSubstitution = onRespondSubstitution,
                onRespondAdjustment = onRespondAdjustment,
                onOpenOrderDetailInAdmin = onOpenOrderDetailInAdmin
            )
        }
    }
}

@Composable
private fun CheckoutSimulatorTab(
    catalogProducts: List<CatalogProduct>,
    orderState: OrderWorkspaceState,
    paymentState: PaymentWorkspaceState,
    activeQr: MerchantQrVersion?,
    checkoutState: CheckoutConsoleState,
    validatedCart: ValidatedCartSummary,
    isMutating: Boolean,
    onUpdateCheckout: ((CheckoutConsoleState) -> CheckoutConsoleState) -> Unit,
    onAddCartLine: (CatalogProduct, SaleOption) -> Unit,
    onSetCartLineQty: (String, String, Double) -> Unit,
    onClearCart: () -> Unit,
    onPlaceOrder: (MerchantQrVersion?, MerchantPaymentSettings) -> Unit,
    onSubmitEvidence: (OrderRecord, com.example.data.model.PaymentIntent, String, String, Long, String, ByteArray, () -> Unit) -> Unit,
    onOpenOrderInPaymentQueue: (OrderRecord) -> Unit,
    onSwitchToTracker: (OrderRecord) -> Unit
) {
    val context = LocalContext.current
    var productQuery by remember { mutableStateOf("") }

    val sellableProducts = remember(catalogProducts, productQuery) {
        val q = productQuery.trim().lowercase()
        catalogProducts.filter { p ->
            p.active &&
                p.publicationStatusEnum == PublicationStatus.PUBLISHED &&
                p.websiteVisibilityEnum != WebsiteVisibility.HIDDEN &&
                p.saleOptions.any { opt -> opt.active && OrderValidationEngine.effectiveOptionPricePaise(opt) > 0L } &&
                (q.isBlank() || p.nameEn.lowercase().contains(q) || p.nameGu.lowercase().contains(q) || p.sku.lowercase().contains(q))
        }.take(25)
    }

    // Latest placed order synced live from orderState
    val placedCheckout = checkoutState.lastPlacedCheckout
    val livePlacedOrder = placedCheckout?.let { placed ->
        orderState.orders.firstOrNull { it.id == placed.order.id } ?: placed.order
    }
    val livePlacedIntent = placedCheckout?.let { placed ->
        paymentState.intents.firstOrNull { it.id == placed.paymentIntent.id } ?: placed.paymentIntent
    }

    var payerNameInput by remember(livePlacedOrder?.id) { mutableStateOf(livePlacedOrder?.customerName.orEmpty()) }
    var claimedUtrInput by remember(livePlacedOrder?.id) { mutableStateOf("") }
    var claimedAmountInr by remember(livePlacedOrder?.id) {
        mutableStateOf(livePlacedOrder?.let { CurrencyMath.formatPaisePlain(it.grandTotalPaise) }.orEmpty())
    }
    var attachedFilename by remember(livePlacedOrder?.id) { mutableStateOf("") }
    var attachedBytes by remember(livePlacedOrder?.id) { mutableStateOf<ByteArray?>(null) }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            }.getOrNull()?.let { bytes ->
                attachedBytes = bytes
                attachedFilename = "upi_screenshot_${System.currentTimeMillis()}.jpg"
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("End-to-End Checkout & Payment Test Console", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        text = "Verifies live Phase 2 prices, atomic stock reservation, static UPI QR handoff, and strict payment-order separation before Phase 5 Website.",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }

        // If an order was just placed, show the Live UPI Checkout & Screenshot Evidence Card at top!
        if (livePlacedOrder != null && livePlacedIntent != null) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth().testTag("placed_order_upi_card")
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column {
                                Text("Order ${livePlacedOrder.orderNumber}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text("PIN: ${livePlacedOrder.trackingLast4Pin} • Total: ${OrderValidationEngine.formatOrderAmountInr(livePlacedOrder.grandTotalPaise)}", style = MaterialTheme.typography.bodySmall)
                            }
                            StatusPill(
                                text = livePlacedOrder.paymentStatusEnum.label,
                                color = if (livePlacedOrder.paymentStatusEnum == OrderPaymentStatus.VERIFIED) StatusSuccess else StatusWarning
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            StatusPill("Order Status: ${livePlacedOrder.orderStatusEnum.label}", StatusInfo)
                        }

                        if (activeQr != null) {
                            val qrBmp = remember(activeQr.qrImageDataUri) {
                                ImageEncodingUtils.decodeDataUriToBitmap(activeQr.qrImageDataUri)?.asImageBitmap()
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (qrBmp != null) {
                                    Image(
                                        bitmap = qrBmp,
                                        contentDescription = "Official Store UPI QR",
                                        modifier = Modifier.size(110.dp).clip(RoundedCornerShape(8.dp))
                                    )
                                } else {
                                    Icon(Icons.Default.QrCode2, contentDescription = null, modifier = Modifier.size(72.dp))
                                }
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(activeQr.merchantName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text("UPI ID: ${activeQr.merchantVpa}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                                    Text("Exact Pay: ${OrderValidationEngine.formatOrderAmountInr(livePlacedOrder.grandTotalPaise)}", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                }
                            }
                        }

                        if (livePlacedOrder.paymentStatusEnum in listOf(OrderPaymentStatus.AWAITING_EVIDENCE, OrderPaymentStatus.REJECTED, OrderPaymentStatus.EXPIRED)) {
                            HorizontalDivider()
                            Text("Submit UPI Screenshot Evidence", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            OutlinedTextField(
                                value = payerNameInput,
                                onValueChange = { payerNameInput = it },
                                label = { Text("Payer Name (as on UPI app)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = claimedUtrInput,
                                    onValueChange = { claimedUtrInput = it },
                                    label = { Text("UTR / Ref #") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1.4f).testTag("checkout_utr_input")
                                )
                                OutlinedTextField(
                                    value = claimedAmountInr,
                                    onValueChange = { claimedAmountInr = it },
                                    label = { Text("Paid INR") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                OutlinedButton(
                                    onClick = {
                                        photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.size(4.dp))
                                    Text("Pick Screenshot")
                                }
                                OutlinedButton(
                                    onClick = {
                                        val utr = claimedUtrInput.ifBlank { "4189${(10000000..99999999).random()}" }
                                        claimedUtrInput = utr
                                        attachedBytes = generateSampleTestReceiptBytes(
                                            orderNumber = livePlacedOrder.orderNumber,
                                            amountText = OrderValidationEngine.formatOrderAmountInr(livePlacedOrder.grandTotalPaise),
                                            merchantName = activeQr?.merchantName ?: "Divyansh Kashyap",
                                            merchantVpa = activeQr?.merchantVpa ?: "divyanshkashyap852-1@oksbi",
                                            utr = utr
                                        )
                                        attachedFilename = "test_receipt_${livePlacedOrder.orderNumber}.jpg"
                                    },
                                    modifier = Modifier.weight(1f).testTag("attach_sample_receipt_button")
                                ) {
                                    Text("Attach Sample Proof")
                                }
                            }
                            if (attachedBytes != null) {
                                Text("Attached: $attachedFilename (${attachedBytes!!.size / 1024} KB)", style = MaterialTheme.typography.labelSmall, color = StatusSuccess)
                            }
                            Button(
                                enabled = !isMutating && attachedBytes != null,
                                onClick = {
                                    val amt = CurrencyMath.parseRupeesToPaise(claimedAmountInr) ?: livePlacedOrder.grandTotalPaise
                                    onSubmitEvidence(
                                        livePlacedOrder,
                                        livePlacedIntent,
                                        payerNameInput,
                                        claimedUtrInput,
                                        amt,
                                        attachedFilename.ifBlank { "upi_proof.jpg" },
                                        attachedBytes!!
                                    ) {
                                        attachedBytes = null
                                        attachedFilename = ""
                                    }
                                },
                                modifier = Modifier.fillMaxWidth().testTag("submit_checkout_evidence_button")
                            ) {
                                Text("Submit Payment Proof (Locked Review)")
                            }
                        } else {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (livePlacedOrder.paymentStatusEnum == OrderPaymentStatus.PAYMENT_REVIEW) {
                                    Button(
                                        onClick = { onOpenOrderInPaymentQueue(livePlacedOrder) },
                                        modifier = Modifier.weight(1f).testTag("jump_to_payment_verify_button")
                                    ) {
                                        Icon(Icons.Default.Payments, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.size(4.dp))
                                        Text("Verify in Payments")
                                    }
                                }
                                OutlinedButton(
                                    onClick = { onSwitchToTracker(livePlacedOrder) },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Track Order")
                                }
                            }
                        }
                    }
                }
            }
        }

        // Section 1: Browse Published Produce
        item {
            Text("1. Select Published Produce", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            OutlinedTextField(
                value = productQuery,
                onValueChange = { productQuery = it },
                placeholder = { Text("Search published vegetables & fruits (EN/GU)...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }
        if (sellableProducts.isEmpty()) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Text(
                        text = "No published priced items available yet. Publish items in Products Manager (with EN/GU name, category, image, and price) to order them here.",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }
        } else {
            items(sellableProducts.take(12), key = { it.id }) { prod ->
                val validOpts = prod.saleOptions.filter { it.active && OrderValidationEngine.effectiveOptionPricePaise(it) > 0L }
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${prod.nameEn} (${prod.nameGu})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text("Avail: ${prod.availableQuantity} ${prod.baseStockUnit}", style = MaterialTheme.typography.labelSmall, color = StatusInfo)
                        }
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            validOpts.forEach { opt ->
                                val price = OrderValidationEngine.effectiveOptionPricePaise(opt)
                                OutlinedButton(onClick = { onAddCartLine(prod, opt) }) {
                                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.size(4.dp))
                                    Text("${opt.optionName} • ${OrderValidationEngine.formatOrderAmountInr(price)}")
                                }
                            }
                        }
                    }
                }
            }
        }

        // Section 2: Active Cart + Customer + Slot + Place Order
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("2. Cart & Checkout (${checkoutState.cartLines.size} lines)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        if (checkoutState.cartLines.isNotEmpty()) {
                            TextButton(onClick = onClearCart) { Text("Clear") }
                        }
                    }
                    checkoutState.cartLines.forEach { line ->
                        val step = line.saleOption.quantityStep.takeIf { it > 0.0 } ?: 1.0
                        val unitPrice = OrderValidationEngine.effectiveOptionPricePaise(line.saleOption)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${line.product.nameEn} (${line.saleOption.optionName})", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                Text("${line.quantity} × ${OrderValidationEngine.formatOrderAmountInr(unitPrice)}", style = MaterialTheme.typography.labelSmall)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(onClick = { onSetCartLineQty(line.product.id, line.saleOption.id, line.quantity - step) }) {
                                    Icon(Icons.Default.Remove, contentDescription = "Decrease")
                                }
                                Text(line.quantity.toString(), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                                IconButton(onClick = { onSetCartLineQty(line.product.id, line.saleOption.id, line.quantity + step) }) {
                                    Icon(Icons.Default.Add, contentDescription = "Increase")
                                }
                                IconButton(onClick = { onSetCartLineQty(line.product.id, line.saleOption.id, 0.0) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Remove", tint = StatusDanger)
                                }
                            }
                        }
                    }

                    HorizontalDivider()

                    // Fulfilment Toggle
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = checkoutState.fulfilmentType == FulfilmentType.PICKUP,
                            onClick = {
                                val firstPickup = orderState.fulfilmentSlots.firstOrNull { it.active && it.fulfilmentTypeEnum == FulfilmentType.PICKUP }?.id.orEmpty()
                                onUpdateCheckout { it.copy(fulfilmentType = FulfilmentType.PICKUP, selectedSlotId = firstPickup) }
                            },
                            label = { Text("Store Pickup") }
                        )
                        FilterChip(
                            selected = checkoutState.fulfilmentType == FulfilmentType.DELIVERY,
                            enabled = orderState.settings.deliveryEnabled,
                            onClick = {
                                val firstDel = orderState.fulfilmentSlots.firstOrNull { it.active && it.fulfilmentTypeEnum == FulfilmentType.DELIVERY }?.id.orEmpty()
                                onUpdateCheckout { it.copy(fulfilmentType = FulfilmentType.DELIVERY, selectedSlotId = firstDel) }
                            },
                            label = { Text(if (orderState.settings.deliveryEnabled) "Local Delivery" else "Delivery (Off)") }
                        )
                    }

                    // Slot Picker
                    val matchingSlots = orderState.fulfilmentSlots.filter {
                        it.active && it.fulfilmentTypeEnum == checkoutState.fulfilmentType
                    }
                    if (matchingSlots.isNotEmpty()) {
                        Text("Time Slot", style = MaterialTheme.typography.labelMedium)
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            matchingSlots.forEach { slot ->
                                FilterChip(
                                    selected = checkoutState.selectedSlotId == slot.id,
                                    onClick = { onUpdateCheckout { it.copy(selectedSlotId = slot.id) } },
                                    label = { Text("${slot.windowLabel} (${slot.remainingCapacity} left)") }
                                )
                            }
                        }
                    }

                    if (checkoutState.fulfilmentType == FulfilmentType.DELIVERY && orderState.settings.deliveryEnabled) {
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            orderState.deliveryZones.filter { it.active }.forEach { zone ->
                                FilterChip(
                                    selected = checkoutState.selectedZoneId == zone.id,
                                    onClick = { onUpdateCheckout { it.copy(selectedZoneId = zone.id) } },
                                    label = { Text("${zone.zoneName} (${OrderValidationEngine.formatOrderAmountInr(zone.deliveryFeePaise)})") }
                                )
                            }
                        }
                        OutlinedTextField(
                            value = checkoutState.deliveryAddress,
                            onValueChange = { v -> onUpdateCheckout { it.copy(deliveryAddress = v) } },
                            label = { Text("Delivery Address (Vastral / Ahmedabad)") },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    OutlinedTextField(
                        value = checkoutState.customerName,
                        onValueChange = { v -> onUpdateCheckout { it.copy(customerName = v) } },
                        label = { Text("Customer Full Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("checkout_customer_name")
                    )
                    OutlinedTextField(
                        value = checkoutState.customerMobile,
                        onValueChange = { v -> onUpdateCheckout { it.copy(customerMobile = v) } },
                        label = { Text("Mobile (10 digits)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("checkout_customer_mobile")
                    )
                    OutlinedTextField(
                        value = checkoutState.customerNotes,
                        onValueChange = { v -> onUpdateCheckout { it.copy(customerNotes = v) } },
                        label = { Text("Order Note (Optional)") },
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (validatedCart.validationErrors.isNotEmpty()) {
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                validatedCart.validationErrors.forEach { err ->
                                    Text("• $err", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onErrorContainer)
                                }
                            }
                        }
                    } else {
                        Text(
                            text = "Total Payable: ${OrderValidationEngine.formatOrderAmountInr(validatedCart.grandTotalPaise)} (Delivery: ${OrderValidationEngine.formatOrderAmountInr(validatedCart.deliveryFeePaise)}, Tax: ${OrderValidationEngine.formatOrderAmountInr(validatedCart.taxPaise)})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    Button(
                        enabled = !isMutating && validatedCart.isValid && activeQr != null,
                        onClick = { onPlaceOrder(activeQr, paymentState.settings) },
                        modifier = Modifier.fillMaxWidth().testTag("place_checkout_order_button")
                    ) {
                        Text("Place Order & Reserve Inventory")
                    }
                }
            }
        }
    }
}

@Composable
private fun OrderTrackerAndConsentTab(
    orders: List<OrderRecord>,
    selectedDetails: SelectedOrderDetailStreams,
    isMutating: Boolean,
    onSelectOrderForTracking: (String) -> Unit,
    onRespondSubstitution: (OrderRecord, OrderSubstitutionRecord, Boolean) -> Unit,
    onRespondAdjustment: (OrderRecord, OrderAdjustmentRecord, Boolean) -> Unit,
    onOpenOrderDetailInAdmin: (OrderRecord) -> Unit
) {
    var orderNumberQuery by remember { mutableStateOf("") }
    var pinQuery by remember { mutableStateOf("") }

    val matchedOrder = remember(orders, orderNumberQuery, pinQuery) {
        val num = orderNumberQuery.trim().uppercase()
        val pin = pinQuery.trim()
        if (num.isNotBlank()) {
            orders.firstOrNull {
                it.orderNumber.uppercase() == num && (pin.isBlank() || it.trackingLast4Pin == pin)
            }
        } else orders.firstOrNull()
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("order_tracker_tab"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Masked Customer Order Tracker", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = orderNumberQuery,
                            onValueChange = { orderNumberQuery = it },
                            label = { Text("Order # (e.g. BV-2026-000001)") },
                            singleLine = true,
                            modifier = Modifier.weight(2f)
                        )
                        OutlinedTextField(
                            value = pinQuery,
                            onValueChange = { pinQuery = it },
                            label = { Text("Last-4 PIN") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (orders.isNotEmpty()) {
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            orders.take(6).forEach { o ->
                                FilterChip(
                                    selected = matchedOrder?.id == o.id,
                                    onClick = {
                                        orderNumberQuery = o.orderNumber
                                        pinQuery = o.trackingLast4Pin
                                        onSelectOrderForTracking(o.id)
                                    },
                                    label = { Text(o.orderNumber) }
                                )
                            }
                        }
                    }
                }
            }
        }

        if (matchedOrder != null) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(matchedOrder.orderNumber, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(OrderValidationEngine.formatOrderAmountInr(matchedOrder.grandTotalPaise), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            StatusPill("Pay: ${matchedOrder.paymentStatusEnum.label}", if (matchedOrder.paymentStatusEnum == OrderPaymentStatus.VERIFIED) StatusSuccess else StatusWarning)
                            StatusPill("Order: ${matchedOrder.orderStatusEnum.label}", StatusInfo)
                        }
                        Text("Customer: ${matchedOrder.customerName} (Mobile ending *${matchedOrder.trackingLast4Pin})", style = MaterialTheme.typography.bodySmall)
                        Text("Fulfilment: ${matchedOrder.fulfilmentTypeEnum.label} • ${matchedOrder.slotDateIso} ${matchedOrder.slotWindowLabel}", style = MaterialTheme.typography.bodySmall)

                        if (matchedOrder.paymentStatusEnum != OrderPaymentStatus.VERIFIED) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Default.Lock, contentDescription = null, tint = StatusWarning, modifier = Modifier.size(16.dp))
                                Text("Waiting for merchant verification before store starts packing.", style = MaterialTheme.typography.labelMedium, color = StatusWarning)
                            }
                        } else {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = StatusSuccess, modifier = Modifier.size(16.dp))
                                Text("Verified Paid (${matchedOrder.verifiedTransactionRef})", style = MaterialTheme.typography.labelMedium, color = StatusSuccess)
                            }
                        }

                        OutlinedButton(onClick = { onOpenOrderDetailInAdmin(matchedOrder) }, modifier = Modifier.fillMaxWidth()) {
                            Text("Open Full Admin Order View")
                        }
                    }
                }
            }

            // Pending Customer Consent actions inside Tracker
            val pendingSubs = selectedDetails.substitutions.filter { it.orderId == matchedOrder.id && it.approvalStatusEnum == CustomerApprovalStatus.PENDING }
            val pendingAdjs = selectedDetails.adjustments.filter { it.orderId == matchedOrder.id && it.requiresCustomerApproval && it.approvalStatusEnum == CustomerApprovalStatus.PENDING }
            if (pendingSubs.isNotEmpty() || pendingAdjs.isNotEmpty()) {
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Customer Consent Required", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            pendingSubs.forEach { sub ->
                                Text("Replace ${sub.originalProductName} with ${sub.substituteNameEn} (${sub.substituteQty} × ${sub.substituteOptionName})?", style = MaterialTheme.typography.bodySmall)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(enabled = !isMutating, onClick = { onRespondSubstitution(matchedOrder, sub, true) }) { Text("Approve Swap") }
                                    OutlinedButton(enabled = !isMutating, onClick = { onRespondSubstitution(matchedOrder, sub, false) }) { Text("Decline") }
                                }
                            }
                            pendingAdjs.forEach { adj ->
                                Text("Weight adjusted for ${adj.productName}: ${adj.requestedQty} -> ${adj.pickedQty} (+${OrderValidationEngine.formatOrderAmountInr(adj.deltaAmountPaise)})", style = MaterialTheme.typography.bodySmall)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(enabled = !isMutating, onClick = { onRespondAdjustment(matchedOrder, adj, true) }) { Text("Approve Extra") }
                                    OutlinedButton(enabled = !isMutating, onClick = { onRespondAdjustment(matchedOrder, adj, false) }) { Text("Decline") }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun generateSampleTestReceiptBytes(
    orderNumber: String,
    amountText: String,
    merchantName: String,
    merchantVpa: String,
    utr: String
): ByteArray {
    val bmp = Bitmap.createBitmap(640, 480, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    canvas.drawColor(Color.WHITE)
    val pTitle = Paint().apply {
        color = Color.rgb(27, 94, 32)
        textSize = 28f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    val pBody = Paint().apply {
        color = Color.DKGRAY
        textSize = 22f
    }
    canvas.drawText("TEST CONSOLE UPI RECEIPT", 40f, 70f, pTitle)
    canvas.drawText("Order: $orderNumber", 40f, 130f, pBody)
    canvas.drawText("Amount: $amountText", 40f, 180f, pBody)
    canvas.drawText("Paid To: $merchantName", 40f, 230f, pBody)
    canvas.drawText("UPI ID: $merchantVpa", 40f, 280f, pBody)
    canvas.drawText("UPI Ref / UTR: $utr", 40f, 330f, pBody)
    canvas.drawText("Note: Verify in Merchant UPI App", 40f, 400f, pBody)

    val out = ByteArrayOutputStream()
    bmp.compress(Bitmap.CompressFormat.JPEG, 90, out)
    return out.toByteArray()
}
