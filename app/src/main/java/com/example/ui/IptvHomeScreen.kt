package com.example.ui

import androidx.compose.animation.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.LiveChannel
import com.example.data.M3uPlaylist
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import com.example.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IptvHomeScreen(
    viewModel: IptvViewModel,
    onChannelSelected: (LiveChannel) -> Unit,
    modifier: Modifier = Modifier
) {
    val playlists by viewModel.allPlaylists.collectAsState()
    val categories by viewModel.categories.collectAsState()
    val filteredChannels by viewModel.filteredChannels.collectAsState()
    val selectedPlaylistId by viewModel.selectedPlaylistId.collectAsState()
    val selectedGroup by viewModel.selectedGroup.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val statusMessage by viewModel.statusMessage.collectAsState()

    // Dialog trigger states
    var showAddPlaylistDialog by remember { mutableStateOf(false) }
    var showAddSingleStreamDialog by remember { mutableStateOf(false) }
    var showDeletePlaylistDialog by remember { mutableStateOf<M3uPlaylist?>(null) }
    var showDeleteChannelDialog by remember { mutableStateOf<LiveChannel?>(null) }

    // Sidebar/Drawer playlist selector collapsed/expanded states
    var isSelectPlaylistsMenuOpen by remember { mutableStateOf(false) }

    // Handle incoming Toast-like Status Messages elegantly
    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(statusMessage) {
        statusMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusMessage()
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Tv,
                            contentDescription = null,
                            tint = SophisticatedPrimary,
                            modifier = Modifier.size(28.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "لک تیوی", // Lak TV
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = { showAddSingleStreamDialog = true },
                        modifier = Modifier.testTag("add_single_channel_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.AddLink,
                            contentDescription = "افزودن لینک تکی",
                            tint = SophisticatedPrimary
                        )
                    }
                    IconButton(
                        onClick = { showAddPlaylistDialog = true },
                        modifier = Modifier.testTag("add_playlist_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.PlaylistAdd,
                            contentDescription = "افزودن لیست پخش",
                            tint = Color.White
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = DarkBackground
                )
            )
        },
        containerColor = DarkBackground,
        modifier = modifier
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // A. Playlist Management Header Bar
            IptvPlaylistSelectionRow(
                playlists = playlists,
                selectedId = selectedPlaylistId,
                onSelectPlaylist = { id ->
                    viewModel.selectedPlaylistId.value = id
                    viewModel.selectedGroup.value = null // reset category on playlist shift
                },
                onDeletePlaylistRequested = { showDeletePlaylistDialog = it },
                onMenuToggle = { isSelectPlaylistsMenuOpen = !isSelectPlaylistsMenuOpen },
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            )

            // B. Search Field (Always Visible & Highly accessible)
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { viewModel.searchQuery.value = it },
                placeholder = {
                    Text(
                        text = "جستجوی شبکه...",
                        color = Color.White.copy(alpha = 0.5f)
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = "جستجو",
                        tint = Color.White.copy(alpha = 0.6f)
                    )
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { viewModel.searchQuery.value = "" }) {
                            Icon(imageVector = Icons.Default.Clear, contentDescription = "پاک کردن", tint = Color.White)
                        }
                    }
                },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = SophisticatedPrimary,
                    unfocusedBorderColor = Color.White.copy(alpha = 0.15f),
                    focusedContainerColor = DarkSurface,
                    unfocusedContainerColor = DarkSurface,
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
                    .testTag("search_channels_input")
            )

            // C. Dynamic Category Pills List (Horizontal layout)
            if (categories.isNotEmpty()) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    // "All" Category
                    item {
                        FilterChip(
                            selected = selectedGroup == null,
                            onClick = { viewModel.selectedGroup.value = null },
                            label = { Text("همه شبکه‌ها", fontSize = 12.sp) }, // All in Persian
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = SophisticatedPrimary,
                                selectedLabelColor = SophisticatedOnPrimary,
                                containerColor = SophisticatedSecondary,
                                labelColor = SophisticatedOnSecondary
                            )
                        )
                    }

                    // Dynamically parsed Categories
                    items(items = categories) { group ->
                        FilterChip(
                            selected = selectedGroup == group,
                            onClick = { viewModel.selectedGroup.value = group },
                            label = { Text(text = group, fontSize = 12.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = SophisticatedPrimary,
                                selectedLabelColor = SophisticatedOnPrimary,
                                containerColor = SophisticatedSecondary,
                                labelColor = SophisticatedOnSecondary
                            )
                        )
                    }
                }
            }

            // D. Body Workspace (Standard List Render or Spinner loader or Empty State guide)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                if (isLoading) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator(color = SophisticatedPrimary)
                            Spacer(modifier = Modifier.height(16.dp))
                            Text(
                                "درحال همگام‌سازی لیست پخش...", // Syncing in Persian
                                color = Color.White.copy(alpha = 0.8f),
                                fontSize = 14.sp
                            )
                        }
                    }
                } else if (filteredChannels.isEmpty()) {
                    // Empty list state screen
                    IptvEmptyState(
                        isSearchActive = searchQuery.isNotEmpty() || selectedGroup != null,
                        playlistsCount = playlists.size,
                        onAddPlaylistClick = { showAddPlaylistDialog = true },
                        onLoadSampleClick = {
                            viewModel.addPlaylistFromText(
                                name = "شبکه‌های تستی ایران",
                                m3uText = getSampleM3uData()
                            )
                        }
                    )
                } else {
                    // IPTV Channels list grid (responsive design, adapts compact, medium, expanded heights)
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 140.dp),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(items = filteredChannels, key = { it.id }) { channel ->
                            ChannelGridCard(
                                channel = channel,
                                onPlayClick = { onChannelSelected(channel) },
                                onFavoriteToggle = {
                                    viewModel.toggleFavorite(channel.id, !channel.isFavorite)
                                },
                                onDeleteRequested = { showDeleteChannelDialog = channel }
                              )
                        }
                    }
                }
            }
        }

        // --- ALL CUSTOM INTERACTION DIALOGS ---

        // 1. ADD PLAYLIST DIALOG (Sophisticated dual URLs and local file paste tabs)
        if (showAddPlaylistDialog) {
            AddPlaylistDialog(
                onDismiss = { showAddPlaylistDialog = false },
                onAddUrl = { name, url ->
                    viewModel.addPlaylistFromUrl(name, url)
                    showAddPlaylistDialog = false
                },
                onAddText = { name, text ->
                    viewModel.addPlaylistFromText(name, text)
                    showAddPlaylistDialog = false
                }
            )
        }

        // 2. ADD SINGLE STREAM DIALOG
        if (showAddSingleStreamDialog) {
            AddSingleStreamDialog(
                onDismiss = { showAddSingleStreamDialog = false },
                onAdd = { label, link, logo ->
                    viewModel.addSingleChannel(label, link, logo)
                    showAddSingleStreamDialog = false
                }
            )
        }

        // 3. DELETE PLAYLIST CONFIRMATION DIALOG
        showDeletePlaylistDialog?.let { playlist ->
            AlertDialog(
                onDismissRequest = { showDeletePlaylistDialog = null },
                containerColor = DarkSurface,
                icon = { Icon(Icons.Default.DeleteForever, contentDescription = null, tint = Color(0xFFFF5252)) },
                title = { Text("حذف لیست پخش", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp) },
                text = {
                    Text(
                        "آیا از حذف کامل لیست پخش \"${playlist.name}\" و تمامی شبکه‌های آن اطمینان دارید؟",
                        color = Color.White.copy(alpha = 0.7f),
                        fontSize = 13.sp
                    )
                },
                confirmButton = {
                    TextButton(
                        colors = ButtonDefaults.textButtonColors(contentColor = Color(0xFFFF5252)),
                        onClick = {
                            viewModel.deletePlaylist(playlist.id)
                            showDeletePlaylistDialog = null
                        }
                    ) {
                        Text("بله، حذف شود")
                    }
                },
                dismissButton = {
                    TextButton(
                        colors = ButtonDefaults.textButtonColors(contentColor = Color.White.copy(alpha = 0.6f)),
                        onClick = { showDeletePlaylistDialog = null }
                    ) {
                        Text("لفو")
                    }
                }
            )
        }

        // 4. DELETE CHANNEL CONFIRMATION DIALOG
        showDeleteChannelDialog?.let { channel ->
            AlertDialog(
                onDismissRequest = { showDeleteChannelDialog = null },
                containerColor = DarkSurface,
                icon = { Icon(Icons.Default.Delete, contentDescription = null, tint = Color(0xFFFF5252)) },
                title = { Text("حذف شبکه زنده", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp) },
                text = {
                    Text(
                        "آیا می‌خواهید شبکه \"${channel.name}\" را از لیست حذف کنید؟",
                        color = Color.White.copy(alpha = 0.7f),
                        fontSize = 13.sp
                    )
                },
                confirmButton = {
                    TextButton(
                        colors = ButtonDefaults.textButtonColors(contentColor = Color(0xFFFF5252)),
                        onClick = {
                            viewModel.deleteChannel(channel.id)
                            showDeleteChannelDialog = null
                        }
                    ) {
                        Text("بله")
                    }
                },
                dismissButton = {
                    TextButton(
                        colors = ButtonDefaults.textButtonColors(contentColor = Color.White.copy(alpha = 0.6f)),
                        onClick = { showDeleteChannelDialog = null }
                    ) {
                        Text("خیر")
                    }
                }
            )
        }
    }
}

// Visual Horizontal Playlist Selection Row containing responsive delete trigger
@Composable
fun IptvPlaylistSelectionRow(
    playlists: List<M3uPlaylist>,
    selectedId: Long?,
    onSelectPlaylist: (Long?) -> Unit,
    onDeletePlaylistRequested: (M3uPlaylist) -> Unit,
    onMenuToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = DarkSurface),
        shape = RoundedCornerShape(12.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.Source,
                    contentDescription = null,
                    tint = SophisticatedPrimary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "منبع پخش جاری:",
                    color = Color.White.copy(alpha = 0.6f),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            
            Spacer(modifier = Modifier.height(10.dp))
            
            // Layout all playlists including a default "All playlists/manual" option
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    val isSelected = selectedId == null
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (isSelected) SophisticatedPrimary else DarkBackground)
                            .clickable { onSelectPlaylist(null) }
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = "همه منابع",
                            color = if (isSelected) SophisticatedOnPrimary else Color.White.copy(alpha = 0.7f),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                items(items = playlists) { pl ->
                    val isSelected = selectedId == pl.id
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (isSelected) SophisticatedPrimary else DarkBackground)
                            .clickable { onSelectPlaylist(pl.id) }
                            .padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = pl.name,
                            color = if (isSelected) SophisticatedOnPrimary else Color.White.copy(alpha = 0.7f),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.widthIn(max = 120.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "حذف لیست پخش",
                            tint = if (isSelected) SophisticatedOnPrimary.copy(alpha = 0.8f) else Color.White.copy(alpha = 0.4f),
                            modifier = Modifier
                                .size(14.dp)
                                .clickable { onDeletePlaylistRequested(pl) }
                        )
                    }
                }
            }
        }
    }
}

// Gorgeous Frosted-Glass-styled Channel Display Grid Card
@Composable
fun ChannelGridCard(
    channel: LiveChannel,
    onPlayClick: () -> Unit,
    onFavoriteToggle: () -> Unit,
    onDeleteRequested: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = DarkSurface),
        shape = RoundedCornerShape(14.dp),
        modifier = modifier
            .fillMaxWidth()
            .clickable { onPlayClick() }
            .testTag("channel_item_card_${channel.id}")
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // TV Logo Avatar Render Circle
                Box(
                    modifier = Modifier
                        .size(68.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(
                                colors = listOf(SophisticatedSecondary.copy(alpha = 0.3f), SophisticatedPrimary.copy(alpha = 0.15f))
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (!channel.logoUrl.isNullOrEmpty()) {
                        AsyncImage(
                            model = channel.logoUrl,
                            contentDescription = channel.name,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Fit
                        )
                    } else {
                        // Initials avatar
                        val initialSymbol = if (channel.name.isNotEmpty()) {
                            channel.name.trim().take(1)
                        } else {
                            "📺"
                        }
                        Text(
                            text = initialSymbol,
                            color = SophisticatedPrimary,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Metadata details
                Text(
                    text = channel.name,
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = channel.groupTitle ?: "سایر",
                    color = Color.White.copy(alpha = 0.5f),
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Top Buttons overlays: Favorite (top-right), Delete (top-left)
            IconButton(
                onClick = onFavoriteToggle,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(34.dp)
                    .padding(top = 4.dp, end = 4.dp)
            ) {
                Icon(
                    imageVector = if (channel.isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                    contentDescription = "علاقه‌مندی‌ها",
                    tint = if (channel.isFavorite) Color(0xFFFF5252) else Color.White.copy(alpha = 0.4f),
                    modifier = Modifier.size(16.dp)
                )
            }

            IconButton(
                onClick = onDeleteRequested,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .size(34.dp)
                    .padding(top = 4.dp, start = 4.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.DeleteOutline,
                    contentDescription = "حذف شبکه",
                    tint = Color.White.copy(alpha = 0.4f),
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

// Dynamic empty listing view explaining how to upload playlists and hosting a Quick Sample Loader button
@Composable
fun IptvEmptyState(
    isSearchActive: Boolean,
    playlistsCount: Int,
    onAddPlaylistClick: () -> Unit,
    onLoadSampleClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = if (isSearchActive) Icons.Default.SearchOff else Icons.Default.LiveTv,
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.2f),
            modifier = Modifier.size(82.dp)
        )
        
        Spacer(modifier = Modifier.height(16.dp))
        
        Text(
            text = if (isSearchActive) "شبکه‌ای یافت نشد" else "به پخش‌کننده لک تیوی خوش آمدید",
            color = Color.White,
            fontWeight = FontWeight.Bold,
            fontSize = 18.sp,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = if (isSearchActive) {
                "هیچ شبکه‌ای با عبارت وارد شده در منابع شما مطابقت ندارد. لطفا مجددا تلاش کنید."
            } else if (playlistsCount == 0) {
                "برای تماشای پخش زنده تلویزیون، می‌توانید پیوند اینترنتی m3u لیست پخش خود را وارد کرده و یا متن آن را مستقیماً اضافه کنید."
            } else {
                "لیست پخش انتخاب شده خالی است یا خطایی در خواندن آن رخ داده است."
            },
            color = Color.White.copy(alpha = 0.6f),
            fontSize = 13.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(0.9f)
        )

        Spacer(modifier = Modifier.height(24.dp))

        if (!isSearchActive) {
            Button(
                onClick = onAddPlaylistClick,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00E5FF), contentColor = Color.Black),
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 24.dp, vertical = 12.dp)
            ) {
                Icon(imageVector = Icons.Default.PlaylistAdd, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("افزودن لیست پخش m3u", fontWeight = FontWeight.Bold)
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Load testing free samples
            TextButton(
                onClick = onLoadSampleClick,
                colors = ButtonDefaults.textButtonColors(contentColor = Color(0xFF8B5CF6))
            ) {
                Icon(imageVector = Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("بارگذاری شبکه‌های تستی ایران", fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
        }
    }
}

// 1. Sleek dialog to add complete Playlists (via URL links or plain text)
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddPlaylistDialog(
    onDismiss: () -> Unit,
    onAddUrl: (name: String, url: String) -> Unit,
    onAddText: (name: String, text: String) -> Unit
) {
    var selectedTab by remember { mutableStateOf(0) } // 0 = URL, 1 = Text Paste
    var playlistName by remember { mutableStateOf("") }
    var playlistUrl by remember { mutableStateOf("") }
    var playlistText by remember { mutableStateOf("") }

    var hasNameError by remember { mutableStateOf(false) }
    var hasContentError by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF161720),
        title = {
            Text(
                "افزودن لیست پخش m3u",
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Start
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                // Name Input
                OutlinedTextField(
                    value = playlistName,
                    onValueChange = {
                        playlistName = it
                        hasNameError = false
                    },
                    isError = hasNameError,
                    label = { Text("نام لیست پخش") },
                    placeholder = { Text("لیست تلویزیون من", color = Color.White.copy(alpha = 0.3f)) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = SophisticatedPrimary,
                        unfocusedBorderColor = Color.White.copy(alpha = 0.15f),
                        focusedLabelColor = SophisticatedPrimary,
                        unfocusedLabelColor = Color.White.copy(alpha = 0.6f),
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White
                    ),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth().testTag("playlist_name_input")
                )
                if (hasNameError) {
                    Text("لطفا یک نام برای لیست پخش انتخاب کنید", color = Color.Red, fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp))
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Selector Tabs (Web vs Paste)
                TabRow(
                    selectedTabIndex = selectedTab,
                    containerColor = DarkBackground,
                    indicator = { tabPositions ->
                        TabRowDefaults.Indicator(
                            color = SophisticatedPrimary,
                            modifier = Modifier.tabIndicatorOffset(tabPositions[selectedTab])
                        )
                    }
                ) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = {
                            selectedTab = 0
                            hasContentError = false
                        },
                        text = { Text("لینک اینترنتی", color = if (selectedTab == 0) SophisticatedPrimary else Color.White.copy(alpha = 0.6f)) }
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = {
                            selectedTab = 1
                            hasContentError = false
                        },
                        text = { Text("وارد کردن متن مستقیم", color = if (selectedTab == 1) SophisticatedPrimary else Color.White.copy(alpha = 0.6f)) }
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Input Content depending on tab
                if (selectedTab == 0) {
                    OutlinedTextField(
                        value = playlistUrl,
                        onValueChange = {
                            playlistUrl = it
                            hasContentError = false
                        },
                        isError = hasContentError,
                        label = { Text("آدرس مستقیم M3U (پیوند اینترنتی)") },
                        placeholder = { Text("http://example.com/live.m3u", color = Color.White.copy(alpha = 0.3f)) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = SophisticatedPrimary,
                            unfocusedBorderColor = Color.White.copy(alpha = 0.15f),
                            focusedLabelColor = SophisticatedPrimary,
                            unfocusedLabelColor = Color.White.copy(alpha = 0.6f),
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth().testTag("playlist_url_input")
                    )
                } else {
                    OutlinedTextField(
                        value = playlistText,
                        onValueChange = {
                            playlistText = it
                            hasContentError = false
                        },
                        isError = hasContentError,
                        label = { Text("محتوای متنی فایل M3U") },
                        placeholder = { Text("#EXTM3U\n#EXTINF:-1,Channel...\nhttp://...", color = Color.White.copy(alpha = 0.3f)) },
                        minLines = 4,
                        maxLines = 8,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = SophisticatedPrimary,
                            unfocusedBorderColor = Color.White.copy(alpha = 0.15f),
                            focusedLabelColor = SophisticatedPrimary,
                            unfocusedLabelColor = Color.White.copy(alpha = 0.6f),
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth().testTag("playlist_textarea_input")
                    )
                }
                
                if (hasContentError) {
                    Text(
                        text = if (selectedTab == 0) "لطفا آدرس معتبر m3u وارد کنید" else "محتوای m3u برای خواندن یافت نشد",
                        color = Color.Red,
                        fontSize = 11.sp,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
            }
        },
        confirmButton = {
            Button(
                colors = ButtonDefaults.buttonColors(containerColor = SophisticatedPrimary, contentColor = SophisticatedOnPrimary),
                onClick = {
                    if (playlistName.trim().isEmpty()) {
                        hasNameError = true
                        return@Button
                    }
                    if (selectedTab == 0) {
                        if (playlistUrl.trim().isEmpty()) {
                            hasContentError = true
                        } else {
                            onAddUrl(playlistName.trim(), playlistUrl.trim())
                        }
                    } else {
                        if (playlistText.trim().isEmpty()) {
                            hasContentError = true
                        } else {
                            onAddText(playlistName.trim(), playlistText.trim())
                        }
                    }
                },
                modifier = Modifier.testTag("submit_playlist_button")
            ) {
                Text("افزودن لیست", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(
                colors = ButtonDefaults.textButtonColors(contentColor = Color.White.copy(alpha = 0.6f)),
                onClick = onDismiss
            ) {
                Text("انصراف")
            }
        }
    )
}

// 2. Add standalone single live video stream dialog
@Composable
fun AddSingleStreamDialog(
    onDismiss: () -> Unit,
    onAdd: (name: String, url: String, logoUrl: String?) -> Unit
) {
    var channelName by remember { mutableStateOf("") }
    var channelUrl by remember { mutableStateOf("") }
    var logoUrl by remember { mutableStateOf("") }

    var hasNameError by remember { mutableStateOf(false) }
    var hasUrlError by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = DarkSurface,
        title = {
            Text(
                "افزودن شبکه پخش زنده انفرادی",
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
                modifier = Modifier.fillMaxWidth()
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedTextField(
                    value = channelName,
                    onValueChange = {
                        channelName = it
                        hasNameError = false
                    },
                    isError = hasNameError,
                    label = { Text("نام شبکه تلویزیونی") },
                    placeholder = { Text("ورزش زنده", color = Color.White.copy(alpha = 0.3f)) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = SophisticatedPrimary,
                        unfocusedBorderColor = Color.White.copy(alpha = 0.15f),
                        focusedLabelColor = SophisticatedPrimary,
                        unfocusedLabelColor = Color.White.copy(alpha = 0.6f),
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White
                    ),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth().testTag("single_channel_name")
                )
                if (hasNameError) {
                    Text("لطفا نامی برای شبکه مشخص کنید", color = Color.Red, fontSize = 11.sp)
                }

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = channelUrl,
                    onValueChange = {
                        channelUrl = it
                        hasUrlError = false
                    },
                    isError = hasUrlError,
                    label = { Text("پیوند پخش (Stream HLS / m3u8)") },
                    placeholder = { Text("http://example.com/channel.m3u8", color = Color.White.copy(alpha = 0.3f)) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = SophisticatedPrimary,
                        unfocusedBorderColor = Color.White.copy(alpha = 0.15f),
                        focusedLabelColor = SophisticatedPrimary,
                        unfocusedLabelColor = Color.White.copy(alpha = 0.6f),
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White
                    ),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth().testTag("single_channel_url")
                )
                if (hasUrlError) {
                    Text("آدرس پیوند پخش الزامی است", color = Color.Red, fontSize = 11.sp)
                }

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = logoUrl,
                    onValueChange = { logoUrl = it },
                    label = { Text("آدرس آیکون/لوگو (اختیاری)") },
                    placeholder = { Text("http://example.com/logo.png", color = Color.White.copy(alpha = 0.3f)) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = SophisticatedPrimary,
                        unfocusedBorderColor = Color.White.copy(alpha = 0.15f),
                        focusedLabelColor = SophisticatedPrimary,
                        unfocusedLabelColor = Color.White.copy(alpha = 0.6f),
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White
                    ),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                colors = ButtonDefaults.buttonColors(containerColor = SophisticatedPrimary, contentColor = SophisticatedOnPrimary),
                onClick = {
                    if (channelName.trim().isEmpty()) {
                        hasNameError = true
                        return@Button
                    }
                    if (channelUrl.trim().isEmpty()) {
                        hasUrlError = true
                        return@Button
                    }
                    onAdd(channelName.trim(), channelUrl.trim(), if (logoUrl.trim().isNotEmpty()) logoUrl.trim() else null)
                },
                modifier = Modifier.testTag("submit_single_channel_button")
            ) {
                Text("افزودن شبکه", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(
                colors = ButtonDefaults.textButtonColors(contentColor = Color.White.copy(alpha = 0.6f)),
                onClick = onDismiss
            ) {
                Text("انصراف")
            }
        }
    )
}

// Resilient Free Test streams for Iranian TV
fun getSampleM3uData(): String {
    return """
        #EXTM3U
        #EXTINF:-1 tvg-logo="https://image.irib.ir/pooya" group-title="سراسری",شبکه یک
        http://live.telewebion.com/atvs/tv1/index.m3u8
        #EXTINF:-1 tvg-logo="https://image.irib.ir/tv3" group-title="سراسری",شبکه سه
        http://live.telewebion.com/atvs/tv3/index.m3u8
        #EXTINF:-1 tvg-logo="https://image.irib.ir/nasim" group-title="سرگرمی",شبکه نسیم
        http://live.telewebion.com/atvs/nasim/index.m3u8
        #EXTINF:-1 tvg-logo="https://image.irib.ir/varzesh" group-title="ورزشی",شبکه ورزش
        http://live.telewebion.com/atvs/varzesh/index.m3u8
        #EXTINF:-1 tvg-logo="https://image.irib.ir/pooya" group-title="کودک",شبکه پویا
        http://live.telewebion.com/atvs/pooya/index.m3u8
    """.trimIndent()
}
