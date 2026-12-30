package com.example.util

import com.example.data.model.CatalogProduct
import com.example.data.model.DeliveryZone
import com.example.data.model.FulfilmentSlot
import com.example.data.model.FulfilmentType
import com.example.data.model.OrderDashboardMetrics
import com.example.data.model.OrderItemRecord
import com.example.data.model.OrderPaymentStatus
import com.example.data.model.OrderRecord
import com.example.data.model.OrderReservationRecord
import com.example.data.model.OrderSettings
import com.example.data.model.OrderStatus
import com.example.data.model.PublicationStatus
import com.example.data.model.RefundRequestRecord
import com.example.data.model.RefundStatus
import com.example.data.model.ReorderCandidateLine
import com.example.data.model.ReorderCandidateStatus
import com.example.data.model.ReorderPreviewResult
import com.example.data.model.ReservationStatus
import com.example.data.model.SaleOption
import com.example.data.model.CartLineDraft
import com.example.data.model.ValidatedCartSummary
import com.example.data.model.WebsiteOffer
import com.example.data.model.WebsiteVisibility
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs
import kotlin.math.roundToLong

object OrderValidationEngine {

    fun istTimeZone(): TimeZone = TimeZone.getTimeZone("Asia/Kolkata")

    fun todayIsoIst(nowMs: Long = System.currentTimeMillis()): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.ENGLISH).apply { timeZone = istTimeZone() }
        return fmt.format(Date(nowMs))
    }

    fun formatIstTimestamp(ms: Long?): String {
        if (ms == null || ms <= 0L) return "Pending"
        val fmt = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.ENGLISH).apply { timeZone = istTimeZone() }
        return fmt.format(Date(ms))
    }

    fun formatOrderNumber(year: Int, sequence: Long): String {
        return "BV-$year-${sequence.toString().padStart(6, '0')}"
    }

    fun sha256Hex(raw: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun formatOrderAmountInr(paise: Long): String {
        return if (paise <= 0L) "₹0" else CurrencyMath.formatPaiseToInr(paise)
    }

    fun effectiveOptionPricePaise(option: SaleOption, nowMs: Long = System.currentTimeMillis()): Long {
        val promoActive = option.promoPricePaise > 0L &&
            option.promoPricePaise < option.sellingPricePaise &&
            (option.promoStartMs == 0L || nowMs >= option.promoStartMs) &&
            (option.promoEndMs == 0L || nowMs <= option.promoEndMs)
        return if (promoActive) option.promoPricePaise else option.sellingPricePaise
    }

    fun computeLineTotalPaise(unitPricePaise: Long, quantity: Double): Long {
        if (unitPricePaise <= 0L || quantity <= 0.0) return 0L
        return (unitPricePaise.toDouble() * quantity).roundToLong().coerceAtLeast(0L)
    }

    fun isQuantityAlignedToStep(quantity: Double, step: Double): Boolean {
        if (step <= 0.0) return quantity > 0.0
        val ratio = quantity / step
        return abs(ratio - ratio.roundToLong()) < 1e-4
    }

    fun computeOfferDiscountPaise(offer: WebsiteOffer?, subtotalPaise: Long): Long {
        if (offer == null || !offer.active || subtotalPaise <= 0L) return 0L
        if (offer.minCartPaise > 0L && subtotalPaise < offer.minCartPaise) return 0L
        val rawDiscount = when (offer.discountType.uppercase()) {
            "PERCENT" -> {
                val pct = offer.discountValue.coerceIn(0L, 90L)
                val computed = (subtotalPaise.toDouble() * pct / 100.0).roundToLong()
                if (offer.maxDiscountPaise > 0L) computed.coerceAtMost(offer.maxDiscountPaise) else computed
            }
            "FLAT_PAISE" -> offer.discountValue.coerceAtLeast(0L)
            else -> 0L
        }
        // Keep payable order total at least ₹1 (100 paise) so paymentIntent expectedAmountPaise > 0
        return rawDiscount.coerceAtMost((subtotalPaise - 100L).coerceAtLeast(0L))
    }

    fun validateCart(
        lines: List<CartLineDraft>,
        settings: OrderSettings,
        fulfilmentType: FulfilmentType,
        selectedZone: DeliveryZone?,
        selectedSlot: FulfilmentSlot?,
        customerName: String,
        customerMobile: String,
        deliveryAddress: String,
        nowMs: Long = System.currentTimeMillis(),
        minimumCartValuePaise: Long = 0L,
        discountPaise: Long = 0L
    ): ValidatedCartSummary {
        val errors = mutableListOf<String>()
        if (lines.isEmpty()) {
            errors += "Shopping cart cannot be empty."
        }
        if (customerName.trim().length < 2) {
            errors += "Customer full name is required."
        }
        val cleanMobile = customerMobile.filter { it.isDigit() }
        if (cleanMobile.length < 10) {
            errors += "Valid 10-digit customer mobile number is required."
        }

        val todayIso = todayIsoIst(nowMs)
        if (settings.holidayDatesIso.contains(todayIso)) {
            errors += "Store is closed today ($todayIso) per holiday calendar."
        }

        if (fulfilmentType == FulfilmentType.PICKUP && !settings.pickupEnabled) {
            errors += "Store Pickup is currently disabled by store settings."
        }
        if (fulfilmentType == FulfilmentType.DELIVERY) {
            if (!settings.deliveryEnabled) {
                errors += "Local delivery is currently disabled until configured by the Owner."
            } else {
                if (selectedZone == null || !selectedZone.active) {
                    errors += "Select an active local delivery zone."
                }
                if (deliveryAddress.trim().length < 8) {
                    errors += "Full local delivery address in Vastral / Ahmedabad is required."
                }
            }
        }

        if (selectedSlot != null) {
            if (!selectedSlot.active) {
                errors += "Selected time slot '${selectedSlot.windowLabel}' is no longer active."
            } else if (selectedSlot.fulfilmentTypeEnum != fulfilmentType) {
                errors += "Selected slot is for ${selectedSlot.fulfilmentTypeEnum.label}, not ${fulfilmentType.label}."
            } else if (selectedSlot.remainingCapacity <= 0) {
                errors += "Selected slot '${selectedSlot.windowLabel}' has reached maximum capacity."
            }
        }

        var subtotalPaise = 0L
        lines.forEach { line ->
            val p = line.product
            val opt = line.saleOption
            if (!p.active || p.publicationStatusEnum != PublicationStatus.PUBLISHED || p.websiteVisibilityEnum == WebsiteVisibility.HIDDEN) {
                errors += "${p.nameEn.ifBlank { p.canonicalName }} is not currently published for sale."
            }
            if (!opt.active) {
                errors += "${p.nameEn}: unit '${opt.optionName}' is inactive."
            }
            val unitPrice = effectiveOptionPricePaise(opt, nowMs)
            if (unitPrice <= 0L) {
                errors += "${p.nameEn}: selling price is not configured."
            }
            if (line.quantity < opt.minimumSaleQty - 1e-6) {
                errors += "${p.nameEn}: minimum quantity is ${opt.minimumSaleQty} × ${opt.optionName}."
            }
            if (opt.maximumSaleQty > 0.0 && line.quantity > opt.maximumSaleQty + 1e-6) {
                errors += "${p.nameEn}: maximum allowed per order is ${opt.maximumSaleQty} × ${opt.optionName}."
            }
            if (!isQuantityAlignedToStep(line.quantity, opt.quantityStep)) {
                errors += "${p.nameEn}: quantity must be in steps of ${opt.quantityStep}."
            }
            val baseRequired = line.quantity * opt.baseUnitConversion
            if (p.trackInventory && !p.allowBackorder && baseRequired > p.availableQuantity + 1e-6) {
                errors += "${p.nameEn}: requested $baseRequired ${p.baseStockUnit} exceeds available stock (${p.availableQuantity} ${p.baseStockUnit})."
            }
            subtotalPaise += computeLineTotalPaise(unitPrice, line.quantity)
        }

        if (minimumCartValuePaise > 0L && subtotalPaise < minimumCartValuePaise) {
            errors += "Minimum cart value is ${CurrencyMath.formatPaiseToInr(minimumCartValuePaise)}."
        }

        var deliveryFeePaise = 0L
        if (fulfilmentType == FulfilmentType.DELIVERY && settings.deliveryEnabled && selectedZone != null && selectedZone.active) {
            if (subtotalPaise < selectedZone.minOrderPaise) {
                errors += "Minimum order for ${selectedZone.zoneName} is ${CurrencyMath.formatPaiseToInr(selectedZone.minOrderPaise)}."
            }
            val freeThreshold = selectedZone.freeDeliveryThresholdPaise
            deliveryFeePaise = if (freeThreshold > 0L && subtotalPaise >= freeThreshold) {
                0L
            } else {
                selectedZone.deliveryFeePaise.coerceAtLeast(0L)
            }
        }

        val safeDiscount = discountPaise.coerceIn(0L, (subtotalPaise - 100L).coerceAtLeast(0L))

        val taxPaise = if (settings.gstTaxEnabled && settings.gstPercentBps > 0) {
            (((subtotalPaise - safeDiscount).coerceAtLeast(0L) + deliveryFeePaise).toDouble() * settings.gstPercentBps / 10_000.0).roundToLong()
        } else {
            0L
        }

        val grandTotal = (subtotalPaise - safeDiscount + deliveryFeePaise + taxPaise).coerceAtLeast(0L)

        return ValidatedCartSummary(
            lines = lines,
            subtotalPaise = subtotalPaise,
            deliveryFeePaise = deliveryFeePaise,
            discountPaise = safeDiscount,
            taxPaise = taxPaise,
            grandTotalPaise = grandTotal,
            validationErrors = errors
        )
    }

    fun buildReorderPreview(
        sourceOrder: OrderRecord,
        pastItems: List<OrderItemRecord>,
        liveProducts: List<CatalogProduct>,
        nowMs: Long = System.currentTimeMillis()
    ): ReorderPreviewResult {
        val byId = liveProducts.associateBy { it.id }
        val lines = pastItems.map { item ->
            val product = byId[item.productId]
            val publishedVisible = product != null &&
                product.active &&
                product.publicationStatusEnum == PublicationStatus.PUBLISHED &&
                product.websiteVisibilityEnum != WebsiteVisibility.HIDDEN
            val option = if (product != null) {
                product.saleOptions.firstOrNull { it.id == item.saleOptionId && it.active }
                    ?: product.saleOptions.firstOrNull { it.active }
            } else null

            when {
                !publishedVisible || option == null -> {
                    ReorderCandidateLine(
                        originalItem = item,
                        liveProduct = product,
                        liveSaleOption = option,
                        status = ReorderCandidateStatus.UNAVAILABLE,
                        oldUnitPricePaise = item.unitPricePaiseSnapshot,
                        currentUnitPricePaise = 0L,
                        quantity = item.quantityRequested,
                        reason = "Item or pack option is currently unavailable."
                    )
                }
                else -> {
                    val livePrice = effectiveOptionPricePaise(option, nowMs)
                    val qty = item.quantityRequested.coerceAtLeast(option.minimumSaleQty)
                    val baseNeeded = qty * option.baseUnitConversion
                    val outOfStock = product!!.trackInventory && !product.allowBackorder && baseNeeded > product.availableQuantity + 1e-6
                    when {
                        livePrice <= 0L -> ReorderCandidateLine(
                            originalItem = item,
                            liveProduct = product,
                            liveSaleOption = option,
                            status = ReorderCandidateStatus.UNAVAILABLE,
                            oldUnitPricePaise = item.unitPricePaiseSnapshot,
                            currentUnitPricePaise = 0L,
                            quantity = qty,
                            reason = "Price currently unset."
                        )
                        outOfStock -> ReorderCandidateLine(
                            originalItem = item,
                            liveProduct = product,
                            liveSaleOption = option,
                            status = ReorderCandidateStatus.OUT_OF_STOCK,
                            oldUnitPricePaise = item.unitPricePaiseSnapshot,
                            currentUnitPricePaise = livePrice,
                            quantity = qty,
                            reason = "Insufficient stock (avail: ${product.availableQuantity} ${product.baseStockUnit})."
                        )
                        livePrice != item.unitPricePaiseSnapshot -> ReorderCandidateLine(
                            originalItem = item,
                            liveProduct = product,
                            liveSaleOption = option,
                            status = ReorderCandidateStatus.PRICE_CHANGED,
                            oldUnitPricePaise = item.unitPricePaiseSnapshot,
                            currentUnitPricePaise = livePrice,
                            quantity = qty,
                            reason = "Price updated from ${formatOrderAmountInr(item.unitPricePaiseSnapshot)} to ${formatOrderAmountInr(livePrice)}."
                        )
                        else -> ReorderCandidateLine(
                            originalItem = item,
                            liveProduct = product,
                            liveSaleOption = option,
                            status = ReorderCandidateStatus.AVAILABLE,
                            oldUnitPricePaise = item.unitPricePaiseSnapshot,
                            currentUnitPricePaise = livePrice,
                            quantity = qty
                        )
                    }
                }
            }
        }
        return ReorderPreviewResult(
            sourceOrder = sourceOrder,
            lines = lines,
            addableCount = lines.count { it.status == ReorderCandidateStatus.AVAILABLE || it.status == ReorderCandidateStatus.PRICE_CHANGED },
            priceChangedCount = lines.count { it.status == ReorderCandidateStatus.PRICE_CHANGED },
            unavailableCount = lines.count { it.status == ReorderCandidateStatus.OUT_OF_STOCK || it.status == ReorderCandidateStatus.UNAVAILABLE }
        )
    }
}

object OrderStateMachine {

    fun canTransition(
        currentOrderStatus: OrderStatus,
        currentPaymentStatus: OrderPaymentStatus,
        targetOrderStatus: OrderStatus,
        fulfilmentType: FulfilmentType,
        hasPendingApproval: Boolean,
        balanceDuePaise: Long
    ): Result<Unit> {
        if (currentOrderStatus == targetOrderStatus) {
            return Result.failure(IllegalStateException("Order is already in ${targetOrderStatus.label}."))
        }
        if (currentOrderStatus.isTerminal && targetOrderStatus != OrderStatus.REFUND_PENDING && targetOrderStatus != OrderStatus.REFUNDED) {
            return Result.failure(IllegalStateException("Terminal order status ${currentOrderStatus.label} cannot transition to ${targetOrderStatus.label}."))
        }
        if (targetOrderStatus.requiresVerifiedPayment && currentPaymentStatus != OrderPaymentStatus.VERIFIED) {
            return Result.failure(
                IllegalStateException(
                    "Strict payment separation: order cannot enter ${targetOrderStatus.label} until merchant-side payment verification confirms VERIFIED status."
                )
            )
        }
        if (targetOrderStatus == OrderStatus.READY_FOR_PICKUP && fulfilmentType != FulfilmentType.PICKUP) {
            return Result.failure(IllegalStateException("Delivery orders cannot be marked Ready for Pickup."))
        }
        if (targetOrderStatus == OrderStatus.OUT_FOR_DELIVERY && fulfilmentType != FulfilmentType.DELIVERY) {
            return Result.failure(IllegalStateException("Pickup orders cannot be marked Out for Delivery."))
        }
        if (targetOrderStatus in listOf(OrderStatus.PACKING, OrderStatus.READY_FOR_PICKUP, OrderStatus.OUT_FOR_DELIVERY, OrderStatus.COMPLETED)) {
            if (hasPendingApproval) {
                return Result.failure(IllegalStateException("Resolve pending customer substitution/adjustment approval before finishing packing or dispatch."))
            }
            if (balanceDuePaise > 0L) {
                return Result.failure(IllegalStateException("Verify additional balance payment (${CurrencyMath.formatPaiseToInr(balanceDuePaise)}) before completing order."))
            }
        }

        val allowed: Set<OrderStatus> = when (currentOrderStatus) {
            OrderStatus.DRAFT -> setOf(OrderStatus.PENDING_PAYMENT, OrderStatus.CANCELLED)
            OrderStatus.PENDING_PAYMENT -> setOf(
                OrderStatus.PAYMENT_REVIEW, OrderStatus.PAYMENT_VERIFIED, OrderStatus.CONFIRMED,
                OrderStatus.ON_HOLD, OrderStatus.CANCELLED
            )
            OrderStatus.PAYMENT_REVIEW -> setOf(
                OrderStatus.PENDING_PAYMENT, OrderStatus.PAYMENT_VERIFIED, OrderStatus.CONFIRMED,
                OrderStatus.ON_HOLD, OrderStatus.CANCELLED
            )
            OrderStatus.PAYMENT_VERIFIED -> setOf(
                OrderStatus.CONFIRMED, OrderStatus.ACCEPTED, OrderStatus.PREPARING,
                OrderStatus.ON_HOLD, OrderStatus.CANCELLATION_REQUESTED, OrderStatus.CANCELLED, OrderStatus.REFUND_PENDING
            )
            OrderStatus.CONFIRMED -> setOf(
                OrderStatus.ACCEPTED, OrderStatus.PREPARING, OrderStatus.ON_HOLD,
                OrderStatus.CANCELLATION_REQUESTED, OrderStatus.CANCELLED, OrderStatus.REFUND_PENDING
            )
            OrderStatus.ACCEPTED -> setOf(
                OrderStatus.PREPARING, OrderStatus.PACKING, OrderStatus.ON_HOLD,
                OrderStatus.CANCELLATION_REQUESTED, OrderStatus.CANCELLED, OrderStatus.REFUND_PENDING
            )
            OrderStatus.PREPARING -> setOf(
                OrderStatus.PACKING, OrderStatus.READY_FOR_PICKUP, OrderStatus.OUT_FOR_DELIVERY,
                OrderStatus.ON_HOLD, OrderStatus.CANCELLATION_REQUESTED, OrderStatus.CANCELLED, OrderStatus.REFUND_PENDING
            )
            OrderStatus.PACKING -> setOf(
                OrderStatus.READY_FOR_PICKUP, OrderStatus.OUT_FOR_DELIVERY,
                OrderStatus.ON_HOLD, OrderStatus.CANCELLATION_REQUESTED, OrderStatus.CANCELLED, OrderStatus.REFUND_PENDING
            )
            OrderStatus.READY_FOR_PICKUP -> setOf(OrderStatus.COMPLETED, OrderStatus.ON_HOLD, OrderStatus.CANCELLED, OrderStatus.REFUND_PENDING)
            OrderStatus.OUT_FOR_DELIVERY -> setOf(OrderStatus.COMPLETED, OrderStatus.DELIVERY_FAILED, OrderStatus.ON_HOLD, OrderStatus.REFUND_PENDING)
            OrderStatus.DELIVERY_FAILED -> setOf(OrderStatus.OUT_FOR_DELIVERY, OrderStatus.READY_FOR_PICKUP, OrderStatus.CANCELLED, OrderStatus.REFUND_PENDING)
            OrderStatus.ON_HOLD -> setOf(
                OrderStatus.PENDING_PAYMENT, OrderStatus.PAYMENT_REVIEW, OrderStatus.PAYMENT_VERIFIED,
                OrderStatus.CONFIRMED, OrderStatus.ACCEPTED, OrderStatus.PREPARING,
                OrderStatus.CANCELLED, OrderStatus.REFUND_PENDING
            )
            OrderStatus.CANCELLATION_REQUESTED -> setOf(OrderStatus.CANCELLED, OrderStatus.REFUND_PENDING, OrderStatus.ACCEPTED, OrderStatus.PREPARING)
            OrderStatus.CANCELLED -> setOf(OrderStatus.REFUND_PENDING, OrderStatus.REFUNDED)
            OrderStatus.REFUND_PENDING -> setOf(OrderStatus.REFUNDED)
            OrderStatus.COMPLETED -> setOf(OrderStatus.REFUND_PENDING)
            OrderStatus.REFUNDED -> emptySet()
        }

        return if (targetOrderStatus in allowed) {
            Result.success(Unit)
        } else {
            Result.failure(
                IllegalStateException("Invalid transition from ${currentOrderStatus.label} to ${targetOrderStatus.label}.")
            )
        }
    }
}

object OrderAnalyticsEngine {

    fun computeMetrics(
        orders: List<OrderRecord>,
        reservations: List<OrderReservationRecord>,
        refunds: List<RefundRequestRecord>,
        nowMs: Long = System.currentTimeMillis()
    ): OrderDashboardMetrics {
        val todayIso = OrderValidationEngine.todayIsoIst(nowMs)
        val tzFmt = SimpleDateFormat("yyyy-MM-dd", Locale.ENGLISH).apply {
            timeZone = OrderValidationEngine.istTimeZone()
        }

        val todayOrders = orders.count { order ->
            val createdMs = order.createdAt?.toDate()?.time ?: return@count false
            tzFmt.format(Date(createdMs)) == todayIso
        }

        val verifiedPaidTotal = orders
            .filter { it.paymentStatusEnum == OrderPaymentStatus.VERIFIED || it.paymentStatusEnum == OrderPaymentStatus.REFUND_PENDING || it.paymentStatusEnum == OrderPaymentStatus.REFUNDED }
            .sumOf { it.verifiedPaidPaise }

        val pendingVerificationTotal = orders
            .filter {
                it.paymentStatusEnum in listOf(
                    OrderPaymentStatus.PENDING,
                    OrderPaymentStatus.AWAITING_EVIDENCE,
                    OrderPaymentStatus.PAYMENT_REVIEW
                ) && !it.orderStatusEnum.isTerminal
            }
            .sumOf { it.grandTotalPaise }

        val refundedTotal = refunds
            .filter { it.refundStatusEnum == RefundStatus.REFUNDED }
            .sumOf { it.refundAmountPaise }

        val grossVolume = orders
            .filter { it.orderStatusEnum != OrderStatus.CANCELLED }
            .sumOf { it.grandTotalPaise }

        return OrderDashboardMetrics(
            totalOrders = orders.size,
            todayOrders = todayOrders,
            pendingPaymentOrders = orders.count { it.orderStatusEnum == OrderStatus.PENDING_PAYMENT },
            paymentReviewOrders = orders.count { it.orderStatusEnum == OrderStatus.PAYMENT_REVIEW },
            awaitingAcceptanceOrders = orders.count { it.orderStatusEnum in listOf(OrderStatus.PAYMENT_VERIFIED, OrderStatus.CONFIRMED) },
            preparingOrders = orders.count { it.orderStatusEnum in listOf(OrderStatus.ACCEPTED, OrderStatus.PREPARING, OrderStatus.PACKING) },
            readyOrOutOrders = orders.count { it.orderStatusEnum in listOf(OrderStatus.READY_FOR_PICKUP, OrderStatus.OUT_FOR_DELIVERY) },
            completedOrders = orders.count { it.orderStatusEnum == OrderStatus.COMPLETED },
            cancelledOrders = orders.count { it.orderStatusEnum in listOf(OrderStatus.CANCELLED, OrderStatus.CANCELLATION_REQUESTED) },
            approvalNeededOrders = orders.count { it.hasPendingCustomerApproval },
            activeReservationsCount = reservations.count {
                it.statusEnum in listOf(
                    ReservationStatus.ACTIVE,
                    ReservationStatus.PAYMENT_PENDING,
                    ReservationStatus.EVIDENCE_SUBMITTED,
                    ReservationStatus.PAYMENT_REVIEW
                )
            },
            openRefundsCount = refunds.count {
                it.refundStatusEnum in listOf(
                    RefundStatus.REQUESTED,
                    RefundStatus.UNDER_REVIEW,
                    RefundStatus.APPROVED,
                    RefundStatus.REFUND_PROCESSING
                )
            },
            grossOrderVolumePaise = grossVolume,
            verifiedCollectedPaise = verifiedPaidTotal,
            pendingVerificationPaise = pendingVerificationTotal,
            refundedPaise = refundedTotal,
            netVerifiedRevenuePaise = (verifiedPaidTotal - refundedTotal).coerceAtLeast(0L)
        )
    }
}
