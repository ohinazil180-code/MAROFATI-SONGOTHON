package com.example.data.repository

import android.content.Context
import com.example.BuildConfig
import com.example.data.model.OrgConstants
import com.example.data.model.OrganizationStats
import com.example.data.model.UserProfile
import com.example.data.remote.FirestoreProvider
import com.example.data.remote.OperationType
import com.example.data.remote.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { auth ->
        trySend(auth.currentUser)
    }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

sealed interface ProfileLoadState {
    data object Loading : ProfileLoadState
    data object NeedsOnboarding : ProfileLoadState
    data class Ready(val profile: UserProfile) : ProfileLoadState
    data class Error(val message: String) : ProfileLoadState
}

object PendingRegistrationStore {
    private val _isRegistering = kotlinx.coroutines.flow.MutableStateFlow(false)
    val isRegistering: kotlinx.coroutines.flow.StateFlow<Boolean> = _isRegistering

    @Volatile
    var pendingName: String = ""
        private set

    @Volatile
    var pendingPhone: String = ""
        private set

    fun begin(name: String, phone: String) {
        pendingName = name
        pendingPhone = phone
        _isRegistering.value = true
    }

    fun finish() {
        _isRegistering.value = false
    }

    fun clearAll() {
        pendingName = ""
        pendingPhone = ""
        _isRegistering.value = false
    }
}

class AuthRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(FirestoreProvider.get(context))

    private fun requireUid(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("ব্যবহারকারী লগইন করা নেই।")

    fun observeUserProfile(uid: String): Flow<ProfileLoadState> = flow {
        if (uid.isBlank()) {
            emit(ProfileLoadState.Error("অবৈধ ব্যবহারকারী আইডি"))
            return@flow
        }
        val docRef = db.collection("users").document(uid)
        docRef.snapshots()
            .map { snapshot ->
                if (!snapshot.exists()) {
                    ProfileLoadState.NeedsOnboarding
                } else {
                    val profile = snapshot.toObject(
                        UserProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                    if (profile == null) {
                        ProfileLoadState.NeedsOnboarding
                    } else {
                        val userEmail = (profile.email).trim()
                        val isSuperAdminEmail = userEmail.equals("rahimabashir1990@gmail.com", ignoreCase = true) ||
                                                userEmail.equals("rahimabasir1990@gmail.com", ignoreCase = true)
                        if (isSuperAdminEmail && (profile.role != "super_admin" || profile.status != "active")) {
                            db.collection("users").document(uid).update(
                                mapOf(
                                    "role" to "super_admin",
                                    "permissions" to OrgConstants.ALL_PERMISSIONS.map { it.first },
                                    "status" to "active",
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            )
                            db.collection("chatDirectory").document(uid).set(
                                mapOf(
                                    "userId" to uid,
                                    "name" to profile.name,
                                    "role" to "super_admin",
                                    "status" to "active",
                                    "organizationId" to OrgConstants.ORG_ID,
                                    "updatedAt" to FieldValue.serverTimestamp()
                                ),
                                com.google.firebase.firestore.SetOptions.merge()
                            )
                        }
                        ProfileLoadState.Ready(
                            if (isSuperAdminEmail) profile.copy(
                                role = "super_admin",
                                status = "active",
                                permissions = OrgConstants.ALL_PERMISSIONS.map { it.first }
                            ) else profile
                        )
                    }
                }
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<com.google.firebase.firestore.FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val ex = firestoreError ?: (error as? Exception)
                if (ex != null && auth.currentUser?.uid == uid) {
                    handleFirestoreError(ex, OperationType.GET, "users/$uid")
                }
                emit(ProfileLoadState.Error((firestoreError ?: error).localizedMessage ?: "প্রোফাইল লোড করা যায়নি"))
            }
            .collect { emit(it) }
    }

    suspend fun completeRegistration(
        name: String,
        phone: String,
        photoUrl: String?
    ): Result<Unit> {
        val user = auth.currentUser ?: return Result.failure(IllegalStateException("লগইন সেশন পাওয়া যায়নি"))
        val uid = user.uid
        val path = "users/$uid"
        return try {
            val cleanName = name.trim()
            val cleanPhone = phone.trim()
            require(cleanName.isNotEmpty() && cleanName.length <= 100) { "সঠিক নাম লিখুন" }
            require(cleanPhone.length in 5..30) { "সঠিক মোবাইল নম্বর লিখুন" }

            val email = (user.email ?: "").trim()
            val isSuperAdminEmail = email.equals("rahimabashir1990@gmail.com", ignoreCase = true) ||
                                    email.equals("rahimabasir1990@gmail.com", ignoreCase = true)
            val assignedRole = if (isSuperAdminEmail) "super_admin" else "member"
            val assignedPermissions = if (isSuperAdminEmail) OrgConstants.ALL_PERMISSIONS.map { it.first } else emptyList()

            val userPayload = mutableMapOf<String, Any>(
                "userId" to uid,
                "name" to cleanName,
                "email" to email.ifBlank { "$uid@google-user.local" },
                "phone" to cleanPhone,
                "organizationId" to OrgConstants.ORG_ID,
                "role" to assignedRole,
                "permissions" to assignedPermissions,
                "status" to "active",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!photoUrl.isNullOrBlank()) {
                userPayload["photoURL"] = photoUrl.trim().take(500)
            }

            db.collection("users").document(uid).set(userPayload).await()

            val dirPayload = mutableMapOf<String, Any>(
                "userId" to uid,
                "name" to cleanName,
                "role" to assignedRole,
                "status" to "active",
                "organizationId" to OrgConstants.ORG_ID,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!photoUrl.isNullOrBlank()) {
                dirPayload["photoURL"] = photoUrl.trim().take(500)
            }
            db.collection("chatDirectory").document(uid).set(dirPayload).await()

            if (isSuperAdminEmail) {
                ensureOrganizationDocument(uid)
            }

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun ensureOrganizationDocument(superAdminUid: String) {
        val orgRef = db.collection("organizations").document(OrgConstants.ORG_ID)
        try {
            val existing = orgRef.get().await()
            if (!existing.exists()) {
                val configuredSecretUid = BuildConfig.SUPER_ADMIN_UID.trim()
                    .takeIf { it.isNotBlank() && !it.startsWith("MY_") }
                    ?: superAdminUid
                val payload = mapOf(
                    "organizationId" to OrgConstants.ORG_ID,
                    "name" to OrgConstants.ORG_NAME,
                    "tagline" to OrgConstants.ORG_TAGLINE,
                    "motto" to OrgConstants.ORG_MOTTO,
                    "superAdminUid" to configuredSecretUid,
                    "totalMembers" to 0L,
                    "totalVolunteers" to 0L,
                    "activeServices" to 0L,
                    "completedActivities" to 0L,
                    "openBloodRequests" to 0L,
                    "totalContributions" to 0.0,
                    "totalDonations" to 0.0,
                    "totalExpenses" to 0.0,
                    "currentBalance" to 0.0,
                    "dailyGeminiLimit" to 15L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                orgRef.set(payload).await()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "organizations/${OrgConstants.ORG_ID}")
        }
    }

    suspend fun sendEmailVerification(): Result<Unit> {
        val user = auth.currentUser ?: return Result.failure(IllegalStateException("ব্যবহারকারী লগইন করা নেই।"))
        return try {
            user.sendEmailVerification().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun refreshEmailVerification(): Result<Boolean> {
        val user = auth.currentUser ?: return Result.failure(IllegalStateException("ব্যবহারকারী লগইন করা নেই।"))
        return try {
            user.reload().await()
            val verified = user.isEmailVerified
            if (verified && (user.email ?: "").equals(OrgConstants.SUPER_ADMIN_EMAIL, ignoreCase = true)) {
                val docRef = db.collection("users").document(user.uid)
                val snap = docRef.get().await()
                if (snap.exists() && snap.getString("role") != "super_admin") {
                    docRef.update(
                        mapOf(
                            "role" to "super_admin",
                            "permissions" to OrgConstants.ALL_PERMISSIONS.map { it.first },
                            "status" to "active",
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                    db.collection("chatDirectory").document(user.uid).update(
                        mapOf(
                            "role" to "super_admin",
                            "status" to "active",
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                    ensureOrganizationDocument(user.uid)
                }
            }
            Result.success(verified)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updateOwnProfile(name: String, phone: String, photoUrl: String?): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("লগইন প্রয়োজন"))
        val path = "users/$uid"
        return try {
            val cleanName = name.trim()
            val cleanPhone = phone.trim()
            require(cleanName.isNotEmpty() && cleanName.length <= 100) { "সঠিক নাম লিখুন" }
            require(cleanPhone.length in 5..30) { "সঠিক মোবাইল নম্বর লিখুন" }

            val updates = mutableMapOf<String, Any>(
                "name" to cleanName,
                "phone" to cleanPhone,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!photoUrl.isNullOrBlank()) {
                updates["photoURL"] = photoUrl.trim().take(500)
            }
            db.collection("users").document(uid).update(updates).await()

            val dirUpdates = mutableMapOf<String, Any>(
                "name" to cleanName,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!photoUrl.isNullOrBlank()) {
                dirUpdates["photoURL"] = photoUrl.trim().take(500)
            }
            db.collection("chatDirectory").document(uid).update(dirUpdates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateUserRoleAndPermissions(
        targetUserId: String,
        role: String,
        permissions: List<String>,
        status: String
    ): Result<Unit> {
        val path = "users/$targetUserId"
        return try {
            requireUid()
            require(role in listOf("member", "admin", "super_admin")) { "অবৈধ ভূমিকা" }
            require(status in listOf("active", "inactive")) { "অবৈধ স্ট্যাটাস" }
            db.collection("users").document(targetUserId).update(
                mapOf(
                    "role" to role,
                    "permissions" to permissions.distinct().take(20),
                    "status" to status,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            db.collection("chatDirectory").document(targetUserId).update(
                mapOf(
                    "role" to role,
                    "status" to status,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateNotificationSettings(
        fcmToken: String? = null,
        notifyBlood: Boolean? = null,
        notifyMessages: Boolean? = null,
        notifyAnnouncements: Boolean? = null
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("লগইন প্রয়োজন"))
        val path = "users/$uid"
        return try {
            val updates = mutableMapOf<String, Any>(
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (fcmToken != null) {
                updates["fcmToken"] = fcmToken.trim().take(512)
            }
            if (notifyBlood != null) updates["notifyBlood"] = notifyBlood
            if (notifyMessages != null) updates["notifyMessages"] = notifyMessages
            if (notifyAnnouncements != null) updates["notifyAnnouncements"] = notifyAnnouncements
            if (updates.size <= 1) return Result.success(Unit)

            db.collection("users").document(uid).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }
}
