package com.example.data

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

class IptvRepository(private val dao: IptvDao) {
    val allPlaylists: Flow<List<M3uPlaylist>> = dao.getAllPlaylists()
    val allChannels: Flow<List<LiveChannel>> = dao.getAllChannels()

    fun getChannelsForPlaylist(playlistId: Long): Flow<List<LiveChannel>> {
        return dao.getChannelsForPlaylist(playlistId)
    }

    suspend fun addPlaylistFromUrl(name: String, url: String): Boolean = withContext(Dispatchers.IO) {
        try {
            val playlist = M3uPlaylist(name = name, url = url)
            val playlistId = dao.insertPlaylist(playlist)

            val channels = M3uParser.parseFromUrl(url, playlistId)
            if (channels.isNotEmpty()) {
                dao.insertChannels(channels)
                return@withContext true
            }
            return@withContext false
        } catch (e: Exception) {
            Log.e("IptvRepository", "Error adding playlist from URL", e)
            return@withContext false
        }
    }

    suspend fun addPlaylistFromText(name: String, text: String): Boolean = withContext(Dispatchers.IO) {
        try {
            val playlist = M3uPlaylist(name = name, url = "manual")
            val playlistId = dao.insertPlaylist(playlist)

            val channels = M3uParser.parseFromText(text, playlistId)
            if (channels.isNotEmpty()) {
                dao.insertChannels(channels)
                return@withContext true
            }
            return@withContext false
        } catch (e: Exception) {
            Log.e("IptvRepository", "Error adding playlist from text", e)
            return@withContext false
        }
    }

    suspend fun addSingleChannel(name: String, streamUrl: String, logoUrl: String? = null, group: String? = "شبکه‌های دستی"): Boolean = withContext(Dispatchers.IO) {
        try {
            // Check if our special playlist for custom channels exists
            val playlists = dao.getAllPlaylists().first()
            var customPlaylist = playlists.find { it.url == "manual_individual" }
            
            val playlistId = if (customPlaylist != null) {
                customPlaylist.id
            } else {
                val newPlaylist = M3uPlaylist(name = "لینک‌های منفرد", url = "manual_individual")
                dao.insertPlaylist(newPlaylist)
            }

            val channel = LiveChannel(
                playlistId = playlistId,
                name = name,
                logoUrl = logoUrl,
                streamUrl = streamUrl,
                groupTitle = group ?: "شبکه‌های دستی"
            )
            dao.insertChannels(listOf(channel))
            return@withContext true
        } catch (e: Exception) {
            Log.e("IptvRepository", "Error adding single channel", e)
            return@withContext false
        }
    }

    suspend fun deletePlaylist(playlistId: Long) = withContext(Dispatchers.IO) {
        dao.deletePlaylistById(playlistId)
    }

    suspend fun deleteChannel(channelId: Long) = withContext(Dispatchers.IO) {
        dao.deleteChannelById(channelId)
    }

    suspend fun toggleFavorite(channelId: Long, isFavorite: Boolean) = withContext(Dispatchers.IO) {
        dao.updateFavorite(channelId, isFavorite)
    }
}
