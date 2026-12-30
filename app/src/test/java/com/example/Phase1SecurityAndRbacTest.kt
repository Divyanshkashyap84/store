package com.example

import com.example.data.model.AccountStatus
import com.example.data.model.BusinessRole
import com.example.data.model.MembershipStatus
import com.example.data.model.PermissionKey
import com.example.data.model.PermissionPolicy
import com.example.ui.screens.validateBusinessSettingsForm
import com.example.util.AuditSanitizer
import com.example.util.SecurityUtils
import com.example.util.ValidationUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase1SecurityAndRbacTest {

    @Test
    fun `password hashing uses random salt and verifies securely`() {
        val hash1 = SecurityUtils.hashPassword("Bajrang@2026")
        val hash2 = SecurityUtils.hashPassword("Bajrang@2026")

        assertTrue(hash1.startsWith("pbkdf2$"))
        assertNotEquals(hash1, hash2)
        assertTrue(SecurityUtils.verifyPassword("Bajrang@2026", hash1))
        assertTrue(SecurityUtils.verifyPassword("Bajrang@2026", hash2))
        assertFalse(SecurityUtils.verifyPassword("WrongPass1", hash1))
        assertFalse(SecurityUtils.verifyPassword("", hash1))
        assertFalse(SecurityUtils.verifyPassword("admin123", "admin123"))
    }

    @Test
    fun `password strength rejects weak passwords and accepts strong ones`() {
        assertNotNull(SecurityUtils.validatePasswordStrength("abc12"))
        assertNotNull(SecurityUtils.validatePasswordStrength("abcdefgh"))
        assertNotNull(SecurityUtils.validatePasswordStrength("12345678"))
        assertNull(SecurityUtils.validatePasswordStrength("OwnerPass1"))
    }

    @Test
    fun `audit sanitizer redacts secrets and summarizes logo payloads`() {
        val sanitized = AuditSanitizer.sanitizeMap(
            mapOf(
                "businessName" to "BAJRANG VEGETABLE",
                "operatorPassword" to "Secret1234",
                "operatorPasscodeHash" to "pbkdf2\$abc\$def",
                "idToken" to "eyJhbGciOi...",
                "serviceRoleKey" to "sb_secret_xyz",
                "credential" to "private",
                "logoUrl" to "data:image/jpeg;base64," + "A".repeat(120)
            )
        )

        assertEquals("BAJRANG VEGETABLE", sanitized["businessName"])
        assertEquals("[REDACTED]", sanitized["operatorPassword"])
        assertEquals("[REDACTED]", sanitized["operatorPasscodeHash"])
        assertEquals("[REDACTED]", sanitized["idToken"])
        assertEquals("[REDACTED]", sanitized["serviceRoleKey"])
        assertEquals("[REDACTED]", sanitized["credential"])
        assertEquals("[LOGO_ASSET_UPDATED]", sanitized["logoUrl"])
    }

    @Test
    fun `validation utils and business form validation enforce rules`() {
        assertNull(ValidationUtils.validateEmail("owner@bajrangvegetable.in"))
        assertNotNull(ValidationUtils.validateEmail("not-an-email"))

        assertNull(ValidationUtils.validatePhone("9408802999"))
        assertNotNull(ValidationUtils.validatePhone("12345"))

        assertNull(ValidationUtils.validateOperatorUsername("owner_bajrang"))
        assertNotNull(ValidationUtils.validateOperatorUsername("ab"))

        assertNull(ValidationUtils.validateInstagram("@bajrangvegetable"))
        assertNotNull(ValidationUtils.validateInstagram("bajrangvegetable"))

        assertNull(
            validateBusinessSettingsForm(
                businessName = "BAJRANG VEGETABLE",
                mobile = "9408802999",
                whatsapp = "9408805666",
                instagram = "@bajrangvegetable",
                addressEn = "22-23, Swaminarayan Park, Vastral, Ahmedabad"
            )
        )
        assertNotNull(
            validateBusinessSettingsForm(
                businessName = "",
                mobile = "9408802999",
                whatsapp = "9408805666",
                instagram = "@bajrangvegetable",
                addressEn = "Vastral"
            )
        )
    }

    @Test
    fun `rbac grants owner full permissions and isolates staff roles`() {
        val ownerPerms = PermissionPolicy.effectivePermissions(
            role = BusinessRole.OWNER,
            overrides = emptyMap(),
            membershipStatus = MembershipStatus.ACTIVE,
            accountStatus = AccountStatus.ACTIVE
        )
        assertEquals(PermissionKey.entries.toSet(), ownerPerms)

        val managerPerms = PermissionPolicy.effectivePermissions(
            role = BusinessRole.MANAGER,
            overrides = emptyMap(),
            membershipStatus = MembershipStatus.ACTIVE,
            accountStatus = AccountStatus.ACTIVE
        )
        assertTrue(managerPerms.contains(PermissionKey.VIEW_AUDIT_LOGS))
        assertFalse(managerPerms.contains(PermissionKey.MANAGE_STAFF))
        assertFalse(managerPerms.contains(PermissionKey.EDIT_BUSINESS_SETTINGS))

        val managerWithOverride = PermissionPolicy.effectivePermissions(
            role = BusinessRole.MANAGER,
            overrides = mapOf(
                PermissionKey.EDIT_BUSINESS_SETTINGS.wireKey to true,
                PermissionKey.VIEW_AUDIT_LOGS.wireKey to false
            ),
            membershipStatus = MembershipStatus.ACTIVE,
            accountStatus = AccountStatus.ACTIVE
        )
        assertTrue(managerWithOverride.contains(PermissionKey.EDIT_BUSINESS_SETTINGS))
        assertFalse(managerWithOverride.contains(PermissionKey.VIEW_AUDIT_LOGS))

        val catalogPerms = PermissionPolicy.effectivePermissions(
            role = BusinessRole.CATALOG_STAFF,
            overrides = emptyMap(),
            membershipStatus = MembershipStatus.ACTIVE,
            accountStatus = AccountStatus.ACTIVE
        )
        assertTrue(catalogPerms.contains(PermissionKey.CATALOG_PRODUCTS_READ))
        assertTrue(catalogPerms.contains(PermissionKey.CATALOG_PRODUCTS_CREATE))
        assertFalse(catalogPerms.contains(PermissionKey.CATALOG_PRICES_UPDATE))
        assertFalse(catalogPerms.contains(PermissionKey.CATALOG_PRODUCTS_PUBLISH))
        assertFalse(catalogPerms.contains(PermissionKey.VIEW_AUDIT_LOGS))
        assertFalse(catalogPerms.contains(PermissionKey.MANAGE_STAFF))
    }

    @Test
    fun `read only cannot escalate and disabled or suspended users lose all permissions`() {
        val readOnlyEscalationAttempt = PermissionPolicy.effectivePermissions(
            role = BusinessRole.READ_ONLY,
            overrides = mapOf(
                PermissionKey.EDIT_BUSINESS_SETTINGS.wireKey to true,
                PermissionKey.MANAGE_STAFF.wireKey to true,
                PermissionKey.CATALOG_PRICES_UPDATE.wireKey to true
            ),
            membershipStatus = MembershipStatus.ACTIVE,
            accountStatus = AccountStatus.ACTIVE
        )
        assertEquals(
            setOf(
                PermissionKey.VIEW_DASHBOARD,
                PermissionKey.CATALOG_PRODUCTS_READ,
                PermissionKey.CATALOG_PRICES_READ,
                PermissionKey.CATALOG_INVENTORY_READ,
                PermissionKey.ORDERS_READ,
                PermissionKey.ORDERS_REPORTS_READ
            ),
            readOnlyEscalationAttempt
        )
        assertFalse(readOnlyEscalationAttempt.contains(PermissionKey.ORDERS_ACCEPT))
        assertFalse(readOnlyEscalationAttempt.contains(PermissionKey.ORDERS_FULFILMENT_MANAGE))

        val disabledOwner = PermissionPolicy.effectivePermissions(
            role = BusinessRole.OWNER,
            overrides = emptyMap(),
            membershipStatus = MembershipStatus.ACTIVE,
            accountStatus = AccountStatus.DISABLED
        )
        assertTrue(disabledOwner.isEmpty())

        val suspendedManager = PermissionPolicy.effectivePermissions(
            role = BusinessRole.MANAGER,
            overrides = emptyMap(),
            membershipStatus = MembershipStatus.SUSPENDED,
            accountStatus = AccountStatus.ACTIVE
        )
        assertTrue(suspendedManager.isEmpty())

        val revokedStaff = PermissionPolicy.effectivePermissions(
            role = BusinessRole.CATALOG_STAFF,
            overrides = emptyMap(),
            membershipStatus = MembershipStatus.REVOKED,
            accountStatus = AccountStatus.ACTIVE
        )
        assertTrue(revokedStaff.isEmpty())
    }
}
