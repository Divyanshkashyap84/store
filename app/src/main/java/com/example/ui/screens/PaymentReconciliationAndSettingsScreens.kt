package com.example.ui.screens

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.MerchantPaymentSettings
import com.example.data.model.PaymentWorkspaceState
import com.example.data.model.PermissionKey
import com.example.data.model.Phase1Workspace
import com.example.data.model.StatementReconciliationRow
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusInfo
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning
import com.example.util.CurrencyMath
import com.example.util.IstTimeFormatter

@Composable
fun TransactionReconciliationScreen(
    workspace: Phase1Workspace,
    paymentState: PaymentWorkspaceState,
    statementRows: List<StatementReconciliationRow>,
    isMutating: Boolean,
    isOnline: Boolean,
    onImportStatementCsv: (filename: String, bytes: ByteArray) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val canRead = workspace.effectivePermissions.contains(PermissionKey.PAYMENTS_RECONCILIATION_READ)
    val canImport = workspace.effectivePermissions.contains(PermissionKey.PAYMENTS_RECONCILIATION_IMPORT)

    if (!canRead) {
        RestrictedPaymentScreen("Reconciliation Access Restricted", "Your role lacks payments.reconciliation.read permission.")
        return
    }

    var refQuery by remember { mutableStateOf("") }
    var importError by remember { mutableStateOf<String?>(null) }

    val csvPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        importError = null
        try {
            val filename = context.contentResolver.query(uri, null, null, null, null)?.use { c ->
                val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0 && c.moveToFirst()) c.getString(idx) else null
            } ?: "merchant_statement.csv"
            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: throw IllegalStateException("Could not read CSV file.")
            if (bytes.size > 2 * 1024 * 1024) {
                importError = "Statement file exceeds 2 MB limit."
                return@rememberLauncherForActivityResult
            }
            onImportStatementCsv(filename, bytes)
        } catch (e: Exception) {
            importError = e.localizedMessage ?: "Failed to read CSV file."
        }
    }

    val filteredLocks = remember(paymentState.confirmedLocks, refQuery) {
        val q = refQuery.trim().lowercase()
        if (q.isEmpty()) paymentState.confirmedLocks
        else paymentState.confirmedLocks.filter {
            it.normalizedReference.lowercase().contains(q) || it.orderReference.lowercase().contains(q)
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("reconciliation_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Default.AccountBalance, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Official Merchant Statement Reconciliation", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "Import official bank or UPI merchant CSV exports (columns: UTR/Ref, Amount, Date, Remarks) to match confirmed & pending submissions.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    importError?.let { err ->
                        Surface(color = MaterialTheme.colorScheme.errorContainer, shape = RoundedCornerShape(8.dp)) {
                            Text(err, color = MaterialTheme.colorScheme.onErrorContainer, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(10.dp))
                        }
                    }
                    Button(
                        onClick = { csvPicker.launch("text/*") },
                        enabled = canImport && !isMutating && isOnline,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("import_statement_csv_btn")
                    ) {
                        Icon(Icons.Default.UploadFile, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Import Official Merchant CSV Statement")
                    }
                }
            }
        }

        if (statementRows.isNotEmpty()) {
            item {
                Text("Parsed Statement Rows (${statementRows.size})", style = MaterialTheme.typography.titleMedium)
            }
            items(statementRows, key = { "${it.lineNumber}_${it.rawReference}" }) { row ->
                val tint = when (row.matchStatus) {
                    "VERIFIED_MATCH", "READY_TO_RECONCILE" -> StatusSuccess
                    "REPEATED_IN_STATEMENT", "AMOUNT_MISMATCH" -> StatusDanger
                    else -> StatusWarning
                }
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Line ${row.lineNumber} • ${row.normalizedReference}", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                            Surface(color = tint.copy(alpha = 0.14f), shape = RoundedCornerShape(6.dp)) {
                                Text(row.matchStatus, color = tint, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                            }
                        }
                        Text("${CurrencyMath.formatPaiseToInr(row.amountPaise)} • ${row.transactionDate} • ${row.remarks}", style = MaterialTheme.typography.bodySmall)
                        Text(row.detail, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        item {
            Text("Confirmed Transaction Uniqueness Registry (${filteredLocks.size})", style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(6.dp))
            OutlinedTextField(
                value = refQuery,
                onValueChange = { refQuery = it },
                placeholder = { Text("Filter confirmed UTR / Order Reference") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }

        if (filteredLocks.isEmpty()) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Text(
                        text = "No confirmed transaction locks recorded yet. Verified merchant confirmations atomically claim each normalized UTR here so a reference can never pay for two orders.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(filteredLocks, key = { it.id }) { lock ->
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("${lock.normalizedReference} → ${lock.orderReference}", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.titleSmall)
                        Text("${CurrencyMath.formatPaiseToInr(lock.confirmedAmountPaise)} • Confirmed ${IstTimeFormatter.formatIst(lock.confirmedAt?.toDate()?.time)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        if (paymentState.reconciliationImports.isNotEmpty()) {
            item {
                Text("Recent CSV Statement Imports", style = MaterialTheme.typography.titleMedium)
            }
            items(paymentState.reconciliationImports, key = { it.id }) { imp ->
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
                        Text(imp.filename, fontWeight = FontWeight.SemiBold)
                        Text("Processed ${imp.recordsProcessed} • Matched ${imp.recordsMatched} • Mismatch ${imp.mismatchCount} • Repeated ${imp.duplicateReferenceCount}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
fun PaymentVerificationSettingsScreen(
    workspace: Phase1Workspace,
    settings: MerchantPaymentSettings,
    isMutating: Boolean,
    isOnline: Boolean,
    onSaveSettings: (MerchantPaymentSettings) -> Unit,
    modifier: Modifier = Modifier
) {
    val canManage = workspace.effectivePermissions.contains(PermissionKey.PAYMENTS_SETTINGS_MANAGE)

    var paymentEnabled by remember(settings) { mutableStateOf(settings.paymentSubmissionEnabled) }
    var freshnessSecText by remember(settings) { mutableStateOf(settings.freshnessThresholdSeconds.toString()) }
    var maxAgeSecText by remember(settings) { mutableStateOf(settings.maximumSubmissionAgeSeconds.toString()) }
    var toleranceSecText by remember(settings) { mutableStateOf(settings.timestampToleranceSeconds.toString()) }
    var ocrEnabled by remember(settings) { mutableStateOf(settings.ocrEnabled) }
    var aiEnabled by remember(settings) { mutableStateOf(settings.aiScreeningEnabled) }
    var dupEnabled by remember(settings) { mutableStateOf(settings.duplicateCheckEnabled) }
    var exactHashEnabled by remember(settings) { mutableStateOf(settings.exactImageMatchingEnabled) }
    var perceptualEnabled by remember(settings) { mutableStateOf(settings.perceptualImageMatchingEnabled) }
    var metadataEnabled by remember(settings) { mutableStateOf(settings.metadataScreeningEnabled) }
    var highRiskRequired by remember(settings) { mutableStateOf(settings.highRiskReviewRequired) }
    var dualApprovalEnabled by remember(settings) { mutableStateOf(settings.dualApprovalEnabled) }
    var dualThresholdRupeesText by remember(settings) { mutableStateOf(CurrencyMath.formatPaisePlain(settings.dualApprovalThresholdPaise)) }
    var retentionDaysText by remember(settings) { mutableStateOf(settings.evidenceRetentionDays.toString()) }
    var retryLimitText by remember(settings) { mutableStateOf(settings.customerRetryLimit.toString()) }
    var instructionsText by remember(settings) { mutableStateOf(settings.paymentInstructions) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("payment_settings_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (!canManage) {
            item {
                Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = RoundedCornerShape(10.dp)) {
                    Row(modifier = Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Lock, contentDescription = null)
                        Text("Owner-only verification policy. Viewing in read-only mode.", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }

        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Checkout & Evidence Policy", style = MaterialTheme.typography.titleMedium)
                    SettingSwitchRow("Accept Customer Payment Submissions", paymentEnabled, canManage) { paymentEnabled = it }
                    OutlinedTextField(
                        value = instructionsText,
                        onValueChange = { instructionsText = it },
                        enabled = canManage,
                        label = { Text("Customer Checkout QR Payment Instructions") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = retentionDaysText,
                            onValueChange = { retentionDaysText = it },
                            enabled = canManage,
                            label = { Text("Retention (days)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = retryLimitText,
                            onValueChange = { retryLimitText = it },
                            enabled = canManage,
                            label = { Text("Retry Limit") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Dynamic Timestamp & Freshness Thresholds (IST)", style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(60L to "1m", 180L to "3m", 300L to "5m", 600L to "10m", 900L to "15m", 1800L to "30m").forEach { (sec, label) ->
                            FilterChip(
                                selected = freshnessSecText.toLongOrNull() == sec,
                                onClick = { if (canManage) freshnessSecText = sec.toString() },
                                label = { Text(label) }
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = freshnessSecText,
                            onValueChange = { freshnessSecText = it },
                            enabled = canManage,
                            label = { Text("Freshness (sec)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("freshness_seconds_input")
                        )
                        OutlinedTextField(
                            value = maxAgeSecText,
                            onValueChange = { maxAgeSecText = it },
                            enabled = canManage,
                            label = { Text("Max Age (sec)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = toleranceSecText,
                            onValueChange = { toleranceSecText = it },
                            enabled = canManage,
                            label = { Text("Clock Tol. (sec)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("AI Screening & Fraud Prevention", style = MaterialTheme.typography.titleMedium)
                    SettingSwitchRow("Gemini Vision OCR Extraction", ocrEnabled, canManage) { ocrEnabled = it }
                    SettingSwitchRow("AI Explainable Risk Screening", aiEnabled, canManage) { aiEnabled = it }
                    SettingSwitchRow("Historical Duplicate Reference Check", dupEnabled, canManage) { dupEnabled = it }
                    SettingSwitchRow("Exact SHA-256 Image Matching", exactHashEnabled, canManage) { exactHashEnabled = it }
                    SettingSwitchRow("Perceptual Screenshot Similarity (dHash)", perceptualEnabled, canManage) { perceptualEnabled = it }
                    SettingSwitchRow("EXIF Metadata Manipulation Check", metadataEnabled, canManage) { metadataEnabled = it }
                    SettingSwitchRow("High-Risk Mandatory Review Hold", highRiskRequired, canManage) { highRiskRequired = it }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    Text("Dual-Approval Governance", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                    SettingSwitchRow(
                        label = "Require 2nd Reviewer Sign-Off Above Threshold",
                        checked = dualApprovalEnabled,
                        enabled = canManage,
                        modifier = Modifier.testTag("dual_approval_switch")
                    ) { dualApprovalEnabled = it }
                    OutlinedTextField(
                        value = dualThresholdRupeesText,
                        onValueChange = { dualThresholdRupeesText = it },
                        enabled = canManage && dualApprovalEnabled,
                        label = { Text("Dual-Approval Order Threshold (₹)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("dual_approval_threshold_input")
                    )
                }
            }
        }

        if (canManage) {
            item {
                Button(
                    onClick = {
                        onSaveSettings(
                            settings.copy(
                                paymentSubmissionEnabled = paymentEnabled,
                                paymentInstructions = instructionsText.trim(),
                                freshnessThresholdSeconds = freshnessSecText.toLongOrNull() ?: 600L,
                                maximumSubmissionAgeSeconds = maxAgeSecText.toLongOrNull() ?: 7200L,
                                timestampToleranceSeconds = toleranceSecText.toLongOrNull() ?: 300L,
                                ocrEnabled = ocrEnabled,
                                aiScreeningEnabled = aiEnabled,
                                duplicateCheckEnabled = dupEnabled,
                                exactImageMatchingEnabled = exactHashEnabled,
                                perceptualImageMatchingEnabled = perceptualEnabled,
                                metadataScreeningEnabled = metadataEnabled,
                                highRiskReviewRequired = highRiskRequired,
                                dualApprovalEnabled = dualApprovalEnabled,
                                dualApprovalThresholdPaise = CurrencyMath.parseRupeesToPaise(dualThresholdRupeesText) ?: 200_000L,
                                evidenceRetentionDays = retentionDaysText.toIntOrNull() ?: 180,
                                customerRetryLimit = retryLimitText.toIntOrNull() ?: 3
                            )
                        )
                    },
                    enabled = !isMutating && isOnline,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("save_payment_settings_btn")
                ) {
                    Icon(Icons.Default.Save, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Save Verification Settings")
                }
            }
        }
    }
}

@Composable
private fun SettingSwitchRow(
    label: String,
    checked: Boolean,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange, enabled = enabled)
    }
}

@Composable
fun PaymentAuditHistoryScreen(
    workspace: Phase1Workspace,
    paymentState: PaymentWorkspaceState,
    modifier: Modifier = Modifier
) {
    val canAudit = workspace.effectivePermissions.contains(PermissionKey.PAYMENTS_AUDIT_READ)
    if (!canAudit) {
        RestrictedPaymentScreen("Audit History Restricted", "Your role lacks payments.audit.read permission.")
        return
    }

    var filterQuery by remember { mutableStateOf("") }
    val filteredEvents = remember(paymentState.verificationEvents, filterQuery) {
        val q = filterQuery.trim().lowercase()
        if (q.isEmpty()) paymentState.verificationEvents
        else paymentState.verificationEvents.filter {
            it.action.lowercase().contains(q) ||
                it.paymentSubmissionId.lowercase().contains(q) ||
                it.actorName.lowercase().contains(q) ||
                it.reason.lowercase().contains(q)
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("payment_audit_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text("Immutable Financial & Evidence Access Audit Log", style = MaterialTheme.typography.titleLarge)
            Spacer(modifier = Modifier.height(6.dp))
            OutlinedTextField(
                value = filterQuery,
                onValueChange = { filterQuery = it },
                placeholder = { Text("Filter by action, staff, submission ID, or reason") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }

        if (filteredEvents.isEmpty()) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Text(
                        text = "No payment verification events recorded matching current filter.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(filteredEvents, key = { it.id }) { ev ->
                val badgeTint = when {
                    ev.action.contains("VERIFIED") -> StatusSuccess
                    ev.action.contains("REJECTED") -> StatusDanger
                    ev.action.contains("CONFIDENTIAL") -> StatusInfo
                    else -> StatusWarning
                }
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(ev.action, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = badgeTint)
                            Text(IstTimeFormatter.formatIst(ev.eventTimestamp?.toDate()?.time), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text("${ev.actorName.ifBlank { ev.actorUserId }} • ${ev.previousStatus} → ${ev.newStatus}", style = MaterialTheme.typography.bodySmall)
                        if (ev.reason.isNotBlank()) Text(ev.reason, style = MaterialTheme.typography.bodySmall)
                        Text("Submission: ${ev.paymentSubmissionId}", style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}
