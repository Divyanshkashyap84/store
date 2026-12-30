package com.example.ui.screens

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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.model.AuditLog
import com.example.data.model.PermissionKey
import com.example.data.model.Phase1Workspace
import com.example.ui.navigation.AdminDestination
import com.example.ui.theme.StatusSuccess
import com.example.util.SecurityUtils
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

@Composable
fun ActivityLogsScreen(
    workspace: Phase1Workspace,
    modifier: Modifier = Modifier
) {
    val canView = workspace.effectivePermissions.contains(PermissionKey.VIEW_AUDIT_LOGS)
    if (!canView) {
        Box(
            modifier = modifier.fillMaxSize().padding(24.dp).testTag("logs_restricted_view"),
            contentAlignment = Alignment.Center
        ) {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(
                    modifier = Modifier.padding(22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Default.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(40.dp))
                    Text("Audit Log Access Restricted", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "Your role (${workspace.currentRole.displayName}) cannot inspect administrative or security audit records.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
        return
    }

    var searchQuery by remember { mutableStateOf("") }
    var selectedEntityFilter by remember { mutableStateOf<String?>(null) }

    val entityTypes = remember(workspace.auditLogs) {
        workspace.auditLogs.map { it.entityType }.distinct().sorted()
    }
    val filteredLogs = remember(workspace.auditLogs, searchQuery, selectedEntityFilter) {
        val q = searchQuery.trim().lowercase()
        workspace.auditLogs.filter { log ->
            val matchesEntity = selectedEntityFilter == null || log.entityType == selectedEntityFilter
            val matchesQuery = q.isEmpty() ||
                log.action.lowercase().contains(q) ||
                log.actorName.lowercase().contains(q) ||
                log.entityType.lowercase().contains(q) ||
                log.newValues.values.any { it.lowercase().contains(q) }
            matchesEntity && matchesQuery
        }
    }

    val istFormat = remember {
        SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.ENGLISH).apply {
            timeZone = TimeZone.getTimeZone("Asia/Kolkata")
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp)
            .testTag("activity_logs_screen"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("Immutable Activity & Security Logs", style = MaterialTheme.typography.titleLarge)
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Filter by action, actor, or value...") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        if (entityTypes.isNotEmpty()) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = selectedEntityFilter == null,
                        onClick = { selectedEntityFilter = null },
                        label = { Text("All (${workspace.auditLogs.size})") }
                    )
                }
                items(entityTypes) { type ->
                    FilterChip(
                        selected = selectedEntityFilter == type,
                        onClick = { selectedEntityFilter = if (selectedEntityFilter == type) null else type },
                        label = { Text(type) }
                    )
                }
            }
        }

        if (filteredLogs.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.History, contentDescription = null, modifier = Modifier.size(40.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("No activity logs match this filter.", style = MaterialTheme.typography.bodyMedium)
                }
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                items(filteredLogs, key = { it.id }) { log ->
                    AuditLogCard(log = log, timestampFormatter = istFormat)
                }
            }
        }
    }
}

@Composable
private fun AuditLogCard(
    log: AuditLog,
    timestampFormatter: SimpleDateFormat
) {
    val timeText = log.createdAt?.toDate()?.let { timestampFormatter.format(it) } ?: "Pending sync..."
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = MaterialTheme.shapes.medium
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = log.action.replace("_", " "),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = log.actorRoleEnum.displayName,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
            Text(
                text = "By ${log.actorName} • ${log.entityType} (${log.entityId.take(16)})",
                style = MaterialTheme.typography.bodySmall
            )
            if (log.previousValues.isNotEmpty()) {
                Text(
                    text = "Before: ${log.previousValues.entries.joinToString { "${it.key}: ${it.value}" }}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (log.newValues.isNotEmpty()) {
                Text(
                    text = "After: ${log.newValues.entries.joinToString { "${it.key}: ${it.value}" }}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Text(
                text = "$timeText (IST)",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun SecurityCenterScreen(
    workspace: Phase1Workspace,
    isMutating: Boolean,
    onLockOperator: () -> Unit,
    onChangeOwnPassword: (String, () -> Unit) -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showChangePassword by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
            .testTag("security_center_screen"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(modifier = Modifier.widthIn(max = 640.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text("Security & Access Matrix", style = MaterialTheme.typography.titleLarge)

            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Shield, contentDescription = null, tint = StatusSuccess)
                        Text("Active Administrator Session", style = MaterialTheme.typography.titleMedium)
                    }
                    Text("Name: ${workspace.currentProfile.fullName}", style = MaterialTheme.typography.bodyMedium)
                    Text("Email: ${workspace.currentProfile.email}", style = MaterialTheme.typography.bodySmall)
                    Text("Role: ${workspace.currentRole.displayName} (${workspace.currentMembership.membershipStatus})", style = MaterialTheme.typography.bodySmall)
                    Text("Business Tenant: ${workspace.business.id}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(onClick = onLockOperator, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Lock Terminal")
                        }
                        OutlinedButton(onClick = { showChangePassword = true }, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Default.Key, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("My Password")
                        }
                    }
                    Button(onClick = onSignOut, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Sign Out")
                    }
                }
            }

            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Server-Enforced Permissions (${workspace.currentRole.displayName})", style = MaterialTheme.typography.titleMedium)
                    PermissionKey.entries.forEach { perm ->
                        val granted = workspace.effectivePermissions.contains(perm)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = if (granted) Icons.Default.CheckCircle else Icons.Default.Lock,
                                contentDescription = null,
                                tint = if (granted) StatusSuccess else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(perm.label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                Text(perm.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showChangePassword) {
        var newPass by remember { mutableStateOf("") }
        var confirmPass by remember { mutableStateOf("") }
        var err by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { showChangePassword = false },
            title = { Text("Update Operator Password") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = newPass,
                        onValueChange = { newPass = it; err = null },
                        label = { Text("New Password *") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = confirmPass,
                        onValueChange = { confirmPass = it; err = null },
                        label = { Text("Confirm Password *") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true
                    )
                    if (!err.isNullOrBlank()) {
                        Text(err.orEmpty(), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = !isMutating,
                    onClick = {
                        val msg = SecurityUtils.validatePasswordStrength(newPass)
                            ?: if (newPass != confirmPass) "Passwords do not match." else null
                        if (msg != null) err = msg
                        else onChangeOwnPassword(newPass) { showChangePassword = false }
                    }
                ) { Text("Update") }
            },
            dismissButton = {
                TextButton(onClick = { showChangePassword = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
fun ComingSoonModuleScreen(
    destination: AdminDestination,
    onBackToDashboard: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp)
            .testTag("coming_soon_${destination.route}"),
        contentAlignment = Alignment.Center
    ) {
        Card(
            modifier = Modifier.widthIn(max = 520.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = MaterialTheme.shapes.large
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(
                        imageVector = destination.icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(14.dp).size(32.dp)
                    )
                }
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Default.Schedule, contentDescription = null, modifier = Modifier.size(14.dp))
                        Text("Coming Soon • ${destination.plannedPhaseLabel}", style = MaterialTheme.typography.labelMedium)
                    }
                }
                Text(destination.label, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
                Text(
                    text = destination.plannedSummary,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "Phase 1 stores no placeholder products, orders, or payments. Your business profile, staff RBAC, and audit database are ready for this module.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                OutlinedButton(onClick = onBackToDashboard) {
                    Text("Return to Overview")
                }
            }
        }
    }
}
