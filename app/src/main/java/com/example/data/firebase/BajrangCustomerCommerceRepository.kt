package com.example.data.firebase

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import com.example.R
import com.example.data.model.AdminIntelligenceState
import com.example.data.model.AiAndStorefrontSettings
import com.example.data.model.AiConversationRecord
import com.example.data.model.CatalogProduct
import com.example.data.model.CustomerApprovalStatus
import com.example.data.model.CustomerCartRecord
import com.example.data.model.CustomerPreferencesRecord
import com.example.data.model.CustomerRecord
import com.example.data.model.CustomerStorefrontState
import com.example.data.model.DeliveryZone
import com.example.data.model.FulfilmentSlot
import com.example.data.model.FulfilmentType
import com.example.data.model.OrderAdjustmentRecord
import com.example.data.model.OrderEventRecord
import com.example.data.model.OrderItemRecord
import com.example.data.model.OrderNotificationRecord
import com.example.data.model.OrderPaymentStatus
import com.example.data.model.OrderRecord
import com.example.data.model.OrderSettings
import com.example.data.model.OrderStatus
import com.example.data.model.OrderSubstitutionRecord
import com.example.data.model.OrderSupportCategory
import com.example.data.model.PartialCartAddReport
import com.example.data.model.PaymentIntent
import com.example.data.model.PaymentLifecycleState
import com.example.data.model.PaymentSubmission
import com.example.data.model.PermissionKey
import com.example.data.model.Phase1Workspace
import com.example.data.model.PickingItemStatus
import com.example.data.model.ProductCategory
import com.example.data.model.PublicPaymentConfigSnapshot
import com.example.data.model.PublicStoreDirectoryEntry
import com.example.data.model.PublicationStatus
import com.example.data.model.RecipePlanSavedRecord
import com.example.data.model.RecipeRecord
import com.example.data.model.RecipeVerificationStatus
import com.example.data.model.ReferenceHistoryCategory
import com.example.data.model.ReservationStatus
import com.example.data.model.RiskLevel
import com.example.data.model.SaleOption
import com.example.data.model.ShoppingListItemRecord
import com.example.data.model.StorefrontAnalyticsEvent
import com.example.data.model.StorefrontLanguage
import com.example.data.model.StoredCartItem
import com.example.data.model.SupportHandoffRecord
import com.example.data.model.SupportReplyMessage
import com.example.data.model.ValidatedCartSummary
import com.example.data.seed.CuratedRecipeSeed
import com.example.util.AuditSanitizer
import com.example.util.EvidenceCryptoAndHash
import com.example.util.NotificationTemplateEngine
import com.example.util.OrderValidationEngine
import com.example.util.AppSessionManager
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.util.Calendar
import java.util.UUID

class BajrangCustomerCommerceRepository(
    context: Context,
    private val db: FirebaseFirestore = BajrangPhase1Repository.createConfiguredFirestore(context),
    private val activeUserIdProvider: () -> String = {
        AppSessionManager.currentSession().userId.takeIf { it.isNotBlank() }
            ?: AppSessionManager.getOrCreateCustomerUid(context)
    }
) {
    private fun requireUid(): String =
        activeUserIdProvider().takeIf { it.isNotBlank() }
            ?: throw SecurityException("Store session unavailable. Please reopen the storefront.")

    private fun bizRef(businessId: String) = db.collection("businesses").document(businessId)

    private fun requireIntelligencePerm(workspace: Phase1Workspace, key: PermissionKey) {
        if (!workspace.effectivePermissions.contains(key)) {
            throw SecurityException("Missing required permission: ${key.wireKey}")
        }
    }

    fun observeCustomerStorefront(
        businessId: String,
        customerUid: String
    ): Flow<CustomerStorefrontState> = callbackFlow {
        if (businessId.isBlank()) {
            trySend(CustomerStorefrontState(isLoading = false, errorMessage = "Store directory not found."))
            awaitClose { }
            return@callbackFlow
        }

        var state = CustomerStorefrontState(isLoading = true)
        val regs = mutableListOf<ListenerRegistration>()

        fun emit() {
            trySend(state.copy(isLoading = false))
        }

        regs += db.collection("publicStore").document("bajrang-vegetable")
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    handleFirestoreError(err, OperationType.GET, "publicStore/bajrang-vegetable")
                    emit()
                    return@addSnapshotListener
                }
                if (snap != null && snap.exists()) {
                    snap.toObject(PublicStoreDirectoryEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)?.let {
                        state = state.copy(storeInfo = it)
                    }
                }
                emit()
            }

        regs += bizRef(businessId).collection("publicCategories")
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    handleFirestoreError(err, OperationType.LIST, "businesses/$businessId/publicCategories")
                    state = state.copy(errorMessage = err.localizedMessage, isLoading = false)
                    trySend(state)
                    return@addSnapshotListener
                }
                if (snap != null) {
                    val list = snap.documents.mapNotNull {
                        it.toObject(ProductCategory::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    }.sortedBy { it.displayOrder }
                    state = state.copy(categories = list)
                    emit()
                }
            }

        regs += bizRef(businessId).collection("publicCatalog")
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    handleFirestoreError(err, OperationType.LIST, "businesses/$businessId/publicCatalog")
                    state = state.copy(errorMessage = err.localizedMessage, isLoading = false)
                    trySend(state)
                    return@addSnapshotListener
                }
                if (snap != null) {
                    val list = snap.documents.mapNotNull {
                        it.toObject(CatalogProduct::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    }.sortedWith(compareBy({ it.sortOrder }, { it.originalCatalogueNumber }, { it.nameEn }))
                    state = state.copy(products = list)
                    emit()
                }
            }

        regs += bizRef(businessId).collection("recipes")
            .whereEqualTo("published", true)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    handleFirestoreError(err, OperationType.LIST, "businesses/$businessId/recipes")
                    emit()
                    return@addSnapshotListener
                }
                if (snap != null) {
                    val list = snap.documents.mapNotNull {
                        it.toObject(RecipeRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    }.sortedWith(compareByDescending<RecipeRecord> { it.featured }.thenBy { it.recipeNameEn })
                    state = state.copy(recipes = list)
                    emit()
                }
            }

        regs += bizRef(businessId).collection("aiSettings").document("primary")
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    handleFirestoreError(err, OperationType.GET, "businesses/$businessId/aiSettings/primary")
                    emit()
                    return@addSnapshotListener
                }
                if (snap != null && snap.exists()) {
                    snap.toObject(AiAndStorefrontSettings::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)?.let {
                        state = state.copy(aiSettings = it)
                    }
                }
                emit()
            }

        regs += bizRef(businessId).collection("publicPaymentConfig").document("primary")
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    handleFirestoreError(err, OperationType.GET, "businesses/$businessId/publicPaymentConfig/primary")
                    emit()
                    return@addSnapshotListener
                }
                if (snap != null && snap.exists()) {
                    snap.toObject(PublicPaymentConfigSnapshot::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)?.let {
                        state = state.copy(publicPaymentConfig = it)
                    }
                }
                emit()
            }

        if (customerUid.isNotBlank()) {
            regs += bizRef(businessId).collection("orderSettings").document("primary")
                .addSnapshotListener { snap, err ->
                    if (err != null) {
                        handleFirestoreError(err, OperationType.GET, "businesses/$businessId/orderSettings/primary")
                        emit()
                        return@addSnapshotListener
                    }
                    if (snap != null && snap.exists()) {
                        snap.toObject(OrderSettings::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)?.let {
                            state = state.copy(orderSettings = it)
                        }
                    }
                    emit()
                }

            regs += bizRef(businessId).collection("deliveryZones")
                .addSnapshotListener { snap, err ->
                    if (err != null) {
                        handleFirestoreError(err, OperationType.LIST, "businesses/$businessId/deliveryZones")
                        emit()
                        return@addSnapshotListener
                    }
                    if (snap != null) {
                        val list = snap.documents.mapNotNull {
                            it.toObject(DeliveryZone::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        }.filter { it.active }.sortedBy { it.zoneName }
                        state = state.copy(deliveryZones = list)
                        emit()
                    }
                }

            regs += bizRef(businessId).collection("fulfilmentSlots")
                .addSnapshotListener { snap, err ->
                    if (err != null) {
                        handleFirestoreError(err, OperationType.LIST, "businesses/$businessId/fulfilmentSlots")
                        emit()
                        return@addSnapshotListener
                    }
                    if (snap != null) {
                        val list = snap.documents.mapNotNull {
                            it.toObject(FulfilmentSlot::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        }.filter { it.active }.sortedWith(compareBy({ it.dateIso }, { it.windowLabel }))
                        state = state.copy(fulfilmentSlots = list)
                        emit()
                    }
                }

            regs += bizRef(businessId).collection("carts").document(customerUid)
                .addSnapshotListener { snap, err ->
                    if (err != null) {
                        handleFirestoreError(err, OperationType.GET, "businesses/$businessId/carts/$customerUid")
                        emit()
                        return@addSnapshotListener
                    }
                    val cart = if (snap != null && snap.exists()) {
                        snap.toObject(CustomerCartRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            ?: CustomerCartRecord(id = customerUid, businessId = businessId, customerUserId = customerUid)
                    } else {
                        CustomerCartRecord(id = customerUid, businessId = businessId, customerUserId = customerUid)
                    }
                    state = state.copy(cart = cart)
                    emit()
                }

            regs += bizRef(businessId).collection("orders")
                .whereEqualTo("customerUserId", customerUid)
                .addSnapshotListener { snap, err ->
                    if (err != null) {
                        handleFirestoreError(err, OperationType.LIST, "businesses/$businessId/orders")
                        emit()
                        return@addSnapshotListener
                    }
                    if (snap != null) {
                        val list = snap.documents.mapNotNull {
                            it.toObject(OrderRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        }.sortedByDescending { it.createdAt?.seconds ?: 0L }
                        state = state.copy(myOrders = list)
                        emit()
                    }
                }

            regs += bizRef(businessId).collection("paymentIntents")
                .whereEqualTo("customerUserId", customerUid)
                .addSnapshotListener { snap, err ->
                    if (err != null) {
                        handleFirestoreError(err, OperationType.LIST, "businesses/$businessId/paymentIntents")
                        emit()
                        return@addSnapshotListener
                    }
                    if (snap != null) {
                        val list = snap.documents.mapNotNull {
                            it.toObject(PaymentIntent::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        }.sortedByDescending { it.createdAt?.seconds ?: 0L }
                        state = state.copy(myPaymentIntents = list)
                        emit()
                    }
                }

            regs += bizRef(businessId).collection("paymentSubmissions")
                .whereEqualTo("customerUserId", customerUid)
                .addSnapshotListener { snap, err ->
                    if (err != null) {
                        handleFirestoreError(err, OperationType.LIST, "businesses/$businessId/paymentSubmissions")
                        emit()
                        return@addSnapshotListener
                    }
                    if (snap != null) {
                        val list = snap.documents.mapNotNull {
                            it.toObject(PaymentSubmission::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        }.sortedByDescending { it.createdAt?.seconds ?: 0L }
                        state = state.copy(myPaymentSubmissions = list)
                        emit()
                    }
                }

            regs += bizRef(businessId).collection("recipePlans")
                .whereEqualTo("customerUserId", customerUid)
                .addSnapshotListener { snap, err ->
                    if (err != null) {
                        handleFirestoreError(err, OperationType.LIST, "businesses/$businessId/recipePlans")
                        emit()
                        return@addSnapshotListener
                    }
                    if (snap != null) {
                        val list = snap.documents.mapNotNull {
                            it.toObject(RecipePlanSavedRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        }.sortedByDescending { it.createdAt?.seconds ?: 0L }
                        state = state.copy(myRecipePlans = list)
                        emit()
                    }
                }

            regs += bizRef(businessId).collection("customerPreferences").document(customerUid)
                .addSnapshotListener { snap, err ->
                    if (err != null) {
                        handleFirestoreError(err, OperationType.GET, "businesses/$businessId/customerPreferences/$customerUid")
                        emit()
                        return@addSnapshotListener
                    }
                    val prefs = if (snap != null && snap.exists()) {
                        snap.toObject(CustomerPreferencesRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            ?: CustomerPreferencesRecord(id = customerUid, businessId = businessId, customerUserId = customerUid)
                    } else {
                        CustomerPreferencesRecord(id = customerUid, businessId = businessId, customerUserId = customerUid)
                    }
                    state = state.copy(preferences = prefs)
                    emit()
                }

            regs += bizRef(businessId).collection("supportHandoffs")
                .whereEqualTo("customerUserId", customerUid)
                .addSnapshotListener { snap, err ->
                    if (err != null) {
                        handleFirestoreError(err, OperationType.LIST, "businesses/$businessId/supportHandoffs")
                        emit()
                        return@addSnapshotListener
                    }
                    if (snap != null) {
                        val list = snap.documents.mapNotNull {
                            it.toObject(SupportHandoffRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        }.sortedByDescending { it.createdAt?.seconds ?: 0L }
                        state = state.copy(mySupportHandoffs = list)
                        emit()
                    }
                }
        }

        awaitClose { regs.forEach { it.remove() } }
    }

    fun observeCustomerOrderDetails(businessId: String, orderId: String): Flow<SelectedOrderDetailStreams> = callbackFlow {
        if (businessId.isBlank() || orderId.isBlank()) {
            trySend(SelectedOrderDetailStreams())
            awaitClose { }
            return@callbackFlow
        }
        val orderRef = bizRef(businessId).collection("orders").document(orderId)
        var current = SelectedOrderDetailStreams()
        val regs = mutableListOf<ListenerRegistration>()

        regs += orderRef.collection("orderItems").addSnapshotListener { snap, err ->
            if (err != null) {
                handleFirestoreError(err, OperationType.LIST, "${orderRef.path}/orderItems")
                return@addSnapshotListener
            }
            if (snap != null) {
                current = current.copy(
                    items = snap.documents.mapNotNull {
                        it.toObject(OrderItemRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    }
                )
                trySend(current)
            }
        }
        regs += orderRef.collection("orderAdjustments").addSnapshotListener { snap, err ->
            if (err != null) {
                handleFirestoreError(err, OperationType.LIST, "${orderRef.path}/orderAdjustments")
                return@addSnapshotListener
            }
            if (snap != null) {
                current = current.copy(
                    adjustments = snap.documents.mapNotNull {
                        it.toObject(OrderAdjustmentRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    }
                )
                trySend(current)
            }
        }
        regs += orderRef.collection("orderSubstitutions").addSnapshotListener { snap, err ->
            if (err != null) {
                handleFirestoreError(err, OperationType.LIST, "${orderRef.path}/orderSubstitutions")
                return@addSnapshotListener
            }
            if (snap != null) {
                current = current.copy(
                    substitutions = snap.documents.mapNotNull {
                        it.toObject(OrderSubstitutionRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    }
                )
                trySend(current)
            }
        }
        regs += orderRef.collection("orderEvents")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    handleFirestoreError(err, OperationType.LIST, "${orderRef.path}/orderEvents")
                    return@addSnapshotListener
                }
                if (snap != null) {
                    current = current.copy(
                        events = snap.documents.mapNotNull {
                            it.toObject(OrderEventRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        }
                    )
                    trySend(current)
                }
            }
        regs += orderRef.collection("orderNotifications")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    handleFirestoreError(err, OperationType.LIST, "${orderRef.path}/orderNotifications")
                    return@addSnapshotListener
                }
                if (snap != null) {
                    current = current.copy(
                        notifications = snap.documents.mapNotNull {
                            it.toObject(OrderNotificationRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        }
                    )
                    trySend(current)
                }
            }

        awaitClose { regs.forEach { it.remove() } }
    }

    fun observeAdminIntelligence(businessId: String, permissions: Set<PermissionKey>): Flow<AdminIntelligenceState> = callbackFlow {
        val canManageRecipes = permissions.contains(PermissionKey.AI_AND_RECIPES_MANAGE) ||
            permissions.contains(PermissionKey.CATALOG_PRODUCTS_READ)
        val canManageWeb = permissions.contains(PermissionKey.WEBSITE_SETTINGS_MANAGE) ||
            permissions.contains(PermissionKey.AI_AND_RECIPES_MANAGE)
        if (!canManageRecipes && !canManageWeb) {
            trySend(AdminIntelligenceState(isLoading = false))
            awaitClose { }
            return@callbackFlow
        }

        var state = AdminIntelligenceState(isLoading = true)
        val regs = mutableListOf<ListenerRegistration>()

        fun emit() {
            trySend(state.copy(isLoading = false))
        }

        regs += bizRef(businessId).collection("aiSettings").document("primary")
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    handleFirestoreError(err, OperationType.GET, "businesses/$businessId/aiSettings/primary")
                    emit()
                    return@addSnapshotListener
                }
                if (snap != null && snap.exists()) {
                    snap.toObject(AiAndStorefrontSettings::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)?.let {
                        state = state.copy(aiSettings = it)
                    }
                }
                emit()
            }

        regs += bizRef(businessId).collection("recipes")
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    handleFirestoreError(err, OperationType.LIST, "businesses/$businessId/recipes")
                    emit()
                    return@addSnapshotListener
                }
                if (snap != null) {
                    val list = snap.documents.mapNotNull {
                        it.toObject(RecipeRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    }.sortedWith(compareByDescending<RecipeRecord> { it.published }.thenBy { it.recipeNameEn })
                    state = state.copy(recipes = list)
                    emit()
                }
            }

        if (permissions.contains(PermissionKey.AI_AND_RECIPES_MANAGE)) {
            regs += bizRef(businessId).collection("aiConversations")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .limit(100)
                .addSnapshotListener { snap, err ->
                    if (err != null) {
                        handleFirestoreError(err, OperationType.LIST, "businesses/$businessId/aiConversations")
                        emit()
                        return@addSnapshotListener
                    }
                    if (snap != null) {
                        val list = snap.documents.mapNotNull {
                            it.toObject(AiConversationRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        }
                        state = state.copy(conversations = list)
                        emit()
                    }
                }
        }

        if (permissions.contains(PermissionKey.AI_AND_RECIPES_MANAGE) || permissions.contains(PermissionKey.ORDERS_READ)) {
            regs += bizRef(businessId).collection("supportHandoffs")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(100)
                .addSnapshotListener { snap, err ->
                    if (err != null) {
                        handleFirestoreError(err, OperationType.LIST, "businesses/$businessId/supportHandoffs")
                        emit()
                        return@addSnapshotListener
                    }
                    if (snap != null) {
                        val list = snap.documents.mapNotNull {
                            it.toObject(SupportHandoffRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        }
                        state = state.copy(supportHandoffs = list)
                        emit()
                    }
                }
        }

        if (canManageWeb) {
            regs += bizRef(businessId).collection("storefrontAnalytics")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(250)
                .addSnapshotListener { snap, err ->
                    if (err != null) {
                        handleFirestoreError(err, OperationType.LIST, "businesses/$businessId/storefrontAnalytics")
                        emit()
                        return@addSnapshotListener
                    }
                    if (snap != null) {
                        val list = snap.documents.mapNotNull {
                            it.toObject(StorefrontAnalyticsEvent::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        }
                        state = state.copy(analyticsEvents = list)
                        emit()
                    }
                }
        }

        awaitClose { regs.forEach { it.remove() } }
    }

    // =====================================================================
    // SINGLE SHARED CUSTOMER CART (Storefront + AI Assistant + Recipe Planner)
    // =====================================================================

    suspend fun saveSharedCart(
        businessId: String,
        items: List<StoredCartItem>,
        preferredLanguage: StorefrontLanguage
    ): Result<Unit> {
        return try {
            val uid = requireUid()
            bizRef(businessId).collection("carts").document(uid).set(
                mapOf(
                    "businessId" to businessId,
                    "customerUserId" to uid,
                    "preferredLanguage" to preferredLanguage.code,
                    "items" to items.take(100).map { it.toFirestoreMap() },
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun addBatchItemsToSharedCart(
        businessId: String,
        currentCart: CustomerCartRecord,
        additions: List<Triple<CatalogProduct, SaleOption, Double>>,
        addedVia: String,
        sourceRecipeName: String = "",
        preferredLanguage: StorefrontLanguage
    ): Result<PartialCartAddReport> {
        return try {
            val uid = requireUid()
            val addedNames = mutableListOf<String>()
            val skipped = mutableListOf<Pair<String, String>>()
            val mutable = currentCart.items.toMutableList()
            val nowMs = System.currentTimeMillis()

            additions.forEach { (product, option, rawQty) ->
                val step = option.quantityStep.coerceAtLeast(0.25)
                val minQty = option.minimumSaleQty.coerceAtLeast(step)
                val qty = rawQty.coerceAtLeast(minQty)
                val unitPrice = OrderValidationEngine.effectiveOptionPricePaise(option, nowMs)

                when {
                    !product.active || product.publicationStatusEnum != PublicationStatus.PUBLISHED -> {
                        skipped += product.nameEn to "Not published on storefront"
                    }
                    !option.active || unitPrice <= 0L -> {
                        skipped += product.nameEn to "Unit price not configured"
                    }
                    product.trackInventory && !product.allowBackorder && product.availableQuantity <= 0.0 -> {
                        skipped += product.nameEn to "Out of stock"
                    }
                    else -> {
                        val existingIdx = mutable.indexOfFirst {
                            it.productId == product.id && it.saleOptionId == option.id
                        }
                        val desiredTotal = if (existingIdx >= 0) mutable[existingIdx].quantity + qty else qty
                        val cappedTotal = if (option.maximumSaleQty > 0.0) {
                            desiredTotal.coerceAtMost(option.maximumSaleQty)
                        } else {
                            desiredTotal
                        }
                        val stockCapped = if (product.trackInventory && !product.allowBackorder && option.baseUnitConversion > 0.0) {
                            val maxByStock = product.availableQuantity / option.baseUnitConversion
                            cappedTotal.coerceAtMost(maxByStock.coerceAtLeast(0.0))
                        } else {
                            cappedTotal
                        }

                        if (stockCapped <= 0.0) {
                            skipped += product.nameEn to "Insufficient stock"
                        } else {
                            val item = StoredCartItem(
                                productId = product.id,
                                saleOptionId = option.id,
                                optionName = option.optionName,
                                unitCode = option.unitCode,
                                quantity = stockCapped,
                                addedVia = addedVia,
                                sourceRecipeName = sourceRecipeName,
                                addedAtMs = nowMs
                            )
                            if (existingIdx >= 0) mutable[existingIdx] = item else mutable += item
                            addedNames += "${product.nameEn} (${option.optionName} × ${stockCapped})"
                        }
                    }
                }
            }

            if (addedNames.isNotEmpty()) {
                bizRef(businessId).collection("carts").document(uid).set(
                    mapOf(
                        "businessId" to businessId,
                        "customerUserId" to uid,
                        "preferredLanguage" to preferredLanguage.code,
                        "items" to mutable.take(100).map { it.toFirestoreMap() },
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            Result.success(PartialCartAddReport(addedItems = addedNames, skippedItems = skipped))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // =====================================================================
    // CUSTOMER CHECKOUT (Reads/Reserves PublicCatalog ONLY — Strict Isolation)
    // =====================================================================

    suspend fun placeCustomerCheckoutOrder(
        businessId: String,
        cartSummary: ValidatedCartSummary,
        fulfilmentType: FulfilmentType,
        selectedZone: DeliveryZone?,
        selectedSlot: FulfilmentSlot?,
        customerName: String,
        customerMobile: String,
        customerEmail: String,
        deliveryAddress: String,
        deliveryLandmark: String,
        customerNotes: String,
        paymentConfig: PublicPaymentConfigSnapshot?,
        preferredLanguage: StorefrontLanguage,
        idempotencyKey: String = UUID.randomUUID().toString(),
        appliedPromoCode: String = ""
    ): Result<PlacedOrderCheckoutResult> {
        return try {
            val uid = requireUid()
            if (!cartSummary.isValid) {
                return Result.failure(
                    IllegalArgumentException(cartSummary.validationErrors.firstOrNull() ?: "Cart validation failed.")
                )
            }
            val qrConfig = paymentConfig?.takeIf {
                it.paymentSubmissionEnabled && it.activeQrVersionId.isNotBlank() && it.merchantVpa.isNotBlank()
            } ?: return Result.failure(
                IllegalStateException("Store UPI QR payment is not currently active. Contact BAJRANG VEGETABLE (${StorefrontLanguage.EN.name}).")
            )

            // Idempotency guard scoped to this customer
            val existingDup = bizRef(businessId).collection("orders")
                .whereEqualTo("customerUserId", uid)
                .whereEqualTo("idempotencyKey", idempotencyKey)
                .limit(1)
                .get()
                .await()
            if (!existingDup.isEmpty) {
                val dupOrder = existingDup.documents.first().toObject(OrderRecord::class.java)!!
                val dupIntent = bizRef(businessId).collection("paymentIntents")
                    .document(dupOrder.paymentIntentId).get().await()
                    .toObject(PaymentIntent::class.java) ?: PaymentIntent(
                    id = dupOrder.paymentIntentId,
                    businessId = businessId,
                    orderId = dupOrder.id,
                    orderReference = dupOrder.orderNumber,
                    expectedAmountPaise = dupOrder.grandTotalPaise
                )
                return Result.success(PlacedOrderCheckoutResult(dupOrder, dupIntent, "EXISTING_ORDER"))
            }

            val cleanMobile = customerMobile.filter { it.isDigit() }.takeLast(10)
            val customerDocId = "cust_${uid.take(24)}_$cleanMobile"
            val orderId = "ord_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            val intentId = "pi_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            val rawToken = UUID.randomUUID().toString().replace("-", "").take(16)
            val tokenHash = OrderValidationEngine.sha256Hex(rawToken)
            val cal = Calendar.getInstance(OrderValidationEngine.istTimeZone())
            val year = cal.get(Calendar.YEAR)
            val counterId = "year_$year"

            val placed = db.runTransaction { tx ->
                val settingsSnap = tx.get(bizRef(businessId).collection("orderSettings").document("primary"))
                val liveSettings = if (settingsSnap.exists()) {
                    settingsSnap.toObject(OrderSettings::class.java) ?: OrderSettings(businessId = businessId)
                } else {
                    OrderSettings(businessId = businessId)
                }
                val aiSnap = tx.get(bizRef(businessId).collection("aiSettings").document("primary"))
                val liveWebSettings = if (aiSnap.exists()) {
                    aiSnap.toObject(AiAndStorefrontSettings::class.java) ?: AiAndStorefrontSettings(businessId = businessId)
                } else {
                    AiAndStorefrontSettings(businessId = businessId)
                }
                if (!liveWebSettings.websiteEnabled) {
                    throw IllegalStateException(liveWebSettings.maintenanceMessageEn.ifBlank { "Storefront checkout is temporarily paused by owner." })
                }

                val counterRef = bizRef(businessId).collection("orderCounters").document(counterId)
                val counterSnap = tx.get(counterRef)
                val customerRef = bizRef(businessId).collection("customers").document(customerDocId)
                val customerSnap = tx.get(customerRef)
                val slotRef = selectedSlot?.let { bizRef(businessId).collection("fulfilmentSlots").document(it.id) }
                val slotSnap = slotRef?.let { tx.get(it) }

                val pubProductSnaps = cartSummary.lines.associate { line ->
                    line.product.id to tx.get(bizRef(businessId).collection("publicCatalog").document(line.product.id))
                }
                val masterProductSnaps = cartSummary.lines.associate { line ->
                    line.product.id to tx.get(bizRef(businessId).collection("products").document(line.product.id))
                }

                if (slotSnap != null && slotRef != null) {
                    if (!slotSnap.exists()) throw IllegalStateException("Selected time slot is no longer available.")
                    val liveSlot = slotSnap.toObject(FulfilmentSlot::class.java)!!
                    if (!liveSlot.active || liveSlot.reservedOrders >= liveSlot.maxOrders) {
                        throw IllegalStateException("Selected time slot '${liveSlot.windowLabel}' just became full.")
                    }
                }

                val nowMs = System.currentTimeMillis()
                var recomputedSubtotal = 0L
                val reservationItems = mutableListOf<Map<String, Any?>>()
                val orderItems = mutableListOf<OrderItemRecord>()
                val stockUpdates = mutableListOf<Triple<String, Pair<CatalogProduct, CatalogProduct?>, Double>>()

                cartSummary.lines.forEach { line ->
                    val pubSnap = pubProductSnaps[line.product.id]!!
                    if (!pubSnap.exists()) {
                        throw IllegalStateException("${line.product.nameEn} is no longer available on storefront.")
                    }
                    val liveProd = pubSnap.toObject(CatalogProduct::class.java)!!
                    val masterSnap = masterProductSnaps[line.product.id]
                    val masterProd = if (masterSnap != null && masterSnap.exists()) {
                        masterSnap.toObject(CatalogProduct::class.java)
                    } else null
                    val stockSource = masterProd ?: liveProd

                    if (!liveProd.active || liveProd.publicationStatusEnum != PublicationStatus.PUBLISHED) {
                        throw IllegalStateException("${liveProd.nameEn} is currently unavailable.")
                    }
                    val liveOpt = liveProd.saleOptions.firstOrNull { it.id == line.saleOption.id && it.active }
                        ?: throw IllegalStateException("Unit '${line.saleOption.optionName}' for ${liveProd.nameEn} is unavailable.")

                    val unitPrice = OrderValidationEngine.effectiveOptionPricePaise(liveOpt, nowMs)
                    if (unitPrice <= 0L) throw IllegalStateException("${liveProd.nameEn} price unavailable.")
                    val baseRequired = line.quantity * liveOpt.baseUnitConversion
                    if (stockSource.trackInventory && !stockSource.allowBackorder && baseRequired > stockSource.availableQuantity + 1e-6) {
                        throw IllegalStateException("Insufficient stock for ${liveProd.nameEn} (${stockSource.availableQuantity} ${liveProd.baseStockUnit} left).")
                    }

                    val lineTotal = OrderValidationEngine.computeLineTotalPaise(unitPrice, line.quantity)
                    recomputedSubtotal += lineTotal
                    stockUpdates += Triple(line.product.id, liveProd to masterProd, baseRequired)

                    val itemId = "oi_${UUID.randomUUID().toString().replace("-", "").take(12)}"
                    orderItems += OrderItemRecord(
                        id = itemId,
                        businessId = businessId,
                        orderId = orderId,
                        productId = liveProd.id,
                        sku = liveProd.sku,
                        saleOptionId = liveOpt.id,
                        optionName = liveOpt.optionName,
                        unitCode = liveOpt.unitCode,
                        baseUnitConversion = liveOpt.baseUnitConversion,
                        nameEn = liveProd.nameEn,
                        nameGu = liveProd.nameGu,
                        nameHi = liveProd.nameHi,
                        imageDataUri = liveProd.primaryImageDataUri,
                        unitPricePaiseSnapshot = unitPrice,
                        quantityRequested = line.quantity,
                        quantityPicked = 0.0,
                        baseStockReserved = baseRequired,
                        lineTotalPaise = lineTotal,
                        adjustedLineTotalPaise = lineTotal,
                        pickingStatus = PickingItemStatus.NOT_STARTED.wireValue
                    )
                    reservationItems += mapOf(
                        "orderItemId" to itemId,
                        "productId" to liveProd.id,
                        "sku" to liveProd.sku,
                        "productName" to liveProd.nameEn.ifBlank { liveProd.canonicalName },
                        "unitCode" to liveProd.baseStockUnit,
                        "baseStockReserved" to baseRequired
                    )
                }

                if (liveWebSettings.minimumCartValuePaise > 0L && recomputedSubtotal < liveWebSettings.minimumCartValuePaise) {
                    throw IllegalStateException(
                        "Minimum cart value is ₹${liveWebSettings.minimumCartValuePaise / 100}. Add more items to proceed."
                    )
                }

                val normalizedPromo = appliedPromoCode.trim().uppercase()
                val matchedOffer = if (normalizedPromo.isNotEmpty()) {
                    liveWebSettings.offers.firstOrNull { it.active && it.promoCode.equals(normalizedPromo, ignoreCase = true) }
                } else null
                val discountPaise = OrderValidationEngine.computeOfferDiscountPaise(matchedOffer, recomputedSubtotal)

                val deliveryFeePaise = if (fulfilmentType == FulfilmentType.DELIVERY && liveSettings.deliveryEnabled && selectedZone != null) {
                    if (selectedZone.freeDeliveryThresholdPaise > 0L && recomputedSubtotal >= selectedZone.freeDeliveryThresholdPaise) {
                        0L
                    } else {
                        selectedZone.deliveryFeePaise.coerceAtLeast(0L)
                    }
                } else 0L

                val taxPaise = if (liveSettings.gstTaxEnabled && liveSettings.gstPercentBps > 0) {
                    (((recomputedSubtotal - discountPaise).coerceAtLeast(0L) + deliveryFeePaise).toDouble() * liveSettings.gstPercentBps / 10_000.0).toLong()
                } else 0L

                val grandTotal = (recomputedSubtotal - discountPaise + deliveryFeePaise + taxPaise).coerceAtLeast(100L)
                val nextSeq = ((counterSnap.getLong("lastSequence") ?: 0L) + 1L)
                val orderNumber = OrderValidationEngine.formatOrderNumber(year, nextSeq)

                // Transaction writes begin after all reads
                tx.set(
                    counterRef,
                    mapOf(
                        "businessId" to businessId,
                        "year" to year,
                        "lastSequence" to nextSeq,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )

                if (slotSnap != null && slotRef != null) {
                    val liveSlot = slotSnap.toObject(FulfilmentSlot::class.java)!!
                    tx.update(
                        slotRef,
                        mapOf(
                            "reservedOrders" to liveSlot.reservedOrders + 1,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }

                stockUpdates.forEach { (prodId, prodPair, baseRequired) ->
                    val (liveProd, masterProd) = prodPair
                    val baseProd = masterProd ?: liveProd
                    val newReserved = baseProd.reservedQuantity + baseRequired
                    val newAvail = (baseProd.onHandQuantity - newReserved).let {
                        if (baseProd.allowBackorder) it else it.coerceAtLeast(0.0)
                    }
                    if (masterProd != null) {
                        tx.update(
                            bizRef(businessId).collection("products").document(prodId),
                            mapOf(
                                "reservedQuantity" to newReserved,
                                "availableQuantity" to newAvail,
                                "version" to masterProd.version + 1L,
                                "updatedBy" to uid,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                    tx.update(
                        bizRef(businessId).collection("publicCatalog").document(prodId),
                        mapOf(
                            "reservedQuantity" to newReserved,
                            "availableQuantity" to newAvail,
                            "version" to liveProd.version + 1L,
                            "updatedBy" to uid,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }

                val existingCust = if (customerSnap.exists()) customerSnap.toObject(CustomerRecord::class.java) else null
                val mergedAddresses = ((existingCust?.savedAddresses.orEmpty()) + listOfNotNull(deliveryAddress.trim().takeIf { it.isNotBlank() }))
                    .distinct()
                    .take(10)
                tx.set(
                    customerRef,
                    mapOf(
                        "businessId" to businessId,
                        "userId" to uid,
                        "fullName" to customerName.trim().take(100),
                        "mobile" to cleanMobile,
                        "email" to customerEmail.trim().take(150),
                        "savedAddresses" to mergedAddresses,
                        "defaultAddress" to deliveryAddress.trim().ifBlank { existingCust?.defaultAddress.orEmpty() },
                        "totalOrders" to (existingCust?.totalOrders ?: 0) + 1,
                        "verifiedOrdersCount" to (existingCust?.verifiedOrdersCount ?: 0),
                        "lifetimeVerifiedSpendPaise" to (existingCust?.lifetimeVerifiedSpendPaise ?: 0L),
                        "notes" to (existingCust?.notes.orEmpty()),
                        "lastOrderAt" to FieldValue.serverTimestamp(),
                        "createdAt" to (existingCust?.createdAt ?: FieldValue.serverTimestamp()),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )

                val orderRef = bizRef(businessId).collection("orders").document(orderId)
                tx.set(
                    orderRef,
                    mapOf(
                        "businessId" to businessId,
                        "orderNumber" to orderNumber,
                        "idempotencyKey" to idempotencyKey,
                        "customerId" to customerDocId,
                        "customerUserId" to uid,
                        "customerName" to customerName.trim().take(100),
                        "customerMobile" to cleanMobile,
                        "customerEmail" to customerEmail.trim().take(150),
                        "deliveryAddress" to deliveryAddress.trim().take(300),
                        "deliveryLandmark" to deliveryLandmark.trim().take(120),
                        "deliveryZoneId" to (selectedZone?.id.orEmpty()),
                        "deliveryZoneName" to (selectedZone?.zoneName.orEmpty()),
                        "fulfilmentType" to fulfilmentType.wireValue,
                        "slotId" to (selectedSlot?.id.orEmpty()),
                        "slotDateIso" to (selectedSlot?.dateIso.orEmpty()),
                        "slotWindowLabel" to (selectedSlot?.windowLabel.orEmpty()),
                        "orderStatus" to OrderStatus.PENDING_PAYMENT.wireValue,
                        "paymentStatus" to OrderPaymentStatus.AWAITING_EVIDENCE.wireValue,
                        "paymentIntentId" to intentId,
                        "verifiedTransactionRef" to "",
                        "publicTrackingTokenHash" to tokenHash,
                        "trackingLast4Pin" to cleanMobile.takeLast(4),
                        "subtotalPaise" to recomputedSubtotal,
                        "deliveryFeePaise" to deliveryFeePaise,
                        "discountPaise" to discountPaise,
                        "appliedPromoCode" to (matchedOffer?.promoCode.orEmpty()),
                        "taxPaise" to taxPaise,
                        "grandTotalPaise" to grandTotal,
                        "verifiedPaidPaise" to 0L,
                        "balanceDuePaise" to grandTotal,
                        "currency" to "INR",
                        "customerNotes" to customerNotes.trim().take(300),
                        "internalStaffNotes" to "",
                        "assignedStaffId" to "",
                        "assignedStaffName" to "",
                        "deliveryAgentName" to "",
                        "deliveryAgentMobile" to "",
                        "hasPendingCustomerApproval" to false,
                        "inventoryCommitted" to false,
                        "version" to 1L,
                        "createdBy" to uid,
                        "updatedBy" to uid,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )

                orderItems.forEach { item ->
                    tx.set(
                        orderRef.collection("orderItems").document(item.id),
                        mapOf(
                            "businessId" to businessId,
                            "orderId" to orderId,
                            "productId" to item.productId,
                            "sku" to item.sku,
                            "saleOptionId" to item.saleOptionId,
                            "optionName" to item.optionName,
                            "unitCode" to item.unitCode,
                            "baseUnitConversion" to item.baseUnitConversion,
                            "nameEn" to item.nameEn,
                            "nameGu" to item.nameGu,
                            "nameHi" to item.nameHi,
                            "imageDataUri" to item.imageDataUri,
                            "unitPricePaiseSnapshot" to item.unitPricePaiseSnapshot,
                            "quantityRequested" to item.quantityRequested,
                            "quantityPicked" to 0.0,
                            "baseStockReserved" to item.baseStockReserved,
                            "lineTotalPaise" to item.lineTotalPaise,
                            "adjustedLineTotalPaise" to item.adjustedLineTotalPaise,
                            "pickingStatus" to item.pickingStatus,
                            "staffNote" to "",
                            "substitutedWithProductId" to "",
                            "substitutedWithName" to ""
                        )
                    )
                }

                val expiresAtMs = nowMs + (liveSettings.reservationTimeoutMinutes.coerceIn(5, 180) * 60_000L)
                tx.set(
                    bizRef(businessId).collection("orderReservations").document(orderId),
                    mapOf(
                        "businessId" to businessId,
                        "orderId" to orderId,
                        "orderNumber" to orderNumber,
                        "status" to ReservationStatus.PAYMENT_PENDING.wireValue,
                        "expiresAtMs" to expiresAtMs,
                        "items" to reservationItems,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )

                val createdIntent = PaymentIntent(
                    id = intentId,
                    businessId = businessId,
                    orderId = orderId,
                    orderReference = orderNumber,
                    orderStatus = OrderStatus.PENDING_PAYMENT.wireValue,
                    customerUserId = uid,
                    customerName = customerName.trim().take(100),
                    customerMobileMasked = "XXXXXX${cleanMobile.takeLast(4)}",
                    expectedAmountPaise = grandTotal,
                    currency = "INR",
                    merchantQrVersionId = qrConfig.activeQrVersionId,
                    expectedMerchantName = qrConfig.merchantDisplayName,
                    expectedMerchantVpa = qrConfig.merchantVpa,
                    status = PaymentLifecycleState.AWAITING_EVIDENCE.wireValue,
                    retryCount = 0
                )

                tx.set(
                    bizRef(businessId).collection("paymentIntents").document(intentId),
                    mapOf(
                        "businessId" to businessId,
                        "orderId" to orderId,
                        "orderReference" to orderNumber,
                        "orderStatus" to OrderStatus.PENDING_PAYMENT.wireValue,
                        "customerUserId" to uid,
                        "customerName" to customerName.trim().take(100),
                        "customerMobileMasked" to "XXXXXX${cleanMobile.takeLast(4)}",
                        "expectedAmountPaise" to grandTotal,
                        "currency" to "INR",
                        "merchantQrVersionId" to qrConfig.activeQrVersionId,
                        "expectedMerchantName" to qrConfig.merchantDisplayName,
                        "expectedMerchantVpa" to qrConfig.merchantVpa,
                        "status" to PaymentLifecycleState.AWAITING_EVIDENCE.wireValue,
                        "retryCount" to 0,
                        "latestSubmissionId" to "",
                        "orderCreatedAt" to FieldValue.serverTimestamp(),
                        "expiresAt" to Timestamp(java.util.Date(expiresAtMs)),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )

                tx.set(
                    orderRef.collection("orderEvents").document(UUID.randomUUID().toString()),
                    mapOf(
                        "businessId" to businessId,
                        "orderId" to orderId,
                        "orderNumber" to orderNumber,
                        "previousOrderStatus" to "CART",
                        "newOrderStatus" to OrderStatus.PENDING_PAYMENT.wireValue,
                        "previousPaymentStatus" to "NONE",
                        "newPaymentStatus" to OrderPaymentStatus.AWAITING_EVIDENCE.wireValue,
                        "action" to "CUSTOMER_ORDER_CREATED_AND_STOCK_RESERVED",
                        "detail" to "Customer reserved ${orderItems.size} item(s). Awaiting UPI payment screenshot & merchant confirmation.",
                        "actorUserId" to uid,
                        "actorName" to customerName.trim().take(80),
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )

                val createdOrder = OrderRecord(
                    id = orderId,
                    businessId = businessId,
                    orderNumber = orderNumber,
                    idempotencyKey = idempotencyKey,
                    customerId = customerDocId,
                    customerUserId = uid,
                    customerName = customerName.trim(),
                    customerMobile = cleanMobile,
                    customerEmail = customerEmail.trim(),
                    deliveryAddress = deliveryAddress.trim(),
                    deliveryLandmark = deliveryLandmark.trim(),
                    deliveryZoneId = selectedZone?.id.orEmpty(),
                    deliveryZoneName = selectedZone?.zoneName.orEmpty(),
                    fulfilmentType = fulfilmentType.wireValue,
                    slotId = selectedSlot?.id.orEmpty(),
                    slotDateIso = selectedSlot?.dateIso.orEmpty(),
                    slotWindowLabel = selectedSlot?.windowLabel.orEmpty(),
                    orderStatus = OrderStatus.PENDING_PAYMENT.wireValue,
                    paymentStatus = OrderPaymentStatus.AWAITING_EVIDENCE.wireValue,
                    paymentIntentId = intentId,
                    publicTrackingTokenHash = tokenHash,
                    trackingLast4Pin = cleanMobile.takeLast(4),
                    subtotalPaise = recomputedSubtotal,
                    deliveryFeePaise = deliveryFeePaise,
                    discountPaise = discountPaise,
                    taxPaise = taxPaise,
                    grandTotalPaise = grandTotal,
                    balanceDuePaise = grandTotal
                )

                val lang = when (preferredLanguage) {
                    StorefrontLanguage.GU -> com.example.data.model.NotificationLang.GU
                    StorefrontLanguage.HI -> com.example.data.model.NotificationLang.HI
                    StorefrontLanguage.EN -> com.example.data.model.NotificationLang.EN
                }
                val (nTitle, nBody) = NotificationTemplateEngine.buildTitleAndMessage(
                    order = createdOrder,
                    eventStatus = OrderStatus.PENDING_PAYMENT,
                    lang = lang
                )
                val dedupKey = NotificationTemplateEngine.buildDedupKey(orderId, OrderStatus.PENDING_PAYMENT.wireValue, lang)
                tx.set(
                    orderRef.collection("orderNotifications").document(dedupKey),
                    mapOf(
                        "businessId" to businessId,
                        "orderId" to orderId,
                        "orderNumber" to orderNumber,
                        "eventType" to OrderStatus.PENDING_PAYMENT.wireValue,
                        "language" to lang.wireValue,
                        "title" to nTitle,
                        "messageText" to nBody,
                        "recipientMobile" to cleanMobile,
                        "dedupKey" to dedupKey,
                        "deliveryChannelStatus" to "IN_APP_LOGGED",
                        "sentVia" to "IN_APP_LOGGED",
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )

                tx.set(
                    bizRef(businessId).collection("carts").document(uid),
                    mapOf(
                        "businessId" to businessId,
                        "customerUserId" to uid,
                        "preferredLanguage" to preferredLanguage.code,
                        "items" to emptyList<Map<String, Any>>(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )

                PlacedOrderCheckoutResult(createdOrder, createdIntent, rawToken)
            }.await()

            Result.success(placed)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Customer screenshot evidence upload against an existing order & PaymentIntent.
     * STRICT FINANCIAL RULE: Never marks payment VERIFIED or unlocks kitchen prep!
     */
    suspend fun submitCustomerPaymentEvidence(
        businessId: String,
        order: OrderRecord,
        intent: PaymentIntent,
        claimedPayerName: String,
        claimedUtrReference: String,
        claimedAmountPaise: Long,
        originalFilename: String,
        rawBytes: ByteArray
    ): Result<PaymentSubmission> {
        return try {
            val uid = requireUid()
            if (order.customerUserId != uid) {
                return Result.failure(SecurityException("You can only upload payment proof for your own orders."))
            }
            if (rawBytes.isEmpty()) {
                return Result.failure(IllegalArgumentException("Please pick a UPI payment confirmation screenshot."))
            }
            val processed = withContext(Dispatchers.Default) {
                val exif = EvidenceCryptoAndHash.extractExifMetadata(rawBytes)
                val decodedBitmap = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size)
                    ?: return@withContext null
                val width = decodedBitmap.width
                val height = decodedBitmap.height
                val pHash = EvidenceCryptoAndHash.computePerceptualDHash(decodedBitmap)
                val evidenceBytes = if (rawBytes.size <= 240_000) {
                    rawBytes
                } else {
                    var quality = 85
                    var currentBytes: ByteArray
                    do {
                        val out = ByteArrayOutputStream()
                        decodedBitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)
                        currentBytes = out.toByteArray()
                        quality -= 12
                    } while (currentBytes.size > 240_000 && quality >= 35)
                    currentBytes
                }
                val sha256 = EvidenceCryptoAndHash.sha256Hex(evidenceBytes)
                val dataUri = "data:image/jpeg;base64," + Base64.encodeToString(evidenceBytes, Base64.NO_WRAP)
                arrayOf<Any>(exif, width, height, pHash, evidenceBytes, sha256, dataUri)
            } ?: return Result.failure(IllegalArgumentException("Unreadable image file."))

            val exif = processed[0] as com.example.util.ExifMetadataInfo
            val width = processed[1] as Int
            val height = processed[2] as Int
            val pHash = processed[3] as String
            val evidenceBytes = processed[4] as ByteArray
            if (evidenceBytes.size > 260_000) {
                return Result.failure(IllegalArgumentException("Screenshot image exceeds upload size limit."))
            }
            val sha256 = processed[5] as String
            val dataUri = processed[6] as String
            val submissionId = "sub_${UUID.randomUUID().toString().replace("-", "").take(14)}"
            val now = FieldValue.serverTimestamp()

            val subMap = hashMapOf(
                "businessId" to businessId,
                "paymentIntentId" to intent.id,
                "orderReference" to order.orderNumber,
                "customerUserId" to uid,
                "customerNameSnapshot" to order.customerName,
                "claimedPayerName" to claimedPayerName.trim().ifBlank { order.customerName }.take(80),
                "claimedTransactionReference" to claimedUtrReference.trim().ifBlank { "UNPROVIDED" }.take(64),
                "claimedAmountPaise" to claimedAmountPaise.coerceAtLeast(0L),
                "expectedAmountPaise" to intent.expectedAmountPaise,
                "expectedMerchantName" to intent.expectedMerchantName,
                "expectedMerchantVpa" to intent.expectedMerchantVpa,
                "originalFilename" to originalFilename.take(160),
                "fileFormat" to "image/jpeg",
                "fileSizeBytes" to evidenceBytes.size,
                "imageWidth" to width,
                "imageHeight" to height,
                "originalEvidenceDataUri" to dataUri,
                "screenshotSha256" to sha256,
                "screenshotPerceptualHash" to pHash,
                "exifTimestamp" to exif.timestampIso,
                "exifSoftware" to exif.software,
                "exifDevice" to exif.deviceModel,
                "reportedPaymentAt" to now,
                "serverReceivedAt" to now,
                "orderCreatedAt" to (order.createdAt ?: now),
                "submissionStatus" to PaymentLifecycleState.EVIDENCE_SUBMITTED.wireValue,
                "riskLevel" to RiskLevel.MEDIUM.wireValue,
                "freshnessBucket" to if (exif.hasExif) "JUST_CREATED" else "MISSING_TIMESTAMP",
                "duplicateStatus" to ReferenceHistoryCategory.REFERENCE_NOT_EXTRACTED.wireValue,
                "firstApprovedByUserId" to "",
                "firstApprovedAt" to null,
                "createdAt" to now,
                "updatedAt" to now
            )

            val orderRef = bizRef(businessId).collection("orders").document(order.id)
            db.runBatch { b ->
                b.set(bizRef(businessId).collection("paymentSubmissions").document(submissionId), subMap)
                b.update(
                    bizRef(businessId).collection("paymentIntents").document(intent.id),
                    mapOf(
                        "status" to PaymentLifecycleState.EVIDENCE_SUBMITTED.wireValue,
                        "orderStatus" to OrderStatus.PAYMENT_REVIEW.wireValue,
                        "latestSubmissionId" to submissionId,
                        "retryCount" to intent.retryCount + 1,
                        "updatedAt" to now
                    )
                )
                b.update(
                    orderRef,
                    mapOf(
                        "paymentStatus" to OrderPaymentStatus.PAYMENT_REVIEW.wireValue,
                        "orderStatus" to OrderStatus.PAYMENT_REVIEW.wireValue,
                        "version" to order.version + 1L,
                        "updatedBy" to uid,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                b.update(
                    bizRef(businessId).collection("orderReservations").document(order.id),
                    mapOf(
                        "status" to ReservationStatus.PAYMENT_REVIEW.wireValue,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                b.set(
                    orderRef.collection("orderEvents").document(UUID.randomUUID().toString()),
                    mapOf(
                        "businessId" to businessId,
                        "orderId" to order.id,
                        "orderNumber" to order.orderNumber,
                        "previousOrderStatus" to order.orderStatus,
                        "newOrderStatus" to OrderStatus.PAYMENT_REVIEW.wireValue,
                        "previousPaymentStatus" to order.paymentStatus,
                        "newPaymentStatus" to OrderPaymentStatus.PAYMENT_REVIEW.wireValue,
                        "action" to "CUSTOMER_UPI_EVIDENCE_UPLOADED",
                        "detail" to "Customer uploaded screenshot (UTR: ${claimedUtrReference.ifBlank { "Pending OCR" }}). Awaiting merchant verification.",
                        "actorUserId" to uid,
                        "actorName" to order.customerName.take(80),
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                b.set(
                    bizRef(businessId).collection("paymentNotifications").document(UUID.randomUUID().toString()),
                    mapOf(
                        "businessId" to businessId,
                        "submissionId" to submissionId,
                        "notificationType" to "NEW_SUBMISSION",
                        "title" to "Customer Payment Proof: ${order.orderNumber}",
                        "message" to "${order.customerName} submitted ₹${claimedAmountPaise / 100} evidence.",
                        "severity" to "MEDIUM",
                        "read" to false,
                        "createdAt" to now
                    )
                )
            }.await()

            Result.success(
                PaymentSubmission(
                    id = submissionId,
                    businessId = businessId,
                    paymentIntentId = intent.id,
                    orderReference = order.orderNumber,
                    customerUserId = uid,
                    customerNameSnapshot = order.customerName,
                    claimedPayerName = claimedPayerName.trim().ifBlank { order.customerName },
                    claimedTransactionReference = claimedUtrReference.trim().ifBlank { "UNPROVIDED" },
                    claimedAmountPaise = claimedAmountPaise,
                    expectedAmountPaise = intent.expectedAmountPaise,
                    submissionStatus = PaymentLifecycleState.EVIDENCE_SUBMITTED.wireValue
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun respondToCustomerConsent(
        businessId: String,
        order: OrderRecord,
        substitution: OrderSubstitutionRecord?,
        adjustment: OrderAdjustmentRecord?,
        approved: Boolean
    ): Result<Unit> {
        return try {
            val uid = requireUid()
            if (order.customerUserId != uid) {
                return Result.failure(SecurityException("Only the customer who placed this order can approve or reject changes."))
            }
            val now = FieldValue.serverTimestamp()
            val statusStr = if (approved) CustomerApprovalStatus.APPROVED.wireValue else CustomerApprovalStatus.REJECTED.wireValue
            val orderRef = bizRef(businessId).collection("orders").document(order.id)
            db.runBatch { b ->
                if (substitution != null) {
                    b.update(
                        orderRef.collection("orderSubstitutions").document(substitution.id),
                        mapOf("customerApprovalStatus" to statusStr, "respondedAt" to now)
                    )
                }
                if (adjustment != null) {
                    b.update(
                        orderRef.collection("orderAdjustments").document(adjustment.id),
                        mapOf("customerApprovalStatus" to statusStr)
                    )
                }
                b.update(
                    orderRef,
                    mapOf(
                        "hasPendingCustomerApproval" to false,
                        "version" to order.version + 1L,
                        "updatedBy" to uid,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                b.set(
                    orderRef.collection("orderEvents").document(UUID.randomUUID().toString()),
                    mapOf(
                        "businessId" to businessId,
                        "orderId" to order.id,
                        "orderNumber" to order.orderNumber,
                        "previousOrderStatus" to order.orderStatus,
                        "newOrderStatus" to order.orderStatus,
                        "previousPaymentStatus" to order.paymentStatus,
                        "newPaymentStatus" to order.paymentStatus,
                        "action" to "CUSTOMER_${statusStr}_CHANGE",
                        "detail" to "Customer $statusStr item change.",
                        "actorUserId" to uid,
                        "actorName" to order.customerName.take(80),
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // =====================================================================
    // RECIPE PLANS, AI CONVERSATIONS, SUPPORT HANDOFFS & ANALYTICS
    // =====================================================================

    suspend fun saveCustomerRecipePlan(
        businessId: String,
        title: String,
        dishNames: List<String>,
        totalServingsSummary: String,
        estimatedTotalPaise: Long,
        language: StorefrontLanguage
    ): Result<String> {
        return try {
            val uid = requireUid()
            val planId = "rplan_${UUID.randomUUID().toString().replace("-", "").take(14)}"
            bizRef(businessId).collection("recipePlans").document(planId).set(
                mapOf(
                    "businessId" to businessId,
                    "customerUserId" to uid,
                    "title" to title.trim().take(120),
                    "dishNames" to dishNames.take(12),
                    "totalServingsSummary" to totalServingsSummary.take(160),
                    "estimatedTotalPaise" to estimatedTotalPaise.coerceAtLeast(0L),
                    "language" to language.code,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(planId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun logAiConversationTurn(
        businessId: String,
        conversationId: String,
        language: StorefrontLanguage,
        lastUserPrompt: String,
        lastAssistantSummary: String,
        executedTools: List<String>,
        messageCount: Int,
        handoffRequested: Boolean
    ) {
        try {
            val uid = activeUserIdProvider().takeIf { it.isNotBlank() } ?: return
            bizRef(businessId).collection("aiConversations").document(conversationId).set(
                mapOf(
                    "businessId" to businessId,
                    "customerUserId" to uid,
                    "languageCode" to language.code,
                    "lastUserPrompt" to lastUserPrompt.take(400),
                    "lastAssistantSummary" to lastAssistantSummary.take(600),
                    "executedTools" to executedTools.take(20),
                    "messageCount" to messageCount,
                    "handoffRequested" to handoffRequested,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (_: Exception) {
            // Non-blocking conversation telemetry
        }
    }

    suspend fun saveCustomerPreferences(
        businessId: String,
        preferences: CustomerPreferencesRecord
    ): Result<Unit> {
        return try {
            val uid = requireUid()
            bizRef(businessId).collection("customerPreferences").document(uid).set(
                mapOf(
                    "businessId" to businessId,
                    "customerUserId" to uid,
                    "preferredLanguage" to StorefrontLanguage.fromCode(preferences.preferredLanguage).code,
                    "savedCustomerName" to preferences.savedCustomerName.trim().take(100),
                    "savedCustomerMobile" to preferences.savedCustomerMobile.trim().take(20),
                    "savedDefaultAddress" to preferences.savedDefaultAddress.trim().take(300),
                    "shoppingListItems" to preferences.shoppingListItems.take(100).map { it.toFirestoreMap() },
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun fetchOrderItemsOnce(businessId: String, orderId: String): Result<List<OrderItemRecord>> {
        return try {
            requireUid()
            val snap = bizRef(businessId)
                .collection("orders")
                .document(orderId)
                .collection("orderItems")
                .get()
                .await()
            val list = snap.documents.mapNotNull {
                it.toObject(OrderItemRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            Result.success(list)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun createSupportHandoff(
        businessId: String,
        customerName: String,
        customerMobile: String,
        language: StorefrontLanguage,
        issueSummary: String,
        conversationSnippet: String,
        orderId: String = "",
        orderNumber: String = "",
        category: OrderSupportCategory = OrderSupportCategory.GENERAL
    ): Result<String> {
        return try {
            val uid = requireUid()
            val handoffId = "handoff_${UUID.randomUUID().toString().replace("-", "").take(14)}"
            val cleanSummary = issueSummary.trim().take(300)
            val cleanName = customerName.trim().ifBlank { "Customer" }.take(100)
            val initialReplies = listOf(
                SupportReplyMessage(
                    id = "rep_${UUID.randomUUID().toString().take(8)}",
                    senderRole = "CUSTOMER",
                    senderName = cleanName,
                    message = cleanSummary,
                    createdAtMs = System.currentTimeMillis()
                ).toFirestoreMap()
            )
            bizRef(businessId).collection("supportHandoffs").document(handoffId).set(
                mapOf(
                    "businessId" to businessId,
                    "customerUserId" to uid,
                    "customerName" to cleanName,
                    "customerMobile" to customerMobile.trim().take(20),
                    "languageCode" to language.code,
                    "issueSummary" to cleanSummary,
                    "conversationSnippet" to conversationSnippet.trim().take(600),
                    "orderId" to orderId.trim().take(128),
                    "orderNumber" to orderNumber.trim().take(40),
                    "category" to category.wireValue,
                    "replies" to initialReplies,
                    "staffResponseNote" to "",
                    "status" to "OPEN",
                    "resolvedByName" to "",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(handoffId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun appendCustomerSupportReply(
        businessId: String,
        handoff: SupportHandoffRecord,
        senderName: String,
        message: String
    ): Result<Unit> {
        return try {
            val uid = requireUid()
            if (handoff.customerUserId != uid) {
                throw SecurityException("You can only reply to your own support request.")
            }
            val cleanMsg = message.trim().take(500)
            require(cleanMsg.isNotEmpty()) { "Reply message cannot be empty." }
            val nextReplies = (handoff.replies + SupportReplyMessage(
                id = "rep_${UUID.randomUUID().toString().take(8)}",
                senderRole = "CUSTOMER",
                senderName = senderName.trim().ifBlank { handoff.customerName }.take(80),
                message = cleanMsg,
                createdAtMs = System.currentTimeMillis()
            )).takeLast(50).map { it.toFirestoreMap() }

            bizRef(businessId).collection("supportHandoffs").document(handoff.id).update(
                mapOf(
                    "replies" to nextReplies,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun logStorefrontAnalytics(
        businessId: String,
        eventType: String,
        detail: String,
        language: StorefrontLanguage
    ) {
        try {
            val uid = activeUserIdProvider().takeIf { it.isNotBlank() } ?: return
            val id = "ev_${UUID.randomUUID().toString().replace("-", "").take(14)}"
            bizRef(businessId).collection("storefrontAnalytics").document(id).set(
                mapOf(
                    "businessId" to businessId,
                    "userId" to uid,
                    "eventType" to eventType.take(40),
                    "detail" to detail.take(200),
                    "languageCode" to language.code,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (_: Exception) {
            // Non-blocking analytics
        }
    }

    // =====================================================================
    // ADMIN: RECIPES, AI SETTINGS, SUPPORT HANDOFFS & STOREFRONT CONTROLS
    // =====================================================================

    suspend fun seedStarterRecipes(workspace: Phase1Workspace): Result<Int> {
        return try {
            val uid = requireUid()
            requireIntelligencePerm(workspace, PermissionKey.AI_AND_RECIPES_MANAGE)
            val businessId = workspace.business.id
            val existing = bizRef(businessId).collection("recipes").get().await().documents.map { it.id }.toSet()
            val starter = CuratedRecipeSeed.starterRecipes(businessId, uid).filter { !existing.contains(it.id) }
            if (starter.isEmpty()) return Result.success(0)

            val batch = db.batch()
            starter.forEach { recipe ->
                batch.set(bizRef(businessId).collection("recipes").document(recipe.id), recipeToMap(recipe, businessId, uid))
            }
            batch.set(
                bizRef(businessId).collection("auditLogs").document(UUID.randomUUID().toString()),
                auditMap(businessId, uid, workspace, "STARTER_RECIPES_SEEDED", "RECIPE", "batch", mapOf("count" to starter.size.toString()))
            )
            batch.commit().await()
            Result.success(starter.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun saveRecipe(workspace: Phase1Workspace, recipe: RecipeRecord): Result<String> {
        return try {
            val uid = requireUid()
            requireIntelligencePerm(workspace, PermissionKey.AI_AND_RECIPES_MANAGE)
            val businessId = workspace.business.id
            require(recipe.recipeNameEn.trim().isNotEmpty()) { "English recipe name is required." }
            require(recipe.baseServings >= 1) { "Base servings must be at least 1." }
            require(recipe.ingredients.isNotEmpty()) { "At least one ingredient is required." }

            val recipeId = recipe.id.ifBlank { "recipe_${UUID.randomUUID().toString().replace("-", "").take(14)}" }
            val batch = db.batch()
            batch.set(
                bizRef(businessId).collection("recipes").document(recipeId),
                recipeToMap(recipe.copy(id = recipeId), businessId, uid)
            )
            batch.set(
                bizRef(businessId).collection("auditLogs").document(UUID.randomUUID().toString()),
                auditMap(
                    businessId, uid, workspace,
                    action = "RECIPE_SAVED",
                    entityType = "RECIPE",
                    entityId = recipeId,
                    newValues = mapOf(
                        "name" to recipe.recipeNameEn.take(60),
                        "status" to recipe.verificationStatus,
                        "published" to recipe.published.toString()
                    )
                )
            )
            batch.commit().await()
            Result.success(recipeId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteRecipe(workspace: Phase1Workspace, recipe: RecipeRecord): Result<Unit> {
        return try {
            val uid = requireUid()
            requireIntelligencePerm(workspace, PermissionKey.AI_AND_RECIPES_MANAGE)
            val businessId = workspace.business.id
            val batch = db.batch()
            batch.delete(bizRef(businessId).collection("recipes").document(recipe.id))
            batch.set(
                bizRef(businessId).collection("auditLogs").document(UUID.randomUUID().toString()),
                auditMap(
                    businessId, uid, workspace,
                    action = "RECIPE_DELETED",
                    entityType = "RECIPE",
                    entityId = recipe.id,
                    newValues = mapOf("name" to recipe.recipeNameEn.take(60))
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun importRecipesJson(workspace: Phase1Workspace, recipes: List<RecipeRecord>): Result<Int> {
        return try {
            val uid = requireUid()
            requireIntelligencePerm(workspace, PermissionKey.AI_AND_RECIPES_MANAGE)
            val businessId = workspace.business.id
            val batch = db.batch()
            var count = 0
            recipes.take(40).forEach { r ->
                if (r.recipeNameEn.isNotBlank() && r.ingredients.isNotEmpty()) {
                    val rid = r.id.ifBlank { "recipe_${UUID.randomUUID().toString().replace("-", "").take(14)}" }
                    batch.set(bizRef(businessId).collection("recipes").document(rid), recipeToMap(r.copy(id = rid), businessId, uid))
                    count++
                }
            }
            if (count > 0) {
                batch.set(
                    bizRef(businessId).collection("auditLogs").document(UUID.randomUUID().toString()),
                    auditMap(businessId, uid, workspace, "RECIPES_IMPORTED_JSON", "RECIPE", "import", mapOf("count" to count.toString()))
                )
                batch.commit().await()
            }
            Result.success(count)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun saveAiAndStorefrontSettings(
        workspace: Phase1Workspace,
        settings: AiAndStorefrontSettings
    ): Result<Unit> {
        return try {
            val uid = requireUid()
            if (!workspace.effectivePermissions.contains(PermissionKey.AI_AND_RECIPES_MANAGE) &&
                !workspace.effectivePermissions.contains(PermissionKey.WEBSITE_SETTINGS_MANAGE)
            ) {
                throw SecurityException("Missing required AI or Storefront settings permission.")
            }
            val businessId = workspace.business.id
            val batch = db.batch()
            batch.set(
                bizRef(businessId).collection("aiSettings").document("primary"),
                mapOf(
                    "businessId" to businessId,
                    "websiteEnabled" to settings.websiteEnabled,
                    "websiteUrl" to settings.websiteUrl.trim().ifBlank { "https://bajrangvegetablestore.vercel.app" }.take(200),
                    "maintenanceMessageGu" to settings.maintenanceMessageGu.trim().take(300),
                    "maintenanceMessageEn" to settings.maintenanceMessageEn.trim().take(300),
                    "minimumCartValuePaise" to settings.minimumCartValuePaise.coerceAtLeast(0L),
                    "showInventoryOnWebsite" to settings.showInventoryOnWebsite,
                    "showExactStockCountOnWebsite" to settings.showExactStockCountOnWebsite,
                    "showLowStockBadgeOnWebsite" to settings.showLowStockBadgeOnWebsite,
                    "enableCategoryFilter" to settings.enableCategoryFilter,
                    "enableSearchBar" to settings.enableSearchBar,
                    "enableProductTypeFilter" to settings.enableProductTypeFilter,
                    "enablePriceSort" to settings.enablePriceSort,
                    "offers" to settings.offers.take(25).map { it.toFirestoreMap() },
                    "aiEnabled" to settings.aiEnabled,
                    "recipePlannerEnabled" to settings.recipePlannerEnabled,
                    "fallbackBannerEnabled" to settings.fallbackBannerEnabled,
                    "supportedLanguages" to settings.supportedLanguages,
                    "greetingGu" to settings.greetingGu.trim().take(500),
                    "greetingHi" to settings.greetingHi.trim().take(500),
                    "greetingEn" to settings.greetingEn.trim().take(500),
                    "customStoreInstructions" to settings.customStoreInstructions.trim().take(1000),
                    "showOutOfStockProductsOnStorefront" to settings.showOutOfStockProductsOnStorefront,
                    "outOfStockLabelGu" to settings.outOfStockLabelGu.trim().take(80),
                    "outOfStockLabelHi" to settings.outOfStockLabelHi.trim().take(80),
                    "outOfStockLabelEn" to settings.outOfStockLabelEn.trim().take(80),
                    "heroBannerHeadlineGu" to settings.heroBannerHeadlineGu.trim().take(160),
                    "heroBannerHeadlineEn" to settings.heroBannerHeadlineEn.trim().take(160),
                    "heroBannerSubtextGu" to settings.heroBannerSubtextGu.trim().take(240),
                    "heroBannerSubtextEn" to settings.heroBannerSubtextEn.trim().take(240),
                    "customAliases" to settings.customAliases,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                bizRef(businessId).collection("auditLogs").document(UUID.randomUUID().toString()),
                auditMap(
                    businessId, uid, workspace,
                    action = "AI_AND_STOREFRONT_SETTINGS_UPDATED",
                    entityType = "AI_SETTINGS",
                    entityId = "primary",
                    newValues = mapOf(
                        "websiteEnabled" to settings.websiteEnabled.toString(),
                        "minCartPaise" to settings.minimumCartValuePaise.toString(),
                        "offersCount" to settings.offers.size.toString(),
                        "showInventory" to settings.showInventoryOnWebsite.toString(),
                        "showOos" to settings.showOutOfStockProductsOnStorefront.toString()
                    )
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun staffRespondSupportHandoff(
        workspace: Phase1Workspace,
        handoff: SupportHandoffRecord,
        newStatus: String,
        replyMessage: String
    ): Result<Unit> {
        return try {
            requireUid()
            val allowed = workspace.effectivePermissions.contains(PermissionKey.AI_AND_RECIPES_MANAGE) ||
                workspace.effectivePermissions.contains(PermissionKey.ORDERS_UPDATE)
            if (!allowed) {
                throw SecurityException("Missing permission to respond to customer support requests.")
            }
            val businessId = workspace.business.id
            val staffName = workspace.currentProfile.fullName.ifBlank { "Store Admin" }.take(80)
            val cleanReply = replyMessage.trim().take(500)
            val nextReplies = if (cleanReply.isNotEmpty()) {
                (handoff.replies + SupportReplyMessage(
                    id = "rep_${UUID.randomUUID().toString().take(8)}",
                    senderRole = "STAFF",
                    senderName = staffName,
                    message = cleanReply,
                    createdAtMs = System.currentTimeMillis()
                )).takeLast(50).map { it.toFirestoreMap() }
            } else {
                handoff.replies.takeLast(50).map { it.toFirestoreMap() }
            }
            val safeStatus = newStatus.takeIf { it in listOf("OPEN", "IN_PROGRESS", "RESOLVED") } ?: "RESOLVED"
            bizRef(businessId).collection("supportHandoffs").document(handoff.id).update(
                mapOf(
                    "status" to safeStatus,
                    "replies" to nextReplies,
                    "staffResponseNote" to cleanReply.ifBlank { handoff.staffResponseNote },
                    "resolvedByName" to if (safeStatus == "RESOLVED") staffName else handoff.resolvedByName,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun resolveSupportHandoff(
        workspace: Phase1Workspace,
        handoff: SupportHandoffRecord
    ): Result<Unit> = staffRespondSupportHandoff(
        workspace = workspace,
        handoff = handoff,
        newStatus = "RESOLVED",
        replyMessage = handoff.staffResponseNote
    )

    private fun recipeToMap(r: RecipeRecord, businessId: String, uid: String): Map<String, Any> = mapOf(
        "businessId" to businessId,
        "slug" to r.slug.ifBlank { r.recipeNameEn.lowercase().replace(Regex("[^a-z0-9]+"), "-") },
        "recipeNameEn" to r.recipeNameEn.trim().take(120),
        "recipeNameGu" to r.recipeNameGu.trim().take(120),
        "recipeNameHi" to r.recipeNameHi.trim().take(120),
        "aliases" to r.aliases.take(20),
        "cuisine" to r.cuisine.trim().take(80),
        "category" to r.category.trim().take(80),
        "baseServings" to r.baseServings.coerceIn(1, 50),
        "minPeople" to r.minPeople.coerceIn(1, 10),
        "maxPeople" to r.maxPeople.coerceIn(1, 100),
        "ingredients" to r.ingredients.map { it.toFirestoreMap() },
        "instructionsEn" to r.instructionsEn.trim().take(2000),
        "instructionsGu" to r.instructionsGu.trim().take(2000),
        "instructionsHi" to r.instructionsHi.trim().take(2000),
        "prepMinutes" to r.prepMinutes.coerceIn(1, 480),
        "sourceType" to r.sourceTypeEnum.wireValue,
        "verificationStatus" to r.verificationEnum.wireValue,
        "published" to r.published,
        "featured" to r.featured,
        "scalingRoundingStepGrams" to r.scalingRoundingStepGrams.coerceIn(10, 500),
        "usageCount" to r.usageCount,
        "createdBy" to r.createdBy.ifBlank { uid },
        "createdAt" to (r.createdAt ?: FieldValue.serverTimestamp()),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    private fun auditMap(
        businessId: String,
        uid: String,
        workspace: Phase1Workspace,
        action: String,
        entityType: String,
        entityId: String,
        newValues: Map<String, String>
    ): Map<String, Any> = mapOf(
        "businessId" to businessId,
        "actorUserId" to uid,
        "actorName" to workspace.currentProfile.fullName.ifBlank { workspace.currentProfile.operatorUsername }.take(80),
        "actorRole" to workspace.currentRole.wireValue,
        "action" to action,
        "entityType" to entityType,
        "entityId" to entityId,
        "previousValues" to emptyMap<String, String>(),
        "newValues" to AuditSanitizer.sanitizeMap(newValues),
        "createdAt" to FieldValue.serverTimestamp()
    )
}
