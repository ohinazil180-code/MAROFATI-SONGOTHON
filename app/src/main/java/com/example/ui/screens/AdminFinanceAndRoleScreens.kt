package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.*
import com.example.data.remote.UiState
import com.example.ui.theme.EmbossedCard
import com.example.ui.theme.EmbossedOutlinedButton
import com.example.ui.theme.EmptyStateCard
import com.example.ui.theme.StatusPill

@Composable
fun AdminFinanceSection(
    contributionsState: UiState<List<ContributionRecord>>,
    donationsState: UiState<List<DonationRecord>>,
    expensesState: UiState<List<ExpenseRecord>>,
    members: List<MemberRecord>,
    summary: FinancialSummary,
    onAddContribution: (targetUid: String, memberName: String, expected: Double, paid: Double, month: String, date: String, method: String) -> Unit,
    onAddDonation: (targetUid: String, donorName: String, amount: Double, purpose: String, method: String, date: String) -> Unit,
    onAddExpense: (title: String, category: String, amount: Double, date: String, approvedBy: String, notes: String) -> Unit
) {
    var showContribDialog by remember { mutableStateOf(false) }
    var showDonationDialog by remember { mutableStateOf(false) }
    var showExpenseDialog by remember { mutableStateOf(false) }

    val contributions = (contributionsState as? UiState.Success)?.data.orEmpty()
    val donations = (donationsState as? UiState.Success)?.data.orEmpty()
    val expenses = (expensesState as? UiState.Success)?.data.orEmpty()

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            EmbossedCard(modifier = Modifier.fillMaxWidth()) {
                Text("সংগঠনের তহবিল সারসংক্ষেপ", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.height(6.dp))
                Text("বর্তমান ব্যালেন্স: ৳${summary.currentBalance.toInt()}", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text("মোট চাঁদা: ৳${summary.totalContributions.toInt()} • মোট অনুদান: ৳${summary.totalDonations.toInt()} • মোট ব্যয়: ৳${summary.totalExpenses.toInt()}", style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    EmbossedOutlinedButton(text = "+ চাঁদা", filled = true, onClick = { showContribDialog = true }, modifier = Modifier.weight(1f))
                    EmbossedOutlinedButton(text = "+ অনুদান", onClick = { showDonationDialog = true }, modifier = Modifier.weight(1f))
                    EmbossedOutlinedButton(text = "+ ব্যয়", accentColor = MaterialTheme.colorScheme.tertiary, onClick = { showExpenseDialog = true }, modifier = Modifier.weight(1f))
                }
            }
        }

        item { Text("সদস্যদের চাঁদা (${contributions.size})", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary) }
        if (contributions.isEmpty()) {
            item { EmptyStateCard(Icons.Outlined.Savings, "কোনো চাঁদার হিসাব নেই", "উপরে '+ চাঁদা' বাটনে ট্যাপ করে সদস্যের চাঁদা যোগ করুন।") }
        } else {
            items(contributions, key = { it.id }) { c ->
                EmbossedCard(modifier = Modifier.fillMaxWidth()) {
                    Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("${c.memberName} (${c.month})", style = MaterialTheme.typography.titleMedium)
                        Text("৳${c.paidAmount.toInt()}", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                    }
                    Text("নির্ধারিত: ৳${c.expectedAmount.toInt()} • বকেয়া: ৳${c.dueAmount.toInt()} • ${c.paymentMethod}", style = MaterialTheme.typography.bodySmall)
                }
            }
        }

        item { Text("অনুদান (${donations.size})", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary) }
        items(donations, key = { it.id }) { d ->
            EmbossedCard(modifier = Modifier.fillMaxWidth()) {
                Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Text(d.donorName, style = MaterialTheme.typography.titleMedium)
                    Text("৳${d.amount.toInt()}", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                }
                Text("${d.purpose} • ${d.paymentMethod} • ${d.donationDate}", style = MaterialTheme.typography.bodySmall)
            }
        }

        item { Text("সংগঠনের ব্যয় (${expenses.size})", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.tertiary) }
        items(expenses, key = { it.id }) { e ->
            EmbossedCard(modifier = Modifier.fillMaxWidth()) {
                Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Text(e.title, style = MaterialTheme.typography.titleMedium)
                    Text("৳${e.amount.toInt()}", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.tertiary, fontWeight = FontWeight.Bold)
                }
                Text("${e.category} • অনুমোদন: ${e.approvedBy} • ${e.expenseDate}", style = MaterialTheme.typography.bodySmall)
            }
        }
    }

    if (showContribDialog) {
        var memberName by remember { mutableStateOf(members.firstOrNull()?.name.orEmpty()) }
        var targetUid by remember { mutableStateOf(members.firstOrNull()?.userId.orEmpty()) }
        var expected by remember { mutableStateOf("500") }
        var paid by remember { mutableStateOf("500") }
        var month by remember { mutableStateOf("") }
        var date by remember { mutableStateOf("") }
        var method by remember { mutableStateOf("বিকাশ / নগদ") }

        AlertDialog(
            onDismissRequest = { showContribDialog = false },
            title = { Text("চাঁদা সংরক্ষণ করুন") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
                    OutlinedTextField(value = memberName, onValueChange = { memberName = it }, label = { Text("সদস্যের নাম *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = expected, onValueChange = { expected = it }, label = { Text("নির্ধারিত চাঁদা (৳)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = paid, onValueChange = { paid = it }, label = { Text("প্রদত্ত পরিমাণ (৳) *") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = month, onValueChange = { month = it }, label = { Text("মাস / বছর *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = date, onValueChange = { date = it }, label = { Text("তারিখ") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = method, onValueChange = { method = it }, label = { Text("মাধ্যম") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                EmbossedOutlinedButton(
                    text = "যোগ করুন",
                    filled = true,
                    enabled = memberName.isNotBlank() && (paid.toDoubleOrNull() ?: 0.0) > 0 && month.isNotBlank(),
                    onClick = {
                        onAddContribution(targetUid, memberName, expected.toDoubleOrNull() ?: 0.0, paid.toDoubleOrNull() ?: 0.0, month, date, method)
                        showContribDialog = false
                    }
                )
            },
            dismissButton = { TextButton(onClick = { showContribDialog = false }) { Text("বাতিল") } }
        )
    }

    if (showDonationDialog) {
        var donorName by remember { mutableStateOf("") }
        var amount by remember { mutableStateOf("") }
        var purpose by remember { mutableStateOf("সাধারণ মানবিক তহবিল") }
        var method by remember { mutableStateOf("নগদ / মোবাইল ব্যাংকিং") }
        var date by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showDonationDialog = false },
            title = { Text("অনুদান সংরক্ষণ করুন") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
                    OutlinedTextField(value = donorName, onValueChange = { donorName = it }, label = { Text("দাতার নাম *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = amount, onValueChange = { amount = it }, label = { Text("পরিমাণ (৳) *") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = purpose, onValueChange = { purpose = it }, label = { Text("উদ্দেশ্য") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = method, onValueChange = { method = it }, label = { Text("মাধ্যম") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = date, onValueChange = { date = it }, label = { Text("তারিখ") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                EmbossedOutlinedButton(
                    text = "যোগ করুন",
                    filled = true,
                    enabled = donorName.isNotBlank() && (amount.toDoubleOrNull() ?: 0.0) > 0,
                    onClick = {
                        onAddDonation("", donorName, amount.toDoubleOrNull() ?: 0.0, purpose, method, date)
                        showDonationDialog = false
                    }
                )
            },
            dismissButton = { TextButton(onClick = { showDonationDialog = false }) { Text("বাতিল") } }
        )
    }

    if (showExpenseDialog) {
        var title by remember { mutableStateOf("") }
        var category by remember { mutableStateOf("ত্রাণ ও মানবিক সহায়তা") }
        var amount by remember { mutableStateOf("") }
        var date by remember { mutableStateOf("") }
        var approvedBy by remember { mutableStateOf("") }
        var notes by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showExpenseDialog = false },
            title = { Text("ব্যয় সংরক্ষণ করুন") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("ব্যয়ের বিবরণ *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = category, onValueChange = { category = it }, label = { Text("খাত") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = amount, onValueChange = { amount = it }, label = { Text("পরিমাণ (৳) *") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = date, onValueChange = { date = it }, label = { Text("তারিখ") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = approvedBy, onValueChange = { approvedBy = it }, label = { Text("অনুমোদনকারী") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("মন্তব্য") }, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                EmbossedOutlinedButton(
                    text = "সংরক্ষণ",
                    filled = true,
                    enabled = title.isNotBlank() && (amount.toDoubleOrNull() ?: 0.0) > 0,
                    onClick = {
                        onAddExpense(title, category, amount.toDoubleOrNull() ?: 0.0, date, approvedBy, notes)
                        showExpenseDialog = false
                    }
                )
            },
            dismissButton = { TextButton(onClick = { showExpenseDialog = false }) { Text("বাতিল") } }
        )
    }
}

@Composable
fun AdminNoticesSection(
    noticesState: UiState<List<NoticeRecord>>,
    eventsState: UiState<List<EventRecord>>,
    onCreateNotice: (title: String, body: String, type: String, pinned: Boolean) -> Unit,
    onCreateEvent: (title: String, desc: String, type: String, date: String, time: String, location: String) -> Unit
) {
    var showNoticeDialog by remember { mutableStateOf(false) }
    var showEventDialog by remember { mutableStateOf(false) }

    val notices = (noticesState as? UiState.Success)?.data.orEmpty()
    val events = (eventsState as? UiState.Success)?.data.orEmpty()

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                EmbossedOutlinedButton(text = "+ নোটিশ প্রকাশ", filled = true, onClick = { showNoticeDialog = true }, modifier = Modifier.weight(1f))
                EmbossedOutlinedButton(text = "+ ইভেন্ট / সভা", onClick = { showEventDialog = true }, modifier = Modifier.weight(1f))
            }
        }
        item { Text("প্রকাশিত নোটিশ (${notices.size})", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary) }
        items(notices, key = { it.id }) { n ->
            EmbossedCard(modifier = Modifier.fillMaxWidth()) {
                Text(n.title, style = MaterialTheme.typography.titleMedium)
                Text(n.body, style = MaterialTheme.typography.bodySmall)
            }
        }
        item { Text("ইভেন্ট ও সভা (${events.size})", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary) }
        items(events, key = { it.id }) { ev ->
            EmbossedCard(modifier = Modifier.fillMaxWidth()) {
                Text(ev.title, style = MaterialTheme.typography.titleMedium)
                Text("${ev.date} ${ev.time} • ${ev.location}", style = MaterialTheme.typography.bodySmall)
            }
        }
    }

    if (showNoticeDialog) {
        var title by remember { mutableStateOf("") }
        var body by remember { mutableStateOf("") }
        var type by remember { mutableStateOf("notice") }
        var pinned by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { showNoticeDialog = false },
            title = { Text("নতুন নোটিশ প্রকাশ") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("শিরোনাম *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = body, onValueChange = { body = it }, label = { Text("বিস্তারিত *") }, minLines = 3, modifier = Modifier.fillMaxWidth())
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = pinned, onCheckedChange = { pinned = it })
                        Text("উপরে পিন করে রাখুন")
                    }
                }
            },
            confirmButton = {
                EmbossedOutlinedButton(
                    text = "প্রকাশ করুন",
                    filled = true,
                    enabled = title.isNotBlank() && body.isNotBlank(),
                    onClick = { onCreateNotice(title, body, type, pinned); showNoticeDialog = false }
                )
            },
            dismissButton = { TextButton(onClick = { showNoticeDialog = false }) { Text("বাতিল") } }
        )
    }

    if (showEventDialog) {
        var title by remember { mutableStateOf("") }
        var desc by remember { mutableStateOf("") }
        var date by remember { mutableStateOf("") }
        var time by remember { mutableStateOf("") }
        var location by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showEventDialog = false },
            title = { Text("নতুন সভা / ইভেন্ট") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("শিরোনাম *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("বিবরণ") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = date, onValueChange = { date = it }, label = { Text("তারিখ *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = time, onValueChange = { time = it }, label = { Text("সময়") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = location, onValueChange = { location = it }, label = { Text("স্থান *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                EmbossedOutlinedButton(
                    text = "প্রকাশ করুন",
                    filled = true,
                    enabled = title.isNotBlank() && date.isNotBlank() && location.isNotBlank(),
                    onClick = { onCreateEvent(title, desc, "event", date, time, location); showEventDialog = false }
                )
            },
            dismissButton = { TextButton(onClick = { showEventDialog = false }) { Text("বাতিল") } }
        )
    }
}

@Composable
fun SuperAdminRolesSection(
    currentAdminUid: String,
    usersState: UiState<List<UserProfile>>,
    onUpdateRole: (targetUid: String, role: String, permissions: List<String>, status: String) -> Unit
) {
    var editingUser by remember { mutableStateOf<UserProfile?>(null) }

    when (usersState) {
        is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        is UiState.Error -> Box(Modifier.fillMaxSize().padding(16.dp)) {
            EmptyStateCard(Icons.Outlined.ErrorOutline, "ব্যবহারকারী লোড হয়নি", usersState.message)
        }
        is UiState.Success -> {
            val users = usersState.data
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                item {
                    Text(
                        "নিবন্ধিত ব্যবহারকারী ও অ্যাডমিন অনুমতি (${users.size})",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                items(users, key = { it.userId }) { u ->
                    EmbossedCard(modifier = Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(u.name, style = MaterialTheme.typography.titleMedium)
                                Text("${u.email} • ${u.phone}", style = MaterialTheme.typography.bodySmall)
                            }
                            StatusPill(
                                label = when (u.role) {
                                    "super_admin" -> "সুপার অ্যাডমিন"
                                    "admin" -> "অ্যাডমিন"
                                    else -> "সদস্য"
                                },
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.primary
                            )
                        }
                        if (u.permissions.isNotEmpty()) {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "অনুমতি: ${u.permissions.size}টি",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (u.userId != currentAdminUid) {
                            Spacer(Modifier.height(8.dp))
                            EmbossedOutlinedButton(
                                text = "ভূমিকা ও অনুমতি পরিবর্তন",
                                icon = Icons.Outlined.ManageAccounts,
                                onClick = { editingUser = u }
                            )
                        }
                    }
                }
            }
        }
    }

    editingUser?.let { target ->
        var role by remember { mutableStateOf(target.role) }
        var status by remember { mutableStateOf(target.status) }
        val perms = remember { mutableStateListOf<String>().apply { addAll(target.permissions) } }

        AlertDialog(
            onDismissRequest = { editingUser = null },
            title = { Text("${target.name} — ভূমিকা ও অনুমতি") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
                    Text("ভূমিকা নির্বাচন করুন:", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(selected = role == "member", onClick = { role = "member" }, label = { Text("সদস্য") })
                        FilterChip(selected = role == "admin", onClick = { role = "admin" }, label = { Text("অ্যাডমিন") })
                        FilterChip(selected = role == "super_admin", onClick = { role = "super_admin" }, label = { Text("সুপার") })
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(selected = status == "active", onClick = { status = "active" }, label = { Text("সক্রিয়") })
                        FilterChip(selected = status == "inactive", onClick = { status = "inactive" }, label = { Text("স্থগিত") })
                    }
                    if (role == "admin") {
                        Text("অনুমতিসমূহ:", style = MaterialTheme.typography.labelLarge)
                        OrgConstants.ALL_PERMISSIONS.forEach { (key, label) ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(
                                    checked = key in perms,
                                    onCheckedChange = { checked ->
                                        if (checked && key !in perms) perms.add(key) else perms.remove(key)
                                    }
                                )
                                Text(label, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                EmbossedOutlinedButton(
                    text = "সংরক্ষণ",
                    filled = true,
                    onClick = {
                        val finalPerms = when (role) {
                            "super_admin" -> OrgConstants.ALL_PERMISSIONS.map { it.first }
                            "admin" -> perms.toList()
                            else -> emptyList()
                        }
                        onUpdateRole(target.userId, role, finalPerms, status)
                        editingUser = null
                    }
                )
            },
            dismissButton = { TextButton(onClick = { editingUser = null }) { Text("বাতিল") } }
        )
    }
}
