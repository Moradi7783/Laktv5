package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.IptvHomeScreen
import com.example.ui.IptvPlayerScreen
import com.example.ui.IptvViewModel
import com.example.ui.theme.MyApplicationTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MyApplicationTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    val viewModel: IptvViewModel = viewModel()
                    val playingChannel by viewModel.currentPlayingChannel.collectAsState()

                    if (playingChannel != null) {
                        IptvPlayerScreen(
                            channel = playingChannel!!,
                            onBack = { viewModel.playChannel(null) },
                            onNextChannel = { viewModel.playNextChannel() },
                            onPrevChannel = { viewModel.playPreviousChannel() },
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        IptvHomeScreen(
                            viewModel = viewModel,
                            onChannelSelected = { channel ->
                                viewModel.playChannel(channel)
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }
        }
    }
}
