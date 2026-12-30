package com.example.ui.screens

import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.GppMaybe
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Policy
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.data.model.MerchantQrVersion
import com.example.data.model.PaymentDashboardMetrics
import com.example.data.model.PaymentWorkspaceState
import com.example.data.model.PermissionKey
import com.example.data.model.Phase1Workspace
import com.example.data.model.QrVersionStatus
import com.example.ui.navigation.AdminDestination
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusInfo
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning
import com.example.util.CurrencyMath
import com.example.util.DecodedQrResult
import com.example.util.ImageEncodingUtils
import com.example.util.IstTimeFormatter
import com.example.util.OfficialMerchantQrSeed
import com.example.util.QrPayloadDecoder

@Composable
fun PaymentOverviewScreen(
    workspace: Phase1Workspace,
    paymentState: PaymentWorkspaceState,
    metrics: PaymentDashboardMetrics,
    onNavigate: (AdminDestination) -> Unit,
    onSelectSubmissionAndOpen: (String) -> Unit,
    onMarkNotificationRead: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val unreadNotifications = remember(paymentState.notifications) {
        paymentState.notifications.filter { !it.read }
    }
    val activeQr = paymentState.activeQr

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("payment_overview_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary),
                shape = MaterialTheme.shapes.large,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Payment Intelligence & Fraud Control",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Text(
                                text = "Static UPI QR • AI Screening + Mandatory Merchant Credit Confirmation",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.88f)
                            )
                        }
                        Surface(
                            color = if (paymentState.settings.paymentSubmissionEnabled && activeQr?.qrStatusEnum == QrVersionStatus.ACTIVE) {
                                Color(0xFF2E7D32)
                            } else {
                                StatusWarning
                            },
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text(
                                text = if (paymentState.settings.paymentSubmissionEnabled && activeQr?.qrStatusEnum == QrVersionStatus.ACTIVE) {
                                    "QR ACTIVE"
                                } else {
                                    "PAUSED"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.2f))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Verified Volume: ${if (metrics.totalVerifiedPaise > 0L) CurrencyMath.formatPaiseToInr(metrics.totalVerifiedPaise) else "₹0"}",
                                style = MaterialTheme.typography.titleMedium,
                                color = Color(0xFFFFE082),
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Beneficiary: ${activeQr?.merchantName ?: paymentState.settings.merchantDisplayName} (${activeQr?.merchantVpa ?: paymentState.settings.merchantVpa})",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.9f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        TextButton(
                            onClick = { onNavigate(AdminDestination.MERCHANT_QR) },
                            colors = ButtonDefaults.textButtonColors(contentColor = Color(0xFFFFE082)),
                            modifier = Modifier.testTag("overview_manage_qr_btn")
                        ) {
                            Text("Manage QR")
                        }
                    }
                }
            }
        }

        // 11 Live KPI Cards
        item {
            Text("Live Payment Telemetry (Zero Mock Figures)", style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(6.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PaymentKpiCard("Today's Submissions", metrics.todaysSubmissions.toString(), StatusInfo, Modifier.weight(1f)) {
                        onNavigate(AdminDestination.INCOMING_SUBMISSIONS)
                    }
                    PaymentKpiCard("Pending Verification", metrics.pendingVerification.toString(), StatusWarning, Modifier.weight(1f)) {
                        onNavigate(AdminDestination.INCOMING_SUBMISSIONS)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PaymentKpiCard("Evidence Processing", metrics.evidenceProcessing.toString(), StatusInfo, Modifier.weight(1f)) {
                        onNavigate(AdminDestination.AI_VERIFICATION)
                    }
                    PaymentKpiCard("Verified Payments", metrics.verifiedPayments.toString(), StatusSuccess, Modifier.weight(1f)) {
                        onNavigate(AdminDestination.VERIFIED_PAYMENTS)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PaymentKpiCard("Rejected Payments", metrics.rejectedPayments.toString(), StatusDanger, Modifier.weight(1f)) {
                        onNavigate(AdminDestination.REJECTED_PAYMENTS)
                    }
                    PaymentKpiCard("Potential Duplicate Refs", metrics.potentialDuplicateRefs.toString(), StatusDanger, Modifier.weight(1f)) {
                        onNavigate(AdminDestination.DUPLICATE_DETECTION)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PaymentKpiCard("Amount Mismatches", metrics.amountMismatchAlerts.toString(), StatusWarning, Modifier.weight(1f)) {
                        onNavigate(AdminDestination.SUSPICIOUS_PAYMENTS)
                    }
                    PaymentKpiCard("Merchant Mismatches", metrics.merchantMismatchAlerts.toString(), StatusDanger, Modifier.weight(1f)) {
                        onNavigate(AdminDestination.SUSPICIOUS_PAYMENTS)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PaymentKpiCard("High-Risk Alerts", metrics.highRiskSubmissions.toString(), StatusDanger, Modifier.weight(1f)) {
                        onNavigate(AdminDestination.SUSPICIOUS_PAYMENTS)
                    }
                    PaymentKpiCard("Older / Delayed Evidence", metrics.olderEvidenceCount.toString(), StatusWarning, Modifier.weight(1f)) {
                        onNavigate(AdminDestination.INCOMING_SUBMISSIONS)
                    }
                }
                PaymentKpiCard("Missing Transaction References", metrics.missingReferencesCount.toString(), StatusWarning, Modifier.fillMaxWidth()) {
                    onNavigate(AdminDestination.INCOMING_SUBMISSIONS)
                }
            }
        }

        // Real-time Notifications Feed
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Payment Risk & Verification Alerts (${unreadNotifications.size} unread)", style = MaterialTheme.typography.titleMedium)
            }
        }

        if (paymentState.notifications.isEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Verified, contentDescription = null, tint = StatusSuccess)
                        Text(
                            text = "No unread payment risk notifications. Incoming customer submissions and fraud flags appear here in real time.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(paymentState.notifications.take(8), key = { it.id }) { notif ->
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = if (notif.read) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.4f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            onMarkNotificationRead(notif.id)
                            if (notif.submissionId.isNotBlank()) onSelectSubmissionAndOpen(notif.submissionId)
                        }
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.NotificationsActive,
                            contentDescription = "Alert",
                            tint = if (notif.severity in listOf("HIGH", "CRITICAL")) StatusDanger else StatusWarning
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(notif.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            if (notif.message.isNotBlank()) {
                                Text(notif.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Text(notif.severity, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Quick Module Tiles
        item {
            Text("Payment Operations & Controls", style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(6.dp))
            val quickLinks = listOf(
                Triple(AdminDestination.MERCHANT_QR, "Official Merchant UPI QR", Icons.Default.QrCode2),
                Triple(AdminDestination.INCOMING_SUBMISSIONS, "Incoming Queue", Icons.Default.Payments),
                Triple(AdminDestination.AI_VERIFICATION, "AI & OCR Screening", Icons.Default.QrCodeScanner),
                Triple(AdminDestination.TRANSACTION_RECONCILIATION, "CSV Reconciliation", Icons.Default.AccountBalance),
                Triple(AdminDestination.DUPLICATE_DETECTION, "Duplicate Detection", Icons.Default.ContentCopy),
                Triple(AdminDestination.SUSPICIOUS_PAYMENTS, "Suspicious & High-Risk", Icons.Default.GppMaybe),
                Triple(AdminDestination.VERIFIED_PAYMENTS, "Verified Payments", Icons.Default.CheckCircle),
                Triple(AdminDestination.REJECTED_PAYMENTS, "Rejected Payments", Icons.Default.WarningAmber),
                Triple(AdminDestination.PAYMENT_HISTORY, "Full Payment History", Icons.Default.History),
                Triple(AdminDestination.VERIFICATION_SETTINGS, "Verification Policy", Icons.Default.Settings),
                Triple(AdminDestination.PAYMENT_AUDIT_HISTORY, "Immutable Audit Trail", Icons.Default.Policy)
            )
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                quickLinks.chunked(2).forEach { pair ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        pair.forEach { (dest, subtitle, icon) ->
                            Card(
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { onNavigate(dest) }
                                    .testTag("payment_tile_${dest.route}"),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(dest.label, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }
                        }
                        if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun PaymentKpiCard(
    title: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Card(
        modifier = modifier
            .clickable(onClick = onClick)
            .testTag("kpi_${title.lowercase().replace(" ", "_")}"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(value, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = accent)
        }
    }
}

@Composable
fun MerchantQrControlScreen(
    workspace: Phase1Workspace,
    paymentState: PaymentWorkspaceState,
    isMutating: Boolean,
    isOnline: Boolean,
    onEnsureOfficialQr: () -> Unit,
    onUploadReplacementQr: (filename: String, rawBytes: ByteArray, decoded: DecodedQrResult, activateImmediately: Boolean, onSuccess: () -> Unit) -> Unit,
    onToggleQrActivation: (MerchantQrVersion, Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val canManageQr = workspace.effectivePermissions.contains(PermissionKey.PAYMENTS_QR_MANAGE)
    val canReadQr = workspace.effectivePermissions.contains(PermissionKey.PAYMENTS_QR_READ)

    var showFullscreenQr by remember { mutableStateOf(false) }
    var lastValidationMessage by remember { mutableStateOf<Pair<Boolean, String>?>(null) }
    var pendingReplacement by remember { mutableStateOf<Triple<String, ByteArray, DecodedQrResult>?>(null) }
    var activateNewImmediately by remember { mutableStateOf(true) }
    var uploadError by remember { mutableStateOf<String?>(null) }

    val qrPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        uploadError = null
        try {
            val filename = context.contentResolver.query(uri, null, null, null, null)?.use { c ->
                val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0 && c.moveToFirst()) c.getString(idx) else null
            } ?: "merchant_qr_replacement.jpg"

            val rawBytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: throw IllegalStateException("Could not read selected image.")
            if (rawBytes.size > 345_000) {
                uploadError = "Selected QR image is ${rawBytes.size / 1024} KB; please choose an uncropped QR image under 340 KB."
                return@rememberLauncherForActivityResult
            }
            val bmp = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size)
                ?: throw IllegalArgumentException("Unsupported image format.")
            val decoded = QrPayloadDecoder.decodeFromBitmap(bmp)
            if (!decoded.success || !decoded.isValidUpiFormat) {
                uploadError = decoded.validationNotes.joinToString(" ").ifBlank { "No valid UPI QR code found in selected image." }
                return@rememberLauncherForActivityResult
            }
            pendingReplacement = Triple(filename, rawBytes, decoded)
        } catch (e: Exception) {
            uploadError = e.localizedMessage ?: "Failed to decode QR image."
        }
    }

    if (!canReadQr) {
        RestrictedPaymentScreen(title = "Merchant QR Access Restricted", message = "Your role does not include payments.qr.read permission.")
        return
    }

    val activeQr = paymentState.activeQr ?: paymentState.qrVersions.firstOrNull()
    val qrEvents = remember(paymentState.verificationEvents) {
        paymentState.verificationEvents.filter { it.paymentIntentId == "SYSTEM_QR" }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("merchant_qr_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = MaterialTheme.shapes.large,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Official Merchant Static UPI QR", style = MaterialTheme.typography.titleLarge)
                            Text(
                                text = "Client's own static QR preserved verbatim — zero replacement generation.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (activeQr != null) {
                            Surface(
                                color = if (activeQr.qrStatusEnum == QrVersionStatus.ACTIVE) StatusSuccess.copy(alpha = 0.14f) else StatusWarning.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = activeQr.qrStatusEnum.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (activeQr.qrStatusEnum == QrVersionStatus.ACTIVE) StatusSuccess else StatusWarning,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }

                    if (activeQr == null) {
                        Text(
                            text = "No QR version persisted in Firestore yet. Initialize the attached official Divyansh Kashyap (divyanshkashyap852-1@oksbi) QR image.",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Button(
                            onClick = onEnsureOfficialQr,
                            enabled = canManageQr && !isMutating && isOnline,
                            modifier = Modifier.testTag("initialize_official_qr_button")
                        ) {
                            Icon(Icons.Default.QrCode2, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Initialize & Activate Official UPI QR")
                        }
                    } else {
                        val bmp = remember(activeQr.qrImageDataUri) {
                            ImageEncodingUtils.decodeDataUriToBitmap(activeQr.qrImageDataUri)
                                ?: OfficialMerchantQrSeed.loadBundledOfficialQrBytes(context)?.let {
                                    BitmapFactory.decodeByteArray(it, 0, it.size)
                                }
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color(0xFFF6F8FA))
                                .clickable { showFullscreenQr = true }
                                .padding(14.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            if (bmp != null) {
                                Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = "Official UPI QR for ${activeQr.merchantName}",
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .size(260.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .testTag("active_qr_image")
                                )
                            } else {
                                Text("QR preview unavailable", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            QrMetaRow("Version & Format", "v${activeQr.versionNumber} • ${activeQr.qrFormat} • ${activeQr.ownerApprovalStatus}")
                            QrMetaRow("Merchant Name", activeQr.merchantName)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("UPI ID (VPA)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(activeQr.merchantVpa, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                }
                                IconButton(
                                    onClick = { clipboard.setText(AnnotatedString(activeQr.merchantVpa)) }
                                ) {
                                    Icon(Icons.Default.ContentCopy, contentDescription = "Copy UPI ID")
                                }
                            }
                            QrMetaRow("Decoded URI", activeQr.decodedPayload, monospace = true)
                            QrMetaRow("Original Asset", activeQr.originalAssetFilename)
                            QrMetaRow("SHA-256 Digest", activeQr.fileSha256, monospace = true)
                            QrMetaRow("Activated At", IstTimeFormatter.formatIst(activeQr.activatedAt?.toDate()?.time))
                        }

                        lastValidationMessage?.let { (ok, msg) ->
                            Surface(
                                color = if (ok) StatusSuccess.copy(alpha = 0.12f) else StatusDanger.copy(alpha = 0.12f),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = if (ok) Icons.Default.Verified else Icons.Default.WarningAmber,
                                        contentDescription = null,
                                        tint = if (ok) StatusSuccess else StatusDanger
                                    )
                                    Text(msg, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }

                        uploadError?.let { err ->
                            Surface(color = MaterialTheme.colorScheme.errorContainer, shape = RoundedCornerShape(10.dp)) {
                                Text(err, color = MaterialTheme.colorScheme.onErrorContainer, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(12.dp))
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                onClick = { showFullscreenQr = true },
                                modifier = Modifier.weight(1f).testTag("qr_preview_btn")
                            ) {
                                Icon(Icons.Default.ZoomIn, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Preview")
                            }
                            OutlinedButton(
                                onClick = {
                                    val bmpLocal = ImageEncodingUtils.decodeDataUriToBitmap(activeQr.qrImageDataUri)
                                    lastValidationMessage = if (bmpLocal != null) {
                                        val decoded = QrPayloadDecoder.decodeFromBitmap(bmpLocal)
                                        QrPayloadDecoder.buildVerificationSummaryAgainstMerchant(
                                            decoded = decoded,
                                            expectedVpa = paymentState.settings.merchantVpa,
                                            expectedMerchantName = paymentState.settings.merchantDisplayName
                                        )
                                    } else {
                                        QrPayloadDecoder.buildVerificationSummaryAgainstMerchant(
                                            decoded = QrPayloadDecoder.parseUpiUri(activeQr.decodedPayload),
                                            expectedVpa = paymentState.settings.merchantVpa,
                                            expectedMerchantName = paymentState.settings.merchantDisplayName
                                        )
                                    }
                                },
                                modifier = Modifier.weight(1f).testTag("qr_validate_btn")
                            ) {
                                Icon(Icons.Default.Shield, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Validate QR")
                            }
                        }

                        if (canManageQr) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                val isCurrentlyActive = activeQr.qrStatusEnum == QrVersionStatus.ACTIVE
                                Button(
                                    onClick = { onToggleQrActivation(activeQr, !isCurrentlyActive) },
                                    enabled = !isMutating && isOnline,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (isCurrentlyActive) StatusWarning else StatusSuccess
                                    ),
                                    modifier = Modifier.weight(1f).testTag("qr_toggle_active_btn")
                                ) {
                                    Text(if (isCurrentlyActive) "Deactivate QR" else "Activate QR")
                                }
                                OutlinedButton(
                                    onClick = {
                                        qrPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                    },
                                    enabled = !isMutating && isOnline,
                                    modifier = Modifier.weight(1f).testTag("qr_replace_btn")
                                ) {
                                    Icon(Icons.Default.Upload, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Replace QR")
                                }
                            }
                        }
                    }
                }
            }
        }

        // Version History
        item {
            Text("QR Version History (${paymentState.qrVersions.size})", style = MaterialTheme.typography.titleMedium)
        }
        items(paymentState.qrVersions, key = { it.id }) { ver ->
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("v${ver.versionNumber} • ${ver.merchantName} (${ver.merchantVpa})", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.titleSmall)
                        Text("${ver.qrStatusEnum.label} • SHA-256: ${ver.fileSha256.take(14)}...", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (canManageQr && ver.qrStatusEnum != QrVersionStatus.ACTIVE) {
                        TextButton(
                            onClick = { onToggleQrActivation(ver, true) },
                            enabled = !isMutating && isOnline
                        ) { Text("Activate") }
                    }
                }
            }
        }

        // QR Audit History
        if (qrEvents.isNotEmpty()) {
            item {
                Text("QR Governance & Audit Trail", style = MaterialTheme.typography.titleMedium)
            }
            items(qrEvents.take(12), key = { it.id }) { ev ->
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("${ev.action} (${ev.previousStatus} → ${ev.newStatus})", style = MaterialTheme.typography.labelLarge)
                        Text("${ev.actorName} • ${IstTimeFormatter.formatIst(ev.eventTimestamp?.toDate()?.time)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (ev.reason.isNotBlank()) Text(ev.reason, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }

    if (showFullscreenQr && activeQr != null) {
        val bmp = remember(activeQr.qrImageDataUri) {
            ImageEncodingUtils.decodeDataUriToBitmap(activeQr.qrImageDataUri)
        }
        Dialog(onDismissRequest = { showFullscreenQr = false }) {
            Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surface) {
                Column(modifier = Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("${activeQr.merchantName} • v${activeQr.versionNumber}", style = MaterialTheme.typography.titleMedium)
                        IconButton(onClick = { showFullscreenQr = false }) {
                            Icon(Icons.Default.Close, contentDescription = "Close preview")
                        }
                    }
                    if (bmp != null) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "Fullscreen official UPI QR",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxWidth().height(360.dp)
                        )
                    }
                    Text(activeQr.merchantVpa, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    Text("SHA-256: ${activeQr.fileSha256}", style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace)
                }
            }
        }
    }

    pendingReplacement?.let { (filename, bytes, decoded) ->
        val (matchesMerchant, mismatchNote) = QrPayloadDecoder.buildVerificationSummaryAgainstMerchant(
            decoded = decoded,
            expectedVpa = paymentState.settings.merchantVpa,
            expectedMerchantName = paymentState.settings.merchantDisplayName
        )
        AlertDialog(
            onDismissRequest = { pendingReplacement = null },
            title = { Text("Confirm QR Replacement") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("File: $filename (${bytes.size / 1024} KB)")
                    Text("Decoded VPA: ${decoded.payeeVpa}")
                    Text("Decoded Payee Name: ${decoded.payeeName.ifBlank { "Not encoded" }}")
                    if (!matchesMerchant) {
                        Surface(color = StatusWarning.copy(alpha = 0.14f), shape = RoundedCornerShape(8.dp)) {
                            Text("Warning: $mismatchNote", style = MaterialTheme.typography.bodySmall, color = StatusWarning, modifier = Modifier.padding(8.dp))
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = activateNewImmediately, onCheckedChange = { activateNewImmediately = it })
                        Text("Activate immediately for customer checkout", style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUploadReplacementQr(filename, bytes, decoded, activateNewImmediately) {
                            pendingReplacement = null
                        }
                    },
                    enabled = !isMutating && isOnline
                ) { Text("Save Replacement QR") }
            },
            dismissButton = {
                TextButton(onClick = { pendingReplacement = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun QrMetaRow(label: String, value: String, monospace: Boolean = false) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            text = value.ifBlank { "—" },
            style = MaterialTheme.typography.bodySmall,
            fontFamily = if (monospace) FontFamily.Monospace else FontFamily.Default,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun RestrictedPaymentScreen(
    title: String,
    message: String,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp)
            .testTag("payment_restricted_screen"),
        contentAlignment = Alignment.Center
    ) {
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(Icons.Default.Shield, contentDescription = "Restricted", tint = StatusWarning, modifier = Modifier.size(44.dp))
                Text(title, style = MaterialTheme.typography.titleLarge)
                Text(message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
