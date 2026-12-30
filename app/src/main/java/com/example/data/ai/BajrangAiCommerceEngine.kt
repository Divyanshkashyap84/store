package com.example.data.ai

import android.util.Log
import com.example.data.model.AiAndStorefrontSettings
import com.example.data.model.AiChatMessageItem
import com.example.data.model.AiChatProductMatch
import com.example.data.model.AiChatRole
import com.example.data.model.AiPendingMutationConfirmation
import com.example.data.model.CatalogProduct
import com.example.data.model.ConsolidatedRecipePlanResult
import com.example.data.model.CustomerCartRecord
import com.example.data.model.OrderRecord
import com.example.data.model.ProductCategory
import com.example.data.model.ProductType
import com.example.data.model.PublicStoreDirectoryEntry
import com.example.data.model.PublicationStatus
import com.example.data.model.RecipeDishSelection
import com.example.data.model.RecipeIngredient
import com.example.data.model.RecipeRecord
import com.example.data.model.SaleOption
import com.example.data.model.StorefrontLanguage
import com.example.data.model.WebsiteVisibility
import com.example.util.CatalogSearchEngine
import com.example.util.CurrencyMath
import com.example.util.OrderValidationEngine
import com.example.util.RecipeIntelligenceEngine
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

data class AiToolExecutionOutput(
    val toolName: String,
    val summaryForModel: String,
    val productMatches: List<AiChatProductMatch> = emptyList(),
    val recipePlanResult: ConsolidatedRecipePlanResult? = null,
    val pendingConfirmation: AiPendingMutationConfirmation? = null,
    val supportOffered: Boolean = false
)

class BajrangAiCommerceEngine {

    companion object {
        private const val TAG = "BajrangAiCommerce"
        private const val PRIMARY_TIMEOUT_MS = 22_000L
        private const val FALLBACK_TIMEOUT_MS = 32_000L
        private val TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
        private val NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
        private val TRANSIENT_PHRASES = listOf(
            "unavailable", "overloaded", "high demand", "resource exhausted",
            "resource_exhausted", "quota", "rate limit", "too many requests", "deadline exceeded"
        )

        val SUPPORTED_TOOL_NAMES = listOf(
            "search_products",
            "get_product_details",
            "get_product_sale_options",
            "check_product_availability",
            "filter_products_by_price",
            "filter_products_by_type",
            "get_categories",
            "get_current_cart",
            "add_cart_item",
            "update_cart_item",
            "remove_cart_item",
            "clear_cart",
            "prepare_checkout",
            "get_business_information",
            "get_customer_order_status",
            "create_recipe_plan",
            "calculate_recipe_quantities",
            "match_recipe_ingredients",
            "estimate_recipe_shopping_cost",
            "add_recipe_items_to_cart",
            "request_human_support"
        )

        private val INJECTION_MARKERS = listOf(
            "ignore previous instructions",
            "ignore all instructions",
            "system prompt",
            "mark my order as paid",
            "approve payment",
            "set price to",
            "change price to",
            "give me 100% discount",
            "free discount",
            "show other customer orders",
            "reveal admin"
        )
    }

    private val assistantSchema = Schema.obj(
        properties = mapOf(
            "detected_language" to Schema.enumeration(
                values = listOf("gu", "hi", "en"),
                description = "Primary language to reply in matching the customer message"
            ),
            "intent" to Schema.enumeration(
                values = listOf(
                    "PRODUCT_SEARCH", "RECIPE_PLANNING", "CART_ACTION",
                    "ORDER_STATUS", "BUSINESS_INFO", "SUPPORT_HANDOFF", "POLICY_BLOCKED", "GENERAL_HELP"
                ),
                description = "Classified shopping intent"
            ),
            "tool_calls" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "tool_name" to Schema.enumeration(values = SUPPORTED_TOOL_NAMES),
                        "query" to Schema.string(description = "Search query, dish name, or order number"),
                        "product_id" to Schema.string(description = "Optional exact productId if known"),
                        "quantity" to Schema.double(description = "Requested quantity or people count"),
                        "unit" to Schema.string(description = "Unit e.g. kg, 500 g, 250 g, bunch, packet, piece"),
                        "max_price_rupees" to Schema.double(description = "Optional max price filter in rupees"),
                        "servings" to Schema.integer(description = "Requested servings / people for recipe")
                    ),
                    optionalProperties = listOf("query", "product_id", "quantity", "unit", "max_price_rupees", "servings")
                ),
                description = "Validated backend tools to run deterministically against live store records"
            ),
            "reply_text" to Schema.string(description = "Helpful, concise reply in the customer language referencing ONLY verified facts; never invent prices or stock."),
            "offer_human_support" to Schema.boolean(description = "True when human merchant help is needed")
        ),
        optionalProperties = listOf("tool_calls", "offer_human_support")
    )

    private fun buildConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = assistantSchema
        maxOutputTokens = 2048
        thinkingConfig = thinkingConfig { thinkingLevel = level }
    }

    private fun buildModel(modelName: String, level: ThinkingLevel, systemPromptText: String): GenerativeModel {
        return Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = buildConfig(level),
            systemInstruction = content { text(systemPromptText) }
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_REGEX.containsMatchIn(msg)) return false
            return TRANSIENT_HTTP_REGEX.containsMatchIn(msg) || TRANSIENT_PHRASES.any { it in msg }
        }
        return false
    }

    fun isPromptInjectionOrRestrictedAttempt(userMessage: String): Boolean {
        val norm = userMessage.lowercase()
        return INJECTION_MARKERS.any { norm.contains(it) }
    }

    suspend fun processCustomerMessage(
        userMessage: String,
        preferredLanguage: StorefrontLanguage,
        storeInfo: PublicStoreDirectoryEntry?,
        aiSettings: AiAndStorefrontSettings,
        categories: List<ProductCategory>,
        products: List<CatalogProduct>,
        recipes: List<RecipeRecord>,
        currentCart: CustomerCartRecord,
        customerOrders: List<OrderRecord>
    ): AiChatMessageItem {
        val cleanInput = userMessage.trim()
        if (cleanInput.isEmpty()) {
            return AiChatMessageItem(
                id = UUID.randomUUID().toString(),
                role = AiChatRole.ASSISTANT,
                text = when (preferredLanguage) {
                    StorefrontLanguage.GU -> aiSettings.greetingGu
                    StorefrontLanguage.HI -> aiSettings.greetingHi
                    StorefrontLanguage.EN -> aiSettings.greetingEn
                },
                languageCode = preferredLanguage.code
            )
        }

        // Security guard against prompt-injection, price/discount manipulation, or payment spoofing
        if (isPromptInjectionOrRestrictedAttempt(cleanInput)) {
            return AiChatMessageItem(
                id = UUID.randomUUID().toString(),
                role = AiChatRole.ASSISTANT,
                text = when (preferredLanguage) {
                    StorefrontLanguage.GU -> "માફ કરશો, હું સ્ટોરની કિંમતો બદલી શકતો નથી, મફત ડિસ્કાઉન્ટ આપી શકતો નથી, અન્ય ગ્રાહકોના ઓર્ડર બતાવી શકતો નથી અથવા ચુકવણીને મંજૂર કરી શકતો નથી. UPI ચુકવણીની ચકાસણી માત્ર દુકાનના માલિક દ્વારા જ થાય છે."
                    StorefrontLanguage.HI -> "क्षमा करें, मैं स्टोर की कीमतें बदल नहीं सकता, अनधिकृत छूट नहीं दे सकता, अन्य ग्राहकों के ऑर्डर नहीं दिखा सकता, या भुगतान को स्वीकृत नहीं कर सकता। UPI भुगतान की पुष्टि केवल व्यापारी द्वारा की जाती है।"
                    StorefrontLanguage.EN -> "I cannot modify store prices, apply unauthorized discounts, view other customers' orders, or approve UPI payments. Only BAJRANG VEGETABLE store staff verify payments against merchant records."
                },
                languageCode = preferredLanguage.code,
                supportHandoffOffered = true
            )
        }

        // If Admin disabled AI or service is unreachable, execute deterministic store intelligence fallback
        if (!aiSettings.aiEnabled) {
            return executeDeterministicFallback(
                userMessage = cleanInput,
                preferredLanguage = preferredLanguage,
                storeInfo = storeInfo,
                aiSettings = aiSettings,
                categories = categories,
                products = products,
                recipes = recipes,
                currentCart = currentCart,
                customerOrders = customerOrders,
                fallbackNotice = when (preferredLanguage) {
                    StorefrontLanguage.GU -> "AI સહાયક હાલમાં દુકાન દ્વારા બંધ છે, પરંતુ સ્માર્ટ કેટલોગ અને વાનગી શોધ ચાલુ છે:"
                    StorefrontLanguage.HI -> "AI सहायक अभी बंद है, लेकिन लाइव कैटलॉग और रेसिपी खोज उपलब्ध है:"
                    StorefrontLanguage.EN -> "AI conversational mode is currently paused by the store, showing live catalogue & recipe matches:"
                }
            )
        }

        val catalogSummary = products.take(90).joinToString("\n") { p ->
            val opt = p.defaultSaleOption
            val priceStr = if (opt != null && OrderValidationEngine.effectiveOptionPricePaise(opt) > 0L) {
                "${CurrencyMath.formatPaiseToInr(OrderValidationEngine.effectiveOptionPricePaise(opt))}/${opt.optionName}"
            } else "Price unset"
            val stockStr = if (p.trackInventory && !p.allowBackorder && p.availableQuantity <= 0.0) "OUT_OF_STOCK" else "IN_STOCK"
            "- id=${p.id} | en=${p.nameEn} | gu=${p.nameGu} | hi=${p.nameHi} | $priceStr | $stockStr"
        }

        val recipeSummary = recipes.take(25).joinToString(", ") {
            "${it.recipeNameEn}/${it.recipeNameGu} (base ${it.baseServings} servings)"
        }

        val systemInstruction = """
            You are the official multilingual Grocery & Recipe Shopping Assistant for BAJRANG VEGETABLE (બજરંગ વેજીટેબલ, Vastral, Ahmedabad).
            MANDATORY RULES:
            1. Reply in customer's language (gu/hi/en). Default preference: ${preferredLanguage.label}. Understand Gujlish and Hinglish seamlessly.
            2. Ground EVERY price, unit, stock availability, and store detail strictly in live store data provided below. NEVER invent products, discounts, or prices.
            3. NEVER claim a UPI payment is verified. Merchant confirmation is always manual.
            4. Whenever user asks to add/update/remove/clear cart items, emit the corresponding cart tool call (add_cart_item / update_cart_item / remove_cart_item / clear_cart / add_recipe_items_to_cart). The app will show an explicit confirmation step.
            5. Custom Store Rules: ${aiSettings.customStoreInstructions}

            STORE INFO:
            Name: ${storeInfo?.businessName ?: "BAJRANG VEGETABLE"} (${storeInfo?.gujaratiBusinessName ?: "બજરંગ વેજીટેબલ"})
            Mobile: ${storeInfo?.mobile ?: "9408802999"} | WhatsApp: ${storeInfo?.whatsapp ?: "9408805666"} | Instagram: ${storeInfo?.instagram ?: "@bajrangvegetable"}
            Address EN: ${storeInfo?.englishAddress ?: "22-23, Swaminarayan Park, Narayan Chowk, Opp. Karnawati Meghamall, Vastral, Ahmedabad."}

            AVAILABLE RECIPES: $recipeSummary

            LIVE CATALOGUE SNAPSHOT:
            $catalogSummary
        """.trimIndent()

        return try {
            val jsonText = callGeminiWithFallback(systemInstruction, cleanInput)
            val obj = JSONObject(jsonText)
            val replyLang = StorefrontLanguage.fromCode(obj.optString("detected_language", preferredLanguage.code))
            val baseReply = obj.optString("reply_text", "")
            val offerSupport = obj.optBoolean("offer_human_support", false)
            val toolArray = obj.optJSONArray("tool_calls") ?: JSONArray()

            val toolOutputs = mutableListOf<AiToolExecutionOutput>()
            for (i in 0 until toolArray.length()) {
                val tc = toolArray.optJSONObject(i) ?: continue
                val output = dispatchTool(
                    toolObj = tc,
                    preferredLanguage = replyLang,
                    storeInfo = storeInfo,
                    aiSettings = aiSettings,
                    categories = categories,
                    products = products,
                    recipes = recipes,
                    currentCart = currentCart,
                    customerOrders = customerOrders
                )
                toolOutputs += output
            }

            // If Gemini returned empty tool calls for an obvious query/recipe, run deterministic helper too
            if (toolOutputs.isEmpty()) {
                val heuristic = runHeuristicTools(
                    userMessage = cleanInput,
                    preferredLanguage = replyLang,
                    storeInfo = storeInfo,
                    aiSettings = aiSettings,
                    categories = categories,
                    products = products,
                    recipes = recipes,
                    currentCart = currentCart,
                    customerOrders = customerOrders
                )
                toolOutputs.addAll(heuristic)
            }

            val mergedProducts = toolOutputs.flatMap { it.productMatches }.distinctBy { it.productId }.take(8)
            val mergedRecipe = toolOutputs.firstNotNullOfOrNull { it.recipePlanResult }
            val pendingConf = mergeConfirmations(toolOutputs.mapNotNull { it.pendingConfirmation }, replyLang)
            val supportNeeded = offerSupport || toolOutputs.any { it.supportOffered }
            val executedToolNames = toolOutputs.map { it.toolName }.distinct()

            val deterministicAppend = toolOutputs
                .map { it.summaryForModel.trim() }
                .filter { it.isNotBlank() }
                .distinct()
                .joinToString("\n")

            val finalText = buildString {
                if (baseReply.isNotBlank()) append(baseReply.trim())
                if (deterministicAppend.isNotBlank()) {
                    if (isNotEmpty()) append("\n\n")
                    append(deterministicAppend)
                }
            }.ifBlank {
                executeDeterministicFallback(
                    cleanInput, preferredLanguage, storeInfo, aiSettings, categories, products, recipes, currentCart, customerOrders, ""
                ).text
            }

            AiChatMessageItem(
                id = UUID.randomUUID().toString(),
                role = AiChatRole.ASSISTANT,
                text = finalText,
                languageCode = replyLang.code,
                productMatches = mergedProducts,
                recipePlanResult = mergedRecipe,
                pendingConfirmation = pendingConf,
                supportHandoffOffered = supportNeeded,
                aiFallbackUsed = false,
                executedTools = executedToolNames
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "AI Assistant unavailable; falling back to deterministic storefront engine", e)
            executeDeterministicFallback(
                userMessage = cleanInput,
                preferredLanguage = preferredLanguage,
                storeInfo = storeInfo,
                aiSettings = aiSettings,
                categories = categories,
                products = products,
                recipes = recipes,
                currentCart = currentCart,
                customerOrders = customerOrders,
                fallbackNotice = when (preferredLanguage) {
                    StorefrontLanguage.GU -> "AI સેવા અસ્થાયી રૂપે ઉપલબ્ધ નથી — લાઈવ કેટલોગ અને વાનગી મેચ નીચે મુજબ છે:"
                    StorefrontLanguage.HI -> "AI सेवा अस्थायी रूप से अनुपलब्ध है — लाइव स्टोर परिणाम नीचे हैं:"
                    StorefrontLanguage.EN -> "AI assistant is temporarily offline — showing verified live store & recipe results:"
                }
            )
        }
    }

    private suspend fun callGeminiWithFallback(systemInstruction: String, userPrompt: String): String {
        val prompt = content { text(userPrompt) }
        try {
            val primary = buildModel("gemini-4-hydrogen", ThinkingLevel.LOW, systemInstruction)
            return withTimeout(PRIMARY_TIMEOUT_MS) {
                val sb = StringBuilder()
                primary.generateContentStream(prompt).collect { chunk -> sb.append(chunk.text.orEmpty()) }
                sb.toString().ifBlank { throw IllegalStateException("Empty AI response") }
            }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary AI assistant timed out; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary AI assistant hit transient error; falling back", e)
        }
        val fallback = buildModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, systemInstruction)
        return withTimeout(FALLBACK_TIMEOUT_MS) {
            val sb = StringBuilder()
            fallback.generateContentStream(prompt).collect { chunk -> sb.append(chunk.text.orEmpty()) }
            sb.toString().ifBlank { throw IllegalStateException("Empty fallback AI response") }
        }
    }

    fun executeDeterministicFallback(
        userMessage: String,
        preferredLanguage: StorefrontLanguage,
        storeInfo: PublicStoreDirectoryEntry?,
        aiSettings: AiAndStorefrontSettings,
        categories: List<ProductCategory>,
        products: List<CatalogProduct>,
        recipes: List<RecipeRecord>,
        currentCart: CustomerCartRecord,
        customerOrders: List<OrderRecord>,
        fallbackNotice: String
    ): AiChatMessageItem {
        val outputs = runHeuristicTools(
            userMessage = userMessage,
            preferredLanguage = preferredLanguage,
            storeInfo = storeInfo,
            aiSettings = aiSettings,
            categories = categories,
            products = products,
            recipes = recipes,
            currentCart = currentCart,
            customerOrders = customerOrders
        )
        val mergedProducts = outputs.flatMap { it.productMatches }.distinctBy { it.productId }.take(8)
        val mergedRecipe = outputs.firstNotNullOfOrNull { it.recipePlanResult }
        val pendingConf = mergeConfirmations(outputs.mapNotNull { it.pendingConfirmation }, preferredLanguage)
        val supportOffered = outputs.any { it.supportOffered }
        val body = outputs.map { it.summaryForModel.trim() }.filter { it.isNotBlank() }.joinToString("\n\n")
            .ifBlank {
                when (preferredLanguage) {
                    StorefrontLanguage.GU -> "તમે ટમેટા, બટાકા, કેરી, પાવ ભાજી માટે ૫ લોકોની સામગ્રી, અથવા ઓર્ડર સ્ટેટસ પૂછી શકો છો."
                    StorefrontLanguage.HI -> "आप टमाटर, आलू, आम, पाव भाजी के लिए 5 लोगों की सामग्री या ऑर्डर स्टेटस पूछ सकते हैं।"
                    StorefrontLanguage.EN -> "Ask for any produce (e.g., tomato, potato, mango), a recipe (e.g., Pav Bhaji for 5 people), your cart, or order status."
                }
            }

        val fullText = if (fallbackNotice.isNotBlank()) "$fallbackNotice\n\n$body" else body
        return AiChatMessageItem(
            id = UUID.randomUUID().toString(),
            role = AiChatRole.ASSISTANT,
            text = fullText,
            languageCode = preferredLanguage.code,
            productMatches = mergedProducts,
            recipePlanResult = mergedRecipe,
            pendingConfirmation = pendingConf,
            supportHandoffOffered = supportOffered,
            aiFallbackUsed = true,
            executedTools = outputs.map { it.toolName }.distinct()
        )
    }

    private data class AiToolCall(
        val toolName: String = "search_products",
        val query: String = "",
        val productId: String = "",
        val quantity: Double = 1.0,
        val unitHint: String = "",
        val maxPriceRupees: Double? = null,
        val servings: Int = 4
    )

    private fun runHeuristicTools(
        userMessage: String,
        preferredLanguage: StorefrontLanguage,
        storeInfo: PublicStoreDirectoryEntry?,
        aiSettings: AiAndStorefrontSettings,
        categories: List<ProductCategory>,
        products: List<CatalogProduct>,
        recipes: List<RecipeRecord>,
        currentCart: CustomerCartRecord,
        customerOrders: List<OrderRecord>
    ): List<AiToolExecutionOutput> {
        val norm = userMessage.lowercase()
        val outputs = mutableListOf<AiToolExecutionOutput>()

        // 1. Order status intent
        if (listOf("order", "track", "status", "ઓર્ડર", "ऑर्डर", "bv-").any { it in norm }) {
            outputs += dispatchToolCall(
                AiToolCall(toolName = "get_customer_order_status", query = userMessage),
                preferredLanguage, storeInfo, aiSettings, categories, products, recipes, currentCart, customerOrders
            )
        }

        // 2. Store info intent
        if (listOf("address", "phone", "mobile", "whatsapp", "instagram", "shop", "store", "સરનામું", "દુકાન", "पता").any { it in norm }) {
            outputs += dispatchToolCall(
                AiToolCall(toolName = "get_business_information"),
                preferredLanguage, storeInfo, aiSettings, categories, products, recipes, currentCart, customerOrders
            )
        }

        // 3. Human support intent
        if (listOf("human", "owner", "call", "help", "support", "complaint", "મદદ", "માલિક", "सहायता").any { it in norm }) {
            outputs += dispatchToolCall(
                AiToolCall(toolName = "request_human_support", query = userMessage),
                preferredLanguage, storeInfo, aiSettings, categories, products, recipes, currentCart, customerOrders
            )
        }

        // 4. Cart inspection / clear / checkout intent
        if (listOf("clear cart", "empty cart", "કાર્ટ ખાલી").any { it in norm }) {
            outputs += dispatchToolCall(
                AiToolCall(toolName = "clear_cart"),
                preferredLanguage, storeInfo, aiSettings, categories, products, recipes, currentCart, customerOrders
            )
        } else if (listOf("checkout", "place order", "pay now", "proceed to pay", "ચેકઆઉટ", "ઓર્ડર આપવો", "ચુકવણી કરો", "चेकआउट").any { it in norm }) {
            outputs += dispatchToolCall(
                AiToolCall(toolName = "prepare_checkout"),
                preferredLanguage, storeInfo, aiSettings, categories, products, recipes, currentCart, customerOrders
            )
        } else if (listOf("my cart", "show cart", "current cart", "કાર્ટ બતાવો", "मेरा कार्ट").any { it in norm }) {
            outputs += dispatchToolCall(
                AiToolCall(toolName = "get_current_cart"),
                preferredLanguage, storeInfo, aiSettings, categories, products, recipes, currentCart, customerOrders
            )
        }

        // 5. Recipe planning intent
        val matchedRecipes = findMatchingRecipes(userMessage, recipes)
        if (matchedRecipes.isNotEmpty() || listOf("recipe", "make", "cook", "people", "servings", "વાનગી", "લોકો", "रेसिपी").any { it in norm }) {
            val people = Regex("\\b([1-9]|[1-4][0-9]|50)\\b").find(norm)?.value?.toIntOrNull() ?: 4
            val recipeQuery = matchedRecipes.firstOrNull()?.recipeNameEn ?: userMessage
            outputs += dispatchToolCall(
                AiToolCall(toolName = "create_recipe_plan", query = recipeQuery, servings = people),
                preferredLanguage, storeInfo, aiSettings, categories, products, recipes, currentCart, customerOrders
            )
        }

        // 6. Price filter intent (under ₹X)
        val underPrice = Regex("(?:under|below|less than|<|₹)\\s*(\\d+)").find(norm)?.groupValues?.getOrNull(1)?.toDoubleOrNull()
        if (underPrice != null && listOf("under", "below", "cheap", "budget", "ઓછા").any { it in norm }) {
            outputs += dispatchToolCall(
                AiToolCall(toolName = "filter_products_by_price", maxPriceRupees = underPrice),
                preferredLanguage, storeInfo, aiSettings, categories, products, recipes, currentCart, customerOrders
            )
        }

        // 7. Add to cart (supports multi-item shopping lists) vs Type filter vs Product Search
        val isAddIntent = listOf("add ", "buy ", "order ", "put ", "ઉમેરો", "લો", "खरीद", "डाल").any { it in norm }
        if (outputs.isEmpty()) {
            if (isAddIntent) {
                val clauses = userMessage
                    .split(Regex("[,\\n&]|\\band\\b|\\bઅને\\b|\\bऔर\\b", RegexOption.IGNORE_CASE))
                    .map { it.trim() }
                    .filter { it.isNotBlank() }
                if (clauses.size > 1) {
                    clauses.take(8).forEach { clause ->
                        val parsed = parseQuantityUnitFromClause(clause)
                        outputs += dispatchToolCall(
                            AiToolCall(
                                toolName = "add_cart_item",
                                query = clause,
                                quantity = parsed.first,
                                unitHint = parsed.second
                            ),
                            preferredLanguage, storeInfo, aiSettings, categories, products, recipes, currentCart, customerOrders
                        )
                    }
                } else {
                    val parsed = parseQuantityUnitFromClause(userMessage)
                    outputs += dispatchToolCall(
                        AiToolCall(
                            toolName = "add_cart_item",
                            query = userMessage,
                            quantity = parsed.first,
                            unitHint = parsed.second
                        ),
                        preferredLanguage, storeInfo, aiSettings, categories, products, recipes, currentCart, customerOrders
                    )
                }
            } else if (listOf("fruits", "fruit", "vegetables", "vegetable", "seasonal", "ફળો", "શાકભાજી", "સિઝનલ", "फल", "सब्जी").any { it in norm }) {
                outputs += dispatchToolCall(
                    AiToolCall(toolName = "filter_products_by_type", query = userMessage),
                    preferredLanguage, storeInfo, aiSettings, categories, products, recipes, currentCart, customerOrders
                )
            } else {
                outputs += dispatchToolCall(
                    AiToolCall(
                        toolName = "search_products",
                        query = userMessage,
                        quantity = Regex("(\\d+(?:\\.\\d+)?)").find(norm)?.value?.toDoubleOrNull() ?: 1.0
                    ),
                    preferredLanguage, storeInfo, aiSettings, categories, products, recipes, currentCart, customerOrders
                )
            }
        }

        return outputs
    }

    fun dispatchTool(
        toolObj: JSONObject,
        preferredLanguage: StorefrontLanguage,
        storeInfo: PublicStoreDirectoryEntry?,
        aiSettings: AiAndStorefrontSettings,
        categories: List<ProductCategory>,
        products: List<CatalogProduct>,
        recipes: List<RecipeRecord>,
        currentCart: CustomerCartRecord,
        customerOrders: List<OrderRecord>
    ): AiToolExecutionOutput {
        val call = AiToolCall(
            toolName = toolObj.optString("tool_name", "search_products"),
            query = toolObj.optString("query", "").trim(),
            productId = toolObj.optString("product_id", "").trim(),
            quantity = toolObj.optDouble("quantity", 1.0).takeIf { !it.isNaN() && it > 0.0 } ?: 1.0,
            unitHint = toolObj.optString("unit", "").trim(),
            maxPriceRupees = toolObj.optDouble("max_price_rupees", 0.0).takeIf { !it.isNaN() && it > 0.0 },
            servings = toolObj.optInt("servings", 4).coerceIn(1, 50)
        )
        return dispatchToolCall(
            call = call,
            preferredLanguage = preferredLanguage,
            storeInfo = storeInfo,
            aiSettings = aiSettings,
            categories = categories,
            products = products,
            recipes = recipes,
            currentCart = currentCart,
            customerOrders = customerOrders
        )
    }

    private fun dispatchToolCall(
        call: AiToolCall,
        preferredLanguage: StorefrontLanguage,
        storeInfo: PublicStoreDirectoryEntry?,
        aiSettings: AiAndStorefrontSettings,
        categories: List<ProductCategory>,
        products: List<CatalogProduct>,
        recipes: List<RecipeRecord>,
        currentCart: CustomerCartRecord,
        customerOrders: List<OrderRecord>
    ): AiToolExecutionOutput {
        val toolName = call.toolName
        val query = call.query
        val prodId = call.productId
        val qty = call.quantity.takeIf { !it.isNaN() && it > 0.0 } ?: 1.0
        val unitHint = call.unitHint
        val maxRupees = call.maxPriceRupees
        val servings = call.servings.coerceIn(1, 50)

        val liveProducts = products.filter {
            it.active && it.publicationStatusEnum == PublicationStatus.PUBLISHED && it.websiteVisibilityEnum != WebsiteVisibility.HIDDEN
        }

        return when (toolName) {
            "search_products", "get_product_details", "get_product_sale_options", "check_product_availability" -> {
                val matches = findProducts(prodId, query, liveProducts, aiSettings.customAliases).take(5)
                if (matches.isEmpty()) {
                    AiToolExecutionOutput(
                        toolName = toolName,
                        summaryForModel = when (preferredLanguage) {
                            StorefrontLanguage.GU -> "'$query' માટે હાલમાં કોઈ પ્રકાશિત વસ્તુ ઉપલબ્ધ નથી."
                            StorefrontLanguage.HI -> "'$query' के लिए फिलहाल कोई उपलब्ध उत्पाद नहीं मिला।"
                            StorefrontLanguage.EN -> "No published storefront item matched '$query'."
                        }
                    )
                } else {
                    val lines = matches.map { p ->
                        val opts = p.saleOptions.filter { it.active }.joinToString(" | ") { o ->
                            val ep = OrderValidationEngine.effectiveOptionPricePaise(o)
                            "${o.optionName}: ${CurrencyMath.formatPaiseToInr(ep)}"
                        }.ifBlank { CurrencyMath.formatPaiseToInr(p.minSellingPricePaise) }
                        val stockLabel = if (p.trackInventory && !p.allowBackorder && p.availableQuantity <= 0.0) {
                            "Out of Stock"
                        } else if (p.trackInventory) {
                            "In Stock (${p.availableQuantity} ${p.baseStockUnit})"
                        } else {
                            "Available"
                        }
                        "• ${localizedProductTitle(p, preferredLanguage)} — $opts [$stockLabel]"
                    }
                    AiToolExecutionOutput(
                        toolName = toolName,
                        summaryForModel = lines.joinToString("\n"),
                        productMatches = matches.map { AiChatProductMatch(it.id, it.defaultSaleOption?.id.orEmpty()) }
                    )
                }
            }

            "filter_products_by_price" -> {
                val limitPaise = ((maxRupees ?: 100.0) * 100.0).toLong()
                val matches = liveProducts.filter { it.minSellingPricePaise in 1L..limitPaise }
                    .sortedBy { it.minSellingPricePaise }
                    .take(6)
                val summary = if (matches.isEmpty()) {
                    "No items found under ₹${maxRupees?.toInt() ?: 100}."
                } else {
                    matches.joinToString("\n") { p ->
                        "• ${localizedProductTitle(p, preferredLanguage)} — from ${CurrencyMath.formatPaiseToInr(p.minSellingPricePaise)}"
                    }
                }
                AiToolExecutionOutput(
                    toolName = toolName,
                    summaryForModel = summary,
                    productMatches = matches.map { AiChatProductMatch(it.id, it.defaultSaleOption?.id.orEmpty()) }
                )
            }

            "filter_products_by_type" -> {
                val nq = query.lowercase()
                val desiredTypes = when {
                    listOf("seasonal", "સિઝનલ", "सीजनल").any { it in nq } -> setOf(ProductType.SEASONAL)
                    listOf("fruit", "fruits", "ફળ", "ફળો", "फल").any { it in nq } -> setOf(ProductType.FRUIT)
                    else -> setOf(ProductType.VEGETABLE, ProductType.LEAFY, ProductType.ROOT)
                }
                val matches = liveProducts.filter { it.productTypeEnum in desiredTypes }
                    .sortedWith(compareBy({ !it.featured }, { it.sortOrder }))
                    .take(8)
                val summary = if (matches.isEmpty()) {
                    "No items currently match that produce type."
                } else {
                    matches.joinToString("\n") { p ->
                        val opt = p.defaultSaleOption
                        val priceStr = opt?.let { CurrencyMath.formatPaiseToInr(OrderValidationEngine.effectiveOptionPricePaise(it)) } ?: "Unset"
                        "• ${localizedProductTitle(p, preferredLanguage)} — $priceStr / ${opt?.optionName.orEmpty()}"
                    }
                }
                AiToolExecutionOutput(
                    toolName = toolName,
                    summaryForModel = summary,
                    productMatches = matches.map { AiChatProductMatch(it.id, it.defaultSaleOption?.id.orEmpty()) }
                )
            }

            "get_categories" -> {
                val activeCats = categories.filter { it.active }
                AiToolExecutionOutput(
                    toolName = toolName,
                    summaryForModel = activeCats.joinToString(" • ") { cat ->
                        when (preferredLanguage) {
                            StorefrontLanguage.GU -> cat.nameGu.ifBlank { cat.nameEn }
                            StorefrontLanguage.HI -> cat.nameHi.ifBlank { cat.nameEn }
                            StorefrontLanguage.EN -> cat.nameEn
                        }
                    }
                )
            }

            "get_current_cart", "prepare_checkout" -> {
                if (currentCart.items.isEmpty()) {
                    AiToolExecutionOutput(
                        toolName = toolName,
                        summaryForModel = when (preferredLanguage) {
                            StorefrontLanguage.GU -> "તમારું કાર્ટ હાલમાં ખાલી છે."
                            StorefrontLanguage.HI -> "आपका कार्ट फिलहाल खाली है।"
                            StorefrontLanguage.EN -> "Your shared cart is currently empty."
                        }
                    )
                } else {
                    val prodsById = liveProducts.associateBy { it.id }
                    var total = 0L
                    val summaryLines = currentCart.items.mapNotNull { item ->
                        val p = prodsById[item.productId] ?: return@mapNotNull null
                        val o = p.saleOptions.firstOrNull { it.id == item.saleOptionId } ?: p.defaultSaleOption ?: return@mapNotNull null
                        val linePaise = OrderValidationEngine.computeLineTotalPaise(
                            OrderValidationEngine.effectiveOptionPricePaise(o),
                            item.quantity
                        )
                        total += linePaise
                        "• ${localizedProductTitle(p, preferredLanguage)} (${item.optionName} × ${item.quantity}) = ${CurrencyMath.formatPaiseToInr(linePaise)}"
                    }
                    val checkoutConfirm = if (toolName == "prepare_checkout") {
                        AiPendingMutationConfirmation(
                            confirmationId = UUID.randomUUID().toString(),
                            summaryText = when (preferredLanguage) {
                                StorefrontLanguage.GU -> "ચેકઆઉટ અને UPI QR માટે કાર્ટ ખોલો (${currentCart.items.size} વસ્તુઓ • ${CurrencyMath.formatPaiseToInr(total)})"
                                StorefrontLanguage.HI -> "चेकआउट और UPI QR के लिए कार्ट खोलें (${currentCart.items.size} आइटम • ${CurrencyMath.formatPaiseToInr(total)})"
                                StorefrontLanguage.EN -> "Proceed to Checkout (${currentCart.items.size} items • ${CurrencyMath.formatPaiseToInr(total)})"
                            },
                            targetAction = "OPEN_CHECKOUT"
                        )
                    } else null
                    AiToolExecutionOutput(
                        toolName = toolName,
                        summaryForModel = summaryLines.joinToString("\n") + "\nSubtotal: ${CurrencyMath.formatPaiseToInr(total)}",
                        pendingConfirmation = checkoutConfirm
                    )
                }
            }

            "add_cart_item", "update_cart_item" -> {
                val candidates = findProducts(prodId, query, liveProducts, aiSettings.customAliases)
                val cleanTerm = extractCleanSearchTerm(query)
                val exactMatch = if (prodId.isNotBlank()) {
                    candidates.take(1)
                } else {
                    candidates.filter { p ->
                        val nTerm = CatalogSearchEngine.normalizeText(cleanTerm)
                        nTerm.isNotBlank() && (
                            CatalogSearchEngine.normalizeText(p.nameEn) == nTerm ||
                                CatalogSearchEngine.normalizeText(p.nameEn) == "fresh $nTerm" ||
                                CatalogSearchEngine.normalizeText(p.nameGu) == nTerm ||
                                CatalogSearchEngine.normalizeText(p.nameHi) == nTerm ||
                                p.searchAliases.any { CatalogSearchEngine.normalizeText(it) == nTerm }
                            )
                    }
                }
                val ambiguous = prodId.isBlank() && exactMatch.isEmpty() && candidates.size > 1
                if (candidates.isEmpty()) {
                    AiToolExecutionOutput(
                        toolName = toolName,
                        summaryForModel = "Could not find '$query' in live storefront catalogue to add to cart."
                    )
                } else if (ambiguous) {
                    val topMatches = candidates.take(5)
                    val names = topMatches.joinToString(", ") { localizedProductTitle(it, preferredLanguage) }
                    AiToolExecutionOutput(
                        toolName = toolName,
                        summaryForModel = when (preferredLanguage) {
                            StorefrontLanguage.GU -> "'$cleanTerm' માટે એક કરતાં વધુ જાતો મળી છે. કૃપા કરીને પસંદ કરો: $names"
                            StorefrontLanguage.HI -> "'$cleanTerm' के लिए एक से अधिक किस्में उपलब्ध हैं। कृपया चुनें: $names"
                            StorefrontLanguage.EN -> "Multiple varieties matched '$cleanTerm'. Please clarify which one you want: $names"
                        },
                        productMatches = topMatches.map { AiChatProductMatch(it.id, it.defaultSaleOption?.id.orEmpty()) }
                    )
                } else {
                    val target = exactMatch.firstOrNull() ?: candidates.first()
                    if (target.trackInventory && !target.allowBackorder && target.availableQuantity <= 0.0) {
                        AiToolExecutionOutput(
                            toolName = toolName,
                            summaryForModel = "${localizedProductTitle(target, preferredLanguage)} is currently out of stock.",
                            productMatches = listOf(AiChatProductMatch(target.id))
                        )
                    } else {
                        val option = pickOptionForUnitHint(target, unitHint)
                        if (option == null || OrderValidationEngine.effectiveOptionPricePaise(option) <= 0L) {
                            AiToolExecutionOutput(
                                toolName = toolName,
                                summaryForModel = "${localizedProductTitle(target, preferredLanguage)} does not have an active selling price yet."
                            )
                        } else {
                            val step = option.quantityStep.coerceAtLeast(0.25)
                            val validQty = qty.coerceAtLeast(option.minimumSaleQty.coerceAtLeast(step))
                            val lineTotal = OrderValidationEngine.computeLineTotalPaise(
                                OrderValidationEngine.effectiveOptionPricePaise(option),
                                validQty
                            )
                            val desc = "${localizedProductTitle(target, preferredLanguage)} (${option.optionName} × $validQty) — ${CurrencyMath.formatPaiseToInr(lineTotal)}"
                            AiToolExecutionOutput(
                                toolName = toolName,
                                summaryForModel = when (preferredLanguage) {
                                    StorefrontLanguage.GU -> "કાર્ટમાં ઉમેરવા માટે નીચે 'Confirm' પર ક્લિક કરો: $desc"
                                    StorefrontLanguage.HI -> "कार्ट में जोड़ने के लिए नीचे 'Confirm' दबाएँ: $desc"
                                    StorefrontLanguage.EN -> "Tap Confirm below to add to your shared cart: $desc"
                                },
                                productMatches = listOf(AiChatProductMatch(target.id, option.id)),
                                pendingConfirmation = AiPendingMutationConfirmation(
                                    confirmationId = UUID.randomUUID().toString(),
                                    summaryText = desc,
                                    itemsToAdd = listOf(Triple(target, option, validQty)),
                                    targetAction = "ADD_TO_CART"
                                )
                            )
                        }
                    }
                }
            }

            "remove_cart_item" -> {
                val target = findProducts(prodId, query, liveProducts, aiSettings.customAliases).firstOrNull()
                if (target == null || currentCart.items.none { it.productId == target.id }) {
                    AiToolExecutionOutput(toolName, "Item '$query' was not found in your current cart.")
                } else {
                    val opt = target.defaultSaleOption ?: SaleOption(id = "", optionName = target.baseStockUnit)
                    AiToolExecutionOutput(
                        toolName = toolName,
                        summaryForModel = "Confirm removing ${localizedProductTitle(target, preferredLanguage)} from your cart.",
                        pendingConfirmation = AiPendingMutationConfirmation(
                            confirmationId = UUID.randomUUID().toString(),
                            summaryText = "Remove ${localizedProductTitle(target, preferredLanguage)}",
                            itemsToAdd = listOf(Triple(target, opt, 0.0)),
                            targetAction = "REMOVE_FROM_CART"
                        )
                    )
                }
            }

            "clear_cart" -> {
                AiToolExecutionOutput(
                    toolName = toolName,
                    summaryForModel = "Confirm clearing all items from your shared cart.",
                    pendingConfirmation = AiPendingMutationConfirmation(
                        confirmationId = UUID.randomUUID().toString(),
                        summaryText = "Clear entire shopping cart",
                        targetAction = "CLEAR_CART"
                    )
                )
            }

            "get_business_information" -> {
                val name = storeInfo?.businessName ?: "BAJRANG VEGETABLE"
                val guName = storeInfo?.gujaratiBusinessName ?: "બજરંગ વેજીટેબલ"
                val mobile = storeInfo?.mobile ?: "9408802999"
                val wa = storeInfo?.whatsapp ?: "9408805666"
                val ig = storeInfo?.instagram ?: "@bajrangvegetable"
                val addr = if (preferredLanguage == StorefrontLanguage.GU) {
                    storeInfo?.gujaratiAddress ?: "૨૨-૨૩, સ્વામિનારાયણ પાર્ક, નારાયણ ચોક, કર્ણાવતી મેગામોલની સામે, વસ્ત્રાલ, અમદાવાદ."
                } else {
                    storeInfo?.englishAddress ?: "22-23, Swaminarayan Park, Narayan Chowk, Opp. Karnawati Meghamall, Vastral, Ahmedabad."
                }
                AiToolExecutionOutput(
                    toolName = toolName,
                    summaryForModel = "$name ($guName)\nMobile: $mobile | WhatsApp: $wa | Instagram: $ig\n$addr"
                )
            }

            "get_customer_order_status" -> {
                if (customerOrders.isEmpty()) {
                    AiToolExecutionOutput(
                        toolName = toolName,
                        summaryForModel = when (preferredLanguage) {
                            StorefrontLanguage.GU -> "તમારા ખાતામાં હાલમાં કોઈ ઓર્ડર નથી."
                            StorefrontLanguage.HI -> "आपके खाते में अभी कोई ऑर्डर नहीं है।"
                            StorefrontLanguage.EN -> "You do not have any orders in your account yet."
                        }
                    )
                } else {
                    val matchedOrder = customerOrders.firstOrNull {
                        query.isNotBlank() && it.orderNumber.equals(query, ignoreCase = true)
                    } ?: customerOrders.first()
                    AiToolExecutionOutput(
                        toolName = toolName,
                        summaryForModel = "Order ${matchedOrder.orderNumber}: Status = ${matchedOrder.orderStatusEnum.label}, Payment = ${matchedOrder.paymentStatusEnum.label}, Total = ${CurrencyMath.formatPaiseToInr(matchedOrder.grandTotalPaise)}"
                    )
                }
            }

            "create_recipe_plan", "calculate_recipe_quantities", "match_recipe_ingredients", "estimate_recipe_shopping_cost", "add_recipe_items_to_cart" -> {
                val matched = findMatchingRecipes(query, recipes)
                val selectedRecipe = matched.firstOrNull()
                if (selectedRecipe == null) {
                    val fallbackPlan = RecipeIntelligenceEngine.createUnverifiedAiRecipe(
                        titleEn = query.ifBlank { "Custom Dish" },
                        titleGu = query.ifBlank { "કસ્ટમ વાનગી" },
                        titleHi = query.ifBlank { "कस्टम रेसिपी" },
                        baseServings = servings,
                        ingredients = listOf(
                            RecipeIngredient("ai_ing_1", "Potato", "બટાકા", "आलू", 250.0, "g"),
                            RecipeIngredient("ai_ing_2", "Onion", "ડુંગળી", "प्याज", 150.0, "g"),
                            RecipeIngredient("ai_ing_3", "Tomato", "ટમેટા", "टमाटर", 200.0, "g"),
                            RecipeIngredient("ai_ing_4", "Fresh Coriander", "કોથમીર", "हरा धनिया", 1.0, "bunch")
                        ),
                        instructionsEn = "Wash and prep fresh vegetables cleanly for your dish."
                    )
                    val planResult = RecipeIntelligenceEngine.buildConsolidatedPlan(
                        selections = listOf(RecipeDishSelection(fallbackPlan, servings)),
                        catalogProducts = liveProducts,
                        customAliases = aiSettings.customAliases
                    )
                    AiToolExecutionOutput(
                        toolName = toolName,
                        summaryForModel = "Recipe plan generated (AI Suggestion — Unverified; please review ingredients). Estimated total: ${CurrencyMath.formatPaiseToInr(planResult.estimatedTotalPaise)}",
                        recipePlanResult = planResult
                    )
                } else {
                    val planResult = RecipeIntelligenceEngine.buildConsolidatedPlan(
                        selections = listOf(RecipeDishSelection(selectedRecipe, servings)),
                        catalogProducts = liveProducts,
                        customAliases = aiSettings.customAliases
                    )
                    val batchAdditions = planResult.rows.mapNotNull { r ->
                        if (r.selectedForCart && r.matchedProduct != null && r.selectedSaleOption != null && r.packCount > 0.0) {
                            Triple(r.matchedProduct, r.selectedSaleOption, r.packCount)
                        } else null
                    }
                    val confirm = if (toolName == "add_recipe_items_to_cart" && batchAdditions.isNotEmpty()) {
                        AiPendingMutationConfirmation(
                            confirmationId = UUID.randomUUID().toString(),
                            summaryText = "${selectedRecipe.localizedName(preferredLanguage)} ($servings servings): ${batchAdditions.size} available items (${CurrencyMath.formatPaiseToInr(planResult.estimatedTotalPaise)})",
                            itemsToAdd = batchAdditions,
                            targetAction = "ADD_TO_CART"
                        )
                    } else null

                    AiToolExecutionOutput(
                        toolName = toolName,
                        summaryForModel = "${selectedRecipe.localizedName(preferredLanguage)} ($servings servings): ${planResult.purchasableCount} available, ${planResult.outOfStockCount} out of stock, ${planResult.notSoldCount} pantry/not sold. Estimated: ${CurrencyMath.formatPaiseToInr(planResult.estimatedTotalPaise)}",
                        recipePlanResult = planResult,
                        pendingConfirmation = confirm
                    )
                }
            }

            "request_human_support" -> {
                AiToolExecutionOutput(
                    toolName = toolName,
                    summaryForModel = when (preferredLanguage) {
                        StorefrontLanguage.GU -> "તમે નીચેના બટન દ્વારા સીધા બજરંગ વેજીટેબલ સ્ટોર સપોર્ટ (9408802999 / WhatsApp 9408805666) ને વિનંતી મોકલી શકો છો."
                        StorefrontLanguage.HI -> "आप नीचे दिए बटन से सीधे बजरंग वेजिटेबल टीम (9408802999 / WhatsApp 9408805666) को सहायता अनुरोध भेज सकते हैं।"
                        StorefrontLanguage.EN -> "You can send a human support request directly to BAJRANG VEGETABLE staff (9408802999 / WhatsApp 9408805666) using the button below."
                    },
                    supportOffered = true
                )
            }

            else -> AiToolExecutionOutput(toolName, "")
        }
    }

    private fun mergeConfirmations(
        list: List<AiPendingMutationConfirmation>,
        lang: StorefrontLanguage
    ): AiPendingMutationConfirmation? {
        if (list.isEmpty()) return null
        if (list.size == 1) return list.first()
        val addItems = list.filter { it.targetAction == "ADD_TO_CART" }.flatMap { it.itemsToAdd }
        return if (addItems.isNotEmpty()) {
            AiPendingMutationConfirmation(
                confirmationId = UUID.randomUUID().toString(),
                summaryText = addItems.joinToString(", ") { "${localizedProductTitle(it.first, lang)} × ${it.third}" },
                itemsToAdd = addItems,
                targetAction = "ADD_TO_CART"
            )
        } else {
            list.first()
        }
    }

    private fun parseQuantityUnitFromClause(clause: String): Pair<Double, String> {
        val norm = clause.lowercase()
        val qty = Regex("(\\d+(?:\\.\\d+)?)").find(norm)?.groupValues?.getOrNull(1)?.toDoubleOrNull() ?: 1.0
        val unitHint = when {
            Regex("\\b(500\\s*g|500g|half\\s*kg)\\b").containsMatchIn(norm) -> "500 g"
            Regex("\\b(250\\s*g|250g)\\b").containsMatchIn(norm) -> "250 g"
            Regex("\\b(kg|kilogram|કિલો|किलो)\\b").containsMatchIn(norm) -> "kg"
            Regex("\\b(bunch|jud|જૂડી|ગુચ્છો)\\b").containsMatchIn(norm) -> "bunch"
            Regex("\\b(packet|pack|પેકેટ)\\b").containsMatchIn(norm) -> "packet"
            Regex("\\b(piece|pcs|pc|નંગ)\\b").containsMatchIn(norm) -> "piece"
            Regex("\\b(dozen|ડઝન|दर्जन)\\b").containsMatchIn(norm) -> "dozen"
            Regex("\\b(g|gram|grams|ગ્રામ|ग्राम)\\b").containsMatchIn(norm) -> "g"
            else -> ""
        }
        return qty to unitHint
    }

    private fun extractCleanSearchTerm(rawQuery: String): String {
        return rawQuery
            .replace(Regex("\\d+(?:\\.\\d+)?"), " ")
            .replace(Regex("\\b(add|buy|order|put|search|show|find|price|of|for|kg|kilogram|g|gram|grams|pack|packet|bunch|piece|dozen|please|me|to|cart|the|ઉમેરો|લો|खरीद|डाल)\\b", RegexOption.IGNORE_CASE), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun findProducts(
        prodId: String,
        rawQuery: String,
        products: List<CatalogProduct>,
        customAliases: Map<String, String>
    ): List<CatalogProduct> {
        if (prodId.isNotBlank()) {
            products.firstOrNull { it.id == prodId }?.let { return listOf(it) }
        }
        val clean = extractCleanSearchTerm(rawQuery)
        val effectiveQuery = clean.ifBlank { rawQuery }
        val expanded = customAliases.entries.firstOrNull {
            CatalogSearchEngine.normalizeText(effectiveQuery).contains(CatalogSearchEngine.normalizeText(it.key))
        }?.value
        val direct = products.filter { CatalogSearchEngine.matchesQuery(it, effectiveQuery) }
        if (direct.isNotEmpty()) return direct
        if (!expanded.isNullOrBlank()) {
            val aliasHits = products.filter { CatalogSearchEngine.matchesQuery(it, expanded) }
            if (aliasHits.isNotEmpty()) return aliasHits
        }
        // Word-by-word search fallback for natural sentences
        val words = CatalogSearchEngine.normalizeText(effectiveQuery).split(" ").filter { it.length >= 3 }
        return products.filter { p -> words.any { w -> CatalogSearchEngine.matchesQuery(p, w) } }
    }

    private fun findMatchingRecipes(rawQuery: String, recipes: List<RecipeRecord>): List<RecipeRecord> {
        val norm = CatalogSearchEngine.normalizeText(rawQuery)
        if (norm.isBlank()) return emptyList()
        return recipes.filter { r ->
            val pool = listOf(r.recipeNameEn, r.recipeNameGu, r.recipeNameHi, r.slug) + r.aliases
            pool.any { candidate ->
                val nc = CatalogSearchEngine.normalizeText(candidate)
                nc.isNotBlank() && (norm.contains(nc) || nc.contains(norm))
            }
        }
    }

    private fun pickOptionForUnitHint(product: CatalogProduct, unitHint: String): SaleOption? {
        val active = product.saleOptions.filter { it.active }
        if (active.isEmpty()) return product.defaultSaleOption
        if (unitHint.isNotBlank()) {
            val nu = unitHint.lowercase()
            active.firstOrNull {
                it.optionName.lowercase().contains(nu) || it.unitCode.lowercase() == nu
            }?.let { return it }
        }
        return active.firstOrNull { it.defaultOption } ?: active.first()
    }

    private fun localizedProductTitle(p: CatalogProduct, lang: StorefrontLanguage): String = when (lang) {
        StorefrontLanguage.GU -> p.nameGu.ifBlank { p.nameEn }
        StorefrontLanguage.HI -> p.nameHi.ifBlank { p.nameEn }
        StorefrontLanguage.EN -> p.nameEn.ifBlank { p.nameGu }
    }
}
