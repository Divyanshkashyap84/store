package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.AccountStatus
import com.example.data.model.MembershipStatus
import com.example.data.model.PermissionKey
import com.example.data.model.Phase1Workspace
import com.example.ui.components.BusinessLogoBadge
import com.example.ui.navigation.AdminDestination
import com.example.ui.theme.StatusInfo
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

@Composable
fun DashboardScreen(
    workspace: Phase1Workspace,
    isOnline: Boolean,
    onNavigate: (AdminDestination) -> Unit,
    modifier: Modifier = Modifier,
    catalogMetrics: com.example.data.model.DashboardCatalogMetrics = com.example.data.model.DashboardCatalogMetrics(),
    paymentMetrics: com.example.data.model.PaymentDashboardMetrics = com.example.data.model.PaymentDashboardMetrics(),
    orderMetrics: com.example.data.model.OrderDashboardMetrics = com.example.data.model.OrderDashboardMetrics()
) {
    val activeStaffCount = remember(workspace.staffMembers) {
        workspace.staffMembers.count {
            it.membership.membershipStatusEnum == MembershipStatus.ACTIVE &&
                it.profile.accountStatusEnum == AccountStatus.ACTIVE
        }
    }
    val pendingInvitesCount = remember(workspace.staffInvites) {
        workspace.staffInvites.count { it.inviteStatus == "PENDING" }
    }
    val istDateText = remember(workspace.settings.timezone) {
        val tz = TimeZone.getTimeZone(workspace.settings.timezone.ifBlank { "Asia/Kolkata" })
        val fmt = SimpleDateFormat("EEEE, dd MMM yyyy", Locale.ENGLISH).apply { timeZone = tz }
        "${fmt.format(Date())} (${tz.id})"
    }
    val permissions = workspace.effectivePermissions

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("phase1_dashboard"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // A. Welcome Section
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
                    Text(
                        text = "|| Shree Ganeshay Namah ||  •  ।। શ્રી ગણેશાય નમઃ ।।  •  || 卐 ||",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFFFFE082)
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        BusinessLogoBadge(
                            logoDataUri = workspace.settings.logoUrl,
                            businessName = workspace.settings.businessName,
                            size = 52.dp
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Welcome, ${workspace.currentProfile.fullName.ifBlank { "Administrator" }}",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Text(
                                text = "${workspace.settings.businessName} • ${workspace.settings.gujaratiBusinessName}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.9f)
                            )
                        }
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = "Role: ${workspace.currentRole.displayName}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                        Surface(
                            color = Color(0xFF2E7D32),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = "Status: ${workspace.business.status}",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                    Text(
                        text = istDateText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
                    )
                }
            }
        }

        // B. Business Overview (Phase 2 Live + Phase 3-4 Honest Roadmap)
        item {
            Text(
                text = "Store Overview (Live Catalogue + Roadmap)",
                style = MaterialTheme.typography.titleMedium
            )
            Text(
                text = "Products, Categories & Inventory reflect live shared Firestore records.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(10.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    LiveSummaryCard(
                        title = "Products",
                        value = catalogMetrics.totalProducts.toString(),
                        statusNote = "${catalogMetrics.publishedProducts} Live • ${catalogMetrics.draftProducts} Draft",
                        badge = "Live",
                        onClick = { onNavigate(AdminDestination.PRODUCT_DASHBOARD) },
                        modifier = Modifier.weight(1f)
                    )
                    LiveSummaryCard(
                        title = "Categories",
                        value = catalogMetrics.totalCategories.toString(),
                        statusNote = "Hierarchy & Visibility",
                        badge = "Live",
                        onClick = { onNavigate(AdminDestination.CATEGORIES) },
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    LiveSummaryCard(
                        title = "Inventory Alerts",
                        value = "${catalogMetrics.lowStockProducts + catalogMetrics.outOfStockProducts}",
                        statusNote = "${catalogMetrics.lowStockProducts} Low • ${catalogMetrics.outOfStockProducts} Out",
                        badge = "Live",
                        onClick = { onNavigate(AdminDestination.INVENTORY) },
                        modifier = Modifier.weight(1f)
                    )
                    LiveSummaryCard(
                        title = "Orders",
                        value = orderMetrics.totalOrders.toString(),
                        statusNote = "${orderMetrics.awaitingAcceptanceOrders} To Accept • ${orderMetrics.preparingOrders} Prep",
                        badge = "Live",
                        onClick = { onNavigate(AdminDestination.ORDER_DASHBOARD) },
                        modifier = Modifier.weight(1f).testTag("dashboard_orders_live_card")
                    )
                }
                LiveSummaryCard(
                    title = "Payments Overview",
                    value = if (paymentMetrics.totalVerifiedPaise > 0L) {
                        com.example.util.CurrencyMath.formatPaiseToInr(paymentMetrics.totalVerifiedPaise)
                    } else {
                        "${paymentMetrics.verifiedPayments} Verified"
                    },
                    statusNote = "${paymentMetrics.pendingVerification} Pending • ${paymentMetrics.highRiskSubmissions} High-Risk • ${paymentMetrics.potentialDuplicateRefs} Duplicate Flags",
                    badge = "Live",
                    onClick = { onNavigate(AdminDestination.PAYMENT_OVERVIEW) },
                    modifier = Modifier.fillMaxWidth().testTag("dashboard_payments_live_card")
                )
            }
        }

        // C. Business Setup Status
        item {
            Text(
                text = "Business Setup & Security Status",
                style = MaterialTheme.typography.titleMedium
            )
            Spacer(modifier = Modifier.height(8.dp))
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SetupStatusRow(
                        label = "Business Profile Configuration",
                        value = if (workspace.settings.mobile.isNotBlank() && workspace.settings.englishAddress.isNotBlank()) {
                            "Configured (${workspace.settings.mobile})"
                        } else {
                            "Incomplete"
                        },
                        ok = workspace.settings.mobile.isNotBlank(),
                        accent = StatusSuccess
                    )
                    SetupStatusRow(
                        label = "Database Connection",
                        value = if (isOnline) "Connected · Firestore Sync" else "Offline Cache Active",
                        ok = isOnline,
                        accent = if (isOnline) StatusSuccess else StatusWarning
                    )
                    SetupStatusRow(
                        label = "Authentication Status",
                        value = "Verified · ${workspace.currentProfile.email.ifBlank { workspace.currentProfile.operatorUsername }}",
                        ok = true,
                        accent = StatusSuccess
                    )
                    SetupStatusRow(
                        label = "Authorized Staff Count",
                        value = "$activeStaffCount active" + if (pendingInvitesCount > 0) " • $pendingInvitesCount pending" else "",
                        ok = activeStaffCount >= 1,
                        accent = StatusInfo
                    )
                    SetupStatusRow(
                        label = "Security Configuration Status",
                        value = "Server RBAC + Immutable Audit Logs Active",
                        ok = true,
                        accent = StatusSuccess
                    )
                }
            }
        }

        // D. Quick Navigation (Operational vs Planned)
        item {
            Text(
                text = "Quick Navigation",
                style = MaterialTheme.typography.titleMedium
            )
            Spacer(modifier = Modifier.height(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    QuickNavTile(
                        title = "Product Dashboard",
                        badge = "${catalogMetrics.totalProducts} Items",
                        icon = Icons.Default.Business,
                        operational = true,
                        onClick = { onNavigate(AdminDestination.PRODUCT_DASHBOARD) },
                        modifier = Modifier.weight(1f).testTag("quick_nav_product_dashboard")
                    )
                    QuickNavTile(
                        title = "All Products",
                        badge = "Search & Edit",
                        icon = Icons.Default.CheckCircle,
                        operational = true,
                        onClick = { onNavigate(AdminDestination.PRODUCTS) },
                        modifier = Modifier.weight(1f).testTag("quick_nav_products")
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    QuickNavTile(
                        title = "Business Settings",
                        badge = if (permissions.contains(PermissionKey.EDIT_BUSINESS_SETTINGS)) "Operational" else "View Only",
                        icon = Icons.Default.Business,
                        operational = true,
                        onClick = { onNavigate(AdminDestination.BUSINESS_SETTINGS) },
                        modifier = Modifier.weight(1f).testTag("quick_nav_settings")
                    )
                    QuickNavTile(
                        title = "Staff Management",
                        badge = if (permissions.contains(PermissionKey.MANAGE_STAFF)) "Operational" else "Owner Only",
                        icon = Icons.Default.Group,
                        operational = permissions.contains(PermissionKey.MANAGE_STAFF),
                        onClick = { onNavigate(AdminDestination.STAFF_MANAGEMENT) },
                        modifier = Modifier.weight(1f).testTag("quick_nav_staff")
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    QuickNavTile(
                        title = "Activity Logs",
                        badge = if (permissions.contains(PermissionKey.VIEW_AUDIT_LOGS)) "Operational" else "Restricted",
                        icon = Icons.Default.History,
                        operational = permissions.contains(PermissionKey.VIEW_AUDIT_LOGS),
                        onClick = { onNavigate(AdminDestination.ACTIVITY_LOGS) },
                        modifier = Modifier.weight(1f).testTag("quick_nav_logs")
                    )
                    QuickNavTile(
                        title = "Security",
                        badge = "Operational",
                        icon = Icons.Default.Security,
                        operational = true,
                        onClick = { onNavigate(AdminDestination.SECURITY) },
                        modifier = Modifier.weight(1f).testTag("quick_nav_security")
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "Storefront, AI & Recipes Live",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                AssistChip(
                    onClick = { onNavigate(AdminDestination.ORDER_DASHBOARD) },
                    label = { Text("Orders • Live") },
                    leadingIcon = { Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp)) }
                )
                AssistChip(
                    onClick = { onNavigate(AdminDestination.PAYMENT_OVERVIEW) },
                    label = { Text("Payments • Live") },
                    leadingIcon = { Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp)) }
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                AssistChip(
                    onClick = { onNavigate(AdminDestination.AI_ASSISTANT) },
                    label = { Text("Storefront & AI • Live") },
                    leadingIcon = { Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp)) }
                )
                AssistChip(
                    onClick = { onNavigate(AdminDestination.RECIPE_MANAGEMENT) },
                    label = { Text("Recipes • Live") },
                    leadingIcon = { Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp)) }
                )
            }
        }
    }
}

@Composable
private fun LiveSummaryCard(
    title: String,
    value: String,
    statusNote: String,
    badge: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = MaterialTheme.shapes.medium
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(title, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Surface(color = StatusSuccess.copy(alpha = 0.14f), shape = RoundedCornerShape(6.dp)) {
                    Text(badge, style = MaterialTheme.typography.labelSmall, color = StatusSuccess, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                }
            }
            Text(value, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            Text(statusNote, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun SetupStatusRow(
    label: String,
    value: String,
    ok: Boolean,
    accent: Color
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = if (ok) Icons.Default.CheckCircle else Icons.Default.VerifiedUser,
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size(20.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(text = label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            Text(text = value, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun QuickNavTile(
    title: String,
    badge: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    operational: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = MaterialTheme.shapes.medium
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (operational) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (!operational) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = "Restricted",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            Text(text = title, style = MaterialTheme.typography.titleSmall)
            Text(
                text = badge,
                style = MaterialTheme.typography.labelSmall,
                color = if (operational) StatusSuccess else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
