package com.example

import com.example.data.model.CartLineDraft
import com.example.data.model.CatalogProduct
import com.example.data.model.DeliveryZone
import com.example.data.model.FulfilmentSlot
import com.example.data.model.FulfilmentType
import com.example.data.model.NotificationLang
import com.example.data.model.OrderPaymentStatus
import com.example.data.model.OrderRecord
import com.example.data.model.OrderReservationRecord
import com.example.data.model.OrderSettings
import com.example.data.model.OrderStatus
import com.example.data.model.PublicationStatus
import com.example.data.model.RefundRequestRecord
import com.example.data.model.RefundStatus
import com.example.data.model.ReservationStatus
import com.example.data.model.SaleOption
import com.example.data.model.WebsiteVisibility
import com.example.util.NotificationTemplateEngine
import com.example.util.OrderAnalyticsEngine
import com.example.util.OrderStateMachine
import com.example.util.OrderValidationEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase3OrderEngineTest {

    private fun sampleTomato(
        pricePaise: Long = 4000L,
        promoPaise: Long = 0L,
        availableQty: Double = 20.0,
        published: Boolean = true,
        visible: WebsiteVisibility = WebsiteVisibility.VISIBLE
    ): CatalogProduct {
        return CatalogProduct(
            id = "prod_tomato",
            businessId = "biz_1",
            sku = "BV-VEG-001",
            nameEn = "Desi Tomato",
            nameGu = "દેશી ટામેટા",
            nameHi = "देसी टमाटर",
            active = true,
            publicationStatus = if (published) PublicationStatus.PUBLISHED.wireValue else PublicationStatus.DRAFT.wireValue,
            websiteVisibility = visible.wireValue,
            trackInventory = true,
            availableQuantity = availableQty,
            onHandQuantity = availableQty,
            baseStockUnit = "kg",
            saleOptions = listOf(
                SaleOption(
                    id = "opt_500g",
                    optionName = "500 g",
                    unitCode = "g",
                    baseUnitConversion = 0.5,
                    sellingPricePaise = pricePaise,
                    promoPricePaise = promoPaise,
                    minimumSaleQty = 1.0,
                    maximumSaleQty = 10.0,
                    quantityStep = 1.0,
                    active = true
                )
            )
        )
    }

    @Test
    fun `cart validation rejects empty cart, draft or hidden items, zero price, and overselling`() {
        val settings = OrderSettings(pickupEnabled = true, deliveryEnabled = false, gstTaxEnabled = false)
        val slot = FulfilmentSlot(
            id = "slot_1",
            fulfilmentType = FulfilmentType.PICKUP.wireValue,
            dateIso = "2026-12-29",
            windowLabel = "05:00 PM - 08:00 PM",
            maxOrders = 20,
            reservedOrders = 2,
            active = true
        )

        val empty = OrderValidationEngine.validateCart(
            lines = emptyList(),
            settings = settings,
            fulfilmentType = FulfilmentType.PICKUP,
            selectedZone = null,
            selectedSlot = slot,
            customerName = "Kiranbhai",
            customerMobile = "9876543210",
            deliveryAddress = ""
        )
        assertFalse(empty.isValid)
        assertTrue(empty.validationErrors.any { it.contains("empty", ignoreCase = true) })

        val draftProduct = sampleTomato(published = false)
        val draftRes = OrderValidationEngine.validateCart(
            lines = listOf(CartLineDraft(draftProduct, draftProduct.saleOptions.first(), 2.0)),
            settings = settings,
            fulfilmentType = FulfilmentType.PICKUP,
            selectedZone = null,
            selectedSlot = slot,
            customerName = "Kiranbhai",
            customerMobile = "9876543210",
            deliveryAddress = ""
        )
        assertFalse(draftRes.isValid)
        assertTrue(draftRes.validationErrors.any { it.contains("not currently published") })

        val zeroPriceProduct = sampleTomato(pricePaise = 0L)
        val zeroPriceRes = OrderValidationEngine.validateCart(
            lines = listOf(CartLineDraft(zeroPriceProduct, zeroPriceProduct.saleOptions.first(), 1.0)),
            settings = settings,
            fulfilmentType = FulfilmentType.PICKUP,
            selectedZone = null,
            selectedSlot = slot,
            customerName = "Kiranbhai",
            customerMobile = "9876543210",
            deliveryAddress = ""
        )
        assertFalse(zeroPriceRes.isValid)
        assertTrue(zeroPriceRes.validationErrors.any { it.contains("selling price") })

        val lowStockProduct = sampleTomato(availableQty = 1.0)
        val oversellRes = OrderValidationEngine.validateCart(
            lines = listOf(CartLineDraft(lowStockProduct, lowStockProduct.saleOptions.first(), 4.0)), // 4 * 0.5kg = 2.0kg > 1.0kg
            settings = settings,
            fulfilmentType = FulfilmentType.PICKUP,
            selectedZone = null,
            selectedSlot = slot,
            customerName = "Kiranbhai",
            customerMobile = "9876543210",
            deliveryAddress = ""
        )
        assertFalse(oversellRes.isValid)
        assertTrue(oversellRes.validationErrors.any { it.contains("exceeds available stock") })
    }

    @Test
    fun `cart validation enforces pickup default, owner-configured delivery fee and optional GST`() {
        val product = sampleTomato(pricePaise = 4000L, promoPaise = 3500L, availableQty = 50.0)
        val opt = product.saleOptions.first()
        val line = CartLineDraft(product, opt, 4.0) // 4 * ₹35 = ₹140 (14000 paise)

        // Delivery disabled by default
        val defaultSettings = OrderSettings(pickupEnabled = true, deliveryEnabled = false, gstTaxEnabled = false)
        val pickupSlot = FulfilmentSlot(
            id = "s1",
            fulfilmentType = FulfilmentType.PICKUP.wireValue,
            dateIso = "2026-12-29",
            windowLabel = "Morning",
            maxOrders = 10,
            reservedOrders = 1,
            active = true
        )
        val pickupValid = OrderValidationEngine.validateCart(
            lines = listOf(line),
            settings = defaultSettings,
            fulfilmentType = FulfilmentType.PICKUP,
            selectedZone = null,
            selectedSlot = pickupSlot,
            customerName = "Ramesh",
            customerMobile = "9408802999",
            deliveryAddress = ""
        )
        assertTrue(pickupValid.isValid)
        assertEquals(14000L, pickupValid.subtotalPaise)
        assertEquals(0L, pickupValid.deliveryFeePaise)
        assertEquals(0L, pickupValid.taxPaise)
        assertEquals(14000L, pickupValid.grandTotalPaise)

        val blockedDelivery = OrderValidationEngine.validateCart(
            lines = listOf(line),
            settings = defaultSettings,
            fulfilmentType = FulfilmentType.DELIVERY,
            selectedZone = null,
            selectedSlot = null,
            customerName = "Ramesh",
            customerMobile = "9408802999",
            deliveryAddress = "22 Swaminarayan Park, Vastral"
        )
        assertFalse(blockedDelivery.isValid)
        assertTrue(blockedDelivery.validationErrors.any { it.contains("Local delivery is currently disabled") })

        // Delivery + GST enabled by owner
        val zone = DeliveryZone(
            id = "z1",
            zoneName = "Vastral Core",
            minOrderPaise = 10000L,
            deliveryFeePaise = 2000L,
            freeDeliveryThresholdPaise = 50000L,
            active = true
        )
        val delSlot = pickupSlot.copy(id = "s2", fulfilmentType = FulfilmentType.DELIVERY.wireValue)
        val ownerDeliverySettings = OrderSettings(
            pickupEnabled = true,
            deliveryEnabled = true,
            gstTaxEnabled = true,
            gstPercentBps = 500 // 5%
        )
        val delRes = OrderValidationEngine.validateCart(
            lines = listOf(line),
            settings = ownerDeliverySettings,
            fulfilmentType = FulfilmentType.DELIVERY,
            selectedZone = zone,
            selectedSlot = delSlot,
            customerName = "Ramesh",
            customerMobile = "9408802999",
            deliveryAddress = "22 Swaminarayan Park, Vastral"
        )
        assertTrue(delRes.isValid)
        assertEquals(14000L, delRes.subtotalPaise)
        assertEquals(2000L, delRes.deliveryFeePaise)
        assertEquals(800L, delRes.taxPaise) // 5% of (140 + 20) = ₹8
        assertEquals(16800L, delRes.grandTotalPaise)
    }

    @Test
    fun `state machine strictly blocks preparation until merchant verification confirms payment`() {
        // Unverified screenshot submission -> PAYMENT_REVIEW cannot unlock kitchen steps
        listOf(
            OrderStatus.PAYMENT_VERIFIED,
            OrderStatus.CONFIRMED,
            OrderStatus.ACCEPTED,
            OrderStatus.PREPARING,
            OrderStatus.PACKING,
            OrderStatus.READY_FOR_PICKUP,
            OrderStatus.COMPLETED
        ).forEach { target ->
            val blocked = OrderStateMachine.canTransition(
                currentOrderStatus = OrderStatus.PAYMENT_REVIEW,
                currentPaymentStatus = OrderPaymentStatus.PAYMENT_REVIEW,
                targetOrderStatus = target,
                fulfilmentType = FulfilmentType.PICKUP,
                hasPendingApproval = false,
                balanceDuePaise = 0L
            )
            assertTrue("Target $target must remain blocked when payment is unverified", blocked.isFailure)
        }

        // Verified payment unlocks staff acceptance -> preparing -> packing -> ready -> completed
        assertTrue(
            OrderStateMachine.canTransition(
                currentOrderStatus = OrderStatus.PAYMENT_VERIFIED,
                currentPaymentStatus = OrderPaymentStatus.VERIFIED,
                targetOrderStatus = OrderStatus.ACCEPTED,
                fulfilmentType = FulfilmentType.PICKUP,
                hasPendingApproval = false,
                balanceDuePaise = 0L
            ).isSuccess
        )

        // Pending customer approval or positive balance due blocks PACKING and COMPLETED
        assertTrue(
            OrderStateMachine.canTransition(
                currentOrderStatus = OrderStatus.PREPARING,
                currentPaymentStatus = OrderPaymentStatus.VERIFIED,
                targetOrderStatus = OrderStatus.PACKING,
                fulfilmentType = FulfilmentType.PICKUP,
                hasPendingApproval = true,
                balanceDuePaise = 0L
            ).isFailure
        )
        assertTrue(
            OrderStateMachine.canTransition(
                currentOrderStatus = OrderStatus.READY_FOR_PICKUP,
                currentPaymentStatus = OrderPaymentStatus.VERIFIED,
                targetOrderStatus = OrderStatus.COMPLETED,
                fulfilmentType = FulfilmentType.PICKUP,
                hasPendingApproval = false,
                balanceDuePaise = 2500L
            ).isFailure
        )

        // Fulfilment mode mismatch blocked
        assertTrue(
            OrderStateMachine.canTransition(
                currentOrderStatus = OrderStatus.PACKING,
                currentPaymentStatus = OrderPaymentStatus.VERIFIED,
                targetOrderStatus = OrderStatus.OUT_FOR_DELIVERY,
                fulfilmentType = FulfilmentType.PICKUP,
                hasPendingApproval = false,
                balanceDuePaise = 0L
            ).isFailure
        )
    }

    @Test
    fun `analytics excludes unverified screenshots from verified revenue and renders localized templates`() {
        val orders = listOf(
            OrderRecord(
                id = "o1",
                orderNumber = "BV-2026-000001",
                customerName = "Bhavesh Shah",
                orderStatus = OrderStatus.PAYMENT_REVIEW.wireValue,
                paymentStatus = OrderPaymentStatus.PAYMENT_REVIEW.wireValue,
                grandTotalPaise = 50000L,
                verifiedPaidPaise = 0L
            ),
            OrderRecord(
                id = "o2",
                orderNumber = "BV-2026-000002",
                customerName = "Meena Patel",
                orderStatus = OrderStatus.COMPLETED.wireValue,
                paymentStatus = OrderPaymentStatus.VERIFIED.wireValue,
                verifiedTransactionRef = "418912345678",
                grandTotalPaise = 32000L,
                verifiedPaidPaise = 32000L
            )
        )
        val reservations = listOf(
            OrderReservationRecord(id = "o1", orderId = "o1", status = ReservationStatus.PAYMENT_REVIEW.wireValue)
        )
        val refunds = listOf(
            RefundRequestRecord(id = "r1", orderId = "o3", refundAmountPaise = 5000L, refundStatus = RefundStatus.REFUNDED.wireValue)
        )

        val metrics = OrderAnalyticsEngine.computeMetrics(orders, reservations, refunds)
        assertEquals(2, metrics.totalOrders)
        assertEquals(1, metrics.paymentReviewOrders)
        assertEquals(1, metrics.completedOrders)
        assertEquals(50000L, metrics.pendingVerificationPaise)
        assertEquals(32000L, metrics.verifiedCollectedPaise)
        assertEquals(5000L, metrics.refundedPaise)
        assertEquals(27000L, metrics.netVerifiedRevenuePaise)

        val (titleEn, bodyEn) = NotificationTemplateEngine.buildTitleAndMessage(orders[1], OrderStatus.PAYMENT_VERIFIED, NotificationLang.EN)
        val (titleGu, bodyGu) = NotificationTemplateEngine.buildTitleAndMessage(orders[1], OrderStatus.PAYMENT_VERIFIED, NotificationLang.GU)
        val (titleHi, bodyHi) = NotificationTemplateEngine.buildTitleAndMessage(orders[1], OrderStatus.PAYMENT_VERIFIED, NotificationLang.HI)

        assertTrue(titleEn.contains("BV-2026-000002"))
        assertTrue(bodyEn.contains("418912345678"))
        assertTrue(titleGu.contains("ચકાસાયેલ"))
        assertTrue(bodyGu.contains("BV-2026-000002"))
        assertTrue(titleHi.contains("सत्यापित"))
        assertTrue(bodyHi.contains("418912345678"))
    }
}
