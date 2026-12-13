package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.model.*
import com.example.data.remote.LiveMemberPresence
import com.example.data.remote.UiState
import com.example.ui.theme.EmbossedCard
import com.example.ui.theme.EmbossedOutlinedButton
import com.example.ui.theme.EmptyStateCard
import com.example.ui.theme.StatusPill
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.*

// =========================================================================
// 1. ZAKAT CALCULATOR & RELIEF FUND TRACKER
// =========================================================================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ZakatAndFundScreen(
    userProfile: UserProfile,
    zakatState: UiState<List<ZakatRecord>>,
    actionLoading: Boolean,
    onBack: () -> Unit,
    onSubmitZakat: (category: String, netWealth: Double, calculatedZakat: Double, amount: Double, notes: String) -> Unit,
    onVerifyZakat: (recordId: String) -> Unit
) {
    var cashInput by remember { mutableStateOf("") }
    var goldInput by remember { mutableStateOf("") }
    var silverInput by remember { mutableStateOf("") }
    var businessInput by remember { mutableStateOf("") }
    var debtInput by remember { mutableStateOf("") }
    var nisabThreshold by remember { mutableDoubleStateOf(120_000.0) } // Silver-standard default BDT

    var showPledgeDialog by remember { mutableStateOf(false) }
    var pledgeCategory by remember { mutableStateOf("zakat") }
    var pledgeAmountText by remember { mutableStateOf("") }
    var pledgeNotes by remember { mutableStateOf("") }

    val totalAssets = (cashInput.toDoubleOrNull() ?: 0.0) +
        (goldInput.toDoubleOrNull() ?: 0.0) +
        (silverInput.toDoubleOrNull() ?: 0.0) +
        (businessInput.toDoubleOrNull() ?: 0.0)
    val totalDebt = debtInput.toDoubleOrNull() ?: 0.0
    val netWealth = (totalAssets - totalDebt).coerceAtLeast(0.0)
    val zakatDue = if (netWealth >= nisabThreshold) (netWealth * 0.025) else 0.0

    val records = (zakatState as? UiState.Success)?.data.orEmpty()
    val verifiedTotal = records.filter { it.status == "verified" }.sumOf { it.amount }
    val isFinanceAdmin = userProfile.hasPerm("manage_finance")

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("জাকাত ক্যালকুলেটর ও তহবিল") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "পিছনে")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            item {
                EmbossedCard(
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        "নিসাব ও জাকাত হিসাব (২.৫%)",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "বার্ষিক সঞ্চয় নিসাব পরিমাণ পূর্ণ হলে ২.৫% হারে জাকাত ফরজ হয়।",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = nisabThreshold == 120_000.0,
                            onClick = { nisabThreshold = 120_000.0 },
                            label = { Text("রুপার নিসাব (৳১.২০ লক্ষ)") }
                        )
                        FilterChip(
                            selected = nisabThreshold == 950_000.0,
                            onClick = { nisabThreshold = 950_000.0 },
                            label = { Text("স্বর্ণের নিসাব (৳৯.৫০ লক্ষ)") }
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = cashInput,
                        onValueChange = { cashInput = it },
                        label = { Text("নগদ টাকা ও ব্যাংক ব্যালেন্স (৳)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("zakat_cash_input")
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedTextField(
                            value = goldInput,
                            onValueChange = { goldInput = it },
                            label = { Text("স্বর্ণের মূল্য (৳)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = silverInput,
                            onValueChange = { silverInput = it },
                            label = { Text("রুপার মূল্য (৳)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedTextField(
                            value = businessInput,
                            onValueChange = { businessInput = it },
                            label = { Text("ব্যবসা / বিনিয়োগ (৳)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = debtInput,
                            onValueChange = { debtInput = it },
                            label = { Text("পরিশোধযোগ্য ঋণ (৳)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    HorizontalDivider()
                    Spacer(Modifier.height(10.dp))
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column {
                            Text("নিট সম্পদ", style = MaterialTheme.typography.bodySmall)
                            Text(
                                "৳${netWealth.toLong()}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("প্রদেয় জাকাত (২.৫%)", style = MaterialTheme.typography.bodySmall)
                            Text(
                                "৳${zakatDue.toLong()}",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    EmbossedOutlinedButton(
                        text = if (zakatDue > 0.0) "জাকাত / সাদাকা প্রতিশ্রুতি জমা দিন" else "সাদাকা বা ফিতরা প্রদান করুন",
                        icon = Icons.Outlined.VolunteerActivism,
                        filled = true,
                        tag = "open_zakat_pledge_btn",
                        onClick = {
                            pledgeCategory = if (zakatDue > 0.0) "zakat" else "sadaqah"
                            pledgeAmountText = if (zakatDue > 0.0) zakatDue.toLong().toString() else ""
                            showPledgeDialog = true
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            item {
                EmbossedCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column {
                            Text("যাচাইকৃত জাকাত ও সাদাকা তহবিল", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "মোট রেকর্ড: ${records.size}টি",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            "৳${verifiedTotal.toLong()}",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            item {
                Text(
                    text = if (isFinanceAdmin) "সকল জাকাত ও সাদাকা তালিকা" else "আপনার জাকাত ও সাদাকা রেকর্ড",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            if (zakatState is UiState.Loading) {
                item {
                    Box(Modifier.fillMaxWidth().padding(20.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
            } else if (records.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Outlined.Calculate,
                        title = "কোনো জাকাত বা সাদাকা রেকর্ড নেই",
                        subtitle = "উপরের ক্যালকুলেটর দিয়ে হিসাব করে আপনার অনুদানের প্রতিশ্রুতি জমা দিন।"
                    )
                }
            } else {
                items(records, key = { it.id }) { rec ->
                    EmbossedCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${rec.donorName} • ৳${rec.amount.toLong()}", style = MaterialTheme.typography.titleMedium)
                                val catBn = when (rec.category) {
                                    "sadaqah" -> "সাদাকা"
                                    "fitrah" -> "ফিতরা"
                                    else -> "জাকাত"
                                }
                                Text(
                                    "$catBn • নিট সম্পদ: ৳${rec.netWealth.toLong()}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (rec.notes.isNotBlank()) {
                                    Text(rec.notes, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                            StatusPill(
                                label = if (rec.status == "verified") "যাচাইকৃত" else "অপেক্ষমাণ",
                                containerColor = if (rec.status == "verified")
                                    MaterialTheme.colorScheme.primaryContainer
                                else MaterialTheme.colorScheme.tertiaryContainer,
                                contentColor = if (rec.status == "verified")
                                    MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.tertiary
                            )
                        }
                        if (isFinanceAdmin && rec.status != "verified") {
                            Spacer(Modifier.height(8.dp))
                            EmbossedOutlinedButton(
                                text = "প্রাপ্তি যাচাই করুন",
                                icon = Icons.Outlined.Verified,
                                onClick = { onVerifyZakat(rec.id) },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }
        }
    }

    if (showPledgeDialog) {
        AlertDialog(
            onDismissRequest = { showPledgeDialog = false },
            title = { Text("জাকাত / সাদাকা জমা দিন") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("zakat" to "জাকাত", "sadaqah" to "সাদাকা", "fitrah" to "ফিতরা").forEach { (k, label) ->
                            FilterChip(
                                selected = pledgeCategory == k,
                                onClick = { pledgeCategory = k },
                                label = { Text(label) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = pledgeAmountText,
                        onValueChange = { pledgeAmountText = it },
                        label = { Text("পরিমাণ (৳) *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = pledgeNotes,
                        onValueChange = { pledgeNotes = it },
                        label = { Text("মন্তব্য / খাত (ঐচ্ছিক)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                val amt = pledgeAmountText.toDoubleOrNull() ?: 0.0
                EmbossedOutlinedButton(
                    text = "জমা দিন",
                    filled = true,
                    loading = actionLoading,
                    enabled = amt > 0.0,
                    onClick = {
                        onSubmitZakat(pledgeCategory, netWealth, zakatDue, amt, pledgeNotes)
                        showPledgeDialog = false
                    }
                )
            },
            dismissButton = {
                TextButton(onClick = { showPledgeDialog = false }) { Text("বাতিল") }
            }
        )
    }
}

// =========================================================================
// 2. DIGITAL MEMBER ID CARD & VOLUNTEER ROSTER
// =========================================================================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MemberIdAndVolunteersScreen(
    userProfile: UserProfile,
    volunteersState: UiState<List<VolunteerPublicProfile>>,
    onlineUsers: Map<String, LiveMemberPresence>,
    onBack: () -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var searchQuery by remember { mutableStateOf("") }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("ডিজিটাল আইডি ও স্বেচ্ছাসেবক") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "পিছনে")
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
            TabRow(selectedTabIndex = selectedTab) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("সদস্য আইডি কার্ড") }
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("স্বেচ্ছাসেবক তালিকা") }
                )
            }

            if (selectedTab == 0) {
                val memberCode = remember(userProfile.userId) {
                    "MS-${userProfile.userId.take(6).uppercase(Locale.US)}"
                }
                Column(
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp)
                ) {
                    EmbossedCard(
                        cornerRadius = 24.dp,
                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("digital_member_id_card")
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column {
                                Text(
                                    OrgConstants.ORG_NAME,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    OrgConstants.ORG_MOTTO,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                            }
                            StatusPill(
                                label = if (userProfile.status == "active") "সক্রিয় সদস্য" else "যাচাইধীন",
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            )
                        }

                        Spacer(Modifier.height(16.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (userProfile.photoURL.isNotBlank()) {
                                AsyncImage(
                                    model = userProfile.photoURL,
                                    contentDescription = userProfile.name,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(76.dp)
                                        .clip(RoundedCornerShape(18.dp))
                                        .border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(18.dp))
                                )
                            } else {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(76.dp)
                                        .clip(RoundedCornerShape(18.dp))
                                        .background(MaterialTheme.colorScheme.surface)
                                ) {
                                    Icon(
                                        Icons.Outlined.Person,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(38.dp)
                                    )
                                }
                            }
                            Spacer(Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(userProfile.name, style = MaterialTheme.typography.titleLarge)
                                Text(
                                    when (userProfile.role) {
                                        "super_admin" -> "সুপার অ্যাডমিন"
                                        "admin" -> "সাংগঠনিক অ্যাডমিন"
                                        else -> "সাধারণ সদস্য"
                                    },
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text("আইডি নম্বর: $memberCode", style = MaterialTheme.typography.bodySmall)
                                Text("মোবাইল: ${userProfile.phone}", style = MaterialTheme.typography.bodySmall)
                            }
                        }

                        Spacer(Modifier.height(16.dp))
                        HorizontalDivider()
                        Spacer(Modifier.height(14.dp))

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "যাচাইকরণ কোড",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    memberCode,
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    userProfile.email,
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = Color.White,
                                modifier = Modifier
                                    .size(96.dp)
                                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp))
                                    .padding(8.dp)
                            ) {
                                MemberQrMatrixCanvas(
                                    seed = "${userProfile.userId}:$memberCode",
                                    fgColor = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            } else {
                val volunteers = (volunteersState as? UiState.Success)?.data.orEmpty()
                val filtered = volunteers.filter {
                    searchQuery.isBlank() ||
                        it.name.contains(searchQuery, ignoreCase = true) ||
                        it.skills.contains(searchQuery, ignoreCase = true) ||
                        it.bloodGroup.contains(searchQuery, ignoreCase = true)
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp)
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        label = { Text("নাম, দক্ষতা বা রক্তের গ্রুপ দিয়ে খুঁজুন") },
                        leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("volunteer_roster_search")
                    )
                    Spacer(Modifier.height(12.dp))
                    when (volunteersState) {
                        is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                        is UiState.Error -> EmptyStateCard(
                            Icons.Outlined.ErrorOutline,
                            "স্বেচ্ছাসেবক তালিকা লোড হয়নি",
                            volunteersState.message
                        )
                        is UiState.Success -> {
                            if (filtered.isEmpty()) {
                                EmptyStateCard(
                                    icon = Icons.Outlined.Handshake,
                                    title = "কোনো স্বেচ্ছাসেবক পাওয়া যায়নি",
                                    subtitle = "অ্যাডমিন প্যানেল থেকে স্বেচ্ছাসেবক যুক্ত করা হলে এখানে দেখা যাবে।"
                                )
                            } else {
                                LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    items(filtered, key = { it.id }) { v ->
                                        val isOnline = onlineUsers.values.any { it.online && it.name == v.name }
                                        EmbossedCard(modifier = Modifier.fillMaxWidth()) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                if (v.photoURL.isNotBlank()) {
                                                    AsyncImage(
                                                        model = v.photoURL,
                                                        contentDescription = v.name,
                                                        contentScale = ContentScale.Crop,
                                                        modifier = Modifier.size(48.dp).clip(CircleShape)
                                                    )
                                                } else {
                                                    Box(
                                                        contentAlignment = Alignment.Center,
                                                        modifier = Modifier
                                                            .size(48.dp)
                                                            .clip(CircleShape)
                                                            .background(MaterialTheme.colorScheme.primaryContainer)
                                                    ) {
                                                        Icon(Icons.Outlined.Handshake, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                                    }
                                                }
                                                Spacer(Modifier.width(12.dp))
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                                        Text(v.name, style = MaterialTheme.typography.titleMedium)
                                                        if (isOnline) {
                                                            Spacer(Modifier.width(6.dp))
                                                            StatusPill("অনলাইন", MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.primary)
                                                        }
                                                    }
                                                    Text("দক্ষতা: ${v.skills}", style = MaterialTheme.typography.bodySmall)
                                                    Text(
                                                        "সময়: ${v.availability} • অবস্থা: ${if (v.status == "active") "সক্রিয়" else "নিষ্ক্রিয়"}",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                                if (v.bloodGroup.isNotBlank()) {
                                                    StatusPill(
                                                        label = v.bloodGroup,
                                                        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                                        contentColor = MaterialTheme.colorScheme.tertiary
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
            }
        }
    }
}

@Composable
private fun MemberQrMatrixCanvas(
    seed: String,
    fgColor: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.fillMaxSize()) {
        val gridSize = 11
        val cellW = size.width / gridSize
        val cellH = size.height / gridSize
        var hash = seed.hashCode().toLong() and 0xFFFFFFFFL

        for (row in 0 until gridSize) {
            for (col in 0 until gridSize) {
                val isFinder =
                    (row < 3 && col < 3) ||
                        (row < 3 && col >= gridSize - 3) ||
                        (row >= gridSize - 3 && col < 3)
                val fill = if (isFinder) {
                    val rLocal = if (row >= gridSize - 3) row - (gridSize - 3) else row
                    val cLocal = if (col >= gridSize - 3) col - (gridSize - 3) else col
                    !(rLocal == 1 && cLocal == 1)
                } else {
                    hash = (hash * 1664525L + 1013904223L) and 0xFFFFFFFFL
                    ((hash shr 16) and 1L) == 1L
                }
                if (fill) {
                    drawRect(
                        color = fgColor,
                        topLeft = Offset(col * cellW, row * cellH),
                        size = Size(cellW * 0.92f, cellH * 0.92f)
                    )
                }
            }
        }
    }
}

// =========================================================================
// 3. DAILY PRAYER TIMES & HADITH / MAREFAT REFLECTION
// =========================================================================

private data class BdDivisionCoords(
    val nameBn: String,
    val lat: Double,
    val lon: Double
)

private data class PrayerWaqt(
    val nameBn: String,
    val minutesFromMidnight: Int
) {
    fun formattedTime(): String {
        val h24 = (minutesFromMidnight / 60).mod(24)
        val m = minutesFromMidnight.mod(60)
        val amPm = if (h24 < 12) "পূর্বাহ্ণ" else "অপরাহ্ণ"
        val h12 = when {
            h24 == 0 -> 12
            h24 > 12 -> h24 - 12
            else -> h24
        }
        return String.format(Locale.US, "%02d:%02d %s", h12, m, amPm)
    }
}

private data class HadithReflection(
    val id: String,
    val title: String,
    val arabicOrRef: String,
    val translationBn: String,
    val marefatLessonBn: String
)

private val BD_DIVISIONS = listOf(
    BdDivisionCoords("ঢাকা", 23.8103, 90.4125),
    BdDivisionCoords("চট্টগ্রাম", 22.3569, 91.7832),
    BdDivisionCoords("সিলেট", 24.8949, 91.8687),
    BdDivisionCoords("রাজশাহী", 24.3745, 88.6042),
    BdDivisionCoords("খুলনা", 22.8456, 89.5403),
    BdDivisionCoords("বরিশাল", 22.7010, 90.3535),
    BdDivisionCoords("রংপুর", 25.7439, 89.2752),
    BdDivisionCoords("ময়মনসিংহ", 24.7471, 90.4203)
)

private val DAILY_REFLECTIONS = listOf(
    HadithReflection(
        id = "h1",
        title = "মানবতার সেবা ও সৃষ্টির প্রতি দয়া",
        arabicOrRef = "সহীহ বুখারী ও মুসলিম",
        translationBn = "“তোমরা জমিনবাসীদের প্রতি দয়া করো, তাহলে আসমানওয়ালা (আল্লাহ) তোমাদের প্রতি দয়া করবেন।”",
        marefatLessonBn = "মারেফতের প্রকৃত সাধনা মানেই সৃষ্টির মাঝে স্রষ্টার করুণা খুঁজে পাওয়া এবং বিপন্ন মানুষের পাশে নিঃস্বার্থভাবে দাঁড়ানো।"
    ),
    HadithReflection(
        id = "h2",
        title = "নিয়ত ও আত্মশুদ্ধি (ইহসান)",
        arabicOrRef = "সহীহ বুখারী — হাদিস নং ১",
        translationBn = "“সকল আমল নিয়তের ওপর নির্ভরশীল, এবং প্রত্যেক ব্যক্তি তা-ই পাবে যা সে নিয়ত করেছে।”",
        marefatLessonBn = "লোক দেখানো আমল নয়, বরং অন্তরের পরিশুদ্ধ নিয়ত ও আল্লাহর সন্তুষ্টিই বান্দাকে প্রকৃত আধ্যাত্মিক উচ্চতায় পৌঁছে দেয়।"
    ),
    HadithReflection(
        id = "h3",
        title = "মুমিনের চরিত্র ও ভ্রাতৃত্ব",
        arabicOrRef = "সহীহ মুসলিম",
        translationBn = "“আল্লাহ তোমাদের চেহারা ও সম্পদের দিকে তাকান না; বরং তিনি তোমাদের অন্তর ও আমলের দিকে তাকান।”",
        marefatLessonBn = "বাহ্যিক আড়ম্বর ত্যাগ করে অন্তরকে হিংসা-বিদ্বেষ থেকে মুক্ত রাখা এবং সমাজকল্যাণে অংশ নেওয়া মারফতি আদর্শ।"
    )
)

private fun calculateBangladeshPrayers(
    lat: Double,
    lon: Double,
    isHanafiAsr: Boolean
): List<PrayerWaqt> {
    val cal = Calendar.getInstance()
    val dayOfYear = cal.get(Calendar.DAY_OF_YEAR)
    val tz = 6.0 // Asia/Dhaka UTC+6

    val gamma = 2.0 * PI / 365.0 * (dayOfYear - 1)
    val eqTime = 229.18 * (
        0.000075 +
            0.001868 * cos(gamma) -
            0.032077 * sin(gamma) -
            0.014615 * cos(2 * gamma) -
            0.040849 * sin(2 * gamma)
        )
    val decl = 0.006918 -
        0.399912 * cos(gamma) +
        0.070257 * sin(gamma) -
        0.006758 * cos(2 * gamma) +
        0.000907 * sin(2 * gamma) -
        0.002697 * cos(3 * gamma) +
        0.00148 * sin(3 * gamma)

    val latRad = Math.toRadians(lat)
    val dhuhrMinutes = (720.0 - 4.0 * lon - eqTime + tz * 60.0).roundToInt()

    fun hourAngleMinutes(zenithDeg: Double): Int {
        val cosHa = (cos(Math.toRadians(zenithDeg)) - sin(latRad) * sin(decl)) /
            (cos(latRad) * cos(decl))
        val clamped = cosHa.coerceIn(-0.999, 0.999)
        return (Math.toDegrees(acos(clamped)) * 4.0).roundToInt()
    }

    val fajrOffset = hourAngleMinutes(90.0 + 18.0)
    val sunriseOffset = hourAngleMinutes(90.833)
    val asrShadowFactor = if (isHanafiAsr) 2.0 else 1.0
    val asrAltAngle = atan(1.0 / (asrShadowFactor + tan(abs(latRad - decl))))
    val asrZenith = 90.0 - Math.toDegrees(asrAltAngle)
    val asrOffset = hourAngleMinutes(asrZenith)
    val ishaOffset = hourAngleMinutes(90.0 + 18.0)

    return listOf(
        PrayerWaqt("ফজর", dhuhrMinutes - fajrOffset),
        PrayerWaqt("সূর্যোদয়", dhuhrMinutes - sunriseOffset),
        PrayerWaqt("যোহর", dhuhrMinutes + 2),
        PrayerWaqt("আসর", dhuhrMinutes + asrOffset),
        PrayerWaqt("মাগরিব", dhuhrMinutes + sunriseOffset + 2),
        PrayerWaqt("ইশা", dhuhrMinutes + ishaOffset)
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrayerAndHadithScreen(
    onBack: () -> Unit,
    onAskAiReflection: (String) -> Unit
) {
    var selectedDiv by remember { mutableStateOf(BD_DIVISIONS.first()) }
    var isHanafi by remember { mutableStateOf(true) }
    var nowMinutes by remember { mutableIntStateOf(0) }
    var nowSeconds by remember { mutableIntStateOf(0) }

    LaunchedEffect(Unit) {
        while (true) {
            val cal = Calendar.getInstance()
            nowMinutes = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
            nowSeconds = cal.get(Calendar.SECOND)
            delay(1000L)
        }
    }

    val prayers = remember(selectedDiv, isHanafi) {
        calculateBangladeshPrayers(selectedDiv.lat, selectedDiv.lon, isHanafi)
    }

    val nextWaqt = prayers.firstOrNull { it.minutesFromMidnight > nowMinutes } ?: prayers.first()
    val diffMins = if (nextWaqt.minutesFromMidnight > nowMinutes) {
        nextWaqt.minutesFromMidnight - nowMinutes
    } else {
        (1440 - nowMinutes) + nextWaqt.minutesFromMidnight
    }
    val countdownText = String.format(
        Locale.US,
        "%02d ঘণ্টা %02d মিনিট %02d সেকেন্ড",
        diffMins / 60,
        diffMins % 60,
        (59 - nowSeconds).coerceAtLeast(0)
    )
    val todayLabel = remember {
        SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date())
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("নামাজের সময় ও দৈনিক হাদিস") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "পিছনে")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            item {
                EmbossedCard(
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("prayer_countdown_card")
                ) {
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column {
                            Text("পরবর্তী ওয়াক্ত: ${nextWaqt.nameBn}", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                            Text(countdownText, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        }
                        StatusPill(todayLabel, MaterialTheme.colorScheme.surface, MaterialTheme.colorScheme.primary)
                    }
                    Spacer(Modifier.height(10.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(BD_DIVISIONS) { div ->
                            FilterChip(
                                selected = selectedDiv.nameBn == div.nameBn,
                                onClick = { selectedDiv = div },
                                label = { Text(div.nameBn) }
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = isHanafi,
                            onClick = { isHanafi = true },
                            label = { Text("হানাফী আসর") }
                        )
                        FilterChip(
                            selected = !isHanafi,
                            onClick = { isHanafi = false },
                            label = { Text("শাফেয়ী/জুমহুর আসর") }
                        )
                    }
                }
            }

            item {
                EmbossedCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        "${selectedDiv.nameBn} বিভাগের আজকের সময়সূচি",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.height(8.dp))
                    prayers.forEachIndexed { idx, w ->
                        val isNext = w.nameBn == nextWaqt.nameBn
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (isNext) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                                    else Color.Transparent
                                )
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                        ) {
                            Text(
                                w.nameBn,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = if (isNext) FontWeight.Bold else FontWeight.Medium
                            )
                            Text(
                                w.formattedTime(),
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (isNext) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                            )
                        }
                        if (idx < prayers.lastIndex) HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
                    }
                }
            }

            item {
                Text(
                    "দৈনিক হাদিস ও মারেফত ভাবনা",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            items(DAILY_REFLECTIONS, key = { it.id }) { ref ->
                EmbossedCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(ref.title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                        StatusPill(ref.arabicOrRef, MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.secondary)
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(ref.translationBn, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(6.dp))
                    Text(ref.marefatLessonBn, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(10.dp))
                    EmbossedOutlinedButton(
                        text = "মারফতি এআই-কে বিস্তারিত জিজ্ঞাসা করুন",
                        icon = Icons.Outlined.AutoAwesome,
                        onClick = {
                            onAskAiReflection("'${ref.title}' এবং ${ref.translationBn} — এই হাদিসের আলোকে মারেফত ও মানবসেবার ব্যাখ্যা দিন।")
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

// =========================================================================
// 4. RELIEF DISTRIBUTION & BENEFICIARY VERIFICATION TRACKER
// =========================================================================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReliefVerificationScreen(
    userProfile: UserProfile,
    reliefState: UiState<List<ReliefDistribution>>,
    actionLoading: Boolean,
    onBack: () -> Unit,
    onSubmitRelief: (
        context: android.content.Context,
        beneficiaryName: String,
        contactSuffix: String,
        familySize: Long,
        aidType: String,
        quantity: String,
        location: String,
        distributionDate: String,
        proofPhotoUri: Uri?
    ) -> Unit,
    onUpdateReliefStatus: (distributionId: String, status: String) -> Unit
) {
    var showAddDialog by remember { mutableStateOf(false) }
    var filterStatus by remember { mutableStateOf("all") }
    val canVerify = userProfile.hasPerm("manage_activities") || userProfile.hasPerm("manage_services")
    val distributions = (reliefState as? UiState.Success)?.data.orEmpty()
    val filtered = distributions.filter { filterStatus == "all" || it.status == filterStatus }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("ত্রাণ বিতরণ ও উপকারভোগী যাচাই") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "পিছনে")
                    }
                }
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showAddDialog = true },
                icon = { Icon(Icons.Outlined.Add, contentDescription = null) },
                text = { Text("নতুন ত্রাণ এন্ট্রি") },
                modifier = Modifier.testTag("add_relief_fab")
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp)
        ) {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 8.dp)
            ) {
                items(
                    listOf(
                        "all" to "সকল (${distributions.size})",
                        "pending" to "অপেক্ষমাণ",
                        "verified" to "যাচাইকৃত",
                        "distributed" to "বিতরণ সম্পন্ন"
                    )
                ) { (key, label) ->
                    FilterChip(
                        selected = filterStatus == key,
                        onClick = { filterStatus = key },
                        label = { Text(label) }
                    )
                }
            }

            when (reliefState) {
                is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
                is UiState.Error -> EmptyStateCard(
                    Icons.Outlined.ErrorOutline,
                    "ত্রাণ তথ্য লোড হয়নি",
                    reliefState.message
                )
                is UiState.Success -> {
                    if (filtered.isEmpty()) {
                        EmptyStateCard(
                            icon = Icons.Outlined.Inventory2,
                            title = "কোনো ত্রাণ বিতরণের রেকর্ড নেই",
                            subtitle = "উপকারভোগীর নাম, সহায়তার বিবরণ ও প্রমাণসহ নতুন ত্রাণ বিতরণ যুক্ত করুন।"
                        )
                    } else {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            contentPadding = PaddingValues(bottom = 84.dp)
                        ) {
                            items(filtered, key = { it.id }) { dist ->
                                EmbossedCard(modifier = Modifier.fillMaxWidth()) {
                                    Row(
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(dist.beneficiaryName, style = MaterialTheme.typography.titleMedium)
                                        StatusPill(
                                            label = when (dist.status) {
                                                "distributed" -> "বিতরণ সম্পন্ন"
                                                "verified" -> "যাচাইকৃত"
                                                else -> "অপেক্ষমাণ"
                                            },
                                            containerColor = when (dist.status) {
                                                "distributed" -> MaterialTheme.colorScheme.primaryContainer
                                                "verified" -> MaterialTheme.colorScheme.secondaryContainer
                                                else -> MaterialTheme.colorScheme.tertiaryContainer
                                            },
                                            contentColor = when (dist.status) {
                                                "distributed" -> MaterialTheme.colorScheme.primary
                                                "verified" -> MaterialTheme.colorScheme.secondary
                                                else -> MaterialTheme.colorScheme.tertiary
                                            }
                                        )
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    Text("${dist.aidType} — ${dist.quantity}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        "পরিবারের সদস্য: ${dist.familySize} জন • স্থান: ${dist.location}",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                    Text(
                                        "রিপোর্টার: ${dist.reporterName} • তারিখ: ${dist.distributionDate}" +
                                            if (dist.verifiedBy.isNotBlank()) " • যাচাইকারী: ${dist.verifiedBy}" else "",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (dist.proofPhotoUrl.isNotBlank()) {
                                        Spacer(Modifier.height(8.dp))
                                        AsyncImage(
                                            model = dist.proofPhotoUrl,
                                            contentDescription = "ত্রাণ বিতরণের প্রমাণ ছবি",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(150.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                        )
                                    }
                                    if (canVerify && dist.status != "distributed") {
                                        Spacer(Modifier.height(10.dp))
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                            if (dist.status == "pending") {
                                                EmbossedOutlinedButton(
                                                    text = "যাচাই করুন",
                                                    onClick = { onUpdateReliefStatus(dist.id, "verified") },
                                                    modifier = Modifier.weight(1f)
                                                )
                                            }
                                            EmbossedOutlinedButton(
                                                text = "বিতরণ সম্পন্ন",
                                                filled = true,
                                                onClick = { onUpdateReliefStatus(dist.id, "distributed") },
                                                modifier = Modifier.weight(1f)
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
    }

    if (showAddDialog) {
        val context = LocalContext.current
        var beneficiaryName by remember { mutableStateOf("") }
        var contactSuffix by remember { mutableStateOf("") }
        var familySize by remember { mutableStateOf("4") }
        var aidType by remember { mutableStateOf("খাদ্য সামগ্রী প্যাকেট") }
        var quantity by remember { mutableStateOf("১টি প্যাকেট (চাল, ডাল, তেল)") }
        var location by remember { mutableStateOf("") }
        var distDate by remember {
            mutableStateOf(SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(Date()))
        }
        var proofUri by remember { mutableStateOf<Uri?>(null) }
        val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            if (uri != null) proofUri = uri
        }

        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("ত্রাণ বিতরণ তথ্য যুক্ত করুন") },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.verticalScroll(rememberScrollState())
                ) {
                    OutlinedTextField(
                        value = beneficiaryName,
                        onValueChange = { beneficiaryName = it },
                        label = { Text("উপকারভোগীর নাম *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = contactSuffix,
                        onValueChange = { contactSuffix = it },
                        label = { Text("ফোনের শেষ ৪ ডিজিট / এনআইডি সংকেত") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = familySize,
                        onValueChange = { familySize = it },
                        label = { Text("পরিবারের সদস্য সংখ্যা") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = aidType,
                        onValueChange = { aidType = it },
                        label = { Text("ত্রাণের ধরন *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = quantity,
                        onValueChange = { quantity = it },
                        label = { Text("পরিমাণ *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = location,
                        onValueChange = { location = it },
                        label = { Text("এলাকা / ঠিকানা") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = distDate,
                        onValueChange = { distDate = it },
                        label = { Text("তারিখ") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    EmbossedOutlinedButton(
                        text = if (proofUri != null) "প্রমাণ ছবি নির্বাচিত হয়েছে" else "প্রমাণ ছবি সংযুক্ত করুন (ঐচ্ছিক)",
                        icon = Icons.Outlined.PhotoLibrary,
                        onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                EmbossedOutlinedButton(
                    text = "জমা দিন",
                    filled = true,
                    loading = actionLoading,
                    enabled = beneficiaryName.isNotBlank() && aidType.isNotBlank() && quantity.isNotBlank(),
                    onClick = {
                        onSubmitRelief(
                            context,
                            beneficiaryName,
                            contactSuffix,
                            familySize.toLongOrNull() ?: 1L,
                            aidType,
                            quantity,
                            location,
                            distDate,
                            proofUri
                        )
                        showAddDialog = false
                    }
                )
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) { Text("বাতিল") }
            }
        )
    }
}
