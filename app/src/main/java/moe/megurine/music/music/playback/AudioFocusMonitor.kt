package moe.megurine.music.music.playback
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import moe.megurine.music.music.store.MusicLibrary

object AudioFocusMonitor {
    private var audioManager: AudioManager? = null
    private val handler = Handler(Looper.getMainLooper())

    private var enabled = false
    private var playbackRequested = false
    private var focusPausePending = false
    private var resumeOnGain = false
    private var ducked = false
    private var focusRequest: AudioFocusRequest? = null
    private var generation = 0L

    private fun isFocusLoss(change: Int): Boolean =
        change == AudioManager.AUDIOFOCUS_LOSS ||
            change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT

    fun init(context: Context) {
        audioManager = context.applicationContext
            .getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        enabled = !MusicLibrary.settings.value.allowPlayWithOthers
    }

    fun setEnabled(value: Boolean) {
        if (enabled == value) return
        val wasEnabled = enabled
        enabled = value
        when {
            !value -> clearFocus()
            !wasEnabled && playbackRequested -> acquireFocus()
        }
    }

    fun onPlaybackIntentChanged(play: Boolean) {
        if (play) {
            playbackRequested = true
            focusPausePending = false
            resumeOnGain = false
            if (enabled) acquireFocus()
            return
        }
        if (focusPausePending) {
            focusPausePending = false
            return
        }
        playbackRequested = false
        resumeOnGain = false
        if (enabled) clearFocus()
    }

    private fun acquireFocus() {
        val am = audioManager ?: return
        if (focusRequest != null) return
        val myGeneration = ++generation
        val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            .setAcceptsDelayedFocusGain(true)
            .setWillPauseWhenDucked(true)
            .setOnAudioFocusChangeListener({ change ->
                if (!enabled || generation != myGeneration) return@setOnAudioFocusChangeListener
                when {
                    change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                        if (playbackRequested && !ducked) {
                            ducked = true
                            PlaybackController.duckVolume()
                        }
                    }
                    change == AudioManager.AUDIOFOCUS_GAIN -> {
                        if (ducked) {
                            ducked = false
                            PlaybackController.unduckVolume()
                        }
                        if (resumeOnGain) {
                            resumeOnGain = false
                            if (playbackRequested) PlaybackController.play()
                        }
                    }
                    isFocusLoss(change) && playbackRequested -> {
                        if (ducked) {
                            ducked = false
                            PlaybackController.unduckVolume()
                        }
                        focusPausePending = true
                        resumeOnGain = true
                        PlaybackController.pause()
                    }
                }
            }, handler)
            .build()
        focusRequest = request
        if (am.requestAudioFocus(request) == AudioManager.AUDIOFOCUS_REQUEST_FAILED) {
            clearFocus()
        }
    }

    private fun clearFocus() {
        generation++
        if (ducked) {
            ducked = false
            PlaybackController.unduckVolume()
        }
        focusRequest?.let { req ->
            runCatching { audioManager?.abandonAudioFocusRequest(req) }.let {}
        }
        focusRequest = null
    }
}
