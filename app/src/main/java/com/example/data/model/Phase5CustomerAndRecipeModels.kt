package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.PropertyName
import com.google.firebase.firestore.ServerTimestamp

enum class StorefrontLanguage(val code: String, val label: String, val nativeLabel: String) {
    GU("gu", "Gujarati", "ગુજરાતી"),
    HI("hi", "Hindi", "हिन्दी"),
    EN("en", "English", "English");

    companion object {
        fun fromCode(raw: String?): StorefrontLanguage =
            entries.firstOrNull { it.code.equals(raw, ignoreCase = true) } ?: GU
    }
}

enum class CustomerModeTab(val labelEn: String, val labelGu: String, val labelHi: String) {
    HOME("Shop", "દુકાન", "दुकान"),
    CATALOG("Catalogue", "વસ્તુઓ", "सभी उत्पाद"),
    AI_ASSISTANT("AI Helper", "AI મદદ", "AI सहायक"),
    RECIPE_PLANNER("Recipes", "વાનગીઓ", "रेसिपी"),
    CART("Cart", "કાર્ટ", "कार्ट"),
    ORDERS("Orders", "ઓર્ડર", "ऑर्डर")
}

enum class AppExperienceMode {
    CUSTOMER_STOREFRONT,
    ADMIN_CONSOLE
}

@Keep
@IgnoreExtraProperties
data class PublicStoreDirectoryEntry(
    @DocumentId val id: String = "bajrang-vegetable",
    val businessId: String = "",
    val storeSlug: String = "bajrang-vegetable",
    val businessName: String = "BAJRANG VEGETABLE",
    val gujaratiBusinessName: String = "બજરંગ વેજીટેબલ",
    val invocationEn: String = "|| Shree Ganeshay Namah ||",
    val invocationGu: String = "।। શ્રી ગણેશાય નમઃ ।।",
    val sacredSymbol: String = "|| 卐 ||",
    val mobile: String = "9408802999",
    val whatsapp: String = "9408805666",
    val instagram: String = "@bajrangvegetable",
    val englishAddress: String = "22-23, Swaminarayan Park, Narayan Chowk, Opp. Karnawati Meghamall, Vastral, Ahmedabad.",
    val gujaratiAddress: String = "૨૨-૨૩, સ્વામિનારાયણ પાર્ક, નારાયણ ચોક, કર્ણાવતી મેગામોલની સામે, વસ્ત્રાલ, અમદાવાદ.",
    val logoUrl: String = "",
    val timezone: String = "Asia/Kolkata",
    val status: String = "ACTIVE",
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StoredCartItem(
    val productId: String = "",
    val saleOptionId: String = "",
    val optionName: String = "",
    val unitCode: String = "",
    val quantity: Double = 1.0,
    val addedVia: String = "STOREFRONT", // STOREFRONT, AI_ASSISTANT, RECIPE_PLANNER
    val sourceRecipeName: String = "",
    val addedAtMs: Long = 0L
) {
    fun toFirestoreMap(): Map<String, Any> = mapOf(
        "productId" to productId,
        "saleOptionId" to saleOptionId,
        "optionName" to optionName.take(60),
        "unitCode" to unitCode.take(30),
        "quantity" to quantity.coerceAtLeast(0.0),
        "addedVia" to addedVia.take(30),
        "sourceRecipeName" to sourceRecipeName.take(120),
        "addedAtMs" to addedAtMs
    )
}

@Keep
@IgnoreExtraProperties
data class CustomerCartRecord(
    @DocumentId val id: String = "",
    val businessId: String = "",
    val customerUserId: String = "",
    val preferredLanguage: String = StorefrontLanguage.GU.code,
    val items: List<StoredCartItem> = emptyList(),
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ShoppingListItemRecord(
    val id: String = "",
    val noteText: String = "",
    val matchedProductId: String = "",
    val preferredSaleOptionId: String = "",
    val preferredQuantity: Double = 1.0,
    val checked: Boolean = false,
    val addedAtMs: Long = 0L
) {
    fun toFirestoreMap(): Map<String, Any> = mapOf(
        "id" to id.take(80),
        "noteText" to noteText.take(120),
        "matchedProductId" to matchedProductId.take(128),
        "preferredSaleOptionId" to preferredSaleOptionId.take(128),
        "preferredQuantity" to preferredQuantity.coerceAtLeast(0.0),
        "checked" to checked,
        "addedAtMs" to addedAtMs
    )
}

@Keep
@IgnoreExtraProperties
data class CustomerPreferencesRecord(
    @DocumentId val id: String = "",
    val businessId: String = "",
    val customerUserId: String = "",
    val preferredLanguage: String = StorefrontLanguage.GU.code,
    val savedCustomerName: String = "",
    val savedCustomerMobile: String = "",
    val savedDefaultAddress: String = "",
    val shoppingListItems: List<ShoppingListItemRecord> = emptyList(),
    @ServerTimestamp val updatedAt: Timestamp? = null
)

enum class ReorderCandidateStatus {
    AVAILABLE,
    PRICE_CHANGED,
    OUT_OF_STOCK,
    UNAVAILABLE
}

data class ReorderCandidateLine(
    val originalItem: OrderItemRecord,
    val liveProduct: CatalogProduct? = null,
    val liveSaleOption: SaleOption? = null,
    val status: ReorderCandidateStatus,
    val oldUnitPricePaise: Long,
    val currentUnitPricePaise: Long,
    val quantity: Double,
    val reason: String = ""
)

data class ReorderPreviewResult(
    val sourceOrder: OrderRecord,
    val lines: List<ReorderCandidateLine>,
    val addableCount: Int,
    val priceChangedCount: Int,
    val unavailableCount: Int
)

enum class RecipeVerificationStatus(val wireValue: String, val label: String) {
    VERIFIED("VERIFIED", "Owner Verified"),
    UNVERIFIED("UNVERIFIED", "AI Suggestion (Unverified)"),
    NEEDS_REVIEW("NEEDS_REVIEW", "Needs Review");

    companion object {
        fun fromWire(raw: String?): RecipeVerificationStatus =
            entries.firstOrNull { it.wireValue == raw } ?: NEEDS_REVIEW
    }
}

enum class RecipeSourceType(val wireValue: String, val label: String) {
    OWNER_VERIFIED("OWNER_VERIFIED", "Store Verified Recipe"),
    AI_GENERATED("AI_GENERATED", "AI Generated (Unverified)");

    companion object {
        fun fromWire(raw: String?): RecipeSourceType =
            entries.firstOrNull { it.wireValue == raw } ?: OWNER_VERIFIED
    }
}

@Keep
@IgnoreExtraProperties
data class RecipeIngredient(
    val id: String = "",
    val ingredientNameEn: String = "",
    val ingredientNameGu: String = "",
    val ingredientNameHi: String = "",
    val baseQuantity: Double = 100.0,
    val unit: String = "g", // g, kg, ml, l, piece, bunch, packet, tsp, tbsp, cup
    val matchedProductId: String = "", // Explicit owner-curated catalogue product id if mapped
    val matchedSaleOptionId: String = "",
    val candidateProductIds: List<String> = emptyList(), // Ambiguous varieties needing customer pick
    val optional: Boolean = false,
    val pantryCheckDefault: Boolean = false,
    val notes: String = ""
) {
    fun toFirestoreMap(): Map<String, Any> = mapOf(
        "id" to id,
        "ingredientNameEn" to ingredientNameEn.take(100),
        "ingredientNameGu" to ingredientNameGu.take(100),
        "ingredientNameHi" to ingredientNameHi.take(100),
        "baseQuantity" to baseQuantity.coerceAtLeast(0.0),
        "unit" to unit.take(30),
        "matchedProductId" to matchedProductId.take(128),
        "matchedSaleOptionId" to matchedSaleOptionId.take(128),
        "candidateProductIds" to candidateProductIds.take(12),
        "optional" to optional,
        "pantryCheckDefault" to pantryCheckDefault,
        "notes" to notes.take(200)
    )
}

@Keep
@IgnoreExtraProperties
data class RecipeRecord(
    @DocumentId val id: String = "",
    val businessId: String = "",
    val slug: String = "",
    val recipeNameEn: String = "",
    val recipeNameGu: String = "",
    val recipeNameHi: String = "",
    val aliases: List<String> = emptyList(),
    val cuisine: String = "Gujarati & Indian",
    val category: String = "Sabzi / Curry",
    val baseServings: Int = 4,
    val minPeople: Int = 1,
    val maxPeople: Int = 50,
    val ingredients: List<RecipeIngredient> = emptyList(),
    val instructionsEn: String = "",
    val instructionsGu: String = "",
    val instructionsHi: String = "",
    val prepMinutes: Int = 20,
    val sourceType: String = RecipeSourceType.OWNER_VERIFIED.wireValue,
    val verificationStatus: String = RecipeVerificationStatus.VERIFIED.wireValue,
    @get:PropertyName("published")
    @PropertyName("published")
    val published: Boolean = true,
    val featured: Boolean = false,
    val scalingRoundingStepGrams: Int = 50,
    val usageCount: Int = 0,
    val createdBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val verificationEnum: RecipeVerificationStatus get() = RecipeVerificationStatus.fromWire(verificationStatus)
    val sourceTypeEnum: RecipeSourceType get() = RecipeSourceType.fromWire(sourceType)

    fun localizedName(lang: StorefrontLanguage): String = when (lang) {
        StorefrontLanguage.GU -> recipeNameGu.ifBlank { recipeNameEn }
        StorefrontLanguage.HI -> recipeNameHi.ifBlank { recipeNameEn }
        StorefrontLanguage.EN -> recipeNameEn.ifBlank { recipeNameGu }
    }
}

enum class IngredientAvailabilityStatus(val wireValue: String, val labelEn: String, val labelGu: String, val labelHi: String) {
    AVAILABLE_IN_STOCK("AVAILABLE_IN_STOCK", "Available in Stock", "સ્ટોકમાં ઉપલબ્ધ", "स्टॉक में उपलब्ध"),
    AVAILABLE_IN_CATALOGUE("AVAILABLE_IN_CATALOGUE", "Available in Catalogue", "કેટલોગમાં ઉપલબ્ધ", "कैटलॉग में उपलब्ध"),
    OUT_OF_STOCK("OUT_OF_STOCK", "Currently Out of Stock", "હાલમાં સ્ટોકમાં નથી", "फिलहाल स्टॉक में नहीं"),
    NOT_SOLD_BY_BUSINESS("NOT_SOLD_BY_BUSINESS", "Not Sold by BAJRANG VEGETABLE", "બજરંગ વેજીટેબલ દ્વારા વેચાતું નથી", "बजरंग वेजिटेबल द्वारा नहीं बेचा जाता"),
    NEEDS_CUSTOMER_CONFIRMATION("NEEDS_CUSTOMER_CONFIRMATION", "Select Exact Variety", "ચોક્કસ જાત પસંદ કરો", "सही किस्म चुनें"),
    OPTIONAL_INGREDIENT("OPTIONAL_INGREDIENT", "Optional Ingredient", "વૈકલ્પિક સામગ્રી", "वैकल्पिक सामग्री");

    fun localizedLabel(lang: StorefrontLanguage): String = when (lang) {
        StorefrontLanguage.GU -> labelGu
        StorefrontLanguage.HI -> labelHi
        StorefrontLanguage.EN -> labelEn
    }
}

data class DishContribution(
    val recipeId: String,
    val recipeName: String,
    val servings: Int,
    val quantity: Double,
    val unit: String
)

data class ComputedRecipeIngredientRow(
    val rowKey: String,
    val displayNameEn: String,
    val displayNameGu: String,
    val displayNameHi: String,
    val requiredQuantity: Double,
    val requiredUnit: String,
    val pantryQuantity: Double = 0.0,
    val netPurchaseQuantity: Double = requiredQuantity,
    val availabilityStatus: IngredientAvailabilityStatus,
    val matchedProduct: CatalogProduct? = null,
    val candidateProducts: List<CatalogProduct> = emptyList(),
    val selectedSaleOption: SaleOption? = null,
    val packCount: Double = 0.0,
    val packLineEstimatePaise: Long = 0L,
    val optional: Boolean = false,
    val selectedForCart: Boolean = true,
    val dishAttributions: List<DishContribution> = emptyList(),
    val warningNote: String = ""
) {
    fun localizedName(lang: StorefrontLanguage): String = when (lang) {
        StorefrontLanguage.GU -> displayNameGu.ifBlank { displayNameEn }
        StorefrontLanguage.HI -> displayNameHi.ifBlank { displayNameEn }
        StorefrontLanguage.EN -> displayNameEn.ifBlank { displayNameGu }
    }
}

data class RecipeDishSelection(
    val recipe: RecipeRecord,
    val servings: Int
)

data class ConsolidatedRecipePlanResult(
    val dishes: List<RecipeDishSelection>,
    val rows: List<ComputedRecipeIngredientRow>,
    val estimatedTotalPaise: Long,
    val purchasableCount: Int,
    val outOfStockCount: Int,
    val notSoldCount: Int,
    val needsConfirmationCount: Int,
    val hasUnverifiedRecipe: Boolean
)

data class PartialCartAddReport(
    val addedItems: List<String> = emptyList(),
    val skippedItems: List<Pair<String, String>> = emptyList()
)

@Keep
@IgnoreExtraProperties
data class RecipePlanSavedRecord(
    @DocumentId val id: String = "",
    val businessId: String = "",
    val customerUserId: String = "",
    val title: String = "",
    val dishNames: List<String> = emptyList(),
    val totalServingsSummary: String = "",
    val estimatedTotalPaise: Long = 0L,
    val language: String = StorefrontLanguage.GU.code,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class WebsiteOffer(
    val id: String = "",
    val titleEn: String = "",
    val titleGu: String = "",
    val titleHi: String = "",
    val subtitleEn: String = "",
    val subtitleGu: String = "",
    val badgeText: String = "OFFER",
    val promoCode: String = "",
    val discountType: String = "PERCENT", // PERCENT, FLAT_PAISE, BANNER_ONLY
    val discountValue: Long = 0L, // Percent (e.g. 10) or Flat Paise (e.g. 2000)
    val minCartPaise: Long = 0L,
    val maxDiscountPaise: Long = 0L,
    val active: Boolean = true
) {
    fun toFirestoreMap(): Map<String, Any> = mapOf(
        "id" to id.take(80),
        "titleEn" to titleEn.trim().take(120),
        "titleGu" to titleGu.trim().take(120),
        "titleHi" to titleHi.trim().take(120),
        "subtitleEn" to subtitleEn.trim().take(200),
        "subtitleGu" to subtitleGu.trim().take(200),
        "badgeText" to badgeText.trim().take(32),
        "promoCode" to promoCode.trim().uppercase().take(24),
        "discountType" to discountType.take(24),
        "discountValue" to discountValue.coerceAtLeast(0L),
        "minCartPaise" to minCartPaise.coerceAtLeast(0L),
        "maxDiscountPaise" to maxDiscountPaise.coerceAtLeast(0L),
        "active" to active
    )
}

@Keep
@IgnoreExtraProperties
data class AiAndStorefrontSettings(
    @DocumentId val id: String = "primary",
    val businessId: String = "",
    val websiteEnabled: Boolean = true,
    val websiteUrl: String = "https://bajrangvegetablestore.vercel.app",
    val maintenanceMessageGu: String = "દુકાન હાલમાં તાજો માલ અપડેટ કરી રહી છે. કૃપા કરીને થોડીવારમાં ફરી મુલાકાત લો.",
    val maintenanceMessageEn: String = "Store is temporarily updating fresh stock. Please check back shortly.",
    val minimumCartValuePaise: Long = 0L,
    val showInventoryOnWebsite: Boolean = true,
    val showExactStockCountOnWebsite: Boolean = false,
    val showLowStockBadgeOnWebsite: Boolean = true,
    val enableCategoryFilter: Boolean = true,
    val enableSearchBar: Boolean = true,
    val enableProductTypeFilter: Boolean = true,
    val enablePriceSort: Boolean = true,
    val offers: List<WebsiteOffer> = emptyList(),
    val aiEnabled: Boolean = true,
    val recipePlannerEnabled: Boolean = true,
    val fallbackBannerEnabled: Boolean = true,
    val supportedLanguages: List<String> = listOf("gu", "hi", "en"),
    val greetingGu: String = "નમસ્તે! બજરંગ વેજીટેબલ (વસ્ત્રાલ) માં આપનું સ્વાગત છે. આજે તાજા શાકભાજી, ફળો કે કોઈ વાનગીની સામગ્રી જોઈએ છે?",
    val greetingHi: String = "नमस्ते! बजरंग वेजिटेबल (वस्त्राल) में आपका स्वागत है। आज आपको ताज़ी सब्ज़ियाँ, फल या किसी रेसिपी की सामग्री चाहिए?",
    val greetingEn: String = "Namaste! Welcome to BAJRANG VEGETABLE (Vastral). How can I help with fresh vegetables, fruits, or recipe planning today?",
    val customStoreInstructions: String = "Always ground answers strictly in live store catalogue data, never invent prices or claim payment is verified before merchant confirmation.",
    val showOutOfStockProductsOnStorefront: Boolean = true,
    val outOfStockLabelGu: String = "હાલમાં સ્ટોકમાં નથી",
    val outOfStockLabelHi: String = "फिलहाल स्टॉक में नहीं",
    val outOfStockLabelEn: String = "Out of Stock",
    val heroBannerHeadlineGu: String = "વસ્ત્રાલની તાજી અને ગુણવત્તાયુક્ત શાકભાજી તથા ફળો",
    val heroBannerHeadlineEn: String = "Fresh Farm Produce Delivered in Vastral",
    val heroBannerSubtextGu: String = "દૈનિક તાજો માલ • પારદર્શક ભાવ • સરળ ઓર્ડર અને UPI QR ચુકવણી",
    val heroBannerSubtextEn: String = "Daily fresh stock • Transparent pricing • Easy pickup & UPI QR payment",
    val customAliases: Map<String, String> = emptyMap(),
    @ServerTimestamp val updatedAt: Timestamp? = null
)

enum class AiChatRole {
    USER,
    ASSISTANT,
    SYSTEM_NOTICE
}

data class AiChatProductMatch(
    val productId: String,
    val saleOptionId: String = ""
)

data class AiPendingMutationConfirmation(
    val confirmationId: String,
    val summaryText: String,
    val itemsToAdd: List<Triple<CatalogProduct, SaleOption, Double>> = emptyList(),
    val targetAction: String = "ADD_TO_CART" // ADD_TO_CART, REMOVE_FROM_CART, CLEAR_CART, OPEN_CHECKOUT
)

data class AiChatMessageItem(
    val id: String,
    val role: AiChatRole,
    val text: String,
    val languageCode: String = StorefrontLanguage.GU.code,
    val timestampMs: Long = System.currentTimeMillis(),
    val productMatches: List<AiChatProductMatch> = emptyList(),
    val recipePlanResult: ConsolidatedRecipePlanResult? = null,
    val pendingConfirmation: AiPendingMutationConfirmation? = null,
    val supportHandoffOffered: Boolean = false,
    val aiFallbackUsed: Boolean = false,
    val executedTools: List<String> = emptyList()
)

@Keep
@IgnoreExtraProperties
data class AiConversationRecord(
    @DocumentId val id: String = "",
    val businessId: String = "",
    val customerUserId: String = "",
    val languageCode: String = StorefrontLanguage.GU.code,
    val lastUserPrompt: String = "",
    val lastAssistantSummary: String = "",
    val executedTools: List<String> = emptyList(),
    val messageCount: Int = 0,
    val handoffRequested: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

enum class OrderSupportCategory(val wireValue: String, val labelEn: String, val labelGu: String, val labelHi: String) {
    GENERAL("GENERAL", "General Help", "સામાન્ય મદદ", "सामान्य सहायता"),
    ORDER_STATUS("ORDER_STATUS", "Order Status", "ઓર્ડર સ્થિતિ", "ऑर्डर स्थिति"),
    PAYMENT_HELP("PAYMENT_HELP", "UPI Payment Help", "UPI ચુકવણી મદદ", "UPI भुगतान सहायता"),
    ITEM_QUALITY("ITEM_QUALITY", "Produce / Weight Question", "માલ / વજન પ્રશ્ન", "उत्पाद / वजन प्रश्न"),
    CHANGE_REQUEST("CHANGE_REQUEST", "Order Change / Cancel", "ઓર્ડર ફેરફાર / રદ", "ऑर्डर बदलाव / रद्द");

    fun localizedLabel(lang: StorefrontLanguage): String = when (lang) {
        StorefrontLanguage.GU -> labelGu
        StorefrontLanguage.HI -> labelHi
        StorefrontLanguage.EN -> labelEn
    }

    companion object {
        fun fromWire(raw: String?): OrderSupportCategory =
            entries.firstOrNull { it.wireValue == raw } ?: GENERAL
    }
}

@Keep
@IgnoreExtraProperties
data class SupportReplyMessage(
    val id: String = "",
    val senderRole: String = "CUSTOMER", // CUSTOMER or STAFF
    val senderName: String = "",
    val message: String = "",
    val createdAtMs: Long = 0L
) {
    fun toFirestoreMap(): Map<String, Any> = mapOf(
        "id" to id.take(80),
        "senderRole" to senderRole.take(20),
        "senderName" to senderName.take(80),
        "message" to message.take(500),
        "createdAtMs" to createdAtMs
    )
}

@Keep
@IgnoreExtraProperties
data class SupportHandoffRecord(
    @DocumentId val id: String = "",
    val businessId: String = "",
    val customerUserId: String = "",
    val customerName: String = "",
    val customerMobile: String = "",
    val languageCode: String = StorefrontLanguage.GU.code,
    val issueSummary: String = "",
    val conversationSnippet: String = "",
    val orderId: String = "",
    val orderNumber: String = "",
    val category: String = OrderSupportCategory.GENERAL.wireValue,
    val replies: List<SupportReplyMessage> = emptyList(),
    val staffResponseNote: String = "",
    val status: String = "OPEN", // OPEN, IN_PROGRESS, RESOLVED
    val resolvedByName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val categoryEnum: OrderSupportCategory get() = OrderSupportCategory.fromWire(category)
}

@Keep
@IgnoreExtraProperties
data class StorefrontAnalyticsEvent(
    @DocumentId val id: String = "",
    val businessId: String = "",
    val userId: String = "",
    val eventType: String = "", // SEARCH_QUERY, PRODUCT_VIEW, CART_ADD_STOREFRONT, CART_ADD_AI, CART_ADD_RECIPE, RECIPE_PLANNED, AI_QUERY, SUPPORT_HANDOFF
    val detail: String = "",
    val languageCode: String = StorefrontLanguage.GU.code,
    @ServerTimestamp val createdAt: Timestamp? = null
)

data class CustomerStorefrontState(
    val isLoading: Boolean = true,
    val storeInfo: PublicStoreDirectoryEntry? = null,
    val categories: List<ProductCategory> = emptyList(),
    val products: List<CatalogProduct> = emptyList(),
    val orderSettings: OrderSettings = OrderSettings(),
    val deliveryZones: List<DeliveryZone> = emptyList(),
    val fulfilmentSlots: List<FulfilmentSlot> = emptyList(),
    val publicPaymentConfig: PublicPaymentConfigSnapshot? = null,
    val aiSettings: AiAndStorefrontSettings = AiAndStorefrontSettings(),
    val recipes: List<RecipeRecord> = emptyList(),
    val cart: CustomerCartRecord = CustomerCartRecord(),
    val preferences: CustomerPreferencesRecord = CustomerPreferencesRecord(),
    val myOrders: List<OrderRecord> = emptyList(),
    val myPaymentIntents: List<PaymentIntent> = emptyList(),
    val myPaymentSubmissions: List<PaymentSubmission> = emptyList(),
    val myRecipePlans: List<RecipePlanSavedRecord> = emptyList(),
    val mySupportHandoffs: List<SupportHandoffRecord> = emptyList(),
    val errorMessage: String? = null
)

@Keep
@IgnoreExtraProperties
data class PublicPaymentConfigSnapshot(
    @DocumentId val id: String = "primary",
    val businessId: String = "",
    val activeQrVersionId: String = "",
    val qrImageDataUri: String = "",
    val merchantDisplayName: String = "",
    val merchantVpa: String = "",
    val paymentInstructions: String = "",
    val paymentSubmissionEnabled: Boolean = true,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class AdminIntelligenceState(
    val isLoading: Boolean = true,
    val aiSettings: AiAndStorefrontSettings = AiAndStorefrontSettings(),
    val recipes: List<RecipeRecord> = emptyList(),
    val conversations: List<AiConversationRecord> = emptyList(),
    val supportHandoffs: List<SupportHandoffRecord> = emptyList(),
    val analyticsEvents: List<StorefrontAnalyticsEvent> = emptyList()
)
