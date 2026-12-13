package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

object OrgConstants {
    const val ORG_ID = "marfoti_sangathan"
    const val ORG_NAME = "মারফতি সংগঠন"
    const val ORG_MOTTO = "মানুষের পাশে, মানবতার জন্য"
    const val ORG_TAGLINE = "মারেফতের নিয়ে ভুল বিষয়গুলো মাথা থেকে ঝেড়ে ফেলুন নতুন মারফতে ঢুকে পড়ুন।"
    const val SUPER_ADMIN_EMAIL = "rahimabashir1990@gmail.com"

    val BLOOD_GROUPS = listOf("A+", "A-", "B+", "B-", "O+", "O-", "AB+", "AB-")

    val ALL_PERMISSIONS = listOf(
        "manage_members" to "সদস্য ও পদবি পরিচালনা",
        "manage_volunteers" to "স্বেচ্ছাসেবক পরিচালনা",
        "manage_services" to "সেবা ও মেডিকেল পরিচালনা",
        "manage_blood" to "রক্তদান ও অনুরোধ পরিচালনা",
        "manage_activities" to "কার্যক্রম পরিচালনা",
        "manage_finance" to "অর্থ ও হিসাব পরিচালনা",
        "manage_notices" to "নোটিশ ও ইভেন্ট পরিচালনা",
        "view_sensitive" to "সংবেদনশীল তথ্য দেখা"
    )
}

@Keep
@IgnoreExtraProperties
data class OrganizationStats(
    @DocumentId val id: String = "",
    val organizationId: String = OrgConstants.ORG_ID,
    val name: String = OrgConstants.ORG_NAME,
    val tagline: String = OrgConstants.ORG_TAGLINE,
    val motto: String = OrgConstants.ORG_MOTTO,
    val superAdminUid: String = "",
    val totalMembers: Long = 0L,
    val totalVolunteers: Long = 0L,
    val activeServices: Long = 0L,
    val completedActivities: Long = 0L,
    val openBloodRequests: Long = 0L,
    val totalContributions: Double = 0.0,
    val totalDonations: Double = 0.0,
    val totalExpenses: Double = 0.0,
    val currentBalance: Double = 0.0,
    val dailyGeminiLimit: Long = 15L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val email: String = "",
    val phone: String = "",
    val photoURL: String = "",
    val organizationId: String = OrgConstants.ORG_ID,
    val role: String = "member",
    val permissions: List<String> = emptyList(),
    val status: String = "active",
    val fcmToken: String = "",
    val notifyBlood: Boolean = true,
    val notifyMessages: Boolean = true,
    val notifyAnnouncements: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun isSuperAdmin(): Boolean = role == "super_admin" && status == "active"
    fun isAnyAdmin(): Boolean = (role == "admin" || role == "super_admin") && status == "active"
    fun hasPerm(perm: String): Boolean = isSuperAdmin() || (isAnyAdmin() && perm in permissions)
}

@Keep
@IgnoreExtraProperties
data class ChatDirectoryEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val photoURL: String = "",
    val positionTitle: String = "",
    val role: String = "member",
    val status: String = "active",
    val organizationId: String = OrgConstants.ORG_ID,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MemberRecord(
    @DocumentId val id: String = "",
    val organizationId: String = OrgConstants.ORG_ID,
    val userId: String = "",
    val name: String = "",
    val photoURL: String = "",
    val phone: String = "",
    val email: String = "",
    val bloodGroup: String = "",
    val position: String = "",
    val joiningDate: String = "",
    val address: String = "",
    val status: String = "active",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MemberPublicProfile(
    @DocumentId val id: String = "",
    val organizationId: String = OrgConstants.ORG_ID,
    val name: String = "",
    val photoURL: String = "",
    val bloodGroup: String = "",
    val position: String = "",
    val joiningDate: String = "",
    val status: String = "active",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PositionRecord(
    @DocumentId val id: String = "",
    val organizationId: String = OrgConstants.ORG_ID,
    val title: String = "",
    val description: String = "",
    val rank: Long = 1L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class VolunteerRecord(
    @DocumentId val id: String = "",
    val organizationId: String = OrgConstants.ORG_ID,
    val userId: String = "",
    val name: String = "",
    val photoURL: String = "",
    val phone: String = "",
    val skills: String = "",
    val availability: String = "",
    val bloodGroup: String = "",
    val joiningDate: String = "",
    val status: String = "active",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ServiceCategory(
    @DocumentId val id: String = "",
    val organizationId: String = OrgConstants.ORG_ID,
    val title: String = "",
    val titleBn: String = "",
    val description: String = "",
    val iconKey: String = "volunteer",
    val active: Boolean = true,
    val sortOrder: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ServiceRequest(
    @DocumentId val id: String = "",
    val organizationId: String = OrgConstants.ORG_ID,
    val userId: String = "",
    val requesterName: String = "",
    val serviceId: String = "",
    val serviceTitle: String = "",
    val details: String = "",
    val location: String = "",
    val contactPhone: String = "",
    val status: String = "pending",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class BloodDonor(
    @DocumentId val id: String = "",
    val organizationId: String = OrgConstants.ORG_ID,
    val userId: String = "",
    val donorName: String = "",
    val photoURL: String = "",
    val bloodGroup: String = "",
    val phone: String = "",
    val donationCount: Long = 0L,
    val lastDonation: String = "",
    val available: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class BloodRequest(
    @DocumentId val id: String = "",
    val organizationId: String = OrgConstants.ORG_ID,
    val userId: String = "",
    val patientName: String = "",
    val bloodGroup: String = "",
    val hospital: String = "",
    val location: String = "",
    val requiredDate: String = "",
    val units: Long = 1L,
    val contact: String = "",
    val urgency: String = "urgent",
    val status: String = "open",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MedicalCase(
    @DocumentId val id: String = "",
    val organizationId: String = OrgConstants.ORG_ID,
    val userId: String = "",
    val patientName: String = "",
    val diagnosis: String = "",
    val hospital: String = "",
    val estimatedCost: Double = 0.0,
    val contactPhone: String = "",
    val documentUrl: String = "",
    val status: String = "pending",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ActivityRecord(
    @DocumentId val id: String = "",
    val organizationId: String = OrgConstants.ORG_ID,
    val title: String = "",
    val description: String = "",
    val category: String = "",
    val imageUrl: String = "",
    val date: String = "",
    val location: String = "",
    val participants: Long = 0L,
    val beneficiaries: Long = 0L,
    val budget: Double = 0.0,
    val status: String = "ongoing",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ContributionRecord(
    @DocumentId val id: String = "",
    val organizationId: String = OrgConstants.ORG_ID,
    val userId: String = "",
    val memberName: String = "",
    val expectedAmount: Double = 0.0,
    val paidAmount: Double = 0.0,
    val dueAmount: Double = 0.0,
    val month: String = "",
    val paymentDate: String = "",
    val paymentMethod: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class DonationRecord(
    @DocumentId val id: String = "",
    val organizationId: String = OrgConstants.ORG_ID,
    val userId: String = "",
    val donorName: String = "",
    val amount: Double = 0.0,
    val purpose: String = "",
    val paymentMethod: String = "",
    val donationDate: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ExpenseRecord(
    @DocumentId val id: String = "",
    val organizationId: String = OrgConstants.ORG_ID,
    val title: String = "",
    val category: String = "",
    val amount: Double = 0.0,
    val expenseDate: String = "",
    val approvedBy: String = "",
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class EventRecord(
    @DocumentId val id: String = "",
    val organizationId: String = OrgConstants.ORG_ID,
    val title: String = "",
    val description: String = "",
    val eventType: String = "event",
    val date: String = "",
    val time: String = "",
    val location: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class NoticeRecord(
    @DocumentId val id: String = "",
    val organizationId: String = OrgConstants.ORG_ID,
    val title: String = "",
    val body: String = "",
    val noticeType: String = "notice",
    val authorName: String = "",
    val pinned: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ConversationRecord(
    @DocumentId val id: String = "",
    val organizationId: String = OrgConstants.ORG_ID,
    val participantIds: List<String> = emptyList(),
    val participantNames: Map<String, String> = emptyMap(),
    val participantPhotos: Map<String, String> = emptyMap(),
    val lastMessage: String = "",
    val lastSenderId: String = "",
    val unreadBy: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val organizationId: String = OrgConstants.ORG_ID,
    val conversationId: String = "",
    val participantIds: List<String> = emptyList(),
    val senderId: String = "",
    val senderName: String = "",
    val text: String = "",
    val imageUrl: String = "",
    val seenBy: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class GroupCallRoom(
    @DocumentId val id: String = "",
    val organizationId: String = OrgConstants.ORG_ID,
    val title: String = "",
    val hostId: String = "",
    val hostName: String = "",
    val callType: String = "video",
    val activeParticipantIds: List<String> = emptyList(),
    val status: String = "active",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class NotificationRecord(
    @DocumentId val id: String = "",
    val organizationId: String = OrgConstants.ORG_ID,
    val targetUserId: String = "",
    val title: String = "",
    val body: String = "",
    val category: String = "notice",
    val readBy: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null
)

data class FinancialSummary(
    val totalContributions: Double = 0.0,
    val totalDonations: Double = 0.0,
    val totalExpenses: Double = 0.0
) {
    val currentBalance: Double get() = totalContributions + totalDonations - totalExpenses
}

@Keep
@IgnoreExtraProperties
data class AiDailyUsage(
    @DocumentId val id: String = "",
    val organizationId: String = OrgConstants.ORG_ID,
    val userId: String = "",
    val dateKey: String = "",
    val geminiCount: Long = 0L,
    val ollamaCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class VolunteerPublicProfile(
    @DocumentId val id: String = "",
    val organizationId: String = OrgConstants.ORG_ID,
    val name: String = "",
    val photoURL: String = "",
    val skills: String = "",
    val availability: String = "",
    val bloodGroup: String = "",
    val joiningDate: String = "",
    val status: String = "active",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ZakatRecord(
    @DocumentId val id: String = "",
    val organizationId: String = OrgConstants.ORG_ID,
    val userId: String = "",
    val donorName: String = "",
    val category: String = "zakat", // "zakat", "sadaqah", "fitrah"
    val netWealth: Double = 0.0,
    val calculatedZakat: Double = 0.0,
    val amount: Double = 0.0,
    val notes: String = "",
    val status: String = "pledged", // "pledged", "verified"
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ReliefDistribution(
    @DocumentId val id: String = "",
    val organizationId: String = OrgConstants.ORG_ID,
    val userId: String = "",
    val reporterName: String = "",
    val beneficiaryName: String = "",
    val contactSuffix: String = "",
    val familySize: Long = 1L,
    val aidType: String = "",
    val quantity: String = "",
    val location: String = "",
    val distributionDate: String = "",
    val proofPhotoUrl: String = "",
    val verifiedBy: String = "",
    val status: String = "pending", // "pending", "verified", "distributed"
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)
