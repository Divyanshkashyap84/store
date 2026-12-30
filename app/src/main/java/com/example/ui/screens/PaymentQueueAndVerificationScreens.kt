package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.GppMaybe
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.data.model.FreshnessBucket
import com.example.data.model.MerchantVerificationSource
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
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusInfo
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning
import com.example.util.CurrencyMath
import com.example.util.DeterministicVerificationRules
import com.example.util.ImageEncodingUtils
import com.example.util.IstTimeFormatter
import com.example.util.UpiReferenceNormalizer

enum class PaymentQueuePreset(
    val title: String,
    val subtitle: String,
    val defaultTab: PaymentQueueTab
) {
    INCOMING("Incoming Payment Submissions", "Customer payment evidence awaiting screening & merchant verification", PaymentQueueTab.ALL),
    AI_VERIFICATION("AI Verification Workbench", "OCR extraction, structured comparison & AI risk screening", PaymentQueueTab.PROCESSING),
    DUPLICATE_DETECTION("Duplicate Reference & Image Monitor", "Repeated UTR/RRN refs, exact SHA-256 & perceptual matches", PaymentQueueTab.POSSIBLE_DUPLICATE),
    SUSPICIOUS("Suspicious & High-Risk Payments", "Amount/merchant mismatches, older timestamps & fraud alerts", PaymentQueueTab.HIGH_RISK),
    VERIFIED("Verified Payments Ledger", "Confirmed incoming merchant credits matched with unique references", PaymentQueueTab.VERIFIED),
    REJECTED("Rejected Payment Submissions", "Declined or invalid payment submissions with audit reasons", PaymentQueueTab.REJECTED),
    HISTORY("Full Payment History", "Complete payment lifecycle records across all statuses", PaymentQueueTab.ALL)
}

@Composable
fun PaymentSubmissionsQueueScreen(
    preset: PaymentQueuePreset,
    workspace: Phase1Workspace,
    paymentState: PaymentWorkspaceState,
    filter: PaymentQueueFilter,
    filteredItems: List<PaymentQueueItem>,
    selectedSubmissionId: String?,
    isMutating: Boolean,
    isOnline: Boolean,
    onUpdateFilter: ((PaymentQueueFilter) -> PaymentQueueFilter) -> Unit,
    onSelectSubmission: (PaymentSubmission?) -> Unit,
    onLogFullscreenEvidence: (PaymentSubmission) -> Unit,
    onRunScreening: (PaymentSubmission) -> Unit,
    onSaveHumanCorrection: (PaymentExtraction, Long, String, String) -> Unit,
    onConfirmMerchantPayment: (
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
    ) -> Unit,
    onTransitionDecision: (PaymentSubmission, PaymentIntent?, PaymentLifecycleState, String, () -> Unit) -> Unit,
    modifier: Modifier = Modifier
) {
    val canReadSubs = workspace.effectivePermissions.contains(PermissionKey.PAYMENTS_SUBMISSIONS_READ)
    if (!canReadSubs) {
        RestrictedPaymentScreen("Payment Submissions Restricted", "Your role lacks payments.submissions.read permission.")
        return
    }

    LaunchedEffect(preset) {
        onUpdateFilter { it.copy(tab = preset.defaultTab) }
    }

    val selectedItem = remember(selectedSubmissionId, paymentState.submissions, paymentState.intents, paymentState.extractions, paymentState.riskAssessments) {
        if (selectedSubmissionId == null) null
        else {
            filteredItems.firstOrNull { it.submission.id == selectedSubmissionId }
                ?: paymentState.submissions.firstOrNull { it.id == selectedSubmissionId }?.let { sub ->
                    PaymentQueueItem(
                        submission = sub,
                        intent = paymentState.intents.firstOrNull { it.id == sub.paymentIntentId },
                        extraction = paymentState.extractions.firstOrNull { it.submissionId == sub.id },
                        riskAssessment = paymentState.riskAssessments.firstOrNull { it.submissionId == sub.id },
                        confirmation = paymentState.confirmations.firstOrNull { it.submissionId == sub.id },
                        duplicates = paymentState.evidenceDuplicates.filter { it.currentSubmissionId == sub.id }
                    )
                }
        }
    }

    if (selectedItem != null) {
        BackHandler { onSelectSubmission(null) }
        PaymentVerificationWorkspace(
            item = selectedItem,
            workspace = workspace,
            paymentState = paymentState,
            isMutating = isMutating,
            isOnline = isOnline,
            onBack = { onSelectSubmission(null) },
            onJumpToSubmission = { id ->
                paymentState.submissions.firstOrNull { it.id == id }?.let { onSelectSubmission(it) }
            },
            onLogFullscreenEvidence = onLogFullscreenEvidence,
            onRunScreening = onRunScreening,
            onSaveHumanCorrection = onSaveHumanCorrection,
            onConfirmMerchantPayment = onConfirmMerchantPayment,
            onTransitionDecision = onTransitionDecision
        )
        return
    }

    var showAmountFilterRow by remember { mutableStateOf(false) }
    var minRupeesText by remember { mutableStateOf("") }
    var maxRupeesText by remember { mutableStateOf("") }
    var pageLimit by remember { mutableIntStateOf(25) }

    val pagedItems = remember(filteredItems, pageLimit) { filteredItems.take(pageLimit) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("payment_queue_screen")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(preset.title, style = MaterialTheme.typography.titleLarge)
            Text(preset.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

            OutlinedTextField(
                value = filter.query,
                onValueChange = { q -> onUpdateFilter { it.copy(query = q) } },
                placeholder = { Text("Search order #, UTR/ref, customer, or submission ID") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("queue_search_input")
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = { showAmountFilterRow = !showAmountFilterRow },
                    modifier = Modifier.testTag("queue_filter_toggle")
                ) {
                    Icon(Icons.Default.FilterList, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Amount / Date")
                }
                OutlinedButton(
                    onClick = { onUpdateFilter { it.copy(sortOldestUnresolvedFirst = !it.sortOldestUnresolvedFirst) } },
                    modifier = Modifier.testTag("queue_sort_toggle")
                ) {
                    Icon(Icons.Default.Sort, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (filter.sortOldestUnresolvedFirst) "Oldest First" else "Latest First")
                }
                Spacer(modifier = Modifier.weight(1f))
                Text("${filteredItems.size} items", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            }

            if (showAmountFilterRow) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = minRupeesText,
                        onValueChange = { raw ->
                            minRupeesText = raw
                            onUpdateFilter { it.copy(minAmountPaise = CurrencyMath.parseRupeesToPaise(raw)) }
                        },
                        label = { Text("Min ₹") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = maxRupeesText,
                        onValueChange = { raw ->
                            maxRupeesText = raw
                            onUpdateFilter { it.copy(maxAmountPaise = CurrencyMath.parseRupeesToPaise(raw)) }
                        },
                        label = { Text("Max ₹") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = filter.startDateMillis == null,
                        onClick = { onUpdateFilter { it.copy(startDateMillis = null, endDateMillis = null) } },
                        label = { Text("All Dates") }
                    )
                    FilterChip(
                        selected = filter.startDateMillis != null,
                        onClick = {
                            val now = System.currentTimeMillis()
                            onUpdateFilter { it.copy(startDateMillis = now - 86_400_000L, endDateMillis = now) }
                        },
                        label = { Text("Last 24h") }
                    )
                }
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(PaymentQueueTab.entries) { tab ->
                    FilterChip(
                        selected = filter.tab == tab,
                        onClick = { onUpdateFilter { it.copy(tab = tab) } },
                        label = { Text(tab.label) },
                        modifier = Modifier.testTag("queue_tab_${tab.name}")
                    )
                }
            }
        }

        if (pagedItems.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.Verified, contentDescription = null, tint = StatusSuccess, modifier = Modifier.size(40.dp))
                        Text("No Matching Payment Submissions", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "No real payment evidence matches '${filter.tab.label}' and the active search filters. Future customer checkout submissions from the website will sync here automatically.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(pagedItems, key = { it.submission.id }) { item ->
                    PaymentQueueCard(
                        item = item,
                        onClick = { onSelectSubmission(item.submission) }
                    )
                }
                if (filteredItems.size > pagedItems.size) {
                    item {
                        OutlinedButton(
                            onClick = { pageLimit += 25 },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Load 25 More (${filteredItems.size - pagedItems.size} remaining)")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PaymentQueueCard(
    item: PaymentQueueItem,
    onClick: () -> Unit
) {
    val sub = item.submission
    val riskColor = when (sub.riskLevelEnum) {
        RiskLevel.LOW -> StatusSuccess
        RiskLevel.MEDIUM -> StatusWarning
        RiskLevel.HIGH, RiskLevel.CRITICAL -> StatusDanger
    }
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("queue_card_${sub.id}"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${sub.orderReference} • ${sub.customerNameSnapshot.ifBlank { "Customer" }}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Expected: ${CurrencyMath.formatPaiseToInr(sub.expectedAmountPaise)} • UTR: ${sub.claimedTransactionReference.ifBlank { item.extraction?.extractedTransactionReference ?: "UNKNOWN" }}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(color = riskColor.copy(alpha = 0.14f), shape = RoundedCornerShape(8.dp)) {
                    Text(
                        text = sub.riskLevelEnum.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = riskColor,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState())
            ) {
                BadgeChip(sub.statusEnum.label, StatusInfo)
                BadgeChip(sub.freshnessBucketEnum.label, if (sub.freshnessBucketEnum == FreshnessBucket.RECENT_LOOKING) StatusSuccess else StatusWarning)
                if (sub.duplicateStatusEnum !in listOf(ReferenceHistoryCategory.NEVER_SEEN_BEFORE, ReferenceHistoryCategory.REFERENCE_NOT_EXTRACTED)) {
                    BadgeChip(sub.duplicateStatusEnum.label, StatusDanger)
                }
                if (item.duplicates.isNotEmpty()) {
                    BadgeChip("Image Similarity Alert", StatusDanger)
                }
            }

            Text(
                text = "Received: ${IstTimeFormatter.formatIst(sub.serverReceivedAt?.toDate()?.time ?: sub.createdAt?.toDate()?.time)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun BadgeChip(label: String, tint: Color) {
    Surface(color = tint.copy(alpha = 0.12f), shape = RoundedCornerShape(6.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = tint,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PaymentVerificationWorkspace(
    item: PaymentQueueItem,
    workspace: Phase1Workspace,
    paymentState: PaymentWorkspaceState,
    isMutating: Boolean,
    isOnline: Boolean,
    onBack: () -> Unit,
    onJumpToSubmission: (String) -> Unit,
    onLogFullscreenEvidence: (PaymentSubmission) -> Unit,
    onRunScreening: (PaymentSubmission) -> Unit,
    onSaveHumanCorrection: (PaymentExtraction, Long, String, String) -> Unit,
    onConfirmMerchantPayment: (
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
    ) -> Unit,
    onTransitionDecision: (PaymentSubmission, PaymentIntent?, PaymentLifecycleState, String, () -> Unit) -> Unit
) {
    val sub = item.submission
    val intent = item.intent ?: PaymentIntent(
        id = sub.paymentIntentId,
        businessId = sub.businessId,
        orderReference = sub.orderReference,
        expectedAmountPaise = sub.expectedAmountPaise,
        expectedMerchantName = sub.expectedMerchantName,
        expectedMerchantVpa = sub.expectedMerchantVpa,
        status = sub.submissionStatus
    )
    val ext = item.extraction
    val report = remember(sub, intent, ext, paymentState.settings, paymentState.registryEntries, paymentState.confirmedLocks, paymentState.submissions) {
        DeterministicVerificationRules.evaluateSubmission(
            submission = sub,
            intent = intent,
            extraction = ext,
            settings = paymentState.settings,
            historicalRegistry = paymentState.registryEntries,
            confirmedLocks = paymentState.confirmedLocks,
            existingSubmissions = paymentState.submissions
        )
    }

    val canEvidence = workspace.effectivePermissions.contains(PermissionKey.PAYMENTS_EVIDENCE_READ)
    val canScreen = workspace.effectivePermissions.contains(PermissionKey.PAYMENTS_SCREENING_READ)
    val canVerify = workspace.effectivePermissions.contains(PermissionKey.PAYMENTS_VERIFY)
    val canReject = workspace.effectivePermissions.contains(PermissionKey.PAYMENTS_REJECT)

    var showFullscreenEvidence by remember { mutableStateOf(false) }
    var showRawOcr by remember { mutableStateOf(false) }
    var showCorrectionDialog by remember { mutableStateOf(false) }
    var decisionDialogTarget by remember { mutableStateOf<PaymentLifecycleState?>(null) }
    var decisionReason by remember { mutableStateOf("") }

    // Merchant confirmation form state
    var merchantTxFound by remember(sub.id) { mutableStateOf(false) }
    var merchantCreditConfirmed by remember(sub.id) { mutableStateOf(false) }
    var merchantAmountText by remember(sub.id, intent.expectedAmountPaise) {
        mutableStateOf(CurrencyMath.formatPaisePlain(intent.expectedAmountPaise))
    }
    var merchantRefText by remember(sub.id, ext) {
        mutableStateOf(
            ext?.humanCorrections?.get("correctedReference")?.takeIf { it.isNotBlank() }
                ?: ext?.extractedTransactionReference?.takeIf { !it.equals("UNKNOWN", true) }
                ?: sub.claimedTransactionReference
        )
    }
    var txDateText by remember(sub.id) { mutableStateOf("") }
    var txTimeText by remember(sub.id) { mutableStateOf("") }
    var sourceDropdownExpanded by remember { mutableStateOf(false) }
    var selectedSource by remember(sub.id) { mutableStateOf(MerchantVerificationSource.OFFICIAL_MERCHANT_UPI_APP) }
    var verificationNotes by remember(sub.id) { mutableStateOf("") }

    val parsedMerchantPaise = CurrencyMath.parseRupeesToPaise(merchantAmountText) ?: -1L
    val normalizedEnteredRef = UpiReferenceNormalizer.normalize(merchantRefText)
    val alreadyTerminal = sub.statusEnum in listOf(
        PaymentLifecycleState.VERIFIED,
        PaymentLifecycleState.REJECTED,
        PaymentLifecycleState.CANCELLED
    )
    val needsDualApproval = paymentState.settings.dualApprovalEnabled && (
        intent.expectedAmountPaise >= paymentState.settings.dualApprovalThresholdPaise ||
            report.riskLevel in listOf(RiskLevel.HIGH, RiskLevel.CRITICAL)
        )
    val awaitingSecondApprover = sub.firstApprovedByUserId.isNotBlank()
    val sameApproverBlocked = awaitingSecondApprover && sub.firstApprovedByUserId == workspace.currentProfile.userId

    val confirmAllowed = canVerify &&
        isOnline &&
        !isMutating &&
        !alreadyTerminal &&
        !sameApproverBlocked &&
        merchantTxFound &&
        merchantCreditConfirmed &&
        parsedMerchantPaise == intent.expectedAmountPaise &&
        normalizedEnteredRef != "UNKNOWN"

    val zone1: @Composable () -> Unit = {
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("1. Original Evidence (Confidential)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    if (canEvidence) {
                        OutlinedButton(onClick = {
                            onLogFullscreenEvidence(sub)
                            showFullscreenEvidence = true
                        }) {
                            Icon(Icons.Default.ZoomIn, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Fullscreen")
                        }
                    }
                }
                if (!canEvidence) {
                    Text("Evidence view restricted by role permissions.", style = MaterialTheme.typography.bodySmall, color = StatusWarning)
                } else {
                    val bmp = remember(sub.originalEvidenceDataUri) {
                        ImageEncodingUtils.decodeDataUriToBitmap(sub.originalEvidenceDataUri)
                    }
                    if (bmp != null) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "Customer payment screenshot for ${sub.orderReference}",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(220.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFFF3F5F7))
                                .clickable {
                                    onLogFullscreenEvidence(sub)
                                    showFullscreenEvidence = true
                                }
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(120.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("No screenshot raster attached", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    Text(
                        text = "${sub.originalFilename.ifBlank { "evidence.jpg" }} • ${sub.imageWidth}x${sub.imageHeight} • ${sub.fileSizeBytes / 1024} KB",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text("SHA-256: ${sub.screenshotSha256.ifBlank { "N/A" }}", style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("dHash: ${sub.screenshotPerceptualHash.ifBlank { "N/A" }} • EXIF: ${sub.exifTimestamp.ifBlank { "None" }} ${sub.exifSoftware}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }

    val zone2: @Composable () -> Unit = {
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("2. Expected vs Claimed vs AI OCR", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    if (canScreen) {
                        OutlinedButton(
                            onClick = { onRunScreening(sub) },
                            enabled = !isMutating && isOnline,
                            modifier = Modifier.testTag("run_ai_screening_btn")
                        ) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(if (ext == null) "Run AI Screen" else "Re-Screen")
                        }
                    }
                }
                CompareRow("Amount", CurrencyMath.formatPaiseToInr(intent.expectedAmountPaise), CurrencyMath.formatPaiseToInr(sub.claimedAmountPaise), ext?.let { CurrencyMath.formatPaiseToInr(it.extractedAmountPaise) } ?: "Pending")
                CompareRow("Reference / UTR", "Unique required", sub.claimedTransactionReference.ifBlank { "UNKNOWN" }, ext?.extractedTransactionReference ?: "Pending")
                CompareRow("Beneficiary", "${intent.expectedMerchantName} (${intent.expectedMerchantVpa})", "Static Official QR", listOfNotNull(ext?.extractedMerchantName?.takeIf { it.isNotBlank() }, ext?.extractedMerchantVpa?.takeIf { it.isNotBlank() }).joinToString(" / ").ifBlank { "Pending" })
                CompareRow("Payer", sub.customerNameSnapshot.ifBlank { "—" }, sub.claimedPayerName.ifBlank { "—" }, ext?.extractedPayerName?.ifBlank { "—" } ?: "Pending")
                CompareRow("IST Timestamp", IstTimeFormatter.formatIst(intent.orderCreatedAt?.toDate()?.time), IstTimeFormatter.formatIst(sub.reportedPaymentAt?.toDate()?.time), IstTimeFormatter.formatIst(ext?.extractedPaymentAt?.toDate()?.time))

                if (ext != null) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("OCR Confidence: ${(ext.overallConfidence * 100).toInt()}%", style = MaterialTheme.typography.labelSmall)
                        LinearProgressIndicator(progress = { ext.overallConfidence.toFloat().coerceIn(0f, 1f) }, modifier = Modifier.weight(1f))
                    }
                    if (ext.humanCorrections.isNotEmpty()) {
                        Surface(color = StatusInfo.copy(alpha = 0.1f), shape = RoundedCornerShape(8.dp)) {
                            Text(
                                text = "Human Correction (${ext.humanCorrections["correctedBy"]}): Ref=${ext.humanCorrections["correctedReference"]}",
                                style = MaterialTheme.typography.labelSmall,
                                color = StatusInfo,
                                modifier = Modifier.padding(8.dp)
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { showRawOcr = !showRawOcr }) {
                            Text(if (showRawOcr) "Hide Raw OCR" else "View Raw OCR")
                        }
                        if (canScreen) {
                            TextButton(onClick = { showCorrectionDialog = true }) {
                                Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Add Human Correction")
                            }
                        }
                    }
                    if (showRawOcr) {
                        Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(8.dp)) {
                            Text(ext.rawOcrTextSecure.ifBlank { "No raw OCR text captured." }, style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace, modifier = Modifier.padding(8.dp))
                        }
                    }
                }
            }
        }
    }

    val zone3: @Composable () -> Unit = {
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val riskTint = when (report.riskLevel) {
                    RiskLevel.LOW -> StatusSuccess
                    RiskLevel.MEDIUM -> StatusWarning
                    RiskLevel.HIGH, RiskLevel.CRITICAL -> StatusDanger
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("3. Risk Signals & Freshness Analysis", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    BadgeChip(report.riskLevel.label, riskTint)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    BadgeChip(report.amountOutcome.label, if (report.amountOutcome.wireValue == "EXACT_MATCH") StatusSuccess else StatusDanger)
                    BadgeChip("Merchant: ${report.merchantMatchOutcome.label}", if (report.merchantMatchOutcome.wireValue in listOf("EXACT_MATCH", "STRONG_MATCH")) StatusSuccess else StatusWarning)
                    BadgeChip("Ref: ${report.referenceHistoryCategory.label}", if (report.referenceHistoryCategory == ReferenceHistoryCategory.NEVER_SEEN_BEFORE) StatusSuccess else StatusDanger)
                }
                Surface(color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f), shape = RoundedCornerShape(10.dp)) {
                    Column(modifier = Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("IST Freshness: ${report.freshnessAnalysis.bucket.label}", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                        Text(report.freshnessAnalysis.summary, style = MaterialTheme.typography.bodySmall)
                        Text("Order: ${report.freshnessAnalysis.orderIstText} | Reported: ${report.freshnessAnalysis.reportedIstText} | Upload: ${report.freshnessAnalysis.serverIstText}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                item.riskAssessment?.aiExplanation?.takeIf { it.isNotBlank() }?.let { expl ->
                    Text("AI Screening Note: $expl", style = MaterialTheme.typography.bodySmall, color = StatusInfo)
                }
                report.signals.forEach { sig ->
                    Text("• $sig", style = MaterialTheme.typography.bodySmall)
                }
                if (report.matchedSubmissionIds.isNotEmpty() || report.exactImageDuplicateIds.isNotEmpty() || report.similarImageMatches.isNotEmpty()) {
                    Text("Linked Duplicate Evidence:", style = MaterialTheme.typography.labelMedium, color = StatusDanger)
                    (report.matchedSubmissionIds + report.exactImageDuplicateIds + report.similarImageMatches.map { it.first }).distinct().forEach { dupId ->
                        TextButton(onClick = { onJumpToSubmission(dupId) }) {
                            Text("Open Linked Submission $dupId")
                        }
                    }
                }
                HorizontalDivider()
                Text("Mandatory Pending Checks:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                report.pendingChecks.forEach { chk ->
                    Text("✓ $chk", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }

    val zone4: @Composable () -> Unit = {
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier.testTag("merchant_confirmation_desk")
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("4. Merchant-Side Confirmation Desk", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Surface(color = StatusWarning.copy(alpha = 0.12f), shape = RoundedCornerShape(8.dp)) {
                    Text(
                        text = "Safety Policy: Confirm payment ONLY after verifying actual incoming INR credit in your official UPI app or bank statement.",
                        style = MaterialTheme.typography.labelSmall,
                        color = StatusWarning,
                        modifier = Modifier.padding(8.dp)
                    )
                }

                if (needsDualApproval) {
                    Surface(color = StatusInfo.copy(alpha = 0.12f), shape = RoundedCornerShape(8.dp)) {
                        Text(
                            text = if (awaitingSecondApprover) {
                                "Dual-Control Active: First sign-off recorded (${sub.firstApprovedByUserId}). Second distinct reviewer required."
                            } else {
                                "Dual-Control Required: High-value (>= ${CurrencyMath.formatPaiseToInr(paymentState.settings.dualApprovalThresholdPaise)}) or High-Risk submission requires 2 reviewers."
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = StatusInfo,
                            modifier = Modifier.padding(8.dp)
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Checkbox(
                        checked = merchantTxFound,
                        onCheckedChange = { merchantTxFound = it },
                        enabled = !alreadyTerminal,
                        modifier = Modifier.testTag("merchant_found_checkbox")
                    )
                    Text("Merchant Transaction Found in UPI / Bank History", style = MaterialTheme.typography.bodySmall)
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Confirmed Funds Credited to Official Account", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                    Switch(
                        checked = merchantCreditConfirmed,
                        onCheckedChange = { merchantCreditConfirmed = it },
                        enabled = !alreadyTerminal,
                        modifier = Modifier.testTag("merchant_credit_switch")
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = merchantAmountText,
                        onValueChange = { merchantAmountText = it },
                        label = { Text("Confirmed INR (₹)") },
                        singleLine = true,
                        isError = parsedMerchantPaise != intent.expectedAmountPaise,
                        modifier = Modifier.weight(1f).testTag("merchant_amount_input")
                    )
                    OutlinedTextField(
                        value = merchantRefText,
                        onValueChange = { merchantRefText = it },
                        label = { Text("Merchant UTR / Ref") },
                        singleLine = true,
                        isError = normalizedEnteredRef == "UNKNOWN",
                        modifier = Modifier.weight(1f).testTag("merchant_ref_input")
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = txDateText,
                        onValueChange = { txDateText = it },
                        label = { Text("Tx Date (DD/MM)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = txTimeText,
                        onValueChange = { txTimeText = it },
                        label = { Text("Tx Time (IST)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                ExposedDropdownMenuBox(
                    expanded = sourceDropdownExpanded,
                    onExpandedChange = { sourceDropdownExpanded = !sourceDropdownExpanded }
                ) {
                    OutlinedTextField(
                        value = selectedSource.label,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Merchant Verification Source") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = sourceDropdownExpanded) },
                        modifier = Modifier.menuAnchor().fillMaxWidth()
                    )
                    ExposedDropdownMenu(expanded = sourceDropdownExpanded, onDismissRequest = { sourceDropdownExpanded = false }) {
                        MerchantVerificationSource.entries.forEach { src ->
                            DropdownMenuItem(
                                text = { Text(src.label) },
                                onClick = {
                                    selectedSource = src
                                    sourceDropdownExpanded = false
                                }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = verificationNotes,
                    onValueChange = { verificationNotes = it },
                    label = { Text("Verification Notes") },
                    modifier = Modifier.fillMaxWidth()
                )

                Button(
                    onClick = {
                        onConfirmMerchantPayment(
                            sub,
                            intent,
                            merchantTxFound,
                            merchantCreditConfirmed,
                            parsedMerchantPaise,
                            merchantRefText,
                            txDateText,
                            txTimeText,
                            selectedSource,
                            verificationNotes
                        ) {}
                    },
                    enabled = confirmAllowed,
                    colors = ButtonDefaults.buttonColors(containerColor = StatusSuccess),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("confirm_verified_payment_btn")
                ) {
                    Icon(Icons.Default.CheckCircle, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        when {
                            alreadyTerminal -> "Status: ${sub.statusEnum.label}"
                            awaitingSecondApprover -> "Complete 2nd Reviewer Verification"
                            needsDualApproval -> "Record 1st Merchant Approval"
                            else -> "Confirm Verified Payment"
                        }
                    )
                }

                if (!alreadyTerminal) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = {
                                decisionReason = ""
                                decisionDialogTarget = PaymentLifecycleState.NEEDS_REVIEW
                            },
                            enabled = !isMutating && isOnline,
                            modifier = Modifier.weight(1f)
                        ) { Text("Needs Review") }
                        OutlinedButton(
                            onClick = {
                                decisionReason = ""
                                decisionDialogTarget = PaymentLifecycleState.AWAITING_EVIDENCE
                            },
                            enabled = !isMutating && isOnline,
                            modifier = Modifier.weight(1f)
                        ) { Text("Request Evidence") }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = {
                                decisionReason = ""
                                decisionDialogTarget = PaymentLifecycleState.DISPUTED
                            },
                            enabled = !isMutating && isOnline,
                            modifier = Modifier.weight(1f)
                        ) { Text("Escalate") }
                        if (canReject) {
                            Button(
                                onClick = {
                                    decisionReason = ""
                                    decisionDialogTarget = PaymentLifecycleState.REJECTED
                                },
                                enabled = !isMutating && isOnline,
                                colors = ButtonDefaults.buttonColors(containerColor = StatusDanger),
                                modifier = Modifier.weight(1f).testTag("reject_submission_btn")
                            ) {
                                Icon(Icons.Default.ReportProblem, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Reject")
                            }
                        }
                    }
                }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("verification_workspace")
    ) {
        Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 2.dp) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("workspace_back_btn")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to queue")
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("${sub.orderReference} • ${CurrencyMath.formatPaiseToInr(intent.expectedAmountPaise)}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("${sub.customerNameSnapshot} • ${sub.statusEnum.label}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                BadgeChip(sub.statusEnum.label, StatusInfo)
            }
        }

        BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
            if (maxWidth >= 840.dp) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        zone1()
                        zone2()
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        zone3()
                        zone4()
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    zone1()
                    zone2()
                    zone3()
                    zone4()
                }
            }
        }
    }

    if (showFullscreenEvidence) {
        val bmp = remember(sub.originalEvidenceDataUri) { ImageEncodingUtils.decodeDataUriToBitmap(sub.originalEvidenceDataUri) }
        var scale by remember { mutableFloatStateOf(1f) }
        val transformState = rememberTransformableState { zoomChange, _, _ ->
            scale = (scale * zoomChange).coerceIn(1f, 4f)
        }
        Dialog(onDismissRequest = { showFullscreenEvidence = false }) {
            Surface(shape = MaterialTheme.shapes.large, color = Color.Black, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("${sub.orderReference} • Confidential Evidence", color = Color.White, style = MaterialTheme.typography.titleSmall)
                        IconButton(onClick = { showFullscreenEvidence = false }) {
                            Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.White)
                        }
                    }
                    if (bmp != null) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(420.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .transformable(transformState),
                            contentAlignment = Alignment.Center
                        ) {
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = "Zoomable payment evidence",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer(scaleX = scale, scaleY = scale)
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("Pinch to zoom (${"%.1f".format(scale)}x)", color = Color.LightGray, style = MaterialTheme.typography.labelSmall)
                        TextButton(onClick = { scale = 1f }) { Text("Reset Zoom", color = Color.White) }
                    }
                }
            }
        }
    }

    if (showCorrectionDialog && ext != null) {
        var corrAmount by remember { mutableStateOf(CurrencyMath.formatPaisePlain(ext.extractedAmountPaise)) }
        var corrRef by remember { mutableStateOf(ext.extractedTransactionReference) }
        var corrPayer by remember { mutableStateOf(ext.extractedPayerName) }
        AlertDialog(
            onDismissRequest = { showCorrectionDialog = false },
            title = { Text("Record Human OCR Correction") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Original raw OCR output stays preserved in the audit database.", style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(value = corrAmount, onValueChange = { corrAmount = it }, label = { Text("Corrected Amount (₹)") }, singleLine = true)
                    OutlinedTextField(value = corrRef, onValueChange = { corrRef = it }, label = { Text("Corrected Reference / UTR") }, singleLine = true)
                    OutlinedTextField(value = corrPayer, onValueChange = { corrPayer = it }, label = { Text("Corrected Payer Name") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = {
                    val paise = CurrencyMath.parseRupeesToPaise(corrAmount) ?: ext.extractedAmountPaise
                    onSaveHumanCorrection(ext, paise, corrRef, corrPayer)
                    showCorrectionDialog = false
                }) { Text("Save Correction") }
            },
            dismissButton = {
                TextButton(onClick = { showCorrectionDialog = false }) { Text("Cancel") }
            }
        )
    }

    decisionDialogTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { decisionDialogTarget = null },
            title = { Text("Set Status: ${target.label}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Provide an explicit audit reason for marking ${sub.orderReference} as ${target.label}.", style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(
                        value = decisionReason,
                        onValueChange = { decisionReason = it },
                        label = { Text("Audit Reason") },
                        modifier = Modifier.fillMaxWidth().testTag("decision_reason_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onTransitionDecision(sub, intent, target, decisionReason.ifBlank { "Updated by merchant admin" }) {
                            decisionDialogTarget = null
                        }
                    },
                    enabled = decisionReason.trim().length >= 3 && !isMutating
                ) { Text("Confirm ${target.label}") }
            },
            dismissButton = {
                TextButton(onClick = { decisionDialogTarget = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun CompareRow(field: String, expected: String, claimed: String, ocr: String) {
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
        Text(field, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Expected", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(expected, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text("Claimed", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(claimed, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text("AI OCR", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(ocr, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
        HorizontalDivider(modifier = Modifier.padding(top = 4.dp), color = MaterialTheme.colorScheme.surfaceVariant)
    }
}
