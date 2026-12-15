package com.erhanyaman.sari.apps

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.net.Uri
import com.erhanyaman.sari.command.Matcher
import com.erhanyaman.sari.memory.AppAlias
import com.erhanyaman.sari.memory.SariDao
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class InstalledApp(val packageName: String, val label: String)

/**
 * Yuklu (baslatilabilir) uygulamalar. QUERY_ALL_PACKAGES kullanilmaz; manifestteki
 * <queries> MAIN/LAUNCHER filtresi Android 11+ paket gorunurlugu icin yeterlidir.
 */
class AppRepository(private val context: Context, private val dao: SariDao) {
    private val pm: PackageManager get() = context.packageManager

    suspend fun installed(): List<InstalledApp> = withContext(Dispatchers.IO) {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        pm.queryIntentActivities(intent, 0)
            .map { InstalledApp(it.activityInfo.packageName, it.loadLabel(pm).toString()) }
            .distinctBy { it.packageName }
            .filter { it.packageName != context.packageName }
            .sortedBy { it.label.lowercase() }
    }

    fun icon(pkg: String): Drawable? = runCatching { pm.getApplicationIcon(pkg) }.getOrNull()

    fun isInstalled(pkg: String): Boolean = pm.getLaunchIntentForPackage(pkg) != null

    fun launch(pkg: String): Boolean {
        val i = pm.getLaunchIntentForPackage(pkg) ?: return false
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(i)
        return true
    }

    sealed class Resolve {
        data class Found(val pkg: String, val label: String, val registered: Boolean) : Resolve()
        data class Choose(val options: List<Pair<String, String>>) : Resolve() // pkg, label
        object NotFound : Resolve()
    }

    /**
     * Once kullanicinin tanittigi kayitlar (gercek paket adi) kullanilir; varsayilan isaretli kayit kazanir.
     * Kayit yoksa yuklu uygulama adlarina bakilir; birden fazla guclu eslesmede kullaniciya sorulur.
     */
    suspend fun resolve(query: String): Resolve {
        val reg = dao.apps().filter { isInstalled(it.packageName) }
        val regCands = reg.map { a ->
            Matcher.Candidate(a, listOf(a.sariName) + a.aliases.split(',').map { it.trim() } + a.commands.split(',').map { it.trim() }, a.sariName)
        }
        when (val r = Matcher.best(query, regCands)) {
            is Matcher.Result.Single -> return Resolve.Found(r.item.packageName, r.item.realLabel, true)
            is Matcher.Result.Ambiguous -> {
                val defaults = r.options.filter { it.candidate.item.isDefault }
                if (defaults.size == 1 && defaults[0].score >= Matcher.STRONG) {
                    val a = defaults[0].candidate.item
                    return Resolve.Found(a.packageName, a.realLabel, true)
                }
                if (r.options.any { it.score >= Matcher.STRONG }) {
                    return Resolve.Choose(r.options.map { it.candidate.item.packageName to "${it.candidate.item.sariName} (${it.candidate.item.realLabel})" })
                }
            }
            Matcher.Result.None -> Unit
        }
        val apps = installed()
        val cands = apps.map { Matcher.Candidate(it, listOf(it.label), it.label) }
        return when (val r = Matcher.best(query, cands)) {
            is Matcher.Result.Single -> Resolve.Found(r.item.packageName, r.item.label, false)
            is Matcher.Result.Ambiguous -> Resolve.Choose(r.options.map { it.candidate.item.packageName to it.candidate.item.label })
            Matcher.Result.None -> Resolve.NotFound
        }
    }

    suspend fun save(a: AppAlias): Long {
        val id = dao.upsertApp(a)
        if (a.isDefault) dao.clearDefault(a.sariName, if (a.id != 0L) a.id else id)
        return id
    }

    fun openPlayStore(query: String, packageName: String? = null) {
        val market = if (packageName != null) "market://details?id=$packageName" else "market://search?q=${Uri.encode(query)}&c=apps"
        val web = if (packageName != null) "https://play.google.com/store/apps/details?id=$packageName"
        else "https://play.google.com/store/search?q=${Uri.encode(query)}&c=apps"
        val i = Intent(Intent.ACTION_VIEW, Uri.parse(market)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            context.startActivity(i)
        } catch (e: Exception) {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(web)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }
}
