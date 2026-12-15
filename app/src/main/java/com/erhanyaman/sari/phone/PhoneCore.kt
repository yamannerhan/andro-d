package com.erhanyaman.sari.phone

import android.app.ActivityManager
import android.app.AppOpsManager
import android.app.usage.UsageStatsManager
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.display.DisplayManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.net.wifi.WifiManager
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.PowerManager
import android.os.Process
import android.os.StatFs
import android.provider.Settings
import android.view.Display
import java.util.Locale

/**
 * Cihaz bilgileri yalnizca Android API'sinin izin verdigi olcude okunur.
 * Erisilemeyen degerler "erişilemiyor" olarak gosterilir, ASLA uydurulmaz.
 */
class PhoneCore(private val context: Context) {
    data class Item(val label: String, val value: String)

    private fun gb(b: Long) = String.format(Locale("tr"), "%.1f GB", b / 1_073_741_824.0)

    fun ram(): List<Item> {
        val am = context.getSystemService(ActivityManager::class.java)
        val mi = ActivityManager.MemoryInfo().also { am.getMemoryInfo(it) }
        val used = mi.totalMem - mi.availMem
        return listOf(
            Item("Toplam RAM", gb(mi.totalMem)),
            Item("Kullanılabilir RAM", gb(mi.availMem)),
            Item("Kullanılan", "${gb(used)} (%${used * 100 / mi.totalMem})"),
            Item("Düşük bellek durumu", if (mi.lowMemory) "Evet" else "Hayır"),
        )
    }

    fun storage(): List<Item> {
        val st = StatFs(Environment.getDataDirectory().path)
        val total = st.totalBytes
        val free = st.availableBytes
        return listOf(
            Item("Toplam depolama", gb(total)),
            Item("Boş alan", gb(free)),
            Item("Dolu", "${gb(total - free)} (%${(total - free) * 100 / total})"),
        )
    }

    fun battery(): List<Item> {
        val i = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val bm = context.getSystemService(BatteryManager::class.java)
        val level = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
        val status = when (i?.getIntExtra(BatteryManager.EXTRA_STATUS, -1)) {
            BatteryManager.BATTERY_STATUS_CHARGING -> "Şarj oluyor"
            BatteryManager.BATTERY_STATUS_FULL -> "Dolu"
            BatteryManager.BATTERY_STATUS_DISCHARGING, BatteryManager.BATTERY_STATUS_NOT_CHARGING -> "Şarjda değil"
            else -> "Bilinmiyor"
        }
        val health = when (i?.getIntExtra(BatteryManager.EXTRA_HEALTH, -1)) {
            BatteryManager.BATTERY_HEALTH_GOOD -> "İyi"
            BatteryManager.BATTERY_HEALTH_OVERHEAT -> "Aşırı ısınma"
            BatteryManager.BATTERY_HEALTH_DEAD -> "Ölü"
            BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> "Aşırı voltaj"
            BatteryManager.BATTERY_HEALTH_COLD -> "Soğuk"
            BatteryManager.BATTERY_HEALTH_UNSPECIFIED_FAILURE -> "Arıza"
            else -> "Erişilemiyor"
        }
        val temp = i?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE)?.takeIf { it != Int.MIN_VALUE }
        val volt = i?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, -1)?.takeIf { it > 0 }
        val tech = i?.getStringExtra(BatteryManager.EXTRA_TECHNOLOGY)
        val out = mutableListOf(
            Item("Şarj seviyesi", if (level in 0..100) "%$level" else "Erişilemiyor"),
            Item("Durum", status),
            Item("Sağlık (Android'in bildirdiği)", health),
            Item("Sıcaklık", temp?.let { "${it / 10.0} °C" } ?: "Erişilemiyor"),
            Item("Voltaj", volt?.let { "${it / 1000.0} V" } ?: "Erişilemiyor"),
            Item("Teknoloji", tech?.ifBlank { null } ?: "Erişilemiyor"),
        )
        if (Build.VERSION.SDK_INT >= 34) {
            val cycles = i?.getIntExtra(BatteryManager.EXTRA_CYCLE_COUNT, -1) ?: -1
            out += Item("Şarj döngüsü", if (cycles >= 0) "$cycles" else "Erişilemiyor (üretici paylaşmıyor)")
        } else out += Item("Şarj döngüsü", "Erişilemiyor (Android 14+ gerekir)")
        out += Item("Kalan kapasite (mAh)", "Erişilemiyor (Android uygulamalara açmıyor)")
        return out
    }

    fun batteryLevel(): Int = context.getSystemService(BatteryManager::class.java).getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)

    fun thermal(): List<Item> {
        val pm = context.getSystemService(PowerManager::class.java)
        val out = mutableListOf<Item>()
        if (Build.VERSION.SDK_INT >= 29) {
            val s = when (pm.currentThermalStatus) {
                PowerManager.THERMAL_STATUS_NONE -> "Normal"
                PowerManager.THERMAL_STATUS_LIGHT -> "Hafif ısınma"
                PowerManager.THERMAL_STATUS_MODERATE -> "Orta ısınma"
                PowerManager.THERMAL_STATUS_SEVERE -> "Yüksek ısınma (performans kısılıyor)"
                PowerManager.THERMAL_STATUS_CRITICAL -> "Kritik"
                PowerManager.THERMAL_STATUS_EMERGENCY, PowerManager.THERMAL_STATUS_SHUTDOWN -> "Acil (kapanabilir)"
                else -> "Bilinmiyor"
            }
            out += Item("Termal durum", s)
        }
        out += Item("Güç tasarrufu modu", if (pm.isPowerSaveMode) "Açık" else "Kapalı")
        out += battery().filter { it.label == "Sıcaklık" || it.label == "Durum" }
        return out
    }

    fun display(): List<Item> {
        val dm = context.getSystemService(DisplayManager::class.java)
        val d = dm.getDisplay(Display.DEFAULT_DISPLAY)
        val mode = d.mode
        val rates = d.supportedModes.map { it.refreshRate.toInt() }.distinct().sorted()
        return listOf(
            Item("Çözünürlük", "${mode.physicalWidth} × ${mode.physicalHeight}"),
            Item("Yenileme hızı (şu an)", "${d.refreshRate.toInt()} Hz"),
            Item("Desteklenen hızlar", rates.joinToString(", ") { "$it Hz" }),
            Item("Yoğunluk", "${context.resources.displayMetrics.densityDpi} dpi"),
        )
    }

    fun network(): List<Item> {
        val cm = context.getSystemService(ConnectivityManager::class.java)
        val caps = cm.getNetworkCapabilities(cm.activeNetwork)
        val type = when {
            caps == null -> "Bağlantı yok"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Mobil veri"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN) -> "VPN"
            else -> "Diğer"
        }
        val wifi = runCatching { context.applicationContext.getSystemService(WifiManager::class.java).isWifiEnabled }.getOrNull()
        val bt = runCatching { context.getSystemService(BluetoothManager::class.java)?.adapter?.isEnabled }.getOrNull()
        return listOf(
            Item("Aktif bağlantı", type),
            Item("İnternet doğrulandı", if (caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true) "Evet" else "Hayır"),
            Item("İndirme bant genişliği (tahmini)", caps?.linkDownstreamBandwidthKbps?.let { "${it / 1000} Mbps" } ?: "Erişilemiyor"),
            Item("Wi-Fi", when (wifi) { true -> "Açık"; false -> "Kapalı"; null -> "Erişilemiyor" }),
            Item("Bluetooth", when (bt) { true -> "Açık"; false -> "Kapalı"; null -> "Erişilemiyor" }),
        )
    }

    /** Gercek marka (Build.BRAND/MANUFACTURER); Redmi/POCO gibi alt markalar dahil. */
    fun brand(): String {
        val b = Build.BRAND.ifBlank { Build.MANUFACTURER }
        fun cap(x: String) = when (x.lowercase()) { "samsung" -> "Samsung"; "xiaomi" -> "Xiaomi"; "redmi" -> "Redmi"; "poco" -> "POCO"; "oppo" -> "OPPO"; "oneplus" -> "OnePlus"; "huawei" -> "Huawei"; "honor" -> "Honor"; "google" -> "Google"; "realme" -> "realme"; "vivo" -> "vivo"; "tecno" -> "TECNO"; "infinix" -> "Infinix"; "motorola" -> "Motorola"; "nokia" -> "Nokia"; else -> x.replaceFirstChar { it.uppercase() } }
        val m = Build.MANUFACTURER
        return if (m.isNotBlank() && !m.equals(b, true)) "${cap(b)} (${cap(m)})" else cap(b)
    }

    /** Telefonun ayarlardaki adi (orn. "Galaxy S23"); yoksa marka + model. */
    fun marketName(): String {
        val cr = context.contentResolver
        val n = listOf("device_name", "bluetooth_name").firstNotNullOfOrNull { k ->
            runCatching { android.provider.Settings.Global.getString(cr, k) }.getOrNull()?.takeIf { it.isNotBlank() }
                ?: runCatching { android.provider.Settings.Secure.getString(cr, k) }.getOrNull()?.takeIf { it.isNotBlank() }
        }
        return n ?: "${brand()} ${Build.MODEL}"
    }

    /** Sistem istemine eklenen gercek cihaz kimligi. */
    fun identity(): String = "${marketName()} — marka ${brand()}, model ${Build.MODEL}, Android ${Build.VERSION.RELEASE}"

    fun general(): List<Item> {
        val out = mutableListOf(
            Item("Cihaz adı", marketName()),
            Item("Marka", brand()),
            Item("Model", Build.MODEL),
            Item("Cihaz kodu", Build.DEVICE),
            Item("Android sürümü", "${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})"),
            Item("Güvenlik yaması", Build.VERSION.SECURITY_PATCH),
            Item("İşlemci çekirdeği", "${Runtime.getRuntime().availableProcessors()}"),
            Item("Desteklenen mimari", Build.SUPPORTED_ABIS.joinToString(", ")),
        )
        if (Build.VERSION.SDK_INT >= 31) {
            out += Item("İşlemci (SoC)", "${Build.SOC_MANUFACTURER} ${Build.SOC_MODEL}".trim().ifBlank { "Erişilemiyor" })
        }
        out += Item("Anlık CPU kullanımı", "Erişilemiyor (Android 8+ uygulamalara /proc/stat açmıyor)")
        return out
    }

    fun hasUsageAccess(): Boolean {
        val ops = context.getSystemService(AppOpsManager::class.java)
        val mode = if (Build.VERSION.SDK_INT >= 29) ops.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
        else @Suppress("DEPRECATION") ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
        return mode == AppOpsManager.MODE_ALLOWED
    }

    /**
     * Uygulama basina PIL tuketimi Android'de ucuncu parti uygulamalara acik degildir.
     * Kullanici "Kullanim erisimi" verirse son 24 saatin ON PLAN kullanim sureleri gosterilir (yaklasik gosterge).
     */
    fun topUsage(limit: Int = 8): List<Item> {
        if (!hasUsageAccess()) return listOf(Item("Kullanım erişimi", "Verilmedi. Ayarlar > İzinler > Kullanım erişimi"))
        val usm = context.getSystemService(UsageStatsManager::class.java)
        val end = System.currentTimeMillis()
        val stats = usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, end - 86_400_000, end)
        val pm = context.packageManager
        return stats.filter { it.totalTimeInForeground > 60_000 }
            .groupBy { it.packageName }
            .map { (pkg, l) -> pkg to l.sumOf { it.totalTimeInForeground } }
            .sortedByDescending { it.second }
            .take(limit)
            .map { (pkg, t) ->
                val label = runCatching { pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString() }.getOrDefault(pkg)
                Item(label, "${t / 60000} dk ön planda")
            }
    }

    fun topic(t: String): Pair<String, List<Item>> = when (t) {
        "ram" -> "Bellek (RAM)" to ram()
        "depolama" -> "Depolama" to storage()
        "pil" -> "Batarya" to battery()
        "isi" -> "Isınma durumu" to thermal()
        "ag" -> "Ağ bağlantısı" to network()
        "ekran" -> "Ekran" to display()
        "uygulamalar" -> "Son 24 saatte en çok kullanılan uygulamalar" to topUsage()
        "performans" -> "Performans özeti" to (ram() + storage().take(2) + thermal())
        else -> "Cihaz bilgisi" to general()
    }

    fun shortStatus(): String = runCatching {
        val st = StatFs(Environment.getDataDirectory().path)
        val am = context.getSystemService(ActivityManager::class.java)
        val mi = ActivityManager.MemoryInfo().also { am.getMemoryInfo(it) }
        "Pil %${batteryLevel()} · RAM boş ${gb(mi.availMem)} · Depolama boş ${gb(st.availableBytes)}"
    }.getOrDefault("")

    fun openSettings(page: String) {
        val action = when (page) {
            "wifi" -> Settings.ACTION_WIFI_SETTINGS
            "bluetooth" -> Settings.ACTION_BLUETOOTH_SETTINGS
            "pil" -> Intent.ACTION_POWER_USAGE_SUMMARY
            "ekran" -> Settings.ACTION_DISPLAY_SETTINGS
            "ses" -> Settings.ACTION_SOUND_SETTINGS
            "depolama" -> Settings.ACTION_INTERNAL_STORAGE_SETTINGS
            "erisilebilirlik" -> Settings.ACTION_ACCESSIBILITY_SETTINGS
            "izinler" -> Settings.ACTION_APPLICATION_SETTINGS
            "kullanim" -> Settings.ACTION_USAGE_ACCESS_SETTINGS
            "uygulama" -> Settings.ACTION_APPLICATION_DETAILS_SETTINGS
            else -> Settings.ACTION_SETTINGS
        }
        val i = Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (page == "uygulama") i.data = Uri.parse("package:${context.packageName}")
        try {
            context.startActivity(i)
        } catch (e: Exception) {
            context.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }
}
