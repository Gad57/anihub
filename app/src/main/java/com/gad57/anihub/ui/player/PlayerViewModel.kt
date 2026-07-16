package com.gad57.anihub.ui.player

import androidx.lifecycle.ViewModel
import com.gad57.anihub.data.remote.parser.Episode

class PlayerViewModel : ViewModel() {
    var episodesList: List<Episode> = emptyList()
    var currentEpisodeIndex: Int = 0
    var currentPosition: Long = 0L
    var playWhenReady: Boolean = true
}