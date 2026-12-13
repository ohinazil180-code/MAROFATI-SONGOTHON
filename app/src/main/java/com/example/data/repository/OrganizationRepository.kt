package com.example.data.repository

import android.content.Context
import com.example.data.model.*
import com.example.data.remote.FirestoreProvider
import com.example.data.remote.OperationType
import com.example.data.remote.handleFirestoreError
import com.example.data.remote.unwrapFirestoreStreamError
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class OrganizationRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(FirestoreProvider.get(context))

    private fun requireUid(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("এই সুবিধা ব্যবহার করতে অনুগ্রহ করে লগইন করুন।")

    private fun <T> orgCollectionFlow(
        collection: String,
        clazz: Class<T>,
        extraUidFilter: String? = null,
        sortSelector: (T) -> Timestamp?
    ): Flow<List<T>> {
        var query = db.collection(collection)
            .whereEqualTo("organizationId", OrgConstants.ORG_ID)
        if (!extraUidFilter.isNullOrBlank()) {
            query = query.whereEqualTo("userId", extraUidFilter)
        }
        return query.snapshots().map { snap ->
            snap.toObjects(clazz, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                .sortedByDescending { sortSelector(it) ?: Timestamp(0, 0) }
        }
    }

    fun observeOrganizationStats(): Flow<OrganizationStats?> =
        db.collection("organizations").document(OrgConstants.ORG_ID)
            .snapshots()
            .map { snap ->
                if (snap.exists()) {
                    snap.toObject(OrganizationStats::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                } else null
            }

    fun observeServices(): Flow<List<ServiceCategory>> =
        db.collection("services")
            .whereEqualTo("organizationId", OrgConstants.ORG_ID)
            .snapshots()
            .map { snap ->
                snap.toObjects(ServiceCategory::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.sortOrder }
            }

    fun observeServiceRequests(uid: String, isServiceAdmin: Boolean): Flow<List<ServiceRequest>> =
        orgCollectionFlow(
            "serviceRequests",
            ServiceRequest::class.java,
            extraUidFilter = if (isServiceAdmin) null else uid
        ) { it.createdAt }

    fun observeMembers(): Flow<List<MemberRecord>> =
        orgCollectionFlow("members", MemberRecord::class.java) { it.createdAt }

    fun observeMemberPublics(): Flow<List<MemberPublicProfile>> =
        orgCollectionFlow("memberPublics", MemberPublicProfile::class.java) { it.createdAt }

    fun observePositions(): Flow<List<PositionRecord>> =
        db.collection("positions")
            .whereEqualTo("organizationId", OrgConstants.ORG_ID)
            .snapshots()
            .map { snap ->
                snap.toObjects(PositionRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.rank }
            }

    fun observeVolunteers(): Flow<List<VolunteerRecord>> =
        orgCollectionFlow("volunteers", VolunteerRecord::class.java) { it.createdAt }

    fun observeVolunteerPublics(): Flow<List<VolunteerPublicProfile>> =
        orgCollectionFlow("volunteerPublics", VolunteerPublicProfile::class.java) { it.createdAt }

    fun observeBloodDonors(): Flow<List<BloodDonor>> =
        orgCollectionFlow("bloodDonors", BloodDonor::class.java) { it.createdAt }

    fun observeBloodRequests(): Flow<List<BloodRequest>> =
        orgCollectionFlow("bloodRequests", BloodRequest::class.java) { it.createdAt }

    fun observeMedicalCases(uid: String, isServiceAdmin: Boolean): Flow<List<MedicalCase>> =
        orgCollectionFlow(
            "medicalCases",
            MedicalCase::class.java,
            extraUidFilter = if (isServiceAdmin) null else uid
        ) { it.createdAt }

    fun observeActivities(): Flow<List<ActivityRecord>> =
        orgCollectionFlow("activities", ActivityRecord::class.java) { it.createdAt }

    fun observeContributions(uid: String, isFinanceAdmin: Boolean): Flow<List<ContributionRecord>> =
        orgCollectionFlow(
            "contributions",
            ContributionRecord::class.java,
            extraUidFilter = if (isFinanceAdmin) null else uid
        ) { it.createdAt }

    fun observeDonations(uid: String, isFinanceAdmin: Boolean): Flow<List<DonationRecord>> =
        orgCollectionFlow(
            "donations",
            DonationRecord::class.java,
            extraUidFilter = if (isFinanceAdmin) null else uid
        ) { it.createdAt }

    fun observeExpenses(): Flow<List<ExpenseRecord>> =
        orgCollectionFlow("expenses", ExpenseRecord::class.java) { it.createdAt }

    fun observeNotices(): Flow<List<NoticeRecord>> =
        orgCollectionFlow("notices", NoticeRecord::class.java) { it.createdAt }

    fun observeEvents(): Flow<List<EventRecord>> =
        orgCollectionFlow("events", EventRecord::class.java) { it.createdAt }

    fun observeChatDirectory(): Flow<List<ChatDirectoryEntry>> =
        orgCollectionFlow("chatDirectory", ChatDirectoryEntry::class.java) { it.createdAt }

    fun observeAllUsersForAdmin(): Flow<List<UserProfile>> =
        orgCollectionFlow("users", UserProfile::class.java) { it.createdAt }

    fun observeConversations(uid: String): Flow<List<ConversationRecord>> =
        db.collection("conversations")
            .whereEqualTo("organizationId", OrgConstants.ORG_ID)
            .whereArrayContains("participantIds", uid)
            .snapshots()
            .map { snap ->
                snap.toObjects(ConversationRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
            }

    fun observeMessages(uid: String, conversationId: String): Flow<List<ChatMessage>> =
        db.collection("messages")
            .whereEqualTo("organizationId", OrgConstants.ORG_ID)
            .whereArrayContains("participantIds", uid)
            .whereEqualTo("conversationId", conversationId)
            .snapshots()
            .map { snap ->
                snap.toObjects(ChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.createdAt ?: Timestamp(Long.MAX_VALUE / 2, 0) }
            }

    fun observeActiveCalls(): Flow<List<GroupCallRoom>> =
        orgCollectionFlow("calls", GroupCallRoom::class.java) { it.createdAt }

    fun observeNotifications(uid: String): Flow<List<NotificationRecord>> =
        db.collection("notifications")
            .whereEqualTo("organizationId", OrgConstants.ORG_ID)
            .whereIn("targetUserId", listOf(uid, "ALL"))
            .snapshots()
            .map { snap ->
                snap.toObjects(NotificationRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }

    // --- Helper to post in-app notification ---
    private suspend fun createNotification(
        targetUserId: String,
        title: String,
        body: String,
        category: String
    ) {
        try {
            val payload = mapOf(
                "organizationId" to OrgConstants.ORG_ID,
                "targetUserId" to targetUserId,
                "title" to title.take(160),
                "body" to body.take(500),
                "category" to category,
                "readBy" to emptyList<String>(),
                "createdAt" to FieldValue.serverTimestamp()
            )
            db.collection("notifications").document().set(payload).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "notifications")
        }
    }

    suspend fun markNotificationRead(notificationId: String): Result<Unit> {
        val path = "notifications/$notificationId"
        return try {
            val uid = requireUid()
            db.collection("notifications").document(notificationId)
                .update("readBy", FieldValue.arrayUnion(uid))
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- Services CRUD ---
    suspend fun saveServiceCategory(
        id: String?,
        title: String,
        titleBn: String,
        description: String,
        iconKey: String,
        active: Boolean,
        sortOrder: Long
    ): Result<Unit> {
        val docRef = if (id.isNullOrBlank()) db.collection("services").document()
        else db.collection("services").document(id)
        return try {
            requireUid()
            require(title.trim().isNotEmpty() && titleBn.trim().isNotEmpty()) { "সেবার নাম দিন" }
            if (id.isNullOrBlank()) {
                val payload = mapOf(
                    "organizationId" to OrgConstants.ORG_ID,
                    "title" to title.trim().take(120),
                    "titleBn" to titleBn.trim().take(120),
                    "description" to description.trim().take(400),
                    "iconKey" to iconKey.trim().ifBlank { "volunteer" },
                    "active" to active,
                    "sortOrder" to sortOrder.coerceIn(0L, 500L),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            } else {
                docRef.update(
                    mapOf(
                        "title" to title.trim().take(120),
                        "titleBn" to titleBn.trim().take(120),
                        "description" to description.trim().take(400),
                        "iconKey" to iconKey.trim().ifBlank { "volunteer" },
                        "active" to active,
                        "sortOrder" to sortOrder.coerceIn(0L, 500L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteServiceCategory(serviceId: String): Result<Unit> {
        val path = "services/$serviceId"
        return try {
            requireUid()
            db.collection("services").document(serviceId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    /**
     * Admin-triggered helper to populate the 15 official service categories into Firestore.
     */
    suspend fun setupOfficialServicesByAdmin(): Result<Unit> {
        return try {
            requireUid()
            val defaults = listOf(
                Triple("Blood Donation", "রক্তদান", "blood"),
                Triple("Medical Assistance", "চিকিৎসা সহায়তা", "medical"),
                Triple("Food Distribution", "খাদ্য বিতরণ", "food"),
                Triple("Education Assistance", "শিক্ষা সহায়তা", "education"),
                Triple("Winter Clothing Distribution", "শীতবস্ত্র বিতরণ", "winter"),
                Triple("Relief Distribution", "ত্রাণ বিতরণ", "relief"),
                Triple("Emergency Assistance", "জরুরি সহায়তা", "emergency"),
                Triple("Gallery", "গ্যালারি", "gallery"),
                Triple("Islamic Topics", "ইসলামিক বিষয়", "islamic"),
                Triple("Help for Poor Families", "দরিদ্র পরিবার সহায়তা", "family"),
                Triple("Construction Assistance", "নির্মাণ ও সেবা সহায়তা", "construction"),
                Triple("Environmental Activities", "পরিবেশ কার্যক্রম", "environment"),
                Triple("Volunteer Activities", "স্বেচ্ছাসেবক কার্যক্রম", "volunteer"),
                Triple("Other Humanitarian Services", "অন্যান্য মানবিক সেবা", "other"),
                Triple("Marfat AI System Controller", "মারফতি এআই সহায়ক", "ai")
            )
            defaults.forEachIndexed { idx, (en, bn, icon) ->
                val ref = db.collection("services").document("svc_${idx + 1}_$icon")
                ref.set(
                    mapOf(
                        "organizationId" to OrgConstants.ORG_ID,
                        "title" to en,
                        "titleBn" to bn,
                        "description" to "$bn — মানবতার সেবায় নিবেদিত কার্যক্রম",
                        "iconKey" to icon,
                        "active" to true,
                        "sortOrder" to (idx + 1).toLong(),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "services")
            Result.failure(e)
        }
    }

    // --- Service Requests & Medical Cases ---
    suspend fun submitServiceRequest(
        requesterName: String,
        serviceId: String,
        serviceTitle: String,
        details: String,
        location: String,
        contactPhone: String
    ): Result<Unit> {
        val docRef = db.collection("serviceRequests").document()
        return try {
            val uid = requireUid()
            require(details.trim().length >= 3) { "বিস্তারিত বিবরণ লিখুন" }
            require(contactPhone.trim().length >= 5) { "যোগাযোগের নম্বর দিন" }
            docRef.set(
                mapOf(
                    "organizationId" to OrgConstants.ORG_ID,
                    "userId" to uid,
                    "requesterName" to requesterName.trim().take(100),
                    "serviceId" to serviceId.trim(),
                    "serviceTitle" to serviceTitle.trim().take(120),
                    "details" to details.trim().take(1000),
                    "location" to location.trim().take(200),
                    "contactPhone" to contactPhone.trim().take(30),
                    "status" to "pending",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            createNotification("ALL", "নতুন সেবার অনুরোধ", "$serviceTitle: ${requesterName.trim()}", "service")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun updateServiceRequestStatus(requestId: String, status: String): Result<Unit> {
        val path = "serviceRequests/$requestId"
        return try {
            requireUid()
            db.collection("serviceRequests").document(requestId)
                .update(mapOf("status" to status, "updatedAt" to FieldValue.serverTimestamp()))
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun submitMedicalCase(
        patientName: String,
        diagnosis: String,
        hospital: String,
        estimatedCost: Double,
        contactPhone: String,
        documentUrl: String?
    ): Result<Unit> {
        val docRef = db.collection("medicalCases").document()
        return try {
            val uid = requireUid()
            require(patientName.trim().isNotEmpty()) { "রোগীর নাম লিখুন" }
            require(diagnosis.trim().length >= 2) { "রোগের বিবরণ লিখুন" }
            val payload = mutableMapOf<String, Any>(
                "organizationId" to OrgConstants.ORG_ID,
                "userId" to uid,
                "patientName" to patientName.trim().take(120),
                "diagnosis" to diagnosis.trim().take(500),
                "hospital" to hospital.trim().take(150),
                "estimatedCost" to estimatedCost.coerceAtLeast(0.0),
                "contactPhone" to contactPhone.trim().take(30),
                "status" to "pending",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!documentUrl.isNullOrBlank()) {
                payload["documentUrl"] = documentUrl.trim().take(500)
            }
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    // --- Members, Positions & Volunteers ---
    suspend fun saveMember(
        id: String?,
        name: String,
        photoUrl: String?,
        phone: String,
        email: String,
        bloodGroup: String,
        position: String,
        joiningDate: String,
        address: String,
        status: String
    ): Result<Unit> {
        val docRef = if (id.isNullOrBlank()) db.collection("members").document()
        else db.collection("members").document(id)
        val publicRef = db.collection("memberPublics").document(docRef.id)
        return try {
            requireUid()
            require(name.trim().isNotEmpty()) { "সদস্যের নাম দিন" }
            require(phone.trim().length >= 5) { "সঠিক মোবাইল নম্বর দিন" }

            if (id.isNullOrBlank()) {
                val payload = mutableMapOf<String, Any>(
                    "organizationId" to OrgConstants.ORG_ID,
                    "name" to name.trim().take(100),
                    "phone" to phone.trim().take(30),
                    "email" to email.trim().take(150),
                    "bloodGroup" to bloodGroup.trim().take(10),
                    "position" to position.trim().take(100),
                    "joiningDate" to joiningDate.trim().take(40),
                    "address" to address.trim().take(300),
                    "status" to status,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (!photoUrl.isNullOrBlank()) payload["photoURL"] = photoUrl.trim().take(500)
                docRef.set(payload).await()

                val publicPayload = mutableMapOf<String, Any>(
                    "organizationId" to OrgConstants.ORG_ID,
                    "name" to name.trim().take(100),
                    "bloodGroup" to bloodGroup.trim().take(10),
                    "position" to position.trim().take(100),
                    "joiningDate" to joiningDate.trim().take(40),
                    "status" to status,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (!photoUrl.isNullOrBlank()) publicPayload["photoURL"] = photoUrl.trim().take(500)
                publicRef.set(publicPayload).await()
            } else {
                val updates = mutableMapOf<String, Any>(
                    "name" to name.trim().take(100),
                    "phone" to phone.trim().take(30),
                    "email" to email.trim().take(150),
                    "bloodGroup" to bloodGroup.trim().take(10),
                    "position" to position.trim().take(100),
                    "joiningDate" to joiningDate.trim().take(40),
                    "address" to address.trim().take(300),
                    "status" to status,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (!photoUrl.isNullOrBlank()) updates["photoURL"] = photoUrl.trim().take(500)
                docRef.update(updates).await()

                val publicUpdates = mutableMapOf<String, Any>(
                    "name" to name.trim().take(100),
                    "bloodGroup" to bloodGroup.trim().take(10),
                    "position" to position.trim().take(100),
                    "joiningDate" to joiningDate.trim().take(40),
                    "status" to status,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (!photoUrl.isNullOrBlank()) publicUpdates["photoURL"] = photoUrl.trim().take(500)
                publicRef.update(publicUpdates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun toggleMemberStatus(memberId: String, newStatus: String): Result<Unit> {
        return try {
            requireUid()
            val ts = FieldValue.serverTimestamp()
            db.collection("members").document(memberId).update(mapOf("status" to newStatus, "updatedAt" to ts)).await()
            db.collection("memberPublics").document(memberId).update(mapOf("status" to newStatus, "updatedAt" to ts)).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "members/$memberId")
            Result.failure(e)
        }
    }

    suspend fun savePosition(title: String, description: String, rank: Long): Result<Unit> {
        val docRef = db.collection("positions").document()
        return try {
            requireUid()
            require(title.trim().isNotEmpty()) { "পদবির নাম লিখুন" }
            docRef.set(
                mapOf(
                    "organizationId" to OrgConstants.ORG_ID,
                    "title" to title.trim().take(100),
                    "description" to description.trim().take(300),
                    "rank" to rank.coerceIn(0L, 1000L),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun saveVolunteer(
        id: String?,
        name: String,
        photoUrl: String?,
        phone: String,
        skills: String,
        availability: String,
        bloodGroup: String,
        joiningDate: String,
        status: String
    ): Result<Unit> {
        val docRef = if (id.isNullOrBlank()) db.collection("volunteers").document()
        else db.collection("volunteers").document(id)
        val publicRef = db.collection("volunteerPublics").document(docRef.id)
        return try {
            val uid = requireUid()
            require(name.trim().isNotEmpty()) { "নাম লিখুন" }
            require(phone.trim().length >= 5) { "মোবাইল নম্বর লিখুন" }
            val cleanSkills = skills.trim().ifBlank { "সাধারণ সেবা" }.take(200)
            val cleanAvail = availability.trim().ifBlank { "সার্বক্ষণিক" }.take(100)
            if (id.isNullOrBlank()) {
                val payload = mutableMapOf<String, Any>(
                    "organizationId" to OrgConstants.ORG_ID,
                    "userId" to uid,
                    "name" to name.trim().take(100),
                    "phone" to phone.trim().take(30),
                    "skills" to cleanSkills,
                    "availability" to cleanAvail,
                    "bloodGroup" to bloodGroup.trim().take(10),
                    "joiningDate" to joiningDate.trim().take(40),
                    "status" to status,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (!photoUrl.isNullOrBlank()) payload["photoURL"] = photoUrl.trim().take(500)
                docRef.set(payload).await()

                val publicPayload = mutableMapOf<String, Any>(
                    "organizationId" to OrgConstants.ORG_ID,
                    "name" to name.trim().take(100),
                    "skills" to cleanSkills,
                    "availability" to cleanAvail,
                    "bloodGroup" to bloodGroup.trim().take(10),
                    "joiningDate" to joiningDate.trim().take(40),
                    "status" to status,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (!photoUrl.isNullOrBlank()) publicPayload["photoURL"] = photoUrl.trim().take(500)
                publicRef.set(publicPayload).await()
            } else {
                val updates = mutableMapOf<String, Any>(
                    "name" to name.trim().take(100),
                    "phone" to phone.trim().take(30),
                    "skills" to cleanSkills,
                    "availability" to cleanAvail,
                    "bloodGroup" to bloodGroup.trim().take(10),
                    "joiningDate" to joiningDate.trim().take(40),
                    "status" to status,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (!photoUrl.isNullOrBlank()) updates["photoURL"] = photoUrl.trim().take(500)
                docRef.update(updates).await()

                val publicUpdates = mutableMapOf<String, Any>(
                    "name" to name.trim().take(100),
                    "skills" to cleanSkills,
                    "availability" to cleanAvail,
                    "bloodGroup" to bloodGroup.trim().take(10),
                    "joiningDate" to joiningDate.trim().take(40),
                    "status" to status,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (!photoUrl.isNullOrBlank()) publicUpdates["photoURL"] = photoUrl.trim().take(500)
                if (publicRef.get().await().exists()) {
                    publicRef.update(publicUpdates).await()
                } else {
                    publicRef.set(
                        publicUpdates + mapOf(
                            "organizationId" to OrgConstants.ORG_ID,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun toggleVolunteerStatus(volunteerId: String, newStatus: String): Result<Unit> {
        val path = "volunteers/$volunteerId"
        return try {
            requireUid()
            val ts = FieldValue.serverTimestamp()
            db.collection("volunteers").document(volunteerId)
                .update(mapOf("status" to newStatus, "updatedAt" to ts))
                .await()
            db.collection("volunteerPublics").document(volunteerId)
                .update(mapOf("status" to newStatus, "updatedAt" to ts))
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- Blood Donors & Requests ---
    suspend fun registerBloodDonor(
        donorName: String,
        photoUrl: String?,
        bloodGroup: String,
        phone: String,
        donationCount: Long,
        lastDonation: String,
        available: Boolean
    ): Result<Unit> {
        val uid = try { requireUid() } catch (e: Exception) { return Result.failure(e) }
        val docRef = db.collection("bloodDonors").document(uid)
        return try {
            require(donorName.trim().isNotEmpty() && bloodGroup.isNotBlank()) { "নাম ও রক্তের গ্রুপ দিন" }
            val existing = docRef.get().await()
            if (!existing.exists()) {
                val payload = mutableMapOf<String, Any>(
                    "organizationId" to OrgConstants.ORG_ID,
                    "userId" to uid,
                    "donorName" to donorName.trim().take(100),
                    "bloodGroup" to bloodGroup.trim().take(10),
                    "phone" to phone.trim().take(30),
                    "donationCount" to donationCount.coerceIn(0L, 500L),
                    "lastDonation" to lastDonation.trim().take(40),
                    "available" to available,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (!photoUrl.isNullOrBlank()) payload["photoURL"] = photoUrl.trim().take(500)
                docRef.set(payload).await()
            } else {
                val updates = mutableMapOf<String, Any>(
                    "donorName" to donorName.trim().take(100),
                    "bloodGroup" to bloodGroup.trim().take(10),
                    "phone" to phone.trim().take(30),
                    "donationCount" to donationCount.coerceIn(0L, 500L),
                    "lastDonation" to lastDonation.trim().take(40),
                    "available" to available,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (!photoUrl.isNullOrBlank()) updates["photoURL"] = photoUrl.trim().take(500)
                docRef.update(updates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun createBloodRequest(
        patientName: String,
        bloodGroup: String,
        hospital: String,
        location: String,
        requiredDate: String,
        units: Long,
        contact: String,
        urgency: String
    ): Result<Unit> {
        val docRef = db.collection("bloodRequests").document()
        return try {
            val uid = requireUid()
            require(patientName.trim().isNotEmpty() && hospital.trim().isNotEmpty()) { "রোগী ও হাসপাতালের নাম দিন" }
            require(contact.trim().length >= 5) { "যোগাযোগের নম্বর দিন" }
            docRef.set(
                mapOf(
                    "organizationId" to OrgConstants.ORG_ID,
                    "userId" to uid,
                    "patientName" to patientName.trim().take(120),
                    "bloodGroup" to bloodGroup.trim().take(10),
                    "hospital" to hospital.trim().take(150),
                    "location" to location.trim().take(200),
                    "requiredDate" to requiredDate.trim().take(40),
                    "units" to units.coerceIn(1L, 50L),
                    "contact" to contact.trim().take(30),
                    "urgency" to urgency,
                    "status" to "open",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            createNotification(
                "ALL",
                "জরুরি রক্তের প্রয়োজন ($bloodGroup)",
                "$patientName - $hospital ($units ব্যাগ)",
                "blood"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun updateBloodRequestStatus(requestId: String, status: String): Result<Unit> {
        val path = "bloodRequests/$requestId"
        return try {
            requireUid()
            db.collection("bloodRequests").document(requestId)
                .update(mapOf("status" to status, "updatedAt" to FieldValue.serverTimestamp()))
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- Activities ---
    suspend fun saveActivity(
        id: String?,
        title: String,
        description: String,
        category: String,
        imageUrl: String?,
        date: String,
        location: String,
        participants: Long,
        beneficiaries: Long,
        budget: Double,
        status: String
    ): Result<Unit> {
        val docRef = if (id.isNullOrBlank()) db.collection("activities").document()
        else db.collection("activities").document(id)
        return try {
            requireUid()
            require(title.trim().isNotEmpty() && description.trim().isNotEmpty()) { "শিরোনাম ও বিবরণ দিন" }
            if (id.isNullOrBlank()) {
                val payload = mutableMapOf<String, Any>(
                    "organizationId" to OrgConstants.ORG_ID,
                    "title" to title.trim().take(160),
                    "description" to description.trim().take(2000),
                    "category" to category.trim().take(100),
                    "date" to date.trim().take(40),
                    "location" to location.trim().take(200),
                    "participants" to participants.coerceAtLeast(0L),
                    "beneficiaries" to beneficiaries.coerceAtLeast(0L),
                    "budget" to budget.coerceAtLeast(0.0),
                    "status" to status,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (!imageUrl.isNullOrBlank()) payload["imageUrl"] = imageUrl.trim().take(500)
                docRef.set(payload).await()
                createNotification("ALL", "নতুন কার্যক্রম: ${title.trim()}", location.trim(), "event")
            } else {
                val updates = mutableMapOf<String, Any>(
                    "title" to title.trim().take(160),
                    "description" to description.trim().take(2000),
                    "category" to category.trim().take(100),
                    "date" to date.trim().take(40),
                    "location" to location.trim().take(200),
                    "participants" to participants.coerceAtLeast(0L),
                    "beneficiaries" to beneficiaries.coerceAtLeast(0L),
                    "budget" to budget.coerceAtLeast(0.0),
                    "status" to status,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (!imageUrl.isNullOrBlank()) updates["imageUrl"] = imageUrl.trim().take(500)
                docRef.update(updates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    // --- Finance (Contributions, Donations, Expenses) ---
    suspend fun addContribution(
        targetUserId: String,
        memberName: String,
        expectedAmount: Double,
        paidAmount: Double,
        month: String,
        paymentDate: String,
        paymentMethod: String
    ): Result<Unit> {
        val docRef = db.collection("contributions").document()
        return try {
            val uid = requireUid()
            val ownerId = targetUserId.ifBlank { uid }
            val due = (expectedAmount - paidAmount).coerceAtLeast(0.0)
            docRef.set(
                mapOf(
                    "organizationId" to OrgConstants.ORG_ID,
                    "userId" to ownerId,
                    "memberName" to memberName.trim().take(100),
                    "expectedAmount" to expectedAmount.coerceAtLeast(0.0),
                    "paidAmount" to paidAmount.coerceAtLeast(0.0),
                    "dueAmount" to due,
                    "month" to month.trim().take(40),
                    "paymentDate" to paymentDate.trim().take(40),
                    "paymentMethod" to paymentMethod.trim().take(60),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            createNotification(ownerId, "চাঁদা/পেমেন্ট আপডেট", "$month: ৳${paidAmount.toInt()} পরিশোধিত", "payment")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun addDonation(
        targetUserId: String,
        donorName: String,
        amount: Double,
        purpose: String,
        paymentMethod: String,
        donationDate: String
    ): Result<Unit> {
        val docRef = db.collection("donations").document()
        return try {
            val uid = requireUid()
            require(amount > 0.0) { "অনুদানের পরিমাণ ০-এর বেশি হতে হবে" }
            docRef.set(
                mapOf(
                    "organizationId" to OrgConstants.ORG_ID,
                    "userId" to targetUserId.ifBlank { uid },
                    "donorName" to donorName.trim().take(100),
                    "amount" to amount,
                    "purpose" to purpose.trim().take(200),
                    "paymentMethod" to paymentMethod.trim().take(60),
                    "donationDate" to donationDate.trim().take(40),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            createNotification("ALL", "নতুন অনুদান প্রাপ্তি", "$donorName - ৳${amount.toInt()} ($purpose)", "payment")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun addExpense(
        title: String,
        category: String,
        amount: Double,
        expenseDate: String,
        approvedBy: String,
        notes: String
    ): Result<Unit> {
        val docRef = db.collection("expenses").document()
        return try {
            requireUid()
            require(amount > 0.0) { "ব্যয়ের পরিমাণ ০-এর বেশি হতে হবে" }
            val payload = mutableMapOf<String, Any>(
                "organizationId" to OrgConstants.ORG_ID,
                "title" to title.trim().take(150),
                "category" to category.trim().take(100),
                "amount" to amount,
                "expenseDate" to expenseDate.trim().take(40),
                "approvedBy" to approvedBy.trim().take(100),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (notes.isNotBlank()) payload["notes"] = notes.trim().take(500)
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    // --- Notices & Events ---
    suspend fun createNotice(
        title: String,
        body: String,
        noticeType: String,
        authorName: String,
        pinned: Boolean
    ): Result<Unit> {
        val docRef = db.collection("notices").document()
        return try {
            requireUid()
            require(title.trim().isNotEmpty() && body.trim().isNotEmpty()) { "শিরোনাম ও বিবরণ দিন" }
            docRef.set(
                mapOf(
                    "organizationId" to OrgConstants.ORG_ID,
                    "title" to title.trim().take(160),
                    "body" to body.trim().take(2000),
                    "noticeType" to noticeType,
                    "authorName" to authorName.trim().take(100),
                    "pinned" to pinned,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            val cat = if (noticeType == "announcement") "announcement" else "notice"
            createNotification("ALL", title.trim(), body.trim().take(180), cat)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun createEvent(
        title: String,
        description: String,
        eventType: String,
        date: String,
        time: String,
        location: String
    ): Result<Unit> {
        val docRef = db.collection("events").document()
        return try {
            requireUid()
            require(title.trim().isNotEmpty() && date.trim().isNotEmpty()) { "ইভেন্টের নাম ও তারিখ দিন" }
            val payload = mutableMapOf<String, Any>(
                "organizationId" to OrgConstants.ORG_ID,
                "title" to title.trim().take(150),
                "description" to description.trim().take(1000),
                "eventType" to eventType,
                "date" to date.trim().take(40),
                "location" to location.trim().take(200),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (time.isNotBlank()) payload["time"] = time.trim().take(40)
            docRef.set(payload).await()
            createNotification("ALL", "আসন্ন ইভেন্ট: ${title.trim()}", "$date — $location", "event")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    // --- 1:1 Messaging & Group Calls ---
    suspend fun getOrCreateConversation(
        myProfile: UserProfile,
        otherUser: ChatDirectoryEntry
    ): Result<String> {
        val uid = myProfile.userId
        val otherId = otherUser.userId
        val pair = listOf(uid, otherId).sorted()
        val convId = "conv_${pair[0]}_${pair[1]}".take(128)
        val convRef = db.collection("conversations").document(convId)
        return try {
            requireUid()
            val existing = convRef.get().await()
            if (!existing.exists()) {
                convRef.set(
                    mapOf(
                        "organizationId" to OrgConstants.ORG_ID,
                        "participantIds" to pair,
                        "participantNames" to mapOf(uid to myProfile.name, otherId to otherUser.name),
                        "participantPhotos" to mapOf(uid to myProfile.photoURL, otherId to otherUser.photoURL),
                        "lastMessage" to "",
                        "lastSenderId" to uid,
                        "unreadBy" to emptyList<String>(),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(convId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, convRef.path)
            Result.failure(e)
        }
    }

    suspend fun sendChatMessage(
        conversationId: String,
        participantIds: List<String>,
        senderName: String,
        text: String,
        imageUrl: String?
    ): Result<Unit> {
        val msgRef = db.collection("messages").document()
        return try {
            val uid = requireUid()
            val cleanText = text.trim()
            require(cleanText.isNotEmpty() || !imageUrl.isNullOrBlank()) { "বার্তা বা ছবি দিন" }
            val payload = mutableMapOf<String, Any>(
                "organizationId" to OrgConstants.ORG_ID,
                "conversationId" to conversationId,
                "participantIds" to participantIds,
                "senderId" to uid,
                "senderName" to senderName.trim().take(100),
                "seenBy" to listOf(uid),
                "createdAt" to FieldValue.serverTimestamp()
            )
            if (cleanText.isNotEmpty()) payload["text"] = cleanText.take(2000)
            if (!imageUrl.isNullOrBlank()) payload["imageUrl"] = imageUrl.trim().take(500)
            msgRef.set(payload).await()

            val others = participantIds.filter { it != uid }
            val preview = if (cleanText.isNotEmpty()) cleanText.take(120) else "ছবি পাঠানো হয়েছে"
            db.collection("conversations").document(conversationId).update(
                mapOf(
                    "lastMessage" to preview,
                    "lastSenderId" to uid,
                    "unreadBy" to others,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            others.forEach { target ->
                createNotification(target, "নতুন বার্তা: $senderName", preview, "message")
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, msgRef.path)
            Result.failure(e)
        }
    }

    suspend fun markConversationMessagesSeen(conversationId: String, messages: List<ChatMessage>): Result<Unit> {
        return try {
            val uid = requireUid()
            messages.filter { uid !in it.seenBy }.forEach { msg ->
                if (msg.id.isNotBlank()) {
                    db.collection("messages").document(msg.id)
                        .update("seenBy", FieldValue.arrayUnion(uid))
                        .await()
                }
            }
            db.collection("conversations").document(conversationId)
                .update("unreadBy", FieldValue.arrayRemove(uid))
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "conversations/$conversationId")
            Result.failure(e)
        }
    }

    suspend fun startGroupCall(title: String, hostName: String, callType: String): Result<String> {
        val docRef = db.collection("calls").document()
        return try {
            val uid = requireUid()
            docRef.set(
                mapOf(
                    "organizationId" to OrgConstants.ORG_ID,
                    "title" to title.trim().ifBlank { "সংগঠন গ্রুপ কল" }.take(120),
                    "hostId" to uid,
                    "hostName" to hostName.trim().take(100),
                    "callType" to if (callType == "audio") "audio" else "video",
                    "activeParticipantIds" to listOf(uid),
                    "status" to "active",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            createNotification("ALL", "গ্রুপ কল শুরু হয়েছে", "$hostName কল শুরু করেছেন: $title", "event")
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun joinOrLeaveGroupCall(callId: String, join: Boolean): Result<Unit> {
        val path = "calls/$callId"
        return try {
            val uid = requireUid()
            val op = if (join) FieldValue.arrayUnion(uid) else FieldValue.arrayRemove(uid)
            db.collection("calls").document(callId)
                .update(mapOf("activeParticipantIds" to op, "updatedAt" to FieldValue.serverTimestamp()))
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun endGroupCall(callId: String): Result<Unit> {
        val path = "calls/$callId"
        return try {
            requireUid()
            db.collection("calls").document(callId)
                .update(mapOf("status" to "ended", "updatedAt" to FieldValue.serverTimestamp()))
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- Real-Time AI Daily Quota & Admin Limit ---
    fun observeDailyAiUsage(uid: String, dateKey: String): Flow<AiDailyUsage?> =
        db.collection("aiUsage").document("${uid}_${dateKey}")
            .snapshots()
            .map { snap ->
                if (snap.exists()) {
                    snap.toObject(AiDailyUsage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                } else null
            }

    suspend fun incrementAiUsage(uid: String, dateKey: String, isGemini: Boolean): Result<Unit> {
        val docRef = db.collection("aiUsage").document("${uid}_${dateKey}")
        return try {
            requireUid()
            db.runTransaction { tx ->
                val snap = tx.get(docRef)
                val ts = FieldValue.serverTimestamp()
                if (!snap.exists()) {
                    tx.set(
                        docRef,
                        mapOf(
                            "organizationId" to OrgConstants.ORG_ID,
                            "userId" to uid,
                            "dateKey" to dateKey,
                            "geminiCount" to if (isGemini) 1L else 0L,
                            "ollamaCount" to if (isGemini) 0L else 1L,
                            "createdAt" to ts,
                            "updatedAt" to ts
                        )
                    )
                } else {
                    val curGemini = snap.getLong("geminiCount") ?: 0L
                    val curOllama = snap.getLong("ollamaCount") ?: 0L
                    tx.update(
                        docRef,
                        mapOf(
                            "geminiCount" to if (isGemini) curGemini + 1L else curGemini,
                            "ollamaCount" to if (isGemini) curOllama else curOllama + 1L,
                            "updatedAt" to ts
                        )
                    )
                }
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun updateDailyGeminiLimit(newLimit: Long): Result<Unit> {
        val docRef = db.collection("organizations").document(OrgConstants.ORG_ID)
        return try {
            requireUid()
            val clamped = newLimit.coerceIn(1L, 500L)
            docRef.update(
                mapOf(
                    "dailyGeminiLimit" to clamped,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    // --- Zakat & Relief Fund Records ---
    fun observeZakatRecords(uid: String, isFinanceAdmin: Boolean): Flow<List<ZakatRecord>> =
        orgCollectionFlow(
            "zakatRecords",
            ZakatRecord::class.java,
            extraUidFilter = if (isFinanceAdmin) null else uid
        ) { it.createdAt }

    suspend fun submitZakatRecord(
        donorName: String,
        category: String,
        netWealth: Double,
        calculatedZakat: Double,
        amount: Double,
        notes: String
    ): Result<Unit> {
        val docRef = db.collection("zakatRecords").document()
        return try {
            val uid = requireUid()
            require(amount > 0.0) { "জাকাত বা সাদাকার পরিমাণ ০-এর বেশি হতে হবে" }
            val cleanCat = if (category in listOf("zakat", "sadaqah", "fitrah")) category else "zakat"
            docRef.set(
                mapOf(
                    "organizationId" to OrgConstants.ORG_ID,
                    "userId" to uid,
                    "donorName" to donorName.trim().take(100),
                    "category" to cleanCat,
                    "netWealth" to netWealth.coerceAtLeast(0.0),
                    "calculatedZakat" to calculatedZakat.coerceAtLeast(0.0),
                    "amount" to amount.coerceAtLeast(0.0),
                    "notes" to notes.trim().take(400),
                    "status" to "pledged",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun verifyZakatRecord(recordId: String): Result<Unit> {
        val path = "zakatRecords/$recordId"
        return try {
            requireUid()
            db.collection("zakatRecords").document(recordId)
                .update(mapOf("status" to "verified", "updatedAt" to FieldValue.serverTimestamp()))
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- Relief Distribution Beneficiary Verification Tracker ---
    fun observeReliefDistributions(): Flow<List<ReliefDistribution>> =
        orgCollectionFlow("reliefDistributions", ReliefDistribution::class.java) { it.createdAt }

    suspend fun submitReliefDistribution(
        reporterName: String,
        beneficiaryName: String,
        contactSuffix: String,
        familySize: Long,
        aidType: String,
        quantity: String,
        location: String,
        distributionDate: String,
        proofPhotoUrl: String?
    ): Result<Unit> {
        val docRef = db.collection("reliefDistributions").document()
        return try {
            val uid = requireUid()
            require(beneficiaryName.trim().isNotEmpty()) { "উপকারভোগীর নাম লিখুন" }
            require(aidType.trim().isNotEmpty() && quantity.trim().isNotEmpty()) { "ত্রাণের ধরন ও পরিমাণ লিখুন" }
            val payload = mutableMapOf<String, Any>(
                "organizationId" to OrgConstants.ORG_ID,
                "userId" to uid,
                "reporterName" to reporterName.trim().take(100),
                "beneficiaryName" to beneficiaryName.trim().take(120),
                "contactSuffix" to contactSuffix.trim().take(20),
                "familySize" to familySize.coerceIn(1L, 50L),
                "aidType" to aidType.trim().take(120),
                "quantity" to quantity.trim().take(120),
                "location" to location.trim().take(200),
                "distributionDate" to distributionDate.trim().take(40),
                "verifiedBy" to "",
                "status" to "pending",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!proofPhotoUrl.isNullOrBlank()) payload["proofPhotoUrl"] = proofPhotoUrl.trim().take(500)
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun updateReliefStatus(
        distributionId: String,
        status: String,
        verifierName: String
    ): Result<Unit> {
        val path = "reliefDistributions/$distributionId"
        return try {
            requireUid()
            val cleanStatus = if (status in listOf("verified", "distributed")) status else "verified"
            db.collection("reliefDistributions").document(distributionId)
                .update(
                    mapOf(
                        "status" to cleanStatus,
                        "verifiedBy" to verifierName.trim().take(100),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun checkFirestoreHealth(): Pair<Boolean, String> {
        return try {
            requireUid()
            val orgSnap = db.collection("organizations").document(OrgConstants.ORG_ID).get().await()
            if (orgSnap.exists()) {
                true to "Cloud Firestore সক্রিয় (সংগঠনের মূল তথ্য সংযুক্ত)"
            } else {
                val svcSnap = db.collection("services")
                    .whereEqualTo("organizationId", OrgConstants.ORG_ID)
                    .limit(1)
                    .get()
                    .await()
                true to "Cloud Firestore সক্রিয় (${svcSnap.size()} সেবা ডকুমেন্ট পরীক্ষিত)"
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            false to "Firestore ত্রুটি: ${unwrapFirestoreStreamError(e, e.localizedMessage ?: "সংযোগ ব্যর্থ")}"
        }
    }
}
