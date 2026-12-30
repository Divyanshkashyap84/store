package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firebase.BajrangPhase1Repository
import com.example.data.model.AccountStatus
import com.example.data.model.AuditLog
import com.example.data.model.BootstrapResolution
import com.example.data.model.Business
import com.example.data.model.BusinessMembership
import com.example.data.model.BusinessRole
import com.example.data.model.BusinessSettings
import com.example.data.model.MembershipStatus
import com.example.data.model.Profile
import com.example.data.model.StaffInvite
import com.example.data.model.StaffMemberSummary
import com.example.data.model.UiState
import com.example.data.model.Phase1Workspace
import com.example.util.NetworkMonitor
import com.example.util.SecurityUtils
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class Phase1AdminViewModel(
    private val repository: BajrangPhase1Repository,
    networkMonitor: NetworkMonitor?,
    val currentUserId: String,
    val currentUserEmail: String?,
    private val businessIdHint: String? = null
) : ViewModel() {

    private val _bootstrapState = MutableStateFlow<UiState<BootstrapResolution>>(UiState.Loading)
    val bootstrapState: StateFlow<UiState<BootstrapResolution>> = _bootstrapState.asStateFlow()

    private val _activeBusinessId = MutableStateFlow<String?>(null)

    private val _isSessionLocked = MutableStateFlow(false)
    val isSessionLocked: StateFlow<Boolean> = _isSessionLocked.asStateFlow()

    private val _activeOperatorUid = MutableStateFlow<String?>(currentUserId)
    private var lastSyncedPublicStoreKey: String? = null

    private val _lockError = MutableStateFlow<String?>(null)
    val lockError: StateFlow<String?> = _lockError.asStateFlow()

    private val _isMutating = MutableStateFlow(false)
    val isMutating: StateFlow<Boolean> = _isMutating.asStateFlow()

    private val _actionMessage = MutableStateFlow<String?>(null)
    val actionMessage: StateFlow<String?> = _actionMessage.asStateFlow()

    val isOnline: StateFlow<Boolean> = (networkMonitor?.observeIsOnline() ?: flowOf(true))
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = true
        )

    val workspaceState: StateFlow<UiState<Phase1Workspace>> = _activeBusinessId
        .flatMapLatest { bizId ->
            if (bizId.isNullOrBlank()) {
                flowOf<UiState<Phase1Workspace>>(UiState.Loading)
            } else {
                observeWorkspaceForBusiness(bizId)
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = UiState.Loading
        )

    init {
        refreshBootstrap()
    }

    fun refreshBootstrap() {
        viewModelScope.launch {
            _bootstrapState.value = UiState.Loading
            try {
                val resolved = repository.resolveBootstrap(currentUserId, currentUserEmail, businessIdHint)
                _bootstrapState.value = UiState.Success(resolved)
                if (resolved is BootstrapResolution.Ready) {
                    _activeBusinessId.value = resolved.businessId
                } else {
                    _activeBusinessId.value = null
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Bootstrap resolution failed", e)
                _bootstrapState.value = UiState.Error(
                    e.localizedMessage ?: "Unable to connect to store database."
                )
            }
        }
    }

    private fun observeWorkspaceForBusiness(businessId: String): Flow<UiState<Phase1Workspace>> {
        val coreFlow = combine(
            repository.observeBusiness(businessId),
            repository.observeBusinessSettings(businessId),
            repository.observeProfiles(businessId),
            repository.observeMemberships(businessId),
            _activeOperatorUid
        ) { business, settings, profiles, memberships, operatorUid ->
            CoreBundle(business, settings, profiles, memberships, operatorUid)
        }

        return coreFlow.flatMapLatest { core ->
            val signedInMembership = core.memberships.firstOrNull { it.userId == currentUserId }
            val signedInProfile = core.profiles.firstOrNull { it.userId == currentUserId }

            if (signedInMembership == null ||
                signedInMembership.membershipStatusEnum != MembershipStatus.ACTIVE ||
                (signedInProfile != null && signedInProfile.accountStatusEnum == AccountStatus.DISABLED)
            ) {
                _bootstrapState.value = UiState.Success(
                    BootstrapResolution.AccessBlocked(
                        reason = if (signedInProfile?.accountStatusEnum == AccountStatus.DISABLED) {
                            "Account Disabled"
                        } else {
                            "Access Revoked or Suspended"
                        },
                        detail = "Your administrator access is no longer active. Contact the business owner."
                    )
                )
                return@flatMapLatest flowOf(UiState.Error("Administrator access disabled or revoked."))
            }

            // Active operator on counter phone defaults to signed-in user unless switched
            val activeOpUid = core.operatorUid ?: currentUserId
            val activeMembership = core.memberships.firstOrNull {
                it.userId == activeOpUid && it.membershipStatusEnum == MembershipStatus.ACTIVE
            } ?: signedInMembership
            val activeProfile = core.profiles.firstOrNull {
                it.userId == activeMembership.userId && it.accountStatusEnum == AccountStatus.ACTIVE
            } ?: signedInProfile ?: Profile(userId = currentUserId, businessId = businessId)

            val role = activeMembership.roleEnum
            val canReadLogs = role == BusinessRole.OWNER || role == BusinessRole.MANAGER
            val isOwner = role == BusinessRole.OWNER

            val logsFlow = if (canReadLogs) {
                repository.observeAuditLogs(businessId)
            } else {
                flowOf(emptyList())
            }
            val invitesFlow = if (isOwner) {
                repository.observeOwnerInvites(currentUserId)
            } else {
                flowOf(emptyList())
            }

            combine(logsFlow, invitesFlow) { logs, invites ->
                val profilesByUid = core.profiles.associateBy { it.userId }
                val summaries = core.memberships.mapNotNull { m ->
                    val prof = profilesByUid[m.userId] ?: Profile(
                        userId = m.userId,
                        businessId = businessId,
                        fullName = "Staff Member",
                        accountStatus = AccountStatus.ACTIVE.wireValue
                    )
                    StaffMemberSummary(profile = prof, membership = m)
                }
                Phase1Workspace(
                    business = core.business ?: Business(businessId),
                    settings = core.settings ?: BusinessSettings(businessId = businessId),
                    currentProfile = activeProfile,
                    currentMembership = activeMembership,
                    staffMembers = summaries,
                    staffInvites = invites,
                    auditLogs = logs
                ).also { ws ->
                    val syncKey = "${businessId}|${ws.settings.businessName}|${ws.settings.mobile}|${ws.settings.whatsapp}|${ws.settings.instagram}|${ws.settings.englishAddress}|${ws.settings.gujaratiAddress}"
                    if ((ws.currentRole == BusinessRole.OWNER || ws.currentRole == BusinessRole.MANAGER) &&
                        lastSyncedPublicStoreKey != syncKey
                    ) {
                        lastSyncedPublicStoreKey = syncKey
                        viewModelScope.launch {
                            repository.ensurePublicStoreDirectory(businessId, ws.settings)
                        }
                    }
                }
            }.map<Phase1Workspace, UiState<Phase1Workspace>> { UiState.Success(it) }
        }.catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val root = firestoreError ?: error
            Log.w(TAG, "Error observing workspace", root)
            emit(UiState.Error(root.localizedMessage ?: "Failed to load business workspace."))
        }
    }

    fun initializeOwnerStore(
        ownerFullName: String,
        ownerMobile: String,
        operatorUsername: String,
        operatorPassword: String,
        settings: BusinessSettings
    ) {
        if (_isMutating.value) return
        viewModelScope.launch {
            _isMutating.value = true
            try {
                val res = repository.initializeBusinessAsOwner(
                    uid = currentUserId,
                    email = currentUserEmail.orEmpty(),
                    ownerFullName = ownerFullName,
                    ownerMobile = ownerMobile,
                    operatorUsername = operatorUsername,
                    operatorPassword = operatorPassword,
                    settings = settings
                )
                res.onSuccess { bizId ->
                    _activeBusinessId.value = bizId
                    _activeOperatorUid.value = currentUserId
                    _bootstrapState.value = UiState.Success(BootstrapResolution.Ready(bizId))
                    _actionMessage.value = "Business database initialized for ${settings.businessName}."
                }.onFailure { e ->
                    _actionMessage.value = e.localizedMessage ?: "Store initialization failed."
                }
            } finally {
                _isMutating.value = false
            }
        }
    }

    fun claimInvite(invite: StaffInvite) {
        if (_isMutating.value) return
        viewModelScope.launch {
            _isMutating.value = true
            try {
                val res = repository.claimStaffInvite(
                    uid = currentUserId,
                    email = currentUserEmail.orEmpty(),
                    invite = invite
                )
                res.onSuccess { bizId ->
                    _activeBusinessId.value = bizId
                    _activeOperatorUid.value = currentUserId
                    _bootstrapState.value = UiState.Success(BootstrapResolution.Ready(bizId))
                    _actionMessage.value = "Joined ${invite.businessName} as ${invite.roleEnum.displayName}."
                }.onFailure { e ->
                    _actionMessage.value = e.localizedMessage ?: "Could not claim invitation."
                }
            } finally {
                _isMutating.value = false
            }
        }
    }

    fun lockOperatorSession() {
        _lockError.value = null
        _isSessionLocked.value = true
    }

    fun unlockOperatorSession(identifier: String, password: String) {
        val workspace = (workspaceState.value as? UiState.Success)?.data ?: return
        val trimmed = identifier.trim().lowercase()
        val match = workspace.staffMembers.firstOrNull { summary ->
            val p = summary.profile
            (p.operatorUsername.equals(trimmed, ignoreCase = true) ||
                p.email.equals(trimmed, ignoreCase = true)) &&
                summary.membership.membershipStatusEnum == MembershipStatus.ACTIVE &&
                p.accountStatusEnum == AccountStatus.ACTIVE
        }
        if (match == null) {
            _lockError.value = "Active administrator account not found for \"$identifier\"."
            return
        }
        if (!SecurityUtils.verifyPassword(password, match.profile.operatorPasscodeHash)) {
            _lockError.value = "Incorrect password for ${match.profile.fullName}."
            return
        }
        _activeOperatorUid.value = match.profile.userId
        _lockError.value = null
        _isSessionLocked.value = false
        _actionMessage.value = "Signed in as ${match.profile.fullName} (${match.membership.roleEnum.displayName})."
    }

    fun clearLockError() {
        _lockError.value = null
    }

    fun clearMessage() {
        _actionMessage.value = null
    }

    fun saveBusinessSettings(updated: BusinessSettings, onSuccess: () -> Unit = {}) {
        val workspace = (workspaceState.value as? UiState.Success)?.data ?: return
        runMutation("Business profile saved to database.") {
            val res = repository.updateBusinessSettings(
                businessId = workspace.business.id,
                previous = workspace.settings,
                updated = updated,
                actorProfile = workspace.currentProfile,
                actorRole = workspace.currentRole
            )
            if (res.isSuccess) onSuccess()
            res
        }
    }

    fun inviteStaff(
        fullName: String,
        email: String,
        mobileNumber: String,
        role: BusinessRole,
        overrides: Map<String, Boolean>,
        operatorUsername: String,
        operatorPassword: String,
        provisionOnThisPhoneToo: Boolean,
        onSuccess: () -> Unit = {}
    ) {
        val workspace = (workspaceState.value as? UiState.Success)?.data ?: return
        runMutation(
            if (provisionOnThisPhoneToo) "Staff account provisioned & ready on device."
            else "Invitation created for $email."
        ) {
            val res = if (provisionOnThisPhoneToo && role != BusinessRole.OWNER) {
                repository.provisionLocalCounterStaff(
                    businessId = workspace.business.id,
                    fullName = fullName,
                    email = email,
                    mobileNumber = mobileNumber,
                    role = role,
                    permissionOverrides = overrides,
                    operatorUsername = operatorUsername,
                    operatorPassword = operatorPassword,
                    actorProfile = workspace.currentProfile,
                    actorRole = workspace.currentRole
                )
            } else {
                repository.inviteStaffMember(
                    businessId = workspace.business.id,
                    businessName = workspace.settings.businessName,
                    fullName = fullName,
                    email = email,
                    mobileNumber = mobileNumber,
                    role = role,
                    permissionOverrides = overrides,
                    operatorUsername = operatorUsername,
                    operatorPassword = operatorPassword,
                    actorProfile = workspace.currentProfile,
                    actorRole = workspace.currentRole
                )
            }
            if (res.isSuccess) onSuccess()
            res
        }
    }

    fun updateStaffRole(
        target: StaffMemberSummary,
        newRole: BusinessRole,
        newOverrides: Map<String, Boolean>
    ) {
        val workspace = (workspaceState.value as? UiState.Success)?.data ?: return
        runMutation("Updated ${target.profile.fullName}'s role to ${newRole.displayName}.") {
            repository.updateStaffRoleAndOverrides(
                businessId = workspace.business.id,
                targetProfile = target.profile,
                targetMembership = target.membership,
                newRole = newRole,
                newOverrides = newOverrides,
                actorProfile = workspace.currentProfile,
                actorRole = workspace.currentRole
            )
        }
    }

    fun toggleStaffDisabled(target: StaffMemberSummary, disable: Boolean) {
        val workspace = (workspaceState.value as? UiState.Success)?.data ?: return
        runMutation(
            if (disable) "${target.profile.fullName} disabled."
            else "${target.profile.fullName} reactivated."
        ) {
            repository.updateStaffAccountStatus(
                businessId = workspace.business.id,
                targetProfile = target.profile,
                targetMembership = target.membership,
                disable = disable,
                actorProfile = workspace.currentProfile,
                actorRole = workspace.currentRole
            )
        }
    }

    fun revokeStaffAccess(target: StaffMemberSummary) {
        val workspace = (workspaceState.value as? UiState.Success)?.data ?: return
        runMutation("Revoked business access for ${target.profile.fullName}.") {
            repository.revokeStaffMembership(
                businessId = workspace.business.id,
                targetProfile = target.profile,
                targetMembership = target.membership,
                actorProfile = workspace.currentProfile,
                actorRole = workspace.currentRole
            )
        }
    }

    fun revokeInvite(invite: StaffInvite) {
        val workspace = (workspaceState.value as? UiState.Success)?.data ?: return
        runMutation("Revoked invitation for ${invite.email}.") {
            repository.revokeInvite(
                businessId = workspace.business.id,
                invite = invite,
                actorProfile = workspace.currentProfile,
                actorRole = workspace.currentRole
            )
        }
    }

    fun resetPasswordForProfile(targetProfile: Profile, newPassword: String, onSuccess: () -> Unit = {}) {
        val workspace = (workspaceState.value as? UiState.Success)?.data ?: return
        runMutation("Updated password for ${targetProfile.fullName}.") {
            val res = repository.resetOperatorPassword(
                businessId = workspace.business.id,
                targetProfile = targetProfile,
                newPassword = newPassword,
                actorProfile = workspace.currentProfile,
                actorRole = workspace.currentRole
            )
            if (res.isSuccess) onSuccess()
            res
        }
    }

    private fun runMutation(successMessage: String, block: suspend () -> Result<Unit>) {
        if (_isMutating.value) return
        viewModelScope.launch {
            _isMutating.value = true
            try {
                val res = block()
                res.onSuccess {
                    _actionMessage.value = successMessage
                }.onFailure { err ->
                    _actionMessage.value = err.localizedMessage ?: "Operation failed."
                }
            } finally {
                _isMutating.value = false
            }
        }
    }

    private data class CoreBundle(
        val business: Business?,
        val settings: BusinessSettings?,
        val profiles: List<Profile>,
        val memberships: List<BusinessMembership>,
        val operatorUid: String?
    )

    private companion object {
        const val TAG = "Phase1AdminVM"
    }
}
