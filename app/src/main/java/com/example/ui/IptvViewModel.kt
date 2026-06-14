package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

class IptvViewModel(application: Application) : AndroidViewModel(application) {
    private val repository: IptvRepository
    
    val allPlaylists: StateFlow<List<M3uPlaylist>>
    val allChannels: StateFlow<List<LiveChannel>>

    val selectedPlaylistId = MutableStateFlow<Long?>(null)
    val selectedGroup = MutableStateFlow<String?>(null)
    val searchQuery = MutableStateFlow("")

    val currentPlayingChannel = MutableStateFlow<LiveChannel?>(null)
    
    // Status and progress flow
    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    init {
        val database = IptvDatabase.getDatabase(application)
        repository = IptvRepository(database.iptvDao())

        allPlaylists = repository.allPlaylists
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

        allChannels = repository.allChannels
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    }

    // Reactively filter channels based on Playlist ID
    private val channelsForSelectedPlaylist: Flow<List<LiveChannel>> = selectedPlaylistId
        .flatMapLatest { playlistId ->
            if (playlistId == null) {
                repository.allChannels
            } else {
                repository.getChannelsForPlaylist(playlistId)
            }
        }

    // Extract dynamic categories based on the current playlist's channels
    val categories: StateFlow<List<String>> = channelsForSelectedPlaylist
        .map { channels ->
            val groups = channels.map { it.groupTitle ?: "سایر" }.distinct().toMutableList()
            if (groups.contains("علاقه‌مندی‌ها")) {
                groups.remove("علاقه‌مندی‌ها")
            }
            // Add Favorites at the top if there are any favorites
            val hasFavorites = channels.any { it.isFavorite }
            
            val sortedGroups = groups.sorted().toMutableList()
            if (hasFavorites) {
                sortedGroups.add(0, "علاقه‌مندی‌ها") // Put favorites category first
            }
            sortedGroups
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Reactively filter channels based on search, playlist, and category/group selection
    val filteredChannels: StateFlow<List<LiveChannel>> = combine(
        channelsForSelectedPlaylist,
        selectedGroup,
        searchQuery
    ) { channels, group, query ->
        var list = channels

        // Filter by favorites or group
        if (group == "علاقه‌مندی‌ها") {
            list = list.filter { it.isFavorite }
        } else if (!group.isNullOrEmpty()) {
            list = list.filter { (it.groupTitle ?: "سایر") == group }
        }

        // Filter by search query (Farsi / English friendly)
        if (query.isNotEmpty()) {
            list = list.filter { it.name.contains(query, ignoreCase = true) }
        }

        list
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    fun addPlaylistFromUrl(name: String, url: String) {
        viewModelScope.launch {
            _isLoading.value = true
            _statusMessage.value = "در حال بارگذاری و تحلیل لیست پخش..." // Loading and parsing playlist in Persian
            val success = repository.addPlaylistFromUrl(name, url)
            _isLoading.value = false
            if (success) {
                _statusMessage.value = "لیست پخش با موفقیت اضافه شد" // Successfully added
            } else {
                _statusMessage.value = "خطا در افزودن یا خواندن لیست پخش. لطفا آدرس را بررسی کنید." // Error
            }
        }
    }

    fun addPlaylistFromText(name: String, m3uText: String) {
        viewModelScope.launch {
            _isLoading.value = true
            _statusMessage.value = "در حال پردازش متن لیست پخش..."
            val success = repository.addPlaylistFromText(name, m3uText)
            _isLoading.value = false
            if (success) {
                _statusMessage.value = "لیست پخش با موفقیت اضافه شد"
            } else {
                _statusMessage.value = "خطا در تحلیل متن لیست پخش. ساختار m3u نامعتبر است."
            }
        }
    }

    fun addSingleChannel(name: String, url: String, logoUrl: String? = null) {
        viewModelScope.launch {
            _isLoading.value = true
            val success = repository.addSingleChannel(name, url, logoUrl)
            _isLoading.value = false
            if (success) {
                _statusMessage.value = "شبکه با موفقیت افزوده شد"
            } else {
                _statusMessage.value = "خطا در افزودن شبکه."
            }
        }
    }

    fun deletePlaylist(playlistId: Long) {
        viewModelScope.launch {
            // If the current playing channel belongs to deleted playlist, stop it
            val playing = currentPlayingChannel.value
            if (playing != null && playing.playlistId == playlistId) {
                currentPlayingChannel.value = null
            }
            
            repository.deletePlaylist(playlistId)
            
            // Adjust states
            if (selectedPlaylistId.value == playlistId) {
                selectedPlaylistId.value = null
                selectedGroup.value = null
            }
            _statusMessage.value = "لیست پخش حذف شد"
        }
    }

    fun deleteChannel(channelId: Long) {
        viewModelScope.launch {
            val playing = currentPlayingChannel.value
            if (playing != null && playing.id == channelId) {
                currentPlayingChannel.value = null
            }
            repository.deleteChannel(channelId)
            _statusMessage.value = "شبکه حذف شد"
        }
    }

    fun toggleFavorite(channelId: Long, isFavorite: Boolean) {
        viewModelScope.launch {
            repository.toggleFavorite(channelId, isFavorite)
            // Update playing channel ref if it's the one favorited to keep state in sync
            val playing = currentPlayingChannel.value
            if (playing != null && playing.id == channelId) {
                currentPlayingChannel.value = playing.copy(isFavorite = isFavorite)
            }
        }
    }

    fun playChannel(channel: LiveChannel?) {
        currentPlayingChannel.value = channel
    }

    fun playNextChannel() {
        val current = currentPlayingChannel.value ?: return
        val currentList = filteredChannels.value
        val index = currentList.indexOfFirst { it.id == current.id }
        if (index != -1 && index < currentList.size -1) {
            playChannel(currentList[index + 1])
        } else if (currentList.isNotEmpty()) {
            playChannel(currentList.first()) // wrap around
        }
    }

    fun playPreviousChannel() {
        val current = currentPlayingChannel.value ?: return
        val currentList = filteredChannels.value
        val index = currentList.indexOfFirst { it.id == current.id }
        if (index != -1 && index > 0) {
            playChannel(currentList[index - 1])
        } else if (currentList.isNotEmpty()) {
            playChannel(currentList.last()) // wrap around
        }
    }
}
