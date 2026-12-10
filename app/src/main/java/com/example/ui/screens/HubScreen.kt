package com.example.ui.screens

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.AppStrings
import com.example.model.DirectoryUser
import com.example.model.StoryRoom
import com.example.model.UserAccount
import com.example.ui.components.CyberCard
import com.example.ui.components.HubFullPageLiveBackground
import com.example.ui.components.HubLiveAuroraBanner
import com.example.ui.components.UserAvatar
import com.example.ui.theme.DarkInkOnAccent
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalPingPalette
import com.example.ui.theme.OnlineGreen

@Composable
fun HubScreen(
    strings: AppStrings,
    account: UserAccount,
    searchQuery: String,
    isSearchingNetwork: Boolean,
    onlineOnlyFilter: Boolean,
    searchResults: List<DirectoryUser>,
    connectedUsers: List<DirectoryUser>,
    storyRooms: List<StoryRoom>,
    onSearchQueryChange: (String) -> Unit,
    onClearSearch: () -> Unit,
    onSelectOnlineFilter: (Boolean) -> Unit,
    onConnectUser: (DirectoryUser) -> Unit,
    onOpenChat: (DirectoryUser) -> Unit,
    onCreateStoryRoom: (String, List<DirectoryUser>) -> Unit,
    onJoinStoryRoomByCode: (String) -> Unit,
    onOpenStoryRoom: (StoryRoom) -> Unit,
    onOpenSettings: () -> Unit,
    onHandleCopied: () -> Unit,
    hasPendingUpdate: Boolean = false,
    modifier: Modifier = Modifier
) {
    val palette = LocalPingPalette.current
    val clipboardManager = LocalClipboardManager.current
    val haptics = LocalHapticFeedback.current
    val ownHandle = account.handle ?: "User"
    val connectedUids = connectedUsers.map { it.uid }.toSet()
    val onlineFriendsCount = connectedUsers.count { it.online }
    val displayedContacts = if (onlineOnlyFilter) {
        connectedUsers.filter { it.online }
    } else {
        connectedUsers
    }

    var showCreateRoomDialog by remember { mutableStateOf(false) }
    var showJoinRoomDialog by remember { mutableStateOf(false) }

    Box(modifier = modifier.fillMaxSize()) {
        HubFullPageLiveBackground(modifier = Modifier.fillMaxSize())

        Column(modifier = Modifier.fillMaxSize()) {
            // Frosted Sapphire Top Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                palette.shellGradTop.copy(alpha = 0.68f),
                                Color.Transparent
                            )
                        )
                    )
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(onClick = onOpenSettings)
                    .padding(end = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                UserAvatar(
                    handleOrName = ownHandle,
                    avatarPath = account.avatarPath,
                    size = 42.dp,
                    showStatusDot = true,
                    isOnline = account.showOnline
                )
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "@$ownHandle",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = palette.inkPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Surface(
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                clipboardManager.setText(AnnotatedString("@$ownHandle"))
                                onHandleCopied()
                            },
                            shape = RoundedCornerShape(6.dp),
                            color = Color.White.copy(alpha = 0.10f),
                            modifier = Modifier.testTag("header_copy_handle_button")
                        ) {
                            Text(
                                text = strings.copyAction,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = palette.accent,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }

                    val statusText = when {
                        !account.showOnline -> strings.statusOffline
                        account.discoverable -> "${strings.statusOnlineDiscoverable} • ${account.statusVibe}"
                        else -> strings.statusOnlineHidden
                    }
                    Text(
                        text = statusText,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (account.showOnline) OnlineGreen else palette.inkMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Surface(
                onClick = onOpenSettings,
                shape = RoundedCornerShape(12.dp),
                color = palette.cardGradTop,
                border = BorderStroke(
                    1.dp,
                    if (hasPendingUpdate) palette.accent else Color.White.copy(alpha = 0.14f)
                ),
                modifier = Modifier
                    .testTag("open_settings_button")
                    .size(48.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = strings.drawerTitle,
                        tint = Color(0xFFE2E8F0),
                        modifier = Modifier.size(20.dp)
                    )
                    if (hasPendingUpdate) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(8.dp)
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(OnlineGreen)
                                .border(1.5.dp, palette.bgDeep, CircleShape)
                        )
                    }
                }
            }
        }

        HorizontalDivider(color = Color.White.copy(alpha = 0.09f))

        // Scrollable Search + Connected Contacts
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Hero Search Dock
            item {
                CyberCard(
                    isGlowing = true,
                    cornerRadius = 22.dp,
                    contentPadding = PaddingValues(14.dp)
                ) {
                    val radarAnim = rememberInfiniteTransition(label = "hub_radar")
                    val radarPulse by radarAnim.animateFloat(
                        initialValue = 0.45f,
                        targetValue = 1f,
                        animationSpec = infiniteRepeatable(tween(1100), RepeatMode.Reverse),
                        label = "radar_alpha"
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Start,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .graphicsLayer { alpha = radarPulse }
                                    .clip(CircleShape)
                                    .background(palette.accent)
                            )
                            Text(
                                text = strings.searchDockTitle,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 0.7.sp,
                                color = palette.accent
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = onSearchQueryChange,
                        singleLine = true,
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = strings.searchDockTitle,
                                tint = palette.accent,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        trailingIcon = {
                            if (searchQuery.isNotBlank()) {
                                IconButton(
                                    onClick = onClearSearch,
                                    modifier = Modifier.testTag("clear_search_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Clear",
                                        tint = Color(0xFFCBD5E1),
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        },
                        placeholder = {
                            Text(
                                text = strings.searchPlaceholder,
                                fontSize = 12.5.sp,
                                color = Color(0xFF64748B)
                            )
                        },
                        textStyle = TextStyle(
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White
                        ),
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = palette.accent,
                            unfocusedBorderColor = palette.borderSubtle,
                            focusedContainerColor = palette.bgDeep.copy(alpha = 0.65f),
                            unfocusedContainerColor = palette.bgDeep.copy(alpha = 0.55f)
                        ),
                        modifier = Modifier
                            .testTag("hero_search_input")
                            .fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    Text(
                        text = strings.noDiscoverableYetHint,
                        fontSize = 11.sp,
                        color = palette.inkMuted
                    )
                }
            }

            // Live Theme-Coordinated Aurora Banner & Separate Group Story Rooms (4-8 Listeners)
            item {
                HubLiveAuroraBanner(
                    strings = strings,
                    activeRoomsCount = storyRooms.size,
                    onCreateStoryRoom = { showCreateRoomDialog = true },
                    onJoinStoryRoom = { showJoinRoomDialog = true }
                )
            }

            if (storyRooms.isNotEmpty()) {
                item {
                    Text(
                        text = strings.storyRoomsHeading,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.7.sp,
                        color = palette.accent,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }

                items(storyRooms, key = { "room_${it.id}" }) { room ->
                    CyberCard(
                        cornerRadius = 18.dp,
                        contentPadding = PaddingValues(12.dp),
                        onClick = { onOpenStoryRoom(room) },
                        modifier = Modifier
                            .testTag("story_room_card_${room.roomCode}")
                            .fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(palette.accentSoft),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Groups,
                                        contentDescription = null,
                                        tint = palette.accent,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = room.title,
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = palette.inkPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "#${room.roomCode} • ${room.memberUids.size}/${StoryRoom.MAX_LISTENERS} ${strings.listenersSuffix}",
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontSize = 10.5.sp,
                                        color = palette.inkMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Surface(
                                shape = RoundedCornerShape(11.dp),
                                color = palette.accentSoft,
                                border = BorderStroke(1.dp, palette.borderStrong)
                            ) {
                                Text(
                                    text = strings.openAction,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = palette.accent,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Live Search Results Section
            if (searchQuery.trim().removePrefix("@").isNotEmpty()) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = strings.searchResultsHeading,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.7.sp,
                            color = palette.accent
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (isSearchingNetwork) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(12.dp),
                                    strokeWidth = 1.8.dp,
                                    color = palette.accent
                                )
                            }
                            Text(
                                text = if (isSearchingNetwork && searchResults.isEmpty()) {
                                    strings.searchingNetworkLabel
                                } else {
                                    "${searchResults.size} ${strings.foundSuffix}"
                                },
                                fontSize = 11.sp,
                                color = palette.inkMuted
                            )
                        }
                    }
                }

                if (searchResults.isEmpty() && !isSearchingNetwork) {
                    item {
                        CyberCard(cornerRadius = 18.dp, contentPadding = PaddingValues(18.dp)) {
                            Text(
                                text = "${strings.noSearchMatchPrefix}${searchQuery.trim().removePrefix("@")}",
                                fontSize = 12.sp,
                                color = palette.inkMuted,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                } else {
                    items(searchResults, key = { "search_${it.uid}" }) { user ->
                        val isConnected = connectedUids.contains(user.uid)
                        CyberCard(
                            isGlowing = true,
                            cornerRadius = 18.dp,
                            contentPadding = PaddingValues(12.dp),
                            onClick = {
                                if (isConnected) onOpenChat(user) else onConnectUser(user)
                            },
                            modifier = Modifier
                                .testTag("search_result_${user.handle}")
                                .fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    UserAvatar(
                                        handleOrName = user.handle,
                                        avatarPath = user.avatarPath,
                                        size = 42.dp,
                                        showStatusDot = true,
                                        isOnline = user.online
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "@${user.handle}",
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = palette.inkPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${user.displayName} • ${user.vibe}",
                                            fontSize = 11.sp,
                                            color = palette.inkMuted,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.width(8.dp))

                                if (isConnected) {
                                    Surface(
                                        onClick = { onOpenChat(user) },
                                        shape = RoundedCornerShape(12.dp),
                                        color = palette.accentSoft,
                                        border = BorderStroke(1.dp, palette.borderStrong),
                                        modifier = Modifier.testTag("chat_btn_${user.handle}")
                                    ) {
                                        Text(
                                            text = strings.chatAction,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = palette.accent,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                        )
                                    }
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .testTag("connect_btn_${user.handle}")
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(
                                                Brush.linearGradient(listOf(palette.accent, palette.accentSecondary))
                                            )
                                            .clickable {
                                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                onConnectUser(user)
                                            }
                                            .padding(horizontal = 12.dp, vertical = 8.dp)
                                    ) {
                                        Text(
                                            text = strings.connectAction,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = DarkInkOnAccent
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Connected Contacts Header + All/Online Filter Pills
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = strings.connectionsHeading,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.7.sp,
                            color = Color(0xFFE2E8F0)
                        )
                        Text(
                            text = "$onlineFriendsCount ${strings.onlineSuffix}",
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = OnlineGreen
                        )
                    }

                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color.Black.copy(alpha = 0.36f))
                            .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(10.dp))
                            .padding(2.dp),
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        listOf(
                            false to strings.filterAll,
                            true to strings.filterOnline
                        ).forEach { (isOnlineTab, label) ->
                            val selected = onlineOnlyFilter == isOnlineTab
                            Box(
                                modifier = Modifier
                                    .testTag("filter_tab_${if (isOnlineTab) "online" else "all"}")
                                    .clip(RoundedCornerShape(8.dp))
                                    .then(
                                        if (selected) {
                                            Modifier.background(palette.accentSoft)
                                        } else {
                                            Modifier
                                        }
                                    )
                                    .clickable { onSelectOnlineFilter(isOnlineTab) }
                                    .padding(horizontal = 10.dp, vertical = 5.dp)
                            ) {
                                Text(
                                    text = label,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (selected) palette.accent else palette.inkMuted
                                )
                            }
                        }
                    }
                }
            }

            if (displayedContacts.isEmpty()) {
                item {
                    CyberCard(cornerRadius = 18.dp, contentPadding = PaddingValues(18.dp)) {
                        Text(
                            text = if (onlineOnlyFilter) strings.emptyOnlineHint else strings.emptyConnectionsHint,
                            fontSize = 12.sp,
                            color = palette.inkMuted,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            } else {
                items(displayedContacts, key = { "contact_${it.uid}" }) { user ->
                    CyberCard(
                        cornerRadius = 18.dp,
                        contentPadding = PaddingValues(12.dp),
                        onClick = { onOpenChat(user) },
                        modifier = Modifier
                            .testTag("contact_card_${user.handle}")
                            .fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                UserAvatar(
                                    handleOrName = user.handle,
                                    avatarPath = user.avatarPath,
                                    size = 42.dp,
                                    showStatusDot = true,
                                    isOnline = user.online,
                                    useAccentFill = false
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = "@${user.handle}",
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = palette.inkPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = if (user.online) strings.onlineLabel else strings.awayLabel,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (user.online) OnlineGreen else palette.inkMuted
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = user.lastMessagePreview ?: user.vibe,
                                        fontSize = 11.5.sp,
                                        color = palette.inkMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.width(8.dp))

                            Surface(
                                shape = RoundedCornerShape(11.dp),
                                color = palette.accentSoft,
                                border = BorderStroke(1.dp, palette.borderStrong)
                            ) {
                                Text(
                                    text = strings.openAction,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = palette.accent,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
        }
    }

    if (showCreateRoomDialog) {
        var roomTitleInput by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCreateRoomDialog = false },
            containerColor = palette.bgElevated,
            title = {
                Text(
                    text = strings.createStoryRoomBtn,
                    fontWeight = FontWeight.ExtraBold,
                    color = palette.inkPrimary
                )
            },
            text = {
                OutlinedTextField(
                    value = roomTitleInput,
                    onValueChange = { roomTitleInput = it.take(80) },
                    singleLine = true,
                    label = { Text(strings.storyRoomTitleLabel) },
                    placeholder = { Text(strings.storyRoomTitlePlaceholder) },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = palette.accent,
                        unfocusedBorderColor = palette.borderSubtle,
                        focusedTextColor = palette.inkPrimary,
                        unfocusedTextColor = palette.inkPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("create_room_title_input")
                )
            },
            confirmButton = {
                Surface(
                    onClick = {
                        showCreateRoomDialog = false
                        onCreateStoryRoom(roomTitleInput, emptyList())
                    },
                    shape = RoundedCornerShape(10.dp),
                    color = palette.accent,
                    modifier = Modifier.heightIn(min = 42.dp)
                ) {
                    Text(
                        text = strings.createRoomConfirmBtn,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = DarkInkOnAccent,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreateRoomDialog = false }) {
                    Text("Cancel", color = palette.inkMuted)
                }
            }
        )
    }

    if (showJoinRoomDialog) {
        var roomCodeInput by remember { mutableStateOf("") }
        val normalizedCode = StoryRoom.normalizeRoomCode(roomCodeInput)
        AlertDialog(
            onDismissRequest = { showJoinRoomDialog = false },
            containerColor = palette.bgElevated,
            title = {
                Text(
                    text = strings.joinStoryRoomBtn,
                    fontWeight = FontWeight.ExtraBold,
                    color = palette.inkPrimary
                )
            },
            text = {
                OutlinedTextField(
                    value = roomCodeInput,
                    onValueChange = { roomCodeInput = StoryRoom.normalizeRoomCode(it) },
                    singleLine = true,
                    placeholder = { Text(strings.storyRoomCodePlaceholder) },
                    textStyle = TextStyle(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 16.sp,
                        letterSpacing = 2.sp,
                        color = palette.inkPrimary
                    ),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = palette.accent,
                        unfocusedBorderColor = palette.borderSubtle
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("join_room_code_input")
                )
            },
            confirmButton = {
                Surface(
                    onClick = {
                        if (normalizedCode.length == 6) {
                            showJoinRoomDialog = false
                            onJoinStoryRoomByCode(normalizedCode)
                        }
                    },
                    shape = RoundedCornerShape(10.dp),
                    color = if (normalizedCode.length == 6) palette.accent else palette.accentSoft,
                    modifier = Modifier.heightIn(min = 42.dp)
                ) {
                    Text(
                        text = strings.joinRoomConfirmBtn,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (normalizedCode.length == 6) DarkInkOnAccent else palette.inkMuted,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showJoinRoomDialog = false }) {
                    Text("Cancel", color = palette.inkMuted)
                }
            }
        )
    }
}
