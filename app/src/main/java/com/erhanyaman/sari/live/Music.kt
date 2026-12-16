package com.erhanyaman.sari.live

import android.content.Intent
import android.net.Uri
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.erhanyaman.sari.SariApp
import com.erhanyaman.sari.data.Audius
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * ERO FM Müzik: Audius parcalarini uygulama icinde calar (kuyruk, onceki/sonraki), kilit ekrani ve bildirimden kontrol.
 * Ayrica DEDE'nin hikaye fonu icin ayri, kisik sesli (varsayilan %10) bir arka plan calar.
 */
class Music(private val app: SariApp) {
    data class State(val track: Audius.Track? = null, val playing: Boolean = false, val buffering: Boolean = false, val error: String = "", val queue: List<Audius.Track> = emptyList(), val index: Int = 0)

    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state
    private var queue: List<Audius.Track> = emptyList()

    val player: ExoPlayer by lazy {
        ExoPlayer.Builder(app).build().apply {
            setAudioAttributes(AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MUSIC).build(), true)
            setHandleAudioBecomingNoisy(true)
            addListener(object : Player.Listener {
                override fun onIsPlayingChanged(isPlaying: Boolean) = sync()
                override fun onPlaybackStateChanged(s: Int) = sync()
                override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) = sync()
                override fun onPlayerError(error: PlaybackException) {
                    val t = queue.getOrNull(currentMediaItemIndex)
                    _state.value = _state.value.copy(error = "\"${t?.title ?: "Parça"}\" oynatılamadı (sanatçı kaldırmış ya da sunucu yanıt vermiyor).")
                    if (hasNextMediaItem()) { seekToNextMediaItem(); prepare(); play() }
                }
            })
        }
    }

    private fun sync() {
        val p = player
        _state.value = _state.value.copy(track = queue.getOrNull(p.currentMediaItemIndex), playing = p.isPlaying, buffering = p.playbackState == Player.STATE_BUFFERING,
            queue = queue, index = p.currentMediaItemIndex, error = if (p.isPlaying) "" else _state.value.error)
    }

    private fun item(t: Audius.Track): MediaItem {
        val local = Audius.localFile(app, t)
        val uri = if (local.exists()) Uri.fromFile(local) else Uri.parse(t.streamUrl)
        return MediaItem.Builder().setMediaId(t.id).setUri(uri).setMediaMetadata(
            MediaMetadata.Builder().setTitle(t.title).setArtist(t.artist).setArtworkUri(t.art.takeIf { it.isNotBlank() }?.let { Uri.parse(it) }).build()).build()
    }

    /** Listeyi kuyruga koyup secilen parcadan calar. Calinamayan parcalar atlanir. */
    fun playList(list: List<Audius.Track>, start: Int = 0) {
        val ok = list.filter { it.streamable || Audius.localFile(app, it).exists() }
        if (ok.isEmpty()) { _state.value = _state.value.copy(error = "Bu parça Audius'ta çalınabilir değil."); return }
        val first = list.getOrNull(start)?.let { s -> ok.indexOfFirst { it.id == s.id } }?.takeIf { it >= 0 } ?: 0
        queue = ok
        app.radio.stop() // radyo ile ust uste binmesin
        player.setMediaItems(ok.map { item(it) }, first, 0L)
        player.prepare(); player.play()
        _state.value = _state.value.copy(error = "")
        runCatching { app.startService(Intent(app, MusicService::class.java)) }
        sync()
    }

    fun toggle() { if (player.isPlaying) player.pause() else player.play() }
    fun next() { if (player.hasNextMediaItem()) player.seekToNextMediaItem() }
    fun prev() { if (player.currentPosition > 4000 || !player.hasPreviousMediaItem()) player.seekTo(0) else player.seekToPreviousMediaItem() }
    fun stop() { player.stop(); player.clearMediaItems(); queue = emptyList(); _state.value = State() }
    var volume: Float
        get() = player.volume
        set(v) { player.volume = v.coerceIn(0f, 1f) }

    // ---- Hikaye fonu (ayri calar, varsayilan %10)
    private var bg: ExoPlayer? = null
    fun playBackground(t: Audius.Track, force: Boolean = false) {
        if (!app.settings.storyMusic && !force) return
        stopBackground()
        bg = ExoPlayer.Builder(app).build().apply {
            setAudioAttributes(AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MUSIC).build(), false)
            repeatMode = Player.REPEAT_MODE_ONE
            volume = app.settings.storyMusicVolume
            setMediaItem(item(t)); prepare(); play()
        }
    }
    /** Yoneticinin yukledigi fon muzigini (yerel dosya) kisik sesle, dongude calar. */
    fun playBackgroundFile(f: java.io.File): Boolean {
        if (!f.exists()) return false
        stopBackground()
        bg = ExoPlayer.Builder(app).build().apply {
            setAudioAttributes(AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MUSIC).build(), false)
            repeatMode = Player.REPEAT_MODE_ONE
            volume = app.settings.storyMusicVolume
            setMediaItem(androidx.media3.common.MediaItem.fromUri(android.net.Uri.fromFile(f))); prepare(); play()
        }
        fonPlaying.value = true
        return true
    }
    val backgroundPlaying get() = bg != null
    /** Fon calarken ana ekranda kisma cubugu gosterilir. */
    val fonPlaying = kotlinx.coroutines.flow.MutableStateFlow(false)
    fun backgroundVolume(v: Float) { bg?.volume = v }
    fun stopBackground() { bg?.let { runCatching { it.stop(); it.release() } }; bg = null; fonPlaying.value = false }
}

/** Arka planda calma ve kilit ekrani/bildirim kontrolleri (Android medya oturumu). */
class MusicService : MediaSessionService() {
    private var session: MediaSession? = null
    override fun onCreate() {
        super.onCreate()
        session = MediaSession.Builder(this, (application as SariApp).music.player).build()
    }
    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = session
    override fun onTaskRemoved(rootIntent: Intent?) {
        val p = session?.player
        if (p == null || !p.playWhenReady || p.mediaItemCount == 0) stopSelf()
    }
    override fun onDestroy() { session?.release(); session = null; super.onDestroy() }
}
