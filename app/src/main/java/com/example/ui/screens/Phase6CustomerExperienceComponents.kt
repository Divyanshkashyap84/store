package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddShoppingCart
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.CatalogProduct
import com.example.data.model.OrderPaymentStatus
import com.example.data.model.OrderRecord
import com.example.data.model.OrderStatus
import com.example.data.model.OrderSupportCategory
import com.example.data.model.PublicationStatus
import com.example.data.model.ReorderCandidateLine
import com.example.data.model.ReorderCandidateStatus
import com.example.data.model.ReorderPreviewResult
import com.example.data.model.ShoppingListItemRecord
import com.example.data.model.StorefrontLanguage
import com.example.data.model.SupportHandoffRecord
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusInfo
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning
import com.example.util.CatalogSearchEngine
import com.example.util.CurrencyMath
import com.example.util.OrderValidationEngine

@Composable
fun CheckoutStepIndicator(
    currentStep: Int, // 1 = Cart & Fulfilment, 2 = Customer Details, 3 = Pay via UPI QR
    lang: StorefrontLanguage,
    modifier: Modifier = Modifier
) {
    val steps = remember(lang) {
        when (lang) {
            StorefrontLanguage.GU -> listOf("૧. કાર્ટ અને મોડ", "૨. ગ્રાહક વિગત", "૩. UPI QR ચુકવણી")
            StorefrontLanguage.HI -> listOf("1. कार्ट और मोड", "2. ग्राहक विवरण", "3. UPI QR भुगतान")
            StorefrontLanguage.EN -> listOf("1. Cart & Mode", "2. Details", "3. Pay UPI QR")
        }
    }
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = modifier.fillMaxWidth().testTag("checkout_step_indicator")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            steps.forEachIndexed { idx, label ->
                val stepNum = idx + 1
                val done = stepNum < currentStep
                val active = stepNum == currentStep
                Surface(
                    color = when {
                        done -> StatusSuccess.copy(alpha = 0.16f)
                        active -> MaterialTheme.colorScheme.primaryContainer
                        else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                    },
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (active || done) FontWeight.Bold else FontWeight.Normal,
                        color = when {
                            done -> StatusSuccess
                            active -> MaterialTheme.colorScheme.onPrimaryContainer
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun OrderVisualProgressBar(
    order: OrderRecord,
    lang: StorefrontLanguage,
    modifier: Modifier = Modifier
) {
    val activeStep = when (order.orderStatusEnum) {
        OrderStatus.DRAFT, OrderStatus.PENDING_PAYMENT, OrderStatus.PAYMENT_REVIEW -> 0
        OrderStatus.PAYMENT_VERIFIED, OrderStatus.CONFIRMED -> 1
        OrderStatus.ACCEPTED -> 2
        OrderStatus.PREPARING, OrderStatus.PACKING -> 3
        OrderStatus.READY_FOR_PICKUP, OrderStatus.OUT_FOR_DELIVERY -> 4
        OrderStatus.COMPLETED -> 5
        else -> -1
    }

    val milestones = remember(lang) {
        when (lang) {
            StorefrontLanguage.GU -> listOf("બુક થયો", "ચુકવણી", "સ્વીકૃત", "તૈયારી", "તૈયાર", "પૂર્ણ")
            StorefrontLanguage.HI -> listOf("प्राप्त", "भुगतान", "स्वीकृत", "तैयारी", "तैयार", "पूर्ण")
            StorefrontLanguage.EN -> listOf("Received", "Paid", "Accepted", "Preparing", "Ready", "Completed")
        }
    }

    Column(
        modifier = modifier.fillMaxWidth().testTag("order_visual_progress_bar"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (activeStep >= 0) {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                milestones.forEachIndexed { idx, label ->
                    val reached = idx <= activeStep
                    val current = idx == activeStep
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.width(56.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(
                                    when {
                                        current -> MaterialTheme.colorScheme.primary
                                        reached -> StatusSuccess
                                        else -> MaterialTheme.colorScheme.surfaceVariant
                                    }
                                )
                        ) {
                            if (reached && !current) {
                                Icon(Icons.Default.Check, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(14.dp))
                            } else {
                                Text(
                                    text = "${idx + 1}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (current) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (current) FontWeight.Bold else FontWeight.Normal,
                            color = if (reached) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        if (order.orderStatusEnum == OrderStatus.ON_HOLD) {
            Surface(color = StatusWarning.copy(alpha = 0.14f), shape = RoundedCornerShape(8.dp)) {
                Row(modifier = Modifier.padding(10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.WarningAmber, contentDescription = null, tint = StatusWarning)
                    Column {
                        Text(
                            text = when (lang) {
                                StorefrontLanguage.GU -> "સ્ટોર તરફથી સ્પષ્ટતા જરૂરી છે (On Hold)"
                                StorefrontLanguage.HI -> "स्टोर द्वारा स्पष्टीकरण आवश्यक (On Hold)"
                                StorefrontLanguage.EN -> "Clarification Requested by Store (On Hold)"
                            },
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = StatusWarning
                        )
                        if (order.clarificationRequestNote.isNotBlank()) {
                            Text(order.clarificationRequestNote, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }

        if (order.orderStatusEnum in listOf(OrderStatus.CANCELLED, OrderStatus.REFUND_PENDING, OrderStatus.REFUNDED)) {
            Surface(color = StatusDanger.copy(alpha = 0.12f), shape = RoundedCornerShape(8.dp)) {
                Row(modifier = Modifier.padding(10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.Info, contentDescription = null, tint = StatusDanger)
                    Column {
                        Text(
                            text = "Status: ${order.orderStatusEnum.label}",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = StatusDanger
                        )
                        val reasonText = order.rejectionReason.ifBlank { order.internalStaffNotes }
                        if (reasonText.isNotBlank()) {
                            Text(reasonText, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CustomerShoppingListContent(
    items: List<ShoppingListItemRecord>,
    products: List<CatalogProduct>,
    lang: StorefrontLanguage,
    isMutating: Boolean,
    onAddEntry: (String, CatalogProduct?) -> Unit,
    onToggleEntry: (String) -> Unit,
    onRemoveEntry: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var noteInput by remember { mutableStateOf("") }
    val productsById = remember(products) { products.associateBy { it.id } }
    val suggestions = remember(noteInput, products) {
        if (noteInput.trim().length < 2) emptyList()
        else products.filter {
            it.active && it.publicationStatusEnum == PublicationStatus.PUBLISHED &&
                CatalogSearchEngine.matchesQuery(it, noteInput)
        }.take(4)
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(max = 420.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            OutlinedTextField(
                value = noteInput,
                onValueChange = { noteInput = it },
                placeholder = {
                    Text(
                        when (lang) {
                            StorefrontLanguage.GU -> "દા.ત. ટમેટા 1 kg, કોથમીર..."
                            StorefrontLanguage.HI -> "जैसे: टमाटर 1 kg, धनिया..."
                            StorefrontLanguage.EN -> "Add item (e.g., Potato, Mango)..."
                        }
                    )
                },
                singleLine = true,
                modifier = Modifier.weight(1f).testTag("shopping_list_input")
            )
            IconButton(
                enabled = noteInput.isNotBlank() && !isMutating,
                onClick = {
                    val match = suggestions.firstOrNull()
                    onAddEntry(noteInput, match)
                    noteInput = ""
                },
                modifier = Modifier.testTag("shopping_list_add_button")
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add shopping list item")
            }
        }

        if (suggestions.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                suggestions.forEach { prod ->
                    FilterChip(
                        selected = false,
                        onClick = {
                            onAddEntry(
                                when (lang) {
                                    StorefrontLanguage.GU -> prod.nameGu.ifBlank { prod.nameEn }
                                    StorefrontLanguage.HI -> prod.nameHi.ifBlank { prod.nameEn }
                                    StorefrontLanguage.EN -> prod.nameEn
                                },
                                prod
                            )
                            noteInput = ""
                        },
                        label = {
                            Text("${prod.nameEn} (${CurrencyMath.formatPaiseToInr(prod.minSellingPricePaise)})")
                        }
                    )
                }
            }
        }

        HorizontalDivider()

        if (items.isEmpty()) {
            Text(
                text = when (lang) {
                    StorefrontLanguage.GU -> "તમારી યાદી ખાલી છે. રોજિંદા શાકભાજી ઉમેરો."
                    StorefrontLanguage.HI -> "आपकी सूची खाली है। अपनी ज़रूरी सब्ज़ियाँ जोड़ें।"
                    StorefrontLanguage.EN -> "Your shopping list is empty. Save items to quickly add to cart anytime."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            items.forEach { entry ->
                val matched = productsById[entry.matchedProductId]
                    ?: products.firstOrNull { CatalogSearchEngine.matchesQuery(it, entry.noteText) }
                val opt = matched?.defaultSaleOption
                val livePrice = opt?.let { OrderValidationEngine.effectiveOptionPricePaise(it) } ?: 0L
                val inStock = matched != null && matched.active &&
                    matched.publicationStatusEnum == PublicationStatus.PUBLISHED &&
                    !(matched.trackInventory && !matched.allowBackorder && matched.availableQuantity <= 0.0) &&
                    livePrice > 0L

                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Checkbox(
                            checked = entry.checked,
                            onCheckedChange = { onToggleEntry(entry.id) }
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = entry.noteText,
                                style = MaterialTheme.typography.bodyMedium,
                                textDecoration = if (entry.checked) TextDecoration.LineThrough else null,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = when {
                                    matched == null -> "Custom note (not matched in catalog)"
                                    inStock -> "${opt?.optionName.orEmpty()} • ${CurrencyMath.formatPaiseToInr(livePrice)}"
                                    else -> "Currently out of stock / unavailable"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (inStock) StatusSuccess else StatusWarning
                            )
                        }
                        IconButton(onClick = { onRemoveEntry(entry.id) }) {
                            Icon(Icons.Default.Delete, contentDescription = "Remove entry", tint = StatusDanger)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CustomerShoppingListDialog(
    items: List<ShoppingListItemRecord>,
    products: List<CatalogProduct>,
    lang: StorefrontLanguage,
    isMutating: Boolean,
    onAddEntry: (String, CatalogProduct?) -> Unit,
    onToggleEntry: (String) -> Unit,
    onRemoveEntry: (String) -> Unit,
    onAddAvailableToCart: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                when (lang) {
                    StorefrontLanguage.GU -> "મારી શોપિંગ લિસ્ટ (${items.size})"
                    StorefrontLanguage.HI -> "मेरी शॉपिंग लिस्ट (${items.size})"
                    StorefrontLanguage.EN -> "Saved Shopping List (${items.size})"
                },
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            CustomerShoppingListContent(
                items = items,
                products = products,
                lang = lang,
                isMutating = isMutating,
                onAddEntry = onAddEntry,
                onToggleEntry = onToggleEntry,
                onRemoveEntry = onRemoveEntry
            )
        },
        confirmButton = {
            Button(
                enabled = !isMutating && items.any { !it.checked },
                onClick = {
                    onAddAvailableToCart()
                    onDismiss()
                },
                modifier = Modifier.testTag("shopping_list_to_cart_button")
            ) {
                Icon(Icons.Default.AddShoppingCart, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Add Available")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
fun ReorderPreviewDialog(
    preview: ReorderPreviewResult,
    lang: StorefrontLanguage,
    isMutating: Boolean,
    onConfirmReorder: (List<ReorderCandidateLine>) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text("Reorder ${preview.sourceOrder.orderNumber}", fontWeight = FontWeight.Bold)
                Text(
                    text = "${preview.addableCount} ready • ${preview.priceChangedCount} updated prices • ${preview.unavailableCount} unavailable",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 380.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                preview.lines.forEach { line ->
                    val statusColor = when (line.status) {
                        ReorderCandidateStatus.AVAILABLE -> StatusSuccess
                        ReorderCandidateStatus.PRICE_CHANGED -> StatusWarning
                        ReorderCandidateStatus.OUT_OF_STOCK, ReorderCandidateStatus.UNAVAILABLE -> StatusDanger
                    }
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))) {
                        Column(modifier = Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(
                                    text = if (lang == StorefrontLanguage.GU) line.originalItem.nameGu.ifBlank { line.originalItem.nameEn } else line.originalItem.nameEn,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = when (line.status) {
                                        ReorderCandidateStatus.AVAILABLE -> CurrencyMath.formatPaiseToInr(line.currentUnitPricePaise)
                                        ReorderCandidateStatus.PRICE_CHANGED -> "${CurrencyMath.formatPaiseToInr(line.oldUnitPricePaise)} → ${CurrencyMath.formatPaiseToInr(line.currentUnitPricePaise)}"
                                        ReorderCandidateStatus.OUT_OF_STOCK -> "Out of Stock"
                                        ReorderCandidateStatus.UNAVAILABLE -> "Unavailable"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = statusColor,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(
                                text = "${line.originalItem.optionName} × ${line.quantity}",
                                style = MaterialTheme.typography.bodySmall
                            )
                            if (line.reason.isNotBlank()) {
                                Text(line.reason, style = MaterialTheme.typography.labelSmall, color = statusColor)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !isMutating && preview.addableCount > 0,
                onClick = { onConfirmReorder(preview.lines) },
                modifier = Modifier.testTag("confirm_reorder_button")
            ) {
                Text("Add Available to Cart")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun OrderSupportDialog(
    order: OrderRecord?,
    existingTickets: List<SupportHandoffRecord>,
    lang: StorefrontLanguage,
    isMutating: Boolean,
    onCreateTicket: (OrderSupportCategory, String) -> Unit,
    onReplyTicket: (SupportHandoffRecord, String) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedCategory by remember { mutableStateOf(OrderSupportCategory.ORDER_STATUS) }
    var issueText by remember { mutableStateOf("") }
    var replyDrafts by remember { mutableStateOf<Map<String, String>>(emptyMap()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.SupportAgent, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text(
                    text = if (order != null) "Support • ${order.orderNumber}" else "Customer Support",
                    fontWeight = FontWeight.Bold
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Direct Store Help: 9408802999 • WhatsApp: 9408805666",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )

                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OrderSupportCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = cat },
                            label = { Text(cat.localizedLabel(lang)) }
                        )
                    }
                }

                OutlinedTextField(
                    value = issueText,
                    onValueChange = { issueText = it },
                    label = {
                        Text(
                            when (lang) {
                                StorefrontLanguage.GU -> "તમારો પ્રશ્ન અથવા વિનંતી લખો"
                                StorefrontLanguage.HI -> "अपना प्रश्न या अनुरोध लिखें"
                                StorefrontLanguage.EN -> "Describe your order question or request"
                            }
                        )
                    },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth().testTag("order_support_issue_input")
                )

                if (existingTickets.isNotEmpty()) {
                    HorizontalDivider()
                    Text("Your Previous Support Threads (${existingTickets.size})", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    existingTickets.forEach { ticket ->
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))) {
                            Column(modifier = Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(ticket.categoryEnum.localizedLabel(lang), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                    Text(
                                        text = ticket.status,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (ticket.status == "RESOLVED") StatusSuccess else StatusWarning,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Text(ticket.issueSummary, style = MaterialTheme.typography.bodySmall)
                                ticket.replies.forEach { rep ->
                                    Surface(
                                        color = if (rep.senderRole == "STAFF") StatusInfo.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surface,
                                        shape = RoundedCornerShape(6.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = "${rep.senderName}: ${rep.message}",
                                            style = MaterialTheme.typography.labelSmall,
                                            modifier = Modifier.padding(6.dp)
                                        )
                                    }
                                }
                                val draft = replyDrafts[ticket.id].orEmpty()
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    OutlinedTextField(
                                        value = draft,
                                        onValueChange = { replyDrafts = replyDrafts + (ticket.id to it) },
                                        placeholder = { Text("Reply...") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                    TextButton(
                                        enabled = !isMutating && draft.isNotBlank(),
                                        onClick = {
                                            onReplyTicket(ticket, draft)
                                            replyDrafts = replyDrafts + (ticket.id to "")
                                        }
                                    ) { Text("Send") }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !isMutating && issueText.trim().length >= 3,
                onClick = {
                    val clean = issueText.trim()
                    issueText = ""
                    onCreateTicket(selectedCategory, clean)
                },
                modifier = Modifier.testTag("submit_order_support_button")
            ) {
                Text("Send to Staff")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}
