package com.example.data

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.URL

object M3uParser {
    suspend fun parseFromUrl(urlStr: String, playlistId: Long): List<LiveChannel> = withContext(Dispatchers.IO) {
        val channels = mutableListOf<LiveChannel>()
        try {
            val url = URL(urlStr)
            val connection = url.openConnection()
            connection.connectTimeout = 15000
            connection.readTimeout = 20000
            val reader = BufferedReader(InputStreamReader(connection.getInputStream()))
            return@withContext parse(reader, playlistId)
        } catch (e: Exception) {
            Log.e("M3uParser", "Error downloading/parsing m3u from URL: ${e.message}", e)
        }
        return@withContext channels
    }

    fun parseFromText(text: String, playlistId: Long): List<LiveChannel> {
        val reader = BufferedReader(text.reader())
        return parse(reader, playlistId)
    }

    private fun parse(reader: BufferedReader, playlistId: Long): List<LiveChannel> {
        val channels = mutableListOf<LiveChannel>()
        var currentName = ""
        var currentLogo: String? = null
        var currentGroup: String? = null

        reader.useLines { lines ->
            lines.forEach { line ->
                val trimmed = line.trim()
                if (trimmed.startsWith("#EXTM3U")) {
                    // Global metadata can be extracted if needed
                } else if (trimmed.startsWith("#EXTINF:")) {
                    // Extract channel name
                    val commaIndex = trimmed.lastIndexOf(',')
                    currentName = if (commaIndex != -1) {
                        trimmed.substring(commaIndex + 1).trim()
                    } else {
                        ""
                    }

                    // Extract attributes
                    currentLogo = extractAttribute(trimmed, "tvg-logo") ?: extractAttribute(trimmed, "logo")
                    currentGroup = extractAttribute(trimmed, "group-title")
                } else if (trimmed.isNotEmpty() && !trimmed.startsWith("#")) {
                    // Streaming link
                    val finalName = if (currentName.isNotEmpty()) currentName else "شبکه " + (channels.size + 1)
                    channels.add(
                        LiveChannel(
                            playlistId = playlistId,
                            name = finalName,
                            logoUrl = currentLogo,
                            streamUrl = trimmed,
                            groupTitle = currentGroup ?: "سایر" // Default to Arabic/Persian Category name
                        )
                    )
                    // Reset
                    currentName = ""
                    currentLogo = null
                    currentGroup = null
                }
            }
        }
        return channels
    }

    private fun extractAttribute(line: String, attributeName: String): String? {
        val key = "$attributeName=\""
        val startIndex = line.indexOf(key)
        if (startIndex == -1) return null
        val valStart = startIndex + key.length
        val endIndex = line.indexOf('"', valStart)
        if (endIndex == -1) return null
        return line.substring(valStart, endIndex)
    }
}
