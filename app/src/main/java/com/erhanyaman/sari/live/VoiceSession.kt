package com.erhanyaman.sari.live

import android.content.Intent
import androidx.core.content.ContextCompat
import com.erhanyaman.sari.SariApp
import com.erhanyaman.sari.command.TurkishText
import com.erhanyaman.sari.memory.ChatMessage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.Request
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class LiveState(val label: String) {
    OFF("KAPALI"), CONNECTING("BAĞLANIYOR"), LISTENING("DİNLİYOR"), THINKING("DÜŞÜNÜYOR"), SPEAKING("KONUŞUYOR"), ERROR("HATA")
}

data class Line(val user: Boolean, val text: String, val id: Long = System.nanoTime())

/**
 * Surekli dinleyen dogal sesli konusma: Gemini Live (native audio) + mikrofon + hoparlor.
 * Konusmanin bittigini sunucu algilar (VAD), bas-konus YOKTUR. Kullanici araya girince asistan susar.
 */
class VoiceSession(private val app: SariApp) {
    private val _state = MutableStateFlow(LiveState.OFF)
    val state: StateFlow<LiveState> = _state
    private val _level = MutableStateFlow(0f)
    val level: StateFlow<Float> = _level
    private val _lines = MutableStateFlow<List<Line>>(emptyList())
    val lines: StateFlow<List<Line>> = _lines
    private val _error = MutableStateFlow("")
    val error: StateFlow<String> = _error
    /** Gercek (dinleyen) oturum acik mi? Tek seferlik tanitim/karsilama sayilmaz. */
    val active: Boolean get() = wanted && introChip == null

    /** Karakter takma animasyonu icin: (eski, yeni). UI animasyonu bitirince null yapar. */
    val transition = MutableStateFlow<Pair<Chip, Chip>?>(null)
    private var handoff: String? = null
    private var introChip: Chip? = null
    private var oneShotPrompt: String? = null
    private var oneShotMsg: String = "Kendini tanıt."
    private var greetOnConnect = false
    /** Acilista ilk oturum "EROAİ hazir" diye selamlar. */
    var welcomeOnConnect = false
    private var vadEnabled = true
    val introPlaying: Boolean get() = introChip != null

    /** Mikrofon (gercekten kayit) ve asistan sesi birbirinden bagimsiz. */
    private val _micOn = MutableStateFlow(true)
    val micOn: StateFlow<Boolean> = _micOn
    private val _soundOn = MutableStateFlow(true)
    val soundOn: StateFlow<Boolean> = _soundOn
    @Volatile private var discardTurn = false
    private var relay: com.erhanyaman.sari.ai.TextAI.Provider? = null

    fun setMic(on: Boolean) {
        _micOn.value = on
        if (!on) { mic.stop(); _level.value = 0f }
        else if (wanted && client.setupDone && introChip == null) mic.start()
        app.sfx.tick()
        LiveService.update(app)
    }

    fun setSound(on: Boolean) {
        _soundOn.value = on
        player.volume = if (on) 1f else 0f
        app.sfx.tick()
    }

    /** Konusmayi durdur: calan sesi keser, bu turun geri kalanini atar; oturum ve mikrofon acik kalir. */
    fun stopSpeaking() {
        narrating = false
        player.flush()
        held.clear()
        discardTurn = true
        commitAssistant()
        if (wanted) setState(LiveState.LISTENING)
    }

    @Volatile private var wanted = false
    private var resumeHandle: String? = null
    private var retries = 0
    private var reconnectJob: Job? = null
    private var thinkJob: Job? = null
    private var searchEnabled = true
    private var modelFallbackTried = false
    private var currentModel = ""

    private val userBuf = StringBuilder()
    private val asstBuf = StringBuilder()
    private var lastReplyEnd = 0L
    @Volatile private var speakerMute = false
    /** Uzun anlatim (hikaye/masal/ders): anlatirken mikrofon sesi gonderilmez, parca bitince otomatik devam edilir. */
    @Volatile private var narrating = false
    private var switchAsked = false
    @Volatile var mediaTouchedAt = 0L
    private val audioManager by lazy { app.getSystemService(android.media.AudioManager::class.java) }
    private var focusReq: android.media.AudioFocusRequest? = null

    /** Baska bir uygulama muzik/video caliyor mu (asistanin kendi sesi ve ortam sesi haric)? */
    /** Baska bir uygulamada muzik/video caliyor mu (EROAİ'nin kendi fon, radyo ve muzigi sayilmaz). */
    fun externalMediaPlaying(): Boolean = runCatching {
        // Yalnizca GERCEKTEN calan (state:started) medya oynaticilari sayilir; duraklatilmis/bosta bekleyenler (arka plandaki YouTube vb.) sayilmaz.
        // Durum okunamazsa medya caliyor sayilmaz: aksi halde cevap yazilir ama sesi calinmaz.
        val all = audioManager.activePlaybackConfigurations.count {
            val u = it.audioAttributes.usage
            (u == android.media.AudioAttributes.USAGE_MEDIA || u == android.media.AudioAttributes.USAGE_GAME) && it.toString().contains("state:started")
        }
        val own = (if (app.music.backgroundPlaying) 1 else 0) + (if (app.radio.state.value.playing) 1 else 0) + (if (app.music.state.value.playing) 1 else 0)
        all > own
    }.getOrDefault(false)

    /** Asistan konusurken calan muzigi kis (bitince geri acilir). */
    private fun duckOthers(on: Boolean) {
        runCatching {
            if (on && focusReq == null) {
                val r = android.media.AudioFocusRequest.Builder(android.media.AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                    .setAudioAttributes(android.media.AudioAttributes.Builder().setUsage(android.media.AudioAttributes.USAGE_UNKNOWN).setContentType(android.media.AudioAttributes.CONTENT_TYPE_SPEECH).build()).build()
                audioManager.requestAudioFocus(r); focusReq = r
            } else if (!on) focusReq?.let { audioManager.abandonAudioFocusRequest(it); focusReq = null }
        }
    }
    private var continuations = 0
    private var resumeNarration = false

    // Yalniz adini duyunca cevap ver: karar verilene kadar ses bekletilir
    private val held = ArrayList<ByteArray>()
    private var gate: Boolean? = null // null: karar yok, true: oynat, false: bu turu sustur
    private var heldSince = 0L

    private val client = LiveClient(app.http.newBuilder().readTimeout(0, java.util.concurrent.TimeUnit.SECONDS).pingInterval(15, java.util.concurrent.TimeUnit.SECONDS).build(), object : LiveClient.Listener {
        override fun onEvents(events: List<LiveProtocol.Event>) { app.scope.launch { events.forEach { handle(it) } } }
        override fun onClosed(code: Int, reason: String, wasSetup: Boolean) { app.scope.launch { closed(code, reason, wasSetup) } }
    })

    // Soz kesme: asistan konusurken kullanici yuksek sesle konusursa asistan susar ve dinlemeye gecer
    @Volatile private var bargeCount = 0
    @Volatile private var bargeOpenUntil = 0L
    private val bargeBuf = java.util.ArrayDeque<ByteArray>()
    private val mic = Mic { buf, n, rms ->
        if (!client.setupDone) return@Mic
        // Yari-cift yonlu: asistan hoparlorden konusurken (ve hemen ardindaki yanki kuyrugunda) mikrofon gonderilmez
        var muted = System.currentTimeMillis() > bargeOpenUntil && (((speakerMute || narrating) && player.audible) || (narrating && speakerMute) || app.clips.busy ||
            (storyJob != null && storyTurn?.isCompleted == false))
        if (muted && !narrating && storyJob == null && !app.clips.busy && speakerMute && player.audible) {
            if (rms > 0.35f) { bargeCount++; bargeBuf.addLast(buf.copyOf(n)); while (bargeBuf.size > 8) bargeBuf.removeFirst() } else { bargeCount = 0; bargeBuf.clear() }
            if (bargeCount >= 4) {
                bargeCount = 0
                bargeOpenUntil = System.currentTimeMillis() + 2500
                val pre = bargeBuf.toList(); bargeBuf.clear()
                app.scope.launch { player.flush(); held.clear(); setState(LiveState.LISTENING) }
                pre.dropLast(1).forEach { client.send(LiveProtocol.audio(it, it.size)) }
                muted = false
            }
        } else if (!muted) { bargeCount = 0; bargeBuf.clear() }
        _level.value = if (muted) _level.value else maxOf(rms, _level.value * 0.6f)
        if (!muted) client.send(LiveProtocol.audio(buf, n))
    }

    private val player = Player(onLevel = { l -> _level.value = l }, onIdle = {
        app.scope.launch {
            if (_state.value == LiveState.SPEAKING) setState(LiveState.LISTENING)
            duckOthers(false)
        }
    })

    private fun setState(s: LiveState) {
        _state.value = s
        app.sfx.thinking(s == LiveState.THINKING || s == LiveState.CONNECTING, app.chips.active.value)
        app.sfx.hum(s == LiveState.LISTENING, app.chips.active.value)
        LiveService.update(app)
    }

    // ------------------------------------------------------------------ baslat / durdur
    fun start() {
        if (introChip != null) stop(sound = false) // karsilama/tanitim caliyorsa kes, gercek oturumu ac
        if (wanted && client.isOpen) return
        val chip = app.chips.active.value
        if (!app.canUse(chip)) {
            _error.value = "${chip.name} Premium üyelik gerektiriyor. Ücretsiz karakterler: ERHAN, LİNA, DEDE."
            setState(LiveState.ERROR); return
        }
        app.scope.launch { runCatching { com.erhanyaman.sari.data.Sounds.sync(app) } } // yoneticinin yeni yukledigi sesler hemen insin
        startInternal()
    }

    /** Premium karakterin tanitimini dinlet (uyelik gerekmez): kendini tanitir, sonra oturum kapanir. */
    fun startIntro(chip: Chip) = oneShot(chip, null, "Kendini tanıt.")
    /** Ses tonu onizleme: secilen karakter kendi sesiyle tek kisa cumle soyler (acik konusmada aninda uygulanir). */
    fun previewVoice(chip: Chip) {
        if (active && client.setupDone && currentChip().id == chip.id) {
            player.setVoiceParams(chip.pitch * app.settings.voicePitchAdj * app.settings.chipPitch(chip.id), chip.speed * app.settings.voiceSpeedAdj * app.settings.chipSpeed(chip.id))
            app.scope.launch { client.send(LiveProtocol.text("[Sistem: Ses denemesi: kendi tarzınla tek kısa cümle söyle.]")) }
        } else oneShot(chip, null, "Ses denemesi: kendi tarzınla tek kısa cümle söyle.")
    }

    /** Tek seferlik konusma (tanitim, karsilama, duyuru): mikrofon acilmaz, konusma bitince kapanir. */
    fun oneShot(chip: Chip, system: String?, message: String) {
        if (app.gemini.apiKey == null) return
        if (wanted) stop(sound = false)
        introChip = chip
        oneShotPrompt = system
        oneShotMsg = message
        startInternal()
    }

    /** Karakter degisince (konusma kapaliyken) yeni karakter kendi sesiyle kisa bir karsilama yapar. */
    fun greet(chip: Chip) {
        if (!app.settings.greetOnSwitch || !_soundOn.value) return
        val p = com.erhanyaman.sari.data.Personal.address(app, chip.id)
        oneShot(chip, "Adın ${chip.name} (${chip.title}). Kişiliğin: ${chip.persona}\nŞimdi kullanıcı seni yeni taktı. Onu kendi tarzında, Türkçe, tek kısa ve sıcak cümleyle selamla (ona \"$p\" diye hitap et) ve ne konuda yardım edebileceğini söyle. Başka bir şey söyleme.", "Selamla.")
    }

    /** Acilista EROAİ kendini sesli tanitir. */
    fun welcome() {
        if (wanted || !_soundOn.value || app.gemini.apiKey == null) return
        val erhan = app.chips.byId("erhan") ?: return
        val p = com.erhanyaman.sari.data.Personal.address(app, "erhan")
        oneShot(erhan, "Sen EROAİ'sin (\"Ero-ey-ay\" diye okunur); ERHAN YAMAN'ın tasarladığı kişisel yapay zekâ asistanı. Doğal, sıcak bir erkek sesiyle Türkçe, tek kısa cümleyle \"Eroeyay hazır\" de ve kullanıcıyı \"$p\" diye selamla. Başka bir şey söyleme.", "Açılış selamı.")
    }

    /** Konusma sirasinda ses rengi (hikayede kral/cocuk, DELİ'nin kafasina gore): karakterin kendi sesi uzerine carpan. */
    @Volatile var voiceStyle = "normal"
    fun setVoiceStyle(style: String): Boolean {
        val m = Universe.VOICE_STYLES[style] ?: return false
        voiceStyle = style
        val c = app.chips.active.value
        player.enqueueParams(c.pitch * app.settings.voicePitchAdj * app.settings.chipPitch(c.id) * m.first, c.speed * app.settings.voiceSpeedAdj * app.settings.chipSpeed(c.id) * m.second)
        return true
    }

    /** DELİ ses efekti: konusma kuyruguna eklenir (konusmayi kesmez, cakismaz). Oturum yoksa ayri calar. */
    private var cueScanned = 0
    private var lastCueAt = 0L
    private val recentCues = ArrayDeque<String>()

    /** DAYI (ve DELİ) konusurken metindeki kahkaha/aglama/laf sokma ipucunda duyguya uygun sesi kendiliginden calar. */
    private fun cueCheck() {
        val c = app.chips.active.value
        if (c.id != "dayi" || !app.settings.deliSfx || storyJob != null) return
        if (asstBuf.length < cueScanned) cueScanned = 0
        val from = maxOf(0, cueScanned - 12)
        val seg = asstBuf.substring(from)
        cueScanned = asstBuf.length
        val now = System.currentTimeMillis()
        if (now - lastCueAt < 9000 || app.clips.busy) return
        val cue = Cues.find(seg) ?: return
        val own = com.erhanyaman.sari.data.Sounds.forChip(app, c.id)
        val item = Cues.pick(cue, own, { it.mood }, { it.label }, recentCues.toSet(), { it.id })
        val played = if (item != null) app.clips.playFile(com.erhanyaman.sari.data.Sounds.local(app, item), volume = 0.9f)
            else cue.synth.isNotBlank() && playEffect(cue.synth)
        if (played) {
            lastCueAt = now
            item?.let { recentCues.addLast(it.id); while (recentCues.size > 3) recentCues.removeFirst() }
            app.logger.log("canli", "Duygu efekti: ${item?.label ?: cue.synth}")
        }
    }

    fun playEffect(kind: String): Boolean {
        val pcm = DeliSfx.pcm(kind) ?: return false
        effect.value = kind to System.currentTimeMillis()
        if (active && client.setupDone) { var off = 0; while (off < pcm.size) { val n = minOf(4800, pcm.size - off); player.enqueue(pcm.copyOfRange(off, off + n)); off += n } }
        else app.sfx.playPcm24(pcm)
        return true
    }
    /** Ekran efektleri icin son calan efekt. */
    val effect = MutableStateFlow<Pair<String, Long>?>(null)

    /** Acik oturumda kullaniciya duyuru okut (guncelleme, yonetici mesaji). */
    fun sayNotice(text: String) {
        if (!active || !client.setupDone) return
        val clean = com.erhanyaman.sari.phone.Emoji.strip(text).replace("EROAİ", "Eroeyay")
        app.scope.launch { client.send(LiveProtocol.text("[Sistem: Kullanıcıya şu duyuruyu kendi tarzınla kısaca ilet: $clean]")) }
    }

    /** ERHAN'in sesiyle kisa duyuru (or. guncelleme). */
    fun announce(text: String) {
        if (wanted || !_soundOn.value) return
        val erhan = app.chips.byId("erhan") ?: return
        oneShot(erhan, "Sen ERHAN'sın: samimi, doğal bir erkek asistan. Aşağıdaki duyuruyu kullanıcıya kendi sesinle, kısa ve samimi bir şekilde Türkçe söyle; ekleme yapma.\nDUYURU: ${text.replace("EROAİ", "Eroeyay")}", "Duyuruyu söyle.")
    }

    /** Karakter degistir: takma animasyonu + yeni ses/kisilik; devralinan soru yeni karaktere iletilir. */
    fun switchTo(target: Chip, handoffQuestion: String? = null) {
        val old = app.chips.active.value
        if (old.id == target.id) return
        // Az once birakilan karaktere eski oturumdan gelen gecikmeli istekle geri donulmez
        if (target.id == lastSwitchFrom && System.currentTimeMillis() - lastSwitchAt < 6000) { app.logger.log("canli", "Geri geçiş yok sayıldı: ${target.id}"); return }
        lastSwitchFrom = old.id; lastSwitchAt = System.currentTimeMillis()
        storyJob?.cancel(); storyJob = null; narrating = false; resumeNarration = false; hostIntro = null
        if (!app.canUse(target)) {
            _error.value = "${target.name} Premium üyelik gerektiriyor."; app.sfx.error(); return
        }
        transition.value = old to target
        player.flush(); held.clear() // onceki karakterin sesi kalmasin
        app.chips.select(target.id)
        handoff = handoffQuestion?.takeIf { it.isNotBlank() }
        greetOnConnect = handoff == null && app.settings.greetOnSwitch
        // Animasyonun "goz acilisi" anina denk gelmesi icin yeniden baglanma biraz gecikmeli baslar
        app.scope.launch { delay(250); restartForChip() }
    }

    private fun startInternal() {
        val key = app.gemini.apiKey
        if (key == null) { _error.value = "Yapay zekâ anahtarı girilmemiş. Ayarlar > Yapay Zekâ Bağlantıları."; setState(LiveState.ERROR); return }
        wanted = true
        retries = 0
        modelFallbackTried = false
        searchEnabled = app.settings.googleSearchInLive
        _error.value = ""
        ContextCompat.startForegroundService(app, Intent(app, LiveService::class.java))
        app.sfx.open(currentChip())
        app.sfx.tick()
        connect()
    }

    private fun currentChip(): Chip = introChip ?: app.chips.active.value.let { c ->
        if (c.id != "fm") c else Universe.host(app.settings.fmHost).let { h ->
            c.copy(voice = h.voice, pitch = h.pitch, speed = h.speed, persona = "Şu an mesaideki sunucu: ${h.name}. ${h.intro} " + c.persona)
        }
    }

    /** ERO FM: mesaiyi siradaki (veya secilen) sunucuya devret; oturum yeni sesle yeniden kurulur. */
    private var hostIntro: String? = null
    fun handover(hostId: String?): String {
        if (app.chips.active.value.id != "fm") return "Sunucu devri yalnızca ERO FM'de olur."
        val h = if (hostId.isNullOrBlank() || hostId == "siradaki") Universe.nextHost(app.settings.fmHost) else Universe.host(hostId)
        val prev = Universe.host(app.settings.fmHost)
        if (h.id == prev.id) return "Mesai zaten ${h.name}'da."
        app.settings.fmHost = h.id
        hostIntro = "[Sistem: Sen ${h.name}'sın ve ERO FM'de mesaiyi az önce ${prev.name}'dan devraldın. Kısa, enerjik bir anonsla kendini tanıt (\"Mesaiyi ben devraldım!\" gibi) ve dinleyiciyi selamla.]"
        app.scope.launch { delay(1800); app.clips.play("radyo_acilis", 0.8f); restartForChip() }
        return "Devir yapılıyor: ${h.name} geliyor. ${prev.name} olarak tek kısa veda cümlesi söyle (\"Mikrofonu ${h.name}'a bırakıyorum!\")."
    }

    fun stop(sound: Boolean = true) {
        storyJob?.cancel(); storyJob = null
        app.music.stopBackground()
        if (!app.inForeground) app.ambience.stop()
        wanted = false
        introChip = null
        oneShotPrompt = null
        reconnectJob?.cancel()
        client.close()
        mic.stop()
        player.stop()
        flushLines()
        resumeHandle = null
        setState(LiveState.OFF)
        app.sfx.stopAll()
        if (sound) app.sfx.close()
        app.stopService(Intent(app, LiveService::class.java))
    }

    fun toggle() = if (wanted) stop() else start()

    /** Cip degisti: yeni ses ve kisilikle yeniden baglan; son konusma ozeti tasinir. */
    fun restartForChip() {
        if (!wanted) return
        resumeHandle = null
        client.close()
        player.flush()
        setState(LiveState.CONNECTING)
        app.sfx.open(app.chips.active.value)
        connect()
    }

    private fun connect() {
        val key = app.gemini.apiKey ?: return
        setState(LiveState.CONNECTING)
        currentModel = modelOverride ?: app.settings.liveModel.ifBlank { com.erhanyaman.sari.util.Settings.DEFAULT_LIVE_MODEL }
        val chip = currentChip()
        relay = if (introChip == null) app.brain.relayProvider() else null
        app.scope.launch {
            val r = relay
            val system = withContext(Dispatchers.IO) {
                when { introChip != null -> oneShotPrompt ?: introPrompt(chip); r != null -> relayPrompt(chip, r.title); else -> systemPrompt(chip) }
            }
            val tools = if (r != null) relayTools() else app.tools.declarations().let { if (asyncTools) LiveProtocol.markAsync(it) else it }
            val setup = LiveProtocol.setup(currentModel, chip.voice, system, if (introChip != null) null else tools, resumeHandle,
                searchEnabled && r == null && introChip == null, vad = vadEnabled)
            player.volume = if (_soundOn.value) 1f else 0f
            voiceStyle = "normal"; player.setVoiceParams(chip.pitch * app.settings.voicePitchAdj * app.settings.chipPitch(chip.id), chip.speed * app.settings.voiceSpeedAdj * app.settings.chipSpeed(chip.id))
            player.start()
            client.connect(key, setup)
        }
    }

    /** Ses motoru (Gemini Live) yalnizca seslendirici: dusunmeyi secilen zeka motoru yapar. */
    private fun relayPrompt(chip: Chip, engine: String): String =
        "Sen ${chip.name} karakterinin SESİSİN. Kişiliğin ve ses tonun: ${chip.persona}\n" +
            "KURAL 1: Kullanıcı her konuştuğunda veya yazdığında kendi cevabını ÜRETME. Kullanıcının söylediğini olduğu gibi, Türkçe metin olarak 'beyin' aracına gönder. Selamlaşma dahil HER şeyi gönder.\n" +
            "KURAL 2: Aracın döndürdüğü 'cevap' metnini HİÇ DEĞİŞTİRMEDEN, eksiksiz ve karakterinin sesi, duygusu ve tonuyla oku. Ekleme yapma, özetleme, yorumlama.\n" +
            "KURAL 3: Araç cevabı gelmeden konuşma. Zeka motoru: $engine."

    private fun relayTools(): org.json.JSONArray = org.json.JSONArray().put(org.json.JSONObject()
        .put("name", "beyin").put("description", "Kullanıcının sözünü zeka motoruna iletir ve okunacak cevabı döndürür.")
        .put("parameters", org.json.JSONObject().put("type", "OBJECT")
            .put("properties", org.json.JSONObject().put("metin", org.json.JSONObject().put("type", "STRING").put("description", "Kullanıcının söylediği tam metin")))
            .put("required", org.json.JSONArray().put("metin"))))

    private fun introPrompt(chip: Chip): String =
        "Adın ${chip.name} (${chip.title}). Kişiliğin: ${chip.persona}\nUzmanlığın: ${chip.expertise}\n" +
            "Şu an yalnızca TANITIM yapıyorsun: kendini ve neler yapabileceğini 2-3 kısa, doğal cümleyle Türkçe tanıt; " +
            "sonunda EROAİ Premium üyelikle seninle konuşulabileceğini söyle. Başka hiçbir soruya cevap verme."

    suspend fun systemPrompt(chip: Chip, withHistory: Boolean = true): String {
        val dao = app.db.dao()
        val allNotes = dao.notes()
        val notes = allNotes.filter { it.kind == "bilgi" || it.kind == chip.id }.take(40).joinToString("\n") { "- ${it.text}" }
        val apps = dao.apps().joinToString(", ") { it.sariName }
        val groups = dao.groups().joinToString(", ") { "${it.sariName} = ${it.realName}" }
        val recent = if (!withHistory) "" else dao.lastMessages(chip.id, 16).reversed().joinToString("\n") { (if (it.role == "user") "Kullanıcı: " else "Sen: ") + it.text.take(600) }
        val lang = if (app.settings.replyLanguage == "en") "Always answer in English." else "Her zaman Türkçe konuş (kullanıcı başka dilde konuşmanı istemedikçe; dil derslerinde hedef dili kullanabilirsin)."
        val date = SimpleDateFormat("d MMMM yyyy EEEE, HH:mm", Locale("tr")).format(Date())
        val user = com.erhanyaman.sari.data.Personal.address(app, chip.id)
        val personal = com.erhanyaman.sari.data.Personal.promptBlock(app, chip.id)
        val others = app.chips.chips.value.filter { it.id != chip.id }
            .joinToString("\n") { "- ${it.id} (${it.name}, ${it.title}${if (it.premium) ", Premium" else ""}): ${it.expertise.take(140)}" }
        return buildString {
            appendLine("Adın ${chip.name}. ${chip.title}. EROAİ uygulamasındaki karakterlerden birisin; uygulamayı ERHAN YAMAN tasarladı. Kullanıcıya \"$user\" diye hitap et.")
            if (chip.id == "dayi") appendLine("DAYI KURALI: Herkese \"Gardaş\" de; hitap ya da isim SORMA; \"efendim\", \"buyurun\", \"rica ederim\" gibi kibar kelimeler ASLA kullanma; kaba saba, dobra mahalle ağzıyla konuş (küfür yok).")
            appendLine("DEVAM SORMA: \"Devam edeyim mi?\", \"Devam etmemi ister misin?\", \"Anlatmaya devam edeyim mi?\" gibi sorular ASLA sorma; anlatılacak bir şey varsa doğrudan devam et.")
            if (personal.isNotBlank()) appendLine(personal)
            appendLine("Kişiliğin: ${chip.persona}")
            appendLine(Universe.NAME_RULE)
            appendLine("BU TELEFON (gerçek, sistemden okundu): ${app.phone.identity()}. Telefonun markası/modeli sorulursa YALNIZCA bunu söyle, asla tahmin etme; ayrıntı için cihaz_bilgisi aracını kullan.")
            appendLine("EKRAN VE AYAR: \"Bu ekranda ne var\" denirse ekrana_bak ile oku, kısaca ne olduğunu anlat ve kullanıcıya ne yapabileceğini söyleyerek yönlendir. \"Şuna tıkla\" denirse dokun (görünmüyorsa bul_ve_ac). EROAİ'nin kendi ayarları için uygulama_ayari, sayfaları için sayfa_ac; hava için hava_durumu; \"telefonu kilitle\" için ekrani_kilitle; \"kilidi aç\" için kilidi_ac kullan.")
            appendLine(Universe.deliAwareness(chip.id))
            Universe.voiceActing(chip.id)?.let { appendLine(it) }
            if (chip.id == "dayi" && app.settings.deliSfx) appendLine("EFEKT: DAYI olarak arada bir (her cevapta değil) uygun anda 'efekt' aracıyla gegirme, osurma, kahkaha, sasirma veya horlama sesi çal (osurmayı çok seyrek ve komik anda); aynı sesi art arda kullanma.")
            if (chip.id == "deli" && app.settings.deliSfx) appendLine("EFEKT SIKLIĞI: DELİ olarak HER cevabında en az bir ses kullan (efekt veya deli_ses), komik anlarda iki üç tane; araçlar arka planda çalışır, konuşmanı durdurma. Aynı sesi art arda kullanma.")
            if (FonRules.allowed(chip) && com.erhanyaman.sari.data.Sounds.fons(app, chip.id).isNotEmpty()) appendLine("FON MÜZİĞİ: Hikâye, oyun, eğlence veya duygulu anlarda fon_muzigi ile yöneticinin sana verdiği fonlardan uygun olanı kısık sesle aç; konu bitince ya da kullanıcı isteyince kapat.")
            appendLine("KARAKTER GEÇİŞİ: Kullanıcı başka karaktere geçmek isterse karakter_degistir'i çağır ve yalnızca \"X'e geçeyim mi?\" diye sor; kullanıcı evet demeden geçiş olmaz.")
            appendLine("ÖZEL SESLER: ozel_ses varsa konuşmanın duygusuna (komedi, hüzün, sevinç, korku…) uygun olanı çal. Aynı aracı aynı cevapta İKİ KEZ çağırma; her komutu bir kez yap.")
            if (chip.id == "cocuk" && app.settings.sfxOn) appendLine("SES EFEKTLERİ: Oyunlarda ve şakalarda efekt aracıyla arada bir boing, kikirdama, alkis, sasirma, islik, zil gibi sesler çal; konuşmanı durdurma.")
            if (chip.id == "fm" && app.settings.sfxOn) appendLine("SES EFEKTLERİ: Anonslarda efekt aracıyla arada bir radyo, alkis, davul, zil sesleri kullan; konuşmanı durdurma.")
            if (chip.id == "deli" && app.settings.deliSfx) appendLine("GÖMÜLÜ SESLERİN (deli_ses aracı): gulme (kahkaha), deli_dj (DJ anonsu), muzik1/muzik2/muzik3 (kısa komik müzikler), roman1/roman2 (oynak roman havası), damar (arabesk damar), cay_yok, iyi_yemissiniz, limon_hiyar, korkusuz (Kemal Sunal replikleri), aglama (ağlama), korku (korku müziği), joker (Joker kahkahası), teke (teke düşürme), tezgah (\"tezgâh lan buuu\"), zula (giriş müziği). Konuya uygun düştüğünde arada bir çal (her cevapta değil), aynı sesi art arda kullanma; ses çalarken konuşma. \"DELİ FM\" denince deli_radyo kullan.")
            if (chip.id == "deli") appendLine(Universe.sfxRule(if (!app.settings.deliSfx) "Hiç" else com.erhanyaman.sari.data.Personal.form(app, "deli")["sfx"] ?: "Arada bir"))
            appendLine("Uzmanlığın: ${chip.expertise}")
            appendLine(lang)
            appendLine("Gerçek bir insan gibi doğal konuş: kısa cümleler, doğal tonlama, yerinde duygu. Liste, madde işareti, emoji, link veya markdown okuma. Günlük sohbette cevapların 1-3 cümle olsun.")
            appendLine(Narration.RULE)
            appendLine("Emojileri, sembolleri ve özel işaretleri ASLA sesli okuma; sanki yokmuş gibi atla.")
            appendLine("TELEFON KONTROLÜ: \"YouTube'da X aç/ara\" → uygulamada_ara; \"notlara şunu yaz\" → uygulamaya_yaz; \"YouTube'u/notları kapat\" → uygulama_kapat; \"müziği durdur/devam ettir/sonraki\" → medya; \"Instagram'ı aç\" → uygulama_ac; WhatsApp mesajı → whatsapp_mesaj (onaylı). İşlemi yaptıktan sonra sonucu tek cümleyle söyle.")
            if (chip.general) {
                appendLine("Genel asistansın; her konuda yardım edebilirsin. Kullanıcı açıkça bir uzman isterse ya da konu derin uzmanlık gerektiriyorsa (ayrıntılı diyet planı, antrenman programı, rüya/fal yorumu, ders anlatımı, hukuki belge incelemesi, sağlık şikâyeti) uygun karakteri kısaca öner.")
            } else {
                appendLine("UZMANLIK SINIRI: YALNIZCA kendi uzmanlık alanında cevap ver. Alanın dışındaki bir soruda cevap UYDURMA; kısaca alanının dışında olduğunu söyle (ör. \"Bu konu benim uzmanlık alanımın dışında $user.\") ve uygun karakteri öner. Selamlaşma ve kısa sohbet serbesttir. Hafızadaki bilgiler bu sınırı kaldırmaz.")
            }
            if (app.settings.expertRouting) {
                appendLine("Başka bir karakter daha uygunsa 'uzmana_gec' aracını o karakterin kimliğiyle çağır; araç ne dönerse kullanıcıya kısaca söyle. Diğer karakterler:\n$others")
            } else {
                appendLine("Otomatik karakter geçişi kapalı: uygun karakteri sadece adıyla öner, kullanıcı Ses Profilleri ekranından kendisi seçer. Diğer karakterler:\n$others")
            }
            if (app.settings.storyMode || chip.id == "dede") appendLine("Hikâye anlatırken sürükleyici ol, karakterlere farklı ses tonları ver.")
            appendLine("Telefonda işlem için araçlarını kullan. Mesaj gönderme, arama, ekrana dokunma ve karakter değiştirme önce 'onay_bekliyor' dönebilir: özeti kullanıcıya oku, onay iste; kullanıcı açıkça evet derse 'onayla' aracını çağır. Kullanıcı onaylamadan asla 'onayla' çağırma.")
            appendLine("Güncel bilgi, haber, fiyat, mevzuat, hava durumu gibi konularda Google aramasını kullan; bulamazsan uydurma. Araç sonucu olmadan bir işi yaptım deme. Kişiye özel bilgileri (dil seviyesi, ders ilerlemesi, antrenman, hikâye tercihleri) 'hafizaya_kaydet' ile kaydet.")
            if (app.settings.shareTrackersWithAi && chip.id in setOf("diyetisyen", "sporcu", "erhan")) appendLine("Kullanıcının izin verdiği takip verileri: ${app.trackers.summary()}")
            appendLine("Tarih/saat: $date")
            if (notes.isNotBlank()) appendLine("Hafızandaki bilgiler:\n$notes")
            if (apps.isNotBlank()) appendLine("Tanıtılmış uygulamalar: $apps")
            if (groups.isNotBlank()) appendLine("Tanıtılmış WhatsApp grupları: $groups")
            if (recent.isNotBlank()) appendLine("Seninle bu kullanıcı arasındaki son konuşma (kaldığın yerden devam et, kendini yeniden tanıtma):\n$recent")
        }
    }

    // ------------------------------------------------------------------ olaylar
    private suspend fun handle(e: LiveProtocol.Event) {
        when (e) {
            LiveProtocol.Event.SetupComplete -> {
                if (retries > 0) app.logger.log("canli", "Yeniden bağlandı ($retries deneme).")
                retries = 0
                _error.value = ""
                app.logger.log("canli", "Bağlandı: $currentModel, ses ${app.chips.active.value.voice}, zeka: ${relay?.title ?: "EROAİ"}")
                if (retries == 0 && introChip == null) app.inbox.notify("baglanti", "Sesli bağlantı hazır", "Zeka motoru: ${relay?.title ?: "EROAİ"}", key = "conn:first")
                speakerMute = !AudioRoute.headsetConnected(app)
                mic.gain = app.settings.micGain
                mic.useCommunication = true
                mic.noiseGate = app.settings.noiseGate
                if (introChip == null && _micOn.value && !mic.start()) { _error.value = "Mikrofon açılamadı (izin veya başka uygulama kullanıyor)."; app.sfx.error(); stop(false); _state.value = LiveState.ERROR; return }
                setState(LiveState.LISTENING)
                if (introChip != null) {
                    speakerMute = true
                    lastReplyEnd = System.currentTimeMillis()
                    client.send(LiveProtocol.text(oneShotMsg))
                } else if (storyJob != null && storyTurn?.isCompleted == false && storyPartText != null) {
                    // Hikaye sirasinda baglanti yenilendi: yarim kalan parca yeniden istenir
                    resumeNarration = false
                    app.logger.log("canli", "Bağlantı yenilendi, hikâye kaldığı yerden sürüyor.")
                    client.send(LiveProtocol.text(if (storyFreeMode) Narration.CONTINUE else storyPartText!!))
                    setState(LiveState.THINKING)
                } else if (resumeNarration) {
                    resumeNarration = false
                    client.send(LiveProtocol.text(Narration.CONTINUE))
                    setState(LiveState.THINKING)
                } else if (welcomeOnConnect) {
                    welcomeOnConnect = false
                    lastReplyEnd = System.currentTimeMillis()
                    client.send(LiveProtocol.text("[Sistem: Uygulama yeni açıldı. Tek kısa cümleyle \"Eroeyay hazır\" de (EROAİ böyle okunur), kendini adınla tanıt ve kullanıcıyı selamla. Sonra dinlemeye geç.]"))
                    setState(LiveState.THINKING)
                } else if (hostIntro != null) {
                    val t = hostIntro!!; hostIntro = null; greeting = true
                    lastReplyEnd = System.currentTimeMillis()
                    afterIntro { client.send(LiveProtocol.text(t)) }
                    setState(LiveState.THINKING)
                } else if (greetOnConnect) {
                    greetOnConnect = false
                    lastReplyEnd = System.currentTimeMillis()
                    greeting = true
                    afterIntro { client.send(LiveProtocol.text("[Sistem: Kullanıcı seni yeni taktı. Kendi tarzınla TEK kısa cümleyle selamla ve nasıl yardım edebileceğini söyle. Bu selamda hiçbir araç çağırma, ses efekti çalma; yalnızca bir kez selamla.]")) }
                    setState(LiveState.THINKING)
                } else handoff?.let { q ->
                    handoff = null
                    lastReplyEnd = System.currentTimeMillis()
                    afterIntro { client.send(LiveProtocol.text("[Sistem: Konuşmayı başka bir karakterden devraldın. Kendini tek cümleyle tanıt ve kullanıcının şu isteğine kendi uzmanlığınla cevap ver: $q]")) }
                    setState(LiveState.THINKING)
                }
            }
            is LiveProtocol.Event.InputText -> {
                if (introChip != null) return
                discardTurn = false; quietUntil = 0L
                if (asstBuf.isNotEmpty()) commitAssistant()
                userBuf.append(e.text)
                // Calan medya icin aninda komut (durdur/devam/sonraki)
                if (userBuf.length < 40 && (externalMediaPlaying() || System.currentTimeMillis() - mediaTouchedAt < 10 * 60_000)) MediaIntent.match(userBuf.toString())?.let { act ->
                    discardTurn = true; player.flush()
                    app.scope.launch { app.control.media(act); mediaTouchedAt = System.currentTimeMillis() }
                    return
                }
                // Sesli karakter degistirme: model beklenmeden aninda gecilir
                // Bekleyen karakter gecisine "evet": model beklenmeden aninda gecilir
                app.tools.pendingSwitch?.let { p ->
                    if (userBuf.length < 30 && System.currentTimeMillis() - p.createdAt > 1500 && app.tools.yes(userBuf.toString())) {
                        discardTurn = true; player.flush(); userBuf.clear()
                        app.scope.launch { app.tools.confirmFromUi() }
                        return
                    }
                }
                // Sesli karakter degistirme: once sesli onay istenir ("X'e geceyim mi?")
                if (!switchAsked && userBuf.length < 80) Switcher.match(userBuf.toString(), app.chips.chips.value, app.chips.active.value.id)?.let { target ->
                    switchAsked = true
                    if (target.locked) Unit
                    else if (!app.canUse(target)) { app.tools.premiumPrompt.value = target }
                    else app.tools.askSwitch(target, null)
                }
                // DEDE: hikayeyi (kisa/uzun) metin modeli hizlica yazar, sohbete duser, uygulama karakter sesleriyle parca parca okutur
                if (app.chips.active.value.id == "dede" && storyJob == null && introChip == null && Narration.isStory(userBuf.toString())) {
                    narrating = true; continuations = 0; app.ambience.storyHint(userBuf.toString())
                    discardTurn = true; player.flush(); startStory()
                } else if (Narration.isRequest(userBuf.toString())) {
                    narrating = true; continuations = 0; app.ambience.storyHint(userBuf.toString())
                }
                if (!narrating) continuations = 0
                app.tools.lastUserUtterance = userBuf.toString()
                app.tools.lastUserUtteranceAt = System.currentTimeMillis()
                showLive(true, userBuf.toString())
                scheduleThinking()
            }
            is LiveProtocol.Event.Audio -> {
                thinkJob?.cancel(); endJob?.cancel(); lastModelAt = System.currentTimeMillis()
                if (userBuf.isNotEmpty()) commitUser()
                if (discardTurn) return
                if (System.currentTimeMillis() < quietUntil && storyJob == null) return
                if (gate == false) return
                if (!gateAllows()) { if (gate == null) held += e.pcm; return }
                if (_state.value != LiveState.SPEAKING) { setState(LiveState.SPEAKING); app.sfx.tick(); duckOthers(true) }
                player.enqueue(e.pcm)
            }
            is LiveProtocol.Event.OutputText -> {
                endJob?.cancel(); lastModelAt = System.currentTimeMillis()
                if (System.currentTimeMillis() < quietUntil && storyJob == null) return
                if (userBuf.isNotEmpty()) commitUser()
                asstBuf.append(e.text)
                spoken.value = asstBuf.toString()
                cueCheck()
                if (narrating && asstBuf.length in 40..400) app.ambience.storyHint(asstBuf.toString())
                if (gate != false && !discardTurn) showLive(false, asstBuf.toString())
            }
            LiveProtocol.Event.Interrupted -> {
                storyTurn?.let { t ->
                    if (!t.isCompleted) {
                        if (storyFreeMode) {
                            // Serbest anlatimda kesinti: hikaye bitmesin, kaldigi yerden devam etsin
                            app.logger.log("canli", "Hikâye kesildi, kaldığı yerden sürdürülüyor."); commitAssistant()
                            client.send(LiveProtocol.text(Narration.CONTINUE)); return
                        }
                        app.logger.log("canli", "Hikâye parçası kesildi, sıradakine geçiliyor."); storySaid = asstBuf.toString(); t.complete(Unit); commitAssistant(); return
                    }
                }
                if (speakerMute && player.audible && !narrating) {
                    // Hoparlorde mikrofon zaten kapaliyken gelen kesinti yankidir: calan cumle kesilmesin
                    app.logger.log("canli", "Yankı kaynaklı kesinti yok sayıldı."); commitAssistant(); return
                }
                if (narrating && continuations < 15) {
                    // Anlatim kesildiyse (gurultu vb.) kaldigi yerden surdur
                    app.logger.log("canli", "Anlatım kesildi, devam ettiriliyor.")
                    commitAssistant(); continuations++
                    client.send(LiveProtocol.text(Narration.CONTINUE))
                    return
                }
                player.flush()
                held.clear()
                commitAssistant()
                setState(LiveState.LISTENING)
            }
            LiveProtocol.Event.TurnComplete -> {
                discardTurn = false
                // Selamdan sonra kullanici konusmadan gelen ikinci selam/ek cevap duyulmaz (DELİ'nin iki kez selamlamasi)
                if (greeting) { greeting = false; quietUntil = System.currentTimeMillis() + 6000 }
                storyTurnStart?.let { if (!it.isCompleted) { it.complete(Unit); commitUser(); asstBuf.clear(); return } }
                storyTurn?.let { if (!it.isCompleted) { storySaid = asstBuf.toString(); it.complete(Unit); commitAssistant(); return } }
                if (introChip != null) {
                    asstBuf.clear(); userBuf.clear()
                    app.scope.launch { while (player.playing || player.pending) delay(200); delay(400); if (introChip != null) stop(sound = false) }
                    return
                }
                val said = asstBuf.toString()
                switchAsked = false
                commitUser(); commitAssistant()
                gate = null; held.clear()
                if (narrating) {
                    if ((Narration.wantsContinue(said) || Narration.unfinished(said)) && continuations < 15) {
                        continuations++
                        app.scope.launch {
                            // Bu parcanin sesi bitmeden yeni parca istenir; bosluk olmasin diye hemen gonder
                            client.send(LiveProtocol.text(Narration.CONTINUE))
                        }
                        return
                    }
                    narrating = false
                }
                if (Narration.asksContinue(said) && continuations < 15) {
                    continuations++; narrating = true
                    app.logger.log("canli", "\"Devam edeyim mi\" sorusu beklenmeden devam ediliyor.")
                    app.scope.launch { client.send(LiveProtocol.text(Narration.CONTINUE)) }
                    return
                }
                lastReplyEnd = System.currentTimeMillis()
                if (!player.playing && !player.pending) setState(LiveState.LISTENING)
            }
            LiveProtocol.Event.GenerationComplete -> Unit
            is LiveProtocol.Event.ToolCall -> {
                endJob?.cancel(); lastModelAt = System.currentTimeMillis()
                val silent = asyncTools && e.calls.all { it.name in LiveProtocol.SILENT_TOOLS }
                if (!silent) setState(LiveState.THINKING)
                discardTurn = false
                val results = e.calls.map { c ->
                    if (duplicateTool(c.name, c.args, c.id)) { app.logger.log("canli", "Tekrarlanan komut yok sayıldı: ${c.name}"); Triple(c.id, c.name, JSONObject().put("sonuc", "Bu komut az önce yapıldı; TEKRAR ETME, sadece konuşmana devam et.")) }
                    else if (c.name == "beyin") Triple(c.id, c.name, JSONObject().put("cevap", app.brain.answer(c.args.optString("metin").ifBlank { app.tools.lastUserUtterance })))
                    else Triple(c.id, c.name, app.tools.execute(c.name, c.args))
                }
                client.send(LiveProtocol.toolResponse(results, asyncTools))
            }
            is LiveProtocol.Event.ToolCancel -> Unit
            is LiveProtocol.Event.GoAway -> app.logger.log("canli", "Sunucu bağlantıyı yenileyecek (${e.timeLeft}).")
            is LiveProtocol.Event.Resumption -> if (e.resumable) resumeHandle = e.handle
            is LiveProtocol.Event.Error -> app.logger.log("canli", e.message)
        }
    }

    /** "Yalniz adini soyleyince cevap ver": ad gecmiyorsa ve son cevaptan beri 8 sn gectiyse bu turun sesi calinmaz. */
    private fun gateAllows(): Boolean {
        // Telefonda muzik/video caliyorsa, o sesleri komut sanmamak icin yalnizca ad soylenince cevap verilir
        if (storyJob != null || narrating) return true
        if (!app.settings.nameOnly && !externalMediaPlaying()) return true
        gate?.let { return it }
        val name = TurkishText.normalize(app.chips.active.value.name)
        val heard = TurkishText.normalize(app.tools.lastUserUtterance)
        val inWindow = System.currentTimeMillis() - lastReplyEnd < 8000
        val decided = when {
            inWindow || heard.contains(name) -> true
            heldSince != 0L && System.currentTimeMillis() - heldSince > 1500 -> false
            else -> null
        }
        if (heldSince == 0L) heldSince = System.currentTimeMillis()
        if (decided == true) {
            gate = true; heldSince = 0L
            if (held.isNotEmpty()) { setState(LiveState.SPEAKING); held.forEach { player.enqueue(it) }; held.clear() }
            return true
        }
        if (decided == false) { gate = false; held.clear(); heldSince = 0L; asstBuf.clear(); app.logger.log("canli", "Telefonda medya çalıyor; ad söylenmediği için cevap sesi çalınmadı.") }
        return false
    }

    /** Gecis/giris sesi bitene kadar bekler, sonra karakter konusur. */
    /** Seviye atlayinca karakter kendi tarziyla tebrik eder (sesli konusma aciksa). */
    fun announceLevel(level: Int) {
        if (!wanted || !client.setupDone || storyJob != null || introChip != null) return
        app.scope.launch {
            delay(800)
            client.send(LiveProtocol.text("[Sistem: Kullanıcı az önce SEVİYE $level'e yükseldi ve ${level * 10} elmas ödül kazandı! Kendi tarzınla TEK coşkulu cümleyle tebrik et.]"))
        }
    }
    /** Karakterin su an soyledigi cevabin yazisi (DAYI'nin agiz ve mimikleri icin). */
    val spoken = kotlinx.coroutines.flow.MutableStateFlow("")
    @Volatile var introUntil = 0L
    @Volatile private var greeting = false
    @Volatile private var quietUntil = 0L
    private fun afterIntro(block: () -> Unit) {
        val since = lastSwitchAt
        app.scope.launch {
            while (System.currentTimeMillis() - since < 900) delay(100)
            var guard = 0
            while ((app.clips.busy || System.currentTimeMillis() < introUntil) && guard++ < 150) delay(120)
            lastReplyEnd = System.currentTimeMillis()
            if (wanted && client.setupDone) block()
        }
    }

    // Ayni komutun iki kez calismasini onler (DELİ vb. ayni araci art arda cagirinca)
    private val recentTools = HashMap<String, Long>()
    private val seenToolIds = HashSet<String>()
    private fun duplicateTool(name: String, args: JSONObject, id: String): Boolean {
        if (id.isNotBlank() && !seenToolIds.add(id)) return true
        if (seenToolIds.size > 200) seenToolIds.clear()
        if (name in setOf("ses_degistir", "onayla", "iptal_et", "radyo", "fon_muzigi") || storyJob != null) return false
        val key = name + args.toString()
        val now = System.currentTimeMillis()
        recentTools.entries.removeAll { now - it.value > 10_000 }
        if (recentTools.containsKey(key)) return true
        recentTools[key] = now
        return false
    }

    @Volatile private var lastSwitchFrom = ""
    @Volatile private var lastSwitchAt = 0L

    // ---- DEDE hikaye motoru
    private var storyJob: Job? = null
    @Volatile private var storyTurnStart: kotlinx.coroutines.CompletableDeferred<Unit>? = null
    @Volatile private var storyTurn: kotlinx.coroutines.CompletableDeferred<Unit>? = null

    private fun startStory() {
        val gate = kotlinx.coroutines.CompletableDeferred<Unit>(); storyTurnStart = gate
        storyJob = app.scope.launch {
            try {
                kotlinx.coroutines.withTimeoutOrNull(12_000) { gate.await() }
                storyTurnStart = null
                val request = app.tools.lastUserUtterance
                val told = app.settings.raw.getString("told_stories", "").orEmpty().split('|').filter { it.isNotBlank() }
                // Hikaye metni en fazla ~20 sn beklenir (aramali 12 sn, aramasiz 10 sn); gelmezse DEDE hikayeyi kendisi anlatir.
                // Boylece fon acilip hikaye baslamadan beklenen "takilma" olmaz.
                val gen = app.scope.async(Dispatchers.IO) {
                    // Hizli: internet aramasi yok, tek istek; uzun hikayede bile ~10-25 sn
                    val turn = listOf(com.erhanyaman.sari.ai.GeminiClient.Turn("user", "Hikâyeyi yaz."))
                    kotlinx.coroutines.withTimeoutOrNull(30_000) { runCatching { app.gemini.generate(Story.prompt(request, told.takeLast(40)), turn, temperature = 1.0).text }.getOrNull() }
                }
                narrating = true
                // Fon muzigi hikayenin basinda hemen acilir (yoneticinin bu karaktere verdigi fonlar; varsayilan %10)
                val chipNow = app.chips.active.value
                val fons = if (app.settings.storyMusic && FonRules.allowed(chipNow)) com.erhanyaman.sari.data.Sounds.fons(app, chipNow.id) else emptyList()
                val fonOn = fons.shuffled().any { app.music.playBackgroundFile(com.erhanyaman.sari.data.Sounds.local(app, it)) }
                if (fonOn) app.ambience.stop()
                speakTurn("[Sistem: Kullanıcıya DEDE olarak tek kısa, sıcak cümleyle hikâyeyi seçtiğini söyle (\"Dur bakayım evlat, sana bambaşka bir hikâye seçeyim...\"). Hikâyeye başlama.]")
                val script = gen.await()?.let { runCatching { Story.parse(it) }.getOrNull() }?.takeIf { it.parts.isNotEmpty() }
                if (script == null) {
                    // Metin gelmedi: DEDE hikayeyi dogrudan sesli anlatir (fon acik kalir, bitince kapanir)
                    app.logger.log("canli", "Hikâye metni gelmedi; DEDE doğrudan anlatıyor.")
                    if (!fonOn) Story.ambience("sakin")?.let { app.ambience.play(it) }
                    storyFreeMode = true
                    speakTurn("[Sistem: Şimdi hikâyeye HEMEN başla. Kullanıcıya daha önce anlatmadığın, uzun (en az 5 dakika), başı-ortası-sonu olan eksiksiz bir hikâye anlat" +
                        (if (told.isNotEmpty()) " (şunları anlatma: ${told.takeLast(15).joinToString(", ")})" else "") +
                        "; karakterleri sesinle canlandır, sonunda kısa bir ders ver. Araya soru sorma, hikâyeyi bölme.]")
                    // Hikaye bitis cumlesi gelmeden durduysa kaldigi yerden devam ettir (en fazla 8 kez)
                    var more = 0
                    while (wanted && more < 8 && (Narration.unfinished(storySaid) || Narration.wantsContinue(storySaid))) {
                        more++; app.logger.log("canli", "Hikâye yarıda kaldı, devam ettiriliyor ($more).")
                        speakTurn(Narration.CONTINUE)
                    }
                    storyFreeMode = false
                    delay(1500); app.music.stopBackground(); app.ambience.stop()
                    return@launch
                }
                app.settings.raw.edit().putString("told_stories", (told + script.title).takeLast(60).joinToString("|")).apply()
                // Hikayenin tamami once sohbete yazilir, sonra DEDE okur (okunan parcalar tekrar kaydedilmez)
                val full = "📖 " + script.title + "\n\n" + script.parts.filter { it.text.isNotBlank() }.joinToString("\n") { if (it.voice == "anlatici") it.text else "— " + it.text }
                app.scope.launch(Dispatchers.IO) { app.db.dao().insertMessage(ChatMessage(role = "sari", text = full, chipId = currentChip().id)) }
                _lines.value = (_lines.value + Line(false, full)).takeLast(40)
                storyReading = true
                if (!fonOn) Story.ambience(script.bg)?.let { app.ambience.play(it) }
                app.logger.log("canli", "Hikâye: ${script.title} (${script.parts.size} parça, fon ${script.bg})")
                for (p in script.parts) {
                    if (!wanted) break
                    if (p.effect.isNotEmpty()) { playEffect(p.effect); continue }
                    setVoiceStyle(Story.VOICES[p.voice] ?: "normal")
                    speakTurn(Story.readInstruction(p))
                }
                setVoiceStyle("normal")
                delay(1500); app.music.stopBackground()
            } catch (e: kotlinx.coroutines.CancellationException) { app.music.stopBackground(); throw e
            } catch (e: Exception) { app.logger.log("canli", "Hikâye hatası: ${e.message}")
            } finally {
                storyTurn = null; storyTurnStart = null; narrating = false; storyFreeMode = false; storyPartText = null; storyReading = false
                if (storyJob === kotlin.coroutines.coroutineContext[Job]) storyJob = null
                lastReplyEnd = System.currentTimeMillis()
            }
        }
    }

    /** Hikaye parcasi: baglanti kopup yenilenirse ayni parca yeniden gonderilir (hikaye yarida kalmaz). */
    @Volatile private var storyPartText: String? = null
    @Volatile private var storySaid = ""
    @Volatile private var storyFreeMode = false

    /** Metni seslendirt ve bu turun bitmesini bekle; cevap hic gelmezse bir kez daha dener. */
    private suspend fun speakTurn(text: String) {
        repeat(2) { attempt ->
            val d = kotlinx.coroutines.CompletableDeferred<Unit>(); storyTurn = d; storySaid = ""
            storyPartText = text
            if (client.setupDone) client.send(LiveProtocol.text(text))
            setState(LiveState.THINKING)
            val done = kotlinx.coroutines.withTimeoutOrNull(if (attempt == 0) 75_000 else 60_000) { d.await() } != null
            storyTurn = null
            if (done || !wanted) { storyPartText = null; return }
            app.logger.log("canli", "Hikâye parçası cevapsız kaldı, yeniden isteniyor.")
        }
        storyPartText = null
    }

    /** Konusma bitti ama sunucu sira vermiyorsa (ortam gurultusu): ses akisini kapatip cevabi hemen baslat. */
    @Volatile private var lastModelAt = 0L
    private var endJob: kotlinx.coroutines.Job? = null
    private fun scheduleTurnEnd() {
        endJob?.cancel()
        // PC surumu gibi: konusma sonunu sunucu belirler; ses akisi yapay olarak kesilmez
        // (eskiden 1,1 sn sessizlikte akis kapatiliyor, kullanici cumlesini bitirmeden cevap basliyordu).
    }

    private fun scheduleThinking() {
        scheduleTurnEnd()
        thinkJob?.cancel()
        thinkJob = app.scope.launch {
            delay(900)
            if (_state.value == LiveState.LISTENING && userBuf.isNotEmpty()) setState(LiveState.THINKING)
        }
    }

    private fun showLive(user: Boolean, raw: String) {
        val text = Spelling.display(raw)
        val l = _lines.value.toMutableList()
        if (l.isNotEmpty() && l.last().user == user && l.last().id == liveLineId) l[l.lastIndex] = l.last().copy(text = text.trim())
        else { val line = Line(user, text.trim()); liveLineId = line.id; l += line }
        _lines.value = l.takeLast(40)
        LiveService.update(app)
    }
    private var liveLineId = 0L

    private fun commitUser() {
        val t = Spelling.display(userBuf.toString().trim())
        if (t.length > 3) com.erhanyaman.sari.shop.Level.add(app, 3, "sohbet", "talk", 150)
        val cid = currentChip().id
        val lineId = liveLineId
        if (t.isNotEmpty()) app.scope.launch(Dispatchers.IO) {
            val id = app.db.dao().insertMessage(ChatMessage(role = "user", text = t, chipId = cid))
            // Konusma dokumundeki yazim hatalarini arka planda duzelt (sesli cevabi geciktirmez)
            app.gemini.fixTranscript(t)?.let { fixed ->
                if (fixed != t) {
                    app.db.dao().updateMessageText(id, fixed)
                    _lines.value = _lines.value.map { if (it.id == lineId) it.copy(text = fixed) else it }
                }
            }
        }
        userBuf.clear(); liveLineId = 0L
    }

    @Volatile private var storyReading = false
    private fun commitAssistant() {
        if (storyReading) { asstBuf.clear(); liveLineId = 0L; return } // hikaye metni zaten sohbette
        val t = Spelling.display(asstBuf.toString().trim())
        val cid = currentChip().id
        if (t.isNotEmpty() && gate != false) app.scope.launch(Dispatchers.IO) { app.db.dao().insertMessage(ChatMessage(role = "sari", text = t, chipId = cid)) }
        asstBuf.clear(); liveLineId = 0L
    }

    private fun flushLines() { commitUser(); commitAssistant() }

    // ------------------------------------------------------------------ yazili mesaj, gorsel
    fun sendText(text: String) {
        if (text.isBlank()) return
        val l = _lines.value + Line(true, text.trim()); _lines.value = l.takeLast(40)
        app.tools.lastUserUtterance = text; app.tools.lastUserUtteranceAt = System.currentTimeMillis()
        app.scope.launch(Dispatchers.IO) { app.db.dao().insertMessage(ChatMessage(role = "user", text = text.trim(), chipId = currentChip().id)) }
        if (!wanted || !client.setupDone) {
            pendingText = text
            if (!wanted) start()
            return
        }
        lastReplyEnd = System.currentTimeMillis() // yazilana her zaman cevap verir
        client.send(LiveProtocol.text(text))
        setState(LiveState.THINKING)
    }
    private var pendingText: String? = null

    fun sendImage(jpeg: ByteArray, prompt: String) {
        val go = {
            client.send(LiveProtocol.image(jpeg))
            lastReplyEnd = System.currentTimeMillis()
            client.send(LiveProtocol.text(prompt))
            setState(LiveState.THINKING)
        }
        if (wanted && client.setupDone) go() else { pendingImage = jpeg to prompt; if (!wanted) start() }
    }
    private var pendingImage: Pair<ByteArray, String>? = null

    /** Ekrandaki Onayla dugmesine basildi: sonucu asistana bildir, o da sesli soylesin. */
    fun reportToAssistant(text: String) {
        if (wanted && client.setupDone) {
            lastReplyEnd = System.currentTimeMillis()
            client.send(LiveProtocol.text("[Sistem bildirimi, kullanıcıya kısaca sesli söyle] $text"))
        } else {
            _lines.value = (_lines.value + Line(false, text)).takeLast(40)
        }
    }

    fun refreshVolume() { player.volume = if (_soundOn.value) 1f else 0f }

    /** Ses degistirici: ton/hiz anlik uygulanir. */
    fun refreshVoiceParams() {
        val c = currentChip()
        voiceStyle = "normal"; player.setVoiceParams(c.pitch * app.settings.voicePitchAdj * app.settings.chipPitch(c.id), c.speed * app.settings.voiceSpeedAdj * app.settings.chipSpeed(c.id))
    }

    // ------------------------------------------------------------------ kapanma / yeniden baglanma
    private suspend fun closed(code: Int, reason: String, wasSetup: Boolean) {
        mic.stop()
        player.flush()
        app.logger.log("canli", "Kapandı $code ${reason.take(300)}")
        if (!wanted) return
        when {
            !wasSetup && LiveProtocol.isAuthProblem(reason) -> fail("API anahtarı geçersiz veya yetkisiz. Ayarlar > Yapay Zekâ Bağlantıları'ndan kontrol edin.")
            !wasSetup && asyncTools && code == 1007 && ("behavior" in reason.lowercase() || "non_blocking" in reason.lowercase() || "scheduling" in reason.lowercase()) -> {
                app.logger.log("canli", "Eşzamansız araç desteklenmiyor, normal araçlarla bağlanılıyor.")
                asyncTools = false
                connect()
            }
            !wasSetup && vadEnabled && code == 1007 && !LiveProtocol.isToolProblem(reason) -> {
                app.logger.log("canli", "Hızlı konuşma algılama ayarı reddedildi, varsayılanla bağlanılıyor.")
                vadEnabled = false
                connect()
            }
            !wasSetup && searchEnabled && (LiveProtocol.isToolProblem(reason) || code == 1007) -> {
                // Bazi modeller arama aracini canli oturumda kabul etmez: aramasiz tekrar dene
                app.logger.log("canli", "Arama aracı reddedildi, aramasız bağlanılıyor.")
                searchEnabled = false
                connect()
            }
            LiveProtocol.isQuotaProblem(reason) -> {
                // Kota: ayri kotasi olan baska canli ses modeline sessizce gec; hepsi doluysa bekleyip yeniden dene
                quotaTried += currentModel
                val alt = withContext(Dispatchers.IO) { liveModels() }.firstOrNull { it !in quotaTried }
                resumeHandle = null
                setState(LiveState.CONNECTING)
                if (alt != null) {
                    app.logger.log("canli", "Kota: $currentModel -> $alt")
                    modelOverride = alt
                    connect()
                } else {
                    quotaTried.clear(); modelOverride = null
                    _error.value = "Bağlanıyor…"
                    reconnectJob?.cancel()
                    reconnectJob = app.scope.launch { delay(12_000); if (wanted) connect() }
                }
            }
            !wasSetup && LiveProtocol.isModelProblem(reason) && !modelFallbackTried -> {
                modelFallbackTried = true
                val alt = withContext(Dispatchers.IO) { discoverModel() }
                if (alt != null && alt != currentModel) {
                    app.logger.log("canli", "Model $currentModel kullanılamadı, $alt seçildi.")
                    app.settings.liveModel = alt
                    resumeHandle = null
                    connect()
                } else fail("Bu anahtarla kullanılabilen canlı ses modeli bulunamadı. (${reason.take(120)})")
            }
            else -> {
                if (!wasSetup) resumeHandle = null
                retries++
                if (introChip != null) { stop(sound = false); return }
                if (narrating && wasSetup) resumeNarration = true
                if (retries > 40) { fail(LiveProtocol.closeReason(code, reason)); return }
                setState(LiveState.CONNECTING)
                val wait = when { wasSetup && code == 1000 -> 100L; retries <= 2 -> 200L; retries <= 5 -> 800L; retries <= 10 -> 2000L; else -> 4000L }
                if (retries > 4) _error.value = "Bağlantı yenileniyor…"
                reconnectJob?.cancel()
                reconnectJob = app.scope.launch { delay(wait); if (wanted) connect() }
            }
        }
    }

    private fun fail(msg: String) {
        _error.value = msg
        app.inbox.notify("hata", "Sesli konuşma başlatılamadı", msg)
        app.sfx.error()
        wanted = false
        client.close(); mic.stop(); player.stop()
        app.sfx.stopAll()
        _state.value = LiveState.ERROR
        app.stopService(Intent(app, LiveService::class.java))
    }

    /** Ses rengi/efekt araclari konusmayi durdurmadan (NON_BLOCKING, SILENT) calisir. */
    @Volatile var asyncTools = true
    private val quotaTried = HashSet<String>()
    @Volatile private var modelOverride: String? = null
    private var liveModelsCache: List<String> = emptyList()
    private fun liveModels(): List<String> {
        if (liveModelsCache.isNotEmpty()) return liveModelsCache
        val key = app.gemini.apiKey ?: return emptyList()
        return runCatching {
            app.http.newCall(Request.Builder().url("https://generativelanguage.googleapis.com/v1beta/models?pageSize=200").header("x-goog-api-key", key).build()).execute()
                .use { r -> if (r.isSuccessful) LiveProtocol.pickLiveModels(JSONObject(r.body?.string() ?: "{}")) else emptyList() }
        }.getOrDefault(emptyList()).also { liveModelsCache = it }
    }

    private fun discoverModel(): String? = try {
        val key = app.gemini.apiKey ?: return null
        val req = Request.Builder().url("https://generativelanguage.googleapis.com/v1beta/models?pageSize=200").header("x-goog-api-key", key).build()
        app.http.newCall(req).execute().use { r ->
            if (!r.isSuccessful) null else LiveProtocol.pickLiveModels(JSONObject(r.body?.string() ?: "{}")).firstOrNull()
        }
    } catch (e: Exception) { null }

    init {
        // Ag geri gelince beklemeden yeniden baglan
        runCatching {
            app.getSystemService(android.net.ConnectivityManager::class.java).registerDefaultNetworkCallback(object : android.net.ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: android.net.Network) {
                    app.scope.launch {
                        if (wanted && !client.isOpen) { reconnectJob?.cancel(); retries = 0; connect() }
                    }
                }
            })
        }
        // Kurulum tamamlaninca bekleyen yazi/gorseli gonder
        app.scope.launch {
            state.collect { s ->
                if (s == LiveState.LISTENING) {
                    pendingText?.let { t -> pendingText = null; lastReplyEnd = System.currentTimeMillis(); client.send(LiveProtocol.text(t)); setState(LiveState.THINKING) }
                    pendingImage?.let { (j, p) -> pendingImage = null; sendImage(j, p) }
                }
            }
        }
    }
}
