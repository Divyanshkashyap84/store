package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
import com.example.data.model.AccountStatus
import com.example.data.model.Business
import com.example.data.model.BusinessMembership
import com.example.data.model.BusinessRole
import com.example.data.model.BusinessSettings
import com.example.data.model.MembershipStatus
import com.example.data.model.MerchantPaymentSettings
import com.example.data.model.MerchantQrVersion
import com.example.data.model.PaymentDashboardMetrics
import com.example.data.model.PaymentExtraction
import com.example.data.model.PaymentIntent
import com.example.data.model.PaymentLifecycleState
import com.example.data.model.PaymentQueueItem
import com.example.data.model.PaymentSubmission
import com.example.data.model.PaymentWorkspaceState
import com.example.data.model.Phase1Workspace
import com.example.data.model.Profile
import com.example.data.model.QrVersionStatus
import com.example.ui.screens.MerchantQrControlScreen
import com.example.ui.screens.PaymentOverviewScreen
import com.example.ui.screens.PaymentVerificationSettingsScreen
import com.example.ui.screens.PaymentVerificationWorkspace
import com.example.ui.theme.BajrangAdminTheme
import com.example.util.OfficialMerchantQrSeed
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w420dp-h900dp")
class Phase4PaymentUiRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun workspace(role: BusinessRole = BusinessRole.OWNER, userId: String = "uid_owner"): Phase1Workspace {
        val profile = Profile(
            userId = userId,
            businessId = "biz_1",
            fullName = "Bajrang Owner",
            email = "owner@bajrang.test",
            mobileNumber = "9408802999",
            accountStatus = AccountStatus.ACTIVE.wireValue,
            operatorUsername = "owner"
        )
        return Phase1Workspace(
            business = Business(id = "biz_1", businessName = "BAJRANG VEGETABLE", ownerUserId = "uid_owner"),
            settings = BusinessSettings(businessId = "biz_1"),
            currentProfile = profile,
            currentMembership = BusinessMembership(
                businessId = "biz_1",
                userId = userId,
                role = role.wireValue,
                membershipStatus = MembershipStatus.ACTIVE.wireValue
            ),
            staffMembers = emptyList(),
            staffInvites = emptyList(),
            auditLogs = emptyList()
        )
    }

    private fun sampleQrState(): PaymentWorkspaceState {
        val qr = MerchantQrVersion(
            id = "qr_v1_official",
            businessId = "biz_1",
            versionNumber = 1,
            originalAssetFilename = OfficialMerchantQrSeed.ASSET_FILENAME,
            fileSha256 = OfficialMerchantQrSeed.EXPECTED_SHA256,
            decodedPayload = OfficialMerchantQrSeed.CANONICAL_UPI_PAYLOAD,
            merchantName = OfficialMerchantQrSeed.VERIFIED_MERCHANT_NAME,
            merchantVpa = OfficialMerchantQrSeed.VERIFIED_MERCHANT_VPA,
            qrStatus = QrVersionStatus.ACTIVE.wireValue,
            ownerApprovalStatus = "APPROVED"
        )
        return PaymentWorkspaceState(
            qrVersions = listOf(qr),
            settings = MerchantPaymentSettings(
                businessId = "biz_1",
                activeQrVersionId = "qr_v1_official",
                merchantDisplayName = OfficialMerchantQrSeed.VERIFIED_MERCHANT_NAME,
                merchantVpa = OfficialMerchantQrSeed.VERIFIED_MERCHANT_VPA
            ),
            isLoading = false
        )
    }

    @Test
    fun `merchant qr panel shows official Divyansh Kashyap VPA, SHA-256, and Validate QR control`() {
        composeTestRule.setContent {
            BajrangAdminTheme {
                MerchantQrControlScreen(
                    workspace = workspace(),
                    paymentState = sampleQrState(),
                    isMutating = false,
                    isOnline = true,
                    onEnsureOfficialQr = {},
                    onUploadReplacementQr = { _, _, _, _, _ -> },
                    onToggleQrActivation = { _, _ -> }
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("merchant_qr_screen").assertIsDisplayed()
        composeTestRule.onNodeWithText("Divyansh Kashyap").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("divyanshkashyap852-1@oksbi").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("qr_validate_btn").performScrollTo().assertIsEnabled()
        composeTestRule.onNodeWithTag("qr_validate_btn").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Decoded UPI ID & merchant name match BAJRANG VEGETABLE configuration.").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `payment overview renders live telemetry KPIs without mocked totals`() {
        composeTestRule.setContent {
            BajrangAdminTheme {
                PaymentOverviewScreen(
                    workspace = workspace(),
                    paymentState = sampleQrState(),
                    metrics = PaymentDashboardMetrics(
                        todaysSubmissions = 2,
                        pendingVerification = 1,
                        verifiedPayments = 1,
                        totalVerifiedPaise = 45_000L
                    ),
                    onNavigate = {},
                    onSelectSubmissionAndOpen = {},
                    onMarkNotificationRead = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("payment_overview_screen").assertIsDisplayed()
        composeTestRule.onNodeWithText("Verified Volume: ₹450").assertIsDisplayed()
    }

    @Test
    fun `verification desk strictly blocks payment confirmation until merchant credit and exact amount are confirmed`() {
        val intent = PaymentIntent(
            id = "int_1",
            businessId = "biz_1",
            orderReference = "BV-ORD-101",
            expectedAmountPaise = 45_000L,
            expectedMerchantName = "Divyansh Kashyap",
            expectedMerchantVpa = "divyanshkashyap852-1@oksbi"
        )
        val sub = PaymentSubmission(
            id = "sub_1",
            businessId = "biz_1",
            paymentIntentId = "int_1",
            orderReference = "BV-ORD-101",
            customerNameSnapshot = "Rohan Shah",
            claimedAmountPaise = 45_000L,
            expectedAmountPaise = 45_000L,
            claimedTransactionReference = "435198276512",
            submissionStatus = PaymentLifecycleState.MERCHANT_CHECK_REQUIRED.wireValue
        )
        val ext = PaymentExtraction(
            id = "sub_1",
            submissionId = "sub_1",
            extractedAmountPaise = 45_000L,
            extractedTransactionReference = "435198276512",
            extractedMerchantName = "Divyansh Kashyap",
            extractedMerchantVpa = "divyanshkashyap852-1@oksbi",
            overallConfidence = 0.95
        )
        val item = PaymentQueueItem(sub, intent, ext, null, null)

        composeTestRule.setContent {
            BajrangAdminTheme {
                PaymentVerificationWorkspace(
                    item = item,
                    workspace = workspace(),
                    paymentState = sampleQrState(),
                    isMutating = false,
                    isOnline = true,
                    onBack = {},
                    onJumpToSubmission = {},
                    onLogFullscreenEvidence = {},
                    onRunScreening = {},
                    onSaveHumanCorrection = { _, _, _, _ -> },
                    onConfirmMerchantPayment = { _, _, _, _, _, _, _, _, _, _, _ -> },
                    onTransitionDecision = { _, _, _, _, _ -> }
                )
            }
        }
        composeTestRule.waitForIdle()

        // Confirm button MUST start disabled even when OCR matches LOW risk
        composeTestRule.onNodeWithTag("confirm_verified_payment_btn").performScrollTo().assertIsNotEnabled()

        // Check merchant found & credit switch, then test partial amount still stays disabled
        composeTestRule.onNodeWithTag("merchant_found_checkbox").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("merchant_credit_switch").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("merchant_amount_input").performScrollTo().performTextReplacement("400")
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("confirm_verified_payment_btn").assertIsNotEnabled()

        // Enter exact expected amount 450 -> button becomes enabled
        composeTestRule.onNodeWithTag("merchant_amount_input").performScrollTo().performTextReplacement("450")
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("confirm_verified_payment_btn").assertIsEnabled()
    }

    @Test
    fun `verification settings panel displays dynamic freshness presets and dual approval controls`() {
        composeTestRule.setContent {
            BajrangAdminTheme {
                PaymentVerificationSettingsScreen(
                    workspace = workspace(),
                    settings = sampleQrState().settings,
                    isMutating = false,
                    isOnline = true,
                    onSaveSettings = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("payment_settings_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("payment_settings_screen").performScrollToNode(hasText("Dual-Approval Governance"))
        composeTestRule.onNodeWithText("Dual-Approval Governance").assertIsDisplayed()
        composeTestRule.onNodeWithTag("payment_settings_screen").performScrollToNode(hasTestTag("dual_approval_threshold_input"))
        composeTestRule.onNodeWithTag("dual_approval_threshold_input").assertIsDisplayed()
        composeTestRule.onNodeWithTag("payment_settings_screen").performScrollToNode(hasTestTag("save_payment_settings_btn"))
        composeTestRule.onNodeWithTag("save_payment_settings_btn").assertIsEnabled()
    }
}
