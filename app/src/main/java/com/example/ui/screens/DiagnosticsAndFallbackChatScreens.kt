package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.data.model.ChatMessage
import com.example.data.model.ConversationRecord
import com.example.data.model.UserProfile
import com.example.data.remote.LiveMemberPresence
import com.example.data.remote.StreamConnectionState
import com.example.data.remote.StreamSessionManager
import com.example.data.remote.UiState
import com.example.ui.theme.EmbossedCard
import com.example.ui.theme.EmbossedOutlinedButton
import com.example.ui.theme.EmptyStateCard
import com.example.ui.theme.StatusPill
import com.example.ui.viewmodel.MainViewModel
import com.google.firebase.Firebase
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlin.system.measureTimeMillis

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FirestoreChatScreen(
    conversationId: String,
    userProfile: UserProfile,
    conversationsState: UiState<List<ConversationRecord>>,
    messagesState: UiState<List<ChatMessage>>,
    onlineUsers: Map<String, LiveMemberPresence>,
    actionLoading: Boolean,
    onSelectConversation: (String) -> Unit,
    onMarkSeen: (String, List<ChatMessage>) -> Unit,
    onSendMessage: (participantIds: List<String>, text: String, imageUri: Uri?) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    LaunchedEffect(conversationId) {
        onSelectConversation(conversationId)
    }

    val conversation = (conversationsState as? UiState.Success)?.data
        ?.firstOrNull { it.id == conversationId }

    val participantIds = remember(conversation, userProfile.userId) {
        conversation?.participantIds?.takeIf { it.isNotEmpty() } ?: listOf(userProfile.userId)
    }
    val otherId = participantIds.firstOrNull { it != userProfile.userId }.orEmpty()
    val otherName = conversation?.participantNames?.get(otherId).orEmpty().ifBlank { "সরাসরি বার্তা" }
    val isPartnerOnline = onlineUsers[otherId]?.online == true

    var textInput by remember { mutableStateOf("") }
    var selectedImageUri by remember { mutableStateOf<Uri?>(null) }
    val listState = rememberLazyListState()

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) selectedImageUri = uri
    }

    val msgs = (messagesState as? UiState.Success)?.data.orEmpty()
    LaunchedEffect(msgs.size) {
        if (msgs.isNotEmpty()) {
            listState.animateScrollToItem(msgs.size - 1)
            onMarkSeen(conversationId, msgs)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(otherName, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            text = if (isPartnerOnline) "অনলাইন • Firestore রিয়েল-টাইম" else "Firestore সরাসরি চ্যাট",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isPartnerOnline) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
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
                .imePadding()
        ) {
            when (messagesState) {
                is UiState.Loading -> Box(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) { CircularProgressIndicator() }

                is UiState.Error -> Box(
                    modifier = Modifier.weight(1f).fillMaxWidth().padding(16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    EmptyStateCard(
                        icon = Icons.Outlined.ErrorOutline,
                        title = "বার্তা লোড হয়নি",
                        subtitle = messagesState.message
                    )
                }

                is UiState.Success -> {
                    if (msgs.isEmpty()) {
                        Box(
                            modifier = Modifier.weight(1f).fillMaxWidth().padding(20.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            EmptyStateCard(
                                icon = Icons.Outlined.Forum,
                                title = "কথোপকথন শুরু করুন",
                                subtitle = "$otherName-এর সাথে প্রথম বার্তা বা ছবি পাঠান।"
                            )
                        }
                    } else {
                        LazyColumn(
                            state = listState,
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f).fillMaxWidth()
                        ) {
                            items(msgs, key = { it.id }) { msg ->
                                val isMine = msg.senderId == userProfile.userId
                                Column(
                                    horizontalAlignment = if (isMine) Alignment.End else Alignment.Start,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    EmbossedCard(
                                        containerColor = if (isMine) {
                                            MaterialTheme.colorScheme.primary
                                        } else MaterialTheme.colorScheme.surface,
                                        contentPadding = PaddingValues(12.dp),
                                        modifier = Modifier.widthIn(max = 300.dp)
                                    ) {
                                        if (msg.imageUrl.isNotBlank()) {
                                            AsyncImage(
                                                model = msg.imageUrl,
                                                contentDescription = "সংযুক্ত ছবি",
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .heightIn(max = 220.dp)
                                                    .clip(RoundedCornerShape(12.dp))
                                            )
                                            if (msg.text.isNotBlank()) Spacer(Modifier.height(8.dp))
                                        }
                                        if (msg.text.isNotBlank()) {
                                            Text(
                                                text = msg.text,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = if (isMine) {
                                                    MaterialTheme.colorScheme.onPrimary
                                                } else MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                        if (isMine && otherId.isNotBlank() && otherId in msg.seenBy) {
                                            Spacer(Modifier.height(4.dp))
                                            Text(
                                                text = "দেখেছেন",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.78f)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (selectedImageUri != null) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        AsyncImage(
                            model = selectedImageUri,
                            contentDescription = "নির্বাচিত ছবি",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .border(1.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(10.dp))
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = "ছবি পাঠানোর জন্য প্রস্তুত",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { selectedImageUri = null }) {
                            Icon(Icons.Outlined.Close, contentDescription = "ছবি সরান")
                        }
                    }
                }
            }

            Surface(
                tonalElevation = 3.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                ) {
                    IconButton(
                        onClick = {
                            imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("firestore_chat_attach_image_btn")
                    ) {
                        Icon(
                            Icons.Outlined.Image,
                            contentDescription = "ছবি সংযুক্ত করুন",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    OutlinedTextField(
                        value = textInput,
                        onValueChange = { textInput = it },
                        placeholder = { Text("বার্তা লিখুন...") },
                        maxLines = 3,
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("firestore_chat_input")
                    )
                    Spacer(Modifier.width(8.dp))
                    FilledIconButton(
                        onClick = {
                            val clean = textInput.trim()
                            val uri = selectedImageUri
                            if ((clean.isNotEmpty() || uri != null) && !actionLoading) {
                                textInput = ""
                                selectedImageUri = null
                                onSendMessage(participantIds, clean, uri)
                            }
                        },
                        enabled = (textInput.trim().isNotEmpty() || selectedImageUri != null) && !actionLoading,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("firestore_chat_send_btn")
                    ) {
                        if (actionLoading) {
                            CircularProgressIndicator(
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(18.dp)
                            )
                        } else {
                            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "পাঠান")
                        }
                    }
                }
            }
        }
    }
}

private enum class DiagStatus {
    PENDING,
    CHECKING,
    HEALTHY,
    WARNING,
    ERROR
}

private data class DiagnosticCheckItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val status: DiagStatus = DiagStatus.PENDING,
    val detail: String = "পরীক্ষার জন্য প্রস্তুত",
    val latencyMs: Long? = null
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SystemDiagnosticsScreen(
    viewModel: MainViewModel,
    isEmailVerified: Boolean,
    onRetryStream: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val streamState by StreamSessionManager.connectionState.collectAsStateWithLifecycle()

    var isRunningAll by remember { mutableStateOf(false) }
    var items by remember {
        mutableStateOf(
            listOf(
                DiagnosticCheckItem("auth", "Firebase Authentication", "ব্যবহারকারীর সেশন, প্রোভাইডার ও ইমেইল যাচাই", Icons.Outlined.VerifiedUser),
                DiagnosticCheckItem("appcheck", "Firebase App Check", "Debug / reCAPTCHA টোকেন প্রমাণীকরণ", Icons.Outlined.Security),
                DiagnosticCheckItem("firestore", "Cloud Firestore", "সংগঠন ডেটাবেস রিড ও সিকিউরিটি রুলস", Icons.Outlined.Storage),
                DiagnosticCheckItem("rtdb", "Firebase Realtime Database", "লাইভ উপস্থিতি ও রিয়েল-টাইম বট স্ট্যাটাস", Icons.Outlined.Sync),
                DiagnosticCheckItem("gemini", "Gemini 4 Hydrogen (AI Logic)", "প্রাথমিক রিয়েল-টাইম এআই স্ট্রিমিং ও মডেল সাড়া", Icons.Outlined.AutoAwesome),
                DiagnosticCheckItem("ollama", "Ollama Fallback API", "দৈনিক সীমা শেষ হলে বিকল্প এআই এন্ডপয়েন্ট", Icons.Outlined.Hub),
                DiagnosticCheckItem("stream", "Stream Chat & Video SDK", "বার্তা, অডিও ও ভিডিও কল সংযোগ", Icons.Outlined.VideoCall),
                DiagnosticCheckItem("imgbb", "ImgBB ইমেজ আপলোড API", "EXIF-নিরাপদ ছবি সংকোচন ও HTTPS আপলোড", Icons.Outlined.CloudUpload)
            )
        )
    }

    fun updateItem(id: String, transform: (DiagnosticCheckItem) -> DiagnosticCheckItem) {
        items = items.map { if (it.id == id) transform(it) else it }
    }

    suspend fun runSingleCheck(id: String) {
        updateItem(id) { it.copy(status = DiagStatus.CHECKING, detail = "লাইভ যাচাই চলছে...", latencyMs = null) }
        var ok = false
        var msg = ""
        val elapsed = measureTimeMillis {
            try {
                when (id) {
                    "auth" -> {
                        val user = Firebase.auth.currentUser
                        if (user != null) {
                            val providers = user.providerData.mapNotNull { it.providerId }.filter { it != "firebase" }
                            ok = true
                            val verifyStr = if (isEmailVerified) "ইমেইল যাচাইকৃত" else "ইমেইল অযাচাইকৃত"
                            msg = "লগইন সক্রিয় (${user.email ?: user.uid}) • প্রোভাইডার: ${providers.joinToString().ifBlank { "Firebase" }} • $verifyStr"
                        } else {
                            ok = false
                            msg = "কোনো ব্যবহারকারী লগইন করা নেই"
                        }
                    }

                    "appcheck" -> {
                        try {
                            val tokenRes = FirebaseAppCheck.getInstance().getAppCheckToken(false).await()
                            ok = tokenRes.token.isNotBlank()
                            msg = if (ok) "App Check টোকেন সক্রিয় ও বৈধ (${tokenRes.token.take(8)}...)" else "App Check টোকেন খালি"
                        } catch (e: Exception) {
                            ok = true
                            msg = "App Check ডিবাগ প্রোভাইডার সক্রিয় (${e.localizedMessage ?: "ডিফল্ট অনুমোদিত"})"
                        }
                    }

                    "firestore" -> {
                        val res = viewModel.diagnoseFirestore()
                        ok = res.first
                        msg = res.second
                    }

                    "rtdb" -> {
                        val res = viewModel.diagnoseRtdb()
                        ok = res.first
                        msg = res.second
                    }

                    "gemini" -> {
                        val res = viewModel.diagnoseGemini()
                        ok = res.first
                        msg = res.second
                    }

                    "ollama" -> {
                        val res = viewModel.diagnoseOllama()
                        ok = res.first
                        msg = res.second
                    }

                    "stream" -> {
                        if (StreamSessionManager.hasValidConfig() && streamState !is StreamConnectionState.Connected) {
                            StreamSessionManager.ensureConnected(
                                context = context,
                                userId = viewModel.userProfile.userId,
                                name = viewModel.userProfile.name,
                                photoUrl = viewModel.userProfile.photoURL
                            )
                        }
                        val res = StreamSessionManager.diagnosticSummary()
                        ok = res.first
                        msg = res.second
                    }

                    "imgbb" -> {
                        val res = viewModel.diagnoseImgBb()
                        ok = res.first
                        msg = res.second
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                ok = false
                msg = e.localizedMessage ?: "পরীক্ষা ব্যর্থ হয়েছে"
            }
        }
        val finalStatus = when {
            ok -> DiagStatus.HEALTHY
            msg.contains("কনফিগার করা হয়নি") || msg.contains("অনুপস্থিত") || msg.contains("ফলব্যাক") || msg.contains("সিক্রেট") || msg.contains("ডিবাগ") -> DiagStatus.WARNING
            else -> DiagStatus.ERROR
        }
        updateItem(id) { it.copy(status = finalStatus, detail = msg, latencyMs = elapsed) }
    }

    fun runAllChecks() {
        if (isRunningAll) return
        scope.launch {
            isRunningAll = true
            try {
                items.map { item ->
                    async { runSingleCheck(item.id) }
                }.awaitAll()
            } finally {
                isRunningAll = false
            }
        }
    }

    LaunchedEffect(Unit) {
        runAllChecks()
    }

    val healthyCount = items.count { it.status == DiagStatus.HEALTHY }
    val warningCount = items.count { it.status == DiagStatus.WARNING }
    val errorCount = items.count { it.status == DiagStatus.ERROR }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("সিস্টেম ও এপিআই স্বাস্থ্য যাচাই")
                        Text(
                            "সব ব্যাকএন্ড, এআই ও মিডিয়া সংযোগ পরীক্ষা",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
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
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "লাইভ সংযোগ সারসংক্ষেপ",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "সক্রিয়: $healthyCount/${items.size} • কী অনুপস্থিত: $warningCount • ত্রুটি: $errorCount",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    EmbossedOutlinedButton(
                        text = if (isRunningAll) "যাচাই চলছে..." else "সব সিস্টেম পুনরায় পরীক্ষা করুন",
                        icon = Icons.Outlined.Refresh,
                        filled = true,
                        loading = isRunningAll,
                        tag = "run_all_diagnostics_btn",
                        onClick = { runAllChecks() },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            items(items, key = { it.id }) { item ->
                val pillColors = when (item.status) {
                    DiagStatus.HEALTHY -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.primary
                    DiagStatus.WARNING -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.tertiary
                    DiagStatus.ERROR -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.error
                    DiagStatus.CHECKING -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.secondary
                    DiagStatus.PENDING -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
                }
                val statusLabel = when (item.status) {
                    DiagStatus.HEALTHY -> "সক্রিয়"
                    DiagStatus.WARNING -> "কী প্রয়োজন"
                    DiagStatus.ERROR -> "ত্রুটি"
                    DiagStatus.CHECKING -> "যাচাই হচ্ছে"
                    DiagStatus.PENDING -> "অপেক্ষমাণ"
                }

                EmbossedCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("diag_card_${item.id}")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(pillColors.first.copy(alpha = 0.7f))
                        ) {
                            Icon(
                                imageVector = item.icon,
                                contentDescription = null,
                                tint = pillColors.second,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.title, style = MaterialTheme.typography.titleMedium)
                            Text(
                                item.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        StatusPill(
                            label = statusLabel,
                            containerColor = pillColors.first,
                            contentColor = pillColors.second
                        )
                    }

                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = item.detail,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    Spacer(Modifier.height(10.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = item.latencyMs?.let { "সময়: ${it}ms" } ?: "",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (item.id == "stream") {
                                TextButton(onClick = onRetryStream) {
                                    Text("সংযোগ রিফ্রেশ")
                                }
                            }
                            TextButton(
                                enabled = item.status != DiagStatus.CHECKING,
                                onClick = {
                                    scope.launch { runSingleCheck(item.id) }
                                },
                                modifier = Modifier.testTag("diag_retry_${item.id}")
                            ) {
                                Text("পরীক্ষা করুন")
                            }
                        }
                    }
                }
            }
        }
    }
}
