package com.example.util

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID

enum class SessionRoleMode(val wireValue: String) {
    UNAUTHENTICATED("UNAUTHENTICATED"),
    ADMIN("ADMIN"),
    CUSTOMER("CUSTOMER");

    companion object {
        fun fromWire(raw: String?): SessionRoleMode =
            entries.firstOrNull { it.wireValue == raw } ?: UNAUTHENTICATED
    }
}

data class ActiveAppSession(
    val mode: SessionRoleMode = SessionRoleMode.UNAUTHENTICATED,
    val userId: String = "",
    val username: String = "",
    val displayName: String = "",
    val email: String = "",
    val businessId: String = ""
)

object AppSessionManager {
    private const val PREFS_NAME = "bajrang_app_session_prefs"
    private const val KEY_MODE = "session_mode"
    private const val KEY_UID = "session_uid"
    private const val KEY_USERNAME = "session_username"
    private const val KEY_DISPLAY_NAME = "session_display_name"
    private const val KEY_EMAIL = "session_email"
    private const val KEY_BUSINESS_ID = "session_business_id"
    private const val KEY_DEVICE_CUSTOMER_UID = "device_customer_uid"

    private val _sessionState = MutableStateFlow(ActiveAppSession())
    val sessionState: StateFlow<ActiveAppSession> = _sessionState.asStateFlow()

    @Volatile
    private var initialized = false

    fun ensureInitialized(context: Context) {
        if (initialized) return
        synchronized(this) {
            if (initialized) return
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val mode = SessionRoleMode.fromWire(prefs.getString(KEY_MODE, null))
            val uid = prefs.getString(KEY_UID, "").orEmpty()
            val username = prefs.getString(KEY_USERNAME, "").orEmpty()
            val displayName = prefs.getString(KEY_DISPLAY_NAME, "").orEmpty()
            val email = prefs.getString(KEY_EMAIL, "").orEmpty()
            val businessId = prefs.getString(KEY_BUSINESS_ID, "").orEmpty()
            if (mode != SessionRoleMode.UNAUTHENTICATED && uid.isNotBlank()) {
                _sessionState.value = ActiveAppSession(
                    mode = mode,
                    userId = uid,
                    username = username,
                    displayName = displayName,
                    email = email,
                    businessId = businessId
                )
            }
            initialized = true
        }
    }

    fun getOrCreateCustomerUid(context: Context): String {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val existing = prefs.getString(KEY_DEVICE_CUSTOMER_UID, "").orEmpty()
        if (existing.isNotBlank()) return existing
        val generated = "cust_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        prefs.edit().putString(KEY_DEVICE_CUSTOMER_UID, generated).apply()
        return generated
    }

    fun setAdminSession(
        context: Context,
        userId: String,
        username: String,
        displayName: String,
        email: String,
        businessId: String
    ) {
        val session = ActiveAppSession(
            mode = SessionRoleMode.ADMIN,
            userId = userId,
            username = username,
            displayName = displayName,
            email = email,
            businessId = businessId
        )
        persistSession(context, session)
    }

    fun enterCustomerStorefront(context: Context, businessId: String = "") {
        val custUid = getOrCreateCustomerUid(context)
        val session = ActiveAppSession(
            mode = SessionRoleMode.CUSTOMER,
            userId = custUid,
            username = "customer",
            displayName = "Customer",
            email = "",
            businessId = businessId.ifBlank { SecurityUtils.DEFAULT_BUSINESS_ID }
        )
        persistSession(context, session)
    }

    fun updateActiveOperator(
        context: Context,
        userId: String,
        username: String,
        displayName: String,
        email: String
    ) {
        val current = _sessionState.value
        if (current.mode == SessionRoleMode.ADMIN) {
            persistSession(
                context,
                current.copy(
                    userId = userId,
                    username = username,
                    displayName = displayName,
                    email = email
                )
            )
        }
    }

    fun signOut(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .remove(KEY_MODE)
            .remove(KEY_UID)
            .remove(KEY_USERNAME)
            .remove(KEY_DISPLAY_NAME)
            .remove(KEY_EMAIL)
            .remove(KEY_BUSINESS_ID)
            .apply()
        _sessionState.value = ActiveAppSession(mode = SessionRoleMode.UNAUTHENTICATED)
        initialized = true
    }

    fun activeUidOrFallback(): String {
        val current = _sessionState.value
        return current.userId.takeIf { it.isNotBlank() } ?: SecurityUtils.DEFAULT_ADMIN_UID
    }

    fun currentSession(): ActiveAppSession = _sessionState.value

    private fun persistSession(context: Context, session: ActiveAppSession) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putString(KEY_MODE, session.mode.wireValue)
            .putString(KEY_UID, session.userId)
            .putString(KEY_USERNAME, session.username)
            .putString(KEY_DISPLAY_NAME, session.displayName)
            .putString(KEY_EMAIL, session.email)
            .putString(KEY_BUSINESS_ID, session.businessId)
            .apply()
        _sessionState.value = session
        initialized = true
    }
}
