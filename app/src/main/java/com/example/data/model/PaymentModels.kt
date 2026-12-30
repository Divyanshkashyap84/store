package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class PaymentLifecycleState(val wireValue: String, val label: String) {
    CREATED("CREATED", "Created"),
    QR_DISPLAYED("QR_DISPLAYED", "QR Displayed"),
    AWAITING_EVIDENCE("AWAITING_EVIDENCE", "Awaiting Evidence"),
    EVIDENCE_SUBMITTED("EVIDENCE_SUBMITTED", "Evidence Submitted"),
    PROCESSING("PROCESSING", "Processing"),
    SCREENING_COMPLETE("SCREENING_COMPLETE", "Screening Complete"),
    NEEDS_REVIEW("NEEDS_REVIEW", "Needs Review"),
    POSSIBLE_DUPLICATE("POSSIBLE_DUPLICATE", "Possible Duplicate"),
    MERCHANT_CHECK_REQUIRED("MERCHANT_CHECK_REQUIRED", "Merchant Check Required"),
    AWAITING_SECOND_APPROVAL("AWAITING_SECOND_APPROVAL", "Awaiting 2nd Approval"),
    MERCHANT_CONFIRMED("MERCHANT_CONFIRMED", "Merchant Confirmed"),
    VERIFIED("VERIFIED", "Verified"),
    REJECTED("REJECTED", "Rejected"),
    EXPIRED("EXPIRED", "Expired"),
    CANCELLED("CANCELLED", "Cancelled"),
    DISPUTED("DISPUTED", "Disputed");

    companion object {
        fun fromWire(raw: String?): PaymentLifecycleState =
            entries.firstOrNull { it.wireValue == raw } ?: CREATED
    }
}

enum class QrVersionStatus(val wireValue: String, val label: String) {
    PENDING_APPROVAL("PENDING_APPROVAL", "Pending Owner Approval"),
    ACTIVE("ACTIVE", "Active"),
    INACTIVE("INACTIVE", "Inactive"),
    REPLACED("REPLACED", "Replaced (Historical)"),
    ARCHIVED("ARCHIVED", "Archived");

    companion object {
        fun fromWire(raw: String?): QrVersionStatus =
            entries.firstOrNull { it.wireValue == raw } ?: INACTIVE
    }
}

enum class RiskLevel(val wireValue: String, val label: String) {
    LOW("LOW", "Low Risk"),
    MEDIUM("MEDIUM", "Medium Risk"),
    HIGH("HIGH", "High Risk"),
    CRITICAL("CRITICAL", "Critical Risk");

    companion object {
        fun fromWire(raw: String?): RiskLevel =
            entries.firstOrNull { it.wireValue == raw } ?: MEDIUM
    }
}

enum class FreshnessBucket(val wireValue: String, val label: String) {
    RECENT_LOOKING("RECENT_LOOKING", "Recent-Looking"),
    OLDER("OLDER", "Older Than Threshold"),
    BEFORE_ORDER("BEFORE_ORDER", "Before Order Creation"),
    FUTURE_DATED("FUTURE_DATED", "Future-Dated"),
    MISSING_TIMESTAMP("MISSING_TIMESTAMP", "Missing Timestamp"),
    CONFLICTING_TIMESTAMP("CONFLICTING_TIMESTAMP", "Conflicting Timestamp"),
    POSSIBLY_DELAYED("POSSIBLY_DELAYED", "Possibly Delayed Upload");

    companion object {
        fun fromWire(raw: String?): FreshnessBucket =
            entries.firstOrNull { it.wireValue == raw } ?: MISSING_TIMESTAMP
    }
}

enum class AmountMatchOutcome(val wireValue: String, val label: String) {
    EXACT_MATCH("EXACT_MATCH", "Exact Amount Match"),
    UNDERPAYMENT("UNDERPAYMENT", "Underpayment"),
    OVERPAYMENT("OVERPAYMENT", "Overpayment (Manual Review)"),
    MISSING_AMOUNT("MISSING_AMOUNT", "Amount Missing"),
    MISMATCH("MISMATCH", "Amount Mismatch");

    companion object {
        fun fromWire(raw: String?): AmountMatchOutcome =
            entries.firstOrNull { it.wireValue == raw } ?: MISSING_AMOUNT
    }
}

enum class MatchDimensionOutcome(val wireValue: String, val label: String) {
    EXACT_MATCH("EXACT_MATCH", "Exact Match"),
    STRONG_MATCH("STRONG_MATCH", "Strong Match"),
    PARTIAL_MATCH("PARTIAL_MATCH", "Partial Match"),
    MISMATCH("MISMATCH", "Mismatch"),
    MISSING_INFO("MISSING_INFO", "Missing Information"),
    UNVERIFIABLE("UNVERIFIABLE", "Unverifiable");

    companion object {
        fun fromWire(raw: String?): MatchDimensionOutcome =
            entries.firstOrNull { it.wireValue == raw } ?: UNVERIFIABLE
    }
}

enum class ReferenceHistoryCategory(val wireValue: String, val label: String) {
    NEVER_SEEN_BEFORE("NEVER_SEEN_BEFORE", "Never Seen Before"),
    PREVIOUSLY_SUBMITTED("PREVIOUSLY_SUBMITTED", "Previously Submitted"),
    PREVIOUSLY_VERIFIED("PREVIOUSLY_VERIFIED", "Previously Verified"),
    ASSOCIATED_WITH_ANOTHER_ORDER("ASSOCIATED_WITH_ANOTHER_ORDER", "Associated With Another Order"),
    PREVIOUSLY_REJECTED("PREVIOUSLY_REJECTED", "Previously Rejected"),
    REFERENCE_NOT_EXTRACTED("REFERENCE_NOT_EXTRACTED", "Reference Not Extracted");

    companion object {
        fun fromWire(raw: String?): ReferenceHistoryCategory =
            entries.firstOrNull { it.wireValue == raw } ?: REFERENCE_NOT_EXTRACTED
    }
}

enum class EvidenceIntegrityResult(val wireValue: String, val label: String) {
    NO_NOTABLE_INCONSISTENCIES("NO_NOTABLE_INCONSISTENCIES", "No Notable Inconsistencies"),
    LOW_CONFIDENCE_EVIDENCE("LOW_CONFIDENCE_EVIDENCE", "Low-Confidence Evidence"),
    SIMILAR_PREVIOUSLY_SUBMITTED_IMAGE("SIMILAR_PREVIOUSLY_SUBMITTED_IMAGE", "Similar Previously Submitted Image"),
    EXACT_DUPLICATE_IMAGE("EXACT_DUPLICATE_IMAGE", "Exact Duplicate Image"),
    CONFLICTING_TRANSACTION_INFO("CONFLICTING_TRANSACTION_INFO", "Conflicting Transaction Information"),
    SUSPECTED_IMAGE_MANIPULATION("SUSPECTED_IMAGE_MANIPULATION", "Suspected Manipulation Indicators"),
    CANNOT_DETERMINE("CANNOT_DETERMINE", "Cannot Determine");

    companion object {
        fun fromWire(raw: String?): EvidenceIntegrityResult =
            entries.firstOrNull { it.wireValue == raw } ?: CANNOT_DETERMINE
    }
}

enum class MerchantVerificationSource(val wireValue: String, val label: String) {
    OFFICIAL_MERCHANT_UPI_APP("OFFICIAL_MERCHANT_UPI_APP", "Official Merchant UPI App History"),
    OFFICIAL_BANK_HISTORY("OFFICIAL_BANK_HISTORY", "Official Bank Account History"),
    MERCHANT_STATEMENT_CSV("MERCHANT_STATEMENT_CSV", "Original Merchant Statement (CSV)"),
    AUTHORIZED_MERCHANT_RECORD("AUTHORIZED_MERCHANT_RECORD", "Authorized Merchant-Side Record");

    companion object {
        fun fromWire(raw: String?): MerchantVerificationSource =
            entries.firstOrNull { it.wireValue == raw } ?: OFFICIAL_MERCHANT_UPI_APP
    }
}

enum class PaymentQueueTab(val label: String) {
    ALL("ALL"),
    NEW("NEW"),
    PROCESSING("PROCESSING"),
    NEEDS_REVIEW("NEEDS REVIEW"),
    POSSIBLE_DUPLICATE("POSSIBLE DUPLICATE"),
    HIGH_RISK("HIGH RISK"),
    READY_FOR_MERCHANT_CHECK("READY FOR MERCHANT CHECK"),
    VERIFIED("VERIFIED"),
    REJECTED("REJECTED"),
    EXPIRED("EXPIRED")
}

@Keep
@IgnoreExtraProperties
data class MerchantQrVersion(
    @DocumentId val id: String = "",
    val businessId: String = "",
    val versionNumber: Int = 1,
    val originalAssetFilename: String = "",
    val assetSourceType: String = "BUNDLED_OFFICIAL_ASSET",
    val qrImageDataUri: String = "",
    val fileSha256: String = "",
    val decodedPayload: String = "",
    val merchantName: String = "",
    val merchantVpa: String = "",
    val currency: String = "INR",
    val embeddedAmountPaise: Long = 0L,
    val hasFixedAmount: Boolean = false,
    val qrFormat: String = "STATIC_UPI_QR",
    val qrReadability: String = "READABLE",
    val validationStatus: String = "VALID_UPI_PAYLOAD",
    val ownerApprovalStatus: String = "APPROVED",
    val qrStatus: String = QrVersionStatus.ACTIVE.wireValue,
    val uploadedBy: String = "",
    val approvedBy: String = "",
    val approvedAt: Timestamp? = null,
    val activatedAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val qrStatusEnum: QrVersionStatus get() = QrVersionStatus.fromWire(qrStatus)
}

@Keep
@IgnoreExtraProperties
data class MerchantPaymentSettings(
    @DocumentId val id: String = "primary",
    val businessId: String = "",
    val activeQrVersionId: String = "",
    val merchantDisplayName: String = "Divyansh Kashyap",
    val merchantVpa: String = "divyanshkashyap852-1@oksbi",
    val paymentInstructions: String = "Scan the official BAJRANG VEGETABLE static UPI QR, verify payee name Divyansh Kashyap, pay the exact order amount, and submit your successful payment screenshot & UTR.",
    val freshnessThresholdSeconds: Long = 600L, // 10 minutes initial default
    val maximumSubmissionAgeSeconds: Long = 7200L, // 2 hours routine review cutoff
    val timestampToleranceSeconds: Long = 300L, // 5 min clock tolerance
    val ocrEnabled: Boolean = true,
    val aiScreeningEnabled: Boolean = true,
    val duplicateCheckEnabled: Boolean = true,
    val exactImageMatchingEnabled: Boolean = true,
    val perceptualImageMatchingEnabled: Boolean = true,
    val metadataScreeningEnabled: Boolean = true,
    val highRiskReviewRequired: Boolean = true,
    val dualApprovalEnabled: Boolean = true,
    val dualApprovalThresholdPaise: Long = 200_000L, // Optional 2-person approval above ₹2,000
    val evidenceRetentionDays: Int = 180,
    val customerRetryLimit: Int = 3,
    val maxUploadSizeBytes: Int = 5 * 1024 * 1024,
    val paymentSubmissionEnabled: Boolean = true,
    val notifyOnNewSubmission: Boolean = true,
    val notifyOnMismatch: Boolean = true,
    val notifyOnDuplicate: Boolean = true,
    val notifyOnHighRisk: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PublicPaymentConfig(
    @DocumentId val id: String = "primary",
    val businessId: String = "",
    val activeQrVersionId: String = "",
    val qrImageDataUri: String = "",
    val merchantDisplayName: String = "",
    val merchantVpa: String = "",
    val paymentInstructions: String = "",
    val paymentSubmissionEnabled: Boolean = false,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PaymentIntent(
    @DocumentId val id: String = "",
    val businessId: String = "",
    val orderId: String = "",
    val orderReference: String = "",
    val orderStatus: String = "PAYMENT_REVIEW",
    val customerUserId: String = "",
    val customerName: String = "",
    val customerMobileMasked: String = "",
    val expectedAmountPaise: Long = 0L,
    val currency: String = "INR",
    val merchantQrVersionId: String = "",
    val expectedMerchantName: String = "",
    val expectedMerchantVpa: String = "",
    val status: String = PaymentLifecycleState.AWAITING_EVIDENCE.wireValue,
    val retryCount: Int = 0,
    val latestSubmissionId: String = "",
    val orderCreatedAt: Timestamp? = null,
    val expiresAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val statusEnum: PaymentLifecycleState get() = PaymentLifecycleState.fromWire(status)
}

@Keep
@IgnoreExtraProperties
data class PaymentSubmission(
    @DocumentId val id: String = "",
    val businessId: String = "",
    val paymentIntentId: String = "",
    val orderReference: String = "",
    val customerUserId: String = "",
    val customerNameSnapshot: String = "",
    val claimedPayerName: String = "",
    val claimedTransactionReference: String = "",
    val claimedAmountPaise: Long = 0L,
    val expectedAmountPaise: Long = 0L,
    val expectedMerchantName: String = "",
    val expectedMerchantVpa: String = "",
    val originalFilename: String = "",
    val fileFormat: String = "image/jpeg",
    val fileSizeBytes: Int = 0,
    val imageWidth: Int = 0,
    val imageHeight: Int = 0,
    val originalEvidenceDataUri: String = "",
    val screenshotSha256: String = "",
    val screenshotPerceptualHash: String = "",
    val exifTimestamp: String = "",
    val exifSoftware: String = "",
    val exifDevice: String = "",
    val reportedPaymentAt: Timestamp? = null,
    val serverReceivedAt: Timestamp? = null,
    val orderCreatedAt: Timestamp? = null,
    val submissionStatus: String = PaymentLifecycleState.EVIDENCE_SUBMITTED.wireValue,
    val riskLevel: String = RiskLevel.MEDIUM.wireValue,
    val freshnessBucket: String = FreshnessBucket.MISSING_TIMESTAMP.wireValue,
    val duplicateStatus: String = ReferenceHistoryCategory.REFERENCE_NOT_EXTRACTED.wireValue,
    val firstApprovedByUserId: String = "",
    val firstApprovedAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val statusEnum: PaymentLifecycleState get() = PaymentLifecycleState.fromWire(submissionStatus)
    val riskLevelEnum: RiskLevel get() = RiskLevel.fromWire(riskLevel)
    val freshnessBucketEnum: FreshnessBucket get() = FreshnessBucket.fromWire(freshnessBucket)
    val duplicateStatusEnum: ReferenceHistoryCategory get() = ReferenceHistoryCategory.fromWire(duplicateStatus)
}

@Keep
@IgnoreExtraProperties
data class ExtractedFieldDetail(
    val value: String = "",
    val ocrConfidence: Double = 0.0,
    val verificationStatus: String = "UNVERIFIED",
    val sourceImageRegion: String = "",
    val humanCorrectionStatus: String = "NONE",
    val humanCorrectedValue: String = ""
)

@Keep
@IgnoreExtraProperties
data class PaymentExtraction(
    @DocumentId val id: String = "",
    val businessId: String = "",
    val submissionId: String = "",
    val ocrEngine: String = "gemini-4-hydrogen",
    val ocrEngineVersion: String = "1.0",
    val transactionSuccessStatus: String = "UNKNOWN",
    val extractedAmountPaise: Long = 0L,
    val extractedMerchantName: String = "",
    val extractedMerchantVpa: String = "",
    val extractedPayerName: String = "",
    val extractedTransactionReference: String = "UNKNOWN",
    val extractedUtrOrRrn: String = "UNKNOWN",
    val extractedUpiAppName: String = "",
    val extractedPaymentAt: Timestamp? = null,
    val extractedCurrency: String = "INR",
    val overallConfidence: Double = 0.0,
    val fieldConfidence: Map<String, Map<String, Any?>> = emptyMap(),
    val humanCorrections: Map<String, String> = emptyMap(),
    val rawOcrTextSecure: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PaymentReferenceRegistryEntry(
    @DocumentId val id: String = "",
    val businessId: String = "",
    val normalizedReference: String = "",
    val rawReference: String = "",
    val referenceType: String = "UPI_UTR",
    val paymentNetwork: String = "UPI",
    val paymentSubmissionId: String = "",
    val paymentIntentId: String = "",
    val orderReference: String = "",
    val verifiedTransactionId: String = "",
    val referenceStatus: String = ReferenceHistoryCategory.NEVER_SEEN_BEFORE.wireValue,
    @ServerTimestamp val firstSeenAt: Timestamp? = null,
    @ServerTimestamp val lastSeenAt: Timestamp? = null
) {
    val referenceStatusEnum: ReferenceHistoryCategory get() = ReferenceHistoryCategory.fromWire(referenceStatus)
}

@Keep
@IgnoreExtraProperties
data class ConfirmedTransactionLock(
    @DocumentId val id: String = "",
    val businessId: String = "",
    val normalizedReference: String = "",
    val paymentIntentId: String = "",
    val submissionId: String = "",
    val orderReference: String = "",
    val confirmedAmountPaise: Long = 0L,
    val confirmationId: String = "",
    val confirmedBy: String = "",
    @ServerTimestamp val confirmedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PaymentRiskAssessment(
    @DocumentId val id: String = "",
    val businessId: String = "",
    val submissionId: String = "",
    val deterministicChecks: Map<String, Any?> = emptyMap(),
    val aiAssessment: Map<String, Any?> = emptyMap(),
    val riskLevel: String = RiskLevel.MEDIUM.wireValue,
    val reasonCodes: List<String> = emptyList(),
    val signals: List<String> = emptyList(),
    val recommendedAction: String = "manual_merchant_verification",
    val aiExplanation: String = "",
    val engineVersion: String = "2.0.0",
    val humanReviewOutcome: String = "PENDING",
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    val riskLevelEnum: RiskLevel get() = RiskLevel.fromWire(riskLevel)
}

@Keep
@IgnoreExtraProperties
data class MerchantTransactionConfirmation(
    @DocumentId val id: String = "",
    val businessId: String = "",
    val paymentIntentId: String = "",
    val submissionId: String = "",
    val merchantReference: String = "",
    val confirmedAmountPaise: Long = 0L,
    val transactionDate: String = "",
    val transactionTime: String = "",
    val confirmationSource: String = MerchantVerificationSource.OFFICIAL_MERCHANT_UPI_APP.wireValue,
    val merchantAccountConfirmed: Boolean = true,
    val verificationNotes: String = "",
    val verifiedBy: String = "",
    val verifiedByName: String = "",
    val secondApproverUserId: String = "",
    val secondApproverName: String = "",
    @ServerTimestamp val verifiedAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PaymentVerificationEvent(
    @DocumentId val id: String = "",
    val businessId: String = "",
    val paymentIntentId: String = "",
    val paymentSubmissionId: String = "",
    val previousStatus: String = "",
    val newStatus: String = "",
    val action: String = "",
    val reason: String = "",
    val actorUserId: String = "",
    val actorName: String = "",
    @ServerTimestamp val eventTimestamp: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PaymentEvidenceDuplicate(
    @DocumentId val id: String = "",
    val businessId: String = "",
    val currentSubmissionId: String = "",
    val matchedSubmissionId: String = "",
    val duplicateType: String = "EXACT_SHA256",
    val similarityScore: Double = 1.0,
    val investigationStatus: String = "OPEN",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PaymentReconciliationImport(
    @DocumentId val id: String = "",
    val businessId: String = "",
    val filename: String = "",
    val fileSha256: String = "",
    val importedBy: String = "",
    val importedByName: String = "",
    val importStatus: String = "COMPLETED",
    val recordsProcessed: Int = 0,
    val recordsMatched: Int = 0,
    val recordsUnmatched: Int = 0,
    val mismatchCount: Int = 0,
    val duplicateReferenceCount: Int = 0,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PaymentNotification(
    @DocumentId val id: String = "",
    val businessId: String = "",
    val submissionId: String = "",
    val notificationType: String = "",
    val title: String = "",
    val message: String = "",
    val severity: String = RiskLevel.LOW.wireValue,
    val read: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null
)

data class StatementReconciliationRow(
    val lineNumber: Int,
    val rawReference: String,
    val normalizedReference: String,
    val amountPaise: Long,
    val transactionDate: String,
    val remarks: String,
    val matchStatus: String,
    val matchedSubmissionId: String? = null,
    val matchedOrderReference: String? = null,
    val detail: String = ""
)

data class PaymentQueueItem(
    val submission: PaymentSubmission,
    val intent: PaymentIntent?,
    val extraction: PaymentExtraction?,
    val riskAssessment: PaymentRiskAssessment?,
    val confirmation: MerchantTransactionConfirmation?,
    val duplicates: List<PaymentEvidenceDuplicate> = emptyList()
)

data class PaymentDashboardMetrics(
    val todaysSubmissions: Int = 0,
    val pendingVerification: Int = 0,
    val evidenceProcessing: Int = 0,
    val verifiedPayments: Int = 0,
    val rejectedPayments: Int = 0,
    val potentialDuplicateRefs: Int = 0,
    val amountMismatchAlerts: Int = 0,
    val merchantMismatchAlerts: Int = 0,
    val highRiskSubmissions: Int = 0,
    val olderEvidenceCount: Int = 0,
    val missingReferencesCount: Int = 0,
    val totalVerifiedPaise: Long = 0L
)

data class PaymentQueueFilter(
    val tab: PaymentQueueTab = PaymentQueueTab.ALL,
    val query: String = "",
    val minAmountPaise: Long? = null,
    val maxAmountPaise: Long? = null,
    val startDateMillis: Long? = null,
    val endDateMillis: Long? = null,
    val sortOldestUnresolvedFirst: Boolean = false
)

data class PaymentWorkspaceState(
    val qrVersions: List<MerchantQrVersion> = emptyList(),
    val settings: MerchantPaymentSettings = MerchantPaymentSettings(),
    val intents: List<PaymentIntent> = emptyList(),
    val submissions: List<PaymentSubmission> = emptyList(),
    val extractions: List<PaymentExtraction> = emptyList(),
    val registryEntries: List<PaymentReferenceRegistryEntry> = emptyList(),
    val confirmedLocks: List<ConfirmedTransactionLock> = emptyList(),
    val riskAssessments: List<PaymentRiskAssessment> = emptyList(),
    val confirmations: List<MerchantTransactionConfirmation> = emptyList(),
    val verificationEvents: List<PaymentVerificationEvent> = emptyList(),
    val evidenceDuplicates: List<PaymentEvidenceDuplicate> = emptyList(),
    val reconciliationImports: List<PaymentReconciliationImport> = emptyList(),
    val notifications: List<PaymentNotification> = emptyList(),
    val isLoading: Boolean = true
) {
    val activeQr: MerchantQrVersion?
        get() = qrVersions.firstOrNull { it.id == settings.activeQrVersionId }
            ?: qrVersions.firstOrNull { it.qrStatusEnum == QrVersionStatus.ACTIVE }
}

data class AiScreeningResult(
    val paymentAttemptId: String = "",
    val evidenceQuality: String = "unreadable",
    val ocrConfidence: Double = 0.0,
    val expectedAmountMatch: Boolean = false,
    val displayedMerchantMatch: Boolean = false,
    val transactionReferencePresent: Boolean = false,
    val duplicateReference: Boolean = false,
    val exactImageDuplicate: Boolean = false,
    val similarImageWarning: Boolean = false,
    val timestampConsistency: String = "missing",
    val freshnessBucket: String = FreshnessBucket.MISSING_TIMESTAMP.wireValue,
    val payerNameConsistency: String = "needs_review",
    val metadataStatus: String = "unavailable",
    val merchantTransactionConfirmed: Boolean = false, // Always false from AI — AI can never confirm
    val riskLevel: String = RiskLevel.MEDIUM.wireValue,
    val recommendedAction: String = "manual_merchant_verification",
    val reasonCodes: List<String> = emptyList(),
    val explanation: String = "",
    val transactionSuccessStatus: String = "UNKNOWN",
    val extractedAmountPaise: Long = 0L,
    val extractedCurrency: String = "INR",
    val extractedTransactionReference: String = "UNKNOWN",
    val extractedUtrOrRrn: String = "UNKNOWN",
    val extractedMerchantName: String = "",
    val extractedMerchantVpa: String = "",
    val extractedPayerName: String = "",
    val extractedUpiAppName: String = "",
    val extractedTimestampIso: String = "",
    val rawOcrText: String = "",
    val aiServiceAvailable: Boolean = true
)
