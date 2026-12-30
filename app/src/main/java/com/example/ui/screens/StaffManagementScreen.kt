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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.model.AccountStatus
import com.example.data.model.BusinessRole
import com.example.data.model.InviteStatus
import com.example.data.model.MembershipStatus
import com.example.data.model.PermissionKey
import com.example.data.model.Phase1Workspace
import com.example.data.model.Profile
import com.example.data.model.StaffInvite
import com.example.data.model.StaffMemberSummary
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning
import com.example.util.SecurityUtils
import com.example.util.ValidationUtils

@Composable
fun StaffManagementScreen(
    workspace: Phase1Workspace,
    isMutating: Boolean,
    onInviteStaff: (
        fullName: String,
        email: String,
        mobile: String,
        role: BusinessRole,
        overrides: Map<String, Boolean>,
        operatorUsername: String,
        operatorPassword: String,
        provisionOnDevice: Boolean,
        onSuccess: () -> Unit
    ) -> Unit,
    onUpdateRole: (StaffMemberSummary, BusinessRole, Map<String, Boolean>) -> Unit,
    onToggleDisabled: (StaffMemberSummary, Boolean) -> Unit,
    onRevokeAccess: (StaffMemberSummary) -> Unit,
    onRevokeInvite: (StaffInvite) -> Unit,
    onResetPassword: (Profile, String, () -> Unit) -> Unit,
    modifier: Modifier = Modifier
) {
    val canManageStaff = workspace.effectivePermissions.contains(PermissionKey.MANAGE_STAFF)

    if (!canManageStaff) {
        Box(
            modifier = modifier.fillMaxSize().padding(24.dp).testTag("staff_restricted_view"),
            contentAlignment = Alignment.Center
        ) {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(
                    modifier = Modifier.padding(22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Default.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(40.dp))
                    Text("Owner Permission Required", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "Your current role (${workspace.currentRole.displayName}) cannot invite, modify, or revoke staff accounts.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        return
    }

    var showInviteDialog by remember { mutableStateOf(false) }
    var editingRoleTarget by remember { mutableStateOf<StaffMemberSummary?>(null) }
    var revokeTarget by remember { mutableStateOf<StaffMemberSummary?>(null) }
    var resetPasswordTarget by remember { mutableStateOf<Profile?>(null) }

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().testTag("staff_management_list"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 88.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text("Authorized Staff & Roles", style = MaterialTheme.typography.titleLarge)
                Text(
                    text = "Only the business owner can provision, assign roles, suspend, or revoke accounts. Changes are enforced server-side.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            items(workspace.staffMembers, key = { it.membership.userId }) { summary ->
                val isPrimaryOwner = summary.membership.userId == workspace.business.ownerUserId
                val isDisabled = summary.profile.accountStatusEnum == AccountStatus.DISABLED ||
                    summary.membership.membershipStatusEnum != MembershipStatus.ACTIVE

                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = MaterialTheme.shapes.medium
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(summary.profile.fullName.ifBlank { "Staff Member" }, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = "${summary.profile.email} • @${summary.profile.operatorUsername}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Surface(
                                color = if (isDisabled) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.primaryContainer,
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = if (isDisabled) summary.membership.membershipStatusEnum.label else summary.membership.roleEnum.displayName,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (isDisabled) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }

                        if (summary.membership.permissionOverrides.isNotEmpty()) {
                            Text(
                                text = "Custom overrides: ${summary.membership.permissionOverrides.entries.joinToString { "${it.key}=${it.value}" }}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                onClick = { resetPasswordTarget = summary.profile },
                                enabled = !isMutating
                            ) {
                                Icon(Icons.Default.Key, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Reset Password")
                            }

                            if (!isPrimaryOwner) {
                                OutlinedButton(
                                    onClick = { editingRoleTarget = summary },
                                    enabled = !isMutating
                                ) {
                                    Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Role")
                                }
                            }
                        }

                        if (!isPrimaryOwner && summary.membership.membershipStatusEnum != MembershipStatus.REVOKED) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                OutlinedButton(
                                    onClick = { onToggleDisabled(summary, !isDisabled) },
                                    enabled = !isMutating,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        if (isDisabled) Icons.Default.CheckCircle else Icons.Default.Block,
                                        contentDescription = null,
                                        tint = if (isDisabled) StatusSuccess else StatusWarning,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(if (isDisabled) "Reactivate" else "Disable")
                                }
                                OutlinedButton(
                                    onClick = { revokeTarget = summary },
                                    enabled = !isMutating,
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = StatusDanger),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Default.DeleteForever, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Revoke")
                                }
                            }
                        }
                    }
                }
            }

            if (workspace.staffInvites.isNotEmpty()) {
                item {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text("Staff Invitations", style = MaterialTheme.typography.titleMedium)
                }
                items(workspace.staffInvites, key = { it.id }) { invite ->
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(invite.fullName, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = "${invite.email} • ${invite.roleEnum.displayName} • ${invite.inviteStatusEnum.label}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (invite.inviteStatusEnum == InviteStatus.PENDING) {
                                IconButton(
                                    onClick = { onRevokeInvite(invite) },
                                    enabled = !isMutating
                                ) {
                                    Icon(Icons.Default.Block, contentDescription = "Revoke invite", tint = StatusDanger)
                                }
                            }
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = { showInviteDialog = true },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .testTag("invite_staff_fab")
        ) {
            Icon(Icons.Default.PersonAdd, contentDescription = "Invite or provision staff")
        }
    }

    if (showInviteDialog) {
        InviteStaffDialog(
            isMutating = isMutating,
            onDismiss = { showInviteDialog = false },
            onSubmit = { name, email, mobile, role, overrides, opUser, opPass, localToo ->
                onInviteStaff(name, email, mobile, role, overrides, opUser, opPass, localToo) {
                    showInviteDialog = false
                }
            }
        )
    }

    editingRoleTarget?.let { target ->
        EditStaffRoleDialog(
            target = target,
            isMutating = isMutating,
            onDismiss = { editingRoleTarget = null },
            onSave = { newRole, newOverrides ->
                onUpdateRole(target, newRole, newOverrides)
                editingRoleTarget = null
            }
        )
    }

    revokeTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { revokeTarget = null },
            title = { Text("Revoke Business Access?") },
            text = {
                Text("${target.profile.fullName} will immediately lose all access to ${workspace.settings.businessName}. This action is recorded in the audit log.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onRevokeAccess(target)
                        revokeTarget = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Revoke Access")
                }
            },
            dismissButton = {
                TextButton(onClick = { revokeTarget = null }) { Text("Cancel") }
            }
        )
    }

    resetPasswordTarget?.let { targetProfile ->
        ResetPasswordDialog(
            targetProfile = targetProfile,
            isMutating = isMutating,
            onDismiss = { resetPasswordTarget = null },
            onSave = { newPass ->
                onResetPassword(targetProfile, newPass) {
                    resetPasswordTarget = null
                }
            }
        )
    }
}

@Composable
private fun InviteStaffDialog(
    isMutating: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (
        name: String,
        email: String,
        mobile: String,
        role: BusinessRole,
        overrides: Map<String, Boolean>,
        opUser: String,
        opPass: String,
        localToo: Boolean
    ) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var mobile by remember { mutableStateOf("") }
    var selectedRole by remember { mutableStateOf(BusinessRole.MANAGER) }
    var opUser by remember { mutableStateOf("") }
    var opPass by remember { mutableStateOf("") }
    var localCounterMode by remember { mutableStateOf(true) }
    val overrides = remember { mutableStateMapOf<String, Boolean>() }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Invite / Provision Staff") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(value = name, onValueChange = { name = it; errorMsg = null }, label = { Text("Full Name *") }, singleLine = true)
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it; errorMsg = null },
                    label = { Text("Staff Email *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    singleLine = true
                )
                OutlinedTextField(
                    value = mobile,
                    onValueChange = { mobile = it; errorMsg = null },
                    label = { Text("Mobile Number *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true
                )
                OutlinedTextField(
                    value = opUser,
                    onValueChange = { opUser = it; errorMsg = null },
                    label = { Text("Operator Username *") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = opPass,
                    onValueChange = { opPass = it; errorMsg = null },
                    label = { Text("Operator Password *") },
                    supportingText = { Text("8+ chars, letters & numbers") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true
                )

                Text("Assign Role", style = MaterialTheme.typography.labelLarge)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    BusinessRole.entries.forEach { role ->
                        FilterChip(
                            selected = selectedRole == role,
                            onClick = { selectedRole = role },
                            label = { Text("${role.displayName} — ${role.wireValue}") }
                        )
                    }
                }

                if (selectedRole != BusinessRole.OWNER) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Provision directly on this phone", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                            Text("Create active counter account now instead of waiting for email claim", style = MaterialTheme.typography.labelSmall)
                        }
                        Switch(checked = localCounterMode, onCheckedChange = { localCounterMode = it })
                    }
                }

                if (selectedRole != BusinessRole.READ_ONLY && selectedRole != BusinessRole.OWNER) {
                    Text("Fine-Grained Permission Overrides", style = MaterialTheme.typography.labelLarge)
                    listOf(
                        PermissionKey.EDIT_BUSINESS_SETTINGS,
                        PermissionKey.VIEW_AUDIT_LOGS,
                        PermissionKey.CATALOG_PRODUCTS_PUBLISH,
                        PermissionKey.CATALOG_PRICES_UPDATE,
                        PermissionKey.CATALOG_PRODUCTS_ARCHIVE,
                        PermissionKey.CATALOG_INVENTORY_ADJUST,
                        PermissionKey.CATALOG_IMPORT,
                        PermissionKey.PAYMENTS_QR_MANAGE,
                        PermissionKey.PAYMENTS_VERIFY,
                        PermissionKey.PAYMENTS_REJECT,
                        PermissionKey.PAYMENTS_RECONCILIATION_IMPORT,
                        PermissionKey.PAYMENTS_SETTINGS_MANAGE,
                        PermissionKey.ORDERS_READ,
                        PermissionKey.ORDERS_CREATE,
                        PermissionKey.ORDERS_ACCEPT,
                        PermissionKey.ORDERS_UPDATE,
                        PermissionKey.ORDERS_PREPARE,
                        PermissionKey.ORDERS_ADJUST,
                        PermissionKey.ORDERS_SUBSTITUTE,
                        PermissionKey.ORDERS_CANCEL,
                        PermissionKey.ORDERS_COMPLETE,
                        PermissionKey.ORDERS_REFUNDS_MANAGE,
                        PermissionKey.ORDERS_FULFILMENT_MANAGE,
                        PermissionKey.ORDERS_REPORTS_READ
                    ).forEach { perm ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(
                                checked = overrides[perm.wireKey] == true,
                                onCheckedChange = { checked ->
                                    if (checked) overrides[perm.wireKey] = true else overrides.remove(perm.wireKey)
                                }
                            )
                            Text(perm.label, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }

                if (!errorMsg.isNullOrBlank()) {
                    Text(errorMsg.orEmpty(), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !isMutating,
                onClick = {
                    val err = when {
                        name.isBlank() -> "Full name is required."
                        ValidationUtils.validateEmail(email) != null -> ValidationUtils.validateEmail(email)
                        ValidationUtils.validatePhone(mobile, "Mobile") != null -> ValidationUtils.validatePhone(mobile, "Mobile")
                        ValidationUtils.validateOperatorUsername(opUser) != null -> ValidationUtils.validateOperatorUsername(opUser)
                        SecurityUtils.validatePasswordStrength(opPass) != null -> SecurityUtils.validatePasswordStrength(opPass)
                        else -> null
                    }
                    if (err != null) {
                        errorMsg = err
                    } else {
                        onSubmit(
                            name,
                            email,
                            mobile,
                            selectedRole,
                            overrides.toMap(),
                            opUser,
                            opPass,
                            localCounterMode && selectedRole != BusinessRole.OWNER
                        )
                    }
                }
            ) {
                Text(if (localCounterMode && selectedRole != BusinessRole.OWNER) "Create Staff Account" else "Send Staff Invite")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun EditStaffRoleDialog(
    target: StaffMemberSummary,
    isMutating: Boolean,
    onDismiss: () -> Unit,
    onSave: (BusinessRole, Map<String, Boolean>) -> Unit
) {
    var selectedRole by remember { mutableStateOf(target.membership.roleEnum) }
    val overrides = remember {
        mutableStateMapOf<String, Boolean>().apply { putAll(target.membership.permissionOverrides) }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Modify Role: ${target.profile.fullName}") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                BusinessRole.entries.forEach { role ->
                    FilterChip(
                        selected = selectedRole == role,
                        onClick = { selectedRole = role },
                        label = { Text(role.displayName) }
                    )
                }
                if (selectedRole != BusinessRole.READ_ONLY && selectedRole != BusinessRole.OWNER) {
                    Text("Fine-Grained Overrides", style = MaterialTheme.typography.labelLarge)
                    listOf(
                        PermissionKey.EDIT_BUSINESS_SETTINGS,
                        PermissionKey.VIEW_AUDIT_LOGS,
                        PermissionKey.CATALOG_PRODUCTS_PUBLISH,
                        PermissionKey.CATALOG_PRICES_UPDATE,
                        PermissionKey.CATALOG_PRODUCTS_ARCHIVE,
                        PermissionKey.CATALOG_INVENTORY_ADJUST,
                        PermissionKey.CATALOG_IMPORT,
                        PermissionKey.PAYMENTS_QR_MANAGE,
                        PermissionKey.PAYMENTS_VERIFY,
                        PermissionKey.PAYMENTS_REJECT,
                        PermissionKey.PAYMENTS_RECONCILIATION_IMPORT,
                        PermissionKey.PAYMENTS_SETTINGS_MANAGE,
                        PermissionKey.ORDERS_READ,
                        PermissionKey.ORDERS_CREATE,
                        PermissionKey.ORDERS_ACCEPT,
                        PermissionKey.ORDERS_UPDATE,
                        PermissionKey.ORDERS_PREPARE,
                        PermissionKey.ORDERS_ADJUST,
                        PermissionKey.ORDERS_SUBSTITUTE,
                        PermissionKey.ORDERS_CANCEL,
                        PermissionKey.ORDERS_COMPLETE,
                        PermissionKey.ORDERS_REFUNDS_MANAGE,
                        PermissionKey.ORDERS_FULFILMENT_MANAGE,
                        PermissionKey.ORDERS_REPORTS_READ
                    ).forEach { perm ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(
                                checked = overrides[perm.wireKey] == true,
                                onCheckedChange = { checked ->
                                    if (checked) overrides[perm.wireKey] = true else overrides.remove(perm.wireKey)
                                }
                            )
                            Text(perm.label, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !isMutating,
                onClick = {
                    val cleaned = if (selectedRole == BusinessRole.READ_ONLY) emptyMap() else overrides.toMap()
                    onSave(selectedRole, cleaned)
                }
            ) { Text("Update Role") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun ResetPasswordDialog(
    targetProfile: Profile,
    isMutating: Boolean,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    var newPass by remember { mutableStateOf("") }
    var confirmPass by remember { mutableStateOf("") }
    var errMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Reset Password: ${targetProfile.fullName}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = newPass,
                    onValueChange = { newPass = it; errMsg = null },
                    label = { Text("New Password *") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true
                )
                OutlinedTextField(
                    value = confirmPass,
                    onValueChange = { confirmPass = it; errMsg = null },
                    label = { Text("Confirm New Password *") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true
                )
                if (!errMsg.isNullOrBlank()) {
                    Text(errMsg.orEmpty(), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !isMutating,
                onClick = {
                    val err = SecurityUtils.validatePasswordStrength(newPass)
                        ?: if (newPass != confirmPass) "Passwords do not match." else null
                    if (err != null) errMsg = err else onSave(newPass)
                }
            ) { Text("Update Password") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
