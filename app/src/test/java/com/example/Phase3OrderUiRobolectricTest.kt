package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import com.example.data.firebase.SelectedOrderDetailStreams
import com.example.data.model.AccountStatus
import com.example.data.model.Business
import com.example.data.model.BusinessMembership
import com.example.data.model.BusinessRole
import com.example.data.model.BusinessSettings
import com.example.data.model.CatalogProduct
import com.example.data.model.CustomerRecord
import com.example.data.model.FulfilmentSlot
import com.example.data.model.FulfilmentType
import com.example.data.model.MembershipStatus
import com.example.data.model.MerchantPaymentSettings
import com.example.data.model.MerchantQrVersion
import com.example.data.model.OrderDashboardMetrics
import com.example.data.model.OrderEventRecord
import com.example.data.model.OrderItemRecord
import com.example.data.model.OrderPaymentStatus
import com.example.data.model.OrderQueueFilter
import com.example.data.model.OrderRecord
import com.example.data.model.OrderSettings
import com.example.data.model.OrderStatus
import com.example.data.model.OrderWorkspaceState
import com.example.data.model.PaymentWorkspaceState
import com.example.data.model.Phase1Workspace
import com.example.data.model.PickingItemStatus
import com.example.data.model.Profile
import com.example.data.model.PublicationStatus
import com.example.data.model.QrVersionStatus
import com.example.data.model.RefundRequestRecord
import com.example.data.model.RefundStatus
import com.example.data.model.SaleOption
import com.example.data.model.ValidatedCartSummary
import com.example.data.model.WebsiteVisibility
import com.example.ui.screens.CheckoutAndTrackingTestConsoleScreen
import com.example.ui.screens.CustomersCrmScreen
import com.example.ui.screens.FulfilmentAndSlotsSettingsScreen
import com.example.ui.screens.OrderDashboardScreen
import com.example.ui.screens.OrderDetailAndPickingScreen
import com.example.ui.screens.OrderQueuesScreen
import com.example.ui.screens.OrderReportsScreen
import com.example.ui.screens.RefundManagementScreen
import com.example.ui.theme.BajrangAdminTheme
import com.example.ui.viewmodel.CheckoutConsoleState
import com.example.util.OfficialMerchantQrSeed
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w420dp-h900dp")
class Phase3OrderUiRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun workspace(role: BusinessRole = BusinessRole.OWNER): Phase1Workspace {
        val profile = Profile(
            id = "uid_owner",
            userId = "uid_owner",
            businessId = "biz_1",
            fullName = "Divyansh Owner",
            email = "owner@bajrangvegetable.in",
            mobileNumber = "9408802999",
            accountStatus = AccountStatus.ACTIVE.wireValue,
            operatorUsername = "owner"
        )
        return Phase1Workspace(
            business = Business(id = "biz_1", businessName = "BAJRANG VEGETABLE", ownerUserId = "uid_owner"),
            settings = BusinessSettings(businessId = "biz_1"),
            currentProfile = profile,
            currentMembership = BusinessMembership(
                id = "uid_owner",
                businessId = "biz_1",
                userId = "uid_owner",
                role = role.wireValue,
                membershipStatus = MembershipStatus.ACTIVE.wireValue
            ),
            staffMembers = emptyList(),
            staffInvites = emptyList(),
            auditLogs = emptyList()
        )
    }

    private fun sampleUnverifiedOrder(): OrderRecord = OrderRecord(
        id = "ord_1",
        businessId = "biz_1",
        orderNumber = "BV-2026-000001",
        customerId = "cust_1",
        customerName = "Neha Patel",
        customerMobile = "9876543210",
        fulfilmentType = FulfilmentType.PICKUP.wireValue,
        slotDateIso = "2026-12-29",
        slotWindowLabel = "05:00 PM - 08:00 PM",
        orderStatus = OrderStatus.PAYMENT_REVIEW.wireValue,
        paymentStatus = OrderPaymentStatus.PAYMENT_REVIEW.wireValue,
        trackingLast4Pin = "3210",
        subtotalPaise = 12000L,
        grandTotalPaise = 12000L
    )

    private fun sampleVerifiedOrder(): OrderRecord = OrderRecord(
        id = "ord_2",
        businessId = "biz_1",
        orderNumber = "BV-2026-000002",
        customerId = "cust_2",
        customerName = "Suresh Bhai",
        customerMobile = "9408805666",
        fulfilmentType = FulfilmentType.PICKUP.wireValue,
        slotDateIso = "2026-12-29",
        slotWindowLabel = "07:00 AM - 10:00 AM",
        orderStatus = OrderStatus.PAYMENT_VERIFIED.wireValue,
        paymentStatus = OrderPaymentStatus.VERIFIED.wireValue,
        verifiedTransactionRef = "418912349999",
        trackingLast4Pin = "5666",
        subtotalPaise = 24000L,
        grandTotalPaise = 24000L,
        verifiedPaidPaise = 24000L,
        inventoryCommitted = true
    )

    @Test
    fun `order dashboard renders 12 KPIs and 5 verified financial metrics`() {
        val state = OrderWorkspaceState(
            settings = OrderSettings(pickupEnabled = true, deliveryEnabled = false, autoConfirmAfterVerifiedPayment = false),
            orders = listOf(sampleUnverifiedOrder(), sampleVerifiedOrder()),
            isLoading = false
        )
        val metrics = OrderDashboardMetrics(
            totalOrders = 2,
            todayOrders = 2,
            paymentReviewOrders = 1,
            awaitingAcceptanceOrders = 1,
            grossOrderVolumePaise = 36000L,
            verifiedCollectedPaise = 24000L,
            pendingVerificationPaise = 12000L,
            refundedPaise = 0L,
            netVerifiedRevenuePaise = 24000L
        )
        composeTestRule.setContent {
            BajrangAdminTheme {
                OrderDashboardScreen(
                    workspace = workspace(),
                    orderState = state,
                    metrics = metrics,
                    isMutating = false,
                    onExpireStaleReservations = {},
                    onOpenOrderDetail = {},
                    onApplyQueueTab = {},
                    onNavigate = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("order_dashboard_screen").assertIsDisplayed()
        composeTestRule.onNodeWithText("Pickup Active").assertIsDisplayed()
        composeTestRule.onNodeWithText("Delivery Owner-Config").assertIsDisplayed()
        composeTestRule.onNodeWithTag("order_dashboard_screen").performScrollToNode(hasText("Live Operational KPIs (12)"))
        composeTestRule.onNodeWithText("Live Operational KPIs (12)").assertIsDisplayed()
        composeTestRule.onNodeWithTag("order_dashboard_screen").performScrollToNode(hasText("Financial Summary (5 Verified Metrics)"))
        composeTestRule.onNodeWithText("Financial Summary (5 Verified Metrics)").assertIsDisplayed()
    }

    @Test
    fun `order detail enforces payment lock banner on unverified order and unlocks picking on verified order`() {
        val unverified = sampleUnverifiedOrder()
        var paymentJumpTriggered = false
        composeTestRule.setContent {
            BajrangAdminTheme {
                OrderDetailAndPickingScreen(
                    workspace = workspace(),
                    orderState = OrderWorkspaceState(orders = listOf(unverified), isLoading = false),
                    selectedOrder = unverified,
                    details = SelectedOrderDetailStreams(
                        items = listOf(
                            OrderItemRecord(
                                id = "item_1",
                                orderId = unverified.id,
                                productId = "p1",
                                nameEn = "Desi Tomato",
                                nameGu = "દેશી ટામેટા",
                                optionName = "1 kg",
                                unitPricePaiseSnapshot = 6000L,
                                quantityRequested = 2.0,
                                lineTotalPaise = 12000L
                            )
                        )
                    ),
                    catalogProducts = emptyList(),
                    isMutating = false,
                    onSelectOrder = {},
                    onBack = {},
                    onGoToPaymentVerification = { paymentJumpTriggered = true },
                    onAdvanceStatus = { _, _, _, _, _ -> },
                    onUpdateItemPicking = { _, _, _, _, _ -> },
                    onRecordAdjustment = { _, _, _, _, _ -> },
                    onProposeSubstitution = { _, _, _, _, _, _, _ -> },
                    onRespondSubstitution = { _, _, _ -> },
                    onRespondAdjustment = { _, _, _ -> },
                    onCancelOrder = { _, _, _, _ -> },
                    onLogNotificationCopy = { _, _, _, _ -> }
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("payment_lock_banner").assertIsDisplayed()
        composeTestRule.onNodeWithTag("go_to_payment_verify_button").performClick()
        assertTrue(paymentJumpTriggered)
    }

    @Test
    fun `verified order detail renders accept action, picking controls, and multilingual templates`() {
        val verified = sampleVerifiedOrder()
        var accepted = false
        composeTestRule.setContent {
            BajrangAdminTheme {
                OrderDetailAndPickingScreen(
                    workspace = workspace(),
                    orderState = OrderWorkspaceState(orders = listOf(verified), isLoading = false),
                    selectedOrder = verified,
                    details = SelectedOrderDetailStreams(
                        items = listOf(
                            OrderItemRecord(
                                id = "item_2",
                                orderId = verified.id,
                                productId = "p2",
                                nameEn = "Potato",
                                nameGu = "બટાકા",
                                optionName = "1 kg",
                                unitPricePaiseSnapshot = 3000L,
                                quantityRequested = 8.0,
                                lineTotalPaise = 24000L,
                                pickingStatus = PickingItemStatus.NOT_STARTED.wireValue
                            )
                        ),
                        events = listOf(
                            OrderEventRecord(
                                id = "ev_1",
                                orderId = verified.id,
                                action = "PAYMENT_VERIFIED",
                                detail = "Merchant confirmed ₹240",
                                actorName = "Divyansh Owner",
                                previousOrderStatus = "PAYMENT_REVIEW",
                                newOrderStatus = "PAYMENT_VERIFIED"
                            )
                        )
                    ),
                    catalogProducts = emptyList(),
                    isMutating = false,
                    onSelectOrder = {},
                    onBack = {},
                    onGoToPaymentVerification = {},
                    onAdvanceStatus = { _, target, _, _, _ ->
                        if (target == OrderStatus.ACCEPTED) accepted = true
                    },
                    onUpdateItemPicking = { _, _, _, _, _ -> },
                    onRecordAdjustment = { _, _, _, _, _ -> },
                    onProposeSubstitution = { _, _, _, _, _, _, _ -> },
                    onRespondSubstitution = { _, _, _ -> },
                    onRespondAdjustment = { _, _, _ -> },
                    onCancelOrder = { _, _, _, _ -> },
                    onLogNotificationCopy = { _, _, _, _ -> }
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("payment_lock_banner").assertDoesNotExist()
        composeTestRule.onNodeWithTag("transition_accepted").performClick()
        assertTrue(accepted)
        composeTestRule.onNodeWithTag("order_detail_screen").performScrollToNode(hasTestTag("copy_notification_template_button"))
        composeTestRule.onNodeWithTag("copy_notification_template_button").assertIsDisplayed()
    }

    @Test
    fun `checkout test console renders cart checkout and tracking tabs`() {
        val ord = sampleVerifiedOrder()
        val prod = CatalogProduct(
            id = "p_ok",
            nameEn = "Fresh Okra",
            nameGu = "ભીંડા",
            active = true,
            publicationStatus = PublicationStatus.PUBLISHED.wireValue,
            websiteVisibility = WebsiteVisibility.VISIBLE.wireValue,
            availableQuantity = 30.0,
            saleOptions = listOf(SaleOption(id = "o1", optionName = "500 g", sellingPricePaise = 4000L, active = true))
        )
        val qr = MerchantQrVersion(
            id = "qr_v1_official",
            merchantName = OfficialMerchantQrSeed.VERIFIED_MERCHANT_NAME,
            merchantVpa = OfficialMerchantQrSeed.VERIFIED_MERCHANT_VPA,
            qrStatus = QrVersionStatus.ACTIVE.wireValue
        )
        val orderState = OrderWorkspaceState(
            settings = OrderSettings(),
            fulfilmentSlots = listOf(
                FulfilmentSlot(id = "s1", fulfilmentType = "PICKUP", dateIso = "2026-12-29", windowLabel = "05:00 PM - 08:00 PM", maxOrders = 20, active = true)
            ),
            customers = listOf(CustomerRecord(id = "c1", fullName = "Suresh Bhai", mobile = "9408805666", verifiedOrdersCount = 1, lifetimeVerifiedSpendPaise = 24000L)),
            orders = listOf(ord),
            refundRequests = listOf(RefundRequestRecord(id = "rf1", orderId = ord.id, orderNumber = ord.orderNumber, customerName = "Suresh Bhai", refundAmountPaise = 5000L, reason = "Cancelled", refundStatus = RefundStatus.REQUESTED.wireValue)),
            isLoading = false
        )

        composeTestRule.setContent {
            BajrangAdminTheme {
                CheckoutAndTrackingTestConsoleScreen(
                    catalogProducts = listOf(prod),
                    orderState = orderState,
                    paymentState = PaymentWorkspaceState(qrVersions = listOf(qr), settings = MerchantPaymentSettings(activeQrVersionId = qr.id), isLoading = false),
                    checkoutState = CheckoutConsoleState(customerName = "Test Customer", customerMobile = "9876543210"),
                    validatedCart = ValidatedCartSummary(validationErrors = listOf("Shopping cart cannot be empty.")),
                    selectedTrackingDetails = SelectedOrderDetailStreams(),
                    isMutating = false,
                    onUpdateCheckout = {},
                    onAddCartLine = { _, _ -> },
                    onSetCartLineQty = { _, _, _ -> },
                    onClearCart = {},
                    onPlaceOrder = { _, _ -> },
                    onSubmitEvidence = { _, _, _, _, _, _, _, _ -> },
                    onSelectOrderForTracking = {},
                    onRespondSubstitution = { _, _, _ -> },
                    onRespondAdjustment = { _, _, _ -> },
                    onOpenOrderInPaymentQueue = {},
                    onOpenOrderDetailInAdmin = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("checkout_test_console_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("console_tab_tracker").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("order_tracker_tab").assertIsDisplayed()
    }

    @Test
    fun `order queues screen renders search input and dual status order cards`() {
        val state = OrderWorkspaceState(orders = listOf(sampleVerifiedOrder()), isLoading = false)
        composeTestRule.setContent {
            BajrangAdminTheme {
                OrderQueuesScreen(
                    workspace = workspace(),
                    orderState = state,
                    filter = OrderQueueFilter(),
                    filteredOrders = state.orders,
                    isMutating = false,
                    onUpdateFilter = {},
                    onResetFilter = {},
                    onOpenOrderDetail = {},
                    onAcceptOrder = {},
                    onReviewPayment = {},
                    onExpireStaleReservations = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("order_queues_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("order_queue_search_input").performTextInput("BV-2026")
        composeTestRule.onNodeWithTag("order_card_BV-2026-000002").assertIsDisplayed()
    }

    @Test
    fun `fulfilment settings screen renders store policies and slot controls`() {
        val state = OrderWorkspaceState(orders = listOf(sampleVerifiedOrder()), isLoading = false)
        composeTestRule.setContent {
            BajrangAdminTheme {
                FulfilmentAndSlotsSettingsScreen(
                    workspace = workspace(),
                    orderState = state,
                    isMutating = false,
                    onSaveSettings = {},
                    onSaveZone = { _, _ -> },
                    onDeleteZone = {},
                    onSaveSlot = { _, _ -> },
                    onDeleteSlot = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("fulfilment_settings_screen").assertIsDisplayed()
    }

    @Test
    fun `refund management screen renders cleanly`() {
        val state = OrderWorkspaceState(orders = listOf(sampleVerifiedOrder()), isLoading = false)
        composeTestRule.setContent {
            BajrangAdminTheme {
                RefundManagementScreen(
                    workspace = workspace(),
                    orderState = state,
                    isMutating = false,
                    onUpdateRefund = { _, _, _, _, _ -> },
                    onOpenOrderById = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("refund_management_screen").assertIsDisplayed()
    }

    @Test
    fun `customers crm and order reports screens render cleanly`() {
        val state = OrderWorkspaceState(orders = listOf(sampleVerifiedOrder()), isLoading = false)
        composeTestRule.setContent {
            BajrangAdminTheme {
                OrderReportsScreen(orderState = state, onOpenOrder = {})
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("order_reports_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("export_orders_csv_button").assertIsDisplayed()
    }

    @Test
    fun `customers crm renders customer metrics`() {
        val cust = CustomerRecord(
            id = "c1",
            fullName = "Suresh Bhai",
            mobile = "9408805666",
            verifiedOrdersCount = 1,
            totalOrders = 1,
            lifetimeVerifiedSpendPaise = 24000L
        )
        composeTestRule.setContent {
            BajrangAdminTheme {
                CustomersCrmScreen(customers = listOf(cust), orders = listOf(sampleVerifiedOrder()), onOpenOrder = {})
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("customers_crm_screen").assertIsDisplayed()
        composeTestRule.onNodeWithText("Suresh Bhai").assertIsDisplayed()
    }
}
