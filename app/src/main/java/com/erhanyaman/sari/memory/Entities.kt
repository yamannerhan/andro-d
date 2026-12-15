package com.erhanyaman.sari.memory

import androidx.room.Entity
import androidx.room.PrimaryKey

/** Kullanicinin tanittigi uygulama: gercek paket adi saklanir, isimden tahmin yapilmaz. */
@Entity(tableName = "apps")
data class AppAlias(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val packageName: String,
    val realLabel: String,
    val sariName: String,
    val aliases: String = "",      // virgulle ayrilmis
    val commands: String = "",     // virgulle ayrilmis ozel komut cumleleri
    val isDefault: Boolean = false,
)

/** WhatsApp grubu eslestirmesi: "Grup 1" -> "GOSB GÜVENLİK". */
@Entity(tableName = "wa_groups")
data class GroupAlias(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sariName: String,
    val realName: String,
    val aliases: String = "",
    val app: String = "com.whatsapp",
)

/** Kisi eslestirmesi (rehber kisisine takma ad). */
@Entity(tableName = "contacts")
data class ContactAlias(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sariName: String,
    val displayName: String,
    val phone: String,
    val aliases: String = "",
)

@Entity(tableName = "notes")
data class MemoryNote(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val kind: String, // tercih | bilgi | sablon
    val text: String,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "messages")
data class ChatMessage(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val role: String, // user | sari | system
    val text: String,
    val sources: String = "", // "baslik\turl" satirlari
    val time: Long = System.currentTimeMillis(),
    /** Her karakterin ayri sohbet gecmisi. */
    @androidx.room.ColumnInfo(defaultValue = "erhan") val chipId: String = "erhan",
)

@Entity(tableName = "automations")
data class Automation(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val type: String, // reminder | daily_weather | battery | open_app_daily
    val label: String,
    val param: String = "",
    val hour: Int = 8,
    val minute: Int = 0,
    val at: Long = 0, // tek seferlik hatirlatma zamani
    val enabled: Boolean = true,
)

@Entity(tableName = "logs")
data class LogEntry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val category: String, // gemini | komut | hata | lisans | guncelleme
    val message: String,
    val time: Long = System.currentTimeMillis(),
)
