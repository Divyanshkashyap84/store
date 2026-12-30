package com.example.ui.screens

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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Preview
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.ShoppingCartCheckout
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.AdminIntelligenceState
import com.example.data.model.AiAndStorefrontSettings
import com.example.data.model.AiChatMessageItem
import com.example.data.model.CatalogProduct
import com.example.data.model.DashboardCatalogMetrics
import com.example.data.model.OrderDashboardMetrics
import com.example.data.model.PaymentDashboardMetrics
import com.example.data.model.PermissionKey
import com.example.data.model.Phase1Workspace
import com.example.data.model.ProductCategory
import com.example.data.model.PublicationStatus
import com.example.data.model.RecipeIngredient
import com.example.data.model.RecipeRecord
import com.example.data.model.RecipeSourceType
import com.example.data.model.RecipeVerificationStatus
import com.example.data.model.StorefrontLanguage
import com.example.data.model.WebsiteOffer
import com.example.data.model.WebsiteVisibility
import com.example.data.model.SupportHandoffRecord
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusInfo
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning
import com.example.util.CurrencyMath
import java.util.UUID

@Composable
fun AdminRecipeManagementScreen(
    workspace: Phase1Workspace,
    intelligenceState: AdminIntelligenceState,
    catalogProducts: List<CatalogProduct>,
    isMutating: Boolean,
    onSeedStarterRecipes: () -> Unit,
    onSaveRecipe: (RecipeRecord, () -> Unit) -> Unit,
    onDeleteRecipe: (RecipeRecord) -> Unit,
    onToggleVerifyPublish: (RecipeRecord, Boolean, Boolean) -> Unit,
    onSaveAiSettings: (AiAndStorefrontSettings) -> Unit,
    onImportJson: (String, () -> Unit) -> Unit,
    exportJson: (List<RecipeRecord>) -> String,
    modifier: Modifier = Modifier
) {
    val canManage = workspace.effectivePermissions.contains(PermissionKey.AI_AND_RECIPES_MANAGE)
    if (!canManage) {
        RestrictedIntelligenceCard(workspace.currentRole.displayName)
        return
    }

    var selectedTab by remember { mutableIntStateOf(0) }
    var editingRecipe by remember { mutableStateOf<RecipeRecord?>(null) }

    Column(modifier = modifier.fillMaxSize().testTag("admin_recipe_management_screen")) {
        TabRow(selectedTabIndex = selectedTab) {
            Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Recipes (${intelligenceState.recipes.size})") })
            Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Aliases & Scaling") })
            Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text("Import / Export") })
        }

        when (selectedTab) {
            0 -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            Button(
                                enabled = !isMutating,
                                onClick = onSeedStarterRecipes,
                                modifier = Modifier.weight(1f).testTag("seed_recipes_button")
                            ) {
                                Text("Seed 8 Gujarati Recipes")
                            }
                            OutlinedButton(
                                onClick = {
                                    editingRecipe = RecipeRecord(
                                        businessId = workspace.business.id,
                                        baseServings = 4,
                                        ingredients = listOf(
                                            RecipeIngredient("ing_1", "Potato", "બટાકા", "आलू", 300.0, "g")
                                        )
                                    )
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("New Recipe")
                            }
                        }
                    }

                    items(intelligenceState.recipes, key = { it.id }) { recipe ->
                        val isVerified = recipe.verificationEnum == RecipeVerificationStatus.VERIFIED
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("${recipe.recipeNameEn} • ${recipe.recipeNameGu}", fontWeight = FontWeight.Bold)
                                        Text(
                                            text = "${recipe.cuisine} • Base ${recipe.baseServings} ppl • ${recipe.ingredients.size} ingredients",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Surface(
                                        color = (if (isVerified) StatusSuccess else StatusWarning).copy(alpha = 0.14f),
                                        shape = RoundedCornerShape(6.dp)
                                    ) {
                                        Text(
                                            text = if (recipe.published) "${recipe.verificationEnum.label} • Live" else "${recipe.verificationEnum.label} • Draft",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (isVerified) StatusSuccess else StatusWarning,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }

                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    OutlinedButton(onClick = { editingRecipe = recipe }) {
                                        Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Edit / Map")
                                    }
                                    OutlinedButton(
                                        enabled = !isMutating,
                                        onClick = { onToggleVerifyPublish(recipe, true, !recipe.published) }
                                    ) {
                                        Text(if (recipe.published) "Unpublish" else "Verify & Publish")
                                    }
                                    IconButton(onClick = { onDeleteRecipe(recipe) }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Delete recipe", tint = StatusDanger)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            1 -> {
                val settings = intelligenceState.aiSettings
                var aliasKey by remember { mutableStateOf("") }
                var aliasVal by remember { mutableStateOf("") }
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        Text("Custom Gujlish / Hinglish / Produce Aliases", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            "Maps local customer terms (e.g., 'kothmir' -> 'coriander', 'bataka' -> 'potato') across Search, AI Assistant, and Recipe Planner.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    item {
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = aliasKey,
                                    onValueChange = { aliasKey = it },
                                    label = { Text("Customer Term (e.g. marchu, tameta)") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = aliasVal,
                                    onValueChange = { aliasVal = it },
                                    label = { Text("Catalogue Term (e.g. green chilli, tomato)") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Button(
                                    enabled = !isMutating && aliasKey.isNotBlank() && aliasVal.isNotBlank(),
                                    onClick = {
                                        val nextAliases = settings.customAliases + (aliasKey.trim().lowercase() to aliasVal.trim())
                                        onSaveAiSettings(settings.copy(customAliases = nextAliases))
                                        aliasKey = ""
                                        aliasVal = ""
                                    }
                                ) { Text("Add Alias Rule") }
                            }
                        }
                    }
                    items(settings.customAliases.entries.toList(), key = { it.key }) { (k, v) ->
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("\"$k\" -> \"$v\"", fontWeight = FontWeight.Medium)
                                IconButton(onClick = {
                                    val next = settings.customAliases - k
                                    onSaveAiSettings(settings.copy(customAliases = next))
                                }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Remove alias", tint = StatusDanger)
                                }
                            }
                        }
                    }
                }
            }

            2 -> {
                var jsonPayload by remember { mutableStateOf("") }
                var exportedPreview by remember { mutableStateOf("") }
                Column(
                    modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("JSON Import / Export", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { exportedPreview = exportJson(intelligenceState.recipes) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Export Current JSON")
                        }
                    }
                    if (exportedPreview.isNotBlank()) {
                        OutlinedTextField(
                            value = exportedPreview,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Exported Recipes JSON") },
                            minLines = 5,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    HorizontalDivider()
                    OutlinedTextField(
                        value = jsonPayload,
                        onValueChange = { jsonPayload = it },
                        label = { Text("Paste Recipes JSON Array to Import") },
                        minLines = 5,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        enabled = !isMutating && jsonPayload.isNotBlank(),
                        onClick = {
                            onImportJson(jsonPayload) { jsonPayload = "" }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Import Recipes JSON")
                    }
                }
            }
        }
    }

    editingRecipe?.let { initial ->
        RecipeEditorDialog(
            initial = initial,
            catalogProducts = catalogProducts,
            isMutating = isMutating,
            onDismiss = { editingRecipe = null },
            onSave = { saved ->
                onSaveRecipe(saved) { editingRecipe = null }
            }
        )
    }
}

@Composable
private fun RecipeEditorDialog(
    initial: RecipeRecord,
    catalogProducts: List<CatalogProduct>,
    isMutating: Boolean,
    onDismiss: () -> Unit,
    onSave: (RecipeRecord) -> Unit
) {
    var nameEn by remember { mutableStateOf(initial.recipeNameEn) }
    var nameGu by remember { mutableStateOf(initial.recipeNameGu) }
    var nameHi by remember { mutableStateOf(initial.recipeNameHi) }
    var baseServings by remember { mutableStateOf(initial.baseServings.toString()) }
    var published by remember { mutableStateOf(initial.published) }
    var verified by remember { mutableStateOf(initial.verificationEnum == RecipeVerificationStatus.VERIFIED) }
    var ingredients by remember { mutableStateOf(initial.ingredients) }

    var newIngName by remember { mutableStateOf("") }
    var newIngQty by remember { mutableStateOf("250") }
    var newIngUnit by remember { mutableStateOf("g") }
    var newIngProductId by remember { mutableStateOf("") }
    var productSearch by remember { mutableStateOf("") }

    val matchedOptions = remember(catalogProducts, productSearch) {
        val q = productSearch.trim().lowercase()
        if (q.length < 2) emptyList()
        else catalogProducts.filter {
            it.nameEn.lowercase().contains(q) || it.nameGu.lowercase().contains(q) || it.sku.lowercase().contains(q)
        }.take(5)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial.id.isBlank()) "Create Recipe" else "Edit ${initial.recipeNameEn}") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(value = nameEn, onValueChange = { nameEn = it }, label = { Text("Recipe Name (English) *") }, singleLine = true)
                OutlinedTextField(value = nameGu, onValueChange = { nameGu = it }, label = { Text("Recipe Name (Gujarati)") }, singleLine = true)
                OutlinedTextField(value = nameHi, onValueChange = { nameHi = it }, label = { Text("Recipe Name (Hindi)") }, singleLine = true)
                OutlinedTextField(
                    value = baseServings,
                    onValueChange = { baseServings = it },
                    label = { Text("Base Servings") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Text("Owner Verified")
                    Switch(checked = verified, onCheckedChange = { verified = it })
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Text("Published on Storefront")
                    Switch(checked = published, onCheckedChange = { published = it })
                }
                HorizontalDivider()
                Text("Ingredients (${ingredients.size})", fontWeight = FontWeight.Bold)
                ingredients.forEach { ing ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("${ing.ingredientNameEn} • ${ing.baseQuantity} ${ing.unit}", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                        IconButton(onClick = { ingredients = ingredients.filterNot { it.id == ing.id } }) {
                            Icon(Icons.Default.Delete, contentDescription = "Remove ingredient", tint = StatusDanger)
                        }
                    }
                }
                OutlinedTextField(value = newIngName, onValueChange = { newIngName = it }, label = { Text("Add Ingredient Name") }, singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = newIngQty,
                        onValueChange = { newIngQty = it },
                        label = { Text("Qty") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = newIngUnit,
                        onValueChange = { newIngUnit = it },
                        label = { Text("Unit (g/kg/bunch/piece)") },
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                }
                OutlinedTextField(
                    value = productSearch,
                    onValueChange = { productSearch = it },
                    label = { Text("Map Store Product (optional search)") },
                    singleLine = true
                )
                if (matchedOptions.isNotEmpty()) {
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        matchedOptions.forEach { p ->
                            FilterChip(
                                selected = newIngProductId == p.id,
                                onClick = { newIngProductId = p.id },
                                label = { Text("${p.nameEn} (${p.id.takeLast(6)})") }
                            )
                        }
                    }
                }
                OutlinedButton(
                    onClick = {
                        if (newIngName.isNotBlank()) {
                            ingredients = ingredients + RecipeIngredient(
                                id = "ing_${UUID.randomUUID().toString().take(8)}",
                                ingredientNameEn = newIngName.trim(),
                                ingredientNameGu = newIngName.trim(),
                                ingredientNameHi = newIngName.trim(),
                                baseQuantity = newIngQty.toDoubleOrNull() ?: 100.0,
                                unit = newIngUnit.trim().ifBlank { "g" },
                                matchedProductId = newIngProductId
                            )
                            newIngName = ""
                            newIngProductId = ""
                            productSearch = ""
                        }
                    }
                ) { Text("Add Ingredient") }
            }
        },
        confirmButton = {
            Button(
                enabled = !isMutating && nameEn.isNotBlank() && ingredients.isNotEmpty(),
                onClick = {
                    onSave(
                        initial.copy(
                            recipeNameEn = nameEn.trim(),
                            recipeNameGu = nameGu.trim(),
                            recipeNameHi = nameHi.trim(),
                            baseServings = baseServings.toIntOrNull()?.coerceIn(1, 50) ?: 4,
                            ingredients = ingredients,
                            published = published,
                            sourceType = if (verified) RecipeSourceType.OWNER_VERIFIED.wireValue else initial.sourceType,
                            verificationStatus = if (verified) RecipeVerificationStatus.VERIFIED.wireValue else RecipeVerificationStatus.NEEDS_REVIEW.wireValue
                        )
                    )
                }
            ) { Text("Save Recipe") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun AdminAiAssistantScreen(
    workspace: Phase1Workspace,
    intelligenceState: AdminIntelligenceState,
    categories: List<ProductCategory>,
    catalogProducts: List<CatalogProduct>,
    playgroundMessages: List<AiChatMessageItem>,
    isPlaygroundRunning: Boolean,
    isMutating: Boolean,
    onSaveSettings: (AiAndStorefrontSettings) -> Unit,
    onResolveHandoff: (SupportHandoffRecord) -> Unit,
    onRunPlaygroundPrompt: (String, StorefrontLanguage) -> Unit,
    onClearPlayground: () -> Unit,
    onRespondHandoff: (SupportHandoffRecord, String, String) -> Unit = { h, _, _ -> onResolveHandoff(h) },
    modifier: Modifier = Modifier
) {
    val canManage = workspace.effectivePermissions.contains(PermissionKey.AI_AND_RECIPES_MANAGE)
    if (!canManage) {
        RestrictedIntelligenceCard(workspace.currentRole.displayName)
        return
    }

    var selectedTab by remember { mutableIntStateOf(0) }
    val s = intelligenceState.aiSettings

    Column(modifier = modifier.fillMaxSize().testTag("admin_ai_assistant_screen")) {
        TabRow(selectedTabIndex = selectedTab) {
            Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("AI Controls") })
            Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Prompt Playground") })
            Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text("Support (${intelligenceState.supportHandoffs.count { it.status != "RESOLVED" }})") })
        }

        when (selectedTab) {
            0 -> {
                var aiEnabled by remember(s) { mutableStateOf(s.aiEnabled) }
                var recipeEnabled by remember(s) { mutableStateOf(s.recipePlannerEnabled) }
                var greetingGu by remember(s) { mutableStateOf(s.greetingGu) }
                var greetingHi by remember(s) { mutableStateOf(s.greetingHi) }
                var greetingEn by remember(s) { mutableStateOf(s.greetingEn) }
                var customInstr by remember(s) { mutableStateOf(s.customStoreInstructions) }

                Column(
                    modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("AI Assistant & Multilingual Controls", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("Enable Gemini AI Assistant")
                                Switch(checked = aiEnabled, onCheckedChange = { aiEnabled = it })
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("Enable Recipe Meal Planner")
                                Switch(checked = recipeEnabled, onCheckedChange = { recipeEnabled = it })
                            }
                        }
                    }
                    OutlinedTextField(value = greetingGu, onValueChange = { greetingGu = it }, label = { Text("Gujarati Greeting") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = greetingHi, onValueChange = { greetingHi = it }, label = { Text("Hindi Greeting") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = greetingEn, onValueChange = { greetingEn = it }, label = { Text("English Greeting") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = customInstr, onValueChange = { customInstr = it }, label = { Text("Store System Instructions") }, minLines = 3, modifier = Modifier.fillMaxWidth())
                    Button(
                        enabled = !isMutating,
                        onClick = {
                            onSaveSettings(
                                s.copy(
                                    aiEnabled = aiEnabled,
                                    recipePlannerEnabled = recipeEnabled,
                                    greetingGu = greetingGu,
                                    greetingHi = greetingHi,
                                    greetingEn = greetingEn,
                                    customStoreInstructions = customInstr
                                )
                            )
                        },
                        modifier = Modifier.fillMaxWidth().testTag("save_ai_settings_button")
                    ) {
                        Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Save AI Configuration")
                    }
                }
            }

            1 -> {
                var promptInput by remember { mutableStateOf("") }
                var testLang by remember { mutableStateOf(StorefrontLanguage.GU) }
                Column(modifier = Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("Test Lang:", fontWeight = FontWeight.Bold)
                        StorefrontLanguage.entries.forEach { l ->
                            FilterChip(selected = testLang == l, onClick = { testLang = l }, label = { Text(l.label) })
                        }
                        Spacer(modifier = Modifier.weight(1f))
                        TextButton(onClick = onClearPlayground) { Text("Clear") }
                    }

                    OutlinedTextField(
                        value = promptInput,
                        onValueChange = { promptInput = it },
                        label = { Text("Test Customer Prompt (e.g., 5 લોકો માટે પાવ ભાજી)") },
                        modifier = Modifier.fillMaxWidth().testTag("playground_prompt_input")
                    )
                    Button(
                        enabled = promptInput.isNotBlank() && !isPlaygroundRunning,
                        onClick = {
                            val p = promptInput
                            promptInput = ""
                            onRunPlaygroundPrompt(p, testLang)
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (isPlaygroundRunning) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Run Grounded Prompt Test")
                    }

                    LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(playgroundMessages, key = { it.id }) { msg ->
                            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text("${msg.role.name} (${msg.languageCode})", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                    Text(msg.text, style = MaterialTheme.typography.bodySmall)
                                    if (msg.executedTools.isNotEmpty()) {
                                        Text("Tools: ${msg.executedTools.joinToString()}", style = MaterialTheme.typography.labelSmall, color = StatusInfo)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            2 -> {
                var staffReplyDrafts by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (intelligenceState.supportHandoffs.isEmpty()) {
                        item {
                            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                                Text("No customer support requests yet.", modifier = Modifier.padding(18.dp))
                            }
                        }
                    } else {
                        items(intelligenceState.supportHandoffs, key = { it.id }) { handoff ->
                            val isResolved = handoff.status == "RESOLVED"
                            val draft = staffReplyDrafts[handoff.id].orEmpty()
                            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text("${handoff.customerName} (${handoff.customerMobile})", fontWeight = FontWeight.Bold)
                                        Text(handoff.status, color = if (isResolved) StatusSuccess else StatusWarning, fontWeight = FontWeight.Bold)
                                    }
                                    if (handoff.orderNumber.isNotBlank()) {
                                        Text(
                                            text = "Order: ${handoff.orderNumber} • ${handoff.categoryEnum.labelEn}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                    Text(handoff.issueSummary, style = MaterialTheme.typography.bodySmall)
                                    if (handoff.conversationSnippet.isNotBlank()) {
                                        Text(handoff.conversationSnippet, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    handoff.replies.forEach { rep ->
                                        Surface(
                                            color = if (rep.senderRole == "STAFF") MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f) else MaterialTheme.colorScheme.surfaceVariant,
                                            shape = MaterialTheme.shapes.small,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text(
                                                text = "${rep.senderName}: ${rep.message}",
                                                style = MaterialTheme.typography.labelSmall,
                                                modifier = Modifier.padding(8.dp)
                                            )
                                        }
                                    }
                                    if (!isResolved) {
                                        OutlinedTextField(
                                            value = draft,
                                            onValueChange = { staffReplyDrafts = staffReplyDrafts + (handoff.id to it) },
                                            label = { Text("Staff Reply to Customer") },
                                            singleLine = true,
                                            modifier = Modifier.fillMaxWidth().testTag("staff_reply_input_${handoff.id}")
                                        )
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            OutlinedButton(
                                                enabled = !isMutating && draft.isNotBlank(),
                                                onClick = {
                                                    onRespondHandoff(handoff, "IN_PROGRESS", draft)
                                                    staffReplyDrafts = staffReplyDrafts + (handoff.id to "")
                                                },
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Text("Send Reply")
                                            }
                                            Button(
                                                enabled = !isMutating,
                                                onClick = {
                                                    onRespondHandoff(handoff, "RESOLVED", draft)
                                                    staffReplyDrafts = staffReplyDrafts + (handoff.id to "")
                                                },
                                                modifier = Modifier.weight(1f).testTag("resolve_handoff_${handoff.id}")
                                            ) {
                                                Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text("Resolve")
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
}

@Composable
fun AdminWebsiteManagementScreen(
    workspace: Phase1Workspace,
    intelligenceState: AdminIntelligenceState,
    catalogProducts: List<CatalogProduct>,
    isMutating: Boolean,
    onSaveSettings: (AiAndStorefrontSettings) -> Unit,
    onOpenCustomerPreview: () -> Unit,
    categories: List<ProductCategory> = emptyList(),
    onToggleCategoryVisibility: (ProductCategory) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val canManage = workspace.effectivePermissions.contains(PermissionKey.WEBSITE_SETTINGS_MANAGE) ||
        workspace.effectivePermissions.contains(PermissionKey.AI_AND_RECIPES_MANAGE)
    if (!canManage) {
        RestrictedIntelligenceCard(workspace.currentRole.displayName)
        return
    }

    val clipboardManager = LocalClipboardManager.current
    val uriHandler = LocalUriHandler.current
    val s = intelligenceState.aiSettings

    var websiteEnabled by remember(s) { mutableStateOf(s.websiteEnabled) }
    var websiteUrl by remember(s) { mutableStateOf(s.websiteUrl.ifBlank { "https://bajrangvegetablestore.vercel.app" }) }
    var maintenanceGu by remember(s) { mutableStateOf(s.maintenanceMessageGu) }
    var maintenanceEn by remember(s) { mutableStateOf(s.maintenanceMessageEn) }

    var minCartRupeesInput by remember(s) {
        mutableStateOf(
            if (s.minimumCartValuePaise <= 0L) "0"
            else (s.minimumCartValuePaise / 100L).toString()
        )
    }

    var showInventory by remember(s) { mutableStateOf(s.showInventoryOnWebsite) }
    var showExactStock by remember(s) { mutableStateOf(s.showExactStockCountOnWebsite) }
    var showLowStock by remember(s) { mutableStateOf(s.showLowStockBadgeOnWebsite) }
    var showOos by remember(s) { mutableStateOf(s.showOutOfStockProductsOnStorefront) }
    var oosGu by remember(s) { mutableStateOf(s.outOfStockLabelGu) }
    var oosHi by remember(s) { mutableStateOf(s.outOfStockLabelHi) }
    var oosEn by remember(s) { mutableStateOf(s.outOfStockLabelEn) }

    var enableCatFilter by remember(s) { mutableStateOf(s.enableCategoryFilter) }
    var enableSearchBar by remember(s) { mutableStateOf(s.enableSearchBar) }
    var enableTypeFilter by remember(s) { mutableStateOf(s.enableProductTypeFilter) }
    var enablePriceSort by remember(s) { mutableStateOf(s.enablePriceSort) }

    var heroGu by remember(s) { mutableStateOf(s.heroBannerHeadlineGu) }
    var heroEn by remember(s) { mutableStateOf(s.heroBannerHeadlineEn) }
    var subGu by remember(s) { mutableStateOf(s.heroBannerSubtextGu) }
    var subEn by remember(s) { mutableStateOf(s.heroBannerSubtextEn) }

    var offers by remember(s) { mutableStateOf(s.offers) }
    var editingOffer by remember { mutableStateOf<WebsiteOffer?>(null) }
    var showOfferDialog by remember { mutableStateOf(false) }

    val publishedCount = remember(catalogProducts) {
        catalogProducts.count { it.active && it.publicationStatusEnum == PublicationStatus.PUBLISHED }
    }
    val featuredCount = remember(catalogProducts) {
        catalogProducts.count { it.active && it.publicationStatusEnum == PublicationStatus.PUBLISHED && it.featured }
    }
    val visibleCategoryCount = remember(categories) {
        categories.count { it.active && it.websiteVisibility == WebsiteVisibility.VISIBLE.wireValue }
    }

    fun currentDraftSettings(): AiAndStorefrontSettings {
        val minCartPaise = ((minCartRupeesInput.trim().toDoubleOrNull() ?: 0.0) * 100.0)
            .toLong()
            .coerceAtLeast(0L)
        return s.copy(
            websiteEnabled = websiteEnabled,
            websiteUrl = websiteUrl.trim().ifBlank { "https://bajrangvegetablestore.vercel.app" },
            maintenanceMessageGu = maintenanceGu.trim(),
            maintenanceMessageEn = maintenanceEn.trim(),
            minimumCartValuePaise = minCartPaise,
            showInventoryOnWebsite = showInventory,
            showExactStockCountOnWebsite = showExactStock,
            showLowStockBadgeOnWebsite = showLowStock,
            showOutOfStockProductsOnStorefront = showOos,
            outOfStockLabelGu = oosGu.trim().ifBlank { "હાલ ઉપલબ્ધ નથી" },
            outOfStockLabelHi = oosHi.trim().ifBlank { "स्टॉक में नहीं" },
            outOfStockLabelEn = oosEn.trim().ifBlank { "Currently Out of Stock" },
            enableCategoryFilter = enableCatFilter,
            enableSearchBar = enableSearchBar,
            enableProductTypeFilter = enableTypeFilter,
            enablePriceSort = enablePriceSort,
            offers = offers,
            heroBannerHeadlineGu = heroGu,
            heroBannerHeadlineEn = heroEn,
            heroBannerSubtextGu = subGu,
            heroBannerSubtextEn = subEn
        )
    }

    if (showOfferDialog) {
        WebsiteOfferEditorDialog(
            initial = editingOffer,
            onDismiss = { showOfferDialog = false },
            onSave = { saved ->
                val updatedList = if (offers.any { it.id == saved.id }) {
                    offers.map { if (it.id == saved.id) saved else it }
                } else {
                    offers + saved
                }
                offers = updatedList
                showOfferDialog = false
                onSaveSettings(currentDraftSettings().copy(offers = updatedList))
            }
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
            .testTag("admin_website_management_screen"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Customer Website Command", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(
                    "$publishedCount published • $featuredCount featured • ${offers.count { it.active }} active offers",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Button(onClick = onOpenCustomerPreview, modifier = Modifier.testTag("open_customer_preview_button")) {
                Icon(Icons.Default.Preview, contentDescription = "Open in-app customer preview", modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Preview Shop")
            }
        }

        // 1. Live Vercel Website Domain & Maintenance Control
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Public, contentDescription = "Website status", tint = MaterialTheme.colorScheme.primary)
                        Column {
                            Text("Customer Website Live", fontWeight = FontWeight.SemiBold)
                            Text(
                                if (websiteEnabled) "Accepting customer orders on Vercel" else "Maintenance lock active",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Switch(
                        checked = websiteEnabled,
                        onCheckedChange = { websiteEnabled = it },
                        modifier = Modifier.testTag("website_enabled_switch")
                    )
                }

                OutlinedTextField(
                    value = websiteUrl,
                    onValueChange = { websiteUrl = it },
                    label = { Text("Live Storefront Domain") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = { clipboardManager.setText(AnnotatedString(websiteUrl.trim())) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = "Copy website URL", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Copy Link")
                    }
                    Button(
                        onClick = {
                            val target = websiteUrl.trim().ifBlank { "https://bajrangvegetablestore.vercel.app" }
                            runCatching { uriHandler.openUri(target) }
                        },
                        modifier = Modifier.weight(1f).testTag("open_live_vercel_site_button")
                    ) {
                        Icon(Icons.Default.OpenInBrowser, contentDescription = "Open live website", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Open Website")
                    }
                }

                if (!websiteEnabled) {
                    OutlinedTextField(
                        value = maintenanceGu,
                        onValueChange = { maintenanceGu = it },
                        label = { Text("Maintenance Message (Gujarati)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = maintenanceEn,
                        onValueChange = { maintenanceEn = it },
                        label = { Text("Maintenance Message (English)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        // 2. Minimum Cart Value Rule
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.ShoppingCartCheckout, contentDescription = "Minimum cart value", tint = MaterialTheme.colorScheme.primary)
                    Column {
                        Text("Minimum Cart Value", fontWeight = FontWeight.SemiBold)
                        Text("Enforced on Vercel Website & Checkout API (₹0 = no minimum)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                OutlinedTextField(
                    value = minCartRupeesInput,
                    onValueChange = { raw -> minCartRupeesInput = raw.filter { it.isDigit() } },
                    label = { Text("Minimum Cart Amount (INR ₹)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth().testTag("minimum_cart_value_input"),
                    singleLine = true
                )
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("0", "99", "149", "249", "499").forEach { preset ->
                        FilterChip(
                            selected = minCartRupeesInput == preset,
                            onClick = { minCartRupeesInput = preset },
                            label = { Text(if (preset == "0") "No Min (₹0)" else "₹$preset") }
                        )
                    }
                }
            }
        }

        // 3. Offers & Promo Codes Manager
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.LocalOffer, contentDescription = "Website offers", tint = MaterialTheme.colorScheme.primary)
                        Column {
                            Text("Website Offers & Promo Codes", fontWeight = FontWeight.SemiBold)
                            Text("${offers.count { it.active }} active of ${offers.size} total deals", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Button(
                        onClick = {
                            editingOffer = null
                            showOfferDialog = true
                        },
                        modifier = Modifier.testTag("add_website_offer_button")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Add new offer", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Add Offer")
                    }
                }

                if (offers.isEmpty()) {
                    Text(
                        "No active website offers yet. Tap 'Add Offer' to publish banners or promo codes directly to bajrangvegetablestore.vercel.app.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    offers.forEach { offer ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            offer.titleEn.ifBlank { offer.titleGu },
                                            fontWeight = FontWeight.SemiBold,
                                            style = MaterialTheme.typography.titleSmall
                                        )
                                        val discountDesc = when (offer.discountType) {
                                            "PERCENT" -> "${offer.discountValue.toInt()}% OFF"
                                            "FLAT_PAISE" -> "${CurrencyMath.formatPaiseToInr(offer.discountValue)} OFF"
                                            else -> "Featured Banner"
                                        }
                                        val minCartDesc = if (offer.minCartPaise > 0L) " • Min ${CurrencyMath.formatPaiseToInr(offer.minCartPaise)}" else ""
                                        val codeDesc = if (offer.promoCode.isNotBlank()) " • Code: ${offer.promoCode}" else ""
                                        Text("$discountDesc$minCartDesc$codeDesc", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Switch(
                                            checked = offer.active,
                                            onCheckedChange = { checked ->
                                                val updated = offers.map { if (it.id == offer.id) it.copy(active = checked) else it }
                                                offers = updated
                                                onSaveSettings(currentDraftSettings().copy(offers = updated))
                                            }
                                        )
                                        IconButton(onClick = {
                                            editingOffer = offer
                                            showOfferDialog = true
                                        }) {
                                            Icon(Icons.Default.Edit, contentDescription = "Edit offer ${offer.titleEn}")
                                        }
                                        IconButton(onClick = {
                                            val updated = offers.filterNot { it.id == offer.id }
                                            offers = updated
                                            onSaveSettings(currentDraftSettings().copy(offers = updated))
                                        }) {
                                            Icon(Icons.Default.Delete, contentDescription = "Delete offer ${offer.titleEn}")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 4. Inventory Display Rules
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.Inventory2, contentDescription = "Inventory controls", tint = MaterialTheme.colorScheme.primary)
                    Text("Website Inventory Display", fontWeight = FontWeight.SemiBold)
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Show Stock Status Badges", modifier = Modifier.weight(1f))
                    Switch(checked = showInventory, onCheckedChange = { showInventory = it })
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Show Exact Available Qty (e.g. 12.0 kg)", modifier = Modifier.weight(1f))
                    Switch(checked = showExactStock, onCheckedChange = { showExactStock = it })
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Highlight Low-Stock Items", modifier = Modifier.weight(1f))
                    Switch(checked = showLowStock, onCheckedChange = { showLowStock = it })
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Show Out-of-Stock Products with Label", modifier = Modifier.weight(1f))
                    Switch(checked = showOos, onCheckedChange = { showOos = it })
                }
                OutlinedTextField(value = oosGu, onValueChange = { oosGu = it }, label = { Text("Out-of-Stock Label (GU)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                OutlinedTextField(value = oosHi, onValueChange = { oosHi = it }, label = { Text("Out-of-Stock Label (HI)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                OutlinedTextField(value = oosEn, onValueChange = { oosEn = it }, label = { Text("Out-of-Stock Label (EN)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            }
        }

        // 5. Category Filters & Search Bar Controls
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.Category, contentDescription = "Category filter settings", tint = MaterialTheme.colorScheme.primary)
                    Column {
                        Text("Category Filter & Storefront Controls", fontWeight = FontWeight.SemiBold)
                        if (categories.isNotEmpty()) {
                            Text("$visibleCategoryCount / ${categories.size} categories visible on website", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Enable Category Filter Bar", modifier = Modifier.weight(1f))
                    Switch(checked = enableCatFilter, onCheckedChange = { enableCatFilter = it })
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Enable Produce Search Bar", modifier = Modifier.weight(1f))
                    Switch(checked = enableSearchBar, onCheckedChange = { enableSearchBar = it })
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Enable Veg / Fruit / Seasonal Filter", modifier = Modifier.weight(1f))
                    Switch(checked = enableTypeFilter, onCheckedChange = { enableTypeFilter = it })
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Enable Price & Stock Sort Menu", modifier = Modifier.weight(1f))
                    Switch(checked = enablePriceSort, onCheckedChange = { enablePriceSort = it })
                }

                if (categories.isNotEmpty()) {
                    HorizontalDivider()
                    Text("Category Website Visibility", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                    categories.sortedBy { it.displayOrder }.forEach { cat ->
                        val isVisible = cat.active && cat.websiteVisibility == WebsiteVisibility.VISIBLE.wireValue
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${cat.nameGu.ifBlank { cat.nameEn }} • ${cat.nameEn}", style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    if (isVisible) "Shown in website category filter" else "Hidden from website",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = isVisible,
                                enabled = !isMutating && cat.active,
                                onCheckedChange = { onToggleCategoryVisibility(cat) }
                            )
                        }
                    }
                }
            }
        }

        // 6. Hero Banner Copy
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Hero Banner & Store Greeting", fontWeight = FontWeight.SemiBold)
                OutlinedTextField(value = heroGu, onValueChange = { heroGu = it }, label = { Text("Hero Headline (Gujarati)") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = subGu, onValueChange = { subGu = it }, label = { Text("Hero Subtext (Gujarati)") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = heroEn, onValueChange = { heroEn = it }, label = { Text("Hero Headline (English)") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = subEn, onValueChange = { subEn = it }, label = { Text("Hero Subtext (English)") }, modifier = Modifier.fillMaxWidth())
            }
        }

        Button(
            enabled = !isMutating,
            onClick = { onSaveSettings(currentDraftSettings()) },
            modifier = Modifier.fillMaxWidth().testTag("publish_website_settings_button")
        ) {
            Icon(Icons.Default.Save, contentDescription = "Publish storefront settings", modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Publish Storefront & Website Settings")
        }
    }
}

@Composable
private fun WebsiteOfferEditorDialog(
    initial: WebsiteOffer?,
    onDismiss: () -> Unit,
    onSave: (WebsiteOffer) -> Unit
) {
    var titleGu by remember { mutableStateOf(initial?.titleGu ?: "") }
    var titleEn by remember { mutableStateOf(initial?.titleEn ?: "") }
    var subtitleEn by remember { mutableStateOf(initial?.subtitleEn ?: "") }
    var badgeText by remember { mutableStateOf(initial?.badgeText ?: "TODAY'S DEAL") }
    var promoCode by remember { mutableStateOf(initial?.promoCode ?: "") }
    var discountType by remember { mutableStateOf(initial?.discountType ?: "PERCENT") }
    var discountValueInput by remember {
        mutableStateOf(
            when {
                initial == null -> "10"
                initial.discountType == "FLAT_PAISE" -> (initial.discountValue / 100L).toString()
                initial.discountType == "PERCENT" -> initial.discountValue.toInt().toString()
                else -> "0"
            }
        )
    }
    var minCartRupees by remember {
        mutableStateOf(((initial?.minCartPaise ?: 0L) / 100L).toString())
    }
    var maxDiscountRupees by remember {
        mutableStateOf(((initial?.maxDiscountPaise ?: 0L) / 100L).toString())
    }
    var active by remember { mutableStateOf(initial?.active ?: true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Create Website Offer" else "Edit Website Offer") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(value = titleEn, onValueChange = { titleEn = it }, label = { Text("Offer Title (English)*") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = titleGu, onValueChange = { titleGu = it }, label = { Text("Offer Title (Gujarati)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = subtitleEn, onValueChange = { subtitleEn = it }, label = { Text("Details / Note") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = badgeText, onValueChange = { badgeText = it }, label = { Text("Badge Label (e.g. SAVE 10%)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(
                    value = promoCode,
                    onValueChange = { promoCode = it.uppercase().filter { ch -> ch.isLetterOrDigit() } },
                    label = { Text("Promo Code (blank = banner only)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    listOf(
                        "PERCENT" to "% Off",
                        "FLAT_PAISE" to "Flat ₹ Off",
                        "BANNER_ONLY" to "Banner Only"
                    ).forEach { (type, label) ->
                        FilterChip(selected = discountType == type, onClick = { discountType = type }, label = { Text(label) })
                    }
                }
                if (discountType != "BANNER_ONLY") {
                    OutlinedTextField(
                        value = discountValueInput,
                        onValueChange = { raw -> discountValueInput = raw.filter { it.isDigit() } },
                        label = { Text(if (discountType == "PERCENT") "Discount Percentage (1-90)" else "Flat Discount (₹)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                OutlinedTextField(
                    value = minCartRupees,
                    onValueChange = { raw -> minCartRupees = raw.filter { it.isDigit() } },
                    label = { Text("Min Cart Value for Offer (₹)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (discountType == "PERCENT") {
                    OutlinedTextField(
                        value = maxDiscountRupees,
                        onValueChange = { raw -> maxDiscountRupees = raw.filter { it.isDigit() } },
                        label = { Text("Max Discount Cap (₹, 0 = no cap)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Offer Active")
                    Switch(checked = active, onCheckedChange = { active = it })
                }
            }
        },
        confirmButton = {
            Button(
                enabled = titleEn.isNotBlank() || titleGu.isNotBlank(),
                onClick = {
                    val rawVal = discountValueInput.toLongOrNull() ?: 0L
                    val storedVal = when (discountType) {
                        "PERCENT" -> rawVal.coerceIn(1L, 90L)
                        "FLAT_PAISE" -> rawVal.coerceAtLeast(1L) * 100L
                        else -> 0L
                    }
                    onSave(
                        WebsiteOffer(
                            id = initial?.id ?: "offer_${UUID.randomUUID().toString().take(8)}",
                            titleEn = titleEn.trim().ifBlank { titleGu.trim() },
                            titleGu = titleGu.trim().ifBlank { titleEn.trim() },
                            titleHi = titleEn.trim().ifBlank { titleGu.trim() },
                            subtitleEn = subtitleEn.trim(),
                            badgeText = badgeText.trim().ifBlank { "OFFER" },
                            promoCode = promoCode.trim().uppercase(),
                            discountType = discountType,
                            discountValue = storedVal,
                            minCartPaise = (minCartRupees.toLongOrNull() ?: 0L).coerceAtLeast(0L) * 100L,
                            maxDiscountPaise = (maxDiscountRupees.toLongOrNull() ?: 0L).coerceAtLeast(0L) * 100L,
                            active = active
                        )
                    )
                }
            ) {
                Text("Save Offer")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun AdminReportsScreen(
    catalogMetrics: DashboardCatalogMetrics,
    paymentMetrics: PaymentDashboardMetrics,
    orderMetrics: OrderDashboardMetrics,
    intelligenceState: AdminIntelligenceState,
    modifier: Modifier = Modifier
) {
    val events = intelligenceState.analyticsEvents
    val aiQueriesCount = events.count { it.eventType == "AI_QUERY" }
    val recipePlansCount = events.count { it.eventType == "RECIPE_PLANNED" }
    val recipeCartAddsCount = events.count { it.eventType == "CART_ADD_RECIPE" }
    val aiCartAddsCount = events.count { it.eventType == "CART_ADD_AI" }

    LazyColumn(
        modifier = modifier.fillMaxSize().testTag("admin_reports_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("Live Commerce, Recipe & AI Reports", style = MaterialTheme.typography.titleLarge)
            Text("Computed strictly from real Firestore records — zero simulated metrics.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Orders & Payments", fontWeight = FontWeight.Bold)
                    Text("Total Orders: ${orderMetrics.totalOrders} • Completed: ${orderMetrics.completedOrders}")
                    Text("Verified Revenue: ${CurrencyMath.formatPaiseToInr(paymentMetrics.totalVerifiedPaise)}")
                    Text("Pending Payment Verification: ${paymentMetrics.pendingVerification}")
                }
            }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Catalogue Health", fontWeight = FontWeight.Bold)
                    Text("Total Products: ${catalogMetrics.totalProducts} (${catalogMetrics.publishedProducts} Published)")
                    Text("Low Stock: ${catalogMetrics.lowStockProducts} • Out of Stock: ${catalogMetrics.outOfStockProducts}")
                    Text("Verified Recipes Published: ${intelligenceState.recipes.count { it.published }} / ${intelligenceState.recipes.size}")
                }
            }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Customer AI & Recipe Usage", fontWeight = FontWeight.Bold)
                    Text("AI Queries Logged: $aiQueriesCount • AI Cart Adds: $aiCartAddsCount")
                    Text("Recipe Plans Built: $recipePlansCount • Recipe Cart Adds: $recipeCartAddsCount")
                    Text("Support Handoffs Open: ${intelligenceState.supportHandoffs.count { it.status == "OPEN" }}")
                }
            }
        }
    }
}

@Composable
private fun RestrictedIntelligenceCard(roleName: String) {
    Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(modifier = Modifier.padding(22.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(Icons.Default.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(36.dp))
                Text("Permission Required", style = MaterialTheme.typography.titleMedium)
                Text("Role '$roleName' cannot modify Recipes, AI Settings, or Website Configuration.", style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
