package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class BusinessRole(
    val wireValue: String,
    val displayName: String,
    val summary: String
) {
    OWNER(
        wireValue = "OWNER",
        displayName = "Owner",
        summary = "Full business administration, staff provisioning, settings, security, and audit access."
    ),
    MANAGER(
        wireValue = "MANAGER",
        displayName = "Manager",
        summary = "Dashboard, operational oversight, and audit logs. No ownership or staff security changes unless explicitly granted."
    ),
    CATALOG_STAFF(
        wireValue = "CATALOG_STAFF",
        displayName = "Catalog Staff",
        summary = "Prepared for Phase 2 products & categories. No payment admin, staff security, or audit log access."
    ),
    READ_ONLY(
        wireValue = "READ_ONLY",
        displayName = "Read Only",
        summary = "View authorized store overview & settings only. Cannot create, edit, or delete records."
    );

    companion object {
        fun fromWire(raw: String?): BusinessRole =
            entries.firstOrNull { it.wireValue == raw } ?: READ_ONLY
    }
}

enum class AccountStatus(val wireValue: String, val label: String) {
    ACTIVE("ACTIVE", "Active"),
    DISABLED("DISABLED", "Disabled");

    companion object {
        fun fromWire(raw: String?): AccountStatus =
            entries.firstOrNull { it.wireValue == raw } ?: DISABLED
    }
}

enum class MembershipStatus(val wireValue: String, val label: String) {
    ACTIVE("ACTIVE", "Active"),
    SUSPENDED("SUSPENDED", "Suspended"),
    REVOKED("REVOKED", "Revoked");

    companion object {
        fun fromWire(raw: String?): MembershipStatus =
            entries.firstOrNull { it.wireValue == raw } ?: SUSPENDED
    }
}

enum class InviteStatus(val wireValue: String, val label: String) {
    PENDING("PENDING", "Pending Invite"),
    CLAIMED("CLAIMED", "Joined"),
    REVOKED("REVOKED", "Revoked");

    companion object {
        fun fromWire(raw: String?): InviteStatus =
            entries.firstOrNull { it.wireValue == raw } ?: PENDING
    }
}

enum class PermissionKey(
    val wireKey: String,
    val label: String,
    val description: String
) {
    VIEW_DASHBOARD("view_dashboard", "View Dashboard", "Access Phase 1 & Phase 2 store overview"),
    EDIT_BUSINESS_SETTINGS("edit_business_settings", "Edit Business Profile", "Update store identity, contact numbers, address, and logo"),
    MANAGE_STAFF("manage_staff", "Manage Staff & Roles", "Invite staff, update roles, suspend/disable accounts, revoke access"),
    MANAGE_PERMISSIONS("manage_permissions", "Manage Permission Overrides", "Grant or restrict fine-grained module permissions"),
    VIEW_AUDIT_LOGS("view_audit_logs", "View Activity Logs", "Inspect immutable administrative & security audit trail"),
    VIEW_SECURITY("view_security", "View Security Center", "View active sessions, locks, and RBAC matrix"),
    CATALOG_PRODUCTS_READ("catalog.products.read", "View Products & Categories", "Read catalogue items, drafts, and categories"),
    CATALOG_PRODUCTS_CREATE("catalog.products.create", "Create Products", "Add new draft produce items"),
    CATALOG_PRODUCTS_UPDATE("catalog.products.update", "Edit Products & Translations", "Modify product details, Gujarati/Hindi names, and tags"),
    CATALOG_PRODUCTS_ARCHIVE("catalog.products.archive", "Archive & Restore Products", "Archive obsolete items and restore archived items"),
    CATALOG_PRODUCTS_PUBLISH("catalog.products.publish", "Publish & Website Visibility", "Publish validated products and control website visibility"),
    CATALOG_CATEGORIES_MANAGE("catalog.categories.manage", "Manage Categories", "Create, reorder, hide, and safely reassign categories"),
    CATALOG_PRICES_READ("catalog.prices.read", "View Prices & History", "Read product selling prices and price history"),
    CATALOG_PRICES_UPDATE("catalog.prices.update", "Update Prices & Bulk Pricing", "Change product prices and run bulk pricing updates"),
    CATALOG_INVENTORY_READ("catalog.inventory.read", "View Inventory & Stock", "View stock balances and movement history"),
    CATALOG_INVENTORY_ADJUST("catalog.inventory.adjust", "Adjust Inventory & Stock", "Record stock additions, reductions, damage, and counts"),
    CATALOG_IMPORT("catalog.import", "Import Catalogue", "Import CSV files and initialize produce drafts"),
    CATALOG_EXPORT("catalog.export", "Export Catalogue", "Export catalogue, pricing, and stock spreadsheets"),
    CATALOG_MEDIA_MANAGE("catalog.media.manage", "Manage Image Library", "Upload, assign, and safely delete product media"),
    PAYMENTS_QR_READ("payments.qr.read", "View Merchant QR", "Inspect active and historical UPI QR versions"),
    PAYMENTS_QR_MANAGE("payments.qr.manage", "Manage Merchant QR", "Validate, activate, deactivate, and replace UPI QR codes"),
    PAYMENTS_SUBMISSIONS_READ("payments.submissions.read", "View Payment Submissions", "Access incoming payment queues and order intents"),
    PAYMENTS_EVIDENCE_READ("payments.evidence.read", "Inspect Payment Evidence", "View protected customer payment screenshots (logged)"),
    PAYMENTS_SCREENING_READ("payments.screening.read", "View OCR & AI Screening", "Inspect OCR extractions, duplicate detection, and risk assessments"),
    PAYMENTS_RECONCILIATION_READ("payments.reconciliation.read", "View Reconciliation", "Inspect merchant transaction reconciliations and reference history"),
    PAYMENTS_RECONCILIATION_IMPORT("payments.reconciliation.import", "Import Statements", "Upload merchant UPI or bank CSV statements for matching"),
    PAYMENTS_VERIFY("payments.verify", "Verify & Confirm Payments", "Record merchant credit confirmation and mark payments verified"),
    PAYMENTS_REJECT("payments.reject", "Reject / Flag Payments", "Reject invalid submissions or request fresh evidence"),
    PAYMENTS_SETTINGS_MANAGE("payments.settings.manage", "Manage Verification Settings", "Configure freshness thresholds, dual-approval, and screening rules"),
    PAYMENTS_AUDIT_READ("payments.audit.read", "View Payment Audit Trail", "Inspect immutable payment events and evidence access logs"),
    ORDERS_READ("orders.read", "View Orders & Timeline", "View live order queues, item breakdowns, and fulfilment status"),
    ORDERS_CREATE("orders.create", "Create / Test Checkout Orders", "Create orders from checkout engine or test console"),
    ORDERS_ACCEPT("orders.accept", "Accept & Confirm Paid Orders", "Accept verified-payment orders into store preparation"),
    ORDERS_UPDATE("orders.update", "Update Order & Fulfilment Status", "Advance order lifecycle status across pickup and delivery"),
    ORDERS_CANCEL("orders.cancel", "Cancel Orders & Release Stock", "Cancel eligible orders and release reserved stock"),
    ORDERS_COMPLETE("orders.complete", "Complete Orders & Issue Receipts", "Mark pickup/delivery handoff completed and issue receipts"),
    ORDERS_ASSIGN("orders.assign", "Assign Staff & Delivery Riders", "Assign pickers, packers, and local delivery personnel"),
    ORDERS_PREPARE("orders.prepare", "Pick & Pack Orders", "Mark items picking, picked, and packed on the prep desk"),
    ORDERS_ADJUST("orders.adjust", "Adjust Picked Weight & Quantities", "Record loose-produce weight or quantity adjustments"),
    ORDERS_SUBSTITUTE("orders.substitute", "Propose & Handle Substitutions", "Propose out-of-stock substitutes and capture customer consent"),
    ORDERS_REFUNDS_READ("orders.refunds.read", "View Cancellations & Refunds", "Inspect refund requests and refund status history"),
    ORDERS_REFUNDS_MANAGE("orders.refunds.manage", "Approve & Record Refunds", "Approve requests and log manual UPI/bank refund references"),
    ORDERS_CUSTOMERS_READ("orders.customers.read", "View Customer Profiles & History", "Inspect customer contact records, addresses, and order history"),
    ORDERS_REPORTS_READ("orders.reports.read", "View & Export Order Reports", "Analyze verified daily/weekly/monthly order reports"),
    ORDERS_FULFILMENT_MANAGE("orders.fulfilment.manage", "Configure Pickup, Delivery & Slots", "Manage pickup windows, delivery zones, fees, holidays, and auto-confirm"),
    AI_AND_RECIPES_MANAGE("ai_and_recipes.manage", "Manage Recipes & AI Assistant", "Create/verify recipes, map ingredients, and configure multilingual AI shopping assistant"),
    WEBSITE_SETTINGS_MANAGE("website.settings.manage", "Manage Customer Storefront", "Configure storefront banners, out-of-stock rules, and store visibility"),
    FUTURE_AI_AND_WEB("future_ai_and_web", "Phase 5–7: AI & Website", "Future AI assistant and website management")
}

object PermissionPolicy {
    fun effectivePermissions(
        role: BusinessRole,
        overrides: Map<String, Boolean>,
        membershipStatus: MembershipStatus,
        accountStatus: AccountStatus
    ): Set<PermissionKey> {
        if (membershipStatus != MembershipStatus.ACTIVE || accountStatus != AccountStatus.ACTIVE) {
            return emptySet()
        }
        val base: MutableSet<PermissionKey> = when (role) {
            BusinessRole.OWNER -> PermissionKey.entries.toMutableSet()
            BusinessRole.MANAGER -> mutableSetOf(
                PermissionKey.VIEW_DASHBOARD,
                PermissionKey.VIEW_AUDIT_LOGS,
                PermissionKey.VIEW_SECURITY,
                PermissionKey.CATALOG_PRODUCTS_READ,
                PermissionKey.CATALOG_PRODUCTS_CREATE,
                PermissionKey.CATALOG_PRODUCTS_UPDATE,
                PermissionKey.CATALOG_CATEGORIES_MANAGE,
                PermissionKey.CATALOG_PRICES_READ,
                PermissionKey.CATALOG_INVENTORY_READ,
                PermissionKey.CATALOG_INVENTORY_ADJUST,
                PermissionKey.CATALOG_EXPORT,
                PermissionKey.CATALOG_MEDIA_MANAGE,
                PermissionKey.PAYMENTS_QR_READ,
                PermissionKey.PAYMENTS_SUBMISSIONS_READ,
                PermissionKey.PAYMENTS_EVIDENCE_READ,
                PermissionKey.PAYMENTS_SCREENING_READ,
                PermissionKey.PAYMENTS_RECONCILIATION_READ,
                PermissionKey.PAYMENTS_AUDIT_READ,
                PermissionKey.ORDERS_READ,
                PermissionKey.ORDERS_CREATE,
                PermissionKey.ORDERS_ACCEPT,
                PermissionKey.ORDERS_UPDATE,
                PermissionKey.ORDERS_CANCEL,
                PermissionKey.ORDERS_COMPLETE,
                PermissionKey.ORDERS_ASSIGN,
                PermissionKey.ORDERS_PREPARE,
                PermissionKey.ORDERS_ADJUST,
                PermissionKey.ORDERS_SUBSTITUTE,
                PermissionKey.ORDERS_REFUNDS_READ,
                PermissionKey.ORDERS_CUSTOMERS_READ,
                PermissionKey.ORDERS_REPORTS_READ,
                PermissionKey.AI_AND_RECIPES_MANAGE,
                PermissionKey.WEBSITE_SETTINGS_MANAGE,
                PermissionKey.FUTURE_AI_AND_WEB
            )
            BusinessRole.CATALOG_STAFF -> mutableSetOf(
                PermissionKey.VIEW_DASHBOARD,
                PermissionKey.CATALOG_PRODUCTS_READ,
                PermissionKey.CATALOG_PRODUCTS_CREATE,
                PermissionKey.CATALOG_PRODUCTS_UPDATE,
                PermissionKey.CATALOG_CATEGORIES_MANAGE,
                PermissionKey.CATALOG_MEDIA_MANAGE,
                PermissionKey.CATALOG_EXPORT
            )
            BusinessRole.READ_ONLY -> mutableSetOf(
                PermissionKey.VIEW_DASHBOARD,
                PermissionKey.CATALOG_PRODUCTS_READ,
                PermissionKey.CATALOG_PRICES_READ,
                PermissionKey.CATALOG_INVENTORY_READ,
                PermissionKey.ORDERS_READ,
                PermissionKey.ORDERS_REPORTS_READ
            )
        }
        // READ_ONLY must never escalate into mutating permissions even if stale overrides exist
        if (role != BusinessRole.READ_ONLY) {
            PermissionKey.entries.forEach { key ->
                val overrideVal = overrides[key.wireKey]
                if (overrideVal == true) base.add(key)
                if (overrideVal == false && role != BusinessRole.OWNER) base.remove(key)
            }
        }
        return base
    }

    fun hasPermission(
        role: BusinessRole,
        overrides: Map<String, Boolean>,
        membershipStatus: MembershipStatus,
        accountStatus: AccountStatus,
        key: PermissionKey
    ): Boolean = effectivePermissions(role, overrides, membershipStatus, accountStatus).contains(key)
}

@Keep
@IgnoreExtraProperties
data class UserDirectoryEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val businessId: String = "",
    val email: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Business(
    @DocumentId val id: String = "",
    val businessName: String = "BAJRANG VEGETABLE",
    val legalName: String = "BAJRANG VEGETABLE — Fresh Vegetables & Fruits",
    val slug: String = "bajrang-vegetable",
    val status: String = "ACTIVE",
    val ownerUserId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class BusinessSettings(
    @DocumentId val id: String = "",
    val businessId: String = "",
    val businessName: String = "BAJRANG VEGETABLE",
    val gujaratiBusinessName: String = "બજરંગ વેજીટેબલ",
    val invocationEn: String = "|| Shree Ganeshay Namah ||",
    val invocationGu: String = "।। શ્રી ગણેશાય નમઃ ।।",
    val sacredSymbol: String = "|| 卐 ||",
    val mobile: String = "9408802999",
    val whatsapp: String = "9408805666",
    val instagram: String = "@bajrangvegetable",
    val englishAddress: String = "22–23, Swaminarayan Park, Narayan Chowk, Opp. Karnawati Meghamall, Vastral, Ahmedabad.",
    val gujaratiAddress: String = "૨૨-૨૩, સ્વામિનારાયણ પાર્ક, નારાયણ ચોક, કર્ણાવતી મેગામોલની સામે, વસ્ત્રાલ, અમદાવાદ.",
    val logoUrl: String = "",
    val timezone: String = "Asia/Kolkata",
    val preferredLanguage: String = "en_gu",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Profile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val businessId: String = "",
    val fullName: String = "",
    val email: String = "",
    val mobileNumber: String = "",
    val avatarUrl: String = "",
    val accountStatus: String = AccountStatus.ACTIVE.wireValue,
    val operatorUsername: String = "",
    val operatorPasscodeHash: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val accountStatusEnum: AccountStatus get() = AccountStatus.fromWire(accountStatus)
}

@Keep
@IgnoreExtraProperties
data class BusinessMembership(
    @DocumentId val id: String = "",
    val businessId: String = "",
    val userId: String = "",
    val role: String = BusinessRole.READ_ONLY.wireValue,
    val permissionOverrides: Map<String, Boolean> = emptyMap(),
    val membershipStatus: String = MembershipStatus.ACTIVE.wireValue,
    val inviteId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val roleEnum: BusinessRole get() = BusinessRole.fromWire(role)
    val membershipStatusEnum: MembershipStatus get() = MembershipStatus.fromWire(membershipStatus)
}

@Keep
@IgnoreExtraProperties
data class StaffInvite(
    @DocumentId val id: String = "",
    val businessId: String = "",
    val businessName: String = "",
    val email: String = "",
    val fullName: String = "",
    val mobileNumber: String = "",
    val role: String = BusinessRole.CATALOG_STAFF.wireValue,
    val permissionOverrides: Map<String, Boolean> = emptyMap(),
    val inviteStatus: String = InviteStatus.PENDING.wireValue,
    val invitedByUserId: String = "",
    val claimedByUserId: String = "",
    val operatorUsername: String = "",
    val operatorPasscodeHash: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val roleEnum: BusinessRole get() = BusinessRole.fromWire(role)
    val inviteStatusEnum: InviteStatus get() = InviteStatus.fromWire(inviteStatus)
}

@Keep
@IgnoreExtraProperties
data class AuditLog(
    @DocumentId val id: String = "",
    val businessId: String = "",
    val actorUserId: String = "",
    val actorName: String = "",
    val actorRole: String = BusinessRole.OWNER.wireValue,
    val action: String = "",
    val entityType: String = "",
    val entityId: String = "",
    val previousValues: Map<String, String> = emptyMap(),
    val newValues: Map<String, String> = emptyMap(),
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    val actorRoleEnum: BusinessRole get() = BusinessRole.fromWire(actorRole)
}

data class StaffMemberSummary(
    val profile: Profile,
    val membership: BusinessMembership
)

data class Phase1Workspace(
    val business: Business,
    val settings: BusinessSettings,
    val currentProfile: Profile,
    val currentMembership: BusinessMembership,
    val staffMembers: List<StaffMemberSummary>,
    val staffInvites: List<StaffInvite>,
    val auditLogs: List<AuditLog>
) {
    val currentRole: BusinessRole get() = currentMembership.roleEnum
    val effectivePermissions: Set<PermissionKey>
        get() = PermissionPolicy.effectivePermissions(
            role = currentRole,
            overrides = currentMembership.permissionOverrides,
            membershipStatus = currentMembership.membershipStatusEnum,
            accountStatus = currentProfile.accountStatusEnum
        )
}

sealed interface BootstrapResolution {
    data object NeedsOnboardingOrInviteCheck : BootstrapResolution
    data class PendingInvitesAvailable(val invites: List<StaffInvite>) : BootstrapResolution
    data class AccessBlocked(val reason: String, val detail: String) : BootstrapResolution
    data class Ready(val businessId: String) : BootstrapResolution
    data class CustomerStorefront(val storeInfo: PublicStoreDirectoryEntry) : BootstrapResolution
}
