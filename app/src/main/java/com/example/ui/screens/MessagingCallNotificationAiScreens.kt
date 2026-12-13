package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.data.model.*
import com.example.data.remote.AiChatMessage
import com.example.data.remote.AiSystemAction
import com.example.data.remote.LiveBotStatus
import com.example.data.remote.LiveMemberPresence
import com.example.data.remote.StreamConnectionState
import com.example.data.remote.StreamSessionManager
import com.example.data.remote.UiState
import com.example.ui.theme.EmbossedCard
import com.example.ui.theme.EmbossedOutlinedButton
import com.example.ui.theme.EmptyStateCard
import com.example.ui.theme.StatusPill
import io.getstream.chat.android.compose.ui.channels.ChannelsScreen
import io.getstream.chat.android.compose.ui.messages.ChannelScreen
import io.getstream.chat.android.compose.ui.theme.ChatTheme
import io.getstream.chat.android.compose.viewmodel.messages.ChannelViewModelFactory
import io.getstream.video.android.compose.theme.VideoTheme
import io.getstream.video.android.compose.ui.components.call.activecall.CallContent
import io.getstream.video.android.core.StreamVideo
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MessagesAndCallsHubScreen(
    userProfile: UserProfile,
    directoryState: UiState<List<ChatDirectoryEntry>>,
    conversationsState: UiState<List<ConversationRecord>>,
    activeCallsState: UiState<List<GroupCallRoom>>,
    onlineUsers: Map<String, LiveMemberPresence> = emptyMap(),
    onBack: () -> Unit,
    onRetryStream: () -> Unit,
    onOpenStreamChannel: (String) -> Unit,
    onOpenFirestoreChat: (ConversationRecord) -> Unit,
    onStartFirestoreChat: (ChatDirectoryEntry) -> Unit,
    onStartGroupCall: (title: String, callType: String) -> Unit,
    onJoinGroupCall: (callId: String, isVideo: Boolean) -> Unit,
    onEndGroupCall: (callId: String) -> Unit,
    onShowError: (String) -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var searchQuery by remember { mutableStateOf("") }
    var openingChannelForUid by remember { mutableStateOf<String?>(null) }
    var showNewCallDialog by remember { mutableStateOf(false) }

    val streamState by StreamSessionManager.connectionState.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("বার্তা ও গ্রুপ কল") },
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
            // Stream connection status strip (non-blocking; Firestore fallback remains ready)
            when (val st = streamState) {
                is StreamConnectionState.Connecting -> {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(10.dp))
                            Text("Stream সার্ভারের সাথে সংযোগ হচ্ছে...", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                is StreamConnectionState.MissingConfig -> {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                        ) {
                            Icon(
                                Icons.Outlined.SyncAlt,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "বিল্ট-ইন রিয়েল-টাইম Firestore চ্যাট সক্রিয় (Stream কী ছাড়াও সরাসরি বার্তা চালু)।",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                }
                is StreamConnectionState.Error -> {
                    Surface(
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = "Stream সংযোগ বিচ্ছিন্ন — বিল্ট-ইন সরাসরি চ্যাট চালু আছে।",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = onRetryStream) {
                                Text("পুনরায় চেষ্টা")
                            }
                        }
                    }
                }
                else -> Unit
            }

            TabRow(selectedTabIndex = selectedTab) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("সচল চ্যাট") }
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("সদস্য খুঁজুন") }
                )
                Tab(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    text = { Text("গ্রুপ কল") }
                )
            }

            when (selectedTab) {
                0 -> {
                    if (streamState is StreamConnectionState.Connected) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            ChatTheme {
                                ChannelsScreen(
                                    isShowingHeader = false,
                                    onChannelClick = { channel ->
                                        onOpenStreamChannel(channel.cid)
                                    },
                                    onBackPressed = onBack
                                )
                            }
                        }
                    } else {
                        // Built-in Firestore 1:1 Conversations Fallback
                        when (conversationsState) {
                            is UiState.Loading -> Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center
                            ) { CircularProgressIndicator() }

                            is UiState.Error -> Box(
                                modifier = Modifier.fillMaxSize().padding(16.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                EmptyStateCard(
                                    icon = Icons.Outlined.ErrorOutline,
                                    title = "বার্তা তালিকা লোড হয়নি",
                                    subtitle = conversationsState.message,
                                    actionLabel = "সদস্য খুঁজুন",
                                    onAction = { selectedTab = 1 }
                                )
                            }

                            is UiState.Success -> {
                                val convs = conversationsState.data
                                if (convs.isEmpty()) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.fillMaxSize().padding(16.dp)
                                    ) {
                                        EmptyStateCard(
                                            icon = Icons.Outlined.Forum,
                                            title = "কোনো কথোপকথন এখনও শুরু হয়নি",
                                            subtitle = "'সদস্য খুঁজুন' ট্যাব থেকে যেকোনো সদস্যের সাথে সরাসরি ১:১ বার্তা ও ছবি পাঠান।",
                                            actionLabel = "সদস্য খুঁজুন",
                                            onAction = { selectedTab = 1 }
                                        )
                                    }
                                } else {
                                    LazyColumn(
                                        contentPadding = PaddingValues(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp),
                                        modifier = Modifier.fillMaxSize()
                                    ) {
                                        items(convs, key = { it.id }) { conv ->
                                            val otherId = conv.participantIds.firstOrNull { it != userProfile.userId }.orEmpty()
                                            val otherName = conv.participantNames[otherId].orEmpty().ifBlank { "সংগঠন সদস্য" }
                                            val otherPhoto = conv.participantPhotos[otherId].orEmpty()
                                            val isUnread = userProfile.userId in conv.unreadBy
                                            val isOnline = onlineUsers[otherId]?.online == true

                                            EmbossedCard(
                                                onClick = { onOpenFirestoreChat(conv) },
                                                containerColor = if (isUnread) {
                                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                                                } else MaterialTheme.colorScheme.surface,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .testTag("firestore_conv_${conv.id}")
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    Box(modifier = Modifier.size(48.dp)) {
                                                        if (otherPhoto.isNotBlank()) {
                                                            AsyncImage(
                                                                model = otherPhoto,
                                                                contentDescription = otherName,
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
                                                                Icon(
                                                                    Icons.Outlined.Person,
                                                                    contentDescription = null,
                                                                    tint = MaterialTheme.colorScheme.primary
                                                                )
                                                            }
                                                        }
                                                        if (isOnline) {
                                                            Box(
                                                                modifier = Modifier
                                                                    .align(Alignment.BottomEnd)
                                                                    .size(13.dp)
                                                                    .clip(CircleShape)
                                                                    .background(MaterialTheme.colorScheme.primary)
                                                                    .border(2.dp, MaterialTheme.colorScheme.surface, CircleShape)
                                                            )
                                                        }
                                                    }
                                                    Spacer(Modifier.width(12.dp))
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(
                                                            otherName,
                                                            style = MaterialTheme.typography.titleMedium,
                                                            fontWeight = if (isUnread) FontWeight.Bold else FontWeight.SemiBold
                                                        )
                                                        Text(
                                                            text = conv.lastMessage.ifBlank { "কথোপকথন শুরু করতে ট্যাপ করুন" },
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    }
                                                    if (isUnread) {
                                                        StatusPill(
                                                            label = "নতুন",
                                                            containerColor = MaterialTheme.colorScheme.primary,
                                                            contentColor = MaterialTheme.colorScheme.onPrimary
                                                        )
                                                    } else {
                                                        Icon(
                                                            Icons.Outlined.ChevronRight,
                                                            contentDescription = null,
                                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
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

                1 -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp)
                    ) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            label = { Text("নাম বা পদবি দিয়ে খুঁজুন") },
                            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("member_chat_search")
                        )
                        Spacer(Modifier.height(12.dp))

                        when (directoryState) {
                            is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator()
                            }
                            is UiState.Error -> EmptyStateCard(
                                icon = Icons.Outlined.ErrorOutline,
                                title = "সদস্য তালিকা লোড হয়নি",
                                subtitle = directoryState.message
                            )
                            is UiState.Success -> {
                                val others = directoryState.data.filter {
                                    it.userId != userProfile.userId &&
                                        it.status == "active" &&
                                        (searchQuery.isBlank() ||
                                            it.name.contains(searchQuery, ignoreCase = true) ||
                                            it.positionTitle.contains(searchQuery, ignoreCase = true))
                                }
                                if (others.isEmpty()) {
                                    EmptyStateCard(
                                        icon = Icons.Outlined.Group,
                                        title = "অন্য কোনো নিবন্ধিত সদস্য পাওয়া যায়নি",
                                        subtitle = "অন্যান্য সদস্যরা নিবন্ধন করলে সরাসরি ১:১ বার্তা শুরু করতে পারবেন।"
                                    )
                                } else {
                                    LazyColumn(
                                        verticalArrangement = Arrangement.spacedBy(10.dp),
                                        contentPadding = PaddingValues(bottom = 24.dp)
                                    ) {
                                        items(others, key = { it.userId }) { member ->
                                            val isOpening = openingChannelForUid == member.userId
                                            EmbossedCard(
                                                onClick = {
                                                    if (isOpening) return@EmbossedCard
                                                    if (streamState is StreamConnectionState.Connected) {
                                                        openingChannelForUid = member.userId
                                                        scope.launch {
                                                            val res = StreamSessionManager.createOrOpenDirectChannel(
                                                                myUid = userProfile.userId,
                                                                otherUid = member.userId,
                                                                otherName = member.name
                                                            )
                                                            openingChannelForUid = null
                                                            if (res.isSuccess) {
                                                                onOpenStreamChannel(res.getOrThrow())
                                                            } else {
                                                                // Seamless Firestore fallback when partner isn't synced in Stream yet
                                                                onStartFirestoreChat(member)
                                                            }
                                                        }
                                                    } else {
                                                        onStartFirestoreChat(member)
                                                    }
                                                },
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                val isOnline = onlineUsers[member.userId]?.online == true
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    Box(modifier = Modifier.size(48.dp)) {
                                                        if (member.photoURL.isNotBlank()) {
                                                            AsyncImage(
                                                                model = member.photoURL,
                                                                contentDescription = member.name,
                                                                contentScale = ContentScale.Crop,
                                                                modifier = Modifier
                                                                    .size(48.dp)
                                                                    .clip(CircleShape)
                                                            )
                                                        } else {
                                                            Box(
                                                                contentAlignment = Alignment.Center,
                                                                modifier = Modifier
                                                                    .size(48.dp)
                                                                    .clip(CircleShape)
                                                                    .background(MaterialTheme.colorScheme.primaryContainer)
                                                            ) {
                                                                Icon(
                                                                    Icons.Outlined.Person,
                                                                    contentDescription = null,
                                                                    tint = MaterialTheme.colorScheme.primary
                                                                )
                                                            }
                                                        }
                                                        if (isOnline) {
                                                            Box(
                                                                modifier = Modifier
                                                                    .align(Alignment.BottomEnd)
                                                                    .size(13.dp)
                                                                    .clip(CircleShape)
                                                                    .background(MaterialTheme.colorScheme.primary)
                                                                    .border(2.dp, MaterialTheme.colorScheme.surface, CircleShape)
                                                            )
                                                        }
                                                    }
                                                    Spacer(Modifier.width(12.dp))
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                                            Text(member.name, style = MaterialTheme.typography.titleMedium)
                                                            if (isOnline) {
                                                                Spacer(Modifier.width(6.dp))
                                                                StatusPill(
                                                                    label = "সক্রিয়",
                                                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                                                    contentColor = MaterialTheme.colorScheme.primary
                                                                )
                                                            }
                                                        }
                                                        val subtitle = member.positionTitle.ifBlank {
                                                            when (member.role) {
                                                                "super_admin" -> "সুপার অ্যাডমিন"
                                                                "admin" -> "অ্যাডমিন"
                                                                else -> "সদস্য"
                                                            }
                                                        }
                                                        Text(
                                                            subtitle,
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                    }
                                                    if (isOpening) {
                                                        CircularProgressIndicator(
                                                            modifier = Modifier.size(22.dp),
                                                            strokeWidth = 2.dp
                                                        )
                                                    } else {
                                                        Icon(
                                                            Icons.Outlined.ChatBubbleOutline,
                                                            contentDescription = "মেসেজ করুন",
                                                            tint = MaterialTheme.colorScheme.primary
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

                2 -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp)
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            EmbossedOutlinedButton(
                                text = "নতুন গ্রুপ কল",
                                icon = Icons.Outlined.VideoCall,
                                filled = true,
                                tag = "start_group_call_btn",
                                onClick = { showNewCallDialog = true },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        Spacer(Modifier.height(14.dp))

                        when (activeCallsState) {
                            is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator()
                            }
                            is UiState.Error -> EmptyStateCard(
                                icon = Icons.Outlined.ErrorOutline,
                                title = "কল তালিকা লোড হয়নি",
                                subtitle = activeCallsState.message
                            )
                            is UiState.Success -> {
                                val rooms = activeCallsState.data
                                if (rooms.isEmpty()) {
                                    EmptyStateCard(
                                        icon = Icons.Outlined.Call,
                                        title = "বর্তমানে কোনো চলমান গ্রুপ কল নেই",
                                        subtitle = "সংগঠনের সমন্বয় বা জরুরি আলোচনার জন্য নতুন অডিও/ভিডিও গ্রুপ কল শুরু করুন।"
                                    )
                                } else {
                                    LazyColumn(
                                        verticalArrangement = Arrangement.spacedBy(12.dp),
                                        contentPadding = PaddingValues(bottom = 24.dp)
                                    ) {
                                        items(rooms, key = { it.id }) { room ->
                                            val isVideo = room.callType == "video"
                                            EmbossedCard(modifier = Modifier.fillMaxWidth()) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    StatusPill(
                                                        label = if (isVideo) "ভিডিও কল" else "অডিও কল",
                                                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                                                        contentColor = MaterialTheme.colorScheme.primary,
                                                        icon = if (isVideo) Icons.Outlined.Videocam else Icons.Outlined.Call
                                                    )
                                                    Text(
                                                        text = "অংশগ্রহণকারী: ${room.activeParticipantIds.size}",
                                                        style = MaterialTheme.typography.labelMedium,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                                Spacer(Modifier.height(8.dp))
                                                Text(room.title, style = MaterialTheme.typography.titleMedium)
                                                Text(
                                                    "পরিচালক: ${room.hostName}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                Spacer(Modifier.height(12.dp))
                                                Row(
                                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    EmbossedOutlinedButton(
                                                        text = "কলে যোগ দিন",
                                                        icon = if (isVideo) Icons.Outlined.Videocam else Icons.Outlined.Call,
                                                        filled = true,
                                                        onClick = {
                                                            if (streamState !is StreamConnectionState.Connected) {
                                                                onShowError("কল চালু করতে Stream সংযোগ প্রয়োজন।")
                                                            } else {
                                                                onJoinGroupCall(room.id, isVideo)
                                                            }
                                                        },
                                                        modifier = Modifier.weight(1f)
                                                    )
                                                    if (room.hostId == userProfile.userId || userProfile.isAnyAdmin()) {
                                                        EmbossedOutlinedButton(
                                                            text = "কল শেষ",
                                                            accentColor = MaterialTheme.colorScheme.tertiary,
                                                            onClick = { onEndGroupCall(room.id) }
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

    if (showNewCallDialog) {
        var callTitle by remember { mutableStateOf("মারফতি সংগঠন সমন্বয় সভা") }
        var callType by remember { mutableStateOf("video") }
        AlertDialog(
            onDismissRequest = { showNewCallDialog = false },
            title = { Text("গ্রুপ কল শুরু করুন") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = callTitle,
                        onValueChange = { callTitle = it },
                        label = { Text("কলের শিরোনাম *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = callType == "video",
                            onClick = { callType = "video" },
                            label = { Text("ভিডিও কল") },
                            leadingIcon = { Icon(Icons.Outlined.Videocam, contentDescription = null) }
                        )
                        FilterChip(
                            selected = callType == "audio",
                            onClick = { callType = "audio" },
                            label = { Text("অডিও কল") },
                            leadingIcon = { Icon(Icons.Outlined.Call, contentDescription = null) }
                        )
                    }
                }
            },
            confirmButton = {
                EmbossedOutlinedButton(
                    text = "শুরু করুন",
                    filled = true,
                    enabled = callTitle.trim().length >= 2,
                    onClick = {
                        if (streamState !is StreamConnectionState.Connected) {
                            onShowError("গ্রুপ কল শুরু করতে Stream সংযোগ সক্রিয় থাকতে হবে।")
                        } else {
                            onStartGroupCall(callTitle.trim(), callType)
                        }
                        showNewCallDialog = false
                    }
                )
            },
            dismissButton = {
                TextButton(onClick = { showNewCallDialog = false }) { Text("বাতিল") }
            }
        )
    }
}

@Composable
fun StreamChatMessagesScreen(
    channelId: String,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val streamState by StreamSessionManager.connectionState.collectAsStateWithLifecycle()

    if (streamState !is StreamConnectionState.Connected) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(20.dp)
        ) {
            EmptyStateCard(
                icon = Icons.Outlined.ChatBubbleOutline,
                title = "চ্যাট সংযোগ বিচ্ছিন্ন",
                subtitle = "অনুগ্রহ করে বার্তা কেন্দ্র থেকে পুনরায় সংযোগ করুন।",
                actionLabel = "ফিরে যান",
                onAction = onBack
            )
        }
        return
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        ChatTheme {
            ChannelScreen(
                viewModelFactory = ChannelViewModelFactory(
                    context = context,
                    channelId = channelId
                ),
                onBackPressed = onBack
            )
        }
    }
}

@Composable
fun StreamVideoCallScreen(
    callId: String,
    isVideo: Boolean,
    onLeave: () -> Unit
) {
    BackHandler(onBack = onLeave)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val streamState by StreamSessionManager.connectionState.collectAsStateWithLifecycle()

    val requiredPermissions = remember(isVideo) {
        if (isVideo) {
            arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)
        } else {
            arrayOf(Manifest.permission.RECORD_AUDIO)
        }
    }

    var permissionsGranted by remember {
        mutableStateOf(
            requiredPermissions.all {
                ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
            }
        )
    }
    var joinError by remember { mutableStateOf<String?>(null) }
    var isJoining by remember { mutableStateOf(true) }

    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { resultMap ->
        permissionsGranted = requiredPermissions.all { resultMap[it] == true }
    }

    LaunchedEffect(Unit) {
        if (!permissionsGranted) {
            launcher.launch(requiredPermissions)
        }
    }

    if (streamState !is StreamConnectionState.Connected) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(20.dp)
        ) {
            EmptyStateCard(
                icon = Icons.Outlined.VideocamOff,
                title = "ভিডিও/অডিও সংযোগ প্রস্তুত নয়",
                subtitle = "Stream Video সংযোগ সক্রিয় থাকলে কলে প্রবেশ করা যাবে।",
                actionLabel = "ফিরে যান",
                onAction = onLeave
            )
        }
        return
    }

    if (!permissionsGranted) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(20.dp)
        ) {
            EmptyStateCard(
                icon = Icons.Outlined.Mic,
                title = "মাইক্রোফোন ও ক্যামেরা অনুমতি প্রয়োজন",
                subtitle = "গ্রুপ কলে কথা বলতে এবং ভিডিও চালু করতে অনুগ্রহ করে অনুমতি দিন।",
                actionLabel = "অনুমতি দিন",
                onAction = { launcher.launch(requiredPermissions) }
            )
        }
        return
    }

    val call = remember(callId) {
        runCatching {
            StreamVideo.instance().call(
                type = "default",
                id = callId
            )
        }.getOrNull()
    }

    if (call == null) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(20.dp)
        ) {
            EmptyStateCard(
                icon = Icons.Outlined.ErrorOutline,
                title = "কল রুম তৈরি করা যায়নি",
                subtitle = "Stream Video ক্লায়েন্ট চালু হয়নি।",
                actionLabel = "ফিরে যান",
                onAction = onLeave
            )
        }
        return
    }

    LaunchedEffect(call, isVideo) {
        isJoining = true
        joinError = null
        val res = call.join(create = true)
        isJoining = false
        if (res.isFailure) {
            joinError = res.errorOrNull()?.message ?: "কলে সংযোগ করা যায়নি"
        } else {
            runCatching { call.microphone.setEnabled(true) }
            runCatching { call.camera.setEnabled(isVideo) }
        }
    }

    DisposableEffect(call) {
        onDispose {
            runCatching { call.leave() }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        if (joinError != null) {
            Box(Modifier.fillMaxSize().padding(20.dp), contentAlignment = Alignment.Center) {
                EmptyStateCard(
                    icon = Icons.Outlined.CallEnd,
                    title = "কলে প্রবেশ ব্যর্থ হয়েছে",
                    subtitle = joinError.orEmpty(),
                    actionLabel = "ফিরে যান",
                    onAction = onLeave
                )
            }
        } else {
            VideoTheme {
                CallContent(
                    call = call,
                    onBackPressed = {
                        scope.launch {
                            call.leave()
                            onLeave()
                        }
                    }
                )
            }
            if (isJoining) {
                Surface(
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 16.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(10.dp))
                        Text("কলে যুক্ত হচ্ছে...", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationsScreen(
    userId: String,
    notificationsState: UiState<List<NotificationRecord>>,
    onBack: () -> Unit,
    onMarkRead: (String) -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("নোটিফিকেশন") },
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
                .padding(16.dp)
        ) {
            when (notificationsState) {
                is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
                is UiState.Error -> EmptyStateCard(
                    Icons.Outlined.ErrorOutline,
                    "নোটিফিকেশন লোড হয়নি",
                    notificationsState.message
                )
                is UiState.Success -> {
                    val items = notificationsState.data
                    if (items.isEmpty()) {
                        EmptyStateCard(
                            icon = Icons.Outlined.NotificationsNone,
                            title = "কোনো নোটিফিকেশন নেই",
                            subtitle = "রক্তের জরুরি অনুরোধ, নোটিশ বা গ্রুপ কলের তথ্য এখানে আসবে।"
                        )
                    } else {
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(items, key = { it.id }) { notif ->
                                val isUnread = userId !in notif.readBy
                                EmbossedCard(
                                    onClick = { if (isUnread) onMarkRead(notif.id) },
                                    containerColor = if (isUnread)
                                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                                    else MaterialTheme.colorScheme.surface,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        StatusPill(
                                            label = when (notif.category) {
                                                "blood" -> "রক্তদান"
                                                "event" -> "ইভেন্ট / কল"
                                                "payment" -> "অর্থ ও চাঁদা"
                                                "service" -> "সেবা"
                                                "notice" -> "নোটিশ"
                                                "announcement" -> "ঘোষণা"
                                                else -> "বার্তা"
                                            },
                                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                                            contentColor = MaterialTheme.colorScheme.primary
                                        )
                                        if (isUnread) {
                                            StatusPill(
                                                label = "নতুন",
                                                containerColor = MaterialTheme.colorScheme.tertiary,
                                                contentColor = MaterialTheme.colorScheme.onTertiary
                                            )
                                        }
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    Text(notif.title, style = MaterialTheme.typography.titleMedium)
                                    Spacer(Modifier.height(4.dp))
                                    Text(notif.body, style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MarfatAiScreen(
    messages: List<AiChatMessage>,
    isLoading: Boolean,
    usedToday: Long = 0L,
    dailyLimit: Long = 15L,
    botStatus: LiveBotStatus = LiveBotStatus(),
    prefillPrompt: String? = null,
    onConsumePrefill: () -> Unit = {},
    onBack: () -> Unit,
    onSendMessage: (String) -> Unit,
    onSystemAction: (AiSystemAction) -> Unit
) {
    var input by remember { mutableStateOf("") }
    val listState = rememberLazyListState()
    val isLimitReached = usedToday >= dailyLimit

    LaunchedEffect(prefillPrompt) {
        if (!prefillPrompt.isNullOrBlank()) {
            input = prefillPrompt
            onConsumePrefill()
        }
    }

    val quickPrompts = remember {
        listOf(
            "মারেফতের সঠিক শিক্ষা ও ভুল ধারণা কী?",
            "আমার জাকাত হিসাব বা দান কোথায় দেব?",
            "রক্তদান করতে বা রক্ত চাইতে কোথায় যাব?",
            "আজকের নামাজের সময়সূচি ও মানবিক সেবা দেখান"
        )
    }

    LaunchedEffect(messages.size, messages.lastOrNull()?.content?.length, isLoading) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.size - 1)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("মারফতি এআই সহায়ক", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            if (isLimitReached) "স্বয়ংক্রিয় মোড: Ollama রিয়েল-টাইম"
                            else "রিয়েল-টাইম Gemini Hydrogen ($usedToday/$dailyLimit)",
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
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
        ) {
            // Live Quota & Engine Status Banner
            Surface(
                color = if (isLimitReached)
                    MaterialTheme.colorScheme.tertiaryContainer
                else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ai_quota_banner")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = if (isLimitReached) Icons.Outlined.SwapHoriz else Icons.Outlined.AutoAwesome,
                            contentDescription = null,
                            tint = if (isLimitReached) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (isLimitReached) {
                                "দৈনিক Gemini সীমা ($dailyLimit/$dailyLimit) শেষ • স্বয়ংক্রিয়ভাবে Ollama এআই সক্রিয়"
                            } else {
                                "Gemini 4 Hydrogen লাইভ • আজকের ব্যবহার: $usedToday / $dailyLimit"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = if (isLimitReached)
                                MaterialTheme.colorScheme.onTertiaryContainer
                            else MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                    StatusPill(
                        label = when {
                            botStatus.state == "streaming" -> "লাইভ উত্তর"
                            isLimitReached -> "Ollama"
                            else -> "Hydrogen"
                        },
                        containerColor = MaterialTheme.colorScheme.surface,
                        contentColor = if (isLimitReached) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary
                    )
                }
            }

            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                if (messages.isEmpty()) {
                    item {
                        EmbossedCard(
                            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Outlined.AutoAwesome,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    "আসসালামু আলাইকুম! আমি মারফতি এআই।",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            Text(
                                "Gemini 4 Hydrogen-এর মাধ্যমে রিয়েল-টাইম ইসলামিক জ্ঞান, মারেফতের সঠিক শিক্ষা এবং সংগঠনের সেবা ও বিভাগে দ্রুত সহায়তার জন্য প্রশ্ন করুন।",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                        Spacer(Modifier.height(12.dp))
                        Text(
                            "প্রস্তাবিত প্রশ্ন:",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.height(8.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(quickPrompts) { q ->
                                SuggestionChip(
                                    onClick = { onSendMessage(q) },
                                    label = { Text(q, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                                )
                            }
                        }
                    }
                } else {
                    items(messages, key = { it.id }) { msg ->
                        val isUser = msg.role == "user"
                        Column(
                            horizontalAlignment = if (isUser) Alignment.End else Alignment.Start,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            if (!isUser) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(bottom = 4.dp)
                                ) {
                                    StatusPill(
                                        label = if (msg.engineUsed == "ollama") "Ollama এআই" else "Gemini Hydrogen",
                                        containerColor = if (msg.engineUsed == "ollama")
                                            MaterialTheme.colorScheme.tertiaryContainer
                                        else MaterialTheme.colorScheme.primaryContainer,
                                        contentColor = if (msg.engineUsed == "ollama")
                                            MaterialTheme.colorScheme.tertiary
                                        else MaterialTheme.colorScheme.primary
                                    )
                                    if (msg.isStreaming) {
                                        Spacer(Modifier.width(8.dp))
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(14.dp),
                                            strokeWidth = 2.dp
                                        )
                                    }
                                }
                            }
                            EmbossedCard(
                                containerColor = if (isUser)
                                    MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.surface,
                                modifier = Modifier.widthIn(max = 320.dp)
                            ) {
                                Text(
                                    text = msg.content.ifBlank {
                                        if (msg.isStreaming) "উত্তর লেখা হচ্ছে..." else ""
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (isUser)
                                        MaterialTheme.colorScheme.onPrimary
                                    else MaterialTheme.colorScheme.onSurface
                                )
                            }
                            if (!isUser && msg.actions.isNotEmpty()) {
                                Spacer(Modifier.height(8.dp))
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(msg.actions) { action ->
                                        EmbossedOutlinedButton(
                                            text = action.labelBn,
                                            icon = Icons.AutoMirrored.Outlined.ArrowForward,
                                            onClick = { onSystemAction(action) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (isLoading && messages.lastOrNull()?.isStreaming != true) {
                    item {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(8.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(10.dp))
                            Text("উত্তর তৈরি হচ্ছে...", style = MaterialTheme.typography.bodySmall)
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
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    OutlinedTextField(
                        value = input,
                        onValueChange = { input = it },
                        placeholder = { Text("আপনার প্রশ্ন লিখুন...") },
                        maxLines = 3,
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("ai_prompt_input")
                    )
                    Spacer(Modifier.width(8.dp))
                    FilledIconButton(
                        onClick = {
                            val text = input.trim()
                            if (text.isNotEmpty() && !isLoading) {
                                input = ""
                                onSendMessage(text)
                            }
                        },
                        enabled = input.trim().isNotEmpty() && !isLoading,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("ai_send_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "পাঠান")
                    }
                }
            }
        }
    }
}
