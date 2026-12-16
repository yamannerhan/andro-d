package com.erhanyaman.sari.memory

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface SariDao {
    // Uygulamalar
    @Query("SELECT * FROM apps ORDER BY sariName") fun appsFlow(): Flow<List<AppAlias>>
    @Query("SELECT * FROM apps") suspend fun apps(): List<AppAlias>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsertApp(a: AppAlias): Long
    @Delete suspend fun deleteApp(a: AppAlias)
    @Query("UPDATE apps SET isDefault = 0 WHERE sariName = :name COLLATE NOCASE AND id != :keepId")
    suspend fun clearDefault(name: String, keepId: Long)

    // Gruplar
    @Query("SELECT * FROM wa_groups ORDER BY sariName") fun groupsFlow(): Flow<List<GroupAlias>>
    @Query("SELECT * FROM wa_groups") suspend fun groups(): List<GroupAlias>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsertGroup(g: GroupAlias): Long
    @Delete suspend fun deleteGroup(g: GroupAlias)

    // Kisiler
    @Query("SELECT * FROM contacts ORDER BY sariName") fun contactsFlow(): Flow<List<ContactAlias>>
    @Query("SELECT * FROM contacts") suspend fun contacts(): List<ContactAlias>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsertContact(c: ContactAlias): Long
    @Delete suspend fun deleteContact(c: ContactAlias)

    // Notlar / hafiza
    @Query("SELECT * FROM notes ORDER BY createdAt DESC") fun notesFlow(): Flow<List<MemoryNote>>
    @Query("SELECT * FROM notes ORDER BY createdAt DESC LIMIT 50") suspend fun notes(): List<MemoryNote>
    @Query("SELECT * FROM notes ORDER BY createdAt DESC") suspend fun allNotes(): List<MemoryNote>
    @Insert suspend fun insertNote(n: MemoryNote): Long
    @Update suspend fun updateNote(n: MemoryNote)
    @Delete suspend fun deleteNote(n: MemoryNote)

    // Sohbet
    @Query("SELECT * FROM messages ORDER BY time ASC, id ASC") fun messagesFlow(): Flow<List<ChatMessage>>
    @Query("SELECT * FROM messages WHERE chipId = :chip ORDER BY time ASC, id ASC") fun messagesFlow(chip: String): Flow<List<ChatMessage>>
    @Query("SELECT * FROM messages ORDER BY time DESC, id DESC LIMIT :n") suspend fun lastMessages(n: Int): List<ChatMessage>
    @Query("SELECT * FROM messages WHERE chipId = :chip ORDER BY time DESC, id DESC LIMIT :n") suspend fun lastMessages(chip: String, n: Int): List<ChatMessage>
    @Insert suspend fun insertMessage(m: ChatMessage): Long
    @Query("UPDATE messages SET text = :text WHERE id = :id") suspend fun updateMessageText(id: Long, text: String)
    @Query("DELETE FROM messages") suspend fun clearMessages()
    @Query("DELETE FROM messages WHERE chipId = :chip") suspend fun clearMessages(chip: String)
    @Query("DELETE FROM notes WHERE kind = :kind") suspend fun clearNotes(kind: String)

    // Otomasyon
    @Query("SELECT * FROM automations ORDER BY id DESC") fun automationsFlow(): Flow<List<Automation>>
    @Query("SELECT * FROM automations WHERE id = :id") suspend fun automation(id: Long): Automation?
    @Query("SELECT * FROM automations") suspend fun automations(): List<Automation>
    @Insert suspend fun insertAutomation(a: Automation): Long
    @Update suspend fun updateAutomation(a: Automation)
    @Delete suspend fun deleteAutomation(a: Automation)

    // Kayitlar
    @Query("SELECT * FROM logs ORDER BY time DESC LIMIT 300") fun logsFlow(): Flow<List<LogEntry>>
    @Insert suspend fun insertLog(l: LogEntry)
    @Query("DELETE FROM logs WHERE time < :before") suspend fun pruneLogs(before: Long)
    @Query("DELETE FROM logs") suspend fun clearLogs()
}

@Database(
    entities = [AppAlias::class, GroupAlias::class, ContactAlias::class, MemoryNote::class, ChatMessage::class, Automation::class, LogEntry::class],
    version = 2,
    exportSchema = true,
)
abstract class SariDatabase : RoomDatabase() {
    abstract fun dao(): SariDao

    companion object {
        fun create(context: Context): SariDatabase =
            Room.databaseBuilder(context, SariDatabase::class.java, "sari.db").addMigrations(MIGRATION_1_2).build()

        /** v2: karakter bazli sohbet gecmisi (eski mesajlar ERHAN'a aktarilir, hicbiri silinmez). */
        val MIGRATION_1_2 = object : androidx.room.migration.Migration(1, 2) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE messages ADD COLUMN chipId TEXT NOT NULL DEFAULT 'erhan'")
            }
        }
    }
}
