package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class FulfilmentType(val wireValue: String, val label: String) {
    PICKUP("PICKUP", "Store Pickup"),
    DELIVERY("DELIVERY", "Local Delivery");

    companion object {
        fun fromWire(raw: String?): FulfilmentType =
            entries.firstOrNull { it.wireValue == raw } ?: PICKUP
    }
}

enum class OrderStatus(
    val wireValue: String,
    val label: String,
    val requiresVerifiedPayment: Boolean
) {
    DRAFT("DRAFT", "Draft", false),
    PENDING_PAYMENT("PENDING_PAYMENT", "Pending Payment", false),
    PAYMENT_REVIEW("PAYMENT_REVIEW", "Payment Review", false),
    PAYMENT_VERIFIED("PAYMENT_VERIFIED", "Payment Verified (Awaiting Accept)", true),
    CONFIRMED("CONFIRMED", "Confirmed", true),
    ACCEPTED("ACCEPTED", "Accepted by Store", true),
    PREPARING("PREPARING", "Preparing / Picking", true),
    PACKING("PACKING", "Packing", true),
    READY_FOR_PICKUP("READY_FOR_PICKUP", "Ready for Pickup", true),
    OUT_FOR_DELIVERY("OUT_FOR_DELIVERY", "Out for Delivery", true),
    COMPLETED("COMPLETED", "Completed", true),
    ON_HOLD("ON_HOLD", "On Hold", false),
    CANCELLATION_REQUESTED("CANCELLATION_REQUESTED", "Cancellation Requested", false),
    CANCELLED("CANCELLED", "Cancelled", false),
    DELIVERY_FAILED("DELIVERY_FAILED", "Delivery Failed", true),
    REFUND_PENDING("REFUND_PENDING", "Refund Pending", false),
    REFUNDED("REFUNDED", "Refunded", false);

    val isTerminal: Boolean
        get() = this == COMPLETED || this == CANCELLED || this == REFUNDED

    companion object {
        fun fromWire(raw: String?): OrderStatus =
            entries.firstOrNull { it.wireValue == raw } ?: PENDING_PAYMENT
    }
}

enum class OrderPaymentStatus(val wireValue: String, val label: String) {
    PENDING("PENDING", "Payment Pending"),
    AWAITING_EVIDENCE("AWAITING_EVIDENCE", "Awaiting UPI Screenshot"),
    PAYMENT_REVIEW("PAYMENT_REVIEW", "Under Verification"),
    VERIFIED("VERIFIED", "Merchant Verified Paid"),
    REJECTED("REJECTED", "Payment Rejected"),
    EXPIRED("EXPIRED", "Payment Expired"),
    REFUND_PENDING("REFUND_PENDING", "Refund Pending"),
    REFUNDED("REFUNDED", "Refunded");

    companion object {
        fun fromWire(raw: String?): OrderPaymentStatus =
            entries.firstOrNull { it.wireValue == raw } ?: PENDING
    }
}

enum class ReservationStatus(val wireValue: String, val label: String) {
    ACTIVE("ACTIVE", "Active Hold"),
    PAYMENT_PENDING("PAYMENT_PENDING", "Awaiting Payment"),
    EVIDENCE_SUBMITTED("EVIDENCE_SUBMITTED", "Evidence Submitted"),
    PAYMENT_REVIEW("PAYMENT_REVIEW", "In Payment Review"),
    COMMITTED("COMMITTED", "Committed to Order"),
    RELEASED("RELEASED", "Released"),
    EXPIRED("EXPIRED", "Expired"),
    ON_HOLD("ON_HOLD", "On Hold");

    companion object {
        fun fromWire(raw: String?): ReservationStatus =
            entries.firstOrNull { it.wireValue == raw } ?: ACTIVE
    }
}

enum class PickingItemStatus(val wireValue: String, val label: String) {
    NOT_STARTED("NOT_STARTED", "Not Started"),
    PICKING("PICKING", "Picking"),
    PICKED("PICKED", "Picked"),
    UNAVAILABLE("UNAVAILABLE", "Unavailable"),
    SUBSTITUTION_REQUESTED("SUBSTITUTION_REQUESTED", "Substitution Proposed"),
    CUSTOMER_APPROVAL_PENDING("CUSTOMER_APPROVAL_PENDING", "Awaiting Customer Consent"),
    PACKED("PACKED", "Packed");

    companion object {
        fun fromWire(raw: String?): PickingItemStatus =
            entries.firstOrNull { it.wireValue == raw } ?: NOT_STARTED
    }
}

enum class CustomerApprovalStatus(val wireValue: String, val label: String) {
    PENDING("PENDING", "Pending Customer Approval"),
    APPROVED("APPROVED", "Approved by Customer"),
    REJECTED("REJECTED", "Rejected by Customer"),
    NOT_REQUIRED("NOT_REQUIRED", "No Approval Needed");

    companion object {
        fun fromWire(raw: String?): CustomerApprovalStatus =
            entries.firstOrNull { it.wireValue == raw } ?: PENDING
    }
}

enum class RefundStatus(val wireValue: String, val label: String) {
    REQUESTED("REQUESTED", "Requested"),
    UNDER_REVIEW("UNDER_REVIEW", "Under Review"),
    APPROVED("APPROVED", "Approved"),
    REFUND_PROCESSING("REFUND_PROCESSING", "Refund Processing"),
    REFUNDED("REFUNDED", "Refunded"),
    REJECTED("REJECTED", "Rejected");

    companion object {
        fun fromWire(raw: String?): RefundStatus =
            entries.firstOrNull { it.wireValue == raw } ?: REQUESTED
    }
}

enum class OrderQueueTab(val label: String) {
    ALL("All"),
    PENDING_PAYMENT("New / Unpaid"),
    PAYMENT_REVIEW("Pay Verify Pending"),
    TO_ACCEPT("Payment Verified"),
    PREPARING("Preparing"),
    READY_OR_DISPATCHED("Ready"),
    APPROVAL_NEEDED("Customer Requests"),
    COMPLETED("Completed"),
    CANCELLED("Cancelled"),
    REFUNDS("Refunds")
}

enum class NotificationLang(val wireValue: String, val label: String) {
    EN("en", "English"),
    GU("gu", "ગુજરાતી"),
    HI("hi", "हिन्दी");

    companion object {
        fun fromWire(raw: String?): NotificationLang =
            entries.firstOrNull { it.wireValue == raw } ?: EN
    }
}

@Keep
@IgnoreExtraProperties
data class OrderSettings(
    @DocumentId val id: String = "primary",
    val businessId: String = "",
    val pickupEnabled: Boolean = true,
    val deliveryEnabled: Boolean = false,
    val autoConfirmAfterVerifiedPayment: Boolean = false,
    val reservationTimeoutMinutes: Int = 30,
    val gstTaxEnabled: Boolean = false,
    val gstPercentBps: Int = 0, // e.g. 500 = 5.00% only when enabled by Owner
    val gstin: String = "",
    val storeHoursSummary: String = "07:00 AM – 09:00 PM IST",
    val holidayDatesIso: List<String> = emptyList(),
    val allowCancellationBeforePrep: Boolean = true,
    val allowSubstitutions: Boolean = true,
    val allowWeightAdjustments: Boolean = true,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class DeliveryZone(
    @DocumentId val id: String = "",
    val businessId: String = "",
    val zoneName: String = "",
    val areaSummary: String = "",
    val minOrderPaise: Long = 0L,
    val deliveryFeePaise: Long = 0L,
    val freeDeliveryThresholdPaise: Long = 0L,
    val estimatedWindowMinutes: Int = 60,
    val active: Boolean = false,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FulfilmentSlot(
    @DocumentId val id: String = "",
    val businessId: String = "",
    val fulfilmentType: String = FulfilmentType.PICKUP.wireValue,
    val dateIso: String = "",
    val windowLabel: String = "",
    val maxOrders: Int = 25,
    val reservedOrders: Int = 0,
    val active: Boolean = true,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val fulfilmentTypeEnum: FulfilmentType get() = FulfilmentType.fromWire(fulfilmentType)
    val remainingCapacity: Int get() = (maxOrders - reservedOrders).coerceAtLeast(0)
}

@Keep
@IgnoreExtraProperties
data class CustomerRecord(
    @DocumentId val id: String = "",
    val businessId: String = "",
    val userId: String = "",
    val fullName: String = "",
    val mobile: String = "",
    val email: String = "",
    val savedAddresses: List<String> = emptyList(),
    val defaultAddress: String = "",
    val totalOrders: Int = 0,
    val verifiedOrdersCount: Int = 0,
    val lifetimeVerifiedSpendPaise: Long = 0L,
    val notes: String = "",
    val lastOrderAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class OrderRecord(
    @DocumentId val id: String = "",
    val businessId: String = "",
    val orderNumber: String = "",
    val idempotencyKey: String = "",
    val customerId: String = "",
    val customerUserId: String = "",
    val customerName: String = "",
    val customerMobile: String = "",
    val customerEmail: String = "",
    val deliveryAddress: String = "",
    val deliveryLandmark: String = "",
    val deliveryZoneId: String = "",
    val deliveryZoneName: String = "",
    val fulfilmentType: String = FulfilmentType.PICKUP.wireValue,
    val slotId: String = "",
    val slotDateIso: String = "",
    val slotWindowLabel: String = "",
    val orderStatus: String = OrderStatus.PENDING_PAYMENT.wireValue,
    val paymentStatus: String = OrderPaymentStatus.AWAITING_EVIDENCE.wireValue,
    val paymentIntentId: String = "",
    val verifiedTransactionRef: String = "",
    val publicTrackingTokenHash: String = "",
    val trackingLast4Pin: String = "",
    val subtotalPaise: Long = 0L,
    val deliveryFeePaise: Long = 0L,
    val discountPaise: Long = 0L,
    val taxPaise: Long = 0L,
    val grandTotalPaise: Long = 0L,
    val verifiedPaidPaise: Long = 0L,
    val balanceDuePaise: Long = 0L,
    val currency: String = "INR",
    val customerNotes: String = "",
    val internalStaffNotes: String = "",
    val clarificationRequestNote: String = "",
    val rejectionReason: String = "",
    val assignedStaffId: String = "",
    val assignedStaffName: String = "",
    val deliveryAgentName: String = "",
    val deliveryAgentMobile: String = "",
    val hasPendingCustomerApproval: Boolean = false,
    val inventoryCommitted: Boolean = false,
    val version: Long = 1L,
    val createdBy: String = "",
    val updatedBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val orderStatusEnum: OrderStatus get() = OrderStatus.fromWire(orderStatus)
    val paymentStatusEnum: OrderPaymentStatus get() = OrderPaymentStatus.fromWire(paymentStatus)
    val fulfilmentTypeEnum: FulfilmentType get() = FulfilmentType.fromWire(fulfilmentType)
}

@Keep
@IgnoreExtraProperties
data class OrderItemRecord(
    @DocumentId val id: String = "",
    val businessId: String = "",
    val orderId: String = "",
    val productId: String = "",
    val sku: String = "",
    val saleOptionId: String = "",
    val optionName: String = "",
    val unitCode: String = "kg",
    val baseUnitConversion: Double = 1.0,
    val nameEn: String = "",
    val nameGu: String = "",
    val nameHi: String = "",
    val imageDataUri: String = "",
    val unitPricePaiseSnapshot: Long = 0L,
    val quantityRequested: Double = 1.0,
    val quantityPicked: Double = 0.0,
    val baseStockReserved: Double = 0.0,
    val lineTotalPaise: Long = 0L,
    val adjustedLineTotalPaise: Long = 0L,
    val pickingStatus: String = PickingItemStatus.NOT_STARTED.wireValue,
    val staffNote: String = "",
    val substitutedWithProductId: String = "",
    val substitutedWithName: String = ""
) {
    val pickingStatusEnum: PickingItemStatus get() = PickingItemStatus.fromWire(pickingStatus)
}

@Keep
@IgnoreExtraProperties
data class OrderAdjustmentRecord(
    @DocumentId val id: String = "",
    val businessId: String = "",
    val orderId: String = "",
    val orderItemId: String = "",
    val productName: String = "",
    val requestedQty: Double = 0.0,
    val pickedQty: Double = 0.0,
    val deltaAmountPaise: Long = 0L,
    val reason: String = "",
    val requiresCustomerApproval: Boolean = false,
    val customerApprovalStatus: String = CustomerApprovalStatus.NOT_REQUIRED.wireValue,
    val additionalPaymentIntentId: String = "",
    val createdBy: String = "",
    val createdByName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    val approvalStatusEnum: CustomerApprovalStatus get() = CustomerApprovalStatus.fromWire(customerApprovalStatus)
}

@Keep
@IgnoreExtraProperties
data class OrderSubstitutionRecord(
    @DocumentId val id: String = "",
    val businessId: String = "",
    val orderId: String = "",
    val orderItemId: String = "",
    val originalProductId: String = "",
    val originalProductName: String = "",
    val originalAmountPaise: Long = 0L,
    val substituteProductId: String = "",
    val substituteSaleOptionId: String = "",
    val substituteOptionName: String = "",
    val substituteNameEn: String = "",
    val substituteNameGu: String = "",
    val substituteQty: Double = 1.0,
    val substituteUnitPricePaise: Long = 0L,
    val substituteAmountPaise: Long = 0L,
    val priceDifferencePaise: Long = 0L,
    val reason: String = "",
    val customerApprovalStatus: String = CustomerApprovalStatus.PENDING.wireValue,
    val additionalPaymentIntentId: String = "",
    val proposedBy: String = "",
    val proposedByName: String = "",
    val respondedAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    val approvalStatusEnum: CustomerApprovalStatus get() = CustomerApprovalStatus.fromWire(customerApprovalStatus)
}

@Keep
@IgnoreExtraProperties
data class OrderEventRecord(
    @DocumentId val id: String = "",
    val businessId: String = "",
    val orderId: String = "",
    val orderNumber: String = "",
    val previousOrderStatus: String = "",
    val newOrderStatus: String = "",
    val previousPaymentStatus: String = "",
    val newPaymentStatus: String = "",
    val action: String = "",
    val detail: String = "",
    val actorUserId: String = "",
    val actorName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class OrderNotificationRecord(
    @DocumentId val id: String = "",
    val businessId: String = "",
    val orderId: String = "",
    val orderNumber: String = "",
    val eventType: String = "",
    val language: String = NotificationLang.EN.wireValue,
    val title: String = "",
    val messageText: String = "",
    val recipientMobile: String = "",
    val dedupKey: String = "",
    val deliveryChannelStatus: String = "IN_APP_LOGGED",
    val sentVia: String = "IN_APP_LOGGED",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class OrderReservationRecord(
    @DocumentId val id: String = "",
    val businessId: String = "",
    val orderId: String = "",
    val orderNumber: String = "",
    val status: String = ReservationStatus.ACTIVE.wireValue,
    val expiresAtMs: Long = 0L,
    val items: List<Map<String, Any?>> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val statusEnum: ReservationStatus get() = ReservationStatus.fromWire(status)
}

@Keep
@IgnoreExtraProperties
data class RefundRequestRecord(
    @DocumentId val id: String = "",
    val businessId: String = "",
    val orderId: String = "",
    val orderNumber: String = "",
    val customerId: String = "",
    val customerName: String = "",
    val customerMobile: String = "",
    val refundAmountPaise: Long = 0L,
    val reason: String = "",
    val refundStatus: String = RefundStatus.REQUESTED.wireValue,
    val refundMethod: String = "UPI_MANUAL_TRANSFER",
    val outgoingRefundReference: String = "",
    val merchantNotes: String = "",
    val requestedBy: String = "",
    val requestedByName: String = "",
    val processedBy: String = "",
    val processedByName: String = "",
    val refundedAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val refundStatusEnum: RefundStatus get() = RefundStatus.fromWire(refundStatus)
}

data class CartLineDraft(
    val product: CatalogProduct,
    val saleOption: SaleOption,
    val quantity: Double
)

data class ValidatedCartSummary(
    val lines: List<CartLineDraft> = emptyList(),
    val subtotalPaise: Long = 0L,
    val deliveryFeePaise: Long = 0L,
    val discountPaise: Long = 0L,
    val taxPaise: Long = 0L,
    val grandTotalPaise: Long = 0L,
    val validationErrors: List<String> = emptyList()
) {
    val isValid: Boolean get() = lines.isNotEmpty() && validationErrors.isEmpty()
}

data class OrderQueueFilter(
    val tab: OrderQueueTab = OrderQueueTab.ALL,
    val query: String = "",
    val fulfilmentType: FulfilmentType? = null,
    val paymentStatus: OrderPaymentStatus? = null,
    val slotDateIso: String? = null
)

data class OrderDashboardMetrics(
    val totalOrders: Int = 0,
    val todayOrders: Int = 0,
    val pendingPaymentOrders: Int = 0,
    val paymentReviewOrders: Int = 0,
    val awaitingAcceptanceOrders: Int = 0,
    val preparingOrders: Int = 0,
    val readyOrOutOrders: Int = 0,
    val completedOrders: Int = 0,
    val cancelledOrders: Int = 0,
    val approvalNeededOrders: Int = 0,
    val activeReservationsCount: Int = 0,
    val openRefundsCount: Int = 0,
    val grossOrderVolumePaise: Long = 0L,
    val verifiedCollectedPaise: Long = 0L,
    val pendingVerificationPaise: Long = 0L,
    val refundedPaise: Long = 0L,
    val netVerifiedRevenuePaise: Long = 0L
)

data class OrderWorkspaceState(
    val settings: OrderSettings = OrderSettings(),
    val deliveryZones: List<DeliveryZone> = emptyList(),
    val fulfilmentSlots: List<FulfilmentSlot> = emptyList(),
    val customers: List<CustomerRecord> = emptyList(),
    val orders: List<OrderRecord> = emptyList(),
    val reservations: List<OrderReservationRecord> = emptyList(),
    val refundRequests: List<RefundRequestRecord> = emptyList(),
    val selectedOrderItems: List<OrderItemRecord> = emptyList(),
    val selectedOrderAdjustments: List<OrderAdjustmentRecord> = emptyList(),
    val selectedOrderSubstitutions: List<OrderSubstitutionRecord> = emptyList(),
    val selectedOrderEvents: List<OrderEventRecord> = emptyList(),
    val selectedOrderNotifications: List<OrderNotificationRecord> = emptyList(),
    val isLoading: Boolean = true,
    val errorMessage: String? = null
)
