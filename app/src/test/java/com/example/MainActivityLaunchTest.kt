package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.example.util.AppSessionManager
import com.example.util.SecurityUtils
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w420dp-h900dp")
class MainActivityLaunchTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Before
    fun resetSession() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        AppSessionManager.signOut(context)
    }

    @After
    fun cleanupSession() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        AppSessionManager.signOut(context)
    }

    @Test
    fun `main activity cold starts to auth screen and enters storefront cleanly`() {
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("admin_username_input").assertIsDisplayed()
        composeRule.onNodeWithTag("admin_password_input").assertIsDisplayed()
        composeRule.onNodeWithTag("admin_login_button").assertIsDisplayed()
        composeRule.onNodeWithTag("customer_storefront_entry_button").performScrollTo().performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("storefront_root").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("storefront_root").assertIsDisplayed()
    }

    @Test
    fun `main activity handles persisted admin session without crashing`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        AppSessionManager.setAdminSession(
            context = context,
            userId = SecurityUtils.DEFAULT_ADMIN_UID,
            username = SecurityUtils.DEFAULT_ADMIN_USERNAME,
            displayName = "Store Owner",
            email = "admin@bajrangvegetable.local",
            businessId = SecurityUtils.DEFAULT_BUSINESS_ID
        )
        composeRule.waitForIdle()
        // Should not show auth screen once admin session is active
        composeRule.onNodeWithTag("admin_login_button").assertDoesNotExist()
    }
}
