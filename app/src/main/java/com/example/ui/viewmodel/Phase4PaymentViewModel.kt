package com.example.ui.viewmodel

import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firebase.BajrangPaymentRepository
import com.example.data.model.AmountMatchOutcome
import com.example.data.model.FreshnessBucket
import com.example.data.model.MerchantPaymentSettings
import com.example.data.model.MerchantQrVersion
import com.example.data.model.MerchantVerificationSource
import com.example.data.model.PaymentDashboardMetrics
import com.example.data.model.PaymentExtraction
import com.example.data.model.PaymentIntent
import com.example.data.model.PaymentLifecycleState
import com.example.data.model.PaymentQueueFilter
import com.example.data.model.PaymentQueueItem
import com.example.data.model.PaymentQueueTab
import com.example.data.model.PaymentSubmission
import com.example.data.model.PaymentWorkspaceState
import com.example.data.model.PermissionKey
import com.example.data.model.Phase1Workspace
import com.example.data.model.ReferenceHistoryCategory
import com.example.data.model.RiskLevel
import com.example.data.model.StatementReconciliationRow
import com.example.util.DecodedQrResult
import com.example.util.ImageEncodingUtils
import com.example.util.NetworkMonitor
import com.example.util.UpiReferenceNormalizer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.TimeZone

class Phase4PaymentViewModel(
    private val repository: BajrangPaymentRepository,
    private val networkMonitor: NetworkMonitor
) : ViewModel() {

    private val _workspace = MutableStateFlow<Phase1Workspace?>(null)
    private val _paymentState = MutableStateFlow(PaymentWorkspaceState())
    val paymentState: StateFlow<PaymentWorkspaceState> = _paymentState.asStateFlow()

    private val _filter = MutableStateFlow(PaymentQueueFilter())
    val filter: StateFlow<PaymentQueueFilter> = _filter.asStateFlow()

    private val _selectedSubmissionId = MutableStateFlow<String?>(null)
    val selectedSubmissionId: StateFlow<String?> = _selectedSubmissionId.asStateFlow()

    private val _isMutating = MutableStateFlow(false)
    val isMutating: StateFlow<Boolean> = _isMutating.asStateFlow()

    private val _actionMessage = MutableStateFlow<String?>(null)
    val actionMessage: StateFlow<String?> = _actionMessage.asStateFlow()

    private val _statementRows = MutableStateFlow<List<StatementReconciliationRow>>(emptyList())
    val statementRows: StateFlow<List<StatementReconciliationRow>> = _statementRows.asStateFlow()

    val isOnline: StateFlow<Boolean> = networkMonitor.observeIsOnline()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    private var listenerJob: Job? = null
    private var boundKey: String? = null
    private var officialQrBootAttemptedForBiz: String? = null

    val dashboardMetrics: StateFlow<PaymentDashboardMetrics> = _paymentState
        .combine(_workspace) { state, _ -> computeMetrics(state) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), PaymentDashboardMetrics())

    val filteredQueue: StateFlow<List<PaymentQueueItem>> = combine(_paymentState, _filter) { state, flt ->
        buildFilteredQueue(state, flt)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun bindWorkspace(workspace: Phase1Workspace) {
        val perms = workspace.effectivePermissions
        val key = "${workspace.business.id}|${perms.joinToString(",") { it.wireKey }}"
        if (boundKey == key) return
        boundKey = key
        _workspace.value = workspace

        listenerJob?.cancel()
        listenerJob = viewModelScope.launch {
            repository.observePaymentWorkspace(workspace.business.id, perms)
                .catch { e ->
                    if (e is CancellationException) throw e
                    Log.e("Phase4PaymentVM", "Payment stream error", e)
                    _paymentState.value = _paymentState.value.copy(isLoading = false)
                }
                .collect { state ->
                    _paymentState.value = state
                    if (!state.isLoading && state.qrVersions.isEmpty() &&
                        officialQrBootAttemptedForBiz != workspace.business.id &&
                        perms.contains(PermissionKey.PAYMENTS_QR_MANAGE)
                    ) {
                        repository.ensureOfficialQrInitialized(workspace)
                            .onSuccess { officialQrBootAttemptedForBiz = workspace.business.id }
                    }
                }
        }
    }

    fun clearMessage() {
        _actionMessage.value = null
    }

    fun updateFilter(transform: (PaymentQueueFilter) -> PaymentQueueFilter) {
        _filter.value = transform(_filter.value)
    }

    fun selectSubmissionForReview(workspace: Phase1Workspace, submission: PaymentSubmission?) {
        _selectedSubmissionId.value = submission?.id
        if (submission != null && workspace.effectivePermissions.contains(PermissionKey.PAYMENTS_EVIDENCE_READ)) {
            viewModelScope.launch {
                repository.logEvidenceAccess(workspace, submission, "ADMIN_VERIFICATION_DESK")
            }
        }
    }

    fun logFullscreenEvidenceView(workspace: Phase1Workspace, submission: PaymentSubmission) {
        viewModelScope.launch {
            repository.logEvidenceAccess(workspace, submission, "FULLSCREEN_ZOOM")
        }
    }

    fun ensureOfficialQrNow(workspace: Phase1Workspace) {
        if (!requireOnline()) return
        runMutation {
            repository.ensureOfficialQrInitialized(workspace)
                .onSuccess { created ->
                    _actionMessage.value = if (created) {
                        "Official Divyansh Kashyap UPI QR initialized and activated."
                    } else {
                        "Official QR is already initialized."
                    }
                }
                .onFailure { _actionMessage.value = it.localizedMessage ?: "Failed to initialize official QR." }
        }
    }

    fun uploadReplacementQr(
        workspace: Phase1Workspace,
        filename: String,
        rawBytes: ByteArray,
        decoded: DecodedQrResult,
        activateImmediately: Boolean,
        onSuccess: () -> Unit
    ) {
        if (!requireOnline()) return
        runMutation {
            val state = _paymentState.value
            repository.uploadReplacementQr(
                workspace = workspace,
                currentSettings = state.settings,
                existingVersions = state.qrVersions,
                filename = filename,
                rawBytes = rawBytes,
                decoded = decoded,
                activateImmediately = activateImmediately
            ).onSuccess {
                _actionMessage.value = if (activateImmediately) {
                    "Replaced & activated QR version #${it.versionNumber}."
                } else {
                    "Staged QR version #${it.versionNumber} pending owner approval."
                }
                onSuccess()
            }.onFailure {
                _actionMessage.value = it.localizedMessage ?: "QR replacement failed."
            }
        }
    }

    fun toggleQrActivation(workspace: Phase1Workspace, target: MerchantQrVersion, activate: Boolean) {
        if (!requireOnline()) return
        runMutation {
            val state = _paymentState.value
            repository.toggleQrStatus(workspace, target, state.qrVersions, state.settings, activate)
                .onSuccess {
                    _actionMessage.value = if (activate) {
                        "QR v${target.versionNumber} (${target.merchantVpa}) activated for checkout."
                    } else {
                        "QR deactivated; customer payment submissions paused."
                    }
                }
                .onFailure { _actionMessage.value = it.localizedMessage ?: "Failed to update QR status." }
        }
    }

    fun savePaymentSettings(workspace: Phase1Workspace, updated: MerchantPaymentSettings) {
        if (!requireOnline()) return
        runMutation {
            val state = _paymentState.value
            repository.savePaymentSettings(workspace, state.settings, updated, state.activeQr)
                .onSuccess { _actionMessage.value = "Verification settings updated and audited." }
                .onFailure { _actionMessage.value = it.localizedMessage ?: "Failed to save payment settings." }
        }
    }

    fun runScreening(workspace: Phase1Workspace, submission: PaymentSubmission) {
        if (!requireOnline()) return
        runMutation {
            val state = _paymentState.value
            val intent = state.intents.firstOrNull { it.id == submission.paymentIntentId }
            val bmp: Bitmap? = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                ImageEncodingUtils.decodeDataUriToBitmap(submission.originalEvidenceDataUri)
            }
            repository.runAiAndDeterministicScreening(workspace, submission, intent, bmp, state)
                .onSuccess { res ->
                    _actionMessage.value = if (res.aiServiceAvailable) {
                        "AI + rule screening complete (${res.riskLevel.uppercase()})."
                    } else {
                        "AI unavailable; deterministic checks saved for manual merchant verification."
                    }
                }
                .onFailure { _actionMessage.value = it.localizedMessage ?: "Screening failed." }
        }
    }

    fun saveHumanCorrection(
        workspace: Phase1Workspace,
        extraction: PaymentExtraction,
        amountPaise: Long,
        ref: String,
        payerName: String
    ) {
        if (!requireOnline()) return
        runMutation {
            repository.saveHumanOcrCorrection(workspace, extraction, amountPaise, ref, payerName)
                .onSuccess { _actionMessage.value = "Human correction saved separately from raw OCR." }
                .onFailure { _actionMessage.value = it.localizedMessage ?: "Failed to save correction." }
        }
    }

    fun confirmMerchantPayment(
        workspace: Phase1Workspace,
        submission: PaymentSubmission,
        intent: PaymentIntent,
        merchantTransactionFound: Boolean,
        merchantAccountConfirmed: Boolean,
        merchantAmountPaise: Long,
        merchantReferenceRaw: String,
        transactionDate: String,
        transactionTime: String,
        verificationSource: MerchantVerificationSource,
        verificationNotes: String,
        onSuccess: () -> Unit
    ) {
        if (!requireOnline()) return
        runMutation {
            repository.confirmMerchantPayment(
                workspace = workspace,
                submission = submission,
                intent = intent,
                settings = _paymentState.value.settings,
                merchantTransactionFound = merchantTransactionFound,
                merchantAccountConfirmed = merchantAccountConfirmed,
                merchantAmountPaise = merchantAmountPaise,
                merchantReferenceRaw = merchantReferenceRaw,
                transactionDate = transactionDate,
                transactionTime = transactionTime,
                verificationSource = verificationSource,
                verificationNotes = verificationNotes
            ).onSuccess { newState ->
                _actionMessage.value = if (newState == PaymentLifecycleState.AWAITING_SECOND_APPROVAL) {
                    "First approval recorded. Awaiting second authorized reviewer sign-off."
                } else {
                    "Payment VERIFIED against merchant transaction and order marked paid."
                }
                onSuccess()
            }.onFailure {
                _actionMessage.value = it.localizedMessage ?: "Verification rejected by safety rules."
            }
        }
    }

    fun transitionSubmission(
        workspace: Phase1Workspace,
        submission: PaymentSubmission,
        intent: PaymentIntent?,
        targetStatus: PaymentLifecycleState,
        reason: String,
        onSuccess: () -> Unit = {}
    ) {
        if (!requireOnline()) return
        runMutation {
            repository.transitionSubmissionDecision(workspace, submission, intent, targetStatus, reason)
                .onSuccess {
                    _actionMessage.value = "Submission updated to ${targetStatus.label}."
                    onSuccess()
                }
                .onFailure { _actionMessage.value = it.localizedMessage ?: "Status update failed." }
        }
    }

    fun importStatementCsv(workspace: Phase1Workspace, filename: String, bytes: ByteArray) {
        if (!requireOnline()) return
        runMutation {
            val state = _paymentState.value
            repository.importMerchantStatementCsv(workspace, filename, bytes, state.submissions, state.confirmedLocks)
                .onSuccess { rows ->
                    _statementRows.value = rows
                    _actionMessage.value = "Parsed ${rows.size} statement row(s)."
                }
                .onFailure { _actionMessage.value = it.localizedMessage ?: "CSV import failed." }
        }
    }

    fun markNotificationRead(businessId: String, notificationId: String) {
        viewModelScope.launch { repository.markNotificationRead(businessId, notificationId) }
    }

    private fun requireOnline(): Boolean {
        if (!isOnline.value) {
            _actionMessage.value = "Offline mode: payment decisions require live server confirmation."
            return false
        }
        return true
    }

    private fun runMutation(block: suspend () -> Unit) {
        viewModelScope.launch {
            _isMutating.value = true
            try {
                block()
            } finally {
                _isMutating.value = false
            }
        }
    }

    private fun computeMetrics(state: PaymentWorkspaceState): PaymentDashboardMetrics {
        val istTz = TimeZone.getTimeZone("Asia/Kolkata")
        val cal = Calendar.getInstance(istTz).apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val startOfTodayMs = cal.timeInMillis
        val riskBySub = state.riskAssessments.associateBy { it.submissionId }
        val extBySub = state.extractions.associateBy { it.submissionId }

        val pendingStates = setOf(
            PaymentLifecycleState.EVIDENCE_SUBMITTED,
            PaymentLifecycleState.PROCESSING,
            PaymentLifecycleState.SCREENING_COMPLETE,
            PaymentLifecycleState.NEEDS_REVIEW,
            PaymentLifecycleState.POSSIBLE_DUPLICATE,
            PaymentLifecycleState.MERCHANT_CHECK_REQUIRED,
            PaymentLifecycleState.AWAITING_SECOND_APPROVAL
        )

        val verifiedSubs = state.submissions.filter { it.statusEnum == PaymentLifecycleState.VERIFIED }
        return PaymentDashboardMetrics(
            todaysSubmissions = state.submissions.count { (it.createdAt?.toDate()?.time ?: 0L) >= startOfTodayMs },
            pendingVerification = state.submissions.count { it.statusEnum in pendingStates },
            evidenceProcessing = state.submissions.count {
                it.statusEnum in listOf(PaymentLifecycleState.EVIDENCE_SUBMITTED, PaymentLifecycleState.PROCESSING)
            },
            verifiedPayments = verifiedSubs.size,
            rejectedPayments = state.submissions.count { it.statusEnum == PaymentLifecycleState.REJECTED },
            potentialDuplicateRefs = state.submissions.count {
                it.duplicateStatusEnum in listOf(
                    ReferenceHistoryCategory.PREVIOUSLY_SUBMITTED,
                    ReferenceHistoryCategory.PREVIOUSLY_VERIFIED,
                    ReferenceHistoryCategory.ASSOCIATED_WITH_ANOTHER_ORDER
                ) || state.evidenceDuplicates.any { d -> d.currentSubmissionId == it.id }
            },
            amountMismatchAlerts = state.submissions.count { sub ->
                val checks = riskBySub[sub.id]?.deterministicChecks.orEmpty()
                val outcome = checks["amountOutcome"] as? String
                outcome in listOf(AmountMatchOutcome.UNDERPAYMENT.wireValue, AmountMatchOutcome.OVERPAYMENT.wireValue, AmountMatchOutcome.MISMATCH.wireValue)
            },
            merchantMismatchAlerts = state.submissions.count { sub ->
                val checks = riskBySub[sub.id]?.deterministicChecks.orEmpty()
                (checks["merchantMatchOutcome"] as? String) == "MISMATCH"
            },
            highRiskSubmissions = state.submissions.count { it.riskLevelEnum in listOf(RiskLevel.HIGH, RiskLevel.CRITICAL) },
            olderEvidenceCount = state.submissions.count {
                it.freshnessBucketEnum in listOf(FreshnessBucket.OLDER, FreshnessBucket.POSSIBLY_DELAYED, FreshnessBucket.BEFORE_ORDER)
            },
            missingReferencesCount = state.submissions.count { sub ->
                val ext = extBySub[sub.id]
                UpiReferenceNormalizer.normalize(sub.claimedTransactionReference) == "UNKNOWN" &&
                    UpiReferenceNormalizer.normalize(ext?.extractedTransactionReference) == "UNKNOWN"
            },
            totalVerifiedPaise = verifiedSubs.sumOf { it.expectedAmountPaise }
        )
    }

    private fun buildFilteredQueue(state: PaymentWorkspaceState, flt: PaymentQueueFilter): List<PaymentQueueItem> {
        val intentsById = state.intents.associateBy { it.id }
        val extBySub = state.extractions.associateBy { it.submissionId }
        val riskBySub = state.riskAssessments.associateBy { it.submissionId }
        val confBySub = state.confirmations.associateBy { it.submissionId }
        val dupsBySub = state.evidenceDuplicates.groupBy { it.currentSubmissionId }

        val items = state.submissions.map { sub ->
            PaymentQueueItem(
                submission = sub,
                intent = intentsById[sub.paymentIntentId],
                extraction = extBySub[sub.id],
                riskAssessment = riskBySub[sub.id],
                confirmation = confBySub[sub.id],
                duplicates = dupsBySub[sub.id].orEmpty()
            )
        }

        val tabFiltered = items.filter { item ->
            val st = item.submission.statusEnum
            when (flt.tab) {
                PaymentQueueTab.ALL -> true
                PaymentQueueTab.NEW -> st in listOf(PaymentLifecycleState.EVIDENCE_SUBMITTED, PaymentLifecycleState.AWAITING_EVIDENCE)
                PaymentQueueTab.PROCESSING -> st in listOf(PaymentLifecycleState.PROCESSING, PaymentLifecycleState.SCREENING_COMPLETE)
                PaymentQueueTab.NEEDS_REVIEW -> st in listOf(PaymentLifecycleState.NEEDS_REVIEW, PaymentLifecycleState.DISPUTED, PaymentLifecycleState.AWAITING_SECOND_APPROVAL)
                PaymentQueueTab.POSSIBLE_DUPLICATE -> st == PaymentLifecycleState.POSSIBLE_DUPLICATE || item.duplicates.isNotEmpty()
                PaymentQueueTab.HIGH_RISK -> item.submission.riskLevelEnum in listOf(RiskLevel.HIGH, RiskLevel.CRITICAL)
                PaymentQueueTab.READY_FOR_MERCHANT_CHECK -> st == PaymentLifecycleState.MERCHANT_CHECK_REQUIRED
                PaymentQueueTab.VERIFIED -> st in listOf(PaymentLifecycleState.VERIFIED, PaymentLifecycleState.MERCHANT_CONFIRMED)
                PaymentQueueTab.REJECTED -> st == PaymentLifecycleState.REJECTED
                PaymentQueueTab.EXPIRED -> st == PaymentLifecycleState.EXPIRED
            }
        }

        val queryFiltered = tabFiltered.filter { item ->
            val q = flt.query.trim().lowercase()
            val sub = item.submission
            val matchesQuery = q.isEmpty() ||
                sub.orderReference.lowercase().contains(q) ||
                sub.id.lowercase().contains(q) ||
                sub.customerNameSnapshot.lowercase().contains(q) ||
                sub.claimedPayerName.lowercase().contains(q) ||
                sub.claimedTransactionReference.lowercase().contains(q) ||
                item.extraction?.extractedTransactionReference.orEmpty().lowercase().contains(q)
            val minOk = flt.minAmountPaise == null || sub.expectedAmountPaise >= flt.minAmountPaise
            val maxOk = flt.maxAmountPaise == null || sub.expectedAmountPaise <= flt.maxAmountPaise
            val createdMs = sub.createdAt?.toDate()?.time ?: 0L
            val startOk = flt.startDateMillis == null || createdMs >= flt.startDateMillis
            val endOk = flt.endDateMillis == null || createdMs <= flt.endDateMillis
            matchesQuery && minOk && maxOk && startOk && endOk
        }

        return if (flt.sortOldestUnresolvedFirst) {
            queryFiltered.sortedBy { it.submission.createdAt?.seconds ?: Long.MAX_VALUE }
        } else {
            queryFiltered.sortedByDescending { it.submission.createdAt?.seconds ?: 0L }
        }
    }
}
