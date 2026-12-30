package com.example.data.firebase

import android.content.Context
import com.example.R
import com.example.data.model.CatalogProduct
import com.example.data.model.CustomerApprovalStatus
import com.example.data.model.CustomerRecord
import com.example.data.model.DeliveryZone
import com.example.data.model.FulfilmentSlot
import com.example.data.model.FulfilmentType
import com.example.data.model.MerchantPaymentSettings
import com.example.data.model.MerchantQrVersion
import com.example.data.model.MovementType
import com.example.data.model.NotificationLang
import com.example.data.model.OrderAdjustmentRecord
import com.example.data.model.OrderEventRecord
import com.example.data.model.OrderItemRecord
import com.example.data.model.OrderNotificationRecord
import com.example.data.model.OrderPaymentStatus
import com.example.data.model.OrderRecord
import com.example.data.model.OrderReservationRecord
import com.example.data.model.OrderSettings
import com.example.data.model.OrderStatus
import com.example.data.model.OrderSubstitutionRecord
import com.example.data.model.OrderWorkspaceState
import com.example.data.model.PaymentIntent
import com.example.data.model.PaymentLifecycleState
import com.example.data.model.PermissionKey
import com.example.data.model.Phase1Workspace
import com.example.data.model.PublicationStatus
import com.example.data.model.QrVersionStatus
import com.example.data.model.RefundRequestRecord
import com.example.data.model.RefundStatus
import com.example.data.model.ReservationStatus
import com.example.data.model.PickingItemStatus
import com.example.data.model.SaleOption
import com.example.data.model.ValidatedCartSummary
import com.example.util.AuditSanitizer
import com.example.util.NotificationTemplateEngine
import com.example.util.OrderStateMachine
import com.example.util.OrderValidationEngine
import com.example.util.AppSessionManager
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.util.Calendar
import java.util.UUID

data class PlacedOrderCheckoutResult(
    val order: OrderRecord,
    val paymentIntent: PaymentIntent,
    val rawTrackingToken: String
)

data class SelectedOrderDetailStreams(
    val items: List<OrderItemRecord> = emptyList(),
    val adjustments: List<OrderAdjustmentRecord> = emptyList(),
    val substitutions: List<OrderSubstitutionRecord> = emptyList(),
    val events: List<OrderEventRecord> = emptyList(),
    val notifications: List<OrderNotificationRecord> = emptyList()
)

class BajrangOrderRepository(
    context: Context,
    private val db: FirebaseFirestore = BajrangPhase1Repository.createConfiguredFirestore(context),
    private val activeUserIdProvider: () -> String = { AppSessionManager.activeUidOrFallback() }
) {
    private fun requireUid(): String =
        activeUserIdProvider().takeIf { it.isNotBlank() }
            ?: throw SecurityException("Active session is required.")

    private fun requirePerm(workspace: Phase1Workspace, perm: PermissionKey) {
        if (!workspace.effectivePermissions.contains(perm)) {
            throw SecurityException("Missing required order permission: ${perm.wireKey}")
        }
    }

    private fun bizRef(businessId: String) = db.collection("businesses").document(businessId)

    private fun actorName(workspace: Phase1Workspace): String =
        workspace.currentProfile.fullName.ifBlank { workspace.currentProfile.operatorUsername }.ifBlank { "Administrator" }

    fun observeOrderWorkspace(businessId: String, permissions: Set<PermissionKey>): Flow<OrderWorkspaceState> = callbackFlow {
        val canReadOrders = permissions.contains(PermissionKey.ORDERS_READ) || permissions.contains(PermissionKey.ORDERS_REPORTS_READ)
        val canCustomers = permissions.contains(PermissionKey.ORDERS_CUSTOMERS_READ) || canReadOrders
        val canRefunds = permissions.contains(PermissionKey.ORDERS_REFUNDS_READ) || canReadOrders
        if (!canReadOrders && !permissions.contains(PermissionKey.ORDERS_FULFILMENT_MANAGE)) {
            trySend(OrderWorkspaceState(isLoading = false))
            awaitClose { }
            return@callbackFlow
        }

        var state = OrderWorkspaceState(isLoading = true)
        val regs = mutableListOf<ListenerRegistration>()

        fun emit() {
            trySend(state.copy(isLoading = false))
        }

        regs += bizRef(businessId).collection("orderSettings").document("primary")
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    handleFirestoreError(err, OperationType.GET, "businesses/$businessId/orderSettings/primary")
                    state = state.copy(errorMessage = err.localizedMessage, isLoading = false)
                    trySend(state)
                    return@addSnapshotListener
                }
                if (snap != null && snap.exists()) {
                    snap.toObject(OrderSettings::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)?.let {
                        state = state.copy(settings = it)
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
                    }.sortedBy { it.zoneName }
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
                    }.sortedWith(compareBy({ it.dateIso }, { it.windowLabel }))
                    state = state.copy(fulfilmentSlots = list)
                    emit()
                }
            }

        if (canReadOrders) {
            regs += bizRef(businessId).collection("orders")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(250)
                .addSnapshotListener { snap, err ->
                    if (err != null) {
                        handleFirestoreError(err, OperationType.LIST, "businesses/$businessId/orders")
                        state = state.copy(errorMessage = err.localizedMessage, isLoading = false)
                        trySend(state)
                        return@addSnapshotListener
                    }
                    if (snap != null) {
                        val list = snap.documents.mapNotNull {
                            it.toObject(OrderRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        }
                        state = state.copy(orders = list)
                        emit()
                    }
                }

            regs += bizRef(businessId).collection("orderReservations")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(250)
                .addSnapshotListener { snap, err ->
                    if (err != null) {
                        handleFirestoreError(err, OperationType.LIST, "businesses/$businessId/orderReservations")
                        emit()
                        return@addSnapshotListener
                    }
                    if (snap != null) {
                        val list = snap.documents.mapNotNull {
                            it.toObject(OrderReservationRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        }
                        state = state.copy(reservations = list)
                        emit()
                    }
                }
        }

        if (canCustomers) {
            regs += bizRef(businessId).collection("customers")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .limit(250)
                .addSnapshotListener { snap, err ->
                    if (err != null) {
                        handleFirestoreError(err, OperationType.LIST, "businesses/$businessId/customers")
                        emit()
                        return@addSnapshotListener
                    }
                    if (snap != null) {
                        val list = snap.documents.mapNotNull {
                            it.toObject(CustomerRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        }
                        state = state.copy(customers = list)
                        emit()
                    }
                }
        }

        if (canRefunds) {
            regs += bizRef(businessId).collection("refundRequests")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(200)
                .addSnapshotListener { snap, err ->
                    if (err != null) {
                        handleFirestoreError(err, OperationType.LIST, "businesses/$businessId/refundRequests")
                        emit()
                        return@addSnapshotListener
                    }
                    if (snap != null) {
                        val list = snap.documents.mapNotNull {
                            it.toObject(RefundRequestRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        }
                        state = state.copy(refundRequests = list)
                        emit()
                    }
                }
        }

        awaitClose { regs.forEach { it.remove() } }
    }

    fun observeOrderDetails(businessId: String, orderId: String): Flow<SelectedOrderDetailStreams> = callbackFlow {
        if (orderId.isBlank()) {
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

    suspend fun ensureOrderDefaults(workspace: Phase1Workspace): Result<Unit> {
        return try {
            requireUid()
            if (!workspace.effectivePermissions.contains(PermissionKey.ORDERS_FULFILMENT_MANAGE) &&
                !workspace.effectivePermissions.contains(PermissionKey.ORDERS_CREATE)
            ) {
                return Result.success(Unit)
            }
            val businessId = workspace.business.id
            val settingsRef = bizRef(businessId).collection("orderSettings").document("primary")
            val settingsSnap = settingsRef.get().await()
            val canManageFulfilment = workspace.effectivePermissions.contains(PermissionKey.ORDERS_FULFILMENT_MANAGE)
            if (!settingsSnap.exists() && canManageFulfilment) {
                settingsRef.set(
                    mapOf(
                        "businessId" to businessId,
                        "pickupEnabled" to true,
                        "deliveryEnabled" to false,
                        "autoConfirmAfterVerifiedPayment" to false,
                        "reservationTimeoutMinutes" to 30,
                        "gstTaxEnabled" to false,
                        "gstPercentBps" to 0,
                        "gstin" to "",
                        "storeHoursSummary" to "07:00 AM – 09:00 PM IST",
                        "holidayDatesIso" to emptyList<String>(),
                        "allowCancellationBeforePrep" to true,
                        "allowSubstitutions" to true,
                        "allowWeightAdjustments" to true,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            if (canManageFulfilment) {
                val slotsSnap = bizRef(businessId).collection("fulfilmentSlots").limit(1).get().await()
                if (slotsSnap.isEmpty) {
                    val today = OrderValidationEngine.todayIsoIst()
                    val defaults = listOf(
                        "08:00 AM – 11:00 AM",
                        "11:00 AM – 03:00 PM",
                        "04:00 PM – 08:00 PM"
                    )
                    val batch = db.batch()
                    defaults.forEachIndexed { idx, label ->
                        val slotId = "pickup_${today.replace("-", "")}_${idx + 1}"
                        batch.set(
                            bizRef(businessId).collection("fulfilmentSlots").document(slotId),
                            mapOf(
                                "businessId" to businessId,
                                "fulfilmentType" to FulfilmentType.PICKUP.wireValue,
                                "dateIso" to today,
                                "windowLabel" to label,
                                "maxOrders" to 25,
                                "reservedOrders" to 0,
                                "active" to true,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                    batch.commit().await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun saveOrderSettings(workspace: Phase1Workspace, settings: OrderSettings): Result<Unit> {
        val path = "businesses/${workspace.business.id}/orderSettings/primary"
        return try {
            val uid = requireUid()
            requirePerm(workspace, PermissionKey.ORDERS_FULFILMENT_MANAGE)
            val businessId = workspace.business.id
            val batch = db.batch()
            batch.set(
                bizRef(businessId).collection("orderSettings").document("primary"),
                mapOf(
                    "businessId" to businessId,
                    "pickupEnabled" to settings.pickupEnabled,
                    "deliveryEnabled" to settings.deliveryEnabled,
                    "autoConfirmAfterVerifiedPayment" to settings.autoConfirmAfterVerifiedPayment,
                    "reservationTimeoutMinutes" to settings.reservationTimeoutMinutes.coerceIn(5, 180),
                    "gstTaxEnabled" to settings.gstTaxEnabled,
                    "gstPercentBps" to settings.gstPercentBps.coerceIn(0, 2800),
                    "gstin" to settings.gstin.trim().take(24),
                    "storeHoursSummary" to settings.storeHoursSummary.trim().take(120),
                    "holidayDatesIso" to settings.holidayDatesIso,
                    "allowCancellationBeforePrep" to settings.allowCancellationBeforePrep,
                    "allowSubstitutions" to settings.allowSubstitutions,
                    "allowWeightAdjustments" to settings.allowWeightAdjustments,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                bizRef(businessId).collection("auditLogs").document(UUID.randomUUID().toString()),
                auditMap(
                    businessId = businessId,
                    uid = uid,
                    workspace = workspace,
                    action = "ORDER_SETTINGS_UPDATED",
                    entityType = "ORDER_SETTINGS",
                    entityId = "primary",
                    newValues = mapOf(
                        "pickupEnabled" to settings.pickupEnabled.toString(),
                        "deliveryEnabled" to settings.deliveryEnabled.toString(),
                        "autoConfirm" to settings.autoConfirmAfterVerifiedPayment.toString(),
                        "gstEnabled" to settings.gstTaxEnabled.toString()
                    )
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun saveDeliveryZone(workspace: Phase1Workspace, zone: DeliveryZone): Result<String> {
        val businessId = workspace.business.id
        val zoneId = zone.id.ifBlank { "zone_${UUID.randomUUID().toString().replace("-", "").take(12)}" }
        val path = "businesses/$businessId/deliveryZones/$zoneId"
        return try {
            val uid = requireUid()
            requirePerm(workspace, PermissionKey.ORDERS_FULFILMENT_MANAGE)
            val batch = db.batch()
            batch.set(
                bizRef(businessId).collection("deliveryZones").document(zoneId),
                mapOf(
                    "businessId" to businessId,
                    "zoneName" to zone.zoneName.trim().take(80),
                    "areaSummary" to zone.areaSummary.trim().take(200),
                    "minOrderPaise" to zone.minOrderPaise.coerceAtLeast(0L),
                    "deliveryFeePaise" to zone.deliveryFeePaise.coerceAtLeast(0L),
                    "freeDeliveryThresholdPaise" to zone.freeDeliveryThresholdPaise.coerceAtLeast(0L),
                    "estimatedWindowMinutes" to zone.estimatedWindowMinutes.coerceIn(15, 720),
                    "active" to zone.active,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                bizRef(businessId).collection("auditLogs").document(UUID.randomUUID().toString()),
                auditMap(
                    businessId, uid, workspace,
                    action = "DELIVERY_ZONE_SAVED",
                    entityType = "DELIVERY_ZONE",
                    entityId = zoneId,
                    newValues = mapOf("zoneName" to zone.zoneName, "active" to zone.active.toString())
                )
            )
            batch.commit().await()
            Result.success(zoneId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteDeliveryZone(workspace: Phase1Workspace, zoneId: String): Result<Unit> {
        val businessId = workspace.business.id
        return try {
            requireUid()
            requirePerm(workspace, PermissionKey.ORDERS_FULFILMENT_MANAGE)
            bizRef(businessId).collection("deliveryZones").document(zoneId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun saveFulfilmentSlot(workspace: Phase1Workspace, slot: FulfilmentSlot): Result<String> {
        val businessId = workspace.business.id
        val slotId = slot.id.ifBlank { "slot_${UUID.randomUUID().toString().replace("-", "").take(12)}" }
        val path = "businesses/$businessId/fulfilmentSlots/$slotId"
        return try {
            requireUid()
            requirePerm(workspace, PermissionKey.ORDERS_FULFILMENT_MANAGE)
            bizRef(businessId).collection("fulfilmentSlots").document(slotId).set(
                mapOf(
                    "businessId" to businessId,
                    "fulfilmentType" to slot.fulfilmentTypeEnum.wireValue,
                    "dateIso" to slot.dateIso.ifBlank { OrderValidationEngine.todayIsoIst() },
                    "windowLabel" to slot.windowLabel.trim().take(60),
                    "maxOrders" to slot.maxOrders.coerceAtLeast(1),
                    "reservedOrders" to slot.reservedOrders.coerceIn(0, slot.maxOrders.coerceAtLeast(1)),
                    "active" to slot.active,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(slotId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteFulfilmentSlot(workspace: Phase1Workspace, slotId: String): Result<Unit> {
        return try {
            requireUid()
            requirePerm(workspace, PermissionKey.ORDERS_FULFILMENT_MANAGE)
            bizRef(workspace.business.id).collection("fulfilmentSlots").document(slotId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun placeCheckoutOrder(
        workspace: Phase1Workspace,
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
        activeQr: MerchantQrVersion?,
        paymentSettings: MerchantPaymentSettings,
        idempotencyKey: String = UUID.randomUUID().toString()
    ): Result<PlacedOrderCheckoutResult> {
        val businessId = workspace.business.id
        val path = "businesses/$businessId/orders"
        return try {
            val uid = requireUid()
            requirePerm(workspace, PermissionKey.ORDERS_CREATE)
            if (!cartSummary.isValid) {
                return Result.failure(
                    IllegalArgumentException(cartSummary.validationErrors.firstOrNull() ?: "Cart validation failed.")
                )
            }
            val qrVersion = activeQr ?: return Result.failure(
                IllegalStateException("Active Merchant UPI QR must be initialized in Payments before creating orders.")
            )

            // Idempotency guard
            val existingDup = bizRef(businessId).collection("orders")
                .whereEqualTo("idempotencyKey", idempotencyKey)
                .limit(1)
                .get()
                .await()
            if (!existingDup.isEmpty) {
                val dupOrder = existingDup.documents.first().toObject(OrderRecord::class.java)!!
                val dupIntentSnap = bizRef(businessId).collection("paymentIntents")
                    .document(dupOrder.paymentIntentId).get().await()
                val dupIntent = dupIntentSnap.toObject(PaymentIntent::class.java) ?: PaymentIntent(
                    id = dupOrder.paymentIntentId,
                    businessId = businessId,
                    orderId = dupOrder.id,
                    orderReference = dupOrder.orderNumber,
                    expectedAmountPaise = dupOrder.grandTotalPaise
                )
                return Result.success(PlacedOrderCheckoutResult(dupOrder, dupIntent, "EXISTING_ORDER"))
            }

            val cleanMobile = customerMobile.filter { it.isDigit() }.takeLast(10)
            val customerDocId = "cust_$cleanMobile"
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

                val counterRef = bizRef(businessId).collection("orderCounters").document(counterId)
                val counterSnap = tx.get(counterRef)
                val customerRef = bizRef(businessId).collection("customers").document(customerDocId)
                val customerSnap = tx.get(customerRef)
                val slotRef = selectedSlot?.let { bizRef(businessId).collection("fulfilmentSlots").document(it.id) }
                val slotSnap = slotRef?.let { tx.get(it) }

                // Read all products and publicCatalog projections BEFORE any writes
                val productSnaps = cartSummary.lines.associate { line ->
                    val prodRef = bizRef(businessId).collection("products").document(line.product.id)
                    val pubRef = bizRef(businessId).collection("publicCatalog").document(line.product.id)
                    line.product.id to (tx.get(prodRef) to tx.get(pubRef))
                }

                // Re-validate slot capacity inside transaction
                if (slotSnap != null && slotRef != null) {
                    if (!slotSnap.exists()) throw IllegalStateException("Selected time slot no longer exists.")
                    val liveSlot = slotSnap.toObject(FulfilmentSlot::class.java)!!
                    if (!liveSlot.active || liveSlot.reservedOrders >= liveSlot.maxOrders) {
                        throw IllegalStateException("Selected slot '${liveSlot.windowLabel}' just became full. Please pick another slot.")
                    }
                }

                // Re-validate live stock & compute atomic reservation lines
                val nowMs = System.currentTimeMillis()
                var recomputedSubtotal = 0L
                val reservationItems = mutableListOf<Map<String, Any?>>()
                val orderItems = mutableListOf<OrderItemRecord>()
                val productStockUpdates = mutableListOf<Triple<String, CatalogProduct, Double>>()

                cartSummary.lines.forEach { line ->
                    val (prodSnap, pubSnap) = productSnaps[line.product.id]!!
                    if (!prodSnap.exists()) {
                        throw IllegalStateException("${line.product.nameEn} is no longer in catalogue.")
                    }
                    val liveProd = prodSnap.toObject(CatalogProduct::class.java)!!
                    if (!liveProd.active || liveProd.publicationStatusEnum != PublicationStatus.PUBLISHED) {
                        throw IllegalStateException("${liveProd.nameEn} is no longer available for ordering.")
                    }
                    val liveOpt = liveProd.saleOptions.firstOrNull { it.id == line.saleOption.id && it.active }
                        ?: throw IllegalStateException("Unit '${line.saleOption.optionName}' for ${liveProd.nameEn} is unavailable.")

                    val unitPrice = OrderValidationEngine.effectiveOptionPricePaise(liveOpt, nowMs)
                    if (unitPrice <= 0L) {
                        throw IllegalStateException("${liveProd.nameEn} has an unset price.")
                    }
                    val baseRequired = line.quantity * liveOpt.baseUnitConversion
                    if (liveProd.trackInventory && !liveProd.allowBackorder && baseRequired > liveProd.availableQuantity + 1e-6) {
                        throw IllegalStateException(
                            "Insufficient stock for ${liveProd.nameEn}: requested $baseRequired ${liveProd.baseStockUnit}, available ${liveProd.availableQuantity}."
                        )
                    }

                    val lineTotal = OrderValidationEngine.computeLineTotalPaise(unitPrice, line.quantity)
                    recomputedSubtotal += lineTotal
                    productStockUpdates += Triple(
                        line.product.id,
                        liveProd.copy(
                            reservedQuantity = liveProd.reservedQuantity + baseRequired,
                            availableQuantity = (liveProd.onHandQuantity - (liveProd.reservedQuantity + baseRequired))
                                .let { if (liveProd.allowBackorder) it else it.coerceAtLeast(0.0) }
                        ),
                        pubSnap.exists().let { if (it) 1.0 else 0.0 }
                    )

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

                val deliveryFeePaise = if (fulfilmentType == FulfilmentType.DELIVERY && liveSettings.deliveryEnabled && selectedZone != null) {
                    if (selectedZone.freeDeliveryThresholdPaise > 0L && recomputedSubtotal >= selectedZone.freeDeliveryThresholdPaise) {
                        0L
                    } else {
                        selectedZone.deliveryFeePaise.coerceAtLeast(0L)
                    }
                } else 0L

                val taxPaise = if (liveSettings.gstTaxEnabled && liveSettings.gstPercentBps > 0) {
                    ((recomputedSubtotal + deliveryFeePaise).toDouble() * liveSettings.gstPercentBps / 10_000.0).toLong()
                } else 0L

                val grandTotal = recomputedSubtotal + deliveryFeePaise + taxPaise
                val nextSeq = ((counterSnap.getLong("lastSequence") ?: 0L) + 1L)
                val orderNumber = OrderValidationEngine.formatOrderNumber(year, nextSeq)

                // Writes begin after all reads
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

                // Atomic stock reservation on products + publicCatalog
                productStockUpdates.forEach { (prodId, updatedProd, pubExistsFlag) ->
                    val stockUpdate = mapOf(
                        "reservedQuantity" to updatedProd.reservedQuantity,
                        "availableQuantity" to updatedProd.availableQuantity,
                        "version" to updatedProd.version + 1L,
                        "updatedBy" to uid,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    tx.update(bizRef(businessId).collection("products").document(prodId), stockUpdate)
                    if (pubExistsFlag > 0.5) {
                        tx.update(bizRef(businessId).collection("publicCatalog").document(prodId), stockUpdate)
                    }
                }

                // Customer upsert
                val existingCust = if (customerSnap.exists()) customerSnap.toObject(CustomerRecord::class.java) else null
                val mergedAddresses = ((existingCust?.savedAddresses.orEmpty()) + listOfNotNull(deliveryAddress.trim().takeIf { it.isNotBlank() })).distinct().take(10)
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

                // Order document (strictly PENDING_PAYMENT + AWAITING_EVIDENCE)
                val orderMap = mapOf(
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
                    "discountPaise" to 0L,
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
                val orderRef = bizRef(businessId).collection("orders").document(orderId)
                tx.set(orderRef, orderMap)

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

                // Linked Phase 1.5 PaymentIntent (pinned to active official QR)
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
                        "merchantQrVersionId" to qrVersion.id,
                        "expectedMerchantName" to paymentSettings.merchantDisplayName.ifBlank { qrVersion.merchantName },
                        "expectedMerchantVpa" to paymentSettings.merchantVpa.ifBlank { qrVersion.merchantVpa },
                        "status" to PaymentLifecycleState.AWAITING_EVIDENCE.wireValue,
                        "retryCount" to 0,
                        "latestSubmissionId" to "",
                        "orderCreatedAt" to FieldValue.serverTimestamp(),
                        "expiresAt" to Timestamp(java.util.Date(expiresAtMs)),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )

                // Event + Notification + Audit Log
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
                        "action" to "ORDER_CREATED_AND_STOCK_RESERVED",
                        "detail" to "Reserved ${orderItems.size} item(s). Awaiting customer UPI screenshot & merchant verification.",
                        "actorUserId" to uid,
                        "actorName" to actorName(workspace),
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )

                val createdOrderPreview = OrderRecord(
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
                    taxPaise = taxPaise,
                    grandTotalPaise = grandTotal,
                    balanceDuePaise = grandTotal
                )

                val (nTitle, nBody) = NotificationTemplateEngine.buildTitleAndMessage(
                    order = createdOrderPreview,
                    eventStatus = OrderStatus.PENDING_PAYMENT,
                    lang = NotificationLang.EN
                )
                tx.set(
                    orderRef.collection("orderNotifications").document(UUID.randomUUID().toString()),
                    mapOf(
                        "businessId" to businessId,
                        "orderId" to orderId,
                        "orderNumber" to orderNumber,
                        "eventType" to "ORDER_CREATED",
                        "language" to NotificationLang.EN.wireValue,
                        "title" to nTitle,
                        "messageText" to nBody,
                        "recipientMobile" to cleanMobile,
                        "sentVia" to "TEMPLATE_READY",
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )

                tx.set(
                    bizRef(businessId).collection("auditLogs").document(UUID.randomUUID().toString()),
                    auditMap(
                        businessId, uid, workspace,
                        action = "ORDER_CREATED",
                        entityType = "ORDER",
                        entityId = orderId,
                        newValues = mapOf(
                            "orderNumber" to orderNumber,
                            "grandTotalPaise" to grandTotal.toString(),
                            "fulfilment" to fulfilmentType.wireValue
                        )
                    )
                )

                val createdIntent = PaymentIntent(
                    id = intentId,
                    businessId = businessId,
                    orderId = orderId,
                    orderReference = orderNumber,
                    orderStatus = OrderStatus.PENDING_PAYMENT.wireValue,
                    customerUserId = uid,
                    customerName = customerName.trim(),
                    customerMobileMasked = "XXXXXX${cleanMobile.takeLast(4)}",
                    expectedAmountPaise = grandTotal,
                    merchantQrVersionId = qrVersion.id,
                    expectedMerchantName = paymentSettings.merchantDisplayName.ifBlank { qrVersion.merchantName },
                    expectedMerchantVpa = paymentSettings.merchantVpa.ifBlank { qrVersion.merchantVpa },
                    status = PaymentLifecycleState.AWAITING_EVIDENCE.wireValue
                )
                PlacedOrderCheckoutResult(createdOrderPreview, createdIntent, rawToken)
            }.await()

            Result.success(placed)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun advanceOrderStatus(
        workspace: Phase1Workspace,
        order: OrderRecord,
        targetStatus: OrderStatus,
        note: String = "",
        assignedStaffId: String = order.assignedStaffId,
        assignedStaffName: String = order.assignedStaffName,
        deliveryAgentName: String = order.deliveryAgentName,
        deliveryAgentMobile: String = order.deliveryAgentMobile
    ): Result<Unit> {
        val businessId = workspace.business.id
        val path = "businesses/$businessId/orders/${order.id}"
        return try {
            val uid = requireUid()
            val requiredPerm = when (targetStatus) {
                OrderStatus.CONFIRMED, OrderStatus.ACCEPTED -> PermissionKey.ORDERS_ACCEPT
                OrderStatus.PREPARING, OrderStatus.PACKING -> PermissionKey.ORDERS_PREPARE
                OrderStatus.COMPLETED -> PermissionKey.ORDERS_COMPLETE
                OrderStatus.CANCELLED, OrderStatus.CANCELLATION_REQUESTED -> PermissionKey.ORDERS_CANCEL
                else -> PermissionKey.ORDERS_UPDATE
            }
            requirePerm(workspace, requiredPerm)

            OrderStateMachine.canTransition(
                currentOrderStatus = order.orderStatusEnum,
                currentPaymentStatus = order.paymentStatusEnum,
                targetOrderStatus = targetStatus,
                fulfilmentType = order.fulfilmentTypeEnum,
                hasPendingApproval = order.hasPendingCustomerApproval,
                balanceDuePaise = order.balanceDuePaise
            ).getOrThrow()

            val batch = db.batch()
            val orderRef = bizRef(businessId).collection("orders").document(order.id)
            val orderUpdateMap = mutableMapOf<String, Any>(
                "orderStatus" to targetStatus.wireValue,
                "assignedStaffId" to assignedStaffId,
                "assignedStaffName" to assignedStaffName,
                "deliveryAgentName" to deliveryAgentName,
                "deliveryAgentMobile" to deliveryAgentMobile,
                "internalStaffNotes" to if (note.isNotBlank()) note.trim().take(300) else order.internalStaffNotes,
                "version" to order.version + 1L,
                "updatedBy" to uid,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (targetStatus == OrderStatus.ON_HOLD && note.isNotBlank()) {
                orderUpdateMap["clarificationRequestNote"] = note.trim().take(300)
            } else if (targetStatus in listOf(OrderStatus.CANCELLED, OrderStatus.REFUND_PENDING) && note.isNotBlank()) {
                orderUpdateMap["rejectionReason"] = note.trim().take(300)
            } else if (targetStatus in listOf(OrderStatus.ACCEPTED, OrderStatus.PREPARING)) {
                orderUpdateMap["clarificationRequestNote"] = ""
            }
            batch.update(orderRef, orderUpdateMap)
            batch.set(
                orderRef.collection("orderEvents").document(UUID.randomUUID().toString()),
                mapOf(
                    "businessId" to businessId,
                    "orderId" to order.id,
                    "orderNumber" to order.orderNumber,
                    "previousOrderStatus" to order.orderStatus,
                    "newOrderStatus" to targetStatus.wireValue,
                    "previousPaymentStatus" to order.paymentStatus,
                    "newPaymentStatus" to order.paymentStatus,
                    "action" to "ORDER_STATUS_${targetStatus.wireValue}",
                    "detail" to note.ifBlank { "Transitioned to ${targetStatus.label}" },
                    "actorUserId" to uid,
                    "actorName" to actorName(workspace),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )

            val updatedPreview = order.copy(
                orderStatus = targetStatus.wireValue,
                deliveryAgentName = deliveryAgentName,
                clarificationRequestNote = if (targetStatus == OrderStatus.ON_HOLD && note.isNotBlank()) note.trim() else order.clarificationRequestNote
            )
            NotificationLang.entries.forEach { nLang ->
                val (nTitle, nBody) = NotificationTemplateEngine.buildTitleAndMessage(
                    order = updatedPreview,
                    eventStatus = targetStatus,
                    lang = nLang,
                    extraDetail = if (note.isNotBlank()) " ($note)" else ""
                )
                val dedupKey = NotificationTemplateEngine.buildDedupKey(order.id, targetStatus.wireValue, nLang)
                batch.set(
                    orderRef.collection("orderNotifications").document(dedupKey),
                    mapOf(
                        "businessId" to businessId,
                        "orderId" to order.id,
                        "orderNumber" to order.orderNumber,
                        "eventType" to targetStatus.wireValue,
                        "language" to nLang.wireValue,
                        "title" to nTitle,
                        "messageText" to nBody,
                        "recipientMobile" to order.customerMobile,
                        "dedupKey" to dedupKey,
                        "deliveryChannelStatus" to "IN_APP_LOGGED",
                        "sentVia" to "IN_APP_LOGGED",
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.set(
                bizRef(businessId).collection("auditLogs").document(UUID.randomUUID().toString()),
                auditMap(
                    businessId, uid, workspace,
                    action = "ORDER_STATUS_UPDATED",
                    entityType = "ORDER",
                    entityId = order.id,
                    previousValues = mapOf("orderStatus" to order.orderStatus),
                    newValues = mapOf("orderStatus" to targetStatus.wireValue, "orderNumber" to order.orderNumber),
                    reason = note
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateOrderItemPicking(
        workspace: Phase1Workspace,
        order: OrderRecord,
        item: OrderItemRecord,
        newStatus: PickingItemStatus,
        pickedQty: Double,
        staffNote: String = ""
    ): Result<Unit> {
        val businessId = workspace.business.id
        return try {
            val uid = requireUid()
            requirePerm(workspace, PermissionKey.ORDERS_PREPARE)
            if (order.paymentStatusEnum != OrderPaymentStatus.VERIFIED) {
                throw IllegalStateException("Cannot pick items before merchant payment verification.")
            }
            val effectiveQty = pickedQty.coerceAtLeast(0.0)
            val newLineTotal = OrderValidationEngine.computeLineTotalPaise(
                item.unitPricePaiseSnapshot,
                if (effectiveQty > 0.0) effectiveQty else item.quantityRequested
            )
            val batch = db.batch()
            val orderRef = bizRef(businessId).collection("orders").document(order.id)
            batch.update(
                orderRef.collection("orderItems").document(item.id),
                mapOf(
                    "pickingStatus" to newStatus.wireValue,
                    "quantityPicked" to effectiveQty,
                    "adjustedLineTotalPaise" to newLineTotal,
                    "staffNote" to staffNote.trim().take(200)
                )
            )
            batch.set(
                orderRef.collection("orderEvents").document(UUID.randomUUID().toString()),
                mapOf(
                    "businessId" to businessId,
                    "orderId" to order.id,
                    "orderNumber" to order.orderNumber,
                    "previousOrderStatus" to order.orderStatus,
                    "newOrderStatus" to order.orderStatus,
                    "previousPaymentStatus" to order.paymentStatus,
                    "newPaymentStatus" to order.paymentStatus,
                    "action" to "ITEM_PICKING_${newStatus.wireValue}",
                    "detail" to "${item.nameEn}: ${newStatus.label} (picked $effectiveQty × ${item.optionName})",
                    "actorUserId" to uid,
                    "actorName" to actorName(workspace),
                    "createdAt" to FieldValue.serverTimestamp()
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

    suspend fun recordWeightOrQuantityAdjustment(
        workspace: Phase1Workspace,
        order: OrderRecord,
        allItems: List<OrderItemRecord>,
        targetItem: OrderItemRecord,
        newPickedQty: Double,
        reason: String
    ): Result<Unit> {
        val businessId = workspace.business.id
        return try {
            val uid = requireUid()
            requirePerm(workspace, PermissionKey.ORDERS_ADJUST)
            if (order.paymentStatusEnum != OrderPaymentStatus.VERIFIED) {
                throw IllegalStateException("Adjustments apply only after verified payment.")
            }
            if (newPickedQty < 0.0) throw IllegalArgumentException("Quantity cannot be negative.")

            val newItemTotal = OrderValidationEngine.computeLineTotalPaise(targetItem.unitPricePaiseSnapshot, newPickedQty)
            val deltaPaise = newItemTotal - targetItem.lineTotalPaise
            val needsApproval = deltaPaise > 0L

            val newSubtotal = allItems.sumOf {
                if (it.id == targetItem.id) newItemTotal else it.adjustedLineTotalPaise.takeIf { v -> v > 0L } ?: it.lineTotalPaise
            }
            val newGrandTotal = (newSubtotal + order.deliveryFeePaise + order.taxPaise - order.discountPaise).coerceAtLeast(1L)
            val newBalanceDue = (newGrandTotal - order.verifiedPaidPaise).coerceAtLeast(0L)

            val adjId = "adj_${UUID.randomUUID().toString().replace("-", "").take(12)}"
            val orderRef = bizRef(businessId).collection("orders").document(order.id)
            val batch = db.batch()
            batch.update(
                orderRef.collection("orderItems").document(targetItem.id),
                mapOf(
                    "quantityPicked" to newPickedQty,
                    "adjustedLineTotalPaise" to newItemTotal,
                    "pickingStatus" to if (needsApproval) PickingItemStatus.CUSTOMER_APPROVAL_PENDING.wireValue else PickingItemStatus.PICKED.wireValue,
                    "staffNote" to reason.trim().take(200)
                )
            )
            batch.set(
                orderRef.collection("orderAdjustments").document(adjId),
                mapOf(
                    "businessId" to businessId,
                    "orderId" to order.id,
                    "orderItemId" to targetItem.id,
                    "productName" to targetItem.nameEn,
                    "requestedQty" to targetItem.quantityRequested,
                    "pickedQty" to newPickedQty,
                    "deltaAmountPaise" to deltaPaise,
                    "reason" to reason.trim().take(250),
                    "requiresCustomerApproval" to needsApproval,
                    "customerApprovalStatus" to if (needsApproval) CustomerApprovalStatus.PENDING.wireValue else CustomerApprovalStatus.NOT_REQUIRED.wireValue,
                    "additionalPaymentIntentId" to "",
                    "createdBy" to uid,
                    "createdByName" to actorName(workspace),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                orderRef,
                mapOf(
                    "subtotalPaise" to newSubtotal,
                    "grandTotalPaise" to newGrandTotal,
                    "balanceDuePaise" to newBalanceDue,
                    "hasPendingCustomerApproval" to (order.hasPendingCustomerApproval || needsApproval),
                    "version" to order.version + 1L,
                    "updatedBy" to uid,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                orderRef.collection("orderEvents").document(UUID.randomUUID().toString()),
                mapOf(
                    "businessId" to businessId,
                    "orderId" to order.id,
                    "orderNumber" to order.orderNumber,
                    "previousOrderStatus" to order.orderStatus,
                    "newOrderStatus" to order.orderStatus,
                    "previousPaymentStatus" to order.paymentStatus,
                    "newPaymentStatus" to order.paymentStatus,
                    "action" to "WEIGHT_OR_QTY_ADJUSTED",
                    "detail" to "${targetItem.nameEn}: ${targetItem.quantityRequested} -> $newPickedQty (${OrderValidationEngine.formatOrderAmountInr(newItemTotal)})",
                    "actorUserId" to uid,
                    "actorName" to actorName(workspace),
                    "createdAt" to FieldValue.serverTimestamp()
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

    suspend fun proposeSubstitution(
        workspace: Phase1Workspace,
        order: OrderRecord,
        originalItem: OrderItemRecord,
        substituteProduct: CatalogProduct,
        substituteOption: SaleOption,
        substituteQty: Double,
        reason: String
    ): Result<Unit> {
        val businessId = workspace.business.id
        return try {
            val uid = requireUid()
            requirePerm(workspace, PermissionKey.ORDERS_SUBSTITUTE)
            val subUnitPrice = OrderValidationEngine.effectiveOptionPricePaise(substituteOption)
            if (subUnitPrice <= 0L) throw IllegalArgumentException("Substitute item price must be set.")
            val subAmount = OrderValidationEngine.computeLineTotalPaise(subUnitPrice, substituteQty)
            val diffPaise = subAmount - originalItem.lineTotalPaise

            val subId = "sub_${UUID.randomUUID().toString().replace("-", "").take(12)}"
            val orderRef = bizRef(businessId).collection("orders").document(order.id)
            val batch = db.batch()
            batch.set(
                orderRef.collection("orderSubstitutions").document(subId),
                mapOf(
                    "businessId" to businessId,
                    "orderId" to order.id,
                    "orderItemId" to originalItem.id,
                    "originalProductId" to originalItem.productId,
                    "originalProductName" to originalItem.nameEn,
                    "originalAmountPaise" to originalItem.lineTotalPaise,
                    "substituteProductId" to substituteProduct.id,
                    "substituteSaleOptionId" to substituteOption.id,
                    "substituteOptionName" to substituteOption.optionName,
                    "substituteNameEn" to substituteProduct.nameEn,
                    "substituteNameGu" to substituteProduct.nameGu,
                    "substituteQty" to substituteQty,
                    "substituteUnitPricePaise" to subUnitPrice,
                    "substituteAmountPaise" to subAmount,
                    "priceDifferencePaise" to diffPaise,
                    "reason" to reason.trim().take(250),
                    "customerApprovalStatus" to CustomerApprovalStatus.PENDING.wireValue,
                    "additionalPaymentIntentId" to "",
                    "proposedBy" to uid,
                    "proposedByName" to actorName(workspace),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                orderRef.collection("orderItems").document(originalItem.id),
                mapOf(
                    "pickingStatus" to PickingItemStatus.CUSTOMER_APPROVAL_PENDING.wireValue,
                    "substitutedWithProductId" to substituteProduct.id,
                    "substitutedWithName" to substituteProduct.nameEn,
                    "staffNote" to "Proposed: ${substituteProduct.nameEn} (${substituteOption.optionName})"
                )
            )
            batch.update(
                orderRef,
                mapOf(
                    "hasPendingCustomerApproval" to true,
                    "version" to order.version + 1L,
                    "updatedBy" to uid,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            val (nTitle, nBody) = NotificationTemplateEngine.buildSubstitutionMessage(
                order = order,
                originalName = originalItem.nameEn,
                substituteName = "${substituteProduct.nameEn} (${substituteOption.optionName})",
                priceDiffPaise = diffPaise,
                lang = NotificationLang.EN
            )
            batch.set(
                orderRef.collection("orderNotifications").document(UUID.randomUUID().toString()),
                mapOf(
                    "businessId" to businessId,
                    "orderId" to order.id,
                    "orderNumber" to order.orderNumber,
                    "eventType" to "SUBSTITUTION_APPROVAL_NEEDED",
                    "language" to NotificationLang.EN.wireValue,
                    "title" to nTitle,
                    "messageText" to nBody,
                    "recipientMobile" to order.customerMobile,
                    "sentVia" to "TEMPLATE_READY",
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                orderRef.collection("orderEvents").document(UUID.randomUUID().toString()),
                mapOf(
                    "businessId" to businessId,
                    "orderId" to order.id,
                    "orderNumber" to order.orderNumber,
                    "previousOrderStatus" to order.orderStatus,
                    "newOrderStatus" to order.orderStatus,
                    "previousPaymentStatus" to order.paymentStatus,
                    "newPaymentStatus" to order.paymentStatus,
                    "action" to "SUBSTITUTION_PROPOSED",
                    "detail" to "${originalItem.nameEn} -> ${substituteProduct.nameEn} ($substituteQty × ${substituteOption.optionName})",
                    "actorUserId" to uid,
                    "actorName" to actorName(workspace),
                    "createdAt" to FieldValue.serverTimestamp()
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

    suspend fun respondToSubstitution(
        workspace: Phase1Workspace,
        order: OrderRecord,
        allItems: List<OrderItemRecord>,
        substitution: OrderSubstitutionRecord,
        otherPendingApprovalsCount: Int,
        approved: Boolean
    ): Result<Unit> {
        val businessId = workspace.business.id
        return try {
            val uid = requireUid()
            val orderRef = bizRef(businessId).collection("orders").document(order.id)
            val batch = db.batch()
            val nextApproval = if (approved) CustomerApprovalStatus.APPROVED else CustomerApprovalStatus.REJECTED

            batch.update(
                orderRef.collection("orderSubstitutions").document(substitution.id),
                mapOf(
                    "customerApprovalStatus" to nextApproval.wireValue,
                    "respondedAt" to FieldValue.serverTimestamp()
                )
            )
            if (approved) {
                batch.update(
                    orderRef.collection("orderItems").document(substitution.orderItemId),
                    mapOf(
                        "pickingStatus" to PickingItemStatus.PICKED.wireValue,
                        "quantityPicked" to substitution.substituteQty,
                        "adjustedLineTotalPaise" to substitution.substituteAmountPaise,
                        "staffNote" to "Approved substitute: ${substitution.substituteNameEn}"
                    )
                )
                val newSubtotal = allItems.sumOf {
                    if (it.id == substitution.orderItemId) substitution.substituteAmountPaise
                    else it.adjustedLineTotalPaise.takeIf { v -> v > 0L } ?: it.lineTotalPaise
                }
                val newGrandTotal = (newSubtotal + order.deliveryFeePaise + order.taxPaise - order.discountPaise).coerceAtLeast(1L)
                val balanceDue = (newGrandTotal - order.verifiedPaidPaise).coerceAtLeast(0L)
                batch.update(
                    orderRef,
                    mapOf(
                        "subtotalPaise" to newSubtotal,
                        "grandTotalPaise" to newGrandTotal,
                        "balanceDuePaise" to balanceDue,
                        "hasPendingCustomerApproval" to (otherPendingApprovalsCount > 0),
                        "version" to order.version + 1L,
                        "updatedBy" to uid,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                batch.update(
                    orderRef.collection("orderItems").document(substitution.orderItemId),
                    mapOf(
                        "pickingStatus" to PickingItemStatus.UNAVAILABLE.wireValue,
                        "quantityPicked" to 0.0,
                        "adjustedLineTotalPaise" to 0L,
                        "staffNote" to "Customer rejected substitute"
                    )
                )
                val newSubtotal = allItems.sumOf {
                    if (it.id == substitution.orderItemId) 0L
                    else it.adjustedLineTotalPaise.takeIf { v -> v > 0L } ?: it.lineTotalPaise
                }.coerceAtLeast(1L)
                val newGrandTotal = (newSubtotal + order.deliveryFeePaise + order.taxPaise - order.discountPaise).coerceAtLeast(1L)
                val balanceDue = (newGrandTotal - order.verifiedPaidPaise).coerceAtLeast(0L)
                batch.update(
                    orderRef,
                    mapOf(
                        "subtotalPaise" to newSubtotal,
                        "grandTotalPaise" to newGrandTotal,
                        "balanceDuePaise" to balanceDue,
                        "hasPendingCustomerApproval" to (otherPendingApprovalsCount > 0),
                        "version" to order.version + 1L,
                        "updatedBy" to uid,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.set(
                orderRef.collection("orderEvents").document(UUID.randomUUID().toString()),
                mapOf(
                    "businessId" to businessId,
                    "orderId" to order.id,
                    "orderNumber" to order.orderNumber,
                    "previousOrderStatus" to order.orderStatus,
                    "newOrderStatus" to order.orderStatus,
                    "previousPaymentStatus" to order.paymentStatus,
                    "newPaymentStatus" to order.paymentStatus,
                    "action" to if (approved) "SUBSTITUTION_APPROVED" else "SUBSTITUTION_REJECTED",
                    "detail" to "${substitution.originalProductName} -> ${substitution.substituteNameEn}: ${nextApproval.label}",
                    "actorUserId" to uid,
                    "actorName" to actorName(workspace),
                    "createdAt" to FieldValue.serverTimestamp()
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

    suspend fun respondToAdjustment(
        workspace: Phase1Workspace,
        order: OrderRecord,
        adjustment: OrderAdjustmentRecord,
        otherPendingApprovalsCount: Int,
        approved: Boolean
    ): Result<Unit> {
        val businessId = workspace.business.id
        return try {
            val uid = requireUid()
            val orderRef = bizRef(businessId).collection("orders").document(order.id)
            val batch = db.batch()
            val status = if (approved) CustomerApprovalStatus.APPROVED else CustomerApprovalStatus.REJECTED
            batch.update(
                orderRef.collection("orderAdjustments").document(adjustment.id),
                mapOf("customerApprovalStatus" to status.wireValue)
            )
            batch.update(
                orderRef.collection("orderItems").document(adjustment.orderItemId),
                mapOf(
                    "pickingStatus" to if (approved) PickingItemStatus.PICKED.wireValue else PickingItemStatus.PICKING.wireValue
                )
            )
            batch.update(
                orderRef,
                mapOf(
                    "hasPendingCustomerApproval" to (otherPendingApprovalsCount > 0),
                    "version" to order.version + 1L,
                    "updatedBy" to uid,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                orderRef.collection("orderEvents").document(UUID.randomUUID().toString()),
                mapOf(
                    "businessId" to businessId,
                    "orderId" to order.id,
                    "orderNumber" to order.orderNumber,
                    "previousOrderStatus" to order.orderStatus,
                    "newOrderStatus" to order.orderStatus,
                    "previousPaymentStatus" to order.paymentStatus,
                    "newPaymentStatus" to order.paymentStatus,
                    "action" to if (approved) "WEIGHT_ADJUSTMENT_APPROVED" else "WEIGHT_ADJUSTMENT_REJECTED",
                    "detail" to "${adjustment.productName} adjustment ${status.label}",
                    "actorUserId" to uid,
                    "actorName" to actorName(workspace),
                    "createdAt" to FieldValue.serverTimestamp()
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

    suspend fun cancelOrderAndReleaseStock(
        workspace: Phase1Workspace,
        order: OrderRecord,
        reason: String,
        restockCommittedItems: Boolean = true
    ): Result<Unit> {
        val businessId = workspace.business.id
        val path = "businesses/$businessId/orders/${order.id}"
        return try {
            val uid = requireUid()
            requirePerm(workspace, PermissionKey.ORDERS_CANCEL)
            if (order.orderStatusEnum == OrderStatus.COMPLETED || order.orderStatusEnum == OrderStatus.REFUNDED) {
                return Result.failure(IllegalStateException("Completed or already refunded orders cannot be cancelled."))
            }

            val itemsSnap = bizRef(businessId).collection("orders").document(order.id).collection("orderItems").get().await()
            val items = itemsSnap.documents.mapNotNull { it.toObject(OrderItemRecord::class.java) }

            db.runTransaction { tx ->
                val orderRef = bizRef(businessId).collection("orders").document(order.id)
                val resRef = bizRef(businessId).collection("orderReservations").document(order.id)
                val slotRef = order.slotId.takeIf { it.isNotBlank() }?.let { bizRef(businessId).collection("fulfilmentSlots").document(it) }

                val orderSnap = tx.get(orderRef)
                val resSnap = tx.get(resRef)
                val slotSnap = slotRef?.let { tx.get(it) }

                val prodSnaps = items.associate { item ->
                    item.productId to (
                        tx.get(bizRef(businessId).collection("products").document(item.productId)) to
                            tx.get(bizRef(businessId).collection("publicCatalog").document(item.productId))
                        )
                }

                val liveOrder = orderSnap.toObject(OrderRecord::class.java) ?: order
                val liveRes = if (resSnap.exists()) resSnap.toObject(OrderReservationRecord::class.java) else null

                // Release active reservation or restock committed stock
                if (liveRes != null && liveRes.statusEnum in listOf(
                        ReservationStatus.ACTIVE,
                        ReservationStatus.PAYMENT_PENDING,
                        ReservationStatus.EVIDENCE_SUBMITTED,
                        ReservationStatus.PAYMENT_REVIEW,
                        ReservationStatus.ON_HOLD
                    )
                ) {
                    items.forEach { item ->
                        val (pSnap, pubSnap) = prodSnaps[item.productId] ?: (null to null)
                        val liveProd = pSnap?.takeIf { it.exists() }?.toObject(CatalogProduct::class.java)
                        if (liveProd != null) {
                            val newReserved = (liveProd.reservedQuantity - item.baseStockReserved).coerceAtLeast(0.0)
                            val newAvail = (liveProd.onHandQuantity - newReserved).coerceAtLeast(0.0)
                            val update = mapOf(
                                "reservedQuantity" to newReserved,
                                "availableQuantity" to newAvail,
                                "version" to liveProd.version + 1L,
                                "updatedBy" to uid,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                            tx.update(bizRef(businessId).collection("products").document(liveProd.id), update)
                            if (pubSnap != null && pubSnap.exists()) {
                                tx.update(bizRef(businessId).collection("publicCatalog").document(liveProd.id), update)
                            }
                        }
                    }
                    tx.update(resRef, mapOf("status" to ReservationStatus.RELEASED.wireValue, "updatedAt" to FieldValue.serverTimestamp()))
                } else if (liveOrder.inventoryCommitted && restockCommittedItems) {
                    items.forEach { item ->
                        val (pSnap, pubSnap) = prodSnaps[item.productId] ?: (null to null)
                        val liveProd = pSnap?.takeIf { it.exists() }?.toObject(CatalogProduct::class.java)
                        if (liveProd != null) {
                            val prevOnHand = liveProd.onHandQuantity
                            val newOnHand = prevOnHand + item.baseStockReserved
                            val newAvail = (newOnHand - liveProd.reservedQuantity).coerceAtLeast(0.0)
                            val update = mapOf(
                                "onHandQuantity" to newOnHand,
                                "availableQuantity" to newAvail,
                                "version" to liveProd.version + 1L,
                                "updatedBy" to uid,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                            tx.update(bizRef(businessId).collection("products").document(liveProd.id), update)
                            if (pubSnap != null && pubSnap.exists()) {
                                tx.update(bizRef(businessId).collection("publicCatalog").document(liveProd.id), update)
                            }
                            tx.set(
                                bizRef(businessId).collection("inventoryMovements").document("mov_${UUID.randomUUID().toString().replace("-", "").take(14)}"),
                                mapOf(
                                    "businessId" to businessId,
                                    "productId" to liveProd.id,
                                    "productName" to liveProd.nameEn.ifBlank { liveProd.canonicalName }.take(120),
                                    "sku" to liveProd.sku,
                                    "movementType" to MovementType.ORDER_RESTOCK.wireValue,
                                    "quantityDelta" to item.baseStockReserved,
                                    "previousQuantity" to prevOnHand,
                                    "resultingQuantity" to newOnHand,
                                    "stockUnit" to liveProd.baseStockUnit,
                                    "adjustmentReason" to "Order ${liveOrder.orderNumber} cancelled: ${reason.take(120)}",
                                    "referenceId" to liveOrder.id,
                                    "performedBy" to uid,
                                    "performedByName" to actorName(workspace).take(80),
                                    "createdAt" to FieldValue.serverTimestamp()
                                )
                            )
                        }
                    }
                }

                if (slotSnap != null && slotSnap.exists() && slotRef != null) {
                    val liveSlot = slotSnap.toObject(FulfilmentSlot::class.java)!!
                    tx.update(
                        slotRef,
                        mapOf(
                            "reservedOrders" to (liveSlot.reservedOrders - 1).coerceAtLeast(0),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }

                val wasVerifiedPaid = liveOrder.paymentStatusEnum == OrderPaymentStatus.VERIFIED && liveOrder.verifiedPaidPaise > 0L
                val nextOrderStatus = if (wasVerifiedPaid) OrderStatus.REFUND_PENDING else OrderStatus.CANCELLED
                val nextPayStatus = if (wasVerifiedPaid) OrderPaymentStatus.REFUND_PENDING else liveOrder.paymentStatusEnum

                tx.update(
                    orderRef,
                    mapOf(
                        "orderStatus" to nextOrderStatus.wireValue,
                        "paymentStatus" to nextPayStatus.wireValue,
                        "internalStaffNotes" to reason.trim().take(300),
                        "version" to liveOrder.version + 1L,
                        "updatedBy" to uid,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )

                if (wasVerifiedPaid) {
                    val refundId = "ref_${UUID.randomUUID().toString().replace("-", "").take(12)}"
                    tx.set(
                        bizRef(businessId).collection("refundRequests").document(refundId),
                        mapOf(
                            "businessId" to businessId,
                            "orderId" to liveOrder.id,
                            "orderNumber" to liveOrder.orderNumber,
                            "customerId" to liveOrder.customerId,
                            "customerName" to liveOrder.customerName,
                            "customerMobile" to liveOrder.customerMobile,
                            "refundAmountPaise" to liveOrder.verifiedPaidPaise,
                            "reason" to reason.ifBlank { "Verified order cancelled prior to completion" },
                            "refundStatus" to RefundStatus.REQUESTED.wireValue,
                            "refundMethod" to "UPI_MANUAL_TRANSFER",
                            "outgoingRefundReference" to "",
                            "merchantNotes" to "",
                            "requestedBy" to uid,
                            "requestedByName" to actorName(workspace),
                            "processedBy" to "",
                            "processedByName" to "",
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }

                tx.set(
                    orderRef.collection("orderEvents").document(UUID.randomUUID().toString()),
                    mapOf(
                        "businessId" to businessId,
                        "orderId" to liveOrder.id,
                        "orderNumber" to liveOrder.orderNumber,
                        "previousOrderStatus" to liveOrder.orderStatus,
                        "newOrderStatus" to nextOrderStatus.wireValue,
                        "previousPaymentStatus" to liveOrder.paymentStatus,
                        "newPaymentStatus" to nextPayStatus.wireValue,
                        "action" to "ORDER_CANCELLED",
                        "detail" to reason.ifBlank { "Cancelled by store admin" },
                        "actorUserId" to uid,
                        "actorName" to actorName(workspace),
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun expireStaleReservations(
        workspace: Phase1Workspace,
        reservations: List<OrderReservationRecord>,
        orders: List<OrderRecord>
    ): Result<Int> {
        return try {
            requireUid()
            requirePerm(workspace, PermissionKey.ORDERS_UPDATE)
            val nowMs = System.currentTimeMillis()
            val expiredList = reservations.filter {
                it.expiresAtMs in 1 until nowMs &&
                    it.statusEnum in listOf(ReservationStatus.ACTIVE, ReservationStatus.PAYMENT_PENDING)
            }
            var released = 0
            expiredList.forEach { res ->
                val linkedOrder = orders.firstOrNull { it.id == res.orderId }
                if (linkedOrder != null && linkedOrder.paymentStatusEnum !in listOf(OrderPaymentStatus.PAYMENT_REVIEW, OrderPaymentStatus.VERIFIED)) {
                    cancelOrderAndReleaseStock(workspace, linkedOrder, "Reservation timed out without payment evidence", restockCommittedItems = false)
                    released++
                }
            }
            Result.success(released)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updateRefundStatus(
        workspace: Phase1Workspace,
        refund: RefundRequestRecord,
        newStatus: RefundStatus,
        outgoingReference: String,
        merchantNotes: String
    ): Result<Unit> {
        val businessId = workspace.business.id
        return try {
            val uid = requireUid()
            requirePerm(workspace, PermissionKey.ORDERS_REFUNDS_MANAGE)
            if (newStatus == RefundStatus.REFUNDED && outgoingReference.trim().length < 3) {
                return Result.failure(IllegalArgumentException("Enter the real outgoing merchant UPI / bank refund reference before marking REFUNDED."))
            }
            val batch = db.batch()
            val refundRef = bizRef(businessId).collection("refundRequests").document(refund.id)
            val updates = hashMapOf<String, Any>(
                "refundStatus" to newStatus.wireValue,
                "outgoingRefundReference" to outgoingReference.trim().take(80),
                "merchantNotes" to merchantNotes.trim().take(250),
                "processedBy" to uid,
                "processedByName" to actorName(workspace),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (newStatus == RefundStatus.REFUNDED) {
                updates["refundedAt"] = FieldValue.serverTimestamp()
            }
            batch.update(refundRef, updates)

            val orderRef = bizRef(businessId).collection("orders").document(refund.orderId)
            if (newStatus == RefundStatus.REFUNDED) {
                batch.update(
                    orderRef,
                    mapOf(
                        "orderStatus" to OrderStatus.REFUNDED.wireValue,
                        "paymentStatus" to OrderPaymentStatus.REFUNDED.wireValue,
                        "updatedBy" to uid,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.set(
                orderRef.collection("orderEvents").document(UUID.randomUUID().toString()),
                mapOf(
                    "businessId" to businessId,
                    "orderId" to refund.orderId,
                    "orderNumber" to refund.orderNumber,
                    "previousOrderStatus" to OrderStatus.REFUND_PENDING.wireValue,
                    "newOrderStatus" to if (newStatus == RefundStatus.REFUNDED) OrderStatus.REFUNDED.wireValue else OrderStatus.REFUND_PENDING.wireValue,
                    "previousPaymentStatus" to OrderPaymentStatus.REFUND_PENDING.wireValue,
                    "newPaymentStatus" to if (newStatus == RefundStatus.REFUNDED) OrderPaymentStatus.REFUNDED.wireValue else OrderPaymentStatus.REFUND_PENDING.wireValue,
                    "action" to "REFUND_${newStatus.wireValue}",
                    "detail" to "Refund ${newStatus.label}${if (outgoingReference.isNotBlank()) " (Ref: ${outgoingReference.trim()})" else ""}",
                    "actorUserId" to uid,
                    "actorName" to actorName(workspace),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                bizRef(businessId).collection("auditLogs").document(UUID.randomUUID().toString()),
                auditMap(
                    businessId, uid, workspace,
                    action = "REFUND_STATUS_UPDATED",
                    entityType = "REFUND_REQUEST",
                    entityId = refund.id,
                    newValues = mapOf(
                        "status" to newStatus.wireValue,
                        "orderNumber" to refund.orderNumber,
                        "ref" to outgoingReference.trim()
                    ),
                    reason = merchantNotes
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

    suspend fun logCustomOrderNotification(
        workspace: Phase1Workspace,
        order: OrderRecord,
        lang: NotificationLang,
        title: String,
        message: String
    ): Result<Unit> {
        val businessId = workspace.business.id
        return try {
            requireUid()
            bizRef(businessId).collection("orders").document(order.id)
                .collection("orderNotifications").document(UUID.randomUUID().toString())
                .set(
                    mapOf(
                        "businessId" to businessId,
                        "orderId" to order.id,
                        "orderNumber" to order.orderNumber,
                        "eventType" to order.orderStatus,
                        "language" to lang.wireValue,
                        "title" to title.take(120),
                        "messageText" to message.take(800),
                        "recipientMobile" to order.customerMobile,
                        "sentVia" to "COPIED_WHATSAPP_TEMPLATE",
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun auditMap(
        businessId: String,
        uid: String,
        workspace: Phase1Workspace,
        action: String,
        entityType: String,
        entityId: String,
        previousValues: Map<String, String> = emptyMap(),
        newValues: Map<String, String> = emptyMap(),
        reason: String = ""
    ): Map<String, Any> = buildMap {
        put("businessId", businessId)
        put("actorUserId", uid)
        put("actorName", actorName(workspace).take(80))
        put("actorRole", workspace.currentRole.wireValue)
        put("action", action)
        put("entityType", entityType)
        put("entityId", entityId)
        put("previousValues", AuditSanitizer.sanitizeMap(previousValues))
        put("newValues", AuditSanitizer.sanitizeMap(newValues))
        if (reason.isNotBlank()) put("reason", reason.take(250))
        put("createdAt", FieldValue.serverTimestamp())
    }
}
