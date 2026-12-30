package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ai.BajrangAiCommerceEngine
import com.example.data.firebase.BajrangCustomerCommerceRepository
import com.example.data.model.AdminIntelligenceState
import com.example.data.model.AiAndStorefrontSettings
import com.example.data.model.AiChatMessageItem
import com.example.data.model.AiChatRole
import com.example.data.model.CatalogProduct
import com.example.data.model.CustomerCartRecord
import com.example.data.model.Phase1Workspace
import com.example.data.model.ProductCategory
import com.example.data.model.PublicStoreDirectoryEntry
import com.example.data.model.RecipeIngredient
import com.example.data.model.RecipeRecord
import com.example.data.model.RecipeSourceType
import com.example.data.model.RecipeVerificationStatus
import com.example.data.model.StorefrontLanguage
import com.example.data.model.SupportHandoffRecord
import com.example.util.NetworkMonitor
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

class AdminIntelligenceViewModel(
    private val repository: BajrangCustomerCommerceRepository,
    private val aiEngine: BajrangAiCommerceEngine,
    private val networkMonitor: NetworkMonitor
) : ViewModel() {

    private val _intelligenceState = MutableStateFlow(AdminIntelligenceState())
    val intelligenceState: StateFlow<AdminIntelligenceState> = _intelligenceState.asStateFlow()

    private val _isMutating = MutableStateFlow(false)
    val isMutating: StateFlow<Boolean> = _isMutating.asStateFlow()

    private val _actionMessage = MutableStateFlow<String?>(null)
    val actionMessage: StateFlow<String?> = _actionMessage.asStateFlow()

    private val _playgroundMessages = MutableStateFlow<List<AiChatMessageItem>>(emptyList())
    val playgroundMessages: StateFlow<List<AiChatMessageItem>> = _playgroundMessages.asStateFlow()

    private val _isPlaygroundRunning = MutableStateFlow(false)
    val isPlaygroundRunning: StateFlow<Boolean> = _isPlaygroundRunning.asStateFlow()

    val isOnline: StateFlow<Boolean> = networkMonitor.observeIsOnline()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    private var streamJob: Job? = null
    private var boundKey: String = ""

    fun bindWorkspace(workspace: Phase1Workspace) {
        val perms = workspace.effectivePermissions
        val nextKey = "${workspace.business.id}|${perms.joinToString(",") { it.wireKey }}"
        if (boundKey == nextKey) return
        boundKey = nextKey

        streamJob?.cancel()
        streamJob = viewModelScope.launch {
            repository.observeAdminIntelligence(workspace.business.id, perms)
                .catch { e ->
                    if (e is CancellationException) throw e
                    Log.e("AdminIntelligenceVM", "Intelligence stream failed", e)
                    _intelligenceState.value = _intelligenceState.value.copy(isLoading = false)
                }
                .collect { next ->
                    _intelligenceState.value = next
                }
        }
    }

    fun clearMessage() {
        _actionMessage.value = null
    }

    fun seedStarterRecipes(workspace: Phase1Workspace) {
        viewModelScope.launch {
            _isMutating.value = true
            val res = repository.seedStarterRecipes(workspace)
            _isMutating.value = false
            res.onSuccess { count ->
                _actionMessage.value = if (count > 0) {
                    "Seeded $count curated Gujarati/Indian recipes mapped to store produce."
                } else {
                    "All 8 curated starter recipes are already present."
                }
            }.onFailure { err ->
                _actionMessage.value = err.localizedMessage ?: "Failed to seed starter recipes."
            }
        }
    }

    fun saveRecipe(workspace: Phase1Workspace, recipe: RecipeRecord, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            _isMutating.value = true
            val res = repository.saveRecipe(workspace, recipe)
            _isMutating.value = false
            res.onSuccess {
                _actionMessage.value = "Saved recipe '${recipe.recipeNameEn}'."
                onDone()
            }.onFailure { err ->
                _actionMessage.value = err.localizedMessage ?: "Failed to save recipe."
            }
        }
    }

    fun deleteRecipe(workspace: Phase1Workspace, recipe: RecipeRecord) {
        viewModelScope.launch {
            _isMutating.value = true
            val res = repository.deleteRecipe(workspace, recipe)
            _isMutating.value = false
            res.onSuccess {
                _actionMessage.value = "Deleted recipe '${recipe.recipeNameEn}'."
            }.onFailure { err ->
                _actionMessage.value = err.localizedMessage ?: "Failed to delete recipe."
            }
        }
    }

    fun toggleRecipeVerificationAndPublish(
        workspace: Phase1Workspace,
        recipe: RecipeRecord,
        verified: Boolean,
        published: Boolean
    ) {
        val updated = recipe.copy(
            verificationStatus = if (verified) RecipeVerificationStatus.VERIFIED.wireValue else RecipeVerificationStatus.NEEDS_REVIEW.wireValue,
            sourceType = if (verified) RecipeSourceType.OWNER_VERIFIED.wireValue else recipe.sourceType,
            published = published
        )
        saveRecipe(workspace, updated)
    }

    fun saveAiAndStorefrontSettings(workspace: Phase1Workspace, settings: AiAndStorefrontSettings) {
        viewModelScope.launch {
            _isMutating.value = true
            val res = repository.saveAiAndStorefrontSettings(workspace, settings)
            _isMutating.value = false
            res.onSuccess {
                _actionMessage.value = "Saved AI Assistant, Recipe & Storefront display settings."
            }.onFailure { err ->
                _actionMessage.value = err.localizedMessage ?: "Failed to update settings."
            }
        }
    }

    fun resolveSupportHandoff(workspace: Phase1Workspace, handoff: SupportHandoffRecord) {
        staffRespondSupportHandoff(workspace, handoff, "RESOLVED", "Marked resolved by store staff.")
    }

    fun staffRespondSupportHandoff(
        workspace: Phase1Workspace,
        handoff: SupportHandoffRecord,
        newStatus: String,
        replyMessage: String
    ) {
        viewModelScope.launch {
            _isMutating.value = true
            val res = repository.staffRespondSupportHandoff(workspace, handoff, newStatus, replyMessage)
            _isMutating.value = false
            res.onSuccess {
                _actionMessage.value = "Support ticket updated ($newStatus)."
            }.onFailure { err ->
                _actionMessage.value = err.localizedMessage ?: "Could not update support ticket."
            }
        }
    }

    fun importRecipesFromJson(workspace: Phase1Workspace, rawJson: String, onDone: () -> Unit = {}) {
        val parsed = runCatching { parseRecipesJsonArray(rawJson, workspace.business.id) }
            .getOrElse { err ->
                _actionMessage.value = "Invalid recipe JSON: ${err.localizedMessage}"
                return
            }
        if (parsed.isEmpty()) {
            _actionMessage.value = "No valid recipes found in JSON payload."
            return
        }
        viewModelScope.launch {
            _isMutating.value = true
            val res = repository.importRecipesJson(workspace, parsed)
            _isMutating.value = false
            res.onSuccess { count ->
                _actionMessage.value = "Imported $count recipe(s) into recipe library."
                onDone()
            }.onFailure { err ->
                _actionMessage.value = err.localizedMessage ?: "Recipe JSON import failed."
            }
        }
    }

    fun exportRecipesToJson(recipes: List<RecipeRecord>): String {
        val arr = JSONArray()
        recipes.forEach { r ->
            val ingArr = JSONArray()
            r.ingredients.forEach { ing ->
                ingArr.put(
                    JSONObject()
                        .put("id", ing.id)
                        .put("ingredientNameEn", ing.ingredientNameEn)
                        .put("ingredientNameGu", ing.ingredientNameGu)
                        .put("ingredientNameHi", ing.ingredientNameHi)
                        .put("baseQuantity", ing.baseQuantity)
                        .put("unit", ing.unit)
                        .put("matchedProductId", ing.matchedProductId)
                        .put("optional", ing.optional)
                )
            }
            arr.put(
                JSONObject()
                    .put("id", r.id)
                    .put("recipeNameEn", r.recipeNameEn)
                    .put("recipeNameGu", r.recipeNameGu)
                    .put("recipeNameHi", r.recipeNameHi)
                    .put("cuisine", r.cuisine)
                    .put("category", r.category)
                    .put("baseServings", r.baseServings)
                    .put("verificationStatus", r.verificationStatus)
                    .put("published", r.published)
                    .put("ingredients", ingArr)
                    .put("instructionsEn", r.instructionsEn)
            )
        }
        return arr.toString(2)
    }

    fun runPlaygroundPrompt(
        prompt: String,
        language: StorefrontLanguage,
        workspace: Phase1Workspace,
        categories: List<ProductCategory>,
        products: List<CatalogProduct>
    ) {
        val clean = prompt.trim()
        if (clean.isEmpty() || _isPlaygroundRunning.value) return
        val userMsg = AiChatMessageItem(
            id = UUID.randomUUID().toString(),
            role = AiChatRole.USER,
            text = clean,
            languageCode = language.code
        )
        _playgroundMessages.value = _playgroundMessages.value + userMsg

        val storeDir = PublicStoreDirectoryEntry(
            businessId = workspace.business.id,
            businessName = workspace.settings.businessName,
            gujaratiBusinessName = workspace.settings.gujaratiBusinessName,
            mobile = workspace.settings.mobile,
            whatsapp = workspace.settings.whatsapp,
            instagram = workspace.settings.instagram,
            englishAddress = workspace.settings.englishAddress,
            gujaratiAddress = workspace.settings.gujaratiAddress
        )

        viewModelScope.launch {
            _isPlaygroundRunning.value = true
            val reply = aiEngine.processCustomerMessage(
                userMessage = clean,
                preferredLanguage = language,
                storeInfo = storeDir,
                aiSettings = _intelligenceState.value.aiSettings,
                categories = categories,
                products = products,
                recipes = _intelligenceState.value.recipes,
                currentCart = CustomerCartRecord(businessId = workspace.business.id),
                customerOrders = emptyList()
            )
            _playgroundMessages.value = _playgroundMessages.value + reply
            _isPlaygroundRunning.value = false
        }
    }

    fun clearPlayground() {
        _playgroundMessages.value = emptyList()
    }

    private fun parseRecipesJsonArray(rawJson: String, businessId: String): List<RecipeRecord> {
        val trimmed = rawJson.trim()
        val array = if (trimmed.startsWith("[")) JSONArray(trimmed) else JSONArray().put(JSONObject(trimmed))
        val list = mutableListOf<RecipeRecord>()
        for (i in 0 until array.length()) {
            val obj = array.getJSONObject(i)
            val ingArr = obj.optJSONArray("ingredients") ?: JSONArray()
            val ingredients = mutableListOf<RecipeIngredient>()
            for (j in 0 until ingArr.length()) {
                val io = ingArr.getJSONObject(j)
                ingredients += RecipeIngredient(
                    id = io.optString("id", "ing_${j + 1}"),
                    ingredientNameEn = io.optString("ingredientNameEn", ""),
                    ingredientNameGu = io.optString("ingredientNameGu", ""),
                    ingredientNameHi = io.optString("ingredientNameHi", ""),
                    baseQuantity = io.optDouble("baseQuantity", 100.0),
                    unit = io.optString("unit", "g"),
                    matchedProductId = io.optString("matchedProductId", ""),
                    optional = io.optBoolean("optional", false)
                )
            }
            list += RecipeRecord(
                id = obj.optString("id", ""),
                businessId = businessId,
                recipeNameEn = obj.optString("recipeNameEn", ""),
                recipeNameGu = obj.optString("recipeNameGu", ""),
                recipeNameHi = obj.optString("recipeNameHi", ""),
                cuisine = obj.optString("cuisine", "Gujarati"),
                category = obj.optString("category", "Sabzi / Curry"),
                baseServings = obj.optInt("baseServings", 4),
                ingredients = ingredients,
                instructionsEn = obj.optString("instructionsEn", ""),
                verificationStatus = obj.optString("verificationStatus", RecipeVerificationStatus.NEEDS_REVIEW.wireValue),
                published = obj.optBoolean("published", false)
            )
        }
        return list
    }
}
