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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddShoppingCart
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.AiChatMessageItem
import com.example.data.model.AiChatRole
import com.example.data.model.AiPendingMutationConfirmation
import com.example.data.model.CatalogProduct
import com.example.data.model.ComputedRecipeIngredientRow
import com.example.data.model.ConsolidatedRecipePlanResult
import com.example.data.model.CustomerStorefrontState
import com.example.data.model.IngredientAvailabilityStatus
import com.example.data.model.PartialCartAddReport
import com.example.data.model.RecipeRecord
import com.example.data.model.RecipeVerificationStatus
import com.example.data.model.StorefrontLanguage
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusInfo
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning
import com.example.util.CurrencyMath
import com.example.util.RecipeIntelligenceEngine

@Composable
fun CustomerAiAssistantScreen(
    state: CustomerStorefrontState,
    lang: StorefrontLanguage,
    chatMessages: List<AiChatMessageItem>,
    isAiThinking: Boolean,
    isMutating: Boolean,
    onSendMessage: (String) -> Unit,
    onConfirmMutation: (String, AiPendingMutationConfirmation) -> Unit,
    onDismissMutation: (String) -> Unit,
    onOpenProductDetail: (CatalogProduct) -> Unit,
    onOpenRecipePlanner: () -> Unit,
    onOpenCart: () -> Unit,
    onSubmitSupportHandoff: (String, String, String, () -> Unit) -> Unit
) {
    var inputText by remember { mutableStateOf("") }
    var showHandoffDialog by remember { mutableStateOf(false) }
    val productsById = remember(state.products) { state.products.associateBy { it.id } }

    val quickPrompts = remember(lang) {
        when (lang) {
            StorefrontLanguage.GU -> listOf(
                "ટમેટા નો ભાવ શું છે?",
                "૫ લોકો માટે પાવ ભાજી",
                "મારું કાર્ટ બતાવો",
                "દુકાનનું સરનામું અને WhatsApp"
            )
            StorefrontLanguage.HI -> listOf(
                "टमाटर का भाव क्या है?",
                "5 लोगों के लिए पाव भाजी",
                "मेरा कार्ट दिखाओ",
                "दुकान का पता और WhatsApp"
            )
            StorefrontLanguage.EN -> listOf(
                "Show tomato price",
                "Pav Bhaji for 5 people",
                "Show my cart",
                "Store address & WhatsApp"
            )
        }
    }

    Column(modifier = Modifier.fillMaxSize().testTag("customer_ai_assistant_screen")) {
        Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 1.dp) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Column {
                        Text(
                            text = when (lang) {
                                StorefrontLanguage.GU -> "AI શોપિંગ સહાયક"
                                StorefrontLanguage.HI -> "AI शॉपिंग सहायक"
                                StorefrontLanguage.EN -> "BAJRANG AI Assistant"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (state.aiSettings.aiEnabled) "Live Store Grounded • GU / HI / EN" else "Smart Search Fallback Mode",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                OutlinedButton(
                    onClick = { showHandoffDialog = true },
                    modifier = Modifier.testTag("ai_human_support_button")
                ) {
                    Icon(Icons.Default.SupportAgent, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Staff Help")
                }
            }
        }

        // Quick Prompt Chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            quickPrompts.forEach { prompt ->
                AssistChip(
                    onClick = { onSendMessage(prompt) },
                    label = { Text(prompt) }
                )
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(chatMessages, key = { it.id }) { msg ->
                val isUser = msg.role == AiChatRole.USER
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = if (isUser) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surface
                        }
                    ),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = if (isUser) "You" else "BAJRANG Assistant",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (isUser) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.primary
                        )

                        if (msg.aiFallbackUsed) {
                            Surface(color = StatusInfo.copy(alpha = 0.12f), shape = RoundedCornerShape(6.dp)) {
                                Text(
                                    text = "Deterministic Live-Catalogue Mode (Verified Store Data)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = StatusInfo,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }

                        Text(text = msg.text, style = MaterialTheme.typography.bodyMedium)

                        if (msg.productMatches.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                msg.productMatches.mapNotNull { productsById[it.productId] }.forEach { prod ->
                                    val opt = prod.defaultSaleOption
                                    val priceText = opt?.let {
                                        CurrencyMath.formatPaiseToInr(com.example.util.OrderValidationEngine.effectiveOptionPricePaise(it))
                                    } ?: "Unset"
                                    Surface(
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { onOpenProductDetail(prod) }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(10.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = when (lang) {
                                                        StorefrontLanguage.GU -> prod.nameGu.ifBlank { prod.nameEn }
                                                        StorefrontLanguage.HI -> prod.nameHi.ifBlank { prod.nameEn }
                                                        StorefrontLanguage.EN -> prod.nameEn
                                                    },
                                                    style = MaterialTheme.typography.labelLarge,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                                Text(
                                                    text = "${opt?.optionName.orEmpty()} • $priceText",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                            Text("View", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                                        }
                                    }
                                }
                            }
                        }

                        msg.recipePlanResult?.let { plan ->
                            Surface(color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f), shape = RoundedCornerShape(10.dp)) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    if (plan.hasUnverifiedRecipe) {
                                        Text(
                                            text = "AI Suggestion (Unverified) — Review Ingredients",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = StatusWarning
                                        )
                                    }
                                    Text(
                                        text = "Recipe Summary • ${plan.purchasableCount} available, ${plan.outOfStockCount} OOS, ${plan.notSoldCount} pantry/not sold",
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                    Text(
                                        text = "Est. Basket: ${CurrencyMath.formatPaiseToInr(plan.estimatedTotalPaise)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    OutlinedButton(onClick = onOpenRecipePlanner) {
                                        Text("Open Full Recipe Meal Planner")
                                    }
                                }
                            }
                        }

                        msg.pendingConfirmation?.let { conf ->
                            val isCheckoutAction = conf.targetAction == "OPEN_CHECKOUT"
                            Surface(color = StatusSuccess.copy(alpha = 0.12f), shape = RoundedCornerShape(10.dp)) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        text = if (isCheckoutAction) "Proceed to Checkout" else "Confirm Shared Cart Update",
                                        fontWeight = FontWeight.Bold,
                                        color = StatusSuccess
                                    )
                                    Text(conf.summaryText, style = MaterialTheme.typography.bodySmall)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(
                                            enabled = !isMutating,
                                            onClick = { onConfirmMutation(msg.id, conf) },
                                            modifier = Modifier.weight(1f).testTag("ai_confirm_mutation_button")
                                        ) {
                                            Text(if (isCheckoutAction) "Open Cart" else "Confirm")
                                        }
                                        OutlinedButton(
                                            onClick = { onDismissMutation(msg.id) },
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Text("Cancel")
                                        }
                                    }
                                }
                            }
                        }

                        if (msg.supportHandoffOffered) {
                            OutlinedButton(onClick = { showHandoffDialog = true }) {
                                Icon(Icons.Default.SupportAgent, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Connect to Store Staff")
                            }
                        }
                    }
                }
            }

            if (isAiThinking) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        Text("Checking live store catalogue & recipes...", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }

        // Composer
        Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 3.dp) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    placeholder = {
                        Text(
                            when (lang) {
                                StorefrontLanguage.GU -> "ગુજરાતી, હિન્દી કે English માં પૂછો..."
                                StorefrontLanguage.HI -> "हिन्दी, ગુજરાતી या English में पूछें..."
                                StorefrontLanguage.EN -> "Ask in Gujarati, Hindi, or English..."
                            }
                        )
                    },
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("ai_chat_input")
                )
                IconButton(
                    enabled = inputText.isNotBlank() && !isAiThinking,
                    onClick = {
                        val toSend = inputText
                        inputText = ""
                        onSendMessage(toSend)
                    },
                    modifier = Modifier.testTag("ai_chat_send_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send")
                }
            }
        }
    }

    if (showHandoffDialog) {
        var name by remember { mutableStateOf("") }
        var mobile by remember { mutableStateOf("") }
        var issue by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showHandoffDialog = false },
            title = { Text("Request Store Staff Assistance") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Store Phone: 9408802999 • WhatsApp: 9408805666",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Your Name") }, singleLine = true)
                    OutlinedTextField(
                        value = mobile,
                        onValueChange = { mobile = it },
                        label = { Text("Mobile Number") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true
                    )
                    OutlinedTextField(value = issue, onValueChange = { issue = it }, label = { Text("How can BAJRANG VEGETABLE help?") })
                }
            },
            confirmButton = {
                Button(
                    enabled = !isMutating,
                    onClick = {
                        onSubmitSupportHandoff(name, mobile, issue) {
                            showHandoffDialog = false
                        }
                    }
                ) { Text("Send Request") }
            },
            dismissButton = {
                TextButton(onClick = { showHandoffDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
fun CustomerRecipePlannerScreen(
    state: CustomerStorefrontState,
    customRecipes: List<RecipeRecord>,
    lang: StorefrontLanguage,
    consolidatedPlan: ConsolidatedRecipePlanResult,
    pantryQuantities: Map<String, Double>,
    varietyOverrides: Map<String, String>,
    saleOptionOverrides: Map<String, String>,
    lastCartAddReport: PartialCartAddReport?,
    isMutating: Boolean,
    onClearCartAddReport: () -> Unit,
    onAddDish: (RecipeRecord, Int) -> Unit,
    onUpdateServings: (String, Int) -> Unit,
    onRemoveDish: (String) -> Unit,
    onClearPlanner: () -> Unit,
    onSetPantryQty: (String, Double) -> Unit,
    onSelectVariety: (String, String) -> Unit,
    onSelectSaleOption: (String, String) -> Unit,
    onToggleRowSelection: (String, Boolean) -> Unit,
    onCreateCustomAiRecipe: (String, Int, String) -> Unit,
    onAddSelectedToCart: () -> Unit,
    onSavePlan: (String) -> Unit,
    onOpenCart: () -> Unit
) {
    if (!state.aiSettings.recipePlannerEnabled) {
        Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Card {
                Text(
                    text = "Recipe Intelligence Planner is temporarily paused by BAJRANG VEGETABLE.",
                    modifier = Modifier.padding(20.dp)
                )
            }
        }
        return
    }

    var searchQuery by remember { mutableStateOf("") }
    var showCustomDialog by remember { mutableStateOf(false) }

    val allRecipes = remember(state.recipes, customRecipes, searchQuery) {
        val q = searchQuery.trim().lowercase()
        (customRecipes + state.recipes).filter { r ->
            q.isBlank() ||
                r.recipeNameEn.lowercase().contains(q) ||
                r.recipeNameGu.lowercase().contains(q) ||
                r.recipeNameHi.lowercase().contains(q) ||
                r.aliases.any { it.lowercase().contains(q) }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("customer_recipe_planner_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = when (lang) {
                            StorefrontLanguage.GU -> "AI વાનગી અને ગ્રોસરી પ્લાનર"
                            StorefrontLanguage.HI -> "AI रेसिपी और ग्रोसरी प्लानर"
                            StorefrontLanguage.EN -> "Recipe Intelligence & Meal Planner"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Select 1 or more dishes, set people count (1–50), subtract pantry stock, and add to shared cart.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                OutlinedButton(onClick = { showCustomDialog = true }) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Custom Dish")
                }
            }
        }

        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search Pav Bhaji, Undhiyu, Dal, Kachumber...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }

        // Available Curated Recipes strip
        item {
            LazyColumnPickerRow(
                recipes = allRecipes,
                selectedIds = consolidatedPlan.dishes.map { it.recipe.id }.toSet(),
                lang = lang,
                onToggleDish = { recipe ->
                    if (consolidatedPlan.dishes.any { it.recipe.id == recipe.id }) {
                        onRemoveDish(recipe.id)
                    } else {
                        onAddDish(recipe, recipe.baseServings)
                    }
                }
            )
        }

        // Partial Cart Add Report Banner
        lastCartAddReport?.let { report ->
            item {
                Card(colors = CardDefaults.cardColors(containerColor = StatusInfo.copy(alpha = 0.12f))) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Cart Update Report", fontWeight = FontWeight.Bold, color = StatusInfo)
                            TextButton(onClick = onClearCartAddReport) { Text("Dismiss") }
                        }
                        Text("Added (${report.addedItems.size}): ${report.addedItems.joinToString()}", style = MaterialTheme.typography.bodySmall)
                        if (report.skippedItems.isNotEmpty()) {
                            Text(
                                "Skipped (${report.skippedItems.size}): ${report.skippedItems.joinToString { "${it.first} (${it.second})" }}",
                                style = MaterialTheme.typography.bodySmall,
                                color = StatusWarning
                            )
                        }
                        Button(onClick = onOpenCart) { Text("Go to Shared Cart") }
                    }
                }
            }
        }

        // Selected Dishes & People Steppers
        if (consolidatedPlan.dishes.isNotEmpty()) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Selected Dishes (${consolidatedPlan.dishes.size})", fontWeight = FontWeight.Bold)
                            TextButton(onClick = onClearPlanner) { Text("Clear All") }
                        }
                        consolidatedPlan.dishes.forEach { sel ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(sel.recipe.localizedName(lang), fontWeight = FontWeight.Medium)
                                    Text(
                                        text = if (sel.recipe.verificationEnum == RecipeVerificationStatus.VERIFIED) "Owner Verified" else "AI Suggestion (Unverified)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (sel.recipe.verificationEnum == RecipeVerificationStatus.VERIFIED) StatusSuccess else StatusWarning
                                    )
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        enabled = sel.servings > 1,
                                        onClick = { onUpdateServings(sel.recipe.id, sel.servings - 1) }
                                    ) {
                                        Icon(Icons.Default.Remove, contentDescription = "Decrease people")
                                    }
                                    Text("${sel.servings} ppl", fontWeight = FontWeight.Bold)
                                    IconButton(
                                        enabled = sel.servings < 50,
                                        onClick = { onUpdateServings(sel.recipe.id, sel.servings + 1) }
                                    ) {
                                        Icon(Icons.Default.Add, contentDescription = "Increase people")
                                    }
                                    IconButton(onClick = { onRemoveDish(sel.recipe.id) }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Remove dish", tint = StatusDanger)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (consolidatedPlan.hasUnverifiedRecipe) {
                item {
                    Surface(color = StatusWarning.copy(alpha = 0.14f), shape = RoundedCornerShape(8.dp)) {
                        Row(modifier = Modifier.padding(10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.WarningAmber, contentDescription = null, tint = StatusWarning)
                            Text(
                                text = "AI Suggestion (Unverified) — Review Ingredients & quantities before adding to cart.",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = StatusWarning
                            )
                        }
                    }
                }
            }

            item {
                Text(
                    text = "Consolidated Ingredients (${consolidatedPlan.rows.size}) • Available: ${consolidatedPlan.purchasableCount} • OOS: ${consolidatedPlan.outOfStockCount} • Not Sold: ${consolidatedPlan.notSoldCount}",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
            }

            items(consolidatedPlan.rows, key = { it.rowKey }) { row ->
                ConsolidatedIngredientRowCard(
                    row = row,
                    lang = lang,
                    homeQtyValue = pantryQuantities[row.rowKey],
                    selectedVarietyId = varietyOverrides[row.rowKey],
                    selectedOptionId = saleOptionOverrides[row.rowKey],
                    onSetPantryQty = { q -> onSetPantryQty(row.rowKey, q) },
                    onSelectVariety = { pid -> onSelectVariety(row.rowKey, pid) },
                    onSelectOption = { oid -> onSelectSaleOption(row.rowKey, oid) },
                    onToggleSelect = { sel -> onToggleRowSelection(row.rowKey, sel) }
                )
            }

            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Estimated Selected Total", fontWeight = FontWeight.Bold)
                            Text(
                                text = CurrencyMath.formatPaiseToInr(consolidatedPlan.estimatedTotalPaise),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                enabled = !isMutating,
                                onClick = { onSavePlan("") },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.BookmarkAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Save Plan")
                            }
                            Button(
                                enabled = !isMutating && consolidatedPlan.rows.any { it.selectedForCart },
                                onClick = onAddSelectedToCart,
                                modifier = Modifier.weight(1f).testTag("recipe_add_to_cart_button")
                            ) {
                                Icon(Icons.Default.AddShoppingCart, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Add to Cart")
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCustomDialog) {
        var title by remember { mutableStateOf("") }
        var servings by remember { mutableIntStateOf(4) }
        var lines by remember { mutableStateOf("Potato, 300, g\nTomato, 250, g\nCoriander, 1, bunch") }

        AlertDialog(
            onDismissRequest = { showCustomDialog = false },
            title = { Text("Create Custom / AI Dish Plan") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        "Marked as AI Suggestion (Unverified) until verified by BAJRANG VEGETABLE.",
                        style = MaterialTheme.typography.labelSmall,
                        color = StatusWarning
                    )
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Dish Name") }, singleLine = true)
                    OutlinedTextField(
                        value = servings.toString(),
                        onValueChange = { v -> servings = v.toIntOrNull()?.coerceIn(1, 50) ?: 4 },
                        label = { Text("People / Servings (1–50)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = lines,
                        onValueChange = { lines = it },
                        label = { Text("Ingredients (Name, Qty, Unit per line)") },
                        minLines = 3
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    onCreateCustomAiRecipe(title, servings, lines)
                    showCustomDialog = false
                }) { Text("Generate & Match Store") }
            },
            dismissButton = {
                TextButton(onClick = { showCustomDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun LazyColumnPickerRow(
    recipes: List<RecipeRecord>,
    selectedIds: Set<String>,
    lang: StorefrontLanguage,
    onToggleDish: (RecipeRecord) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        recipes.forEach { recipe ->
            val selected = selectedIds.contains(recipe.id)
            FilterChip(
                selected = selected,
                onClick = { onToggleDish(recipe) },
                leadingIcon = { Icon(Icons.Default.MenuBook, contentDescription = null, modifier = Modifier.size(16.dp)) },
                label = { Text(recipe.localizedName(lang)) }
            )
        }
    }
}

@Composable
private fun ConsolidatedIngredientRowCard(
    row: ComputedRecipeIngredientRow,
    lang: StorefrontLanguage,
    homeQtyValue: Double?,
    selectedVarietyId: String?,
    selectedOptionId: String?,
    onSetPantryQty: (Double) -> Unit,
    onSelectVariety: (String) -> Unit,
    onSelectOption: (String) -> Unit,
    onToggleSelect: (Boolean) -> Unit
) {
    val badgeColor = when (row.availabilityStatus) {
        IngredientAvailabilityStatus.AVAILABLE_IN_STOCK,
        IngredientAvailabilityStatus.AVAILABLE_IN_CATALOGUE -> StatusSuccess
        IngredientAvailabilityStatus.OUT_OF_STOCK -> StatusDanger
        IngredientAvailabilityStatus.NEEDS_CUSTOMER_CONFIRMATION -> StatusWarning
        IngredientAvailabilityStatus.NOT_SOLD_BY_BUSINESS,
        IngredientAvailabilityStatus.OPTIONAL_INGREDIENT -> StatusInfo
    }

    var pantryText by remember(row.rowKey, homeQtyValue) {
        mutableStateOf(if (homeQtyValue != null && homeQtyValue > 0.0) homeQtyValue.toString() else "")
    }

    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Checkbox(
                    checked = row.selectedForCart,
                    enabled = row.matchedProduct != null && row.selectedSaleOption != null && row.packCount > 0.0,
                    onCheckedChange = onToggleSelect
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(row.localizedName(lang), fontWeight = FontWeight.Bold)
                    Text(
                        text = RecipeIntelligenceEngine.formatDishSummaryLine(row, lang),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(color = badgeColor.copy(alpha = 0.14f), shape = RoundedCornerShape(6.dp)) {
                    Text(
                        text = row.availabilityStatus.localizedLabel(lang),
                        style = MaterialTheme.typography.labelSmall,
                        color = badgeColor,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }

            if (row.warningNote.isNotBlank()) {
                Text(row.warningNote, style = MaterialTheme.typography.labelSmall, color = StatusWarning)
            }

            // Candidate Variety Picker when ambiguous
            if (row.candidateProducts.size > 1) {
                Text("Select Variety:", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    row.candidateProducts.forEach { cand ->
                        FilterChip(
                            selected = (selectedVarietyId ?: row.matchedProduct?.id) == cand.id,
                            onClick = { onSelectVariety(cand.id) },
                            label = { Text(if (lang == StorefrontLanguage.GU) cand.nameGu.ifBlank { cand.nameEn } else cand.nameEn) }
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = pantryText,
                    onValueChange = { raw ->
                        pantryText = raw
                        onSetPantryQty(raw.toDoubleOrNull() ?: 0.0)
                    },
                    label = { Text("At Home (${row.requiredUnit})") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Net Need: ${RecipeIntelligenceEngine.formatReadableQuantity(row.netPurchaseQuantity, row.requiredUnit)}",
                        style = MaterialTheme.typography.labelMedium
                    )
                    if (row.selectedSaleOption != null && row.packCount > 0.0) {
                        Text(
                            text = "Pack: ${row.packCount} × ${row.selectedSaleOption.optionName} = ${CurrencyMath.formatPaiseToInr(row.packLineEstimatePaise)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            if (row.matchedProduct != null && row.matchedProduct.saleOptions.count { it.active } > 1) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    row.matchedProduct.saleOptions.filter { it.active }.forEach { opt ->
                        FilterChip(
                            selected = (selectedOptionId ?: row.selectedSaleOption?.id) == opt.id,
                            onClick = { onSelectOption(opt.id) },
                            label = { Text(opt.optionName) }
                        )
                    }
                }
            }
        }
    }
}
