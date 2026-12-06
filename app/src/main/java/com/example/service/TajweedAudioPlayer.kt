package com.example.service

import android.media.AudioAttributes
import android.media.MediaPlayer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class TajweedAudioPlayer private constructor() {
    private var mediaPlayer: MediaPlayer? = null
    private val _playingSnippet = MutableStateFlow<String?>(null)
    val playingSnippet: StateFlow<String?> = _playingSnippet.asStateFlow()

    companion object {
        @Volatile
        private var INSTANCE: TajweedAudioPlayer? = null

        fun getInstance(): TajweedAudioPlayer {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: TajweedAudioPlayer().also { INSTANCE = it }
            }
        }
    }

    fun playSnippet(snippetId: String, audioUrl: String) {
        if (_playingSnippet.value == snippetId) {
            stop()
            return
        }
        stop()
        try {
            _playingSnippet.value = snippetId
            mediaPlayer = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .build()
                )
                setDataSource(audioUrl)
                setOnPreparedListener { it.start() }
                setOnCompletionListener {
                    _playingSnippet.value = null
                }
                setOnErrorListener { _, _, _ ->
                    _playingSnippet.value = null
                    false
                }
                prepareAsync()
            }
        } catch (e: Exception) {
            _playingSnippet.value = null
        }
    }

    fun stop() {
        try {
            mediaPlayer?.let {
                if (it.isPlaying) it.stop()
                it.release()
            }
        } catch (_: Exception) {}
        mediaPlayer = null
        _playingSnippet.value = null
    }
}
