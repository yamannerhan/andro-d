package com.erhanyaman.sari.messaging

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract
import androidx.core.content.ContextCompat
import com.erhanyaman.sari.command.Matcher
import com.erhanyaman.sari.memory.ContactAlias
import com.erhanyaman.sari.memory.GroupAlias
import com.erhanyaman.sari.memory.SariDao
import com.erhanyaman.sari.vision.SariAccessibilityService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/** Rehber, arama ve WhatsApp islemleri. Gonderme/arama her zaman kullanici onayindan SONRA cagrilir. */
class Messaging(private val context: Context, private val dao: SariDao) {

    data class Person(val name: String, val phone: String)

    sealed class Target {
        data class Group(val g: GroupAlias) : Target()
        data class Contact(val name: String, val phone: String) : Target()
    }

    fun hasContactsPermission() = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED
    fun hasCallPermission() = ContextCompat.checkSelfPermission(context, Manifest.permission.CALL_PHONE) == PackageManager.PERMISSION_GRANTED

    fun whatsappPackage(): String? = listOf("com.whatsapp", "com.whatsapp.w4b").firstOrNull {
        context.packageManager.getLaunchIntentForPackage(it) != null
    }

    suspend fun phoneContacts(): List<Person> = withContext(Dispatchers.IO) {
        if (!hasContactsPermission()) return@withContext emptyList()
        val out = ArrayList<Person>()
        context.contentResolver.query(
            ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
            arrayOf(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME, ContactsContract.CommonDataKinds.Phone.NUMBER),
            null, null, null,
        )?.use { c ->
            while (c.moveToNext()) {
                val n = c.getString(0) ?: continue
                val p = c.getString(1) ?: continue
                out += Person(n, p)
            }
        }
        out.distinctBy { it.name + normalizePhone(it.phone) }
    }

    /** Kayitli gruplar + kisi takma adlari + rehber. Belirsizlikte Ambiguous doner. */
    suspend fun resolveTarget(query: String, includeGroups: Boolean = true): Matcher.Result<Target> {
        val cands = ArrayList<Matcher.Candidate<Target>>()
        if (includeGroups) dao.groups().forEach { g ->
            cands += Matcher.Candidate(Target.Group(g), listOf(g.sariName, g.realName) + g.aliases.split(',').map { it.trim() }, "${g.sariName} → ${g.realName} (grup)")
        }
        dao.contacts().forEach { c ->
            cands += Matcher.Candidate(Target.Contact(c.displayName, c.phone), listOf(c.sariName, c.displayName) + c.aliases.split(',').map { it.trim() }, "${c.sariName} → ${c.displayName}")
        }
        val registered = Matcher.best(query, cands)
        if (registered is Matcher.Result.Single) return registered
        val book = phoneContacts().map { Matcher.Candidate<Target>(Target.Contact(it.name, it.phone), listOf(it.name), "${it.name} (${it.phone})") }
        val all = Matcher.best(query, cands + book)
        return all
    }

    suspend fun allNames(): List<String> {
        val names = ArrayList<String>()
        dao.groups().forEach { names += listOf(it.sariName, it.realName) + it.aliases.split(',').map { a -> a.trim() } }
        dao.contacts().forEach { names += listOf(it.sariName, it.displayName) + it.aliases.split(',').map { a -> a.trim() } }
        phoneContacts().forEach { names += it.name; it.name.split(' ').firstOrNull()?.let { f -> names += f } }
        return names.filter { it.isNotBlank() }.distinct()
    }

    fun normalizePhone(p: String): String {
        var d = p.filter { it.isDigit() }
        if (d.startsWith("00")) d = d.drop(2)
        if (d.startsWith("0") && d.length == 11) d = "90" + d.drop(1)       // 05xx... -> 905xx...
        if (d.length == 10 && d.startsWith("5")) d = "90$d"                 // 5xx... -> 905xx...
        return d
    }

    fun call(phone: String, direct: Boolean) {
        val uri = Uri.parse("tel:${Uri.encode(phone)}")
        val i = Intent(if (direct && hasCallPermission()) Intent.ACTION_CALL else Intent.ACTION_DIAL, uri)
        context.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    /** Onay sonrasi: WhatsApp kisisine mesaj. Erişilebilirlik aciksa Gonder'e basilir; degilse metin hazir bekler. */
    suspend fun sendWhatsAppToContact(phone: String, message: String): String {
        val pkg = whatsappPackage() ?: return "WhatsApp yüklü değil."
        val url = "https://api.whatsapp.com/send?phone=${normalizePhone(phone)}&text=${Uri.encode(message)}"
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).setPackage(pkg).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        val svc = SariAccessibilityService.instance
            ?: return "WhatsApp sohbeti mesaj yazılı olarak açıldı. Erişilebilirlik izni kapalı olduğu için Gönder'e sizin basmanız gerekiyor."
        delay(1500)
        val err = svc.whatsappPressSend(pkg)
        return err ?: "Mesaj gönderildi."
    }

    /** Onay sonrasi: WhatsApp grubuna mesaj (erisilebilirlik otomasyonu ile). */
    suspend fun sendWhatsAppToGroup(group: GroupAlias, message: String): String {
        val pkg = group.app.takeIf { context.packageManager.getLaunchIntentForPackage(it) != null } ?: whatsappPackage()
            ?: return "WhatsApp yüklü değil."
        val svc = SariAccessibilityService.instance
            ?: return shareFallback(pkg, message, "Grup mesajı için Erişilebilirlik iznini açmanız gerekiyor. Şimdilik paylaşım ekranını açtım; grubu kendiniz seçip gönderebilirsiniz.")
        val launch = context.packageManager.getLaunchIntentForPackage(pkg)!!.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(launch)
        val err = svc.whatsappSendToChat(pkg, group.realName, message)
        return err ?: "Mesaj \"${group.realName}\" grubuna gönderildi."
    }

    private fun shareFallback(pkg: String, message: String, note: String): String {
        val i = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, message).setPackage(pkg)
        context.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        return note
    }

    suspend fun saveContact(c: ContactAlias) = dao.upsertContact(c)
    suspend fun saveGroup(g: GroupAlias) = dao.upsertGroup(g)
}
