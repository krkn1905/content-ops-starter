package com.yapilacaklar.app.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase

/**
 * Uygulamanın ilk (yalnızca telefonda çalışan) sürümünün veritabanı.
 * Ortak listeye geçerken buradaki kayıtlar bir kez ortak listeye aktarılır.
 */
object LegacyDatabase {
    private const val NAME = "yapilacaklar.db"

    data class LegacyCategory(val id: Long, val name: String, val color: Long)
    data class LegacyTask(
        val title: String, val note: String, val dueAt: Long?, val categoryId: Long?,
        val done: Boolean, val remind: Boolean, val createdAt: Long,
    )
    data class LegacyItem(val name: String, val quantity: String, val bought: Boolean, val createdAt: Long)
    data class Content(
        val categories: List<LegacyCategory>,
        val tasks: List<LegacyTask>,
        val items: List<LegacyItem>,
    )

    fun read(context: Context): Content? {
        val file = context.getDatabasePath(NAME)
        if (!file.exists()) return null
        return SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READONLY).use { db ->
            val cats = db.rawQuery("SELECT id, name, color FROM categories", null).use { c ->
                buildList { while (c.moveToNext()) add(LegacyCategory(c.getLong(0), c.getString(1), c.getLong(2))) }
            }
            val tasks = db.rawQuery(
                "SELECT title, note, due_at, category_id, done, remind, created_at FROM tasks", null
            ).use { c ->
                buildList {
                    while (c.moveToNext()) add(
                        LegacyTask(
                            c.getString(0), c.getString(1),
                            if (c.isNull(2)) null else c.getLong(2),
                            if (c.isNull(3)) null else c.getLong(3),
                            c.getInt(4) == 1, c.getInt(5) == 1, c.getLong(6),
                        )
                    )
                }
            }
            val items = db.rawQuery("SELECT name, quantity, bought, created_at FROM shopping", null).use { c ->
                buildList { while (c.moveToNext()) add(LegacyItem(c.getString(0), c.getString(1), c.getInt(2) == 1, c.getLong(3))) }
            }
            Content(cats, tasks, items)
        }
    }
}
