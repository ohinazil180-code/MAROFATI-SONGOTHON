package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import com.example.data.remote.UiState
import com.example.ui.theme.EmbossedCard
import com.example.ui.theme.EmbossedOutlinedButton
import com.example.ui.theme.EmptyStateCard
import com.example.ui.theme.StatusPill

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BloodDonationScreen(
    userProfile: UserProfile,
    donorsState: UiState<List<BloodDonor>>,
    requestsState: UiState<List<BloodRequest>>,
    onBack: () -> Unit,
    onCreateRequest: (patient: String, group: String, hospital: String, location: String, date: String, units: Long, contact: String, urgency: String) -> Unit,
    onUpdateRequestStatus: (requestId: String, status: String) -> Unit,
    onRegisterDonor: (group: String, phone: String, count: Long, lastDate: String, available: Boolean) -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var selectedBloodFilter by remember { mutableStateOf("সব") }
    var showRequestDialog by remember { mutableStateOf(false) }
    var showDonorDialog by remember { mutableStateOf(false) }

    val canManageBlood = userProfile.hasPerm("manage_blood")

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("রক্তদান ও রক্তের অনুরোধ") },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("blood_back_btn")) {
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
                .padding(horizontal = 16.dp)
        ) {
            TabRow(selectedTabIndex = selectedTab) {
                Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("রক্তের অনুরোধ") })
                Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("রক্তদাতা তালিকা") })
            }
            Spacer(Modifier.height(10.dp))

            // Blood group filter
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val options = listOf("সব") + OrgConstants.BLOOD_GROUPS
                items(options) { bg ->
                    FilterChip(
                        selected = selectedBloodFilter == bg,
                        onClick = { selectedBloodFilter = bg },
                        label = { Text(bg) }
                    )
                }
            }
            Spacer(Modifier.height(10.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                EmbossedOutlinedButton(
                    text = "রক্তের অনুরোধ করুন",
                    icon = Icons.Outlined.Bloodtype,
                    accentColor = MaterialTheme.colorScheme.tertiary,
                    filled = true,
                    tag = "new_blood_request_btn",
                    modifier = Modifier.weight(1f),
                    onClick = { showRequestDialog = true }
                )
                EmbossedOutlinedButton(
                    text = "রক্তদাতা হোন",
                    icon = Icons.Outlined.FavoriteBorder,
                    tag = "register_donor_btn",
                    modifier = Modifier.weight(1f),
                    onClick = { showDonorDialog = true }
                )
            }
            Spacer(Modifier.height(12.dp))

            if (selectedTab == 0) {
                when (requestsState) {
                    is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                    is UiState.Error -> EmptyStateCard(Icons.Outlined.ErrorOutline, "তথ্য লোড হয়নি", requestsState.message)
                    is UiState.Success -> {
                        val filtered = requestsState.data.filter {
                            selectedBloodFilter == "সব" || it.bloodGroup.equals(selectedBloodFilter, ignoreCase = true)
                        }
                        if (filtered.isEmpty()) {
                            EmptyStateCard(
                                icon = Icons.Outlined.Bloodtype,
                                title = "কোনো রক্তের অনুরোধ নেই",
                                subtitle = "জরুরি রক্তের প্রয়োজন হলে উপরের বাটন থেকে অনুরোধ পোস্ট করুন।"
                            )
                        } else {
                            LazyColumn(
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                contentPadding = PaddingValues(bottom = 24.dp)
                            ) {
                                items(filtered, key = { it.id }) { req ->
                                    EmbossedCard(modifier = Modifier.fillMaxWidth()) {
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
                                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                StatusPill(
                                                    label = when (req.urgency) {
                                                        "critical" -> "অতি জরুরি"
                                                        "urgent" -> "জরুরি"
                                                        else -> "সাধারণ"
                                                    },
                                                    containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                                    contentColor = MaterialTheme.colorScheme.tertiary
                                                )
                                                StatusPill(
                                                    label = when (req.status) {
                                                        "fulfilled" -> "সংগ্রহ হয়েছে"
                                                        "cancelled" -> "বাতিল"
                                                        else -> "চলমান"
                                                    },
                                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                                    contentColor = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                        }
                                        Spacer(Modifier.height(10.dp))
                                        Text("রোগী: ${req.patientName}", style = MaterialTheme.typography.titleMedium)
                                        Text("হাসপাতাল: ${req.hospital} (${req.location})", style = MaterialTheme.typography.bodyMedium)
                                        Text("প্রয়োজন: ${req.requiredDate} • ${req.units} ব্যাগ", style = MaterialTheme.typography.bodySmall)
                                        Text("যোগাযোগ: ${req.contact}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)

                                        if (req.status == "open" && (req.userId == userProfile.userId || canManageBlood)) {
                                            Spacer(Modifier.height(10.dp))
                                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                EmbossedOutlinedButton(
                                                    text = "সংগ্রহ সম্পন্ন",
                                                    onClick = { onUpdateRequestStatus(req.id, "fulfilled") },
                                                    modifier = Modifier.weight(1f)
                                                )
                                                EmbossedOutlinedButton(
                                                    text = "বাতিল করুন",
                                                    accentColor = MaterialTheme.colorScheme.tertiary,
                                                    onClick = { onUpdateRequestStatus(req.id, "cancelled") },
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
            } else {
                when (donorsState) {
                    is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                    is UiState.Error -> EmptyStateCard(Icons.Outlined.ErrorOutline, "তথ্য লোড হয়নি", donorsState.message)
                    is UiState.Success -> {
                        val filtered = donorsState.data.filter {
                            selectedBloodFilter == "সব" || it.bloodGroup.equals(selectedBloodFilter, ignoreCase = true)
                        }
                        if (filtered.isEmpty()) {
                            EmptyStateCard(
                                icon = Icons.Outlined.FavoriteBorder,
                                title = "কোনো নিবন্ধিত রক্তদাতা নেই",
                                subtitle = "মানবতার সেবায় রক্তদাতা হিসেবে নিবন্ধন করুন।"
                            )
                        } else {
                            LazyColumn(
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                contentPadding = PaddingValues(bottom = 24.dp)
                            ) {
                                items(filtered, key = { it.id }) { donor ->
                                    EmbossedCard(modifier = Modifier.fillMaxWidth()) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            if (donor.photoURL.isNotBlank()) {
                                                AsyncImage(
                                                    model = donor.photoURL,
                                                    contentDescription = donor.donorName,
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier.size(52.dp).clip(CircleShape)
                                                )
                                            } else {
                                                Box(
                                                    contentAlignment = Alignment.Center,
                                                    modifier = Modifier
                                                        .size(52.dp)
                                                        .clip(CircleShape)
                                                        .background(MaterialTheme.colorScheme.tertiaryContainer)
                                                ) {
                                                    Text(
                                                        donor.bloodGroup,
                                                        style = MaterialTheme.typography.titleMedium,
                                                        color = MaterialTheme.colorScheme.tertiary,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                }
                                            }
                                            Spacer(Modifier.width(12.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(donor.donorName, style = MaterialTheme.typography.titleMedium)
                                                Text("রক্তের গ্রুপ: ${donor.bloodGroup} • মোট দান: ${donor.donationCount} বার", style = MaterialTheme.typography.bodySmall)
                                                if (donor.lastDonation.isNotBlank()) {
                                                    Text("সর্বশেষ দান: ${donor.lastDonation}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                }
                                                Text("যোগাযোগ: ${donor.phone}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                                            }
                                            StatusPill(
                                                label = if (donor.available) "উপলব্ধ" else "বিরতিতে",
                                                containerColor = if (donor.available) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                                                contentColor = if (donor.available) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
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

    if (showRequestDialog) {
        CreateBloodRequestDialog(
            defaultContact = userProfile.phone,
            onDismiss = { showRequestDialog = false },
            onSubmit = { p, bg, h, l, d, u, c, urg ->
                onCreateRequest(p, bg, h, l, d, u, c, urg)
                showRequestDialog = false
            }
        )
    }

    if (showDonorDialog) {
        RegisterDonorDialog(
            defaultPhone = userProfile.phone,
            onDismiss = { showDonorDialog = false },
            onSubmit = { bg, ph, cnt, last, avail ->
                onRegisterDonor(bg, ph, cnt, last, avail)
                showDonorDialog = false
            }
        )
    }
}

@Composable
fun CreateBloodRequestDialog(
    defaultContact: String,
    onDismiss: () -> Unit,
    onSubmit: (patient: String, group: String, hospital: String, location: String, date: String, units: Long, contact: String, urgency: String) -> Unit
) {
    var patientName by remember { mutableStateOf("") }
    var bloodGroup by remember { mutableStateOf("O+") }
    var hospital by remember { mutableStateOf("") }
    var location by remember { mutableStateOf("") }
    var requiredDate by remember { mutableStateOf("") }
    var units by remember { mutableStateOf("1") }
    var contact by remember { mutableStateOf(defaultContact) }
    var urgency by remember { mutableStateOf("urgent") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("নতুন রক্তের অনুরোধ") },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                OutlinedTextField(value = patientName, onValueChange = { patientName = it }, label = { Text("রোগীর নাম *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(OrgConstants.BLOOD_GROUPS) { bg ->
                        FilterChip(selected = bloodGroup == bg, onClick = { bloodGroup = bg }, label = { Text(bg) })
                    }
                }
                OutlinedTextField(value = hospital, onValueChange = { hospital = it }, label = { Text("হাসপাতালের নাম *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = location, onValueChange = { location = it }, label = { Text("এলাকা / ঠিকানা *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = requiredDate, onValueChange = { requiredDate = it }, label = { Text("প্রয়োজনের তারিখ *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = units, onValueChange = { units = it }, label = { Text("ব্যাগ সংখ্যা *") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = contact, onValueChange = { contact = it }, label = { Text("যোগাযোগের নম্বর *") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("normal" to "সাধারণ", "urgent" to "জরুরি", "critical" to "অতি জরুরি").forEach { (k, lbl) ->
                        FilterChip(selected = urgency == k, onClick = { urgency = k }, label = { Text(lbl) })
                    }
                }
            }
        },
        confirmButton = {
            EmbossedOutlinedButton(
                text = "প্রকাশ করুন",
                filled = true,
                enabled = patientName.isNotBlank() && hospital.isNotBlank() && location.isNotBlank() && requiredDate.isNotBlank() && contact.length >= 5,
                onClick = {
                    onSubmit(patientName, bloodGroup, hospital, location, requiredDate, units.toLongOrNull() ?: 1L, contact, urgency)
                }
            )
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("বাতিল") } }
    )
}

@Composable
private fun RegisterDonorDialog(
    defaultPhone: String,
    onDismiss: () -> Unit,
    onSubmit: (group: String, phone: String, count: Long, lastDate: String, available: Boolean) -> Unit
) {
    var bloodGroup by remember { mutableStateOf("O+") }
    var phone by remember { mutableStateOf(defaultPhone) }
    var count by remember { mutableStateOf("0") }
    var lastDate by remember { mutableStateOf("") }
    var available by remember { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("রক্তদাতা নিবন্ধন") },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(OrgConstants.BLOOD_GROUPS) { bg ->
                        FilterChip(selected = bloodGroup == bg, onClick = { bloodGroup = bg }, label = { Text(bg) })
                    }
                }
                OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("মোবাইল নম্বর *") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = count, onValueChange = { count = it }, label = { Text("মোট রক্তদানের সংখ্যা") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = lastDate, onValueChange = { lastDate = it }, label = { Text("সর্বশেষ রক্তদানের তারিখ") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = available, onCheckedChange = { available = it })
                    Text("বর্তমানে রক্তদানের জন্য উপলব্ধ")
                }
            }
        },
        confirmButton = {
            EmbossedOutlinedButton(
                text = "সংরক্ষণ করুন",
                filled = true,
                enabled = phone.trim().length >= 5,
                onClick = { onSubmit(bloodGroup, phone, count.toLongOrNull() ?: 0L, lastDate, available) }
            )
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("বাতিল") } }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MedicalCasesScreen(
    userProfile: UserProfile,
    casesState: UiState<List<MedicalCase>>,
    actionLoading: Boolean,
    onBack: () -> Unit,
    onSubmitCase: (patient: String, diagnosis: String, hospital: String, cost: Double, phone: String, docUri: Uri?) -> Unit
) {
    var showForm by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("চিকিৎসা সহায়তা") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "পিছনে")
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { showForm = true }) {
                Icon(Icons.Outlined.Add, contentDescription = "নতুন চিকিৎসা আবেদন")
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp)
        ) {
            when (casesState) {
                is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                is UiState.Error -> EmptyStateCard(Icons.Outlined.ErrorOutline, "তথ্য লোড হয়নি", casesState.message)
                is UiState.Success -> {
                    if (casesState.data.isEmpty()) {
                        EmptyStateCard(
                            icon = Icons.Outlined.MedicalServices,
                            title = "কোনো চিকিৎসা আবেদন নেই",
                            subtitle = "রোগীর চিকিৎসা সহায়তার জন্য + বাটনে ট্যাপ করে আবেদন করুন।"
                        )
                    } else {
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            items(casesState.data, key = { it.id }) { item ->
                                EmbossedCard(modifier = Modifier.fillMaxWidth()) {
                                    Row(
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(item.patientName, style = MaterialTheme.typography.titleMedium)
                                        StatusPill(
                                            label = item.status,
                                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                                            contentColor = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    Text("রোগ: ${item.diagnosis}", style = MaterialTheme.typography.bodyMedium)
                                    Text("হাসপাতাল: ${item.hospital} • আনুমানিক খরচ: ৳${item.estimatedCost.toInt()}", style = MaterialTheme.typography.bodySmall)
                                    if (item.documentUrl.isNotBlank()) {
                                        Spacer(Modifier.height(8.dp))
                                        AsyncImage(
                                            model = item.documentUrl,
                                            contentDescription = "মেডিকেল ডকুমেন্ট",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(140.dp)
                                                .clip(RoundedCornerShape(12.dp))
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

    if (showForm) {
        var patient by remember { mutableStateOf("") }
        var diagnosis by remember { mutableStateOf("") }
        var hospital by remember { mutableStateOf("") }
        var cost by remember { mutableStateOf("") }
        var phone by remember { mutableStateOf(userProfile.phone) }
        var docUri by remember { mutableStateOf<Uri?>(null) }
        val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            if (uri != null) docUri = uri
        }

        AlertDialog(
            onDismissRequest = { showForm = false },
            title = { Text("চিকিৎসা সহায়তার আবেদন") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
                    OutlinedTextField(value = patient, onValueChange = { patient = it }, label = { Text("রোগীর নাম *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = diagnosis, onValueChange = { diagnosis = it }, label = { Text("রোগের বিবরণ *") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = hospital, onValueChange = { hospital = it }, label = { Text("হাসপাতাল *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = cost, onValueChange = { cost = it }, label = { Text("আনুমানিক খরচ (৳)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("যোগাযোগের নম্বর *") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), singleLine = true, modifier = Modifier.fillMaxWidth())
                    EmbossedOutlinedButton(
                        text = if (docUri != null) "ডকুমেন্ট নির্বাচিত হয়েছে" else "প্রেসক্রিপশন / ডকুমেন্ট যুক্ত করুন",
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
                    enabled = patient.isNotBlank() && diagnosis.length >= 2 && hospital.isNotBlank() && phone.length >= 5,
                    onClick = {
                        onSubmitCase(patient, diagnosis, hospital, cost.toDoubleOrNull() ?: 0.0, phone, docUri)
                        showForm = false
                    }
                )
            },
            dismissButton = { TextButton(onClick = { showForm = false }) { Text("বাতিল") } }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GalleryScreen(
    activitiesState: UiState<List<ActivityRecord>>,
    onBack: () -> Unit
) {
    val images = (activitiesState as? UiState.Success)?.data.orEmpty().filter { it.imageUrl.isNotBlank() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("সংগঠন গ্যালারি") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "পিছনে")
                    }
                }
            )
        }
    ) { padding ->
        if (images.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(padding).padding(16.dp), contentAlignment = Alignment.Center) {
                EmptyStateCard(
                    icon = Icons.Outlined.PhotoLibrary,
                    title = "গ্যালারিতে এখনও কোনো ছবি নেই",
                    subtitle = "মানবিক কার্যক্রমের সাথে ছবি যুক্ত করা হলে এখানে প্রদর্শিত হবে।"
                )
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.fillMaxSize().padding(padding)
            ) {
                items(images, key = { it.id }) { act ->
                    EmbossedCard(modifier = Modifier.fillMaxWidth()) {
                        AsyncImage(
                            model = act.imageUrl,
                            contentDescription = act.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(200.dp)
                                .clip(RoundedCornerShape(14.dp))
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(act.title, style = MaterialTheme.typography.titleMedium)
                        Text("${act.date} • ${act.location}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IslamicTopicsScreen(
    onBack: () -> Unit,
    onOpenAi: () -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("ইসলামিক বিষয় ও সঠিক মারেফত") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "পিছনে")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
        ) {
            EmbossedCard(modifier = Modifier.fillMaxWidth()) {
                Text("কুরআন ও সুন্নাহর আলোকে মারেফত", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.height(8.dp))
                Text(
                    text = OrgConstants.ORG_TAGLINE,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "সঠিক মারেফত মানে শরিয়তের বিধান পরিত্যাগ করা নয়; বরং ইবাদত, তাকওয়া, আত্মশুদ্ধি এবং সৃষ্টির প্রতি নিঃস্বার্থ মানবিক সেবার মাধ্যমে আল্লাহর নৈকট্য অর্জন করা।",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(14.dp))
                EmbossedOutlinedButton(
                    text = "মারফতি এআই-কে প্রশ্ন করুন",
                    icon = Icons.Outlined.AutoAwesome,
                    filled = true,
                    onClick = onOpenAi,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            EmbossedCard(modifier = Modifier.fillMaxWidth()) {
                Text("মানবসেবার গুরুত্ব", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "রক্তদান, অসহায় পরিবারের পাশে দাঁড়ানো, অসুস্থের চিকিৎসা সহায়তা, শিক্ষা বিস্তার ও দুর্যোগে ত্রাণ বিতরণ — এসবই প্রকৃত আধ্যাত্মিকতা ও খিদমতে খালকের মূল স্তম্ভ।",
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
    }
}
