package com.example.ui.viewmodel

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.*
import com.example.data.remote.*
import com.example.data.repository.AuthRepository
import com.example.data.repository.OrganizationRepository
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainViewModel(
    private val repo: OrganizationRepository,
    private val authRepo: AuthRepository,
    private val imgUploader: ImgBBUploader,
    private val aiRouter: MarfatAiRouter,
    private val currentUserId: String,
    val userProfile: UserProfile
) : ViewModel() {

    private fun todayDateKey(): String =
        SimpleDateFormat("yyyyMMdd", Locale.US).format(Date())

    private val isAnyAdmin = userProfile.isAnyAdmin()
    private val isSuperAdmin = userProfile.isSuperAdmin()
    private val isServiceAdmin = userProfile.hasPerm("manage_services")
    private val isFinanceAdmin = userProfile.hasPerm("manage_finance")

    private fun <T> Flow<T>.asUiState(errFallback: String): StateFlow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                emit(UiState.Error(unwrapFirestoreStreamError(error, errFallback)))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    val orgStats: StateFlow<UiState<OrganizationStats?>> =
        repo.observeOrganizationStats().asUiState("সংগঠনের তথ্য লোড করা যায়নি")

    val services: StateFlow<UiState<List<ServiceCategory>>> =
        repo.observeServices().asUiState("সেবা তালিকা লোড করা যায়নি")

    val serviceRequests: StateFlow<UiState<List<ServiceRequest>>> =
        repo.observeServiceRequests(currentUserId, isServiceAdmin).asUiState("সেবা অনুরোধ লোড হয়নি")

    val memberPublics: StateFlow<UiState<List<MemberPublicProfile>>> =
        repo.observeMemberPublics().asUiState("সদস্য তালিকা লোড হয়নি")

    val membersAdmin: StateFlow<UiState<List<MemberRecord>>> =
        if (isAnyAdmin) repo.observeMembers().asUiState("সদস্য তথ্য লোড হয়নি")
        else MutableStateFlow(UiState.Success(emptyList()))

    val positions: StateFlow<UiState<List<PositionRecord>>> =
        repo.observePositions().asUiState("পদবি তালিকা লোড হয়নি")

    val volunteers: StateFlow<UiState<List<VolunteerRecord>>> =
        if (isAnyAdmin) repo.observeVolunteers().asUiState("স্বেচ্ছাসেবক তালিকা লোড হয়নি")
        else MutableStateFlow(UiState.Success(emptyList()))

    val volunteerPublics: StateFlow<UiState<List<VolunteerPublicProfile>>> =
        repo.observeVolunteerPublics().asUiState("স্বেচ্ছাসেবক তালিকা লোড হয়নি")

    val zakatRecords: StateFlow<UiState<List<ZakatRecord>>> =
        repo.observeZakatRecords(currentUserId, isFinanceAdmin).asUiState("জাকাত ও ত্রাণ তহবিলের তথ্য লোড হয়নি")

    val reliefDistributions: StateFlow<UiState<List<ReliefDistribution>>> =
        repo.observeReliefDistributions().asUiState("ত্রাণ বিতরণ তথ্য লোড হয়নি")

    val onlineUsers: StateFlow<Map<String, LiveMemberPresence>> =
        RealtimePresenceManager.observeOnlineUsers()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyMap())

    val botStatus: StateFlow<LiveBotStatus> =
        RealtimePresenceManager.observeBotStatus(currentUserId)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), LiveBotStatus())

    val dailyAiUsage: StateFlow<AiDailyUsage?> =
        repo.observeDailyAiUsage(currentUserId, todayDateKey())
            .catch { emit(null) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val dailyGeminiLimit: StateFlow<Long> =
        orgStats.map { state ->
            ((state as? UiState.Success)?.data?.dailyGeminiLimit ?: 15L).coerceIn(1L, 500L)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), 15L)

    val bloodDonors: StateFlow<UiState<List<BloodDonor>>> =
        repo.observeBloodDonors().asUiState("রক্তদাতা তালিকা লোড হয়নি")

    val bloodRequests: StateFlow<UiState<List<BloodRequest>>> =
        repo.observeBloodRequests().asUiState("রক্তের অনুরোধ লোড হয়নি")

    val medicalCases: StateFlow<UiState<List<MedicalCase>>> =
        repo.observeMedicalCases(currentUserId, isServiceAdmin).asUiState("চিকিৎসা সহায়তা তথ্য লোড হয়নি")

    val activities: StateFlow<UiState<List<ActivityRecord>>> =
        repo.observeActivities().asUiState("কার্যক্রম লোড হয়নি")

    val contributions: StateFlow<UiState<List<ContributionRecord>>> =
        repo.observeContributions(currentUserId, isFinanceAdmin).asUiState("চাঁদার হিসাব লোড হয়নি")

    val donations: StateFlow<UiState<List<DonationRecord>>> =
        repo.observeDonations(currentUserId, isFinanceAdmin).asUiState("অনুদানের হিসাব লোড হয়নি")

    val expenses: StateFlow<UiState<List<ExpenseRecord>>> =
        if (isFinanceAdmin) repo.observeExpenses().asUiState("খরচের হিসাব লোড হয়নি")
        else MutableStateFlow(UiState.Success(emptyList()))

    val financialSummary: StateFlow<FinancialSummary> = combine(
        contributions,
        donations,
        expenses
    ) { cState, dState, eState ->
        val totalContrib = (cState as? UiState.Success)?.data?.sumOf { it.paidAmount } ?: 0.0
        val totalDon = (dState as? UiState.Success)?.data?.sumOf { it.amount } ?: 0.0
        val totalExp = (eState as? UiState.Success)?.data?.sumOf { it.amount } ?: 0.0
        FinancialSummary(totalContrib, totalDon, totalExp)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), FinancialSummary())

    val notices: StateFlow<UiState<List<NoticeRecord>>> =
        repo.observeNotices().asUiState("নোটিশ লোড হয়নি")

    val events: StateFlow<UiState<List<EventRecord>>> =
        repo.observeEvents().asUiState("ইভেন্ট লোড হয়নি")

    val chatDirectory: StateFlow<UiState<List<ChatDirectoryEntry>>> =
        repo.observeChatDirectory().asUiState("সদস্য ডিরেক্টরি লোড হয়নি")

    val adminUsers: StateFlow<UiState<List<UserProfile>>> =
        if (isSuperAdmin) repo.observeAllUsersForAdmin().asUiState("ব্যবহারকারী তালিকা লোড হয়নি")
        else MutableStateFlow(UiState.Success(emptyList()))

    val conversations: StateFlow<UiState<List<ConversationRecord>>> =
        repo.observeConversations(currentUserId).asUiState("বার্তা তালিকা লোড হয়নি")

    val activeCalls: StateFlow<UiState<List<GroupCallRoom>>> =
        repo.observeActiveCalls().asUiState("কল তালিকা লোড হয়নি")

    val notifications: StateFlow<UiState<List<NotificationRecord>>> =
        repo.observeNotifications(currentUserId).asUiState("নোটিফিকেশন লোড হয়নি")

    private val _selectedConversationId = MutableStateFlow<String?>(null)
    val selectedConversationId: StateFlow<String?> = _selectedConversationId.asStateFlow()

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val currentMessages: StateFlow<UiState<List<ChatMessage>>> = _selectedConversationId
        .flatMapLatest { convId ->
            if (convId.isNullOrBlank()) flowOf(UiState.Success(emptyList()))
            else repo.observeMessages(currentUserId, convId)
                .map<List<ChatMessage>, UiState<List<ChatMessage>>> { UiState.Success(it) }
                .catch { emit(UiState.Error(unwrapFirestoreStreamError(it, "মেসেজ লোড হয়নি"))) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Success(emptyList()))

    // AI Assistant state
    private val _aiMessages = MutableStateFlow<List<AiChatMessage>>(emptyList())
    val aiMessages: StateFlow<List<AiChatMessage>> = _aiMessages.asStateFlow()

    private val _aiLoading = MutableStateFlow(false)
    val aiLoading: StateFlow<Boolean> = _aiLoading.asStateFlow()

    private val _aiPrefillPrompt = MutableStateFlow<String?>(null)
    val aiPrefillPrompt: StateFlow<String?> = _aiPrefillPrompt.asStateFlow()

    fun setAiPrefillPrompt(prompt: String) {
        _aiPrefillPrompt.value = prompt
    }

    fun consumeAiPrefillPrompt(): String? {
        val current = _aiPrefillPrompt.value
        _aiPrefillPrompt.value = null
        return current
    }

    private val _actionLoading = MutableStateFlow(false)
    val actionLoading: StateFlow<Boolean> = _actionLoading.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    fun clearToast() {
        _toastMessage.value = null
    }

    private fun launchAction(successMsg: String? = null, block: suspend () -> Result<Unit>) {
        viewModelScope.launch {
            _actionLoading.value = true
            val res = block()
            _actionLoading.value = false
            if (res.isSuccess) {
                if (successMsg != null) _toastMessage.value = successMsg
            } else {
                _toastMessage.value = res.exceptionOrNull()?.localizedMessage ?: "অপারেশন ব্যর্থ হয়েছে"
            }
        }
    }

    suspend fun uploadImage(context: Context, uri: Uri): Result<String> {
        _actionLoading.value = true
        val res = imgUploader.uploadImage(context, uri)
        _actionLoading.value = false
        if (res.isFailure) {
            _toastMessage.value = res.exceptionOrNull()?.message ?: "ছবি আপলোড ব্যর্থ"
        }
        return res
    }

    // --- Actions ---
    fun setupDefaultServices() = launchAction("১৫টি সেবা ক্যাটাগরি যোগ করা হয়েছে") {
        repo.setupOfficialServicesByAdmin()
    }

    fun saveService(id: String?, title: String, titleBn: String, desc: String, iconKey: String, active: Boolean, order: Long) =
        launchAction("সেবা সংরক্ষণ করা হয়েছে") {
            repo.saveServiceCategory(id, title, titleBn, desc, iconKey, active, order)
        }

    fun deleteService(id: String) = launchAction("সেবা মুছে ফেলা হয়েছে") {
        repo.deleteServiceCategory(id)
    }

    fun submitServiceRequest(serviceId: String, serviceTitle: String, details: String, location: String, phone: String) =
        launchAction("আপনার সেবার অনুরোধ জমা হয়েছে") {
            repo.submitServiceRequest(userProfile.name, serviceId, serviceTitle, details, location, phone)
        }

    fun updateServiceRequestStatus(id: String, status: String) =
        launchAction("অনুরোধের অবস্থা হালনাগাদ হয়েছে") {
            repo.updateServiceRequestStatus(id, status)
        }

    fun submitMedicalCase(
        context: Context,
        patientName: String,
        diagnosis: String,
        hospital: String,
        estimatedCost: Double,
        phone: String,
        docUri: Uri?
    ) {
        viewModelScope.launch {
            _actionLoading.value = true
            var docUrl: String? = null
            if (docUri != null) {
                val up = imgUploader.uploadImage(context, docUri)
                if (up.isFailure) {
                    _actionLoading.value = false
                    _toastMessage.value = up.exceptionOrNull()?.message ?: "ডকুমেন্ট আপলোড ব্যর্থ"
                    return@launch
                }
                docUrl = up.getOrNull()
            }
            val res = repo.submitMedicalCase(patientName, diagnosis, hospital, estimatedCost, phone, docUrl)
            _actionLoading.value = false
            _toastMessage.value = if (res.isSuccess) "চিকিৎসা সহায়তার আবেদন জমা হয়েছে"
            else res.exceptionOrNull()?.localizedMessage ?: "আবেদন ব্যর্থ"
        }
    }

    fun saveMemberWithOptionalPhoto(
        context: Context,
        id: String?,
        name: String,
        photoUri: Uri?,
        existingPhoto: String?,
        phone: String,
        email: String,
        bloodGroup: String,
        position: String,
        joiningDate: String,
        address: String,
        status: String
    ) {
        viewModelScope.launch {
            _actionLoading.value = true
            var url = existingPhoto
            if (photoUri != null) {
                val up = imgUploader.uploadImage(context, photoUri)
                if (up.isFailure) {
                    _actionLoading.value = false
                    _toastMessage.value = up.exceptionOrNull()?.message ?: "ছবি আপলোড ব্যর্থ"
                    return@launch
                }
                url = up.getOrNull()
            }
            val res = repo.saveMember(id, name, url, phone, email, bloodGroup, position, joiningDate, address, status)
            _actionLoading.value = false
            _toastMessage.value = if (res.isSuccess) "সদস্যের তথ্য সংরক্ষিত হয়েছে"
            else res.exceptionOrNull()?.localizedMessage ?: "সংরক্ষণ ব্যর্থ"
        }
    }

    fun toggleMemberStatus(memberId: String, newStatus: String) =
        launchAction("সদস্যের অবস্থা হালনাগাদ হয়েছে") { repo.toggleMemberStatus(memberId, newStatus) }

    fun savePosition(title: String, desc: String, rank: Long) =
        launchAction("পদবি যোগ করা হয়েছে") { repo.savePosition(title, desc, rank) }

    fun saveVolunteerWithOptionalPhoto(
        context: Context,
        id: String?,
        name: String,
        photoUri: Uri?,
        existingPhoto: String?,
        phone: String,
        skills: String,
        availability: String,
        bloodGroup: String,
        joiningDate: String,
        status: String
    ) {
        viewModelScope.launch {
            _actionLoading.value = true
            var url = existingPhoto
            if (photoUri != null) {
                val up = imgUploader.uploadImage(context, photoUri)
                if (up.isFailure) {
                    _actionLoading.value = false
                    _toastMessage.value = up.exceptionOrNull()?.message ?: "ছবি আপলোড ব্যর্থ"
                    return@launch
                }
                url = up.getOrNull()
            }
            val res = repo.saveVolunteer(id, name, url, phone, skills, availability, bloodGroup, joiningDate, status)
            _actionLoading.value = false
            _toastMessage.value = if (res.isSuccess) "স্বেচ্ছাসেবক তথ্য সংরক্ষিত হয়েছে"
            else res.exceptionOrNull()?.localizedMessage ?: "সংরক্ষণ ব্যর্থ"
        }
    }

    fun toggleVolunteerStatus(volunteerId: String, newStatus: String) =
        launchAction("স্বেচ্ছাসেবকের অবস্থা হালনাগাদ হয়েছে") { repo.toggleVolunteerStatus(volunteerId, newStatus) }

    fun registerAsBloodDonor(bloodGroup: String, phone: String, donationCount: Long, lastDonation: String, available: Boolean) =
        launchAction("রক্তদাতা তথ্য সংরক্ষিত হয়েছে") {
            repo.registerBloodDonor(userProfile.name, userProfile.photoURL, bloodGroup, phone, donationCount, lastDonation, available)
        }

    fun createBloodRequest(patientName: String, bloodGroup: String, hospital: String, location: String, requiredDate: String, units: Long, contact: String, urgency: String) =
        launchAction("রক্তের অনুরোধ প্রকাশিত হয়েছে") {
            repo.createBloodRequest(patientName, bloodGroup, hospital, location, requiredDate, units, contact, urgency)
        }

    fun updateBloodRequestStatus(requestId: String, status: String) =
        launchAction("রক্তের অনুরোধ হালনাগাদ হয়েছে") { repo.updateBloodRequestStatus(requestId, status) }

    fun saveActivityWithPhoto(
        context: Context,
        id: String?,
        title: String,
        description: String,
        category: String,
        imageUri: Uri?,
        existingUrl: String?,
        date: String,
        location: String,
        participants: Long,
        beneficiaries: Long,
        budget: Double,
        status: String
    ) {
        viewModelScope.launch {
            _actionLoading.value = true
            var url = existingUrl
            if (imageUri != null) {
                val up = imgUploader.uploadImage(context, imageUri)
                if (up.isFailure) {
                    _actionLoading.value = false
                    _toastMessage.value = up.exceptionOrNull()?.message ?: "ছবি আপলোড ব্যর্থ"
                    return@launch
                }
                url = up.getOrNull()
            }
            val res = repo.saveActivity(id, title, description, category, url, date, location, participants, beneficiaries, budget, status)
            _actionLoading.value = false
            _toastMessage.value = if (res.isSuccess) "কার্যক্রম সংরক্ষিত হয়েছে"
            else res.exceptionOrNull()?.localizedMessage ?: "সংরক্ষণ ব্যর্থ"
        }
    }

    fun addContribution(targetUid: String, memberName: String, expected: Double, paid: Double, month: String, date: String, method: String) =
        launchAction("সদস্যের চাঁদা সংরক্ষিত হয়েছে") {
            repo.addContribution(targetUid, memberName, expected, paid, month, date, method)
        }

    fun addDonation(targetUid: String, donorName: String, amount: Double, purpose: String, method: String, date: String) =
        launchAction("অনুদান সংরক্ষিত হয়েছে") {
            repo.addDonation(targetUid, donorName, amount, purpose, method, date)
        }

    fun addExpense(title: String, category: String, amount: Double, date: String, approvedBy: String, notes: String) =
        launchAction("ব্যয়ের হিসাব সংরক্ষিত হয়েছে") {
            repo.addExpense(title, category, amount, date, approvedBy, notes)
        }

    fun createNotice(title: String, body: String, type: String, pinned: Boolean) =
        launchAction("নোটিশ প্রকাশিত হয়েছে") {
            repo.createNotice(title, body, type, userProfile.name, pinned)
        }

    fun createEvent(title: String, desc: String, type: String, date: String, time: String, location: String) =
        launchAction("ইভেন্ট প্রকাশিত হয়েছে") {
            repo.createEvent(title, desc, type, date, time, location)
        }

    fun openOrStartConversation(other: ChatDirectoryEntry, onOpened: (String) -> Unit) {
        viewModelScope.launch {
            val res = repo.getOrCreateConversation(userProfile, other)
            if (res.isSuccess) {
                val id = res.getOrThrow()
                _selectedConversationId.value = id
                onOpened(id)
            } else {
                _toastMessage.value = res.exceptionOrNull()?.localizedMessage ?: "চ্যাট খোলা যায়নি"
            }
        }
    }

    fun selectConversation(conversationId: String) {
        _selectedConversationId.value = conversationId
    }

    fun sendChatMessage(
        context: Context,
        conversationId: String,
        participantIds: List<String>,
        text: String,
        imageUri: Uri?
    ) {
        viewModelScope.launch {
            var url: String? = null
            if (imageUri != null) {
                val up = uploadImage(context, imageUri)
                if (up.isFailure) return@launch
                url = up.getOrNull()
            }
            val res = repo.sendChatMessage(conversationId, participantIds, userProfile.name, text, url)
            if (res.isFailure) {
                _toastMessage.value = res.exceptionOrNull()?.localizedMessage ?: "বার্তা পাঠানো যায়নি"
            }
        }
    }

    fun markMessagesSeen(conversationId: String, messages: List<ChatMessage>) {
        viewModelScope.launch {
            repo.markConversationMessagesSeen(conversationId, messages)
        }
    }

    fun startGroupCall(title: String, callType: String, onStarted: (String) -> Unit) {
        viewModelScope.launch {
            val res = repo.startGroupCall(title, userProfile.name, callType)
            if (res.isSuccess) onStarted(res.getOrThrow())
            else _toastMessage.value = res.exceptionOrNull()?.localizedMessage ?: "কল শুরু করা যায়নি"
        }
    }

    fun joinOrLeaveCall(callId: String, join: Boolean) {
        viewModelScope.launch { repo.joinOrLeaveGroupCall(callId, join) }
    }

    fun endCall(callId: String) = launchAction("কল শেষ হয়েছে") { repo.endGroupCall(callId) }

    fun markNotificationRead(id: String) {
        viewModelScope.launch { repo.markNotificationRead(id) }
    }

    fun updateAdminRole(targetUid: String, role: String, permissions: List<String>, status: String) =
        launchAction("ভূমিকা ও অনুমতি হালনাগাদ হয়েছে") {
            authRepo.updateUserRoleAndPermissions(targetUid, role, permissions, status)
        }

    fun updateNotificationPreferences(
        notifyBlood: Boolean,
        notifyMessages: Boolean,
        notifyAnnouncements: Boolean
    ) = launchAction("নোটিফিকেশন সেটিংস সংরক্ষিত হয়েছে") {
        FcmTokenSyncManager.applyTopicSubscriptions(
            notifyBlood = notifyBlood,
            notifyAnnouncements = notifyAnnouncements
        )
        authRepo.updateNotificationSettings(
            notifyBlood = notifyBlood,
            notifyMessages = notifyMessages,
            notifyAnnouncements = notifyAnnouncements
        )
    }

    fun updateDailyGeminiLimit(newLimit: Long) =
        launchAction("দৈনিক Gemini এআই সীমা হালনাগাদ হয়েছে") {
            repo.updateDailyGeminiLimit(newLimit)
        }

    fun submitZakatRecord(
        category: String,
        netWealth: Double,
        calculatedZakat: Double,
        amount: Double,
        notes: String
    ) = launchAction("আপনার জাকাত ও সাদাকা তথ্য সংরক্ষিত হয়েছে") {
        repo.submitZakatRecord(userProfile.name, category, netWealth, calculatedZakat, amount, notes)
    }

    fun verifyZakatRecord(recordId: String) =
        launchAction("জাকাত রেকর্ড যাচাইকৃত হিসেবে চিহ্নিত হয়েছে") {
            repo.verifyZakatRecord(recordId)
        }

    fun submitReliefDistribution(
        context: Context,
        beneficiaryName: String,
        contactSuffix: String,
        familySize: Long,
        aidType: String,
        quantity: String,
        location: String,
        distributionDate: String,
        proofPhotoUri: Uri?
    ) {
        viewModelScope.launch {
            _actionLoading.value = true
            var proofUrl: String? = null
            if (proofPhotoUri != null) {
                val up = imgUploader.uploadImage(context, proofPhotoUri)
                if (up.isFailure) {
                    _actionLoading.value = false
                    _toastMessage.value = up.exceptionOrNull()?.message ?: "ছবি আপলোড ব্যর্থ"
                    return@launch
                }
                proofUrl = up.getOrNull()
            }
            val res = repo.submitReliefDistribution(
                reporterName = userProfile.name,
                beneficiaryName = beneficiaryName,
                contactSuffix = contactSuffix,
                familySize = familySize,
                aidType = aidType,
                quantity = quantity,
                location = location,
                distributionDate = distributionDate,
                proofPhotoUrl = proofUrl
            )
            _actionLoading.value = false
            _toastMessage.value = if (res.isSuccess) "ত্রাণ বিতরণ তথ্য যাচাইয়ের জন্য জমা হয়েছে"
            else res.exceptionOrNull()?.localizedMessage ?: "জমা দেওয়া যায়নি"
        }
    }

    fun updateReliefStatus(distributionId: String, status: String) =
        launchAction("ত্রাণ বিতরণের অবস্থা হালনাগাদ হয়েছে") {
            repo.updateReliefStatus(distributionId, status, userProfile.name)
        }

    fun askMarfatAi(prompt: String) {
        val clean = prompt.trim()
        if (clean.isEmpty() || _aiLoading.value) return
        val historyBefore = _aiMessages.value
        val userMsg = AiChatMessage(
            id = "u_${System.currentTimeMillis()}",
            role = "user",
            content = clean
        )
        val updated = historyBefore + userMsg
        _aiMessages.value = updated
        _aiLoading.value = true

        viewModelScope.launch {
            val membersCount = (memberPublics.value as? UiState.Success)?.data?.size ?: 0
            val servicesCount = (services.value as? UiState.Success)?.data?.count { it.active } ?: 0
            val activitiesCount = (activities.value as? UiState.Success)?.data?.size ?: 0
            val openBloodCount = (bloodRequests.value as? UiState.Success)?.data?.count { it.status == "open" } ?: 0
            val contextSummary = "সদস্য: $membersCount, সক্রিয় সেবা: $servicesCount, কার্যক্রম: $activitiesCount, চলমান রক্তের অনুরোধ: $openBloodCount, ব্যবহারকারীর ভূমিকা: ${userProfile.role}"

            val dateKey = todayDateKey()
            val limit = dailyGeminiLimit.value
            val usedToday = dailyAiUsage.value?.geminiCount ?: 0L
            val useGemini = usedToday < limit

            if (useGemini) {
                val streamingMsgId = "a_${System.currentTimeMillis()}"
                val placeholder = AiChatMessage(
                    id = streamingMsgId,
                    role = "assistant",
                    content = "",
                    engineUsed = "gemini",
                    isStreaming = true
                )
                _aiMessages.value = updated + placeholder
                RealtimePresenceManager.updateBotStatus(
                    uid = currentUserId,
                    engine = "gemini",
                    state = "streaming",
                    usedToday = usedToday,
                    dailyLimit = limit
                )

                val res = aiRouter.streamGeminiReply(
                    historyWithoutLatestUser = historyBefore,
                    userPrompt = clean,
                    orgContextSummary = contextSummary,
                    isAdmin = isAnyAdmin,
                    onPartialText = { partial ->
                        _aiMessages.value = _aiMessages.value.map { m ->
                            if (m.id == streamingMsgId) m.copy(content = partial, isStreaming = true) else m
                        }
                    }
                )
                _aiLoading.value = false
                if (res.isSuccess) {
                    val finalMsg = res.getOrThrow().copy(id = streamingMsgId)
                    _aiMessages.value = _aiMessages.value.map { m ->
                        if (m.id == streamingMsgId) finalMsg else m
                    }
                    repo.incrementAiUsage(currentUserId, dateKey, isGemini = true)
                    val newUsed = usedToday + 1L
                    val nextEngine = if (newUsed >= limit) "ollama" else "gemini"
                    val nextState = if (newUsed >= limit) "limit_reached" else "ready"
                    RealtimePresenceManager.updateBotStatus(
                        uid = currentUserId,
                        engine = nextEngine,
                        state = nextState,
                        usedToday = newUsed,
                        dailyLimit = limit
                    )
                } else {
                    _aiMessages.value = _aiMessages.value.map { m ->
                        if (m.id == streamingMsgId) {
                            m.copy(
                                content = res.exceptionOrNull()?.message ?: "Gemini এআই উত্তর পাওয়া যায়নি।",
                                isStreaming = false
                            )
                        } else m
                    }
                    RealtimePresenceManager.updateBotStatus(
                        uid = currentUserId,
                        engine = "gemini",
                        state = "ready",
                        usedToday = usedToday,
                        dailyLimit = limit
                    )
                }
            } else {
                RealtimePresenceManager.updateBotStatus(
                    uid = currentUserId,
                    engine = "ollama",
                    state = "streaming",
                    usedToday = usedToday,
                    dailyLimit = limit
                )
                val res = aiRouter.sendOllamaReply(updated, contextSummary, isAnyAdmin)
                _aiLoading.value = false
                if (res.isSuccess) {
                    val reply = res.getOrThrow().copy(engineUsed = "ollama", isStreaming = false)
                    _aiMessages.value = _aiMessages.value + reply
                    repo.incrementAiUsage(currentUserId, dateKey, isGemini = false)
                } else {
                    _aiMessages.value = _aiMessages.value + AiChatMessage(
                        id = "err_${System.currentTimeMillis()}",
                        role = "assistant",
                        content = res.exceptionOrNull()?.message ?: "Ollama এআই উত্তর পাওয়া যায়নি।",
                        engineUsed = "ollama",
                        isStreaming = false
                    )
                }
                RealtimePresenceManager.updateBotStatus(
                    uid = currentUserId,
                    engine = "ollama",
                    state = "limit_reached",
                    usedToday = usedToday,
                    dailyLimit = limit
                )
            }
        }
    }

    // --- Live System & API Diagnostics ---
    suspend fun diagnoseFirestore(): Pair<Boolean, String> = repo.checkFirestoreHealth()
    suspend fun diagnoseRtdb(): Pair<Boolean, String> = RealtimePresenceManager.checkRtdbHealth()
    suspend fun diagnoseGemini(): Pair<Boolean, String> = aiRouter.checkGeminiHealth()
    suspend fun diagnoseOllama(): Pair<Boolean, String> = aiRouter.checkOllamaHealth()
    suspend fun diagnoseImgBb(): Pair<Boolean, String> = imgUploader.checkHealth()
}
