package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.data.model.*
import com.example.data.remote.UiState
import com.example.ui.theme.EmbossedCard
import com.example.ui.theme.EmbossedOutlinedButton
import com.example.ui.theme.EmptyStateCard
import com.example.ui.theme.StatusPill
import com.example.ui.viewmodel.MainViewModel
import androidx.compose.ui.platform.LocalContext

private enum class AdminSection(val label: String, val perm: String?) {
    OVERVIEW("ড্যাশবোর্ড", null),
    MEMBERS("সদস্য ও পদবি", "manage_members"),
    VOLUNTEERS("স্বেচ্ছাসেবক", "manage_volunteers"),
    SERVICES("সেবা ও অনুরোধ", "manage_services"),
    BLOOD("রক্তদান", "manage_blood"),
    ACTIVITIES("কার্যক্রম", "manage_activities"),
    FINANCE("অর্থ ও হিসাব", "manage_finance"),
    RELIEF_ZAKAT("ত্রাণ ও জাকাত", "manage_activities"),
    NOTICES("নোটিশ ও ইভেন্ট", "manage_notices"),
    ROLES("অ্যাডমিন ভূমিকা", "SUPER_ONLY")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminDashboardScreen(
    viewModel: MainViewModel,
    onOpenDiagnostics: () -> Unit = {},
    onBack: () -> Unit
) {
    val profile = viewModel.userProfile
    if (!profile.isAnyAdmin()) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("প্রবেশাধিকার নেই") },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "পিছনে")
                        }
                    }
                )
            }
        ) { padding ->
            Box(Modifier.fillMaxSize().padding(padding).padding(16.dp), contentAlignment = Alignment.Center) {
                EmptyStateCard(
                    icon = Icons.Outlined.Lock,
                    title = "শুধুমাত্র অ্যাডমিনদের জন্য",
                    subtitle = "এই বিভাগে প্রবেশের জন্য আপনার অ্যাডমিন অনুমতি নেই।",
                    actionLabel = "ফিরে যান",
                    onAction = onBack
                )
            }
        }
        return
    }

    val membersState by viewModel.membersAdmin.collectAsStateWithLifecycle()
    val positionsState by viewModel.positions.collectAsStateWithLifecycle()
    val volunteersState by viewModel.volunteers.collectAsStateWithLifecycle()
    val servicesState by viewModel.services.collectAsStateWithLifecycle()
    val serviceRequestsState by viewModel.serviceRequests.collectAsStateWithLifecycle()
    val medicalState by viewModel.medicalCases.collectAsStateWithLifecycle()
    val bloodState by viewModel.bloodRequests.collectAsStateWithLifecycle()
    val activitiesState by viewModel.activities.collectAsStateWithLifecycle()
    val contributionsState by viewModel.contributions.collectAsStateWithLifecycle()
    val donationsState by viewModel.donations.collectAsStateWithLifecycle()
    val expensesState by viewModel.expenses.collectAsStateWithLifecycle()
    val finSummary by viewModel.financialSummary.collectAsStateWithLifecycle()
    val noticesState by viewModel.notices.collectAsStateWithLifecycle()
    val eventsState by viewModel.events.collectAsStateWithLifecycle()
    val adminUsersState by viewModel.adminUsers.collectAsStateWithLifecycle()
    val zakatState by viewModel.zakatRecords.collectAsStateWithLifecycle()
    val reliefState by viewModel.reliefDistributions.collectAsStateWithLifecycle()
    val dailyGeminiLimit by viewModel.dailyGeminiLimit.collectAsStateWithLifecycle()
    val actionLoading by viewModel.actionLoading.collectAsStateWithLifecycle()

    val availableSections = remember(profile) {
        AdminSection.entries.filter { sec ->
            when (sec.perm) {
                null -> true
                "SUPER_ONLY" -> profile.isSuperAdmin()
                else -> profile.hasPerm(sec.perm) ||
                    (sec == AdminSection.RELIEF_ZAKAT && (profile.hasPerm("manage_services") || profile.hasPerm("manage_finance")))
            }
        }
    }
    var selectedSection by remember { mutableStateOf(AdminSection.OVERVIEW) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("অ্যাডমিন প্যানেল")
                        Text(
                            if (profile.isSuperAdmin()) "সুপার অ্যাডমিন নিয়ন্ত্রণ কেন্দ্র" else "অ্যাডমিন নিয়ন্ত্রণ কেন্দ্র",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "পিছনে")
                    }
                },
                actions = {
                    IconButton(
                        onClick = onOpenDiagnostics,
                        modifier = Modifier.testTag("admin_diagnostics_btn")
                    ) {
                        Icon(Icons.Outlined.MonitorHeart, contentDescription = "সিস্টেম ও এপিআই যাচাই")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(availableSections) { sec ->
                    FilterChip(
                        selected = selectedSection == sec,
                        onClick = { selectedSection = sec },
                        label = { Text(sec.label) },
                        modifier = Modifier.testTag("admin_tab_${sec.name.lowercase()}")
                    )
                }
            }

            when (selectedSection) {
                AdminSection.OVERVIEW -> AdminOverviewTab(
                    membersCount = (membersState as? UiState.Success)?.data?.size ?: 0,
                    volunteersCount = (volunteersState as? UiState.Success)?.data?.size ?: 0,
                    activeServicesCount = (servicesState as? UiState.Success)?.data?.count { it.active } ?: 0,
                    completedActivitiesCount = (activitiesState as? UiState.Success)?.data?.count { it.status == "completed" } ?: 0,
                    openBloodCount = (bloodState as? UiState.Success)?.data?.count { it.status == "open" } ?: 0,
                    finSummary = finSummary,
                    dailyGeminiLimit = dailyGeminiLimit,
                    onUpdateDailyGeminiLimit = viewModel::updateDailyGeminiLimit,
                    availableSections = availableSections,
                    onSelectSection = { selectedSection = it },
                    onOpenDiagnostics = onOpenDiagnostics
                )
                AdminSection.MEMBERS -> AdminMembersSection(
                    membersState = membersState,
                    positionsState = positionsState,
                    actionLoading = actionLoading,
                    onSaveMember = { ctx, id, name, uri, existing, phone, email, bg, pos, joinDate, addr, status ->
                        viewModel.saveMemberWithOptionalPhoto(ctx, id, name, uri, existing, phone, email, bg, pos, joinDate, addr, status)
                    },
                    onToggleStatus = viewModel::toggleMemberStatus,
                    onSavePosition = viewModel::savePosition
                )
                AdminSection.VOLUNTEERS -> AdminVolunteersSection(
                    volunteersState = volunteersState,
                    actionLoading = actionLoading,
                    onSaveVolunteer = { ctx, id, name, uri, existing, phone, skills, avail, bg, joinDate, status ->
                        viewModel.saveVolunteerWithOptionalPhoto(ctx, id, name, uri, existing, phone, skills, avail, bg, joinDate, status)
                    },
                    onToggleStatus = viewModel::toggleVolunteerStatus
                )
                AdminSection.SERVICES -> AdminServicesSection(
                    servicesState = servicesState,
                    requestsState = serviceRequestsState,
                    medicalState = medicalState,
                    onSetupDefaults = viewModel::setupDefaultServices,
                    onSaveService = viewModel::saveService,
                    onDeleteService = viewModel::deleteService,
                    onUpdateRequestStatus = viewModel::updateServiceRequestStatus
                )
                AdminSection.BLOOD -> AdminBloodSection(
                    bloodState = bloodState,
                    onUpdateStatus = viewModel::updateBloodRequestStatus
                )
                AdminSection.ACTIVITIES -> AdminActivitiesSection(
                    activitiesState = activitiesState,
                    actionLoading = actionLoading,
                    onSaveActivity = { ctx, id, title, desc, cat, uri, existing, date, loc, parts, bens, budget, status ->
                        viewModel.saveActivityWithPhoto(ctx, id, title, desc, cat, uri, existing, date, loc, parts, bens, budget, status)
                    }
                )
                AdminSection.FINANCE -> AdminFinanceSection(
                    contributionsState = contributionsState,
                    donationsState = donationsState,
                    expensesState = expensesState,
                    members = (membersState as? UiState.Success)?.data.orEmpty(),
                    summary = finSummary,
                    onAddContribution = viewModel::addContribution,
                    onAddDonation = viewModel::addDonation,
                    onAddExpense = viewModel::addExpense
                )
                AdminSection.RELIEF_ZAKAT -> AdminReliefAndZakatSection(
                    reliefState = reliefState,
                    zakatState = zakatState,
                    canVerifyRelief = profile.hasPerm("manage_activities") || profile.hasPerm("manage_services"),
                    canVerifyZakat = profile.hasPerm("manage_finance"),
                    onUpdateReliefStatus = viewModel::updateReliefStatus,
                    onVerifyZakat = viewModel::verifyZakatRecord
                )
                AdminSection.NOTICES -> AdminNoticesSection(
                    noticesState = noticesState,
                    eventsState = eventsState,
                    onCreateNotice = viewModel::createNotice,
                    onCreateEvent = viewModel::createEvent
                )
                AdminSection.ROLES -> SuperAdminRolesSection(
                    currentAdminUid = profile.userId,
                    usersState = adminUsersState,
                    onUpdateRole = viewModel::updateAdminRole
                )
            }
        }
    }
}

@Composable
private fun AdminOverviewTab(
    membersCount: Int,
    volunteersCount: Int,
    activeServicesCount: Int,
    completedActivitiesCount: Int,
    openBloodCount: Int,
    finSummary: FinancialSummary,
    dailyGeminiLimit: Long,
    onUpdateDailyGeminiLimit: (Long) -> Unit,
    availableSections: List<AdminSection>,
    onSelectSection: (AdminSection) -> Unit,
    onOpenDiagnostics: () -> Unit
) {
    var limitInput by remember(dailyGeminiLimit) { mutableStateOf(dailyGeminiLimit.toString()) }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Text("রিয়েল-টাইম সংগঠন ড্যাশবোর্ড", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                KpiCard("মোট সদস্য", membersCount.toString(), Icons.Outlined.Groups, Modifier.weight(1f))
                KpiCard("স্বেচ্ছাসেবক", volunteersCount.toString(), Icons.Outlined.Handshake, Modifier.weight(1f))
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                KpiCard("সক্রিয় সেবা", activeServicesCount.toString(), Icons.Outlined.VolunteerActivism, Modifier.weight(1f))
                KpiCard("সম্পন্ন কাজ", completedActivitiesCount.toString(), Icons.Outlined.TaskAlt, Modifier.weight(1f))
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                KpiCard("জরুরি রক্ত", openBloodCount.toString(), Icons.Outlined.Bloodtype, Modifier.weight(1f))
                KpiCard("বর্তমান ব্যালেন্স", "৳${finSummary.currentBalance.toInt()}", Icons.Outlined.AccountBalanceWallet, Modifier.weight(1f))
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                KpiCard("মোট চাঁদা", "৳${finSummary.totalContributions.toInt()}", Icons.Outlined.Savings, Modifier.weight(1f))
                KpiCard("মোট অনুদান", "৳${finSummary.totalDonations.toInt()}", Icons.Outlined.FavoriteBorder, Modifier.weight(1f))
                KpiCard("মোট ব্যয়", "৳${finSummary.totalExpenses.toInt()}", Icons.AutoMirrored.Outlined.ReceiptLong, Modifier.weight(1f))
            }
        }
        item {
            EmbossedCard(
                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    "দৈনিক Gemini এআই সীমা সেটিং",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "প্রতি সদস্য প্রতিদিন কতটি Gemini 4 Hydrogen বার্তা পাঠাতে পারবেন তা নির্ধারণ করুন (সীমা শেষ হলে স্বয়ংক্রিয়ভাবে Ollama এআই চালু হবে)।",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedTextField(
                        value = limitInput,
                        onValueChange = { ch -> limitInput = ch.filter { it.isDigit() }.take(3) },
                        label = { Text("দৈনিক সীমা (১-৫০০)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("admin_gemini_limit_input")
                    )
                    EmbossedOutlinedButton(
                        text = "সংরক্ষণ",
                        filled = true,
                        enabled = (limitInput.toLongOrNull() ?: 0L) in 1L..500L,
                        tag = "admin_gemini_limit_save_btn",
                        onClick = {
                            val parsed = limitInput.toLongOrNull() ?: 15L
                            onUpdateDailyGeminiLimit(parsed.coerceIn(1L, 500L))
                        }
                    )
                }
            }
        }
        item {
            EmbossedCard(
                onClick = onOpenDiagnostics,
                containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_overview_diagnostics_card")
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Outlined.MonitorHeart, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("সিস্টেম ও এপিআই স্বাস্থ্য যাচাই", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.secondary)
                        Text("Firebase, Gemini, Ollama, Stream ও ImgBB লাইভ পরীক্ষা করুন", style = MaterialTheme.typography.bodySmall)
                    }
                    Icon(Icons.Outlined.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                }
            }
        }
        item {
            Spacer(Modifier.height(6.dp))
            Text("দ্রুত ব্যবস্থাপনা মেনু", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
        }
        items(availableSections.filter { it != AdminSection.OVERVIEW }) { sec ->
            EmbossedCard(
                onClick = { onSelectSection(sec) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Text(sec.label, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    Icon(Icons.Outlined.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }
}

@Composable
private fun KpiCard(
    label: String,
    value: String,
    icon: ImageVector,
    modifier: Modifier = Modifier
) {
    EmbossedCard(contentPadding = PaddingValues(12.dp), modifier = modifier) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
        Spacer(Modifier.height(6.dp))
        Text(value, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun AdminMembersSection(
    membersState: UiState<List<MemberRecord>>,
    positionsState: UiState<List<PositionRecord>>,
    actionLoading: Boolean,
    onSaveMember: (android.content.Context, String?, String, Uri?, String?, String, String, String, String, String, String, String) -> Unit,
    onToggleStatus: (String, String) -> Unit,
    onSavePosition: (String, String, Long) -> Unit
) {
    var search by remember { mutableStateOf("") }
    var showMemberDialog by remember { mutableStateOf(false) }
    var editingMember by remember { mutableStateOf<MemberRecord?>(null) }
    var showPositionDialog by remember { mutableStateOf(false) }

    val members = (membersState as? UiState.Success)?.data.orEmpty().filter {
        search.isBlank() || it.name.contains(search, true) || it.phone.contains(search, true) || it.position.contains(search, true)
    }
    val positions = (positionsState as? UiState.Success)?.data.orEmpty()

    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            EmbossedOutlinedButton(
                text = "নতুন সদস্য",
                icon = Icons.Outlined.PersonAdd,
                filled = true,
                onClick = { editingMember = null; showMemberDialog = true },
                modifier = Modifier.weight(1f)
            )
            EmbossedOutlinedButton(
                text = "নতুন পদবি",
                icon = Icons.Outlined.Badge,
                onClick = { showPositionDialog = true },
                modifier = Modifier.weight(1f)
            )
        }
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            label = { Text("নাম, ফোন বা পদবি খুঁজুন") },
            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(10.dp))

        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
            if (positions.isNotEmpty()) {
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(positions, key = { it.id }) { pos ->
                            StatusPill("${pos.rank}. ${pos.title}", MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.secondary)
                        }
                    }
                }
            }
            if (members.isEmpty()) {
                item {
                    EmptyStateCard(Icons.Outlined.Groups, "কোনো সদস্য নেই", "নতুন সদস্য যোগ করতে উপরের বাটনে ট্যাপ করুন।")
                }
            } else {
                items(members, key = { it.id }) { m ->
                    EmbossedCard(modifier = Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (m.photoURL.isNotBlank()) {
                                AsyncImage(model = m.photoURL, contentDescription = m.name, contentScale = ContentScale.Crop, modifier = Modifier.size(48.dp).clip(CircleShape))
                                Spacer(Modifier.width(10.dp))
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(m.name, style = MaterialTheme.typography.titleMedium)
                                Text("${m.position} • ${m.bloodGroup} • ${m.phone}", style = MaterialTheme.typography.bodySmall)
                            }
                            StatusPill(
                                label = if (m.status == "active") "সক্রিয়" else "নিষ্ক্রিয়",
                                containerColor = if (m.status == "active") MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                                contentColor = if (m.status == "active") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            EmbossedOutlinedButton(
                                text = "সম্পাদনা",
                                onClick = { editingMember = m; showMemberDialog = true }
                            )
                            EmbossedOutlinedButton(
                                text = if (m.status == "active") "নিষ্ক্রিয় করুন" else "সক্রিয় করুন",
                                accentColor = if (m.status == "active") MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary,
                                onClick = { onToggleStatus(m.id, if (m.status == "active") "inactive" else "active") }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showMemberDialog) {
        val context = LocalContext.current
        val m = editingMember
        var name by remember { mutableStateOf(m?.name.orEmpty()) }
        var phone by remember { mutableStateOf(m?.phone.orEmpty()) }
        var email by remember { mutableStateOf(m?.email.orEmpty()) }
        var bloodGroup by remember { mutableStateOf(m?.bloodGroup?.ifBlank { "O+" } ?: "O+") }
        var position by remember { mutableStateOf(m?.position?.ifBlank { positions.firstOrNull()?.title ?: "সদস্য" } ?: "সদস্য") }
        var joinDate by remember { mutableStateOf(m?.joiningDate.orEmpty()) }
        var address by remember { mutableStateOf(m?.address.orEmpty()) }
        var photoUri by remember { mutableStateOf<Uri?>(null) }
        val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> if (uri != null) photoUri = uri }

        AlertDialog(
            onDismissRequest = { showMemberDialog = false },
            title = { Text(if (m == null) "নতুন সদস্য যুক্ত করুন" else "সদস্য সম্পাদনা") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("পূর্ণ নাম *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("মোবাইল নম্বর *") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("ইমেইল") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = position, onValueChange = { position = it }, label = { Text("পদবি *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(OrgConstants.BLOOD_GROUPS) { bg ->
                            FilterChip(selected = bloodGroup == bg, onClick = { bloodGroup = bg }, label = { Text(bg) })
                        }
                    }
                    OutlinedTextField(value = joinDate, onValueChange = { joinDate = it }, label = { Text("যোগদানের তারিখ") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("ঠিকানা") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    EmbossedOutlinedButton(
                        text = if (photoUri != null) "নতুন ছবি নির্বাচিত" else "ছবি নির্বাচন করুন",
                        icon = Icons.Outlined.AddAPhoto,
                        onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                EmbossedOutlinedButton(
                    text = "সংরক্ষণ",
                    filled = true,
                    loading = actionLoading,
                    enabled = name.isNotBlank() && phone.length >= 5,
                    onClick = {
                        onSaveMember(context, m?.id, name, photoUri, m?.photoURL, phone, email, bloodGroup, position, joinDate, address, m?.status ?: "active")
                        showMemberDialog = false
                    }
                )
            },
            dismissButton = { TextButton(onClick = { showMemberDialog = false }) { Text("বাতিল") } }
        )
    }

    if (showPositionDialog) {
        var title by remember { mutableStateOf("") }
        var desc by remember { mutableStateOf("") }
        var rank by remember { mutableStateOf("1") }
        AlertDialog(
            onDismissRequest = { showPositionDialog = false },
            title = { Text("নতুন পদবি যুক্ত করুন") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("পদবির নাম *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("দায়িত্বের বিবরণ") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = rank, onValueChange = { rank = it }, label = { Text("ক্রম নম্বর") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                EmbossedOutlinedButton(
                    text = "যুক্ত করুন",
                    filled = true,
                    enabled = title.isNotBlank(),
                    onClick = {
                        onSavePosition(title, desc, rank.toLongOrNull() ?: 1L)
                        showPositionDialog = false
                    }
                )
            },
            dismissButton = { TextButton(onClick = { showPositionDialog = false }) { Text("বাতিল") } }
        )
    }
}

@Composable
private fun AdminVolunteersSection(
    volunteersState: UiState<List<VolunteerRecord>>,
    actionLoading: Boolean,
    onSaveVolunteer: (android.content.Context, String?, String, Uri?, String?, String, String, String, String, String, String) -> Unit,
    onToggleStatus: (String, String) -> Unit
) {
    var showDialog by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<VolunteerRecord?>(null) }
    val volunteers = (volunteersState as? UiState.Success)?.data.orEmpty()

    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        EmbossedOutlinedButton(
            text = "নতুন স্বেচ্ছাসেবক যুক্ত করুন",
            icon = Icons.Outlined.PersonAdd,
            filled = true,
            onClick = { editing = null; showDialog = true },
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(10.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
            if (volunteers.isEmpty()) {
                item { EmptyStateCard(Icons.Outlined.Handshake, "কোনো স্বেচ্ছাসেবক যুক্ত হয়নি", "উপরের বাটনে ট্যাপ করে স্বেচ্ছাসেবক যোগ করুন।") }
            } else {
                items(volunteers, key = { it.id }) { v ->
                    EmbossedCard(modifier = Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(v.name, style = MaterialTheme.typography.titleMedium)
                                Text("${v.skills} • ${v.availability}", style = MaterialTheme.typography.bodySmall)
                                Text("${v.phone} • রক্ত: ${v.bloodGroup}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                            }
                            StatusPill(
                                label = if (v.status == "active") "সক্রিয়" else "নিষ্ক্রিয়",
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.primary
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            EmbossedOutlinedButton(text = "সম্পাদনা", onClick = { editing = v; showDialog = true })
                            EmbossedOutlinedButton(
                                text = if (v.status == "active") "নিষ্ক্রিয়" else "সক্রিয়",
                                onClick = { onToggleStatus(v.id, if (v.status == "active") "inactive" else "active") }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showDialog) {
        val context = LocalContext.current
        val v = editing
        var name by remember { mutableStateOf(v?.name.orEmpty()) }
        var phone by remember { mutableStateOf(v?.phone.orEmpty()) }
        var skills by remember { mutableStateOf(v?.skills.orEmpty()) }
        var availability by remember { mutableStateOf(v?.availability ?: "যেকোনো সময়") }
        var bloodGroup by remember { mutableStateOf(v?.bloodGroup?.ifBlank { "O+" } ?: "O+") }
        var photoUri by remember { mutableStateOf<Uri?>(null) }
        val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> if (uri != null) photoUri = uri }

        AlertDialog(
            onDismissRequest = { showDialog = false },
            title = { Text(if (v == null) "স্বেচ্ছাসেবক যুক্ত করুন" else "স্বেচ্ছাসেবক সম্পাদনা") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("নাম *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("মোবাইল নম্বর *") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = skills, onValueChange = { skills = it }, label = { Text("দক্ষতা / ভূমিকা") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = availability, onValueChange = { availability = it }, label = { Text("সক্রিয় থাকার সময়") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(OrgConstants.BLOOD_GROUPS) { bg -> FilterChip(selected = bloodGroup == bg, onClick = { bloodGroup = bg }, label = { Text(bg) }) }
                    }
                    EmbossedOutlinedButton(
                        text = if (photoUri != null) "ছবি নির্বাচিত" else "ছবি দিন (ঐচ্ছিক)",
                        icon = Icons.Outlined.AddAPhoto,
                        onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                EmbossedOutlinedButton(
                    text = "সংরক্ষণ",
                    filled = true,
                    loading = actionLoading,
                    enabled = name.isNotBlank() && phone.length >= 5,
                    onClick = {
                        onSaveVolunteer(context, v?.id, name, photoUri, v?.photoURL, phone, skills, availability, bloodGroup, v?.joiningDate.orEmpty(), v?.status ?: "active")
                        showDialog = false
                    }
                )
            },
            dismissButton = { TextButton(onClick = { showDialog = false }) { Text("বাতিল") } }
        )
    }
}

@Composable
private fun AdminServicesSection(
    servicesState: UiState<List<ServiceCategory>>,
    requestsState: UiState<List<ServiceRequest>>,
    medicalState: UiState<List<MedicalCase>>,
    onSetupDefaults: () -> Unit,
    onSaveService: (String?, String, String, String, String, Boolean, Long) -> Unit,
    onDeleteService: (String) -> Unit,
    onUpdateRequestStatus: (String, String) -> Unit
) {
    var showServiceDialog by remember { mutableStateOf(false) }
    var editingService by remember { mutableStateOf<ServiceCategory?>(null) }
    val services = (servicesState as? UiState.Success)?.data.orEmpty()
    val requests = (requestsState as? UiState.Success)?.data.orEmpty()
    val medicals = (medicalState as? UiState.Success)?.data.orEmpty()

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                EmbossedOutlinedButton(
                    text = "নতুন সেবা যোগ",
                    icon = Icons.Outlined.Add,
                    filled = true,
                    onClick = { editingService = null; showServiceDialog = true },
                    modifier = Modifier.weight(1f)
                )
                EmbossedOutlinedButton(
                    text = "১৫টি মূল সেবা চালু",
                    icon = Icons.Outlined.AutoFixHigh,
                    onClick = onSetupDefaults,
                    tag = "admin_init_services_btn",
                    modifier = Modifier.weight(1f)
                )
            }
        }
        item { Text("সেবা ক্যাটাগরিসমূহ (${services.size})", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary) }
        items(services, key = { it.id }) { svc ->
            EmbossedCard(modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(svc.titleBn, style = MaterialTheme.typography.titleMedium)
                        Text(svc.title, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(
                        checked = svc.active,
                        onCheckedChange = { onSaveService(svc.id, svc.title, svc.titleBn, svc.description, svc.iconKey, it, svc.sortOrder) }
                    )
                }
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    EmbossedOutlinedButton(text = "সম্পাদনা", onClick = { editingService = svc; showServiceDialog = true })
                    EmbossedOutlinedButton(text = "মুছুন", accentColor = MaterialTheme.colorScheme.tertiary, onClick = { onDeleteService(svc.id) })
                }
            }
        }
        item { Text("সেবার অনুরোধসমূহ (${requests.size})", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary) }
        items(requests, key = { it.id }) { req ->
            EmbossedCard(modifier = Modifier.fillMaxWidth()) {
                Text("${req.serviceTitle} — ${req.requesterName}", style = MaterialTheme.typography.titleMedium)
                Text(req.details, style = MaterialTheme.typography.bodySmall)
                Text("ফোন: ${req.contactPhone} • ${req.location}", style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatusPill(req.status, MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.primary)
                    EmbossedOutlinedButton(text = "চলমান", onClick = { onUpdateRequestStatus(req.id, "in_progress") })
                    EmbossedOutlinedButton(text = "সম্পন্ন", onClick = { onUpdateRequestStatus(req.id, "completed") })
                }
            }
        }
        if (medicals.isNotEmpty()) {
            item { Text("চিকিৎসা সহায়তা আবেদন (${medicals.size})", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary) }
            items(medicals, key = { it.id }) { mc ->
                EmbossedCard(modifier = Modifier.fillMaxWidth()) {
                    Text(mc.patientName, style = MaterialTheme.typography.titleMedium)
                    Text("${mc.diagnosis} • ${mc.hospital} • ৳${mc.estimatedCost.toInt()}", style = MaterialTheme.typography.bodySmall)
                    Text("ফোন: ${mc.contactPhone} • অবস্থা: ${mc.status}", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }

    if (showServiceDialog) {
        val svc = editingService
        var titleBn by remember { mutableStateOf(svc?.titleBn.orEmpty()) }
        var titleEn by remember { mutableStateOf(svc?.title.orEmpty()) }
        var desc by remember { mutableStateOf(svc?.description.orEmpty()) }
        var iconKey by remember { mutableStateOf(svc?.iconKey ?: "volunteer") }
        AlertDialog(
            onDismissRequest = { showServiceDialog = false },
            title = { Text(if (svc == null) "নতুন সেবা ক্যাটাগরি" else "সেবা সম্পাদনা") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = titleBn, onValueChange = { titleBn = it }, label = { Text("বাংলা শিরোনাম *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = titleEn, onValueChange = { titleEn = it }, label = { Text("ইংরেজি নাম") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("বিবরণ") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = iconKey, onValueChange = { iconKey = it }, label = { Text("আইকন কী (blood, medical, food...)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                EmbossedOutlinedButton(
                    text = "সংরক্ষণ",
                    filled = true,
                    enabled = titleBn.isNotBlank(),
                    onClick = {
                        onSaveService(svc?.id, titleEn.ifBlank { titleBn }, titleBn, desc, iconKey, svc?.active ?: true, svc?.sortOrder ?: 16L)
                        showServiceDialog = false
                    }
                )
            },
            dismissButton = { TextButton(onClick = { showServiceDialog = false }) { Text("বাতিল") } }
        )
    }
}

@Composable
private fun AdminBloodSection(
    bloodState: UiState<List<BloodRequest>>,
    onUpdateStatus: (String, String) -> Unit
) {
    val requests = (bloodState as? UiState.Success)?.data.orEmpty()
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (requests.isEmpty()) {
            item { EmptyStateCard(Icons.Outlined.Bloodtype, "কোনো রক্তের অনুরোধ নেই", "সদস্যদের করা রক্তের জরুরি অনুরোধ এখানে পরিচালনা করা যাবে।") }
        } else {
            items(requests, key = { it.id }) { req ->
                EmbossedCard(modifier = Modifier.fillMaxWidth()) {
                    Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("${req.patientName} (${req.bloodGroup})", style = MaterialTheme.typography.titleMedium)
                        StatusPill(req.status, MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.primary)
                    }
                    Text("${req.hospital} • ${req.location} • ${req.contact}", style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        EmbossedOutlinedButton(text = "সংগৃহীত", onClick = { onUpdateStatus(req.id, "fulfilled") })
                        EmbossedOutlinedButton(text = "বাতিল", accentColor = MaterialTheme.colorScheme.tertiary, onClick = { onUpdateStatus(req.id, "cancelled") })
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminActivitiesSection(
    activitiesState: UiState<List<ActivityRecord>>,
    actionLoading: Boolean,
    onSaveActivity: (android.content.Context, String?, String, String, String, Uri?, String?, String, String, Long, Long, Double, String) -> Unit
) {
    var showDialog by remember { mutableStateOf(false) }
    val activities = (activitiesState as? UiState.Success)?.data.orEmpty()

    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        EmbossedOutlinedButton(
            text = "নতুন কার্যক্রম যোগ করুন",
            icon = Icons.Outlined.Add,
            filled = true,
            onClick = { showDialog = true },
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(10.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
            if (activities.isEmpty()) {
                item { EmptyStateCard(Icons.Outlined.Campaign, "কোনো কার্যক্রম নেই", "ছবি ও বিবরণসহ নতুন মানবিক কার্যক্রম যুক্ত করুন।") }
            } else {
                items(activities, key = { it.id }) { act ->
                    ActivitySummaryCard(activity = act, onClick = {})
                }
            }
        }
    }

    if (showDialog) {
        val context = LocalContext.current
        var title by remember { mutableStateOf("") }
        var desc by remember { mutableStateOf("") }
        var category by remember { mutableStateOf("খাদ্য বিতরণ") }
        var date by remember { mutableStateOf("") }
        var location by remember { mutableStateOf("") }
        var participants by remember { mutableStateOf("10") }
        var beneficiaries by remember { mutableStateOf("50") }
        var budget by remember { mutableStateOf("0") }
        var status by remember { mutableStateOf("completed") }
        var imageUri by remember { mutableStateOf<Uri?>(null) }
        val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> if (uri != null) imageUri = uri }

        AlertDialog(
            onDismissRequest = { showDialog = false },
            title = { Text("নতুন কার্যক্রম যুক্ত করুন") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("শিরোনাম *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("বিবরণ *") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = category, onValueChange = { category = it }, label = { Text("ক্যাটাগরি") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = date, onValueChange = { date = it }, label = { Text("তারিখ") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = location, onValueChange = { location = it }, label = { Text("স্থান") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = beneficiaries, onValueChange = { beneficiaries = it }, label = { Text("উপকারভোগী সংখ্যা") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = budget, onValueChange = { budget = it }, label = { Text("বাজেট (৳)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = status == "ongoing", onClick = { status = "ongoing" }, label = { Text("চলমান") })
                        FilterChip(selected = status == "completed", onClick = { status = "completed" }, label = { Text("সম্পন্ন") })
                    }
                    EmbossedOutlinedButton(
                        text = if (imageUri != null) "ছবি নির্বাচিত হয়েছে" else "কার্যক্রমের ছবি যুক্ত করুন",
                        icon = Icons.Outlined.PhotoLibrary,
                        onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                EmbossedOutlinedButton(
                    text = "প্রকাশ করুন",
                    filled = true,
                    loading = actionLoading,
                    enabled = title.isNotBlank() && desc.isNotBlank(),
                    onClick = {
                        onSaveActivity(
                            context, null, title, desc, category, imageUri, null, date, location,
                            participants.toLongOrNull() ?: 0L, beneficiaries.toLongOrNull() ?: 0L, budget.toDoubleOrNull() ?: 0.0, status
                        )
                        showDialog = false
                    }
                )
            },
            dismissButton = { TextButton(onClick = { showDialog = false }) { Text("বাতিল") } }
        )
    }
}

@Composable
private fun AdminReliefAndZakatSection(
    reliefState: UiState<List<ReliefDistribution>>,
    zakatState: UiState<List<ZakatRecord>>,
    canVerifyRelief: Boolean,
    canVerifyZakat: Boolean,
    onUpdateReliefStatus: (String, String) -> Unit,
    onVerifyZakat: (String) -> Unit
) {
    val reliefs = (reliefState as? UiState.Success)?.data.orEmpty()
    val zakats = (zakatState as? UiState.Success)?.data.orEmpty()

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        if (canVerifyRelief) {
            item {
                Text(
                    "ত্রাণ বিতরণ যাচাই (${reliefs.size})",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            if (reliefs.isEmpty()) {
                item {
                    EmptyStateCard(Icons.Outlined.Inventory2, "কোনো ত্রাণ রেকর্ড নেই", "সদস্যদের জমা দেওয়া ত্রাণ বিতরণ এখানে যাচাই করুন।")
                }
            } else {
                items(reliefs, key = { it.id }) { dist ->
                    EmbossedCard(modifier = Modifier.fillMaxWidth()) {
                        Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                            Text(dist.beneficiaryName, style = MaterialTheme.typography.titleMedium)
                            StatusPill(dist.status, MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.primary)
                        }
                        Text("${dist.aidType} (${dist.quantity}) • ${dist.location}", style = MaterialTheme.typography.bodySmall)
                        Text("রিপোর্টার: ${dist.reporterName} • তারিখ: ${dist.distributionDate}", style = MaterialTheme.typography.bodySmall)
                        if (dist.status != "distributed") {
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (dist.status == "pending") {
                                    EmbossedOutlinedButton(text = "যাচাই করুন", onClick = { onUpdateReliefStatus(dist.id, "verified") })
                                }
                                EmbossedOutlinedButton(text = "বিতরণ সম্পন্ন", filled = true, onClick = { onUpdateReliefStatus(dist.id, "distributed") })
                            }
                        }
                    }
                }
            }
        }

        if (canVerifyZakat) {
            item {
                Spacer(Modifier.height(6.dp))
                Text(
                    "জাকাত ও সাদাকা যাচাই (${zakats.size})",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            if (zakats.isEmpty()) {
                item {
                    EmptyStateCard(Icons.Outlined.Calculate, "কোনো জাকাত প্রতিশ্রুতি নেই", "সদস্যদের জাকাত ও সাদাকা প্রতিশ্রুতি এখানে যাচাই করুন।")
                }
            } else {
                items(zakats, key = { it.id }) { rec ->
                    EmbossedCard(modifier = Modifier.fillMaxWidth()) {
                        Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                            Text("${rec.donorName} • ৳${rec.amount.toLong()}", style = MaterialTheme.typography.titleMedium)
                            StatusPill(
                                label = if (rec.status == "verified") "যাচাইকৃত" else "অপেক্ষমাণ",
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.primary
                            )
                        }
                        Text("ধরন: ${rec.category} • ${rec.notes}", style = MaterialTheme.typography.bodySmall)
                        if (rec.status != "verified") {
                            Spacer(Modifier.height(8.dp))
                            EmbossedOutlinedButton(
                                text = "জাকাত প্রাপ্তি যাচাই করুন",
                                filled = true,
                                onClick = { onVerifyZakat(rec.id) }
                            )
                        }
                    }
                }
            }
        }
    }
}
