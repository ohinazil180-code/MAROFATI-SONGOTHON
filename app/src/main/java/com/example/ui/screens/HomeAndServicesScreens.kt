package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.*
import com.example.data.remote.UiState
import com.example.ui.theme.EmbossedCard
import com.example.ui.theme.EmbossedOutlinedButton
import com.example.ui.theme.EmptyStateCard
import com.example.ui.theme.StatusPill

fun serviceIconForKey(key: String): ImageVector = when (key.lowercase()) {
    "blood" -> Icons.Outlined.Bloodtype
    "medical" -> Icons.Outlined.MedicalServices
    "food" -> Icons.Outlined.Restaurant
    "education" -> Icons.Outlined.School
    "winter" -> Icons.Outlined.Checkroom
    "relief" -> Icons.Outlined.Inventory2
    "emergency" -> Icons.Outlined.Emergency
    "gallery" -> Icons.Outlined.PhotoLibrary
    "islamic" -> Icons.AutoMirrored.Outlined.MenuBook
    "family" -> Icons.Outlined.FamilyRestroom
    "construction" -> Icons.Outlined.Handyman
    "environment" -> Icons.Outlined.Eco
    "volunteer" -> Icons.Outlined.VolunteerActivism
    "ai" -> Icons.Outlined.AutoAwesome
    else -> Icons.Outlined.FavoriteBorder
}

@Composable
fun HomeScreen(
    userProfile: UserProfile,
    servicesState: UiState<List<ServiceCategory>>,
    activitiesState: UiState<List<ActivityRecord>>,
    bloodRequestsState: UiState<List<BloodRequest>>,
    membersState: UiState<List<MemberPublicProfile>>,
    volunteersState: UiState<List<VolunteerRecord>>,
    onOpenServices: () -> Unit,
    onOpenBlood: () -> Unit,
    onOpenAi: () -> Unit,
    onOpenMessages: () -> Unit,
    onOpenActivities: () -> Unit,
    onOpenAdmin: () -> Unit,
    onOpenZakat: () -> Unit = {},
    onOpenIdCard: () -> Unit = {},
    onOpenPrayer: () -> Unit = {},
    onOpenRelief: () -> Unit = {},
    onServiceSelected: (ServiceCategory) -> Unit
) {
    val services = (servicesState as? UiState.Success)?.data.orEmpty().filter { it.active }
    val activities = (activitiesState as? UiState.Success)?.data.orEmpty()
    val openBlood = (bloodRequestsState as? UiState.Success)?.data.orEmpty().filter { it.status == "open" }
    val membersCount = (membersState as? UiState.Success)?.data?.size ?: 0
    val volunteersCount = (volunteersState as? UiState.Success)?.data?.size ?: 0
    val completedActivitiesCount = activities.count { it.status == "completed" }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        // Hero Banner with Org Logo & Tagline
        item {
            EmbossedCard(
                cornerRadius = 24.dp,
                contentPadding = PaddingValues(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.org_logo_emblem_1797083093076),
                        contentDescription = stringResource(R.string.cd_org_logo),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(64.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .border(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f), RoundedCornerShape(18.dp))
                    )
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = OrgConstants.ORG_NAME,
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = OrgConstants.ORG_MOTTO,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.secondary,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = OrgConstants.ORG_TAGLINE,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Spacer(Modifier.height(14.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    EmbossedOutlinedButton(
                        text = "মারফতি এআই",
                        icon = Icons.Outlined.AutoAwesome,
                        filled = true,
                        onClick = onOpenAi,
                        tag = "home_ai_button",
                        modifier = Modifier.weight(1f)
                    )
                    EmbossedOutlinedButton(
                        text = "রক্তদান",
                        icon = Icons.Outlined.Bloodtype,
                        accentColor = MaterialTheme.colorScheme.tertiary,
                        onClick = onOpenBlood,
                        tag = "home_blood_button",
                        modifier = Modifier.weight(1f)
                    )
                }
                if (userProfile.isAnyAdmin()) {
                    Spacer(Modifier.height(10.dp))
                    EmbossedOutlinedButton(
                        text = "অ্যাডমিন ড্যাশবোর্ড খুলুন",
                        icon = Icons.Outlined.AdminPanelSettings,
                        onClick = onOpenAdmin,
                        tag = "home_admin_button",
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        // Real-time Organization Statistics
        item {
            Text(
                text = "সংগঠনের বাস্তব পরিসংখ্যান",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(Modifier.height(10.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                StatChipCard(
                    label = "সদস্য",
                    value = membersCount.toString(),
                    icon = Icons.Outlined.Groups,
                    modifier = Modifier.weight(1f)
                )
                StatChipCard(
                    label = "সক্রিয় সেবা",
                    value = services.size.toString(),
                    icon = Icons.Outlined.VolunteerActivism,
                    modifier = Modifier.weight(1f)
                )
                StatChipCard(
                    label = "সম্পন্ন কাজ",
                    value = completedActivitiesCount.toString(),
                    icon = Icons.Outlined.TaskAlt,
                    modifier = Modifier.weight(1f)
                )
            }
            if (userProfile.isAnyAdmin() || openBlood.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (userProfile.isAnyAdmin()) {
                        StatChipCard(
                            label = "স্বেচ্ছাসেবক",
                            value = volunteersCount.toString(),
                            icon = Icons.Outlined.Handshake,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    StatChipCard(
                        label = "জরুরি রক্ত",
                        value = openBlood.size.toString(),
                        icon = Icons.Outlined.Bloodtype,
                        isUrgent = openBlood.isNotEmpty(),
                        modifier = Modifier.weight(1f)
                    )
                    EmbossedCard(
                        onClick = onOpenMessages,
                        contentPadding = PaddingValues(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Forum,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "বার্তা ও কল",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // Four New Humanitarian & Spiritual Modules Quick Access
        item {
            Text(
                text = "সাংগঠনিক ও আধ্যাত্মিক সেবা",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(Modifier.height(10.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                HomeQuickSystemCard(
                    title = "জাকাত ও তহবিল",
                    subtitle = "নিসাব ক্যালকুলেটর",
                    icon = Icons.Outlined.Calculate,
                    onClick = onOpenZakat,
                    tag = "home_zakat_card",
                    modifier = Modifier.weight(1f)
                )
                HomeQuickSystemCard(
                    title = "ডিজিটাল আইডি",
                    subtitle = "কার্ড ও স্বেচ্ছাসেবক",
                    icon = Icons.Outlined.Badge,
                    onClick = onOpenIdCard,
                    tag = "home_id_card",
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(Modifier.height(10.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                HomeQuickSystemCard(
                    title = "নামাজ ও হাদিস",
                    subtitle = "সময়সূচি ও ভাবনা",
                    icon = Icons.Outlined.Schedule,
                    onClick = onOpenPrayer,
                    tag = "home_prayer_card",
                    modifier = Modifier.weight(1f)
                )
                HomeQuickSystemCard(
                    title = "ত্রাণ যাচাই",
                    subtitle = "উপকারভোগী ট্র্যাকার",
                    icon = Icons.Outlined.Inventory2,
                    onClick = onOpenRelief,
                    tag = "home_relief_card",
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Urgent Blood Requests Highlight (Real Firestore only)
        if (openBlood.isNotEmpty()) {
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "জরুরি রক্তের অনুরোধ",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.tertiary
                    )
                    TextButton(onClick = onOpenBlood) {
                        Text("সব দেখুন")
                    }
                }
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(openBlood.take(5), key = { it.id }) { req ->
                        EmbossedCard(
                            onClick = onOpenBlood,
                            containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.45f),
                            modifier = Modifier.width(240.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                StatusPill(
                                    label = req.bloodGroup,
                                    containerColor = MaterialTheme.colorScheme.tertiary,
                                    contentColor = MaterialTheme.colorScheme.onTertiary
                                )
                                Text(
                                    text = "${req.units} ব্যাগ",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.tertiary
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = req.patientName,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${req.hospital} • ${req.location}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // Featured Services Section
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "মানবিক সেবা সমূহ",
                    style = MaterialTheme.typography.titleMedium
                )
                TextButton(onClick = onOpenServices) {
                    Text("সব সেবা")
                }
            }
        }

        when (servicesState) {
            is UiState.Loading -> item {
                Box(Modifier.fillMaxWidth().padding(20.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
            is UiState.Error -> item {
                EmptyStateCard(
                    icon = Icons.Outlined.ErrorOutline,
                    title = "সেবা লোড করা যায়নি",
                    subtitle = servicesState.message
                )
            }
            is UiState.Success -> {
                if (services.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Outlined.VolunteerActivism,
                            title = "এখনও কোনো সেবা ক্যাটাগরি যুক্ত হয়নি",
                            subtitle = "অ্যাডমিন প্যানেল থেকে সংগঠনের সেবা ক্যাটাগরি যুক্ত করা হলে এখানে দেখা যাবে।",
                            actionLabel = if (userProfile.hasPerm("manage_services")) "অ্যাডমিন প্যানেলে যুক্ত করুন" else null,
                            onAction = if (userProfile.hasPerm("manage_services")) onOpenAdmin else null
                        )
                    }
                } else {
                    item {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            items(services, key = { it.id }) { svc ->
                                EmbossedCard(
                                    onClick = { onServiceSelected(svc) },
                                    modifier = Modifier.width(156.dp)
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(42.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(MaterialTheme.colorScheme.primaryContainer)
                                    ) {
                                        Icon(
                                            imageVector = serviceIconForKey(svc.iconKey),
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    Spacer(Modifier.height(10.dp))
                                    Text(
                                        text = svc.titleBn,
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Recent Humanitarian Activities
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "সাম্প্রতিক কার্যক্রম",
                    style = MaterialTheme.typography.titleMedium
                )
                TextButton(onClick = onOpenActivities) {
                    Text("সব কার্যক্রম")
                }
            }
        }

        when (activitiesState) {
            is UiState.Loading -> item {
                Box(Modifier.fillMaxWidth().padding(20.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
            is UiState.Error -> item {
                EmptyStateCard(
                    icon = Icons.Outlined.ErrorOutline,
                    title = "কার্যক্রম লোড করা যায়নি",
                    subtitle = activitiesState.message
                )
            }
            is UiState.Success -> {
                if (activities.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Outlined.Campaign,
                            title = "এখনও কোনো কার্যক্রম যুক্ত করা হয়নি",
                            subtitle = "সংগঠনের চলমান ও সম্পন্ন মানবিক কার্যক্রম এখানে প্রদর্শিত হবে।"
                        )
                    }
                } else {
                    items(activities.take(3), key = { it.id }) { act ->
                        ActivitySummaryCard(activity = act, onClick = onOpenActivities)
                    }
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun StatChipCard(
    label: String,
    value: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    isUrgent: Boolean = false
) {
    val tint = if (isUrgent) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary
    EmbossedCard(
        contentPadding = PaddingValues(12.dp),
        modifier = modifier
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                color = tint,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun ActivitySummaryCard(
    activity: ActivityRecord,
    onClick: () -> Unit
) {
    EmbossedCard(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth()
    ) {
        if (activity.imageUrl.isNotBlank()) {
            AsyncImage(
                model = activity.imageUrl,
                contentDescription = activity.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(155.dp)
                    .clip(RoundedCornerShape(14.dp))
            )
            Spacer(Modifier.height(12.dp))
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            StatusPill(
                label = activity.category,
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.primary
            )
            StatusPill(
                label = if (activity.status == "completed") "সম্পন্ন" else "চলমান",
                containerColor = if (activity.status == "completed")
                    MaterialTheme.colorScheme.secondaryContainer
                else MaterialTheme.colorScheme.primaryContainer,
                contentColor = if (activity.status == "completed")
                    MaterialTheme.colorScheme.secondary
                else MaterialTheme.colorScheme.primary
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = activity.title,
            style = MaterialTheme.typography.titleMedium
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = activity.description,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "${activity.date} • ${activity.location} • উপকারভোগী: ${activity.beneficiaries}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun ServicesScreen(
    userProfile: UserProfile,
    servicesState: UiState<List<ServiceCategory>>,
    requestsState: UiState<List<ServiceRequest>>,
    onServiceSelected: (ServiceCategory) -> Unit,
    onSubmitRequest: (serviceId: String, serviceTitle: String, details: String, location: String, phone: String) -> Unit,
    onOpenAdminServices: () -> Unit
) {
    var requestTargetService by remember { mutableStateOf<ServiceCategory?>(null) }
    val activeServices = (servicesState as? UiState.Success)?.data.orEmpty().filter { it.active }
    val requests = (requestsState as? UiState.Success)?.data.orEmpty()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        Spacer(Modifier.height(12.dp))
        Text(
            text = "মানবিক ও আধ্যাত্মিক সেবা",
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            text = "প্রয়োজনীয় সেবা নির্বাচন করুন বা সহায়তার অনুরোধ পাঠান",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(14.dp))

        when (servicesState) {
            is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            is UiState.Error -> EmptyStateCard(
                icon = Icons.Outlined.ErrorOutline,
                title = "সেবা লোড হয়নি",
                subtitle = servicesState.message
            )
            is UiState.Success -> {
                if (activeServices.isEmpty()) {
                    EmptyStateCard(
                        icon = Icons.Outlined.VolunteerActivism,
                        title = "কোনো সেবা ক্যাটাগরি নেই",
                        subtitle = "অ্যাডমিন প্যানেল থেকে সেবা ক্যাটাগরি যোগ করলে এখানে সকল সেবা প্রদর্শিত হবে।",
                        actionLabel = if (userProfile.hasPerm("manage_services")) "সেবা ম্যানেজার খুলুন" else null,
                        onAction = if (userProfile.hasPerm("manage_services")) onOpenAdminServices else null
                    )
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 156.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        contentPadding = PaddingValues(bottom = 24.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        items(activeServices, key = { it.id }) { svc ->
                            EmbossedCard(
                                onClick = {
                                    when (svc.iconKey.lowercase()) {
                                        "blood", "medical", "gallery", "islamic", "ai" -> onServiceSelected(svc)
                                        else -> requestTargetService = svc
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("service_card_${svc.iconKey}")
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(MaterialTheme.colorScheme.primaryContainer)
                                ) {
                                    Icon(
                                        imageVector = serviceIconForKey(svc.iconKey),
                                        contentDescription = svc.titleBn,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Spacer(Modifier.height(10.dp))
                                Text(
                                    text = svc.titleBn,
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (svc.description.isNotBlank()) {
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = svc.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (requests.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = "আমার সেবার অনুরোধসমূহ (${requests.size})",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.height(6.dp))
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 14.dp)
            ) {
                items(requests.take(6), key = { it.id }) { req ->
                    EmbossedCard(modifier = Modifier.width(220.dp)) {
                        Text(req.serviceTitle, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Spacer(Modifier.height(4.dp))
                        Text(req.details, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Spacer(Modifier.height(6.dp))
                        StatusPill(
                            label = req.status,
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }

    requestTargetService?.let { svc ->
        ServiceRequestDialog(
            service = svc,
            defaultPhone = userProfile.phone,
            onDismiss = { requestTargetService = null },
            onSubmit = { details, location, phone ->
                onSubmitRequest(svc.id, svc.titleBn, details, location, phone)
                requestTargetService = null
            }
        )
    }
}

@Composable
private fun ServiceRequestDialog(
    service: ServiceCategory,
    defaultPhone: String,
    onDismiss: () -> Unit,
    onSubmit: (details: String, location: String, phone: String) -> Unit
) {
    var details by remember { mutableStateOf("") }
    var location by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf(defaultPhone) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("${service.titleBn} — সেবার অনুরোধ") },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                OutlinedTextField(
                    value = details,
                    onValueChange = { details = it },
                    label = { Text("প্রয়োজনের বিবরণ *") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = location,
                    onValueChange = { location = it },
                    label = { Text("অবস্থান / ঠিকানা") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("যোগাযোগের নম্বর *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            EmbossedOutlinedButton(
                text = "অনুরোধ পাঠান",
                filled = true,
                enabled = details.trim().length >= 3 && phone.trim().length >= 5,
                onClick = { onSubmit(details, location, phone) }
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("বাতিল") }
        }
    )
}

@Composable
private fun HomeQuickSystemCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    onClick: () -> Unit,
    tag: String,
    modifier: Modifier = Modifier
) {
    EmbossedCard(
        onClick = onClick,
        contentPadding = PaddingValues(14.dp),
        modifier = modifier.testTag(tag)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
