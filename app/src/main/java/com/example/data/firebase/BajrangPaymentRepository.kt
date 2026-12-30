package com.example.data.firebase

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import com.example.R
import com.example.data.ai.PaymentAiScreeningService
import com.example.data.model.AiScreeningResult
import com.example.data.model.CatalogProduct
import com.example.data.model.ConfirmedTransactionLock
import com.example.data.model.CustomerRecord
import com.example.data.model.MerchantPaymentSettings
import com.example.data.model.MerchantQrVersion
import com.example.data.model.MerchantTransactionConfirmation
import com.example.data.model.MerchantVerificationSource
import com.example.data.model.MovementType
import com.example.data.model.NotificationLang
import com.example.data.model.OrderPaymentStatus
import com.example.data.model.OrderRecord
import com.example.data.model.OrderReservationRecord
import com.example.data.model.OrderSettings
import com.example.data.model.OrderStatus
import com.example.data.model.PaymentEvidenceDuplicate
import com.example.data.model.PaymentExtraction
import com.example.data.model.PaymentIntent
import com.example.data.model.PaymentLifecycleState
import com.example.data.model.PaymentNotification
import com.example.data.model.PaymentReconciliationImport
import com.example.data.model.PaymentReferenceRegistryEntry
import com.example.data.model.PaymentRiskAssessment
import com.example.data.model.PaymentSubmission
import com.example.data.model.PaymentVerificationEvent
import com.example.data.model.PaymentWorkspaceState
import com.example.data.model.PermissionKey
import com.example.data.model.Phase1Workspace
import com.example.data.model.QrVersionStatus
import com.example.data.model.ReferenceHistoryCategory
import com.example.data.model.ReservationStatus
import com.example.data.model.RiskLevel
import com.example.data.model.StatementReconciliationRow
import com.example.util.AuditSanitizer
import com.example.util.CurrencyMath
import com.example.util.DecodedQrResult
import com.example.util.DeterministicVerificationRules
import com.example.util.EvidenceCryptoAndHash
import com.example.util.MerchantStatementCsvParser
import com.example.util.NotificationTemplateEngine
import com.example.util.OfficialMerchantQrSeed
import com.example.util.OrderValidationEngine
import com.example.util.AppSessionManager
import com.example.util.UpiReferenceNormalizer
import com.google.firebase.Timestamp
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
import java.util.UUID

class BajrangPaymentRepository(
    context: Context,
    private val firestore: FirebaseFirestore = BajrangPhase1Repository.createConfiguredFirestore(context),
    private val activeUserIdProvider: () -> String = { AppSessionManager.activeUidOrFallback() },
    private val aiScreeningService: PaymentAiScreeningService = PaymentAiScreeningService()
) {
    private val appContext = context.applicationContext

    private fun requireUserId(): String =
        activeUserIdProvider().takeIf { it.isNotBlank() }
            ?: throw SecurityException("Active operator session is required.")

    private fun requirePerm(workspace: Phase1Workspace, perm: PermissionKey) {
        if (!workspace.effectivePermissions.contains(perm)) {
            throw SecurityException("Missing required payment permission: ${perm.wireKey}")
        }
    }

    private fun bizDoc(businessId: String) = firestore.collection("businesses").document(businessId)

    fun observePaymentWorkspace(businessId: String, permissions: Set<PermissionKey>): Flow<PaymentWorkspaceState> = callbackFlow {
        val canQr = permissions.contains(PermissionKey.PAYMENTS_QR_READ)
        val canSubs = permissions.contains(PermissionKey.PAYMENTS_SUBMISSIONS_READ)
        val canScreen = permissions.contains(PermissionKey.PAYMENTS_SCREENING_READ)
        val canRecon = permissions.contains(PermissionKey.PAYMENTS_RECONCILIATION_READ)
        val canAudit = permissions.contains(PermissionKey.PAYMENTS_AUDIT_READ)

        if (!canQr && !canSubs && !canScreen && !canRecon && !canAudit) {
            trySend(PaymentWorkspaceState(isLoading = false))
            awaitClose { }
            return@callbackFlow
        }

        var state = PaymentWorkspaceState(isLoading = true)
        val regs = mutableListOf<ListenerRegistration>()

        fun emitState() {
            trySend(state.copy(isLoading = false))
        }

        if (canQr) {
            regs += bizDoc(businessId).collection("merchantQrVersions")
                .orderBy("versionNumber", Query.Direction.DESCENDING)
                .addSnapshotListener { snap, err ->
                    if (err != null) {
                        handleFirestoreError(err, OperationType.LIST, "businesses/$businessId/merchantQrVersions")
                        emitState()
                        return@addSnapshotListener
                    }
                    if (snap != null) {
                        state = state.copy(qrVersions = snap.toObjects(MerchantQrVersion::class.java))
                        emitState()
                    }
                }
        }

        if (canQr || canSubs || permissions.contains(PermissionKey.PAYMENTS_SETTINGS_MANAGE)) {
            regs += bizDoc(businessId).collection("merchantPaymentSettings").document("primary")
                .addSnapshotListener { snap, err ->
                    if (err != null) {
                        handleFirestoreError(err, OperationType.GET, "businesses/$businessId/merchantPaymentSettings/primary")
                        emitState()
                        return@addSnapshotListener
                    }
                    if (snap != null && snap.exists()) {
                        snap.toObject(MerchantPaymentSettings::class.java)?.let {
                            state = state.copy(settings = it)
                        }
                    }
                    emitState()
                }
        }

        if (canSubs) {
            regs += bizDoc(businessId).collection("paymentIntents")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(250)
                .addSnapshotListener { snap, err ->
                    if (err != null) {
                        handleFirestoreError(err, OperationType.LIST, "businesses/$businessId/paymentIntents")
                        emitState()
                        return@addSnapshotListener
                    }
                    if (snap != null) {
                        state = state.copy(intents = snap.toObjects(PaymentIntent::class.java))
                        emitState()
                    }
                }
            regs += bizDoc(businessId).collection("paymentSubmissions")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(250)
                .addSnapshotListener { snap, err ->
                    if (err != null) {
                        handleFirestoreError(err, OperationType.LIST, "businesses/$businessId/paymentSubmissions")
                        emitState()
                        return@addSnapshotListener
                    }
                    if (snap != null) {
                        state = state.copy(submissions = snap.toObjects(PaymentSubmission::class.java))
                        emitState()
                    }
                }
            regs += bizDoc(businessId).collection("paymentNotifications")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(100)
                .addSnapshotListener { snap, err ->
                    if (err != null) {
                        handleFirestoreError(err, OperationType.LIST, "businesses/$businessId/paymentNotifications")
                        emitState()
                        return@addSnapshotListener
                    }
                    if (snap != null) {
                        state = state.copy(notifications = snap.toObjects(PaymentNotification::class.java))
                        emitState()
                    }
                }
        }

        if (canScreen) {
            regs += bizDoc(businessId).collection("paymentExtractions")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(250)
                .addSnapshotListener { snap, err ->
                    if (err != null) {
                        handleFirestoreError(err, OperationType.LIST, "businesses/$businessId/paymentExtractions")
                        emitState()
                        return@addSnapshotListener
                    }
                    if (snap != null) {
                        state = state.copy(extractions = snap.toObjects(PaymentExtraction::class.java))
                        emitState()
                    }
                }
            regs += bizDoc(businessId).collection("paymentRiskAssessments")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(250)
                .addSnapshotListener { snap, err ->
                    if (err != null) {
                        handleFirestoreError(err, OperationType.LIST, "businesses/$businessId/paymentRiskAssessments")
                        emitState()
                        return@addSnapshotListener
                    }
                    if (snap != null) {
                        state = state.copy(riskAssessments = snap.toObjects(PaymentRiskAssessment::class.java))
                        emitState()
                    }
                }
            regs += bizDoc(businessId).collection("paymentEvidenceDuplicates")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(250)
                .addSnapshotListener { snap, err ->
                    if (err != null) {
                        handleFirestoreError(err, OperationType.LIST, "businesses/$businessId/paymentEvidenceDuplicates")
                        emitState()
                        return@addSnapshotListener
                    }
                    if (snap != null) {
                        state = state.copy(evidenceDuplicates = snap.toObjects(PaymentEvidenceDuplicate::class.java))
                        emitState()
                    }
                }
        }

        if (canRecon || canScreen) {
            regs += bizDoc(businessId).collection("paymentReferenceRegistry")
                .orderBy("lastSeenAt", Query.Direction.DESCENDING)
                .limit(300)
                .addSnapshotListener { snap, err ->
                    if (err != null) {
                        handleFirestoreError(err, OperationType.LIST, "businesses/$businessId/paymentReferenceRegistry")
                        emitState()
                        return@addSnapshotListener
                    }
                    if (snap != null) {
                        state = state.copy(registryEntries = snap.toObjects(PaymentReferenceRegistryEntry::class.java))
                        emitState()
                    }
                }
        }

        if (canRecon || permissions.contains(PermissionKey.PAYMENTS_VERIFY)) {
            regs += bizDoc(businessId).collection("confirmedTransactions")
                .orderBy("confirmedAt", Query.Direction.DESCENDING)
                .limit(300)
                .addSnapshotListener { snap, err ->
                    if (err != null) {
                        handleFirestoreError(err, OperationType.LIST, "businesses/$businessId/confirmedTransactions")
                        emitState()
                        return@addSnapshotListener
                    }
                    if (snap != null) {
                        state = state.copy(confirmedLocks = snap.toObjects(ConfirmedTransactionLock::class.java))
                        emitState()
                    }
                }
            regs += bizDoc(businessId).collection("merchantTransactionConfirmations")
                .orderBy("verifiedAt", Query.Direction.DESCENDING)
                .limit(250)
                .addSnapshotListener { snap, err ->
                    if (err != null) {
                        handleFirestoreError(err, OperationType.LIST, "businesses/$businessId/merchantTransactionConfirmations")
                        emitState()
                        return@addSnapshotListener
                    }
                    if (snap != null) {
                        state = state.copy(confirmations = snap.toObjects(MerchantTransactionConfirmation::class.java))
                        emitState()
                    }
                }
        }

        if (canRecon) {
            regs += bizDoc(businessId).collection("paymentReconciliationImports")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(50)
                .addSnapshotListener { snap, err ->
                    if (err != null) {
                        handleFirestoreError(err, OperationType.LIST, "businesses/$businessId/paymentReconciliationImports")
                        emitState()
                        return@addSnapshotListener
                    }
                    if (snap != null) {
                        state = state.copy(reconciliationImports = snap.toObjects(PaymentReconciliationImport::class.java))
                        emitState()
                    }
                }
        }

        if (canAudit || canSubs) {
            regs += bizDoc(businessId).collection("paymentVerificationEvents")
                .orderBy("eventTimestamp", Query.Direction.DESCENDING)
                .limit(300)
                .addSnapshotListener { snap, err ->
                    if (err != null) {
                        handleFirestoreError(err, OperationType.LIST, "businesses/$businessId/paymentVerificationEvents")
                        emitState()
                        return@addSnapshotListener
                    }
                    if (snap != null) {
                        state = state.copy(verificationEvents = snap.toObjects(PaymentVerificationEvent::class.java))
                        emitState()
                    }
                }
        }

        awaitClose { regs.forEach { it.remove() } }
    }

    suspend fun ensureOfficialQrInitialized(workspace: Phase1Workspace): Result<Boolean> {
        return try {
            val uid = requireUserId()
            requirePerm(workspace, PermissionKey.PAYMENTS_QR_MANAGE)
            val businessId = workspace.business.id
            val existing = bizDoc(businessId).collection("merchantQrVersions").limit(1).get().await()
            if (!existing.isEmpty) return Result.success(false)

            val rawBytes = OfficialMerchantQrSeed.loadBundledOfficialQrBytes(appContext)
                ?: return Result.failure(IllegalStateException("Official merchant QR asset missing from bundled raw resources."))
            val sha256 = EvidenceCryptoAndHash.sha256Hex(rawBytes)
            val dataUri = "data:image/jpeg;base64," + Base64.encodeToString(rawBytes, Base64.NO_WRAP)
            val now = FieldValue.serverTimestamp()
            val qrVersionId = "qr_v1_official"

            val qrVersion = hashMapOf(
                "businessId" to businessId,
                "versionNumber" to 1,
                "originalAssetFilename" to OfficialMerchantQrSeed.ASSET_FILENAME,
                "assetSourceType" to "BUNDLED_OFFICIAL_ASSET",
                "qrImageDataUri" to dataUri,
                "fileSha256" to sha256,
                "decodedPayload" to OfficialMerchantQrSeed.CANONICAL_UPI_PAYLOAD,
                "merchantName" to OfficialMerchantQrSeed.VERIFIED_MERCHANT_NAME,
                "merchantVpa" to OfficialMerchantQrSeed.VERIFIED_MERCHANT_VPA,
                "currency" to "INR",
                "embeddedAmountPaise" to 0L,
                "hasFixedAmount" to false,
                "qrFormat" to "STATIC_UPI_QR",
                "qrReadability" to "READABLE",
                "validationStatus" to "VALID_UPI_PAYLOAD",
                "ownerApprovalStatus" to "APPROVED",
                "qrStatus" to QrVersionStatus.ACTIVE.wireValue,
                "uploadedBy" to uid,
                "approvedBy" to uid,
                "approvedAt" to now,
                "activatedAt" to now,
                "createdAt" to now,
                "updatedAt" to now
            )

            val settings = hashMapOf(
                "businessId" to businessId,
                "activeQrVersionId" to qrVersionId,
                "merchantDisplayName" to OfficialMerchantQrSeed.VERIFIED_MERCHANT_NAME,
                "merchantVpa" to OfficialMerchantQrSeed.VERIFIED_MERCHANT_VPA,
                "paymentInstructions" to "Scan the official BAJRANG VEGETABLE static UPI QR, verify payee name ${OfficialMerchantQrSeed.VERIFIED_MERCHANT_NAME}, pay exact INR amount, and upload payment confirmation screenshot.",
                "freshnessThresholdSeconds" to 600L,
                "maximumSubmissionAgeSeconds" to 7200L,
                "timestampToleranceSeconds" to 300L,
                "ocrEnabled" to true,
                "aiScreeningEnabled" to true,
                "duplicateCheckEnabled" to true,
                "exactImageMatchingEnabled" to true,
                "perceptualImageMatchingEnabled" to true,
                "metadataScreeningEnabled" to true,
                "highRiskReviewRequired" to true,
                "dualApprovalEnabled" to true,
                "dualApprovalThresholdPaise" to 200_000L,
                "evidenceRetentionDays" to 180,
                "customerRetryLimit" to 3,
                "maxUploadSizeBytes" to 5 * 1024 * 1024,
                "paymentSubmissionEnabled" to true,
                "notifyOnNewSubmission" to true,
                "notifyOnMismatch" to true,
                "notifyOnDuplicate" to true,
                "notifyOnHighRisk" to true,
                "createdAt" to now,
                "updatedAt" to now
            )

            val publicConfig = hashMapOf(
                "businessId" to businessId,
                "activeQrVersionId" to qrVersionId,
                "qrImageDataUri" to dataUri,
                "merchantDisplayName" to OfficialMerchantQrSeed.VERIFIED_MERCHANT_NAME,
                "merchantVpa" to OfficialMerchantQrSeed.VERIFIED_MERCHANT_VPA,
                "paymentInstructions" to settings["paymentInstructions"],
                "paymentSubmissionEnabled" to true,
                "updatedAt" to now
            )

            val auditId = UUID.randomUUID().toString()
            val auditLog = hashMapOf(
                "businessId" to businessId,
                "actorUserId" to uid,
                "actorName" to workspace.currentProfile.fullName,
                "actorRole" to workspace.currentRole.wireValue,
                "action" to "OFFICIAL_QR_ACTIVATED",
                "entityType" to "MERCHANT_QR",
                "entityId" to qrVersionId,
                "previousValues" to emptyMap<String, String>(),
                "newValues" to AuditSanitizer.sanitizeMap(
                    mapOf(
                        "merchantName" to OfficialMerchantQrSeed.VERIFIED_MERCHANT_NAME,
                        "merchantVpa" to OfficialMerchantQrSeed.VERIFIED_MERCHANT_VPA,
                        "sha256" to sha256
                    )
                ),
                "reason" to "Official owner-approved static UPI QR activated automatically",
                "createdAt" to now
            )

            val eventId = UUID.randomUUID().toString()
            val event = hashMapOf(
                "businessId" to businessId,
                "paymentIntentId" to "SYSTEM_QR",
                "paymentSubmissionId" to qrVersionId,
                "previousStatus" to "NONE",
                "newStatus" to QrVersionStatus.ACTIVE.wireValue,
                "action" to "QR_V1_INITIALIZED_AND_ACTIVATED",
                "reason" to "Preserved original QR bytes ($sha256)",
                "actorUserId" to uid,
                "actorName" to workspace.currentProfile.fullName,
                "eventTimestamp" to now
            )

            firestore.runBatch { b ->
                b.set(bizDoc(businessId).collection("merchantQrVersions").document(qrVersionId), qrVersion)
                b.set(bizDoc(businessId).collection("merchantPaymentSettings").document("primary"), settings)
                b.set(bizDoc(businessId).collection("publicPaymentConfig").document("primary"), publicConfig)
                b.set(bizDoc(businessId).collection("auditLogs").document(auditId), auditLog)
                b.set(bizDoc(businessId).collection("paymentVerificationEvents").document(eventId), event)
            }.await()

            Result.success(true)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun uploadReplacementQr(
        workspace: Phase1Workspace,
        currentSettings: MerchantPaymentSettings,
        existingVersions: List<MerchantQrVersion>,
        filename: String,
        rawBytes: ByteArray,
        decoded: DecodedQrResult,
        activateImmediately: Boolean
    ): Result<MerchantQrVersion> {
        return try {
            val uid = requireUserId()
            requirePerm(workspace, PermissionKey.PAYMENTS_QR_MANAGE)
            if (rawBytes.size > 345_000) {
                return Result.failure(IllegalArgumentException("QR image must be under 340 KB to preserve exact cryptographic hash in Firestore."))
            }
            if (!decoded.success || !decoded.isValidUpiFormat) {
                return Result.failure(IllegalArgumentException("Uploaded image does not contain a valid readable UPI QR code."))
            }
            val sha256 = EvidenceCryptoAndHash.sha256Hex(rawBytes)
            val dataUri = "data:image/jpeg;base64," + Base64.encodeToString(rawBytes, Base64.NO_WRAP)
            val nextNum = (existingVersions.maxOfOrNull { it.versionNumber } ?: 0) + 1
            val versionId = "qr_v${nextNum}_${UUID.randomUUID().toString().take(8)}"
            val now = Timestamp.now()
            val businessId = workspace.business.id
            val status = if (activateImmediately) QrVersionStatus.ACTIVE else QrVersionStatus.PENDING_APPROVAL

            val docData = hashMapOf(
                "businessId" to businessId,
                "versionNumber" to nextNum,
                "originalAssetFilename" to filename.take(160),
                "assetSourceType" to "OWNER_UPLOADED_REPLACEMENT",
                "qrImageDataUri" to dataUri,
                "fileSha256" to sha256,
                "decodedPayload" to decoded.rawPayload.take(500),
                "merchantName" to decoded.payeeName.ifBlank { currentSettings.merchantDisplayName },
                "merchantVpa" to decoded.payeeVpa,
                "currency" to decoded.currency,
                "embeddedAmountPaise" to decoded.embeddedAmountPaise,
                "hasFixedAmount" to decoded.hasFixedAmount,
                "qrFormat" to if (decoded.hasFixedAmount) "STATIC_QR_WITH_FIXED_AMOUNT" else "STATIC_UPI_QR",
                "qrReadability" to decoded.readability,
                "validationStatus" to "VALID_UPI_PAYLOAD",
                "ownerApprovalStatus" to if (activateImmediately) "APPROVED" else "PENDING",
                "qrStatus" to status.wireValue,
                "uploadedBy" to uid,
                "approvedBy" to if (activateImmediately) uid else "",
                "approvedAt" to if (activateImmediately) now else null,
                "activatedAt" to if (activateImmediately) now else null,
                "createdAt" to now,
                "updatedAt" to now
            )

            firestore.runBatch { b ->
                if (activateImmediately) {
                    existingVersions.filter { it.qrStatusEnum == QrVersionStatus.ACTIVE }.forEach { old ->
                        b.update(
                            bizDoc(businessId).collection("merchantQrVersions").document(old.id),
                            mapOf("qrStatus" to QrVersionStatus.REPLACED.wireValue, "updatedAt" to now)
                        )
                    }
                    b.update(
                        bizDoc(businessId).collection("merchantPaymentSettings").document("primary"),
                        mapOf(
                            "activeQrVersionId" to versionId,
                            "merchantDisplayName" to decoded.payeeName.ifBlank { currentSettings.merchantDisplayName },
                            "merchantVpa" to decoded.payeeVpa,
                            "paymentSubmissionEnabled" to true,
                            "updatedAt" to now
                        )
                    )
                    b.set(
                        bizDoc(businessId).collection("publicPaymentConfig").document("primary"),
                        mapOf(
                            "businessId" to businessId,
                            "activeQrVersionId" to versionId,
                            "qrImageDataUri" to dataUri,
                            "merchantDisplayName" to decoded.payeeName.ifBlank { currentSettings.merchantDisplayName },
                            "merchantVpa" to decoded.payeeVpa,
                            "paymentInstructions" to currentSettings.paymentInstructions,
                            "paymentSubmissionEnabled" to true,
                            "updatedAt" to now
                        )
                    )
                }
                b.set(bizDoc(businessId).collection("merchantQrVersions").document(versionId), docData)
                b.set(
                    bizDoc(businessId).collection("paymentVerificationEvents").document(UUID.randomUUID().toString()),
                    mapOf(
                        "businessId" to businessId,
                        "paymentIntentId" to "SYSTEM_QR",
                        "paymentSubmissionId" to versionId,
                        "previousStatus" to (existingVersions.firstOrNull { it.qrStatusEnum == QrVersionStatus.ACTIVE }?.id ?: "NONE"),
                        "newStatus" to status.wireValue,
                        "action" to "QR_REPLACED_VERSION_$nextNum",
                        "reason" to "Replaced QR (${decoded.payeeVpa}, SHA-256: ${sha256.take(12)}...)",
                        "actorUserId" to uid,
                        "actorName" to workspace.currentProfile.fullName,
                        "eventTimestamp" to now
                    )
                )
            }.await()

            Result.success(
                MerchantQrVersion(
                    id = versionId,
                    businessId = businessId,
                    versionNumber = nextNum,
                    originalAssetFilename = filename,
                    qrImageDataUri = dataUri,
                    fileSha256 = sha256,
                    decodedPayload = decoded.rawPayload,
                    merchantName = decoded.payeeName,
                    merchantVpa = decoded.payeeVpa,
                    qrStatus = status.wireValue
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun toggleQrStatus(
        workspace: Phase1Workspace,
        target: MerchantQrVersion,
        allVersions: List<MerchantQrVersion>,
        settings: MerchantPaymentSettings,
        activate: Boolean
    ): Result<Unit> {
        return try {
            val uid = requireUserId()
            requirePerm(workspace, PermissionKey.PAYMENTS_QR_MANAGE)
            val businessId = workspace.business.id
            val now = Timestamp.now()

            firestore.runBatch { b ->
                if (activate) {
                    allVersions.filter { it.id != target.id && it.qrStatusEnum == QrVersionStatus.ACTIVE }.forEach { other ->
                        b.update(
                            bizDoc(businessId).collection("merchantQrVersions").document(other.id),
                            mapOf("qrStatus" to QrVersionStatus.REPLACED.wireValue, "updatedAt" to now)
                        )
                    }
                    b.update(
                        bizDoc(businessId).collection("merchantQrVersions").document(target.id),
                        mapOf(
                            "qrStatus" to QrVersionStatus.ACTIVE.wireValue,
                            "ownerApprovalStatus" to "APPROVED",
                            "approvedBy" to uid,
                            "approvedAt" to now,
                            "activatedAt" to now,
                            "updatedAt" to now
                        )
                    )
                    b.update(
                        bizDoc(businessId).collection("merchantPaymentSettings").document("primary"),
                        mapOf(
                            "activeQrVersionId" to target.id,
                            "merchantDisplayName" to target.merchantName,
                            "merchantVpa" to target.merchantVpa,
                            "paymentSubmissionEnabled" to true,
                            "updatedAt" to now
                        )
                    )
                    b.set(
                        bizDoc(businessId).collection("publicPaymentConfig").document("primary"),
                        mapOf(
                            "businessId" to businessId,
                            "activeQrVersionId" to target.id,
                            "qrImageDataUri" to target.qrImageDataUri,
                            "merchantDisplayName" to target.merchantName,
                            "merchantVpa" to target.merchantVpa,
                            "paymentInstructions" to settings.paymentInstructions,
                            "paymentSubmissionEnabled" to true,
                            "updatedAt" to now
                        )
                    )
                } else {
                    b.update(
                        bizDoc(businessId).collection("merchantQrVersions").document(target.id),
                        mapOf("qrStatus" to QrVersionStatus.INACTIVE.wireValue, "updatedAt" to now)
                    )
                    b.update(
                        bizDoc(businessId).collection("merchantPaymentSettings").document("primary"),
                        mapOf("paymentSubmissionEnabled" to false, "updatedAt" to now)
                    )
                    b.set(
                        bizDoc(businessId).collection("publicPaymentConfig").document("primary"),
                        mapOf(
                            "businessId" to businessId,
                            "activeQrVersionId" to target.id,
                            "qrImageDataUri" to target.qrImageDataUri,
                            "merchantDisplayName" to target.merchantName,
                            "merchantVpa" to target.merchantVpa,
                            "paymentInstructions" to settings.paymentInstructions,
                            "paymentSubmissionEnabled" to false,
                            "updatedAt" to now
                        )
                    )
                }
                b.set(
                    bizDoc(businessId).collection("paymentVerificationEvents").document(UUID.randomUUID().toString()),
                    mapOf(
                        "businessId" to businessId,
                        "paymentIntentId" to "SYSTEM_QR",
                        "paymentSubmissionId" to target.id,
                        "previousStatus" to target.qrStatus,
                        "newStatus" to if (activate) QrVersionStatus.ACTIVE.wireValue else QrVersionStatus.INACTIVE.wireValue,
                        "action" to if (activate) "QR_ACTIVATED" else "QR_DEACTIVATED",
                        "reason" to "Owner QR control action",
                        "actorUserId" to uid,
                        "actorName" to workspace.currentProfile.fullName,
                        "eventTimestamp" to now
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

    suspend fun savePaymentSettings(
        workspace: Phase1Workspace,
        previous: MerchantPaymentSettings,
        updated: MerchantPaymentSettings,
        activeQr: MerchantQrVersion?
    ): Result<Unit> {
        return try {
            val uid = requireUserId()
            requirePerm(workspace, PermissionKey.PAYMENTS_SETTINGS_MANAGE)
            val businessId = workspace.business.id
            val now = Timestamp.now()

            val payload = hashMapOf(
                "businessId" to businessId,
                "activeQrVersionId" to updated.activeQrVersionId,
                "merchantDisplayName" to updated.merchantDisplayName.trim(),
                "merchantVpa" to updated.merchantVpa.trim(),
                "paymentInstructions" to updated.paymentInstructions.trim(),
                "freshnessThresholdSeconds" to updated.freshnessThresholdSeconds.coerceIn(30L, 86_400L),
                "maximumSubmissionAgeSeconds" to updated.maximumSubmissionAgeSeconds.coerceIn(60L, 604_800L),
                "timestampToleranceSeconds" to updated.timestampToleranceSeconds.coerceIn(30L, 86_400L),
                "ocrEnabled" to updated.ocrEnabled,
                "aiScreeningEnabled" to updated.aiScreeningEnabled,
                "duplicateCheckEnabled" to updated.duplicateCheckEnabled,
                "exactImageMatchingEnabled" to updated.exactImageMatchingEnabled,
                "perceptualImageMatchingEnabled" to updated.perceptualImageMatchingEnabled,
                "metadataScreeningEnabled" to updated.metadataScreeningEnabled,
                "highRiskReviewRequired" to updated.highRiskReviewRequired,
                "dualApprovalEnabled" to updated.dualApprovalEnabled,
                "dualApprovalThresholdPaise" to updated.dualApprovalThresholdPaise.coerceAtLeast(0L),
                "evidenceRetentionDays" to updated.evidenceRetentionDays.coerceIn(7, 3650),
                "customerRetryLimit" to updated.customerRetryLimit.coerceIn(1, 10),
                "maxUploadSizeBytes" to updated.maxUploadSizeBytes.coerceIn(50_000, 10_485_760),
                "paymentSubmissionEnabled" to updated.paymentSubmissionEnabled,
                "notifyOnNewSubmission" to updated.notifyOnNewSubmission,
                "notifyOnMismatch" to updated.notifyOnMismatch,
                "notifyOnDuplicate" to updated.notifyOnDuplicate,
                "notifyOnHighRisk" to updated.notifyOnHighRisk,
                "createdAt" to (previous.createdAt ?: now),
                "updatedAt" to now
            )

            firestore.runBatch { b ->
                b.set(bizDoc(businessId).collection("merchantPaymentSettings").document("primary"), payload)
                if (activeQr != null) {
                    b.set(
                        bizDoc(businessId).collection("publicPaymentConfig").document("primary"),
                        mapOf(
                            "businessId" to businessId,
                            "activeQrVersionId" to activeQr.id,
                            "qrImageDataUri" to activeQr.qrImageDataUri,
                            "merchantDisplayName" to updated.merchantDisplayName.trim(),
                            "merchantVpa" to updated.merchantVpa.trim(),
                            "paymentInstructions" to updated.paymentInstructions.trim(),
                            "paymentSubmissionEnabled" to (updated.paymentSubmissionEnabled && activeQr.qrStatusEnum == QrVersionStatus.ACTIVE),
                            "updatedAt" to now
                        )
                    )
                }
                b.set(
                    bizDoc(businessId).collection("auditLogs").document(UUID.randomUUID().toString()),
                    mapOf(
                        "businessId" to businessId,
                        "actorUserId" to uid,
                        "actorName" to workspace.currentProfile.fullName,
                        "actorRole" to workspace.currentRole.wireValue,
                        "action" to "PAYMENT_SETTINGS_UPDATED",
                        "entityType" to "PAYMENT_SETTINGS",
                        "entityId" to "primary",
                        "previousValues" to AuditSanitizer.sanitizeMap(
                            mapOf("freshnessSec" to previous.freshnessThresholdSeconds, "dualApprovalPaise" to previous.dualApprovalThresholdPaise)
                        ),
                        "newValues" to AuditSanitizer.sanitizeMap(
                            mapOf("freshnessSec" to updated.freshnessThresholdSeconds, "dualApprovalPaise" to updated.dualApprovalThresholdPaise)
                        ),
                        "reason" to "Owner updated verification policy settings",
                        "createdAt" to now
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

    suspend fun logEvidenceAccess(
        workspace: Phase1Workspace,
        submission: PaymentSubmission,
        mode: String
    ) {
        try {
            val uid = requireUserId()
            requirePerm(workspace, PermissionKey.PAYMENTS_EVIDENCE_READ)
            val businessId = workspace.business.id
            val now = Timestamp.now()
            bizDoc(businessId).collection("paymentVerificationEvents")
                .document(UUID.randomUUID().toString())
                .set(
                    mapOf(
                        "businessId" to businessId,
                        "paymentIntentId" to submission.paymentIntentId,
                        "paymentSubmissionId" to submission.id,
                        "previousStatus" to submission.submissionStatus,
                        "newStatus" to submission.submissionStatus,
                        "action" to "CONFIDENTIAL_EVIDENCE_VIEWED",
                        "reason" to "Viewed protected payment screenshot ($mode)",
                        "actorUserId" to uid,
                        "actorName" to workspace.currentProfile.fullName,
                        "eventTimestamp" to now
                    )
                ).await()
        } catch (_: Exception) {
            // Non-blocking audit attempt when offline
        }
    }

    suspend fun runAiAndDeterministicScreening(
        workspace: Phase1Workspace,
        submission: PaymentSubmission,
        intent: PaymentIntent?,
        bitmap: Bitmap?,
        state: PaymentWorkspaceState
    ): Result<AiScreeningResult> {
        return try {
            val uid = requireUserId()
            requirePerm(workspace, PermissionKey.PAYMENTS_SCREENING_READ)
            val businessId = workspace.business.id
            val now = Timestamp.now()

            // Pass 1: Deterministic check using any existing extraction
            val existingExtraction = state.extractions.firstOrNull { it.submissionId == submission.id }
            val preReport = DeterministicVerificationRules.evaluateSubmission(
                submission = submission,
                intent = intent,
                extraction = existingExtraction,
                settings = state.settings,
                historicalRegistry = state.registryEntries,
                confirmedLocks = state.confirmedLocks,
                existingSubmissions = state.submissions
            )

            // Pass 2: Gemini AI Vision OCR & Explainable Screening
            val aiResult = aiScreeningService.screenPaymentEvidence(
                submission = submission,
                bitmap = bitmap,
                settings = state.settings,
                deterministicReport = preReport
            ).getOrThrow()

            val extractionDoc = PaymentExtraction(
                id = submission.id,
                businessId = businessId,
                submissionId = submission.id,
                ocrEngine = if (aiResult.aiServiceAvailable) "gemini-4-hydrogen" else "unavailable",
                ocrEngineVersion = "2026.1",
                transactionSuccessStatus = aiResult.transactionSuccessStatus,
                extractedAmountPaise = aiResult.extractedAmountPaise,
                extractedMerchantName = aiResult.extractedMerchantName,
                extractedMerchantVpa = aiResult.extractedMerchantVpa,
                extractedPayerName = aiResult.extractedPayerName,
                extractedTransactionReference = aiResult.extractedTransactionReference.ifBlank { "UNKNOWN" },
                extractedUtrOrRrn = aiResult.extractedUtrOrRrn.ifBlank { "UNKNOWN" },
                extractedUpiAppName = aiResult.extractedUpiAppName,
                extractedCurrency = aiResult.extractedCurrency.ifBlank { "INR" },
                overallConfidence = aiResult.ocrConfidence,
                fieldConfidence = mapOf(
                    "amount" to mapOf("value" to CurrencyMath.formatPaiseToInr(aiResult.extractedAmountPaise), "confidence" to aiResult.ocrConfidence),
                    "reference" to mapOf("value" to aiResult.extractedTransactionReference, "confidence" to aiResult.ocrConfidence),
                    "merchant" to mapOf("value" to aiResult.extractedMerchantName, "confidence" to aiResult.ocrConfidence)
                ),
                humanCorrections = existingExtraction?.humanCorrections.orEmpty(),
                rawOcrTextSecure = aiResult.rawOcrText.take(2000),
                createdAt = null
            )

            // Pass 3: Re-run deterministic rules with fresh AI OCR extraction
            val finalReport = DeterministicVerificationRules.evaluateSubmission(
                submission = submission,
                intent = intent,
                extraction = extractionDoc,
                settings = state.settings,
                historicalRegistry = state.registryEntries,
                confirmedLocks = state.confirmedLocks,
                existingSubmissions = state.submissions
            )

            val combinedReasons = (finalReport.reasonCodes + aiResult.reasonCodes).distinct()
            val normRef = finalReport.normalizedReference

            firestore.runBatch { b ->
                b.set(bizDoc(businessId).collection("paymentExtractions").document(submission.id), extractionDoc)
                b.set(
                    bizDoc(businessId).collection("paymentRiskAssessments").document(submission.id),
                    mapOf(
                        "businessId" to businessId,
                        "submissionId" to submission.id,
                        "deterministicChecks" to finalReport.checksMap,
                        "aiAssessment" to mapOf(
                            "evidenceQuality" to aiResult.evidenceQuality,
                            "ocrConfidence" to aiResult.ocrConfidence,
                            "aiRiskLevel" to aiResult.riskLevel,
                            "aiRecommendedAction" to aiResult.recommendedAction,
                            "aiServiceAvailable" to aiResult.aiServiceAvailable,
                            "merchantTransactionConfirmed" to false
                        ),
                        "riskLevel" to finalReport.riskLevel.wireValue,
                        "reasonCodes" to combinedReasons,
                        "signals" to finalReport.signals,
                        "recommendedAction" to aiResult.recommendedAction,
                        "aiExplanation" to aiResult.explanation,
                        "engineVersion" to "2.0.0",
                        "humanReviewOutcome" to "PENDING",
                        "createdAt" to now
                    )
                )

                b.update(
                    bizDoc(businessId).collection("paymentSubmissions").document(submission.id),
                    mapOf(
                        "submissionStatus" to finalReport.recommendedStatus.wireValue,
                        "riskLevel" to finalReport.riskLevel.wireValue,
                        "freshnessBucket" to finalReport.freshnessAnalysis.bucket.wireValue,
                        "duplicateStatus" to finalReport.referenceHistoryCategory.wireValue,
                        "updatedAt" to now
                    )
                )

                if (intent != null && intent.statusEnum !in listOf(PaymentLifecycleState.VERIFIED, PaymentLifecycleState.REJECTED)) {
                    b.update(
                        bizDoc(businessId).collection("paymentIntents").document(intent.id),
                        mapOf("status" to finalReport.recommendedStatus.wireValue, "updatedAt" to now)
                    )
                }

                if (normRef != "UNKNOWN") {
                    b.set(
                        bizDoc(businessId).collection("paymentReferenceRegistry").document("REG_${submission.id}"),
                        mapOf(
                            "businessId" to businessId,
                            "normalizedReference" to normRef,
                            "rawReference" to aiResult.extractedTransactionReference,
                            "referenceType" to "UPI_UTR",
                            "paymentNetwork" to aiResult.extractedUpiAppName.ifBlank { "UPI" },
                            "paymentSubmissionId" to submission.id,
                            "paymentIntentId" to submission.paymentIntentId,
                            "orderReference" to submission.orderReference,
                            "verifiedTransactionId" to "",
                            "referenceStatus" to finalReport.referenceHistoryCategory.wireValue,
                            "firstSeenAt" to now,
                            "lastSeenAt" to now
                        )
                    )
                }

                finalReport.exactImageDuplicateIds.forEach { matchedId ->
                    b.set(
                        bizDoc(businessId).collection("paymentEvidenceDuplicates").document("${submission.id}_$matchedId"),
                        mapOf(
                            "businessId" to businessId,
                            "currentSubmissionId" to submission.id,
                            "matchedSubmissionId" to matchedId,
                            "duplicateType" to "EXACT_SHA256",
                            "similarityScore" to 1.0,
                            "investigationStatus" to "OPEN",
                            "createdAt" to now
                        )
                    )
                }
                finalReport.similarImageMatches.forEach { (matchedId, score) ->
                    b.set(
                        bizDoc(businessId).collection("paymentEvidenceDuplicates").document("PERC_${submission.id}_$matchedId"),
                        mapOf(
                            "businessId" to businessId,
                            "currentSubmissionId" to submission.id,
                            "matchedSubmissionId" to matchedId,
                            "duplicateType" to "PERCEPTUAL_DHASH",
                            "similarityScore" to score,
                            "investigationStatus" to "OPEN",
                            "createdAt" to now
                        )
                    )
                }

                if (finalReport.riskLevel in listOf(RiskLevel.HIGH, RiskLevel.CRITICAL)) {
                    b.set(
                        bizDoc(businessId).collection("paymentNotifications").document(UUID.randomUUID().toString()),
                        mapOf(
                            "businessId" to businessId,
                            "submissionId" to submission.id,
                            "notificationType" to "HIGH_RISK_SUBMISSION",
                            "title" to "${finalReport.riskLevel.label}: ${submission.orderReference}",
                            "message" to finalReport.signals.firstOrNull().orEmpty(),
                            "severity" to finalReport.riskLevel.wireValue,
                            "read" to false,
                            "createdAt" to now
                        )
                    )
                }

                b.set(
                    bizDoc(businessId).collection("paymentVerificationEvents").document(UUID.randomUUID().toString()),
                    mapOf(
                        "businessId" to businessId,
                        "paymentIntentId" to submission.paymentIntentId,
                        "paymentSubmissionId" to submission.id,
                        "previousStatus" to submission.submissionStatus,
                        "newStatus" to finalReport.recommendedStatus.wireValue,
                        "action" to if (aiResult.aiServiceAvailable) "AI_AND_RULE_SCREENING_COMPLETE" else "DETERMINISTIC_SCREENING_AI_UNAVAILABLE",
                        "reason" to combinedReasons.joinToString(", "),
                        "actorUserId" to uid,
                        "actorName" to workspace.currentProfile.fullName,
                        "eventTimestamp" to now
                    )
                )
            }.await()

            Result.success(aiResult)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun saveHumanOcrCorrection(
        workspace: Phase1Workspace,
        extraction: PaymentExtraction,
        correctedAmountPaise: Long,
        correctedRef: String,
        correctedPayerName: String
    ): Result<Unit> {
        return try {
            val uid = requireUserId()
            requirePerm(workspace, PermissionKey.PAYMENTS_SCREENING_READ)
            val businessId = workspace.business.id
            val now = Timestamp.now()
            val corrections = mapOf(
                "correctedAmountPaise" to correctedAmountPaise.toString(),
                "correctedReference" to correctedRef.trim(),
                "correctedPayerName" to correctedPayerName.trim(),
                "correctedBy" to workspace.currentProfile.fullName
            )

            firestore.runBatch { b ->
                b.update(
                    bizDoc(businessId).collection("paymentExtractions").document(extraction.id),
                    mapOf("humanCorrections" to corrections)
                )
                b.set(
                    bizDoc(businessId).collection("paymentVerificationEvents").document(UUID.randomUUID().toString()),
                    mapOf(
                        "businessId" to businessId,
                        "paymentIntentId" to "",
                        "paymentSubmissionId" to extraction.submissionId,
                        "previousStatus" to "OCR_EXTRACTED",
                        "newStatus" to "HUMAN_CORRECTION_RECORDED",
                        "action" to "HUMAN_OCR_CORRECTION",
                        "reason" to "Ref=${correctedRef.trim()}, Amt=${CurrencyMath.formatPaiseToInr(correctedAmountPaise)} (raw OCR preserved)",
                        "actorUserId" to uid,
                        "actorName" to workspace.currentProfile.fullName,
                        "eventTimestamp" to now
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

    suspend fun confirmMerchantPayment(
        workspace: Phase1Workspace,
        submission: PaymentSubmission,
        intent: PaymentIntent,
        settings: MerchantPaymentSettings,
        merchantTransactionFound: Boolean,
        merchantAccountConfirmed: Boolean,
        merchantAmountPaise: Long,
        merchantReferenceRaw: String,
        transactionDate: String,
        transactionTime: String,
        verificationSource: MerchantVerificationSource,
        verificationNotes: String
    ): Result<PaymentLifecycleState> {
        return try {
            val uid = requireUserId()
            requirePerm(workspace, PermissionKey.PAYMENTS_VERIFY)
            if (!merchantTransactionFound || !merchantAccountConfirmed) {
                return Result.failure(IllegalArgumentException("Independent merchant-side transaction receipt and merchant account credit must be explicitly confirmed."))
            }
            if (merchantAmountPaise != intent.expectedAmountPaise) {
                return Result.failure(
                    IllegalArgumentException(
                        "Merchant amount (${CurrencyMath.formatPaiseToInr(merchantAmountPaise)}) must exactly match expected order total (${CurrencyMath.formatPaiseToInr(intent.expectedAmountPaise)})."
                    )
                )
            }
            val normRef = UpiReferenceNormalizer.normalize(merchantReferenceRaw)
            if (normRef == "UNKNOWN") {
                return Result.failure(IllegalArgumentException("A valid merchant transaction reference / UTR is required to verify payment."))
            }
            val lockDocId = UpiReferenceNormalizer.sanitizeFirestoreDocId(normRef)
            val businessId = workspace.business.id
            val now = Timestamp.now()

            val finalState = firestore.runTransaction { tx ->
                val subRef = bizDoc(businessId).collection("paymentSubmissions").document(submission.id)
                val intentRef = bizDoc(businessId).collection("paymentIntents").document(intent.id)
                val lockRef = bizDoc(businessId).collection("confirmedTransactions").document(lockDocId)

                val subSnap = tx.get(subRef)
                val intentSnap = tx.get(intentRef)
                val lockSnap = tx.get(lockRef)

                if (!subSnap.exists() || !intentSnap.exists()) {
                    throw IllegalStateException("Payment submission or intent record not found.")
                }
                val currentSub = subSnap.toObject(PaymentSubmission::class.java)!!
                val currentIntent = intentSnap.toObject(PaymentIntent::class.java)!!

                if (currentIntent.statusEnum == PaymentLifecycleState.VERIFIED) {
                    throw IllegalStateException("Order ${currentIntent.orderReference} is already VERIFIED.")
                }
                if (currentIntent.statusEnum in listOf(PaymentLifecycleState.REJECTED, PaymentLifecycleState.CANCELLED)) {
                    throw IllegalStateException("Rejected or cancelled payment intent cannot be confirmed.")
                }
                if (lockSnap.exists()) {
                    val existingLock = lockSnap.toObject(ConfirmedTransactionLock::class.java)
                    if (existingLock != null && existingLock.paymentIntentId != intent.id) {
                        throw IllegalStateException("Transaction reference $normRef is already linked to order ${existingLock.orderReference}.")
                    }
                }

                // Read linked Phase 3 Order, OrderSettings, Reservation, Customer & Products BEFORE any writes
                val linkedOrderId = currentIntent.orderId.trim()
                val orderRef = linkedOrderId.takeIf { it.isNotBlank() }?.let { bizDoc(businessId).collection("orders").document(it) }
                val orderSnap = orderRef?.let { tx.get(it) }
                val orderSettingsRef = if (orderRef != null) bizDoc(businessId).collection("orderSettings").document("primary") else null
                val orderSettingsSnap = orderSettingsRef?.let { tx.get(it) }
                val resRef = linkedOrderId.takeIf { it.isNotBlank() }?.let { bizDoc(businessId).collection("orderReservations").document(it) }
                val resSnap = resRef?.let { tx.get(it) }

                val liveOrder = orderSnap?.takeIf { it.exists() }?.toObject(OrderRecord::class.java)
                val liveRes = resSnap?.takeIf { it.exists() }?.toObject(OrderReservationRecord::class.java)
                val liveOrderSettings = if (orderSettingsSnap != null && orderSettingsSnap.exists()) {
                    orderSettingsSnap.toObject(OrderSettings::class.java) ?: OrderSettings()
                } else {
                    OrderSettings()
                }

                val custRef = liveOrder?.customerId?.takeIf { it.isNotBlank() }?.let { bizDoc(businessId).collection("customers").document(it) }
                val custSnap = custRef?.let { tx.get(it) }

                val reservedProdSnaps = if (liveOrder != null && !liveOrder.inventoryCommitted && liveRes != null) {
                    liveRes.items.mapNotNull { itemMap ->
                        val prodId = (itemMap["productId"] as? String).orEmpty()
                        val qty = (itemMap["baseStockReserved"] as? Number)?.toDouble() ?: 0.0
                        if (prodId.isBlank() || qty <= 0.0) null else {
                            Triple(
                                prodId,
                                qty,
                                tx.get(bizDoc(businessId).collection("products").document(prodId)) to
                                    tx.get(bizDoc(businessId).collection("publicCatalog").document(prodId))
                            )
                        }
                    }
                } else {
                    emptyList()
                }

                val requiresDual = settings.dualApprovalEnabled && (
                    currentIntent.expectedAmountPaise >= settings.dualApprovalThresholdPaise ||
                        currentSub.riskLevelEnum in listOf(RiskLevel.HIGH, RiskLevel.CRITICAL)
                    )

                if (requiresDual && currentSub.firstApprovedByUserId.isBlank()) {
                    // First approver sign-off
                    tx.update(
                        subRef,
                        mapOf(
                            "submissionStatus" to PaymentLifecycleState.AWAITING_SECOND_APPROVAL.wireValue,
                            "firstApprovedByUserId" to uid,
                            "firstApprovedAt" to now,
                            "updatedAt" to now
                        )
                    )
                    tx.update(
                        intentRef,
                        mapOf("status" to PaymentLifecycleState.AWAITING_SECOND_APPROVAL.wireValue, "updatedAt" to now)
                    )
                    tx.set(
                        bizDoc(businessId).collection("paymentVerificationEvents").document(UUID.randomUUID().toString()),
                        mapOf(
                            "businessId" to businessId,
                            "paymentIntentId" to intent.id,
                            "paymentSubmissionId" to submission.id,
                            "previousStatus" to currentSub.submissionStatus,
                            "newStatus" to PaymentLifecycleState.AWAITING_SECOND_APPROVAL.wireValue,
                            "action" to "FIRST_APPROVAL_RECORDED_DUAL_CONTROL",
                            "reason" to "Requires 2nd authorized reviewer sign-off for high-value/high-risk payment",
                            "actorUserId" to uid,
                            "actorName" to workspace.currentProfile.fullName,
                            "eventTimestamp" to now
                        )
                    )
                    return@runTransaction PaymentLifecycleState.AWAITING_SECOND_APPROVAL
                }

                if (requiresDual && currentSub.firstApprovedByUserId == uid) {
                    throw IllegalStateException("Two-person approval enabled: a different authorized staff member or Owner must complete the 2nd confirmation.")
                }

                val nextOrderStatusForIntent = if (liveOrder != null) {
                    if (liveOrder.orderStatusEnum in listOf(
                            OrderStatus.DRAFT,
                            OrderStatus.PENDING_PAYMENT,
                            OrderStatus.PAYMENT_REVIEW,
                            OrderStatus.ON_HOLD
                        )
                    ) {
                        if (liveOrderSettings.autoConfirmAfterVerifiedPayment) {
                            OrderStatus.CONFIRMED.wireValue
                        } else {
                            OrderStatus.PAYMENT_VERIFIED.wireValue
                        }
                    } else {
                        liveOrder.orderStatus
                    }
                } else {
                    "CONFIRMED_PAID"
                }

                val confirmationId = UUID.randomUUID().toString()
                tx.set(
                    lockRef,
                    mapOf(
                        "businessId" to businessId,
                        "normalizedReference" to normRef,
                        "paymentIntentId" to intent.id,
                        "submissionId" to submission.id,
                        "orderReference" to intent.orderReference,
                        "confirmedAmountPaise" to merchantAmountPaise,
                        "confirmationId" to confirmationId,
                        "confirmedBy" to uid,
                        "confirmedAt" to now
                    )
                )
                tx.set(
                    bizDoc(businessId).collection("merchantTransactionConfirmations").document(confirmationId),
                    mapOf(
                        "businessId" to businessId,
                        "paymentIntentId" to intent.id,
                        "submissionId" to submission.id,
                        "merchantReference" to normRef,
                        "confirmedAmountPaise" to merchantAmountPaise,
                        "transactionDate" to transactionDate.trim(),
                        "transactionTime" to transactionTime.trim(),
                        "confirmationSource" to verificationSource.wireValue,
                        "merchantAccountConfirmed" to true,
                        "verificationNotes" to verificationNotes.trim(),
                        "verifiedBy" to uid,
                        "verifiedByName" to workspace.currentProfile.fullName,
                        "secondApproverUserId" to if (currentSub.firstApprovedByUserId.isNotBlank()) uid else "",
                        "secondApproverName" to if (currentSub.firstApprovedByUserId.isNotBlank()) workspace.currentProfile.fullName else "",
                        "verifiedAt" to now,
                        "createdAt" to now
                    )
                )
                tx.update(
                    subRef,
                    mapOf("submissionStatus" to PaymentLifecycleState.VERIFIED.wireValue, "updatedAt" to now)
                )
                tx.update(
                    intentRef,
                    mapOf(
                        "status" to PaymentLifecycleState.VERIFIED.wireValue,
                        "orderStatus" to nextOrderStatusForIntent,
                        "updatedAt" to now
                    )
                )
                tx.set(
                    bizDoc(businessId).collection("paymentReferenceRegistry").document("REG_${submission.id}"),
                    mapOf(
                        "businessId" to businessId,
                        "normalizedReference" to normRef,
                        "rawReference" to merchantReferenceRaw.trim(),
                        "referenceType" to "UPI_UTR",
                        "paymentNetwork" to "UPI",
                        "paymentSubmissionId" to submission.id,
                        "paymentIntentId" to intent.id,
                        "orderReference" to intent.orderReference,
                        "verifiedTransactionId" to confirmationId,
                        "referenceStatus" to ReferenceHistoryCategory.PREVIOUSLY_VERIFIED.wireValue,
                        "firstSeenAt" to now,
                        "lastSeenAt" to now
                    )
                )
                tx.set(
                    bizDoc(businessId).collection("paymentVerificationEvents").document(UUID.randomUUID().toString()),
                    mapOf(
                        "businessId" to businessId,
                        "paymentIntentId" to intent.id,
                        "paymentSubmissionId" to submission.id,
                        "previousStatus" to currentSub.submissionStatus,
                        "newStatus" to PaymentLifecycleState.VERIFIED.wireValue,
                        "action" to "MERCHANT_PAYMENT_VERIFIED",
                        "reason" to "Confirmed ${CurrencyMath.formatPaiseToInr(merchantAmountPaise)} via ${verificationSource.label} (Ref: $normRef)",
                        "actorUserId" to uid,
                        "actorName" to workspace.currentProfile.fullName,
                        "eventTimestamp" to now
                    )
                )
                tx.set(
                    bizDoc(businessId).collection("auditLogs").document(UUID.randomUUID().toString()),
                    mapOf(
                        "businessId" to businessId,
                        "actorUserId" to uid,
                        "actorName" to workspace.currentProfile.fullName,
                        "actorRole" to workspace.currentRole.wireValue,
                        "action" to "PAYMENT_VERIFIED_AND_ORDER_PAID",
                        "entityType" to "PAYMENT_SUBMISSION",
                        "entityId" to submission.id,
                        "previousValues" to mapOf("status" to currentSub.submissionStatus),
                        "newValues" to mapOf("status" to "VERIFIED", "ref" to normRef, "amountPaise" to merchantAmountPaise.toString()),
                        "reason" to verificationNotes.ifBlank { "Independent merchant confirmation" },
                        "createdAt" to now
                    )
                )

                // Atomically unlock linked Phase 3 Order, commit stock reservation, and update customer LTV
                if (liveOrder != null && orderRef != null) {
                    val newVerifiedPaid = liveOrder.verifiedPaidPaise + merchantAmountPaise
                    val newBalanceDue = (liveOrder.grandTotalPaise - newVerifiedPaid).coerceAtLeast(0L)
                    tx.update(
                        orderRef,
                        mapOf(
                            "paymentStatus" to OrderPaymentStatus.VERIFIED.wireValue,
                            "orderStatus" to nextOrderStatusForIntent,
                            "verifiedPaidPaise" to newVerifiedPaid,
                            "balanceDuePaise" to newBalanceDue,
                            "verifiedTransactionRef" to normRef,
                            "inventoryCommitted" to true,
                            "version" to liveOrder.version + 1L,
                            "updatedBy" to uid,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )

                    if (!liveOrder.inventoryCommitted && liveRes != null && resRef != null) {
                        tx.update(
                            resRef,
                            mapOf(
                                "status" to ReservationStatus.COMMITTED.wireValue,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                        reservedProdSnaps.forEach { (prodId, qtyCommitted, pair) ->
                            val (prodSnap, pubSnap) = pair
                            val liveProd = prodSnap.takeIf { it.exists() }?.toObject(CatalogProduct::class.java)
                            if (liveProd != null) {
                                val prevOnHand = liveProd.onHandQuantity
                                val newOnHand = if (liveProd.allowBackorder) {
                                    prevOnHand - qtyCommitted
                                } else {
                                    (prevOnHand - qtyCommitted).coerceAtLeast(0.0)
                                }
                                val newReserved = (liveProd.reservedQuantity - qtyCommitted).coerceAtLeast(0.0)
                                val newAvail = if (liveProd.allowBackorder) {
                                    newOnHand - newReserved
                                } else {
                                    (newOnHand - newReserved).coerceAtLeast(0.0)
                                }
                                val stockUpdate = mapOf(
                                    "onHandQuantity" to newOnHand,
                                    "reservedQuantity" to newReserved,
                                    "availableQuantity" to newAvail,
                                    "version" to liveProd.version + 1L,
                                    "updatedBy" to uid,
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                                tx.update(bizDoc(businessId).collection("products").document(prodId), stockUpdate)
                                if (pubSnap.exists()) {
                                    tx.update(bizDoc(businessId).collection("publicCatalog").document(prodId), stockUpdate)
                                }
                                tx.set(
                                    bizDoc(businessId).collection("inventoryMovements").document("mov_${UUID.randomUUID().toString().replace("-", "").take(14)}"),
                                    mapOf(
                                        "businessId" to businessId,
                                        "productId" to liveProd.id,
                                        "productName" to liveProd.nameEn.ifBlank { liveProd.canonicalName }.take(120),
                                        "sku" to liveProd.sku,
                                        "movementType" to MovementType.ORDER_COMMITMENT.wireValue,
                                        "quantityDelta" to -qtyCommitted,
                                        "previousQuantity" to prevOnHand,
                                        "resultingQuantity" to newOnHand,
                                        "stockUnit" to liveProd.baseStockUnit,
                                        "adjustmentReason" to "Verified payment ($normRef) committed order ${liveOrder.orderNumber}",
                                        "referenceId" to liveOrder.id,
                                        "performedBy" to uid,
                                        "performedByName" to workspace.currentProfile.fullName.ifBlank { "Merchant Admin" }.take(80),
                                        "createdAt" to FieldValue.serverTimestamp()
                                    )
                                )
                            }
                        }
                    }

                    if (custSnap != null && custSnap.exists() && custRef != null) {
                        val existingCust = custSnap.toObject(CustomerRecord::class.java)
                        if (existingCust != null) {
                            val addOrderCount = if (liveOrder.paymentStatusEnum != OrderPaymentStatus.VERIFIED) 1 else 0
                            tx.update(
                                custRef,
                                mapOf(
                                    "verifiedOrdersCount" to existingCust.verifiedOrdersCount + addOrderCount,
                                    "lifetimeVerifiedSpendPaise" to existingCust.lifetimeVerifiedSpendPaise + merchantAmountPaise,
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            )
                        }
                    }

                    tx.set(
                        orderRef.collection("orderEvents").document(UUID.randomUUID().toString()),
                        mapOf(
                            "businessId" to businessId,
                            "orderId" to liveOrder.id,
                            "orderNumber" to liveOrder.orderNumber,
                            "previousOrderStatus" to liveOrder.orderStatus,
                            "newOrderStatus" to nextOrderStatusForIntent,
                            "previousPaymentStatus" to liveOrder.paymentStatus,
                            "newPaymentStatus" to OrderPaymentStatus.VERIFIED.wireValue,
                            "action" to "MERCHANT_PAYMENT_VERIFIED",
                            "detail" to "Merchant verified ${OrderValidationEngine.formatOrderAmountInr(merchantAmountPaise)} (Ref: $normRef). Order unlocked for fulfilment.",
                            "actorUserId" to uid,
                            "actorName" to workspace.currentProfile.fullName,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )

                    val (nTitle, nBody) = NotificationTemplateEngine.buildTitleAndMessage(
                        order = liveOrder.copy(orderStatus = nextOrderStatusForIntent, verifiedTransactionRef = normRef),
                        eventStatus = OrderStatus.fromWire(nextOrderStatusForIntent),
                        lang = NotificationLang.EN,
                        extraDetail = " (Ref: $normRef)"
                    )
                    tx.set(
                        orderRef.collection("orderNotifications").document(UUID.randomUUID().toString()),
                        mapOf(
                            "businessId" to businessId,
                            "orderId" to liveOrder.id,
                            "orderNumber" to liveOrder.orderNumber,
                            "eventType" to nextOrderStatusForIntent,
                            "language" to NotificationLang.EN.wireValue,
                            "title" to nTitle,
                            "messageText" to nBody,
                            "recipientMobile" to liveOrder.customerMobile,
                            "sentVia" to "TEMPLATE_READY",
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                }

                PaymentLifecycleState.VERIFIED
            }.await()

            Result.success(finalState)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun transitionSubmissionDecision(
        workspace: Phase1Workspace,
        submission: PaymentSubmission,
        intent: PaymentIntent?,
        targetStatus: PaymentLifecycleState,
        reason: String
    ): Result<Unit> {
        return try {
            val uid = requireUserId()
            if (targetStatus == PaymentLifecycleState.REJECTED) {
                requirePerm(workspace, PermissionKey.PAYMENTS_REJECT)
            } else if (!workspace.effectivePermissions.contains(PermissionKey.PAYMENTS_REJECT) &&
                !workspace.effectivePermissions.contains(PermissionKey.PAYMENTS_VERIFY) &&
                !workspace.effectivePermissions.contains(PermissionKey.PAYMENTS_SCREENING_READ)
            ) {
                throw SecurityException("Permission denied to update submission status.")
            }

            if (submission.statusEnum == PaymentLifecycleState.VERIFIED) {
                return Result.failure(IllegalStateException("Verified payments cannot be overwritten."))
            }

            val businessId = workspace.business.id
            val now = Timestamp.now()
            val normRef = UpiReferenceNormalizer.normalize(submission.claimedTransactionReference)

            val linkedOrderSnap = if (intent != null && intent.orderId.isNotBlank() &&
                targetStatus in listOf(PaymentLifecycleState.REJECTED, PaymentLifecycleState.EXPIRED, PaymentLifecycleState.AWAITING_EVIDENCE)
            ) {
                bizDoc(businessId).collection("orders").document(intent.orderId).get().await()
            } else null

            firestore.runBatch { b ->
                b.update(
                    bizDoc(businessId).collection("paymentSubmissions").document(submission.id),
                    mapOf("submissionStatus" to targetStatus.wireValue, "updatedAt" to now)
                )
                if (intent != null) {
                    val nextIntentStatus = if (targetStatus == PaymentLifecycleState.AWAITING_EVIDENCE) {
                        PaymentLifecycleState.AWAITING_EVIDENCE
                    } else targetStatus
                    b.update(
                        bizDoc(businessId).collection("paymentIntents").document(intent.id),
                        mapOf("status" to nextIntentStatus.wireValue, "updatedAt" to now)
                    )
                }
                if (linkedOrderSnap != null && linkedOrderSnap.exists()) {
                    val linkedOrder = linkedOrderSnap.toObject(OrderRecord::class.java)
                    if (linkedOrder != null && linkedOrder.paymentStatusEnum != OrderPaymentStatus.VERIFIED) {
                        val nextOrderPayStatus = when (targetStatus) {
                            PaymentLifecycleState.REJECTED -> OrderPaymentStatus.REJECTED
                            PaymentLifecycleState.EXPIRED -> OrderPaymentStatus.EXPIRED
                            else -> OrderPaymentStatus.AWAITING_EVIDENCE
                        }
                        val orderRef = bizDoc(businessId).collection("orders").document(linkedOrder.id)
                        b.update(
                            orderRef,
                            mapOf(
                                "paymentStatus" to nextOrderPayStatus.wireValue,
                                "orderStatus" to OrderStatus.PENDING_PAYMENT.wireValue,
                                "version" to linkedOrder.version + 1L,
                                "updatedBy" to uid,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                        b.update(
                            bizDoc(businessId).collection("orderReservations").document(linkedOrder.id),
                            mapOf(
                                "status" to ReservationStatus.PAYMENT_PENDING.wireValue,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                        b.set(
                            orderRef.collection("orderEvents").document(UUID.randomUUID().toString()),
                            mapOf(
                                "businessId" to businessId,
                                "orderId" to linkedOrder.id,
                                "orderNumber" to linkedOrder.orderNumber,
                                "previousOrderStatus" to linkedOrder.orderStatus,
                                "newOrderStatus" to OrderStatus.PENDING_PAYMENT.wireValue,
                                "previousPaymentStatus" to linkedOrder.paymentStatus,
                                "newPaymentStatus" to nextOrderPayStatus.wireValue,
                                "action" to "ORDER_PAYMENT_${targetStatus.wireValue}",
                                "detail" to reason.ifBlank { "Payment ${targetStatus.label}. Order awaits valid UPI payment." },
                                "actorUserId" to uid,
                                "actorName" to workspace.currentProfile.fullName,
                                "createdAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                }
                if (targetStatus == PaymentLifecycleState.REJECTED && normRef != "UNKNOWN") {
                    b.set(
                        bizDoc(businessId).collection("paymentReferenceRegistry").document("REG_${submission.id}"),
                        mapOf(
                            "businessId" to businessId,
                            "normalizedReference" to normRef,
                            "rawReference" to submission.claimedTransactionReference,
                            "referenceType" to "UPI_UTR",
                            "paymentNetwork" to "UPI",
                            "paymentSubmissionId" to submission.id,
                            "paymentIntentId" to submission.paymentIntentId,
                            "orderReference" to submission.orderReference,
                            "verifiedTransactionId" to "",
                            "referenceStatus" to ReferenceHistoryCategory.PREVIOUSLY_REJECTED.wireValue,
                            "firstSeenAt" to now,
                            "lastSeenAt" to now
                        )
                    )
                }
                b.set(
                    bizDoc(businessId).collection("paymentVerificationEvents").document(UUID.randomUUID().toString()),
                    mapOf(
                        "businessId" to businessId,
                        "paymentIntentId" to submission.paymentIntentId,
                        "paymentSubmissionId" to submission.id,
                        "previousStatus" to submission.submissionStatus,
                        "newStatus" to targetStatus.wireValue,
                        "action" to "ADMIN_STATUS_${targetStatus.wireValue}",
                        "reason" to reason.trim(),
                        "actorUserId" to uid,
                        "actorName" to workspace.currentProfile.fullName,
                        "eventTimestamp" to now
                    )
                )
                b.set(
                    bizDoc(businessId).collection("auditLogs").document(UUID.randomUUID().toString()),
                    mapOf(
                        "businessId" to businessId,
                        "actorUserId" to uid,
                        "actorName" to workspace.currentProfile.fullName,
                        "actorRole" to workspace.currentRole.wireValue,
                        "action" to "PAYMENT_${targetStatus.wireValue}",
                        "entityType" to "PAYMENT_SUBMISSION",
                        "entityId" to submission.id,
                        "previousValues" to mapOf("status" to submission.submissionStatus),
                        "newValues" to mapOf("status" to targetStatus.wireValue),
                        "reason" to reason.trim().take(240),
                        "createdAt" to now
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

    /**
     * Used by the Phase 3 Checkout Test Console (or customer checkout app) to submit screenshot
     * evidence & claimed UTR against an existing PaymentIntent + OrderRecord.
     * STRICT SEPARATION: Never marks payment VERIFIED or unlocks kitchen prep!
     */
    suspend fun submitPaymentEvidenceForOrder(
        workspace: Phase1Workspace,
        order: OrderRecord,
        intent: PaymentIntent,
        settings: MerchantPaymentSettings,
        claimedPayerName: String,
        claimedUtrReference: String,
        claimedAmountPaise: Long,
        originalFilename: String,
        rawBytes: ByteArray
    ): Result<PaymentSubmission> {
        return try {
            val uid = requireUserId()
            requirePerm(workspace, PermissionKey.ORDERS_CREATE)
            if (rawBytes.isEmpty()) {
                return Result.failure(IllegalArgumentException("Please attach or capture a UPI payment screenshot."))
            }
            if (intent.retryCount >= settings.customerRetryLimit.coerceAtLeast(1)) {
                return Result.failure(IllegalStateException("Retry limit (${settings.customerRetryLimit}) reached for this payment intent."))
            }
            val exif = EvidenceCryptoAndHash.extractExifMetadata(rawBytes)
            val decodedBitmap = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size)
                ?: return Result.failure(IllegalArgumentException("Unsupported or unreadable image format."))

            val width = decodedBitmap.width
            val height = decodedBitmap.height
            val pHash = EvidenceCryptoAndHash.computePerceptualDHash(decodedBitmap)

            // Compress into <= 240 KB JPEG so the Base64 dataUri always fits Firestore limits cleanly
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
            if (evidenceBytes.size > 260_000) {
                return Result.failure(IllegalArgumentException("Screenshot exceeds 340 KB base64 limit even after compression."))
            }

            val sha256 = EvidenceCryptoAndHash.sha256Hex(evidenceBytes)
            val dataUri = "data:image/jpeg;base64," + Base64.encodeToString(evidenceBytes, Base64.NO_WRAP)
            val businessId = workspace.business.id
            val submissionId = "sub_${UUID.randomUUID().toString().replace("-", "").take(14)}"
            val now = Timestamp.now()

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

            val orderRef = bizDoc(businessId).collection("orders").document(order.id)
            firestore.runBatch { b ->
                b.set(bizDoc(businessId).collection("paymentSubmissions").document(submissionId), subMap)
                b.update(
                    bizDoc(businessId).collection("paymentIntents").document(intent.id),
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
                    bizDoc(businessId).collection("orderReservations").document(order.id),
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
                        "action" to "UPI_EVIDENCE_SUBMITTED_FOR_REVIEW",
                        "detail" to "Screenshot received (Ref claimed: ${claimedUtrReference.ifBlank { "None" }}). Order stays locked until merchant verification.",
                        "actorUserId" to uid,
                        "actorName" to workspace.currentProfile.fullName,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                b.set(
                    bizDoc(businessId).collection("paymentVerificationEvents").document(UUID.randomUUID().toString()),
                    mapOf(
                        "businessId" to businessId,
                        "paymentIntentId" to intent.id,
                        "paymentSubmissionId" to submissionId,
                        "previousStatus" to intent.status,
                        "newStatus" to PaymentLifecycleState.EVIDENCE_SUBMITTED.wireValue,
                        "action" to "CUSTOMER_EVIDENCE_UPLOADED",
                        "reason" to "Order ${order.orderNumber} evidence uploaded for AI screening & merchant review",
                        "actorUserId" to uid,
                        "actorName" to order.customerName,
                        "eventTimestamp" to now
                    )
                )
                b.set(
                    bizDoc(businessId).collection("paymentNotifications").document(UUID.randomUUID().toString()),
                    mapOf(
                        "businessId" to businessId,
                        "submissionId" to submissionId,
                        "notificationType" to "NEW_SUBMISSION",
                        "title" to "New Payment Evidence: ${order.orderNumber}",
                        "message" to "${order.customerName} submitted ${OrderValidationEngine.formatOrderAmountInr(claimedAmountPaise)} proof.",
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
                    expectedMerchantName = intent.expectedMerchantName,
                    expectedMerchantVpa = intent.expectedMerchantVpa,
                    originalFilename = originalFilename,
                    fileSizeBytes = evidenceBytes.size,
                    imageWidth = width,
                    imageHeight = height,
                    originalEvidenceDataUri = dataUri,
                    screenshotSha256 = sha256,
                    screenshotPerceptualHash = pHash,
                    submissionStatus = PaymentLifecycleState.EVIDENCE_SUBMITTED.wireValue,
                    riskLevel = RiskLevel.MEDIUM.wireValue
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun importMerchantStatementCsv(
        workspace: Phase1Workspace,
        filename: String,
        csvBytes: ByteArray,
        submissions: List<PaymentSubmission>,
        confirmedLocks: List<ConfirmedTransactionLock>
    ): Result<List<StatementReconciliationRow>> {
        return try {
            val uid = requireUserId()
            requirePerm(workspace, PermissionKey.PAYMENTS_RECONCILIATION_IMPORT)
            val businessId = workspace.business.id
            val sha256 = EvidenceCryptoAndHash.sha256Hex(csvBytes)
            val rows = MerchantStatementCsvParser.parseAndReconcile(
                csvText = csvBytes.toString(Charsets.UTF_8),
                submissions = submissions,
                confirmedLocks = confirmedLocks
            )
            val matched = rows.count { it.matchStatus in listOf("VERIFIED_MATCH", "READY_TO_RECONCILE") }
            val unmatched = rows.count { it.matchStatus in listOf("UNMATCHED", "UNMATCHED_CREDIT") }
            val mismatches = rows.count { it.matchStatus == "AMOUNT_MISMATCH" }
            val repeats = rows.count { it.matchStatus == "REPEATED_IN_STATEMENT" }
            val now = Timestamp.now()

            firestore.runBatch { b ->
                b.set(
                    bizDoc(businessId).collection("paymentReconciliationImports").document(UUID.randomUUID().toString()),
                    mapOf(
                        "businessId" to businessId,
                        "filename" to filename.take(160),
                        "fileSha256" to sha256,
                        "importedBy" to uid,
                        "importedByName" to workspace.currentProfile.fullName,
                        "importStatus" to "COMPLETED",
                        "recordsProcessed" to rows.size,
                        "recordsMatched" to matched,
                        "recordsUnmatched" to unmatched,
                        "mismatchCount" to mismatches,
                        "duplicateReferenceCount" to repeats,
                        "createdAt" to now
                    )
                )
                b.set(
                    bizDoc(businessId).collection("auditLogs").document(UUID.randomUUID().toString()),
                    mapOf(
                        "businessId" to businessId,
                        "actorUserId" to uid,
                        "actorName" to workspace.currentProfile.fullName,
                        "actorRole" to workspace.currentRole.wireValue,
                        "action" to "STATEMENT_CSV_IMPORTED",
                        "entityType" to "RECONCILIATION_IMPORT",
                        "entityId" to filename.take(80),
                        "previousValues" to emptyMap<String, String>(),
                        "newValues" to mapOf("processed" to rows.size.toString(), "matched" to matched.toString(), "mismatches" to mismatches.toString()),
                        "reason" to "Official merchant statement CSV imported for reconciliation",
                        "createdAt" to now
                    )
                )
            }.await()
            Result.success(rows)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun markNotificationRead(businessId: String, notificationId: String) {
        try {
            bizDoc(businessId).collection("paymentNotifications").document(notificationId)
                .update(mapOf("read" to true))
                .await()
        } catch (_: Exception) {
        }
    }
}
