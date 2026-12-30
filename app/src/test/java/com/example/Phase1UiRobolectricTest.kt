package com.example

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import com.example.data.model.AccountStatus
import com.example.data.model.AuditLog
import com.example.data.model.Business
import com.example.data.model.BusinessMembership
import com.example.data.model.BusinessRole
import com.example.data.model.BusinessSettings
import com.example.data.model.MembershipStatus
import com.example.data.model.Phase1Workspace
import com.example.data.model.Profile
import com.example.data.model.StaffInvite
import com.example.data.model.StaffMemberSummary
import com.example.ui.components.ErrorRecoveryScreen
import com.example.ui.components.OfflineStatusBanner
import com.example.ui.screens.AccessBlockedScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.OperatorLockScreen
import com.example.ui.screens.OwnerSelfSetupScreen
import com.example.ui.theme.BajrangAdminTheme
import com.example.util.SecurityUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w420dp-h900dp")
class Phase1UiRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun sampleWorkspace(
        role: BusinessRole = BusinessRole.OWNER,
        overrides: Map<String, Boolean> = emptyMap()
    ): Phase1Workspace {
        val ownerProfile = Profile(
            id = "uid_owner",
            userId = "uid_owner",
            businessId = "biz_uid_owner",
            fullName = "Ramesh Patel",
            email = "owner@bajrangvegetable.in",
            mobileNumber = "9408802999",
            accountStatus = AccountStatus.ACTIVE.wireValue,
            operatorUsername = "ramesh_owner"
        )
        val staffProfile = Profile(
            id = "uid_staff",
            userId = "uid_staff",
            businessId = "biz_uid_owner",
            fullName = "Mahesh Counter",
            email = "staff@bajrangvegetable.in",
            mobileNumber = "9876543210",
            accountStatus = AccountStatus.ACTIVE.wireValue,
            operatorUsername = "mahesh_staff"
        )
        val currentProfile = if (role == BusinessRole.OWNER) ownerProfile else staffProfile
        val currentMembership = BusinessMembership(
            id = currentProfile.userId,
            businessId = "biz_uid_owner",
            userId = currentProfile.userId,
            role = role.wireValue,
            permissionOverrides = overrides,
            membershipStatus = MembershipStatus.ACTIVE.wireValue
        )
        return Phase1Workspace(
            business = Business(
                id = "biz_uid_owner",
                businessName = "BAJRANG VEGETABLE",
                status = "ACTIVE",
                ownerUserId = "uid_owner"
            ),
            settings = BusinessSettings(
                id = "primary",
                businessId = "biz_uid_owner",
                businessName = "BAJRANG VEGETABLE",
                gujaratiBusinessName = "બજરંગ વેજીટેબલ",
                mobile = "9408802999",
                whatsapp = "9408805666",
                instagram = "@bajrangvegetable",
                englishAddress = "22-23, Swaminarayan Park, Vastral, Ahmedabad",
                gujaratiAddress = "૨૨-૨૩, સ્વામિનારાયણ પાર્ક, વસ્ત્રાલ, અમદાવાદ"
            ),
            currentProfile = currentProfile,
            currentMembership = currentMembership,
            staffMembers = listOf(
                StaffMemberSummary(
                    ownerProfile,
                    BusinessMembership(
                        id = "uid_owner",
                        businessId = "biz_uid_owner",
                        userId = "uid_owner",
                        role = BusinessRole.OWNER.wireValue
                    )
                ),
                StaffMemberSummary(
                    staffProfile,
                    if (role == BusinessRole.OWNER) {
                        BusinessMembership(
                            id = "uid_staff",
                            businessId = "biz_uid_owner",
                            userId = "uid_staff",
                            role = BusinessRole.CATALOG_STAFF.wireValue
                        )
                    } else {
                        currentMembership
                    }
                )
            ),
            staffInvites = listOf(
                StaffInvite(
                    id = "inv_1",
                    businessId = "biz_uid_owner",
                    businessName = "BAJRANG VEGETABLE",
                    email = "newclerk@bajrangvegetable.in",
                    fullName = "Kiran Clerk",
                    role = BusinessRole.CATALOG_STAFF.wireValue
                )
            ),
            auditLogs = listOf(
                AuditLog(
                    id = "log_1",
                    businessId = "biz_uid_owner",
                    actorUserId = "uid_owner",
                    actorName = "Ramesh Patel",
                    actorRole = BusinessRole.OWNER.wireValue,
                    action = "BUSINESS_INITIALIZED",
                    entityType = "BUSINESS",
                    entityId = "biz_uid_owner"
                )
            )
        )
    }

    @Test
    fun `owner self setup validates strong password and submits`() {
        var submittedName = ""
        var submittedUsername = ""

        composeTestRule.setContent {
            BajrangAdminTheme {
                OwnerSelfSetupScreen(
                    connectedEmail = "owner@bajrangvegetable.in",
                    isSubmitting = false,
                    onInitializeStore = { ownerName, _, username, _, _ ->
                        submittedName = ownerName
                        submittedUsername = username
                    },
                    onSignOut = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("setup_owner_name_input").performScrollTo().performTextInput("Ramesh Patel")
        composeTestRule.onNodeWithTag("setup_username_input").performScrollTo().performTextInput("ramesh_admin")
        composeTestRule.onNodeWithTag("setup_password_input").performScrollTo().performTextInput("weak")
        composeTestRule.onNodeWithTag("setup_confirm_password_input").performScrollTo().performTextInput("weak")
        composeTestRule.onNodeWithTag("setup_initialize_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Password must be at least 8 characters.").assertIsDisplayed()
        assertEquals("", submittedName)

        composeTestRule.onNodeWithTag("setup_password_input").performScrollTo().performTextReplacement("Bajrang2026")
        composeTestRule.onNodeWithTag("setup_confirm_password_input").performScrollTo().performTextReplacement("Bajrang2026")
        composeTestRule.onNodeWithTag("setup_initialize_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        assertEquals("Ramesh Patel", submittedName)
        assertEquals("ramesh_admin", submittedUsername)
    }

    @Test
    fun `access blocked screen renders reason and triggers sign out`() {
        var signedOut = false

        composeTestRule.setContent {
            BajrangAdminTheme {
                AccessBlockedScreen(
                    reason = "Account Disabled",
                    detail = "Contact the business owner.",
                    connectedEmail = "staff@bajrangvegetable.in",
                    onRetry = {},
                    onSignOut = { signedOut = true }
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Account Disabled").assertIsDisplayed()
        composeTestRule.onNodeWithTag("blocked_sign_out_button").performClick()
        composeTestRule.waitForIdle()
        assertTrue(signedOut)
    }

    @Test
    fun `operator lock screen shows error and unlocks with credentials`() {
        var unlockedUser = ""

        composeTestRule.setContent {
            BajrangAdminTheme {
                OperatorLockScreen(
                    connectedEmail = "owner@bajrangvegetable.in",
                    lockError = "Invalid password",
                    onUnlock = { id, _ -> unlockedUser = id },
                    onClearError = {},
                    onSignOut = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Invalid password").assertIsDisplayed()
        composeTestRule.onNodeWithTag("operator_identifier_input").performScrollTo().performTextInput("ramesh_owner")
        composeTestRule.onNodeWithTag("operator_password_input").performScrollTo().performTextInput("Bajrang2026")
        composeTestRule.onNodeWithTag("operator_unlock_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertEquals("ramesh_owner", unlockedUser)
    }

    @Test
    fun `offline banner displays disconnected cache notice`() {
        composeTestRule.setContent {
            BajrangAdminTheme {
                Box {
                    OfflineStatusBanner(isOnline = false)
                }
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("offline_banner").assertIsDisplayed()
    }

    @Test
    fun `error recovery screen displays message and triggers retry`() {
        var retried = false
        composeTestRule.setContent {
            BajrangAdminTheme {
                ErrorRecoveryScreen(
                    title = "Store Connection Error",
                    message = "Firestore temporarily unavailable.",
                    onRetry = { retried = true }
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("error_recovery_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("retry_button").performClick()
        composeTestRule.waitForIdle()
        assertTrue(retried)
    }

    @Test
    @Config(sdk = [36], qualifiers = "w1024dp-h900dp")
    fun `wide layout shows grouped sidebar, honest placeholders, and navigates operational and coming soon modules`() {
        composeTestRule.setContent {
            BajrangAdminTheme {
                Box(modifier = Modifier.fillMaxSize()) {
                    Phase1AdminScaffold(
                        workspace = sampleWorkspace(BusinessRole.OWNER),
                        isOnline = true,
                        isMutating = false,
                        actionMessage = null,
                        onClearMessage = {},
                        onSaveSettings = {},
                        onInviteStaff = { _, _, _, _, _, _, _, _, _ -> },
                        onUpdateRole = { _, _, _ -> },
                        onToggleDisabled = { _, _ -> },
                        onRevokeAccess = {},
                        onRevokeInvite = {},
                        onResetPassword = { _, _, _ -> },
                        onLockOperator = {},
                        onSignOut = {}
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("desktop_sidebar").assertIsDisplayed()
        composeTestRule.onNodeWithTag("phase1_dashboard").assertIsDisplayed()
        composeTestRule.onNodeWithTag("dashboard_orders_live_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("phase1_dashboard").performScrollToNode(hasText("Storefront & AI • Live"))
        composeTestRule.onNodeWithText("Storefront & AI • Live").assertIsDisplayed()

        composeTestRule.onNodeWithTag("sidebar_business_settings").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("settings_business_name_input").assertIsDisplayed()

        composeTestRule.onNodeWithTag("sidebar_staff_management").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("staff_management_list").assertIsDisplayed()

        composeTestRule.onNodeWithTag("sidebar_activity_logs").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("activity_logs_screen").assertIsDisplayed()

        composeTestRule.onNodeWithTag("sidebar_security").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("security_center_screen").assertIsDisplayed()

        composeTestRule.onNodeWithTag("sidebar_products").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("all_products_screen").assertIsDisplayed()
    }

    @Test
    fun `compact layout enforces unsaved settings prompt`() {
        composeTestRule.setContent {
            BajrangAdminTheme {
                Box(modifier = Modifier.fillMaxSize()) {
                    Phase1AdminScaffold(
                        workspace = sampleWorkspace(BusinessRole.OWNER),
                        isOnline = true,
                        isMutating = false,
                        actionMessage = null,
                        onClearMessage = {},
                        onSaveSettings = {},
                        onInviteStaff = { _, _, _, _, _, _, _, _, _ -> },
                        onUpdateRole = { _, _, _ -> },
                        onToggleDisabled = { _, _ -> },
                        onRevokeAccess = {},
                        onRevokeInvite = {},
                        onResetPassword = { _, _, _ -> },
                        onLockOperator = {},
                        onSignOut = {}
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("desktop_sidebar").assertDoesNotExist()
        composeTestRule.onNodeWithTag("bottom_nav_business_settings").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("settings_business_name_input").performScrollTo().performTextReplacement("BAJRANG FRESH")
        composeTestRule.onNodeWithTag("bottom_nav_overview").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Discard Unsaved Changes?").assertIsDisplayed()
        composeTestRule.onNodeWithText("Discard").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("phase1_dashboard").assertIsDisplayed()
    }

    @Test
    fun `read only role enforces restrictions across settings, staff, and audit logs`() {
        composeTestRule.setContent {
            BajrangAdminTheme {
                Box(modifier = Modifier.fillMaxSize()) {
                    Phase1AdminScaffold(
                        workspace = sampleWorkspace(BusinessRole.READ_ONLY),
                        isOnline = true,
                        isMutating = false,
                        actionMessage = null,
                        onClearMessage = {},
                        onSaveSettings = {},
                        onInviteStaff = { _, _, _, _, _, _, _, _, _ -> },
                        onUpdateRole = { _, _, _ -> },
                        onToggleDisabled = { _, _ -> },
                        onRevokeAccess = {},
                        onRevokeInvite = {},
                        onResetPassword = { _, _, _ -> },
                        onLockOperator = {},
                        onSignOut = {}
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("bottom_nav_business_settings").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("settings_readonly_banner").assertIsDisplayed()

        composeTestRule.onNodeWithTag("bottom_nav_staff_management").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("staff_restricted_view").assertIsDisplayed()

        composeTestRule.onNodeWithTag("bottom_nav_activity_logs").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("logs_restricted_view").assertIsDisplayed()
    }

    @Test
    fun `auth screen renders username password login and direct customer storefront without Google sign in`() {
        var submittedUser = ""
        var submittedPass = ""
        var enteredStorefront = false

        composeTestRule.setContent {
            BajrangAdminTheme {
                AuthScreen(
                    isLoading = false,
                    errorMessage = null,
                    onAdminLogin = { u, p ->
                        submittedUser = u
                        submittedPass = p
                    },
                    onEnterCustomerStorefront = { enteredStorefront = true }
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("google_sign_in_button").assertDoesNotExist()
        composeTestRule.onNodeWithTag("admin_username_input").performScrollTo().performTextInput("admin")
        composeTestRule.onNodeWithTag("admin_password_input").performScrollTo().performTextInput("admin123")
        composeTestRule.onNodeWithTag("admin_login_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        assertEquals("admin", submittedUser)
        assertEquals("admin123", submittedPass)
        assertTrue(SecurityUtils.verifyPassword(submittedPass, SecurityUtils.DEFAULT_ADMIN_PASSCODE_HASH))
        assertFalse(SecurityUtils.verifyPassword("wrongpass", SecurityUtils.DEFAULT_ADMIN_PASSCODE_HASH))

        composeTestRule.onNodeWithTag("customer_storefront_entry_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertTrue(enteredStorefront)
    }
}
