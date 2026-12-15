package com.erhanyaman.sari.email

import android.content.Context
import android.content.Intent
import android.net.Uri

/**
 * E-posta: bu surumde mail uygulamasi (Gmail vb.) uzerinden calisir.
 * Gmail API ile okuma/silme icin Google Cloud OAuth istemcisi (SHA-1 ile) gerekir; bu kurulum
 * yapilmadigi icin SARI mailleri KENDISI okumaz — bunu kullaniciya acikca soyler.
 */
class EmailHelper(private val context: Context) {
    fun gmailInstalled() = context.packageManager.getLaunchIntentForPackage("com.google.android.gm") != null

    fun openInbox(): Boolean {
        val i = context.packageManager.getLaunchIntentForPackage("com.google.android.gm")
            ?: Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_EMAIL)
        return try {
            context.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); true
        } catch (e: Exception) { false }
    }

    /** Taslak acar; gonderme dugmesine kullanici kendi mail uygulamasinda basar. */
    fun compose(to: String, subject: String, body: String): Boolean {
        val uri = Uri.parse("mailto:${Uri.encode(to)}?subject=${Uri.encode(subject)}&body=${Uri.encode(body)}")
        return try {
            context.startActivity(Intent(Intent.ACTION_SENDTO, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); true
        } catch (e: Exception) { false }
    }
}
