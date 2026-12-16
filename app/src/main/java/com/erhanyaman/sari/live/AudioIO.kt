package com.erhanyaman.sari.live

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.media.audiofx.AcousticEchoCanceler
import android.media.audiofx.AutomaticGainControl
import android.media.audiofx.NoiseSuppressor
import java.util.concurrent.LinkedBlockingQueue
import kotlin.math.sqrt

/** Mikrofon: 16 kHz, 16-bit, mono PCM; yanki/gurultu bastirma acik. Her 100 ms'lik parca callback'e gider. */
class Mic(private val onChunk: (ByteArray, Int, Float) -> Unit) {
    /** Yazilim kazanci (mikrofon hassasiyeti). Yumusak kirpma ile bozulmadan yukseltir. */
    @Volatile var gain = 1.8f
    /** true: yanki giderici iletisim kaynagi (kulakliksiz cift yonlu konusma icin). */
    @Volatile var useCommunication = true
    /** Arka plan gurultusu tabani (otomatik olculur); altindaki sesler bastirilir, konusma net kalir. */
    @Volatile private var noiseFloor = 0.01f
    @Volatile var noiseGate = true

    private fun attenuate(b: ByteArray, n: Int, k: Float) {
        var i = 0
        while (i + 1 < n) {
            val v = (((b[i + 1].toInt() shl 8) or (b[i].toInt() and 0xFF)).toShort() * k).toInt()
            b[i] = (v and 0xFF).toByte(); b[i + 1] = ((v shr 8) and 0xFF).toByte(); i += 2
        }
    }

    private fun amplify(b: ByteArray, n: Int, g: Float) {
        var i = 0
        while (i + 1 < n) {
            val v = ((b[i + 1].toInt() shl 8) or (b[i].toInt() and 0xFF)).toShort().toFloat() / 32768f
            val x = v * g
            val y = if (x > 0.7f) 0.7f + 0.3f * kotlin.math.tanh((x - 0.7f) / 0.3f) else if (x < -0.7f) -0.7f + 0.3f * kotlin.math.tanh((x + 0.7f) / 0.3f) else x
            val o = (y * 32767f).toInt().coerceIn(-32768, 32767)
            b[i] = (o and 0xFF).toByte(); b[i + 1] = ((o shr 8) and 0xFF).toByte()
            i += 2
        }
    }

    private var rec: AudioRecord? = null
    private var thread: Thread? = null
    @Volatile private var running = false
    private val effects = ArrayList<android.media.audiofx.AudioEffect>()

    @SuppressLint("MissingPermission")
    fun start(): Boolean {
        if (running) return true
        val rate = 16000
        val min = AudioRecord.getMinBufferSize(rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        val r = try {
            // VOICE_RECOGNITION: konusma tanima icin ayarli, daha hassas kaynak (hoparlorde yankiyi yari-cift yonlu calisma onler)
            AudioRecord(if (useCommunication) MediaRecorder.AudioSource.VOICE_COMMUNICATION else MediaRecorder.AudioSource.VOICE_RECOGNITION, rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, maxOf(min, 6400) * 2)
        } catch (e: Exception) { return false }
        if (r.state != AudioRecord.STATE_INITIALIZED) { r.release(); return false }
        val sid = r.audioSessionId
        if (AcousticEchoCanceler.isAvailable()) AcousticEchoCanceler.create(sid)?.let { it.enabled = true; effects += it }
        // Ek gurultu bastirici/otomatik kazanc yalnizca gurultu filtresi acikken: ust uste isleme sesi bozup tanimayi zorlastiriyordu
        if (noiseGate && NoiseSuppressor.isAvailable()) NoiseSuppressor.create(sid)?.let { it.enabled = true; effects += it }
        if (noiseGate && AutomaticGainControl.isAvailable()) AutomaticGainControl.create(sid)?.let { it.enabled = true; effects += it }
        rec = r
        running = true
        r.startRecording()
        thread = Thread({
            val buf = ByteArray(2048) // 1024 ornek = 64 ms (PC surumuyle ayni parca boyu)
            while (running) {
                val n = r.read(buf, 0, buf.size)
                if (n > 0) {
                    if (gain != 1f) amplify(buf, n, gain)
                    var level = rms(buf, n)
                    // Gurultu tabani: sessiz anlarda yavasca ogrenilir, konusmada hizla yukselmez
                    noiseFloor = if (level < noiseFloor) noiseFloor * 0.9f + level * 0.1f else noiseFloor * 0.999f + level * 0.001f
                    if (noiseGate && level < noiseFloor * 1.4f + 0.002f) { attenuate(buf, n, 0.5f); level *= 0.5f }
                    onChunk(buf, n, level)
                }
            }
        }, "erhanai-mic").apply { start() }
        return true
    }

    fun stop() {
        running = false
        thread?.join(300)
        thread = null
        rec?.let { runCatching { it.stop() }; it.release() }
        rec = null
        effects.forEach { runCatching { it.release() } }
        effects.clear()
    }

    companion object {
        fun rms(buf: ByteArray, n: Int): Float {
            var sum = 0.0
            var i = 0
            while (i + 1 < n) {
                val s = ((buf[i + 1].toInt() shl 8) or (buf[i].toInt() and 0xFF)).toShort().toInt()
                sum += s * s.toDouble()
                i += 2
            }
            val r = sqrt(sum / maxOf(1, n / 2)) / 32768.0
            return (r * 4).coerceIn(0.0, 1.0).toFloat()
        }
    }
}

/** Hoparlor: 24 kHz PCM. Kuyruktan oynatir, kesintide (barge-in) aninda temizlenir. */
class Player(private val onLevel: (Float) -> Unit, private val onIdle: () -> Unit) {
    private val rate = 24000
    private val queue = LinkedBlockingQueue<ByteArray>()
    private var track: AudioTrack? = null
    private var thread: Thread? = null
    @Volatile private var running = false
    @Volatile var playing = false
        private set
    @Volatile private var generation = 0
    var volume: Float = 1f
        set(v) { field = v; track?.setVolume(v) }
    private var pitch = 1f
    private var speed = 1f

    /** Karakterin ses perdesi ve hizi (or. DEDE daha kalin/yavas, YARAMAZ cocuk daha ince). */
    fun setVoiceParams(pitch: Float, speed: Float) {
        this.pitch = pitch.coerceIn(0.6f, 1.8f); this.speed = speed.coerceIn(0.7f, 1.4f)
        track?.let { applyParams(it) }
    }

    private fun applyParams(t: AudioTrack) {
        runCatching { t.playbackParams = android.media.PlaybackParams().setPitch(pitch).setSpeed(speed) }
    }

    fun start() {
        if (running) return
        val min = AudioTrack.getMinBufferSize(rate, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT)
        val t = AudioTrack.Builder()
            .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANT).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
            .setAudioFormat(AudioFormat.Builder().setSampleRate(rate).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
            .setBufferSizeInBytes(maxOf(min, rate / 5 * 2))
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()
        t.setVolume(volume)
        applyParams(t)
        t.play()
        track = t
        running = true
        thread = Thread({
            while (running) {
                val chunk = queue.poll(150, java.util.concurrent.TimeUnit.MILLISECONDS)
                if (chunk == null) {
                    if (playing) { playing = false; onLevel(0f); onIdle() }
                    continue
                }
                if (chunk.isEmpty()) {
                    val ps = paramQ.poll() ?: continue
                    var waited = 0
                    while (running && written - (t.playbackHeadPosition.toLong() and 0xFFFFFFFFL) > 0 && waited < 700) { Thread.sleep(20); waited += 20 }
                    pitch = ps.first.coerceIn(0.6f, 1.8f); speed = ps.second.coerceIn(0.7f, 1.4f); applyParams(t)
                    continue
                }
                val g = generation
                playing = true
                lastAudioAt = System.currentTimeMillis()
                onLevel(Mic.rms(chunk, chunk.size))
                var off = 0
                while (off < chunk.size && running && g == generation) {
                    val w = t.write(chunk, off, minOf(2400, chunk.size - off))
                    if (w <= 0) break
                    off += w; written += w / 2
                }
            }
        }, "erhanai-player").apply { start() }
    }

    fun enqueue(pcm: ByteArray) { if (running) queue.offer(pcm) }

    private val paramQ = java.util.concurrent.ConcurrentLinkedQueue<Pair<Float, Float>>()
    private val MARK = ByteArray(0)
    @Volatile private var written = 0L

    /** Ses perdesi/hizi degisimini konusma sirasina ekler: onceki cumle bittikten sonra uygulanir. */
    fun enqueueParams(pitch: Float, speed: Float) {
        if (!running) { setVoiceParams(pitch, speed); return }
        paramQ.add(pitch to speed); queue.offer(MARK)
    }

    /** Kullanici araya girdi: bekleyen sesi at, calani kes. */
    fun flush() {
        generation++
        queue.clear()
        paramQ.toList().lastOrNull()?.let { pitch = it.first.coerceIn(0.6f, 1.8f); speed = it.second.coerceIn(0.7f, 1.4f); track?.let { t -> applyParams(t) } }
        paramQ.clear(); written = 0
        track?.let { runCatching { it.pause(); it.flush(); it.play() } }
        if (playing) { playing = false; onLevel(0f); onIdle() }
    }

    val pending: Boolean get() = queue.isNotEmpty()
    @Volatile var lastAudioAt = 0L
    /** Hoparlorden ses cikiyor mu (tampondaki son parca dahil ~0.8 sn kuyruk). */
    val audible: Boolean get() = playing || pending || System.currentTimeMillis() - lastAudioAt < 800

    fun stop() {
        running = false
        queue.clear()
        thread?.join(300)
        thread = null
        track?.let { runCatching { it.stop() }; it.release() }
        track = null
        playing = false
    }
}

object AudioRoute {
    /** Kulaklik (kablolu/Bluetooth) varsa asistan konusurken de mikrofon acik kalir (araya girme mumkun). */
    fun headsetConnected(ctx: Context): Boolean {
        val am = ctx.getSystemService(AudioManager::class.java)
        return am.getDevices(AudioManager.GET_DEVICES_OUTPUTS).any {
            it.type in setOf(
                AudioDeviceInfo.TYPE_WIRED_HEADSET, AudioDeviceInfo.TYPE_WIRED_HEADPHONES, AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
                AudioDeviceInfo.TYPE_BLUETOOTH_SCO, AudioDeviceInfo.TYPE_USB_HEADSET,
            ) || (android.os.Build.VERSION.SDK_INT >= 31 && it.type == AudioDeviceInfo.TYPE_BLE_HEADSET)
        }
    }
}
