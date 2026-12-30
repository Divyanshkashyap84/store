package com.example.data.firebase

import android.content.Context
import com.example.R
import com.example.data.model.AccountStatus
import com.example.data.model.AuditLog
import com.example.data.model.BootstrapResolution
import com.example.data.model.Business
import com.example.data.model.BusinessMembership
import com.example.data.model.BusinessRole
import com.example.data.model.BusinessSettings
import com.example.data.model.InviteStatus
import com.example.data.model.MembershipStatus
import com.example.data.model.Profile
import com.example.data.model.PublicStoreDirectoryEntry
import com.example.data.model.StaffInvite
import com.example.util.AppSessionManager
import com.example.util.AuditSanitizer
import com.example.util.SecurityUtils
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.PersistentCacheSettings
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

data class AuthenticatedOperatorSession(
    val userId: String,
    val businessId: String,
    val username: String,
    val fullName: String,
    val email: String
)

class BajrangPhase1Repository(
    private val db: FirebaseFirestore,
    private val activeUserIdProvider: () -> String = { AppSessionManager.activeUidOrFallback() }
) {
    constructor(context: Context) : this(
        createConfiguredFirestore(context)
    )

    private fun requireSignedInUid(): String {
        return activeUserIdProvider().takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Session required before accessing store records.")
    }

    private fun businessRef(businessId: String) = db.collection("businesses").document(businessId)

    suspend fun authenticateOperator(username: String, password: String): Result<AuthenticatedOperatorSession> {
        val cleanUsername = username.trim()
        if (cleanUsername.isEmpty()) {
            return Result.failure(IllegalArgumentException("Enter your admin or staff username."))
        }
        if (password.isEmpty()) {
            return Result.failure(IllegalArgumentException("Enter your password."))
        }
        return try {
            val publicStore = fetchPublicStoreDirectory("bajrang-vegetable")
            val businessId = publicStore?.businessId?.takeIf { it.isNotBlank() }
                ?: SecurityUtils.DEFAULT_BUSINESS_ID
            val bizRef = businessRef(businessId)
            val bizSnap = bizRef.get().await()

            if (!bizSnap.exists()) {
                if (!cleanUsername.equals(SecurityUtils.DEFAULT_ADMIN_USERNAME, ignoreCase = true) ||
                    !SecurityUtils.verifyPassword(password, SecurityUtils.DEFAULT_ADMIN_PASSCODE_HASH)
                ) {
                    return Result.failure(IllegalArgumentException("Invalid username or password."))
                }
                bootstrapDefaultAdminBusiness(businessId)
                return Result.success(
                    AuthenticatedOperatorSession(
                        userId = SecurityUtils.DEFAULT_ADMIN_UID,
                        businessId = businessId,
                        username = SecurityUtils.DEFAULT_ADMIN_USERNAME,
                        fullName = "Store Owner",
                        email = "admin@bajrangvegetable.local"
                    )
                )
            }

            val profileDocs = bizRef.collection("profiles").get().await().documents
            val profiles = profileDocs.mapNotNull {
                it.toObject(Profile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            val matchedProfile = profiles.firstOrNull {
                it.operatorUsername.equals(cleanUsername, ignoreCase = true)
            }

            if (matchedProfile == null) {
                if (cleanUsername.equals(SecurityUtils.DEFAULT_ADMIN_USERNAME, ignoreCase = true) &&
                    SecurityUtils.verifyPassword(password, SecurityUtils.DEFAULT_ADMIN_PASSCODE_HASH)
                ) {
                    provisionDefaultAdminInExistingBusiness(businessId)
                    return Result.success(
                        AuthenticatedOperatorSession(
                            userId = SecurityUtils.DEFAULT_ADMIN_UID,
                            businessId = businessId,
                            username = SecurityUtils.DEFAULT_ADMIN_USERNAME,
                            fullName = "Store Owner",
                            email = "admin@bajrangvegetable.local"
                        )
                    )
                }
                return Result.failure(IllegalArgumentException("Invalid username or password."))
            }

            if (!SecurityUtils.verifyPassword(password, matchedProfile.operatorPasscodeHash)) {
                return Result.failure(IllegalArgumentException("Invalid username or password."))
            }
            if (matchedProfile.accountStatusEnum == AccountStatus.DISABLED) {
                return Result.failure(IllegalStateException("This operator account is disabled. Contact the store owner."))
            }

            val memberSnap = bizRef.collection("memberships").document(matchedProfile.userId).get().await()
            val memberStatus = MembershipStatus.fromWire(memberSnap.getString("membershipStatus"))
            if (!memberSnap.exists() || memberStatus != MembershipStatus.ACTIVE) {
                return Result.failure(IllegalStateException("Operator membership is ${memberStatus.label.lowercase()}."))
            }

            Result.success(
                AuthenticatedOperatorSession(
                    userId = matchedProfile.userId,
                    businessId = businessId,
                    username = matchedProfile.operatorUsername.ifBlank { cleanUsername },
                    fullName = matchedProfile.fullName.ifBlank { cleanUsername },
                    email = matchedProfile.email
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "businesses/auth")
            Result.failure(e)
        }
    }

    private suspend fun bootstrapDefaultAdminBusiness(businessId: String) {
        val settings = BusinessSettings(businessId = businessId)
        val uid = SecurityUtils.DEFAULT_ADMIN_UID
        val bizRef = businessRef(businessId)
        val batch = db.batch()
        batch.set(
            bizRef,
            mapOf(
                "businessName" to settings.businessName,
                "legalName" to "${settings.businessName} — Fresh Vegetables & Fruits",
                "slug" to "bajrang-vegetable",
                "status" to "ACTIVE",
                "ownerUserId" to uid,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        batch.set(
            bizRef.collection("settings").document("primary"),
            mapOf(
                "businessId" to businessId,
                "businessName" to settings.businessName,
                "gujaratiBusinessName" to settings.gujaratiBusinessName,
                "invocationEn" to settings.invocationEn,
                "invocationGu" to settings.invocationGu,
                "sacredSymbol" to settings.sacredSymbol,
                "mobile" to settings.mobile,
                "whatsapp" to settings.whatsapp,
                "instagram" to settings.instagram,
                "englishAddress" to settings.englishAddress,
                "gujaratiAddress" to settings.gujaratiAddress,
                "logoUrl" to settings.logoUrl,
                "timezone" to settings.timezone,
                "preferredLanguage" to settings.preferredLanguage,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        batch.set(
            bizRef.collection("profiles").document(uid),
            mapOf(
                "userId" to uid,
                "businessId" to businessId,
                "fullName" to "Store Owner",
                "email" to "admin@bajrangvegetable.local",
                "mobileNumber" to settings.mobile,
                "avatarUrl" to "",
                "accountStatus" to AccountStatus.ACTIVE.wireValue,
                "operatorUsername" to SecurityUtils.DEFAULT_ADMIN_USERNAME,
                "operatorPasscodeHash" to SecurityUtils.DEFAULT_ADMIN_PASSCODE_HASH,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        batch.set(
            bizRef.collection("memberships").document(uid),
            mapOf(
                "businessId" to businessId,
                "userId" to uid,
                "role" to BusinessRole.OWNER.wireValue,
                "permissionOverrides" to emptyMap<String, Boolean>(),
                "membershipStatus" to MembershipStatus.ACTIVE.wireValue,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        batch.set(
            db.collection("userDirectory").document(uid),
            mapOf(
                "userId" to uid,
                "businessId" to businessId,
                "email" to "admin@bajrangvegetable.local",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        val logId = "log_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        batch.set(
            bizRef.collection("auditLogs").document(logId),
            mapOf(
                "businessId" to businessId,
                "actorUserId" to uid,
                "actorName" to "Store Owner",
                "actorRole" to BusinessRole.OWNER.wireValue,
                "action" to "BUSINESS_INITIALIZED",
                "entityType" to "BUSINESS",
                "entityId" to businessId,
                "previousValues" to emptyMap<String, String>(),
                "newValues" to AuditSanitizer.sanitizeMap(
                    mapOf(
                        "businessName" to settings.businessName,
                        "timezone" to settings.timezone,
                        "ownerUsername" to SecurityUtils.DEFAULT_ADMIN_USERNAME
                    )
                ),
                "createdAt" to FieldValue.serverTimestamp()
            )
        )
        batch.set(
            db.collection("publicStore").document("bajrang-vegetable"),
            publicStoreMap(businessId, settings)
        )
        batch.commit().await()
    }

    private suspend fun provisionDefaultAdminInExistingBusiness(businessId: String) {
        val uid = SecurityUtils.DEFAULT_ADMIN_UID
        val bizRef = businessRef(businessId)
        val settingsSnap = bizRef.collection("settings").document("primary").get().await()
        val batch = db.batch()
        if (!settingsSnap.exists()) {
            val defaults = BusinessSettings(businessId = businessId)
            batch.set(
                bizRef.collection("settings").document("primary"),
                mapOf(
                    "businessId" to businessId,
                    "businessName" to defaults.businessName,
                    "gujaratiBusinessName" to defaults.gujaratiBusinessName,
                    "invocationEn" to defaults.invocationEn,
                    "invocationGu" to defaults.invocationGu,
                    "sacredSymbol" to defaults.sacredSymbol,
                    "mobile" to defaults.mobile,
                    "whatsapp" to defaults.whatsapp,
                    "instagram" to defaults.instagram,
                    "englishAddress" to defaults.englishAddress,
                    "gujaratiAddress" to defaults.gujaratiAddress,
                    "logoUrl" to defaults.logoUrl,
                    "timezone" to defaults.timezone,
                    "preferredLanguage" to defaults.preferredLanguage,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        }
        batch.set(
            bizRef.collection("profiles").document(uid),
            mapOf(
                "userId" to uid,
                "businessId" to businessId,
                "fullName" to "Store Owner",
                "email" to "admin@bajrangvegetable.local",
                "mobileNumber" to "9408802999",
                "avatarUrl" to "",
                "accountStatus" to AccountStatus.ACTIVE.wireValue,
                "operatorUsername" to SecurityUtils.DEFAULT_ADMIN_USERNAME,
                "operatorPasscodeHash" to SecurityUtils.DEFAULT_ADMIN_PASSCODE_HASH,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        batch.set(
            bizRef.collection("memberships").document(uid),
            mapOf(
                "businessId" to businessId,
                "userId" to uid,
                "role" to BusinessRole.OWNER.wireValue,
                "permissionOverrides" to emptyMap<String, Boolean>(),
                "membershipStatus" to MembershipStatus.ACTIVE.wireValue,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        batch.set(
            db.collection("userDirectory").document(uid),
            mapOf(
                "userId" to uid,
                "businessId" to businessId,
                "email" to "admin@bajrangvegetable.local",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        val logId = "log_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        batch.set(
            bizRef.collection("auditLogs").document(logId),
            mapOf(
                "businessId" to businessId,
                "actorUserId" to uid,
                "actorName" to "Store Owner",
                "actorRole" to BusinessRole.OWNER.wireValue,
                "action" to "ADMIN_OPERATOR_PROVISIONED",
                "entityType" to "MEMBERSHIP",
                "entityId" to uid,
                "previousValues" to emptyMap<String, String>(),
                "newValues" to AuditSanitizer.sanitizeMap(
                    mapOf("username" to SecurityUtils.DEFAULT_ADMIN_USERNAME)
                ),
                "createdAt" to FieldValue.serverTimestamp()
            )
        )
        batch.commit().await()
    }

    suspend fun resolveCustomerBootstrap(): BootstrapResolution {
        val publicStore = fetchPublicStoreDirectory("bajrang-vegetable")
        if (publicStore != null && publicStore.businessId.isNotBlank()) {
            return BootstrapResolution.CustomerStorefront(publicStore)
        }
        return BootstrapResolution.CustomerStorefront(
            PublicStoreDirectoryEntry(
                id = "bajrang-vegetable",
                businessId = SecurityUtils.DEFAULT_BUSINESS_ID,
                storeSlug = "bajrang-vegetable",
                businessName = "BAJRANG VEGETABLE",
                gujaratiBusinessName = "બજરંગ વેજીટેબલ"
            )
        )
    }

    suspend fun resolveBootstrap(
        uid: String,
        rawEmail: String? = null,
        businessIdHint: String? = null
    ): BootstrapResolution {
        val resolvedBusinessId = businessIdHint?.takeIf { it.isNotBlank() } ?: run {
            val dirSnap = db.collection("userDirectory").document(uid).get().await()
            val dirBizId = dirSnap.getString("businessId").orEmpty()
            if (dirBizId.isNotBlank()) {
                dirBizId
            } else {
                fetchPublicStoreDirectory("bajrang-vegetable")?.businessId.orEmpty()
            }
        }

        if (resolvedBusinessId.isNotBlank()) {
            val memberSnap = businessRef(resolvedBusinessId).collection("memberships").document(uid).get().await()
            val profileSnap = businessRef(resolvedBusinessId).collection("profiles").document(uid).get().await()
            val memberStatus = MembershipStatus.fromWire(memberSnap.getString("membershipStatus"))
            val accountStatus = AccountStatus.fromWire(profileSnap.getString("accountStatus"))
            return when {
                !memberSnap.exists() -> BootstrapResolution.AccessBlocked(
                    reason = "Access Not Provisioned",
                    detail = "No active business membership was found for your operator account."
                )
                memberStatus != MembershipStatus.ACTIVE -> BootstrapResolution.AccessBlocked(
                    reason = "Membership ${memberStatus.label}",
                    detail = "Your access to this business has been ${memberStatus.label.lowercase()} by the owner."
                )
                profileSnap.exists() && accountStatus == AccountStatus.DISABLED -> BootstrapResolution.AccessBlocked(
                    reason = "Account Disabled",
                    detail = "Your administrator account is currently disabled. Contact the business owner."
                )
                else -> BootstrapResolution.Ready(resolvedBusinessId)
            }
        }

        val emailLower = rawEmail?.trim()?.lowercase().orEmpty()
        if (emailLower.isNotBlank()) {
            val invitesSnap = db.collection("pendingInvites")
                .whereEqualTo("email", emailLower)
                .get()
                .await()
            val pending = invitesSnap.documents.mapNotNull { doc ->
                doc.toObject(StaffInvite::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }.filter { it.inviteStatusEnum == InviteStatus.PENDING }
            if (pending.isNotEmpty()) {
                return BootstrapResolution.PendingInvitesAvailable(pending)
            }
        }

        val publicStore = fetchPublicStoreDirectory("bajrang-vegetable")
        if (publicStore != null && publicStore.businessId.isNotBlank()) {
            return BootstrapResolution.CustomerStorefront(publicStore)
        }

        return BootstrapResolution.NeedsOnboardingOrInviteCheck
    }

    suspend fun fetchPublicStoreDirectory(slug: String = "bajrang-vegetable"): PublicStoreDirectoryEntry? {
        return try {
            val snap = db.collection("publicStore").document(slug).get().await()
            if (snap.exists()) {
                snap.toObject(PublicStoreDirectoryEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            } else {
                null
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    suspend fun ensurePublicStoreDirectory(businessId: String, settings: BusinessSettings) {
        try {
            val ref = db.collection("publicStore").document("bajrang-vegetable")
            val existing = ref.get().await()
            val needsSync = !existing.exists() ||
                existing.getString("businessId").isNullOrBlank() ||
                existing.getString("gujaratiBusinessName") != settings.gujaratiBusinessName.trim() ||
                existing.getString("invocationEn").isNullOrBlank() ||
                existing.getString("invocationGu").isNullOrBlank() ||
                existing.getString("sacredSymbol").isNullOrBlank() ||
                existing.getString("whatsapp") != settings.whatsapp.trim() ||
                existing.getString("instagram") != settings.instagram.trim() ||
                existing.getString("englishAddress") != settings.englishAddress.trim() ||
                existing.getString("gujaratiAddress") != settings.gujaratiAddress.trim()
            if (needsSync) {
                ref.set(publicStoreMap(businessId, settings)).await()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Non-blocking fallback
        }
    }

    private fun publicStoreMap(businessId: String, settings: BusinessSettings): Map<String, Any> = mapOf(
        "businessId" to businessId,
        "storeSlug" to "bajrang-vegetable",
        "businessName" to settings.businessName.ifBlank { "BAJRANG VEGETABLE" }.trim().take(100),
        "gujaratiBusinessName" to settings.gujaratiBusinessName.ifBlank { "બજરંગ વેજીટેબલ" }.trim().take(120),
        "invocationEn" to settings.invocationEn.ifBlank { "|| Shree Ganeshay Namah ||" }.trim().take(80),
        "invocationGu" to settings.invocationGu.ifBlank { "।। શ્રી ગણેશાય નમઃ ।।" }.trim().take(80),
        "sacredSymbol" to settings.sacredSymbol.ifBlank { "|| 卐 ||" }.trim().take(32),
        "mobile" to settings.mobile.ifBlank { "9408802999" }.trim().take(20),
        "whatsapp" to settings.whatsapp.ifBlank { "9408805666" }.trim().take(20),
        "instagram" to settings.instagram.ifBlank { "@bajrangvegetable" }.trim().take(60),
        "englishAddress" to settings.englishAddress.ifBlank {
            "22-23, Swaminarayan Park, Narayan Chowk, Opp. Karnawati Meghamall, Vastral, Ahmedabad."
        }.trim().take(300),
        "gujaratiAddress" to settings.gujaratiAddress.ifBlank {
            "૨૨-૨૩, સ્વામિનારાયણ પાર્ક, નારાયણ ચોક, કર્ણાવતી મેગામોલની સામે, વસ્ત્રાલ, અમદાવાદ."
        }.trim().take(300),
        "logoUrl" to settings.logoUrl.take(350000),
        "timezone" to settings.timezone.trim().ifBlank { "Asia/Kolkata" }.take(60),
        "status" to "ACTIVE",
        "updatedAt" to FieldValue.serverTimestamp()
    )

    fun observeBusiness(businessId: String): Flow<Business?> = flow {
        requireSignedInUid()
        val ref = businessRef(businessId)
        emitAll(
            ref.snapshots()
                .map { it.toObject(Business::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error -> unwrapFirestoreFlowError(error, OperationType.GET, ref.path) }
        )
    }

    fun observeBusinessSettings(businessId: String): Flow<BusinessSettings?> = flow {
        requireSignedInUid()
        val ref = businessRef(businessId).collection("settings").document("primary")
        emitAll(
            ref.snapshots()
                .map { it.toObject(BusinessSettings::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error -> unwrapFirestoreFlowError(error, OperationType.GET, ref.path) }
        )
    }

    fun observeProfiles(businessId: String): Flow<List<Profile>> = observeCollection(
        path = "businesses/$businessId/profiles",
        query = businessRef(businessId).collection("profiles")
    ) { docs ->
        docs.mapNotNull { it.toObject(Profile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .sortedBy { it.fullName.lowercase() }
    }

    fun observeMemberships(businessId: String): Flow<List<BusinessMembership>> = observeCollection(
        path = "businesses/$businessId/memberships",
        query = businessRef(businessId).collection("memberships")
    ) { docs ->
        docs.mapNotNull { it.toObject(BusinessMembership::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .sortedBy { it.roleEnum.ordinal }
    }

    fun observeOwnerInvites(ownerUid: String): Flow<List<StaffInvite>> = observeCollection(
        path = "pendingInvites",
        query = db.collection("pendingInvites").whereEqualTo("invitedByUserId", ownerUid)
    ) { docs ->
        docs.mapNotNull { it.toObject(StaffInvite::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .sortedByDescending { it.createdAt?.seconds ?: 0L }
    }

    fun observeAuditLogs(businessId: String): Flow<List<AuditLog>> = observeCollection(
        path = "businesses/$businessId/auditLogs",
        query = businessRef(businessId).collection("auditLogs")
    ) { docs ->
        docs.mapNotNull { it.toObject(AuditLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .sortedByDescending { it.createdAt?.seconds ?: 0L }
    }

    private fun <T> observeCollection(
        path: String,
        query: Query,
        mapper: (List<DocumentSnapshot>) -> List<T>
    ): Flow<List<T>> = flow {
        requireSignedInUid()
        emitAll(
            query.snapshots()
                .map { snapshot -> mapper(snapshot.documents) }
                .catch { error -> unwrapFirestoreFlowError(error, OperationType.LIST, path) }
        )
    }

    private fun unwrapFirestoreFlowError(
        error: Throwable,
        operationType: OperationType,
        path: String
    ): Nothing {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val toLog = firestoreError ?: (error as? Exception)
        if (toLog != null && activeUserIdProvider().isNotBlank()) {
            handleFirestoreError(toLog, operationType, path)
        }
        throw error
    }

    suspend fun initializeBusinessAsOwner(
        uid: String,
        email: String,
        ownerFullName: String,
        ownerMobile: String,
        operatorUsername: String,
        operatorPassword: String,
        settings: BusinessSettings
    ): Result<String> {
        val businessId = "biz_$uid"
        val path = "businesses/$businessId"
        return try {
            val currentUid = requireSignedInUid()
            check(currentUid == uid) { "Authenticated user mismatch." }
            val trimmedName = ownerFullName.trim().take(80)
            val trimmedUser = operatorUsername.trim().take(40)
            require(trimmedName.isNotEmpty()) { "Owner name is required." }
            require(trimmedUser.length >= 3) { "Username must be at least 3 characters." }

            val passwordHash = SecurityUtils.hashPassword(operatorPassword)
            val normalizedEmail = email.trim().lowercase().ifBlank { "$trimmedUser@local.bajrangvegetable" }
            val bizRef = businessRef(businessId)
            val batch = db.batch()

            batch.set(
                bizRef,
                mapOf(
                    "businessName" to settings.businessName.trim().take(100),
                    "legalName" to "${settings.businessName.trim()} — Fresh Vegetables & Fruits".take(120),
                    "slug" to "bajrang-vegetable",
                    "status" to "ACTIVE",
                    "ownerUserId" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                bizRef.collection("settings").document("primary"),
                mapOf(
                    "businessId" to businessId,
                    "businessName" to settings.businessName.trim().take(100),
                    "gujaratiBusinessName" to settings.gujaratiBusinessName.trim().take(120),
                    "invocationEn" to settings.invocationEn.ifBlank { "|| Shree Ganeshay Namah ||" }.trim().take(80),
                    "invocationGu" to settings.invocationGu.ifBlank { "।। શ્રી ગણેશાય નમઃ ।।" }.trim().take(80),
                    "sacredSymbol" to settings.sacredSymbol.ifBlank { "|| 卐 ||" }.trim().take(32),
                    "mobile" to settings.mobile.trim().take(20),
                    "whatsapp" to settings.whatsapp.trim().take(20),
                    "instagram" to settings.instagram.trim().take(60),
                    "englishAddress" to settings.englishAddress.trim().take(300),
                    "gujaratiAddress" to settings.gujaratiAddress.trim().take(300),
                    "logoUrl" to settings.logoUrl.take(350000),
                    "timezone" to settings.timezone.trim().ifBlank { "Asia/Kolkata" }.take(60),
                    "preferredLanguage" to settings.preferredLanguage,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                bizRef.collection("profiles").document(uid),
                mapOf(
                    "userId" to uid,
                    "businessId" to businessId,
                    "fullName" to trimmedName,
                    "email" to normalizedEmail,
                    "mobileNumber" to ownerMobile.trim().take(20),
                    "avatarUrl" to "",
                    "accountStatus" to AccountStatus.ACTIVE.wireValue,
                    "operatorUsername" to trimmedUser,
                    "operatorPasscodeHash" to passwordHash,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                bizRef.collection("memberships").document(uid),
                mapOf(
                    "businessId" to businessId,
                    "userId" to uid,
                    "role" to BusinessRole.OWNER.wireValue,
                    "permissionOverrides" to emptyMap<String, Boolean>(),
                    "membershipStatus" to MembershipStatus.ACTIVE.wireValue,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                db.collection("userDirectory").document(uid),
                mapOf(
                    "userId" to uid,
                    "businessId" to businessId,
                    "email" to normalizedEmail,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            val logId = "log_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            batch.set(
                bizRef.collection("auditLogs").document(logId),
                mapOf(
                    "businessId" to businessId,
                    "actorUserId" to uid,
                    "actorName" to trimmedName,
                    "actorRole" to BusinessRole.OWNER.wireValue,
                    "action" to "BUSINESS_INITIALIZED",
                    "entityType" to "BUSINESS",
                    "entityId" to businessId,
                    "previousValues" to emptyMap<String, String>(),
                    "newValues" to AuditSanitizer.sanitizeMap(
                        mapOf(
                            "businessName" to settings.businessName,
                            "timezone" to settings.timezone,
                            "ownerUsername" to trimmedUser
                        )
                    ),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                db.collection("publicStore").document("bajrang-vegetable"),
                publicStoreMap(businessId, settings)
            )
            batch.commit().await()
            Result.success(businessId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun claimStaffInvite(
        uid: String,
        email: String,
        invite: StaffInvite
    ): Result<String> {
        val path = "pendingInvites/${invite.id}"
        return try {
            val currentUid = requireSignedInUid()
            check(currentUid == uid) { "Authenticated user mismatch." }
            val normalizedEmail = email.trim().lowercase()
            require(normalizedEmail == invite.email.trim().lowercase()) {
                "Signed-in email does not match this staff invitation."
            }

            val bizRef = businessRef(invite.businessId)
            val batch = db.batch()
            batch.update(
                db.collection("pendingInvites").document(invite.id),
                mapOf(
                    "inviteStatus" to InviteStatus.CLAIMED.wireValue,
                    "claimedByUserId" to uid,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                bizRef.collection("profiles").document(uid),
                mapOf(
                    "userId" to uid,
                    "businessId" to invite.businessId,
                    "fullName" to invite.fullName.trim().take(80),
                    "email" to normalizedEmail,
                    "mobileNumber" to invite.mobileNumber.trim().take(20),
                    "avatarUrl" to "",
                    "accountStatus" to AccountStatus.ACTIVE.wireValue,
                    "operatorUsername" to invite.operatorUsername.trim().take(40),
                    "operatorPasscodeHash" to invite.operatorPasscodeHash,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                bizRef.collection("memberships").document(uid),
                mapOf(
                    "businessId" to invite.businessId,
                    "userId" to uid,
                    "role" to invite.role,
                    "permissionOverrides" to invite.permissionOverrides,
                    "membershipStatus" to MembershipStatus.ACTIVE.wireValue,
                    "inviteId" to invite.id,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                db.collection("userDirectory").document(uid),
                mapOf(
                    "userId" to uid,
                    "businessId" to invite.businessId,
                    "email" to normalizedEmail,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            val logId = "log_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            batch.set(
                bizRef.collection("auditLogs").document(logId),
                mapOf(
                    "businessId" to invite.businessId,
                    "actorUserId" to uid,
                    "actorName" to invite.fullName.trim().take(80),
                    "actorRole" to invite.role,
                    "action" to "STAFF_INVITE_CLAIMED",
                    "entityType" to "MEMBERSHIP",
                    "entityId" to uid,
                    "previousValues" to mapOf("inviteStatus" to InviteStatus.PENDING.wireValue),
                    "newValues" to AuditSanitizer.sanitizeMap(
                        mapOf(
                            "role" to invite.role,
                            "email" to normalizedEmail
                        )
                    ),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(invite.businessId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateBusinessSettings(
        businessId: String,
        previous: BusinessSettings,
        updated: BusinessSettings,
        actorProfile: Profile,
        actorRole: BusinessRole
    ): Result<Unit> {
        val path = "businesses/$businessId/settings/primary"
        return try {
            val uid = requireSignedInUid()
            val bizRef = businessRef(businessId)
            val batch = db.batch()
            batch.update(
                bizRef.collection("settings").document("primary"),
                mapOf(
                    "businessName" to updated.businessName.trim().take(100),
                    "gujaratiBusinessName" to updated.gujaratiBusinessName.trim().take(120),
                    "invocationEn" to updated.invocationEn.ifBlank { "|| Shree Ganeshay Namah ||" }.trim().take(80),
                    "invocationGu" to updated.invocationGu.ifBlank { "।। શ્રી ગણેશાય નમઃ ।।" }.trim().take(80),
                    "sacredSymbol" to updated.sacredSymbol.ifBlank { "|| 卐 ||" }.trim().take(32),
                    "mobile" to updated.mobile.trim().take(20),
                    "whatsapp" to updated.whatsapp.trim().take(20),
                    "instagram" to updated.instagram.trim().take(60),
                    "englishAddress" to updated.englishAddress.trim().take(300),
                    "gujaratiAddress" to updated.gujaratiAddress.trim().take(300),
                    "logoUrl" to updated.logoUrl.take(350000),
                    "timezone" to updated.timezone.trim().ifBlank { "Asia/Kolkata" }.take(60),
                    "preferredLanguage" to updated.preferredLanguage,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            if (previous.businessName.trim() != updated.businessName.trim()) {
                batch.update(
                    bizRef,
                    mapOf(
                        "businessName" to updated.businessName.trim().take(100),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            val logId = "log_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            batch.set(
                bizRef.collection("auditLogs").document(logId),
                mapOf(
                    "businessId" to businessId,
                    "actorUserId" to uid,
                    "actorName" to actorProfile.fullName.ifBlank { actorProfile.operatorUsername }.take(80),
                    "actorRole" to actorRole.wireValue,
                    "action" to "BUSINESS_PROFILE_UPDATED",
                    "entityType" to "BUSINESS_SETTINGS",
                    "entityId" to "primary",
                    "previousValues" to AuditSanitizer.sanitizeMap(
                        mapOf(
                            "businessName" to previous.businessName,
                            "mobile" to previous.mobile,
                            "whatsapp" to previous.whatsapp,
                            "instagram" to previous.instagram
                        )
                    ),
                    "newValues" to AuditSanitizer.sanitizeMap(
                        mapOf(
                            "businessName" to updated.businessName,
                            "mobile" to updated.mobile,
                            "whatsapp" to updated.whatsapp,
                            "instagram" to updated.instagram,
                            "logoUrl" to updated.logoUrl
                        )
                    ),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                db.collection("publicStore").document("bajrang-vegetable"),
                publicStoreMap(businessId, updated)
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun inviteStaffMember(
        businessId: String,
        businessName: String,
        fullName: String,
        email: String,
        mobileNumber: String,
        role: BusinessRole,
        permissionOverrides: Map<String, Boolean>,
        operatorUsername: String,
        operatorPassword: String,
        actorProfile: Profile,
        actorRole: BusinessRole
    ): Result<Unit> {
        val inviteId = "inv_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val path = "pendingInvites/$inviteId"
        return try {
            val uid = requireSignedInUid()
            val normalizedEmail = email.trim().lowercase()
            val passcodeHash = SecurityUtils.hashPassword(operatorPassword)
            val bizRef = businessRef(businessId)
            val batch = db.batch()
            batch.set(
                db.collection("pendingInvites").document(inviteId),
                mapOf(
                    "businessId" to businessId,
                    "businessName" to businessName.trim().take(100),
                    "email" to normalizedEmail,
                    "fullName" to fullName.trim().take(80),
                    "mobileNumber" to mobileNumber.trim().take(20),
                    "role" to role.wireValue,
                    "permissionOverrides" to permissionOverrides,
                    "inviteStatus" to InviteStatus.PENDING.wireValue,
                    "invitedByUserId" to uid,
                    "operatorUsername" to operatorUsername.trim().take(40),
                    "operatorPasscodeHash" to passcodeHash,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            val logId = "log_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            batch.set(
                bizRef.collection("auditLogs").document(logId),
                mapOf(
                    "businessId" to businessId,
                    "actorUserId" to uid,
                    "actorName" to actorProfile.fullName.ifBlank { actorProfile.operatorUsername }.take(80),
                    "actorRole" to actorRole.wireValue,
                    "action" to "STAFF_INVITED",
                    "entityType" to "STAFF_INVITE",
                    "entityId" to inviteId,
                    "previousValues" to emptyMap<String, String>(),
                    "newValues" to AuditSanitizer.sanitizeMap(
                        mapOf(
                            "fullName" to fullName.trim(),
                            "email" to normalizedEmail,
                            "role" to role.wireValue
                        )
                    ),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun provisionLocalCounterStaff(
        businessId: String,
        fullName: String,
        email: String,
        mobileNumber: String,
        role: BusinessRole,
        permissionOverrides: Map<String, Boolean>,
        operatorUsername: String,
        operatorPassword: String,
        actorProfile: Profile,
        actorRole: BusinessRole
    ): Result<Unit> {
        require(role != BusinessRole.OWNER) { "Additional counter operator profiles cannot assume OWNER role locally." }
        val staffUid = "staff_${UUID.randomUUID().toString().replace("-", "").take(14)}"
        val path = "businesses/$businessId/memberships/$staffUid"
        return try {
            val uid = requireSignedInUid()
            val passwordHash = SecurityUtils.hashPassword(operatorPassword)
            val bizRef = businessRef(businessId)
            val batch = db.batch()
            batch.set(
                bizRef.collection("profiles").document(staffUid),
                mapOf(
                    "userId" to staffUid,
                    "businessId" to businessId,
                    "fullName" to fullName.trim().take(80),
                    "email" to email.trim().lowercase().take(150),
                    "mobileNumber" to mobileNumber.trim().take(20),
                    "avatarUrl" to "",
                    "accountStatus" to AccountStatus.ACTIVE.wireValue,
                    "operatorUsername" to operatorUsername.trim().take(40),
                    "operatorPasscodeHash" to passwordHash,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                bizRef.collection("memberships").document(staffUid),
                mapOf(
                    "businessId" to businessId,
                    "userId" to staffUid,
                    "role" to role.wireValue,
                    "permissionOverrides" to permissionOverrides,
                    "membershipStatus" to MembershipStatus.ACTIVE.wireValue,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            val logId = "log_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            batch.set(
                bizRef.collection("auditLogs").document(logId),
                mapOf(
                    "businessId" to businessId,
                    "actorUserId" to uid,
                    "actorName" to actorProfile.fullName.ifBlank { actorProfile.operatorUsername }.take(80),
                    "actorRole" to actorRole.wireValue,
                    "action" to "STAFF_PROVISIONED_ON_DEVICE",
                    "entityType" to "MEMBERSHIP",
                    "entityId" to staffUid,
                    "previousValues" to emptyMap<String, String>(),
                    "newValues" to AuditSanitizer.sanitizeMap(
                        mapOf(
                            "fullName" to fullName.trim(),
                            "role" to role.wireValue,
                            "username" to operatorUsername.trim()
                        )
                    ),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateStaffRoleAndOverrides(
        businessId: String,
        targetProfile: Profile,
        targetMembership: BusinessMembership,
        newRole: BusinessRole,
        newOverrides: Map<String, Boolean>,
        actorProfile: Profile,
        actorRole: BusinessRole
    ): Result<Unit> {
        val path = "businesses/$businessId/memberships/${targetMembership.userId}"
        return try {
            val uid = requireSignedInUid()
            val bizRef = businessRef(businessId)
            val batch = db.batch()
            batch.update(
                bizRef.collection("memberships").document(targetMembership.userId),
                mapOf(
                    "role" to newRole.wireValue,
                    "permissionOverrides" to newOverrides,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            val logId = "log_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            batch.set(
                bizRef.collection("auditLogs").document(logId),
                mapOf(
                    "businessId" to businessId,
                    "actorUserId" to uid,
                    "actorName" to actorProfile.fullName.ifBlank { actorProfile.operatorUsername }.take(80),
                    "actorRole" to actorRole.wireValue,
                    "action" to "ROLE_PERMISSIONS_MODIFIED",
                    "entityType" to "MEMBERSHIP",
                    "entityId" to targetMembership.userId,
                    "previousValues" to mapOf(
                        "role" to targetMembership.role,
                        "overridesCount" to targetMembership.permissionOverrides.size.toString()
                    ),
                    "newValues" to mapOf(
                        "staffName" to targetProfile.fullName.take(60),
                        "role" to newRole.wireValue,
                        "overridesCount" to newOverrides.size.toString()
                    ),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateStaffAccountStatus(
        businessId: String,
        targetProfile: Profile,
        targetMembership: BusinessMembership,
        disable: Boolean,
        actorProfile: Profile,
        actorRole: BusinessRole
    ): Result<Unit> {
        val path = "businesses/$businessId/profiles/${targetProfile.userId}"
        return try {
            val uid = requireSignedInUid()
            val newAccountStatus = if (disable) AccountStatus.DISABLED else AccountStatus.ACTIVE
            val newMembershipStatus = if (disable) MembershipStatus.SUSPENDED else MembershipStatus.ACTIVE
            val bizRef = businessRef(businessId)
            val batch = db.batch()
            batch.update(
                bizRef.collection("profiles").document(targetProfile.userId),
                mapOf(
                    "accountStatus" to newAccountStatus.wireValue,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                bizRef.collection("memberships").document(targetMembership.userId),
                mapOf(
                    "membershipStatus" to newMembershipStatus.wireValue,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            val logId = "log_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            batch.set(
                bizRef.collection("auditLogs").document(logId),
                mapOf(
                    "businessId" to businessId,
                    "actorUserId" to uid,
                    "actorName" to actorProfile.fullName.ifBlank { actorProfile.operatorUsername }.take(80),
                    "actorRole" to actorRole.wireValue,
                    "action" to if (disable) "STAFF_ACCOUNT_DISABLED" else "STAFF_ACCOUNT_REACTIVATED",
                    "entityType" to "PROFILE",
                    "entityId" to targetProfile.userId,
                    "previousValues" to mapOf(
                        "accountStatus" to targetProfile.accountStatus,
                        "membershipStatus" to targetMembership.membershipStatus
                    ),
                    "newValues" to mapOf(
                        "staffName" to targetProfile.fullName.take(60),
                        "accountStatus" to newAccountStatus.wireValue,
                        "membershipStatus" to newMembershipStatus.wireValue
                    ),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun revokeStaffMembership(
        businessId: String,
        targetProfile: Profile,
        targetMembership: BusinessMembership,
        actorProfile: Profile,
        actorRole: BusinessRole
    ): Result<Unit> {
        val path = "businesses/$businessId/memberships/${targetMembership.userId}"
        return try {
            val uid = requireSignedInUid()
            val bizRef = businessRef(businessId)
            val batch = db.batch()
            batch.update(
                bizRef.collection("profiles").document(targetProfile.userId),
                mapOf(
                    "accountStatus" to AccountStatus.DISABLED.wireValue,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                bizRef.collection("memberships").document(targetMembership.userId),
                mapOf(
                    "membershipStatus" to MembershipStatus.REVOKED.wireValue,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            val logId = "log_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            batch.set(
                bizRef.collection("auditLogs").document(logId),
                mapOf(
                    "businessId" to businessId,
                    "actorUserId" to uid,
                    "actorName" to actorProfile.fullName.ifBlank { actorProfile.operatorUsername }.take(80),
                    "actorRole" to actorRole.wireValue,
                    "action" to "STAFF_ACCESS_REVOKED",
                    "entityType" to "MEMBERSHIP",
                    "entityId" to targetMembership.userId,
                    "previousValues" to mapOf("membershipStatus" to targetMembership.membershipStatus),
                    "newValues" to mapOf(
                        "staffName" to targetProfile.fullName.take(60),
                        "membershipStatus" to MembershipStatus.REVOKED.wireValue
                    ),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun revokeInvite(
        businessId: String,
        invite: StaffInvite,
        actorProfile: Profile,
        actorRole: BusinessRole
    ): Result<Unit> {
        val path = "pendingInvites/${invite.id}"
        return try {
            val uid = requireSignedInUid()
            val bizRef = businessRef(businessId)
            val batch = db.batch()
            batch.update(
                db.collection("pendingInvites").document(invite.id),
                mapOf(
                    "inviteStatus" to InviteStatus.REVOKED.wireValue,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            val logId = "log_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            batch.set(
                bizRef.collection("auditLogs").document(logId),
                mapOf(
                    "businessId" to businessId,
                    "actorUserId" to uid,
                    "actorName" to actorProfile.fullName.ifBlank { actorProfile.operatorUsername }.take(80),
                    "actorRole" to actorRole.wireValue,
                    "action" to "STAFF_INVITE_REVOKED",
                    "entityType" to "STAFF_INVITE",
                    "entityId" to invite.id,
                    "previousValues" to mapOf("inviteStatus" to invite.inviteStatus),
                    "newValues" to mapOf("inviteStatus" to InviteStatus.REVOKED.wireValue),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun resetOperatorPassword(
        businessId: String,
        targetProfile: Profile,
        newPassword: String,
        actorProfile: Profile,
        actorRole: BusinessRole
    ): Result<Unit> {
        val path = "businesses/$businessId/profiles/${targetProfile.userId}"
        return try {
            val uid = requireSignedInUid()
            val passwordHash = SecurityUtils.hashPassword(newPassword)
            val bizRef = businessRef(businessId)
            val batch = db.batch()
            batch.update(
                bizRef.collection("profiles").document(targetProfile.userId),
                mapOf(
                    "operatorPasscodeHash" to passwordHash,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            if (actorRole == BusinessRole.OWNER) {
                val logId = "log_${UUID.randomUUID().toString().replace("-", "").take(16)}"
                batch.set(
                    bizRef.collection("auditLogs").document(logId),
                    mapOf(
                        "businessId" to businessId,
                        "actorUserId" to uid,
                        "actorName" to actorProfile.fullName.ifBlank { actorProfile.operatorUsername }.take(80),
                        "actorRole" to actorRole.wireValue,
                        "action" to "OPERATOR_PASSWORD_RESET",
                        "entityType" to "SECURITY",
                        "entityId" to targetProfile.userId,
                        "previousValues" to mapOf("credential" to "[REDACTED]"),
                        "newValues" to mapOf(
                            "targetUser" to targetProfile.fullName.take(60),
                            "credential" to "[REDACTED]"
                        ),
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    companion object {
        @Volatile
        private var cachedFirestore: FirebaseFirestore? = null

        @Synchronized
        fun createConfiguredFirestore(context: Context): FirebaseFirestore {
            cachedFirestore?.let { return it }
            val appContext = context.applicationContext
            val databaseId = appContext.getString(R.string.firestore_database_id)
            val firestore = FirebaseFirestore.getInstance(databaseId)
            try {
                firestore.firestoreSettings = FirebaseFirestoreSettings.Builder()
                    .setLocalCacheSettings(PersistentCacheSettings.newBuilder().build())
                    .build()
            } catch (_: IllegalStateException) {
                // Settings already applied on existing singleton instance
            }
            cachedFirestore = firestore
            return firestore
        }
    }
}
