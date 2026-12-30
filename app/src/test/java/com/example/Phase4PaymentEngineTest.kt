package com.example

import android.graphics.Bitmap
import android.graphics.Color
import com.example.data.model.AccountStatus
import com.example.data.model.AmountMatchOutcome
import com.example.data.model.BusinessRole
import com.example.data.model.ConfirmedTransactionLock
import com.example.data.model.FreshnessBucket
import com.example.data.model.MatchDimensionOutcome
import com.example.data.model.MembershipStatus
import com.example.data.model.MerchantPaymentSettings
import com.example.data.model.PaymentExtraction
import com.example.data.model.PaymentIntent
import com.example.data.model.PaymentReferenceRegistryEntry
import com.example.data.model.PaymentSubmission
import com.example.data.model.PermissionKey
import com.example.data.model.PermissionPolicy
import com.example.data.model.ReferenceHistoryCategory
import com.example.data.model.RiskLevel
import com.example.util.DeterministicVerificationRules
import com.example.util.EvidenceCryptoAndHash
import com.example.util.FreshnessScreeningEngine
import com.example.util.MerchantStatementCsvParser
import com.example.util.OfficialMerchantQrSeed
import com.example.util.QrPayloadDecoder
import com.example.util.UpiReferenceNormalizer
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.util.Date

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Phase4PaymentEngineTest {

    private fun defaultSettings(freshnessSec: Long = 600L) = MerchantPaymentSettings(
        businessId = "biz_1",
        merchantDisplayName = "Divyansh Kashyap",
        merchantVpa = "divyanshkashyap852-1@oksbi",
        freshnessThresholdSeconds = freshnessSec,
        maximumSubmissionAgeSeconds = 7200L,
        timestampToleranceSeconds = 300L,
        dualApprovalEnabled = true,
        dualApprovalThresholdPaise = 200_000L
    )

    private fun baseIntent(amountPaise: Long = 45_000L, orderTimeMs: Long = 1_700_000_000_000L) = PaymentIntent(
        id = "int_1",
        businessId = "biz_1",
        orderReference = "BV-2026-101",
        expectedAmountPaise = amountPaise,
        expectedMerchantName = "Divyansh Kashyap",
        expectedMerchantVpa = "divyanshkashyap852-1@oksbi",
        orderCreatedAt = Timestamp(Date(orderTimeMs)),
        createdAt = Timestamp(Date(orderTimeMs))
    )

    private fun baseSubmission(
        id: String = "sub_1",
        amountPaise: Long = 45_000L,
        ref: String = "435198276512",
        reportedMs: Long = 1_700_000_060_000L,
        serverMs: Long = 1_700_000_120_000L,
        sha: String = "hash_a",
        dHash: String = "0f0f0f0f0f0f0f0f",
        exifSoftware: String = ""
    ) = PaymentSubmission(
        id = id,
        businessId = "biz_1",
        paymentIntentId = "int_1",
        orderReference = "BV-2026-101",
        customerNameSnapshot = "Rohan Shah",
        claimedPayerName = "Rohan Shah",
        claimedTransactionReference = ref,
        claimedAmountPaise = amountPaise,
        expectedAmountPaise = amountPaise,
        expectedMerchantName = "Divyansh Kashyap",
        expectedMerchantVpa = "divyanshkashyap852-1@oksbi",
        screenshotSha256 = sha,
        screenshotPerceptualHash = dHash,
        exifSoftware = exifSoftware,
        reportedPaymentAt = Timestamp(Date(reportedMs)),
        serverReceivedAt = Timestamp(Date(serverMs)),
        orderCreatedAt = Timestamp(Date(1_700_000_000_000L))
    )

    // Test Group A — QR Integrity & Validation
    @Test
    fun `group A - bundled official Divyansh Kashyap QR bytes preserve exact SHA-256 and UPI decode validates correctly`() {
        val context = RuntimeEnvironment.getApplication()
        val bytes = OfficialMerchantQrSeed.loadBundledOfficialQrBytes(context)!!
        assertEquals(OfficialMerchantQrSeed.EXPECTED_SHA256, EvidenceCryptoAndHash.sha256Hex(bytes))

        val decodedOfficial = QrPayloadDecoder.parseUpiUri(OfficialMerchantQrSeed.CANONICAL_UPI_PAYLOAD)
        assertTrue(decodedOfficial.success)
        assertTrue(decodedOfficial.isValidUpiFormat)
        assertEquals("divyanshkashyap852-1@oksbi", decodedOfficial.payeeVpa)
        assertEquals("Divyansh Kashyap", decodedOfficial.payeeName)

        val (matchesOk, _) = QrPayloadDecoder.buildVerificationSummaryAgainstMerchant(decodedOfficial)
        assertTrue(matchesOk)

        val rogueQr = QrPayloadDecoder.parseUpiUri("upi://pay?pa=fraud@okaxis&pn=Other%20Person&cu=INR")
        val (matchesRogue, reason) = QrPayloadDecoder.buildVerificationSummaryAgainstMerchant(rogueQr)
        assertFalse(matchesRogue)
        assertTrue(reason.contains("mismatch", ignoreCase = true))
    }

    // Test Group B — OCR & Extraction Integrity
    @Test
    fun `group B - exact match, underpayment, overpayment, and unreadable UNKNOWN UTR rules`() {
        assertEquals("UNKNOWN", UpiReferenceNormalizer.normalize("unknown"))
        assertEquals("UNKNOWN", UpiReferenceNormalizer.normalize("N/A"))
        assertEquals("435198276512", UpiReferenceNormalizer.normalize("UTR: 4351-9827-6512"))

        val sub = baseSubmission(amountPaise = 45_000L)
        val exactExt = PaymentExtraction(
            id = "sub_1",
            submissionId = "sub_1",
            extractedAmountPaise = 45_000L,
            extractedMerchantName = "Divyansh Kashyap",
            extractedMerchantVpa = "divyanshkashyap852-1@oksbi",
            extractedPayerName = "Rohan Shah",
            extractedTransactionReference = "435198276512",
            overallConfidence = 0.96
        )
        val okReport = DeterministicVerificationRules.evaluateSubmission(
            sub, baseIntent(), exactExt, defaultSettings(), emptyList(), emptyList(), emptyList()
        )
        assertEquals(AmountMatchOutcome.EXACT_MATCH, okReport.amountOutcome)
        assertEquals(MatchDimensionOutcome.EXACT_MATCH, okReport.merchantMatchOutcome)
        assertEquals(RiskLevel.LOW, okReport.riskLevel)

        val underExt = exactExt.copy(extractedAmountPaise = 40_000L)
        val underReport = DeterministicVerificationRules.evaluateSubmission(
            sub, baseIntent(), underExt, defaultSettings(), emptyList(), emptyList(), emptyList()
        )
        assertEquals(AmountMatchOutcome.UNDERPAYMENT, underReport.amountOutcome)
        assertEquals(RiskLevel.HIGH, underReport.riskLevel)
        assertTrue("AMOUNT_UNDERPAYMENT" in underReport.reasonCodes)

        val overExt = exactExt.copy(extractedAmountPaise = 50_000L)
        val overReport = DeterministicVerificationRules.evaluateSubmission(
            sub, baseIntent(), overExt, defaultSettings(), emptyList(), emptyList(), emptyList()
        )
        assertEquals(AmountMatchOutcome.OVERPAYMENT, overReport.amountOutcome)
        assertTrue("AMOUNT_OVERPAYMENT" in overReport.reasonCodes)

        val missingRefReport = DeterministicVerificationRules.evaluateSubmission(
            sub.copy(claimedTransactionReference = ""),
            baseIntent(),
            exactExt.copy(extractedTransactionReference = "UNKNOWN", extractedUtrOrRrn = "UNKNOWN"),
            defaultSettings(),
            emptyList(),
            emptyList(),
            emptyList()
        )
        assertEquals(ReferenceHistoryCategory.REFERENCE_NOT_EXTRACTED, missingRefReport.referenceHistoryCategory)
        assertTrue("MISSING_TRANSACTION_REFERENCE" in missingRefReport.reasonCodes)
    }

    // Test Group C — Duplicate Reference & Image Hash Detection
    @Test
    fun `group C - duplicate reference across orders is CRITICAL and exact or perceptual image reuse is flagged`() {
        val lock = ConfirmedTransactionLock(
            id = "REF_435198276512",
            normalizedReference = "435198276512",
            paymentIntentId = "int_earlier",
            submissionId = "sub_earlier",
            orderReference = "BV-2026-099",
            confirmedAmountPaise = 45_000L
        )
        val sub = baseSubmission(id = "sub_new", ref = "UTR 435198276512")
        val dupOrderReport = DeterministicVerificationRules.evaluateSubmission(
            sub, baseIntent(), null, defaultSettings(), emptyList(), listOf(lock), emptyList()
        )
        assertEquals(ReferenceHistoryCategory.ASSOCIATED_WITH_ANOTHER_ORDER, dupOrderReport.referenceHistoryCategory)
        assertEquals(RiskLevel.CRITICAL, dupOrderReport.riskLevel)

        // Exact SHA-256 duplicate image
        val earlierSub = baseSubmission(id = "sub_old", sha = "identical_sha_256", ref = "999999111111")
        val sameShaReport = DeterministicVerificationRules.evaluateSubmission(
            sub.copy(screenshotSha256 = "identical_sha_256"),
            baseIntent(),
            null,
            defaultSettings(),
            emptyList(),
            emptyList(),
            listOf(earlierSub)
        )
        assertEquals(listOf("sub_old"), sameShaReport.exactImageDuplicateIds)
        assertEquals(RiskLevel.CRITICAL, sameShaReport.riskLevel)

        // Perceptual dHash computation on bitmaps
        val bmp1 = Bitmap.createBitmap(32, 32, Bitmap.Config.ARGB_8888).apply {
            for (x in 0 until 32) for (y in 0 until 32) setPixel(x, y, if (x < 16) Color.BLACK else Color.WHITE)
        }
        val dHash1 = EvidenceCryptoAndHash.computePerceptualDHash(bmp1)
        assertEquals(1.0, EvidenceCryptoAndHash.perceptualSimilarityScore(dHash1, dHash1), 0.001)
    }

    // Test Group D — Timestamp & Freshness Screening (Asia/Kolkata)
    @Test
    fun `group D - freshness buckets respond accurately to dynamic thresholds and clock conflicts`() {
        val orderMs = 1_700_000_000_000L
        val serverMs = orderMs + 1_800_000L // +30 minutes

        // 2 minutes before upload -> RECENT_LOOKING
        val recent = FreshnessScreeningEngine.evaluate(
            orderCreatedAtMs = orderMs,
            attemptCreatedAtMs = orderMs,
            reportedPaymentAtMs = serverMs - 120_000L,
            screenshotDisplayedAtMs = null,
            serverReceivedAtMs = serverMs,
            settings = defaultSettings(freshnessSec = 600L)
        )
        assertEquals(FreshnessBucket.RECENT_LOOKING, recent.bucket)

        // 20 minutes old under 10m threshold -> OLDER
        val older = FreshnessScreeningEngine.evaluate(
            orderCreatedAtMs = orderMs,
            attemptCreatedAtMs = orderMs,
            reportedPaymentAtMs = serverMs - 1_200_000L,
            screenshotDisplayedAtMs = null,
            serverReceivedAtMs = serverMs,
            settings = defaultSettings(freshnessSec = 600L)
        )
        assertEquals(FreshnessBucket.OLDER, older.bucket)

        // Same 20 minutes old under raised 30m threshold -> RECENT_LOOKING
        val relaxed = FreshnessScreeningEngine.evaluate(
            orderCreatedAtMs = orderMs,
            attemptCreatedAtMs = orderMs,
            reportedPaymentAtMs = serverMs - 1_200_000L,
            screenshotDisplayedAtMs = null,
            serverReceivedAtMs = serverMs,
            settings = defaultSettings(freshnessSec = 1800L)
        )
        assertEquals(FreshnessBucket.RECENT_LOOKING, relaxed.bucket)

        // Payment before order creation -> BEFORE_ORDER
        val beforeOrder = FreshnessScreeningEngine.evaluate(
            orderCreatedAtMs = orderMs,
            attemptCreatedAtMs = orderMs,
            reportedPaymentAtMs = orderMs - 300_000L,
            screenshotDisplayedAtMs = null,
            serverReceivedAtMs = serverMs,
            settings = defaultSettings()
        )
        assertEquals(FreshnessBucket.BEFORE_ORDER, beforeOrder.bucket)

        // Future timestamp -> FUTURE_DATED
        val futureDated = FreshnessScreeningEngine.evaluate(
            orderCreatedAtMs = orderMs,
            attemptCreatedAtMs = orderMs,
            reportedPaymentAtMs = serverMs + 900_000L,
            screenshotDisplayedAtMs = null,
            serverReceivedAtMs = serverMs,
            settings = defaultSettings()
        )
        assertEquals(FreshnessBucket.FUTURE_DATED, futureDated.bucket)

        // Conflicting screenshot vs reported timestamp -> CONFLICTING_TIMESTAMP
        val conflict = FreshnessScreeningEngine.evaluate(
            orderCreatedAtMs = orderMs,
            attemptCreatedAtMs = orderMs,
            reportedPaymentAtMs = serverMs - 100_000L,
            screenshotDisplayedAtMs = serverMs - 1_000_000L,
            serverReceivedAtMs = serverMs,
            settings = defaultSettings()
        )
        assertEquals(FreshnessBucket.CONFLICTING_TIMESTAMP, conflict.bucket)
    }

    // Test Group E — Statement CSV Reconciliation & RBAC Permissions
    @Test
    fun `group E - statement CSV parser identifies ready, verified, repeated, and mismatched credits and RBAC restricts verification`() {
        val csv = """
            UTR,Amount,Date,Remarks
            435198276512,450.00,29/12/2026,GPay Order 101
            998877665544,300.00,29/12/2026,GPay Order 102
            998877665544,300.00,29/12/2026,Duplicate row in CSV
            112233445566,100.00,29/12/2026,Partial credit mismatch
            555566667777,250.00,29/12/2026,Walk-in credit
        """.trimIndent()

        val subs = listOf(
            baseSubmission(id = "sub_1", amountPaise = 45_000L, ref = "435198276512"),
            baseSubmission(id = "sub_2", amountPaise = 30_000L, ref = "998877665544").copy(orderReference = "BV-2026-102"),
            baseSubmission(id = "sub_3", amountPaise = 20_000L, ref = "112233445566").copy(orderReference = "BV-2026-103")
        )
        val locks = listOf(
            ConfirmedTransactionLock(
                id = "REF_435198276512",
                normalizedReference = "435198276512",
                orderReference = "BV-2026-101",
                confirmedAmountPaise = 45_000L
            )
        )
        val rows = MerchantStatementCsvParser.parseAndReconcile(csv, subs, locks)
        assertEquals(5, rows.size)
        assertEquals("VERIFIED_MATCH", rows[0].matchStatus)
        assertEquals("READY_TO_RECONCILE", rows[1].matchStatus)
        assertEquals("REPEATED_IN_STATEMENT", rows[2].matchStatus)
        assertEquals("AMOUNT_MISMATCH", rows[3].matchStatus)
        assertEquals("UNMATCHED_CREDIT", rows[4].matchStatus)

        // RBAC matrix check
        val catalogPerms = PermissionPolicy.effectivePermissions(BusinessRole.CATALOG_STAFF, emptyMap(), MembershipStatus.ACTIVE, AccountStatus.ACTIVE)
        val readonlyPerms = PermissionPolicy.effectivePermissions(BusinessRole.READ_ONLY, emptyMap(), MembershipStatus.ACTIVE, AccountStatus.ACTIVE)
        val ownerPerms = PermissionPolicy.effectivePermissions(BusinessRole.OWNER, emptyMap(), MembershipStatus.ACTIVE, AccountStatus.ACTIVE)
        val managerPerms = PermissionPolicy.effectivePermissions(BusinessRole.MANAGER, emptyMap(), MembershipStatus.ACTIVE, AccountStatus.ACTIVE)
        val managerVerifyGranted = PermissionPolicy.effectivePermissions(
            BusinessRole.MANAGER,
            mapOf(PermissionKey.PAYMENTS_VERIFY.wireKey to true),
            MembershipStatus.ACTIVE,
            AccountStatus.ACTIVE
        )

        assertFalse(catalogPerms.contains(PermissionKey.PAYMENTS_VERIFY))
        assertFalse(catalogPerms.contains(PermissionKey.PAYMENTS_EVIDENCE_READ))
        assertFalse(readonlyPerms.contains(PermissionKey.PAYMENTS_VERIFY))
        assertTrue(ownerPerms.contains(PermissionKey.PAYMENTS_SETTINGS_MANAGE))
        assertTrue(managerPerms.contains(PermissionKey.PAYMENTS_SUBMISSIONS_READ))
        assertFalse(managerPerms.contains(PermissionKey.PAYMENTS_VERIFY))
        assertTrue(managerVerifyGranted.contains(PermissionKey.PAYMENTS_VERIFY))
        assertFalse(managerPerms.contains(PermissionKey.PAYMENTS_SETTINGS_MANAGE))
    }
}
