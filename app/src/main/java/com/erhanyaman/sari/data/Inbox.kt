package com.erhanyaman.sari.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray
import org.json.JSONObject

/**
 * Uygulama ici mesaj ve bildirim merkezi.
 * box = "mesaj"   : guncellemeler, asistanin hazirladigi dosyalar/gorseller, premium bilgilendirmeleri
 * box = "bildirim": sistem bildirimleri, baglanti durumu, indirme durumu, islem tamamlandi, hatalar
 */
data class InboxItem(
    val id: Long, val box: String, val kind: String, val title: String, val body: String,
    val time: Long, val read: Boolean = false, val action: String = "", val key: String = "",
)

object InboxCodec {
    fun toJson(list: List<InboxItem>): String = JSONArray().apply {
        list.forEach { put(JSONObject().put("id", it.id).put("box", it.box).put("kind", it.kind).put("title", it.title).put("body", it.body)
            .put("time", it.time).put("read", it.read).put("action", it.action).put("key", it.key)) }
    }.toString()

    fun fromJson(s: String): List<InboxItem> = try {
        val a = JSONArray(s)
        (0 until a.length()).map { a.getJSONObject(it) }.map {
            InboxItem(it.getLong("id"), it.getString("box"), it.optString("kind"), it.optString("title"), it.optString("body"),
                it.getLong("time"), it.optBoolean("read"), it.optString("action"), it.optString("key"))
        }
    } catch (e: Exception) { emptyList() }

    /** Ayni anahtarli (or. ayni guncelleme surumu) kayit tekrar eklenmez; liste en fazla 200 kayit tutar. */
    fun add(list: List<InboxItem>, item: InboxItem): List<InboxItem> = add(list, item, emptySet())

    /**
     * [seen]: daha once gosterilmis (okunmus/silinmis olsa bile) anahtarlar. Bu anahtarlar bir daha gelmez.
     * Anahtarsiz kayitlarda ayni baslik+icerik 12 saat icinde tekrar eklenmez.
     */
    fun add(list: List<InboxItem>, item: InboxItem, seen: Set<String>): List<InboxItem> {
        if (item.key.isNotBlank() && (item.key in seen || list.any { it.key == item.key })) return list
        if (item.key.isBlank() && list.any { it.box == item.box && it.title == item.title && it.body == item.body && item.time - it.time < 12 * 3_600_000L }) return list
        return (listOf(item) + list).take(200)
    }
}

class Inbox(context: Context) {
    private val p = context.getSharedPreferences("erhanai_inbox", Context.MODE_PRIVATE)
    private val _items = MutableStateFlow(InboxCodec.fromJson(p.getString("items", "[]") ?: "[]"))
    val items: StateFlow<List<InboxItem>> = _items

    private val seen: MutableSet<String> = (p.getStringSet("seen", emptySet()) ?: emptySet()).toMutableSet()

    @Synchronized
    private fun save(l: List<InboxItem>) {
        _items.value = l
        l.forEach { if (it.key.isNotBlank()) seen += it.key }
        val keep = if (seen.size > 600) seen.toList().takeLast(400).toSet() else seen.toSet()
        p.edit().putString("items", InboxCodec.toJson(l)).putStringSet("seen", keep).apply()
    }

    /** Bu anahtar daha once gosterildi mi (silinmis olsa bile)? */
    fun wasShown(key: String) = key in seen

    @Synchronized
    fun post(box: String, kind: String, title: String, body: String = "", action: String = "", key: String = "") =
        save(InboxCodec.add(_items.value, InboxItem(System.nanoTime(), box, kind, title, body, System.currentTimeMillis(), false, action, key), seen))

    fun message(kind: String, title: String, body: String = "", action: String = "", key: String = "") = post("mesaj", kind, title, body, action, key)
    fun notify(kind: String, title: String, body: String = "", key: String = "") = post("bildirim", kind, title, body, "", key)

    fun markRead(box: String) = save(_items.value.map { if (it.box == box) it.copy(read = true) else it })
    fun remove(id: Long) = save(_items.value.filter { it.id != id })
    fun clear(box: String) = save(_items.value.filter { it.box != box })
    fun unread(box: String) = _items.value.count { it.box == box && !it.read }
}
