package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.model.*
import com.example.data.remote.NotificationChannels
import com.example.data.remote.UiState
import com.example.ui.theme.EmbossedCard
import com.example.ui.theme.EmbossedOutlinedButton
import com.example.ui.theme.EmptyStateCard
import com.example.ui.theme.StatusPill

@Composable
fun ActivitiesScreen(
    activitiesState: UiState<List<ActivityRecord>>
) {
    var statusFilter by remember { mutableStateOf("all") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        Spacer(Modifier.height(12.dp))
        Text(
            text = "মানবিক কার্যক্রম",
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            text = "সংগঠনের চলমান ও সম্পন্ন প্রকল্পসমূহ",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(10.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("all" to "সব", "ongoing" to "চলমান", "completed" to "সম্পন্ন").forEach { (key, label) ->
                FilterChip(
                    selected = statusFilter == key,
                    onClick = { statusFilter = key },
                    label = { Text(label) }
                )
            }
        }
        Spacer(Modifier.height(10.dp))

        when (activitiesState) {
            is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            is UiState.Error -> EmptyStateCard(Icons.Outlined.ErrorOutline, "তথ্য লোড হয়নি", activitiesState.message)
            is UiState.Success -> {
                val filtered = activitiesState.data.filter { statusFilter == "all" || it.status == statusFilter }
                if (filtered.isEmpty()) {
                    EmptyStateCard(
                        icon = Icons.Outlined.Campaign,
                        title = "কোনো কার্যক্রম পাওয়া যায়নি",
                        subtitle = "অ্যাডমিন প্যানেল থেকে নতুন মানবিক কার্যক্রম যোগ করা হলে এখানে দেখা যাবে।"
                    )
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        contentPadding = PaddingValues(bottom = 24.dp)
                    ) {
                        items(filtered, key = { it.id }) { act ->
                            EmbossedCard(modifier = Modifier.fillMaxWidth()) {
                                if (act.imageUrl.isNotBlank()) {
                                    AsyncImage(
                                        model = act.imageUrl,
                                        contentDescription = act.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(180.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                    )
                                    Spacer(Modifier.height(12.dp))
                                }
                                Row(
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    StatusPill(
                                        label = act.category,
                                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                                        contentColor = MaterialTheme.colorScheme.primary
                                    )
                                    StatusPill(
                                        label = if (act.status == "completed") "সম্পন্ন" else "চলমান",
                                        containerColor = if (act.status == "completed")
                                            MaterialTheme.colorScheme.secondaryContainer
                                        else MaterialTheme.colorScheme.primaryContainer,
                                        contentColor = if (act.status == "completed")
                                            MaterialTheme.colorScheme.secondary
                                        else MaterialTheme.colorScheme.primary
                                    )
                                }
                                Spacer(Modifier.height(8.dp))
                                Text(act.title, style = MaterialTheme.typography.titleLarge)
                                Spacer(Modifier.height(4.dp))
                                Text(act.description, style = MaterialTheme.typography.bodyMedium)
                                Spacer(Modifier.height(10.dp))
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                Spacer(Modifier.height(8.dp))
                                Text("তারিখ: ${act.date} • স্থান: ${act.location}", style = MaterialTheme.typography.bodySmall)
                                Text(
                                    "অংশগ্রহণকারী: ${act.participants} • উপকারভোগী: ${act.beneficiaries} • বাজেট: ৳${act.budget.toInt()}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun NoticesEventsScreen(
    noticesState: UiState<List<NoticeRecord>>,
    eventsState: UiState<List<EventRecord>>
) {
    var selectedTab by remember { mutableIntStateOf(0) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        Spacer(Modifier.height(12.dp))
        Text(
            text = "নোটিশ ও ইভেন্ট",
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.primary
        )
        Spacer(Modifier.height(10.dp))

        TabRow(selectedTabIndex = selectedTab) {
            Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("নোটিশ ও ঘোষণা") })
            Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("সভা ও ইভেন্ট") })
        }
        Spacer(Modifier.height(12.dp))

        if (selectedTab == 0) {
            when (noticesState) {
                is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                is UiState.Error -> EmptyStateCard(Icons.Outlined.ErrorOutline, "নোটিশ লোড হয়নি", noticesState.message)
                is UiState.Success -> {
                    val sorted = noticesState.data.sortedByDescending { it.pinned }
                    if (sorted.isEmpty()) {
                        EmptyStateCard(
                            icon = Icons.Outlined.NotificationsNone,
                            title = "এখনও কোনো নোটিশ প্রকাশিত হয়নি",
                            subtitle = "সংগঠনের জরুরি ঘোষণা ও নোটিশ এখানে রিয়েল-টাইমে দেখা যাবে।"
                        )
                    } else {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            contentPadding = PaddingValues(bottom = 24.dp)
                        ) {
                            items(sorted, key = { it.id }) { notice ->
                                EmbossedCard(modifier = Modifier.fillMaxWidth()) {
                                    Row(
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        StatusPill(
                                            label = when (notice.noticeType) {
                                                "announcement" -> "ঘোষণা"
                                                "meeting" -> "সভা"
                                                "event" -> "ইভেন্ট"
                                                "activity_update" -> "কার্যক্রম আপডেট"
                                                else -> "নোটিশ"
                                            },
                                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                                            contentColor = MaterialTheme.colorScheme.primary
                                        )
                                        if (notice.pinned) {
                                            StatusPill(
                                                label = "পিন করা",
                                                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                                contentColor = MaterialTheme.colorScheme.secondary,
                                                icon = Icons.Outlined.PushPin
                                            )
                                        }
                                    }
                                    Spacer(Modifier.height(8.dp))
                                    Text(notice.title, style = MaterialTheme.typography.titleMedium)
                                    Spacer(Modifier.height(4.dp))
                                    Text(notice.body, style = MaterialTheme.typography.bodyMedium)
                                    Spacer(Modifier.height(8.dp))
                                    Text(
                                        "প্রকাশক: ${notice.authorName}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        } else {
            when (eventsState) {
                is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                is UiState.Error -> EmptyStateCard(Icons.Outlined.ErrorOutline, "ইভেন্ট লোড হয়নি", eventsState.message)
                is UiState.Success -> {
                    if (eventsState.data.isEmpty()) {
                        EmptyStateCard(
                            icon = Icons.Outlined.Event,
                            title = "এখনও কোনো সভা বা ইভেন্ট নেই",
                            subtitle = "আসন্ন সভা ও ইভেন্টের সময়সূচি এখানে যুক্ত করা হবে।"
                        )
                    } else {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            contentPadding = PaddingValues(bottom = 24.dp)
                        ) {
                            items(eventsState.data, key = { it.id }) { ev ->
                                EmbossedCard(modifier = Modifier.fillMaxWidth()) {
                                    StatusPill(
                                        label = when (ev.eventType) {
                                            "meeting" -> "সভা"
                                            "activity_update" -> "কার্যক্রম আপডেট"
                                            else -> "ইভেন্ট"
                                        },
                                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                        contentColor = MaterialTheme.colorScheme.secondary
                                    )
                                    Spacer(Modifier.height(8.dp))
                                    Text(ev.title, style = MaterialTheme.typography.titleMedium)
                                    Spacer(Modifier.height(4.dp))
                                    Text(ev.description, style = MaterialTheme.typography.bodyMedium)
                                    Spacer(Modifier.height(8.dp))
                                    Text(
                                        "তারিখ: ${ev.date} ${if (ev.time.isNotBlank()) "• ${ev.time}" else ""} • স্থান: ${ev.location}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ProfileScreen(
    userProfile: UserProfile,
    isEmailVerified: Boolean = true,
    isUpdating: Boolean,
    onUpdateProfile: (name: String, phone: String, photoUri: Uri?) -> Unit,
    onUpdateNotificationPrefs: (notifyBlood: Boolean, notifyMessages: Boolean, notifyAnnouncements: Boolean) -> Unit,
    onSendVerificationEmail: () -> Unit = {},
    onRefreshEmailVerification: () -> Unit = {},
    onOpenIdCard: () -> Unit = {},
    onOpenZakat: () -> Unit = {},
    onOpenPrayer: () -> Unit = {},
    onOpenRelief: () -> Unit = {},
    onOpenMembersDirectory: () -> Unit,
    onOpenFinance: () -> Unit,
    onOpenAdmin: () -> Unit,
    onOpenDiagnostics: () -> Unit = {},
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    var showEditDialog by remember { mutableStateOf(false) }
    var permissionGranted by remember {
        mutableStateOf(NotificationChannels.hasNotificationPermission(context))
    }
    var notifyBlood by remember(userProfile.notifyBlood) { mutableStateOf(userProfile.notifyBlood) }
    var notifyMessages by remember(userProfile.notifyMessages) { mutableStateOf(userProfile.notifyMessages) }
    var notifyAnnouncements by remember(userProfile.notifyAnnouncements) { mutableStateOf(userProfile.notifyAnnouncements) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        permissionGranted = granted || NotificationChannels.hasNotificationPermission(context)
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        EmbossedCard(modifier = Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (userProfile.photoURL.isNotBlank()) {
                    AsyncImage(
                        model = userProfile.photoURL,
                        contentDescription = userProfile.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(72.dp)
                            .clip(CircleShape)
                            .border(2.dp, MaterialTheme.colorScheme.primary, CircleShape)
                    )
                } else {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(72.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer)
                    ) {
                        Icon(
                            Icons.Outlined.Person,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(36.dp)
                        )
                    }
                }
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(userProfile.name, style = MaterialTheme.typography.titleLarge)
                    Text(userProfile.email, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(userProfile.phone, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        StatusPill(
                            label = when (userProfile.role) {
                                "super_admin" -> "সুপার অ্যাডমিন"
                                "admin" -> "অ্যাডমিন"
                                else -> "সদস্য"
                            },
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.primary
                        )
                        StatusPill(
                            label = if (isEmailVerified) "ইমেইল যাচাইকৃত" else "অযাচাইকৃত ইমেইল",
                            containerColor = if (isEmailVerified) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.tertiaryContainer,
                            contentColor = if (isEmailVerified) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.tertiary
                        )
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            EmbossedOutlinedButton(
                text = "প্রোফাইল সম্পাদনা করুন",
                icon = Icons.Outlined.Edit,
                onClick = { showEditDialog = true },
                tag = "edit_profile_btn",
                modifier = Modifier.fillMaxWidth()
            )
            if (!isEmailVerified) {
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    EmbossedOutlinedButton(
                        text = "ভেরিফাই ইমেইল পাঠান",
                        icon = Icons.Outlined.MarkEmailRead,
                        onClick = onSendVerificationEmail,
                        tag = "send_verify_email_btn",
                        modifier = Modifier.weight(1f)
                    )
                    EmbossedOutlinedButton(
                        text = "যাচাই রিফ্রেশ",
                        icon = Icons.Outlined.Refresh,
                        onClick = onRefreshEmailVerification,
                        tag = "refresh_verify_email_btn",
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        if (userProfile.isAnyAdmin()) {
            EmbossedCard(
                onClick = onOpenAdmin,
                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("profile_admin_card")
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.AdminPanelSettings, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("অ্যাডমিন প্যানেল", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                        Text("ড্যাশবোর্ড, সদস্য, অর্থ, সেবা ও ভূমিকা পরিচালনা করুন", style = MaterialTheme.typography.bodySmall)
                    }
                    Icon(Icons.Outlined.ChevronRight, contentDescription = null)
                }
            }
        }

        EmbossedCard(
            onClick = onOpenIdCard,
            modifier = Modifier.fillMaxWidth().testTag("profile_id_card_btn")
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Badge, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("ডিজিটাল সদস্য আইডি ও স্বেচ্ছাসেবক", style = MaterialTheme.typography.titleMedium)
                    Text("কিউআর ভেরিফিকেশন আইডি কার্ড ও স্বেচ্ছাসেবক তালিকা", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Icon(Icons.Outlined.ChevronRight, contentDescription = null)
            }
        }

        EmbossedCard(
            onClick = onOpenZakat,
            modifier = Modifier.fillMaxWidth().testTag("profile_zakat_btn")
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Calculate, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("জাকাত ক্যালকুলেটর ও তহবিল", style = MaterialTheme.typography.titleMedium)
                    Text("নিসাব হিসাব করুন ও জাকাত/সাদাকা প্রতিশ্রুতি দিন", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Icon(Icons.Outlined.ChevronRight, contentDescription = null)
            }
        }

        EmbossedCard(
            onClick = onOpenPrayer,
            modifier = Modifier.fillMaxWidth().testTag("profile_prayer_btn")
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Schedule, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("নামাজের সময়সূচি ও দৈনিক হাদিস", style = MaterialTheme.typography.titleMedium)
                    Text("বাংলাদেশের বিভাগীয় সময় ও মারেফত ভাবনা", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Icon(Icons.Outlined.ChevronRight, contentDescription = null)
            }
        }

        EmbossedCard(
            onClick = onOpenRelief,
            modifier = Modifier.fillMaxWidth().testTag("profile_relief_btn")
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Inventory2, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("ত্রাণ বিতরণ ও উপকারভোগী যাচাই", style = MaterialTheme.typography.titleMedium)
                    Text("ত্রাণ বিতরণের প্রমাণসহ স্বচ্ছ ট্র্যাকিং", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Icon(Icons.Outlined.ChevronRight, contentDescription = null)
            }
        }

        EmbossedCard(
            onClick = onOpenMembersDirectory,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Groups, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("সংগঠনের পদবি ও সদস্য তালিকা", style = MaterialTheme.typography.titleMedium)
                    Text("সংগঠনের পদবিসমূহ ও সক্রিয় সদস্যবৃন্দ", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Icon(Icons.Outlined.ChevronRight, contentDescription = null)
            }
        }

        EmbossedCard(
            onClick = onOpenFinance,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.AccountBalanceWallet, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("চাঁদা ও আর্থিক সারসংক্ষেপ", style = MaterialTheme.typography.titleMedium)
                    Text("আপনার প্রদত্ত চাঁদা ও অনুদানের হিসাব দেখুন", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Icon(Icons.Outlined.ChevronRight, contentDescription = null)
            }
        }

        EmbossedCard(
            onClick = onOpenDiagnostics,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("profile_diagnostics_btn")
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.MonitorHeart, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("সিস্টেম ও এপিআই স্বাস্থ্য যাচাই", style = MaterialTheme.typography.titleMedium)
                    Text("Firebase, Gemini, Ollama, Stream ও ImgBB লাইভ পরীক্ষা", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Icon(Icons.Outlined.ChevronRight, contentDescription = null)
            }
        }

        EmbossedCard(modifier = Modifier.fillMaxWidth()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(
                        Icons.Outlined.NotificationsActive,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        "পুশ নোটিফিকেশন ও সতর্কতা",
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                StatusPill(
                    label = if (permissionGranted) "চালু" else "অনুমতি প্রয়োজন",
                    containerColor = if (permissionGranted)
                        MaterialTheme.colorScheme.primaryContainer
                    else MaterialTheme.colorScheme.tertiaryContainer,
                    contentColor = if (permissionGranted)
                        MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.tertiary
                )
            }

            if (!permissionGranted) {
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "জরুরি রক্তের কল, নতুন মেসেজ ও অ্যাডমিন ঘোষণা পেতে নোটিফিকেশন অনুমতি চালু করুন।",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        EmbossedOutlinedButton(
                            text = "অনুমতি দিন",
                            filled = true,
                            tag = "profile_enable_notif_btn",
                            onClick = { notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    EmbossedOutlinedButton(
                        text = "অ্যাপ সেটিংস",
                        onClick = {
                            val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                            }
                            runCatching { context.startActivity(intent) }
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Spacer(Modifier.height(10.dp))
            NotificationToggleRow(
                title = "জরুরি রক্তের অনুরোধ",
                subtitle = "তাৎক্ষণিক রক্তদানের সতর্কবার্তা (High Priority)",
                checked = notifyBlood,
                tag = "toggle_notify_blood",
                onCheckedChange = { checked ->
                    notifyBlood = checked
                    onUpdateNotificationPrefs(checked, notifyMessages, notifyAnnouncements)
                }
            )
            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
            NotificationToggleRow(
                title = "সরাসরি বার্তা",
                subtitle = "১:১ চ্যাট ও সদস্যদের মেসেজ সতর্কতা",
                checked = notifyMessages,
                tag = "toggle_notify_messages",
                onCheckedChange = { checked ->
                    notifyMessages = checked
                    onUpdateNotificationPrefs(notifyBlood, checked, notifyAnnouncements)
                }
            )
            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
            NotificationToggleRow(
                title = "অ্যাডমিন ঘোষণা ও নোটিশ",
                subtitle = "সংগঠনের নতুন ঘোষণা, সভা ও ইভেন্ট",
                checked = notifyAnnouncements,
                tag = "toggle_notify_announcements",
                onCheckedChange = { checked ->
                    notifyAnnouncements = checked
                    onUpdateNotificationPrefs(notifyBlood, notifyMessages, checked)
                }
            )
        }

        EmbossedOutlinedButton(
            text = "সাইন আউট করুন",
            icon = Icons.AutoMirrored.Outlined.Logout,
            accentColor = MaterialTheme.colorScheme.tertiary,
            onClick = onSignOut,
            tag = "sign_out_btn",
            modifier = Modifier.fillMaxWidth()
        )
    }

    if (showEditDialog) {
        var name by remember { mutableStateOf(userProfile.name) }
        var phone by remember { mutableStateOf(userProfile.phone) }
        var selectedUri by remember { mutableStateOf<Uri?>(null) }
        val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            if (uri != null) selectedUri = uri
        }
        AlertDialog(
            onDismissRequest = { showEditDialog = false },
            title = { Text("প্রোফাইল সম্পাদনা") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(80.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer)
                            .align(Alignment.CenterHorizontally)
                            .clickable {
                                picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            }
                    ) {
                        val model: Any? = selectedUri ?: userProfile.photoURL.takeIf { it.isNotBlank() }
                        if (model != null) {
                            AsyncImage(model = model, contentDescription = "প্রোফাইল ছবি", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                        } else {
                            Icon(Icons.Outlined.AddAPhoto, contentDescription = "ছবি পরিবর্তন")
                        }
                    }
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("নাম *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("মোবাইল নম্বর *") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), singleLine = true, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                EmbossedOutlinedButton(
                    text = "সংরক্ষণ",
                    filled = true,
                    loading = isUpdating,
                    enabled = name.isNotBlank() && phone.length >= 5,
                    onClick = {
                        onUpdateProfile(name, phone, selectedUri)
                        showEditDialog = false
                    }
                )
            },
            dismissButton = { TextButton(onClick = { showEditDialog = false }) { Text("বাতিল") } }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MembersDirectoryScreen(
    positionsState: UiState<List<PositionRecord>>,
    membersState: UiState<List<MemberPublicProfile>>,
    onBack: () -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("পদবি ও সদস্য তালিকা") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "পিছনে")
                    }
                }
            )
        }
    ) { padding ->
        val positions = (positionsState as? UiState.Success)?.data.orEmpty()
        val members = (membersState as? UiState.Success)?.data.orEmpty()

        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize().padding(padding)
        ) {
            if (positions.isNotEmpty()) {
                item {
                    Text("সংগঠনের পদবিসমূহ", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                }
                items(positions, key = { it.id }) { pos ->
                    EmbossedCard(modifier = Modifier.fillMaxWidth()) {
                        Text("${pos.rank}. ${pos.title}", style = MaterialTheme.typography.titleMedium)
                        if (pos.description.isNotBlank()) {
                            Text(pos.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }

            item {
                Spacer(Modifier.height(6.dp))
                Text("সদস্যবৃন্দ (${members.size})", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            }

            if (members.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Outlined.Groups,
                        title = "সদস্য তালিকা এখনও খালি",
                        subtitle = "অ্যাডমিন কর্তৃক সদস্য যুক্ত করা হলে এখানে প্রদর্শিত হবে।"
                    )
                }
            } else {
                items(members, key = { it.id }) { m ->
                    EmbossedCard(modifier = Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (m.photoURL.isNotBlank()) {
                                AsyncImage(model = m.photoURL, contentDescription = m.name, contentScale = ContentScale.Crop, modifier = Modifier.size(48.dp).clip(CircleShape))
                            } else {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.size(48.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer)
                                ) {
                                    Icon(Icons.Outlined.Person, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                }
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(m.name, style = MaterialTheme.typography.titleMedium)
                                Text("${m.position} • রক্তের গ্রুপ: ${m.bloodGroup}", style = MaterialTheme.typography.bodySmall)
                            }
                            StatusPill(
                                label = if (m.status == "active") "সক্রিয়" else "নিষ্ক্রিয়",
                                containerColor = if (m.status == "active") MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                                contentColor = if (m.status == "active") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FinanceUserScreen(
    userProfile: UserProfile,
    contributionsState: UiState<List<ContributionRecord>>,
    summary: FinancialSummary,
    onBack: () -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("চাঁদা ও আর্থিক হিসাব") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "পিছনে")
                    }
                }
            )
        }
    ) { padding ->
        val contributions = (contributionsState as? UiState.Success)?.data.orEmpty()
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize().padding(padding)
        ) {
            if (userProfile.hasPerm("manage_finance")) {
                item {
                    EmbossedCard(modifier = Modifier.fillMaxWidth()) {
                        Text("মোট সংগঠনিক হিসাব", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.height(8.dp))
                        Text("মোট চাঁদা: ৳${summary.totalContributions.toInt()}", style = MaterialTheme.typography.bodyMedium)
                        Text("মোট অনুদান: ৳${summary.totalDonations.toInt()}", style = MaterialTheme.typography.bodyMedium)
                        Text("মোট ব্যয়: ৳${summary.totalExpenses.toInt()}", style = MaterialTheme.typography.bodyMedium)
                        HorizontalDivider(Modifier.padding(vertical = 8.dp))
                        Text(
                            "বর্তমান স্থিতি: ৳${summary.currentBalance.toInt()}",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            item {
                Text(
                    text = if (userProfile.hasPerm("manage_finance")) "সকল চাঁদার রেকর্ড" else "আপনার প্রদত্ত চাঁদার বিবরণ",
                    style = MaterialTheme.typography.titleMedium
                )
            }

            if (contributions.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Outlined.AccountBalanceWallet,
                        title = "কোনো চাঁদার রেকর্ড নেই",
                        subtitle = "চাঁদা ও পেমেন্ট যুক্ত হলে এখানে প্রদর্শিত হবে।"
                    )
                }
            } else {
                items(contributions, key = { it.id }) { c ->
                    EmbossedCard(modifier = Modifier.fillMaxWidth()) {
                        Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                            Text("${c.memberName} (${c.month})", style = MaterialTheme.typography.titleMedium)
                            StatusPill(
                                label = "পরিশোধ: ৳${c.paidAmount.toInt()}",
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.primary
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        Text("নির্ধারিত: ৳${c.expectedAmount.toInt()} • বকেয়া: ৳${c.dueAmount.toInt()}", style = MaterialTheme.typography.bodySmall)
                        Text("তারিখ: ${c.paymentDate} • মাধ্যম: ${c.paymentMethod}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
private fun NotificationToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    tag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(text = title, style = MaterialTheme.typography.titleSmall)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(tag)
        )
    }
}

